package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.StockPrice
import kotlinx.coroutines.delay

@Composable
fun LiveTickerTape(
    stocks: List<StockPrice>,
    onStockClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    
    // Simple auto-scroll simulation: when new prices arrive, we can animate scroll slightly or just keep it user scrollable
    // Let's also create a blinking "LIVE" indicator
    var isIndicatorOn by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            isIndicatorOn = !isIndicatorOn
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_ticker_tape"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        shape = RoundedCornerShape(0.dp) // Flat full width top bar
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live Badge
            Row(
                modifier = Modifier
                    .padding(start = 12.dp, end = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FiberManualRecord,
                    contentDescription = null,
                    tint = if (isIndicatorOn) Color.Red else Color.Red.copy(alpha = 0.3f),
                    modifier = Modifier.size(10.dp)
                )
                Text(
                    text = "LIVE TICKER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.sp
                )
            }

            Spacer(
                modifier = Modifier
                    .width(1.dp)
                    .height(24.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))
            )

            // Horizontal Ticker Row
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stocks.forEach { stock ->
                    TickerItem(
                        stock = stock,
                        onClick = { onStockClick(stock.symbol) }
                    )
                }
            }
        }
    }
}

@Composable
fun TickerItem(
    stock: StockPrice,
    onClick: () -> Unit
) {
    val isPositive = stock.change >= 0
    val changeColor = if (isPositive) Color(0xFF10B981) else Color(0xFFEF4444)
    val formattedPrice = String.format("%.2f", stock.currentPrice)
    val formattedChange = String.format("%.2f", stock.change)

    // Animated content transition for the price fluctuation to flash nicely when updated
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("ticker_item_${stock.symbol}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stock.symbol,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        AnimatedContent(
            targetState = formattedPrice,
            transitionSpec = {
                fadeIn() togetherWith fadeOut()
            },
            label = "price_flash"
        ) { price ->
            Text(
                text = "KSh $price",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isPositive) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = changeColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "${if (isPositive) "+" else ""}$formattedChange%",
                style = MaterialTheme.typography.labelSmall,
                color = changeColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
