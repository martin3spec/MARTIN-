package com.example.data.repository

import com.example.data.database.HoldingEntity
import com.example.data.database.PortfolioDao
import com.example.data.database.TransactionEntity
import com.example.data.database.UserProfileEntity
import com.example.data.database.WatchlistEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.random.Random

// Domain model for NSE stock prices with history for chart rendering
data class StockPrice(
    val symbol: String,
    val name: String,
    val currentPrice: Double,
    val prevClose: Double,
    val volume: Long,
    val high: Double,
    val low: Double,
    val history: List<Double>
) {
    val change: Double
        get() = ((currentPrice - prevClose) / prevClose) * 100.0
}

class NSERepository(private val portfolioDao: PortfolioDao) {

    private val repositoryScope = CoroutineScope(Dispatchers.Default)

    // Pre-populated local stocks list with realistic initial values
    private val initialStocks = listOf(
        StockPrice("SCOM", "Safaricom PLC", 15.20, 15.10, 8500000, 15.40, 15.05, generateInitialHistory(15.20)),
        StockPrice("EQTY", "Equity Group Holdings", 38.50, 39.00, 2400000, 39.50, 38.25, generateInitialHistory(38.50)),
        StockPrice("KCB", "KCB Group PLC", 31.00, 30.80, 1800000, 31.40, 30.50, generateInitialHistory(31.00)),
        StockPrice("EABL", "East African Breweries", 110.00, 110.50, 350000, 112.00, 109.50, generateInitialHistory(110.00)),
        StockPrice("COOP", "Co-operative Bank of Kenya", 12.30, 12.20, 1200000, 12.50, 12.10, generateInitialHistory(12.30)),
        StockPrice("BAT", "British American Tobacco Kenya", 340.00, 342.00, 45000, 345.00, 338.00, generateInitialHistory(340.00)),
        StockPrice("KEGN", "KenGen Co. Limited", 2.10, 2.05, 5000000, 2.15, 2.02, generateInitialHistory(2.10)),
        StockPrice("KQ", "Kenya Airways PLC", 1.20, 1.25, 900000, 1.28, 1.18, generateInitialHistory(1.20)),
        StockPrice("CTUM", "Centum Investment Co.", 8.40, 8.45, 1200000, 8.60, 8.35, generateInitialHistory(8.40)),
        StockPrice("BAMB", "Bamburi Cement PLC", 45.00, 44.50, 180000, 45.80, 44.20, generateInitialHistory(45.00))
    )

    private val _stocksFlow = MutableStateFlow<Map<String, StockPrice>>(initialStocks.associateBy { it.symbol })
    val stocksFlow: StateFlow<Map<String, StockPrice>> = _stocksFlow.asStateFlow()

    init {
        // Start simulated live trading loop (fluctuating stock prices slightly)
        repositoryScope.launch {
            while (true) {
                delay(5000) // update prices every 5 seconds
                val currentStocks = _stocksFlow.value.toMutableMap()
                for ((symbol, stock) in currentStocks) {
                    val percentFluctuation = Random.nextDouble(-0.006, 0.006) // -0.6% to +0.6%
                    val newPrice = (stock.currentPrice * (1 + percentFluctuation)).coerceAtLeast(0.05)
                    val newHistory = stock.history.drop(1) + newPrice
                    val newHigh = if (newPrice > stock.high) newPrice else stock.high
                    val newLow = if (newPrice < stock.low) newPrice else stock.low
                    
                    currentStocks[symbol] = stock.copy(
                        currentPrice = newPrice,
                        history = newHistory,
                        high = newHigh,
                        low = newLow,
                        volume = stock.volume + Random.nextLong(100, 5000)
                    )
                }
                _stocksFlow.value = currentStocks
            }
        }

        // Initialize User Profile in database if not exists
        repositoryScope.launch {
            val profile = portfolioDao.getUserProfileSync()
            if (profile == null) {
                portfolioDao.insertUserProfile(UserProfileEntity())
            }
        }
    }

    private fun generateInitialHistory(price: Double): List<Double> {
        val list = mutableListOf<Double>()
        var cur = price - (Random.nextDouble(-0.05, 0.05) * price)
        for (i in 0 until 15) {
            cur *= (1 + Random.nextDouble(-0.01, 0.01))
            list.add(cur)
        }
        return list
    }

    // Expose local database flows
    val allHoldings: Flow<List<HoldingEntity>> = portfolioDao.getAllHoldings()
    val allTransactions: Flow<List<TransactionEntity>> = portfolioDao.getAllTransactions()
    val watchlist: Flow<List<WatchlistEntity>> = portfolioDao.getWatchlist()
    val userProfile: Flow<UserProfileEntity?> = portfolioDao.getUserProfile()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeHoldings: Flow<List<HoldingEntity>> = userProfile.flatMapLatest { profile ->
        val isReal = profile?.isRealMode ?: false
        portfolioDao.getHoldingsByMode(isReal)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeTransactions: Flow<List<TransactionEntity>> = userProfile.flatMapLatest { profile ->
        val isReal = profile?.isRealMode ?: false
        portfolioDao.getTransactionsByMode(isReal)
    }

    // Transaction Logic

    suspend fun buyStock(symbol: String, companyName: String, quantity: Int, pricePerShare: Double): Result<Unit> {
        if (quantity <= 0) return Result.failure(Exception("Quantity must be greater than zero."))
        val cost = quantity * pricePerShare
        
        val profile = portfolioDao.getUserProfileSync() ?: UserProfileEntity()
        val isReal = profile.isRealMode
        val currentBalance = if (isReal) profile.realCashBalance else profile.demoCashBalance
        if (currentBalance < cost) {
            return Result.failure(Exception("Insufficient cash balance. Required: KSh ${String.format("%.2f", cost)}, Available: KSh ${String.format("%.2f", currentBalance)}"))
        }

        // Subtract cost from profile cash
        val updatedProfile = if (isReal) {
            val newRealBalance = profile.realCashBalance - cost
            profile.copy(realCashBalance = newRealBalance, cashBalance = newRealBalance)
        } else {
            val newDemoBalance = profile.demoCashBalance - cost
            profile.copy(demoCashBalance = newDemoBalance, cashBalance = newDemoBalance)
        }
        portfolioDao.insertUserProfile(updatedProfile)

        // Insert or update holding
        val existingHolding = portfolioDao.getHolding(symbol, isReal)
        if (existingHolding != null) {
            val newQty = existingHolding.quantity + quantity
            val newAvgPrice = ((existingHolding.avgPrice * existingHolding.quantity) + (pricePerShare * quantity)) / newQty
            portfolioDao.insertHolding(existingHolding.copy(quantity = newQty, avgPrice = newAvgPrice))
        } else {
            portfolioDao.insertHolding(HoldingEntity(symbol = symbol, isReal = isReal, companyName = companyName, quantity = quantity, avgPrice = pricePerShare))
        }

        // Log transaction
        portfolioDao.insertTransaction(
            TransactionEntity(
                symbol = symbol,
                type = "BUY",
                quantity = quantity,
                price = pricePerShare,
                isReal = isReal
            )
        )

        return Result.success(Unit)
    }

    suspend fun sellStock(symbol: String, quantity: Int, pricePerShare: Double): Result<Unit> {
        if (quantity <= 0) return Result.failure(Exception("Quantity must be greater than zero."))
        
        val profile = portfolioDao.getUserProfileSync() ?: UserProfileEntity()
        val isReal = profile.isRealMode

        val existingHolding = portfolioDao.getHolding(symbol, isReal)
            ?: return Result.failure(Exception("You do not own any shares of $symbol."))

        if (existingHolding.quantity < quantity) {
            return Result.failure(Exception("You cannot sell more shares than you hold. Owned: ${existingHolding.quantity}, Requested: $quantity"))
        }

        val proceeds = quantity * pricePerShare

        // Add proceeds to profile cash
        val updatedProfile = if (isReal) {
            val newRealBalance = profile.realCashBalance + proceeds
            profile.copy(realCashBalance = newRealBalance, cashBalance = newRealBalance)
        } else {
            val newDemoBalance = profile.demoCashBalance + proceeds
            profile.copy(demoCashBalance = newDemoBalance, cashBalance = newDemoBalance)
        }
        portfolioDao.insertUserProfile(updatedProfile)

        // Update or delete holding
        if (existingHolding.quantity == quantity) {
            portfolioDao.deleteHoldingBySymbolAndMode(symbol, isReal)
        } else {
            val newQty = existingHolding.quantity - quantity
            portfolioDao.insertHolding(existingHolding.copy(quantity = newQty))
        }

        // Log transaction
        portfolioDao.insertTransaction(
            TransactionEntity(
                symbol = symbol,
                type = "SELL",
                quantity = quantity,
                price = pricePerShare,
                isReal = isReal
            )
        )

        return Result.success(Unit)
    }

    // Watchlist methods
    suspend fun toggleWatchlist(symbol: String) {
        val list = portfolioDao.getWatchlist()
        // Check synchronously if possible, or simple insert/delete
        val isAdded = false // We'll manage this in DAO or ViewModel with active data
    }

    suspend fun addToWatchlist(symbol: String) {
        portfolioDao.addToWatchlist(WatchlistEntity(symbol))
    }

    suspend fun removeFromWatchlist(symbol: String) {
        portfolioDao.removeFromWatchlist(symbol)
    }

    // Deposit simulator
    suspend fun depositCash(amount: Double): Result<Unit> {
        if (amount <= 0) return Result.failure(Exception("Amount must be positive."))
        val profile = portfolioDao.getUserProfileSync() ?: UserProfileEntity()
        val isReal = profile.isRealMode
        val updatedProfile = if (isReal) {
            val newRealBalance = profile.realCashBalance + amount
            profile.copy(realCashBalance = newRealBalance, cashBalance = newRealBalance)
        } else {
            val newDemoBalance = profile.demoCashBalance + amount
            profile.copy(demoCashBalance = newDemoBalance, cashBalance = newDemoBalance)
        }
        portfolioDao.insertUserProfile(updatedProfile)
        return Result.success(Unit)
    }

    // Withdraw simulator
    suspend fun withdrawCash(amount: Double): Result<Unit> {
        if (amount <= 0) return Result.failure(Exception("Amount must be positive."))
        val profile = portfolioDao.getUserProfileSync() ?: UserProfileEntity()
        val isReal = profile.isRealMode
        val currentBalance = if (isReal) profile.realCashBalance else profile.demoCashBalance
        if (currentBalance < amount) {
            return Result.failure(Exception("Insufficient funds. Available balance: KSh ${String.format("%,.2f", currentBalance)}"))
        }
        val updatedProfile = if (isReal) {
            val newRealBalance = profile.realCashBalance - amount
            profile.copy(realCashBalance = newRealBalance, cashBalance = newRealBalance)
        } else {
            val newDemoBalance = profile.demoCashBalance - amount
            profile.copy(demoCashBalance = newDemoBalance, cashBalance = newDemoBalance)
        }
        portfolioDao.insertUserProfile(updatedProfile)
        return Result.success(Unit)
    }

    suspend fun saveUserProfile(profile: UserProfileEntity): Result<Unit> {
        portfolioDao.insertUserProfile(profile)
        return Result.success(Unit)
    }

    suspend fun toggleAccountMode(isReal: Boolean): Result<Unit> {
        val profile = portfolioDao.getUserProfileSync() ?: UserProfileEntity()
        val updated = profile.copy(
            isRealMode = isReal,
            cashBalance = if (isReal) profile.realCashBalance else profile.demoCashBalance
        )
        portfolioDao.insertUserProfile(updated)
        return Result.success(Unit)
    }
}
