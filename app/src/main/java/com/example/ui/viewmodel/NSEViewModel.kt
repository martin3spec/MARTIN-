package com.example.ui.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.api.GeminiClient
import com.example.data.database.AppDatabase
import com.example.data.database.HoldingEntity
import com.example.data.database.TransactionEntity
import com.example.data.database.UserProfileEntity
import com.example.data.repository.NSERepository
import com.example.data.repository.StockPrice
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface GeminiAnalystUiState {
    object Idle : GeminiAnalystUiState
    object Loading : GeminiAnalystUiState
    data class Success(val insights: String) : GeminiAnalystUiState
    data class Error(val message: String) : GeminiAnalystUiState
}

data class ChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

class NSEViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: NSERepository

    // Chat Simulation States
    var chatMessages = mutableStateListOf<ChatMessage>()
    var isChatLoading by mutableStateOf(false)

    // Market and Database States
    val stocks: StateFlow<Map<String, StockPrice>>
    val holdings: StateFlow<List<HoldingEntity>>
    val transactions: StateFlow<List<TransactionEntity>>
    val watchlistSymbols: StateFlow<Set<String>>
    val userProfile: StateFlow<UserProfileEntity>

    // UI Interactive States
    var selectedStockSymbol by mutableStateOf<String?>(null)
        private set

    var searchQueryParams by mutableStateOf("")
    
    var showBuySellDialogForStock by mutableStateOf<StockPrice?>(null)
    var isBuyActionSelected by mutableStateOf(true) // true = Buy, false = Sell
    var tradeQuantityString by mutableStateOf("")
    
    // M-Pesa Deposit Interactive States
    var showDepositDialog by mutableStateOf(false)
    var depositAmountString by mutableStateOf("")

    // M-Pesa Withdrawal Interactive States
    var showWithdrawalDialog by mutableStateOf(false)
    var withdrawalAmountString by mutableStateOf("")

    // Profile Interactive States
    var showProfileDialog by mutableStateOf(false)

    // Time Frame state
    var selectedTimeFrame by mutableStateOf("1h")

    // Broker Login Simulation States
    var isBrokerConnected by mutableStateOf(false)
    var showBrokerLoginDialog by mutableStateOf(false)
    var selectedBrokerName by mutableStateOf<String?>(null)

    // Gemini Analyst State
    var analystState by mutableStateOf<GeminiAnalystUiState>(GeminiAnalystUiState.Idle)
        private set

    // Notification / Toast Simulation
    var toastMessage by mutableStateOf<String?>(null)
        private set

    init {
        val database = AppDatabase.getDatabase(application)
        repository = NSERepository(database.portfolioDao())

        stocks = repository.stocksFlow

        holdings = repository.activeHoldings
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        transactions = repository.activeTransactions
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        watchlistSymbols = repository.watchlist
            .map { list -> list.map { it.symbol }.toSet() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

        userProfile = repository.userProfile
            .map { it ?: UserProfileEntity() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfileEntity())

        chatMessages.add(
            ChatMessage(
                id = "welcome",
                text = "Habari! I am your AI Trading Assistant. I can help you analyze Nairobi Securities Exchange (NSE) stocks, review your portfolio, check your live or demo balance, or even walkthrough simulated trades. How can I assist you today?",
                isUser = false
            )
        )
    }

    // Portfolio Valuation Calculations
    val portfolioValuation: Flow<Double> = combine(holdings, stocks) { activeHoldings, currentStocks ->
        activeHoldings.sumOf { holding ->
            val stock = currentStocks[holding.symbol]
            val currentPrice = stock?.currentPrice ?: holding.avgPrice
            holding.quantity * currentPrice
        }
    }

    val totalPortfolioValue: Flow<Double> = combine(portfolioValuation, userProfile) { valuation, profile ->
        valuation + profile.cashBalance
    }

    val totalInvestedValue: Flow<Double> = holdings.map { activeHoldings ->
        activeHoldings.sumOf { it.quantity * it.avgPrice }
    }

    fun selectStock(symbol: String?) {
        selectedStockSymbol = symbol
        // Clear analyst state when stock changes
        analystState = GeminiAnalystUiState.Idle
    }

    fun toggleWatchlist(symbol: String) {
        viewModelScope.launch {
            if (watchlistSymbols.value.contains(symbol)) {
                repository.removeFromWatchlist(symbol)
                showToast("Removed $symbol from watchlist")
            } else {
                repository.addToWatchlist(symbol)
                showToast("Added $symbol to watchlist")
            }
        }
    }

    fun initiateTrade(stock: StockPrice, isBuy: Boolean) {
        showBuySellDialogForStock = stock
        isBuyActionSelected = isBuy
        tradeQuantityString = ""
    }

    fun initiateClosePosition(symbol: String, holdingQty: Int) {
        val stock = stocks.value[symbol]
        if (stock != null) {
            showBuySellDialogForStock = stock
            isBuyActionSelected = false
            tradeQuantityString = holdingQty.toString()
        } else {
            showToast("Stock details for $symbol not found")
        }
    }

    fun dismissTradeDialog() {
        showBuySellDialogForStock = null
        tradeQuantityString = ""
    }

    fun executeTrade() {
        val stock = showBuySellDialogForStock ?: return
        val qty = tradeQuantityString.toIntOrNull()
        if (qty == null || qty <= 0) {
            showToast("Please enter a valid positive quantity")
            return
        }

        viewModelScope.launch {
            val result = if (isBuyActionSelected) {
                repository.buyStock(stock.symbol, stock.name, qty, stock.currentPrice)
            } else {
                repository.sellStock(stock.symbol, qty, stock.currentPrice)
            }

            result.fold(
                onSuccess = {
                    val action = if (isBuyActionSelected) "Bought" else "Sold"
                    showToast("Successfully $action $qty shares of ${stock.symbol}!")
                    dismissTradeDialog()
                },
                onFailure = { error ->
                    showToast(error.message ?: "Trade execution failed")
                }
            )
        }
    }

    fun initiateDeposit() {
        showDepositDialog = true
        depositAmountString = ""
    }

    fun dismissDepositDialog() {
        showDepositDialog = false
        depositAmountString = ""
    }

    fun executeDeposit() {
        val amount = depositAmountString.toDoubleOrNull()
        if (amount == null || amount <= 0) {
            showToast("Please enter a valid amount")
            return
        }
        if (amount < 10.0) {
            showToast("Minimum deposit is KSh 10.00")
            return
        }

        viewModelScope.launch {
            repository.depositCash(amount).fold(
                onSuccess = {
                    showToast("Simulated KSh ${String.format("%,.2f", amount)} M-Pesa deposit successful!")
                    dismissDepositDialog()
                },
                onFailure = { error ->
                    showToast(error.message ?: "Deposit failed")
                }
            )
        }
    }

    fun initiateWithdrawal() {
        showWithdrawalDialog = true
        withdrawalAmountString = ""
    }

    fun dismissWithdrawalDialog() {
        showWithdrawalDialog = false
        withdrawalAmountString = ""
    }

    fun executeWithdrawal() {
        val amount = withdrawalAmountString.toDoubleOrNull()
        if (amount == null || amount <= 0) {
            showToast("Please enter a valid amount")
            return
        }

        viewModelScope.launch {
            repository.withdrawCash(amount).fold(
                onSuccess = {
                    showToast("Simulated KSh ${String.format("%,.2f", amount)} M-Pesa withdrawal successful!")
                    dismissWithdrawalDialog()
                },
                onFailure = { error ->
                    showToast(error.message ?: "Withdrawal failed")
                }
            )
        }
    }

    fun saveProfile(fullName: String, email: String, phone: String, cdscAccount: String) {
        viewModelScope.launch {
            val currentProfile = userProfile.value
            val updated = currentProfile.copy(
                fullName = fullName,
                email = email,
                phone = phone,
                cdscAccount = cdscAccount
            )
            repository.saveUserProfile(updated).fold(
                onSuccess = {
                    showToast("Profile updated successfully!")
                    showProfileDialog = false
                },
                onFailure = { error ->
                    showToast(error.message ?: "Failed to update profile")
                }
            )
        }
    }

    fun toggleAccountMode(isReal: Boolean) {
        viewModelScope.launch {
            repository.toggleAccountMode(isReal).fold(
                onSuccess = {
                    val modeStr = if (isReal) "Real Account" else "Demo Account"
                    showToast("Switched to $modeStr mode")
                },
                onFailure = { error ->
                    showToast(error.message ?: "Failed to switch account mode")
                }
            )
        }
    }

    fun fetchGeminiInsights(stock: StockPrice) {
        analystState = GeminiAnalystUiState.Loading
        viewModelScope.launch {
            try {
                val insights = GeminiClient.generateStockInsights(
                    stockSymbol = stock.symbol,
                    stockName = stock.name,
                    price = stock.currentPrice,
                    change = stock.change
                )
                analystState = GeminiAnalystUiState.Success(insights)
            } catch (e: Exception) {
                analystState = GeminiAnalystUiState.Error(e.localizedMessage ?: "Failed to contact market server.")
            }
        }
    }

    fun connectBroker(brokerName: String) {
        selectedBrokerName = brokerName
        showBrokerLoginDialog = true
    }

    fun confirmBrokerConnection() {
        isBrokerConnected = true
        showBrokerLoginDialog = false
        showToast("Connected successfully to $selectedBrokerName!")
    }

    fun disconnectBroker() {
        isBrokerConnected = false
        selectedBrokerName = null
        showToast("Broker disconnected.")
    }

    fun showToast(message: String) {
        toastMessage = message
    }

    fun clearToast() {
        toastMessage = null
    }

    fun sendChatMessage(promptText: String) {
        if (promptText.isBlank()) return
        val userMsg = ChatMessage(id = java.util.UUID.randomUUID().toString(), text = promptText, isUser = true)
        chatMessages.add(userMsg)
        
        isChatLoading = true
        
        viewModelScope.launch {
            try {
                val profile = userProfile.value
                val activeHoldings = holdings.value
                val stockList = stocks.value.values.toList()
                
                val portfolioContext = StringBuilder().apply {
                    append("Trading Mode: ${if (profile.isRealMode) "REAL MONEY" else "DEMO/PRACTICE"}\n")
                    append("Available Wallet Balance: KSh ${String.format("%,.2f", profile.cashBalance)}\n")
                    append("Current Active Holdings:\n")
                    if (activeHoldings.isEmpty()) {
                        append("- None (No shares owned yet)\n")
                    } else {
                        for (holding in activeHoldings) {
                            val livePrice = stocks.value[holding.symbol]?.currentPrice ?: holding.avgPrice
                            append("- ${holding.symbol} (${holding.companyName}): Quantity ${holding.quantity}, Avg Price KSh ${String.format("%.2f", holding.avgPrice)}, Live Price KSh ${String.format("%.2f", livePrice)}\n")
                        }
                    }
                    append("\nNSE Live Stock Quotes:\n")
                    for (stock in stockList) {
                        append("- ${stock.symbol} (${stock.name}): KSh ${String.format("%.2f", stock.currentPrice)} (Change: ${String.format("%.2f", stock.change)}%, High: KSh ${String.format("%.2f", stock.high)}, Low: KSh ${String.format("%.2f", stock.low)})\n")
                    }
                }.toString()
                
                val historyList = chatMessages.takeLast(10).map { Pair(it.text, it.isUser) }
                
                val reply = GeminiClient.generateChatResponse(historyList, portfolioContext)
                
                val assistantMsg = ChatMessage(id = java.util.UUID.randomUUID().toString(), text = reply, isUser = false)
                chatMessages.add(assistantMsg)
            } catch (e: Exception) {
                val errMsg = ChatMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    text = "I ran into an issue connecting to the market analytical server: ${e.localizedMessage}. Please try again shortly.",
                    isUser = false
                )
                chatMessages.add(errMsg)
            } finally {
                isChatLoading = false
            }
        }
    }

    fun clearChat() {
        chatMessages.clear()
        chatMessages.add(
            ChatMessage(
                id = "welcome",
                text = "Habari! I am your AI Trading Assistant. I can help you analyze Nairobi Securities Exchange (NSE) stocks, review your portfolio, check your live or demo balance, or even walkthrough simulated trades. How can I assist you today?",
                isUser = false
            )
        )
    }
}
