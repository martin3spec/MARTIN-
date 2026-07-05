package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.StockPrice
import com.example.ui.components.SparklineChart
import com.example.ui.components.CandlestickChart
import com.example.ui.components.LiveTickerTape
import com.example.ui.viewmodel.GeminiAnalystUiState
import com.example.ui.viewmodel.NSEViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MarketScreen(
    viewModel: NSEViewModel,
    modifier: Modifier = Modifier
) {
    val stocksMap by viewModel.stocks.collectAsState()
    val watchlistSymbols by viewModel.watchlistSymbols.collectAsState()
    val selectedSymbol = viewModel.selectedStockSymbol

    val allStocks = remember(stocksMap) { stocksMap.values.toList() }
    val filteredStocks = remember(allStocks, viewModel.searchQueryParams) {
        if (viewModel.searchQueryParams.isBlank()) {
            allStocks
        } else {
            allStocks.filter {
                it.symbol.contains(viewModel.searchQueryParams, ignoreCase = true) ||
                        it.name.contains(viewModel.searchQueryParams, ignoreCase = true)
            }
        }
    }

    var showOnlyWatchlist by remember { mutableStateOf(false) }
    val displayedStocks = remember(filteredStocks, watchlistSymbols, showOnlyWatchlist) {
        if (showOnlyWatchlist) {
            filteredStocks.filter { watchlistSymbols.contains(it.symbol) }
        } else {
            filteredStocks
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (selectedSymbol == null) {
            // Master List View
            Column(modifier = Modifier.fillMaxSize()) {
                LiveTickerTape(
                    stocks = allStocks,
                    onStockClick = { symbol -> viewModel.selectStock(symbol) }
                )
                
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    // Search field
                OutlinedTextField(
                    value = viewModel.searchQueryParams,
                    onValueChange = { viewModel.searchQueryParams = it },
                    placeholder = { Text("Search stocks (SCOM, EQTY, EABL...)") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (viewModel.searchQueryParams.isNotEmpty()) {
                            IconButton(onClick = { viewModel.searchQueryParams = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Watchlist toggler tab row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showOnlyWatchlist,
                        onClick = { showOnlyWatchlist = false },
                        label = { Text("All Markets") },
                        leadingIcon = {
                            if (!showOnlyWatchlist) Icon(
                                Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("all_markets_filter_chip")
                    )

                    FilterChip(
                        selected = showOnlyWatchlist,
                        onClick = { showOnlyWatchlist = true },
                        label = { Text("Watchlist (${watchlistSymbols.size})") },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("watchlist_filter_chip")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Market List
                if (displayedStocks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (showOnlyWatchlist) Icons.Default.StarBorder else Icons.Default.TrendingUp,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (showOnlyWatchlist) "Your watchlist is empty.\nTap the star icon on any stock to add it." else "No stocks match your query.",
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayedStocks, key = { it.symbol }) { stock ->
                            val isFavorite = watchlistSymbols.contains(stock.symbol)
                            StockListItem(
                                stock = stock,
                                isFavorite = isFavorite,
                                onSelect = { viewModel.selectStock(stock.symbol) },
                                onFavoriteToggle = { viewModel.toggleWatchlist(stock.symbol) }
                            )
                        }
                    }
                }
            }
        }
    } else {
            // Detailed Stock View
            val selectedStock = stocksMap[selectedSymbol]
            if (selectedStock != null) {
                StockDetailView(
                    stock = selectedStock,
                    isFavorite = watchlistSymbols.contains(selectedStock.symbol),
                    viewModel = viewModel,
                    onBack = { viewModel.selectStock(null) }
                )
            }
        }
    }
}

@Composable
fun StockListItem(
    stock: StockPrice,
    isFavorite: Boolean,
    onSelect: () -> Unit,
    onFavoriteToggle: () -> Unit
) {
    val changeColor = if (stock.change >= 0) Color(0xFF10B981) else Color(0xFFEF4444)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("stock_item_${stock.symbol}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Ticker & Company Name
            Column(modifier = Modifier.weight(1.5f)) {
                Text(
                    text = stock.symbol,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stock.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            // Thumbnail sparkline
            Box(
                modifier = Modifier
                    .weight(1.2f)
                    .height(35.dp)
                    .padding(horizontal = 8.dp)
            ) {
                SparklineChart(
                    history = stock.history,
                    color = changeColor,
                    drawGradient = false,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Price & Percent Change
            Column(
                modifier = Modifier.weight(1.3f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "KSh ${String.format("%.2f", stock.currentPrice)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (stock.change >= 0) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = changeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${if (stock.change >= 0) "+" else ""}${String.format("%.2f", stock.change)}%",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = changeColor
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Star watchlist trigger
            IconButton(
                onClick = onFavoriteToggle,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("star_${stock.symbol}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (isFavorite) "Remove from Watchlist" else "Add to Watchlist",
                    tint = if (isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun StockDetailView(
    stock: StockPrice,
    isFavorite: Boolean,
    viewModel: NSEViewModel,
    onBack: () -> Unit
) {
    val changeColor = if (stock.change >= 0) Color(0xFF10B981) else Color(0xFFEF4444)
    val analystState = viewModel.analystState
    val holdings by viewModel.holdings.collectAsState()
    val userHolding = holdings.find { it.symbol == stock.symbol }
    val transactions by viewModel.transactions.collectAsState()

    val stockTransactions = remember(transactions, stock.symbol) {
        transactions.filter { it.symbol == stock.symbol }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Back Navigation Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("detail_back_button")
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Go back")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stock.symbol,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stock.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { viewModel.toggleWatchlist(stock.symbol) },
                    modifier = Modifier.testTag("detail_favorite_button")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Watchlist toggle",
                        tint = if (isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Live Price Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "KSh ${String.format("%.2f", stock.currentPrice)}",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Black
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            // Flashing Pulse Green/Red dot indicating live updates
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(changeColor)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (stock.change >= 0) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = changeColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${if (stock.change >= 0) "+" else ""}${String.format("%.2f", stock.change)}% Today",
                                style = MaterialTheme.typography.titleMedium,
                                color = changeColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "LIVE FEED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // High Resolution Chart Card
        item {
            val timeFrames = listOf("1", "5", "15", "30", "1h", "4h", "1wk")
            val currentTimeFrame = viewModel.selectedTimeFrame
            val filteredHistory = remember(stock.symbol, stock.history, currentTimeFrame) {
                getHistoryForTimeFrame(stock.symbol, stock.history, currentTimeFrame)
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Price History (Candlesticks)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        
                        Text(
                            text = "Interval: ${if (currentTimeFrame.endsWith("h") || currentTimeFrame.endsWith("wk")) currentTimeFrame else "${currentTimeFrame}m"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Timeframe Selector Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        timeFrames.forEach { tf ->
                            val isSelected = tf == currentTimeFrame
                            val textLabel = when (tf) {
                                "1" -> "1m"
                                "5" -> "5m"
                                "15" -> "15m"
                                "30" -> "30m"
                                else -> tf
                            }
                            
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                    .clickable { viewModel.selectedTimeFrame = tf }
                                    .padding(vertical = 6.dp)
                                    .testTag("timeframe_btn_$tf"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = textLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    CandlestickChart(
                        history = filteredHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }

        // Stats Grid Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Trading Metrics",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Daily High",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "KSh ${String.format("%.2f", stock.high)}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column {
                            Text(
                                text = "Daily Low",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "KSh ${String.format("%.2f", stock.low)}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column {
                            Text(
                                text = "Volume",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format("%,d", stock.volume),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Active Position summary and Close Position option
        if (userHolding != null && userHolding.quantity > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.2f)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "YOUR ACTIVE POSITION",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${userHolding.quantity} Shares",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Avg Cost: KSh ${String.format("%.2f", userHolding.avgPrice)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = { viewModel.initiateClosePosition(stock.symbol, userHolding.quantity) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                            modifier = Modifier.testTag("detail_close_position_button"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Close Position", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Trading Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = { viewModel.initiateTrade(stock, isBuy = true) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("detail_buy_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("BUY ${stock.symbol}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }

                Button(
                    onClick = { viewModel.initiateTrade(stock, isBuy = false) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("detail_sell_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SELL ${stock.symbol}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }

        // Stock-specific trade history
        if (stockTransactions.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_detail_trade_history_card"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Your ${stock.symbol} Trade History",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        stockTransactions.take(5).forEachIndexed { index, txn ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .testTag("stock_detail_trade_history_row_${txn.id}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isBuy = txn.type == "BUY"
                                val typeColor = if (isBuy) Color(0xFF10B981) else Color(0xFFEF4444)
                                val dateFormatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
                                val formattedTime = remember(txn.timestamp) { dateFormatter.format(Date(txn.timestamp)) }

                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(typeColor.copy(alpha = 0.15f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = txn.type,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = typeColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${txn.quantity} shares",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        text = formattedTime,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "KSh ${String.format("%,.2f", txn.quantity * txn.price)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "@ KSh ${String.format("%.2f", txn.price)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (index < stockTransactions.take(5).lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Gemini AI Analyst Insights Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Fx AI Analyst",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    AnimatedContent(targetState = analystState, label = "AI State") { state ->
                        when (state) {
                            is GeminiAnalystUiState.Idle -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "Generate instant deep market analysis and trading advice powered by Gemini.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(bottom = 12.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { viewModel.fetchGeminiInsights(stock) },
                                        modifier = Modifier.testTag("generate_insights_button"),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Ask Gemini Analyst")
                                    }
                                }
                            }
                            is GeminiAnalystUiState.Loading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(modifier = Modifier.testTag("gemini_loading"))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Consulting Nairobi trading servers...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            is GeminiAnalystUiState.Success -> {
                                Column {
                                    Text(
                                        text = state.insights,
                                        style = MaterialTheme.typography.bodyMedium,
                                        lineHeight = 20.sp,
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    )
                                    Divider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Regulated by CMA Kenya Guidelines",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        )
                                        Button(
                                            onClick = { viewModel.fetchGeminiInsights(stock) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                                contentColor = MaterialTheme.colorScheme.primary
                                            ),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Recalculate", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                            is GeminiAnalystUiState.Error -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = state.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                    Button(
                                        onClick = { viewModel.fetchGeminiInsights(stock) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Retry Analyst Feed")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getHistoryForTimeFrame(symbol: String, baseHistory: List<Double>, timeFrame: String): List<Double> {
    if (baseHistory.isEmpty()) return emptyList()
    val basePrice = baseHistory.last()
    val count = 20
    val seed = (symbol.hashCode() + timeFrame.hashCode()).toLong()
    val random = java.util.Random(seed)
    val volatility = when (timeFrame) {
        "1" -> 0.001
        "5" -> 0.002
        "15" -> 0.003
        "30" -> 0.005
        "1h" -> 0.008
        "4h" -> 0.015
        "1wk" -> 0.035
        else -> 0.008
    }
    val result = mutableListOf<Double>()
    var currentPrice = basePrice
    for (i in 0 until count) {
        result.add(currentPrice)
        val changePercent = (random.nextDouble() - 0.5) * 2.0 * volatility
        currentPrice *= (1.0 + changePercent)
    }
    val scale = basePrice / result.last()
    return result.map { (it * scale).coerceAtLeast(0.01) }
}
