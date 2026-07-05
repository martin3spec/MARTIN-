package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

data class CandleData(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double
)

@Composable
fun CandlestickChart(
    history: List<Double>,
    modifier: Modifier = Modifier
) {
    if (history.size < 2) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Insufficient history data",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    // Convert history closing prices to candle data (open, high, low, close)
    val candles = remember(history) {
        history.mapIndexed { index, closePrice ->
            val openPrice = if (index == 0) {
                closePrice * 0.995
            } else {
                history[index - 1]
            }
            val diff = abs(closePrice - openPrice)
            val bodyMax = maxOf(openPrice, closePrice)
            val bodyMin = minOf(openPrice, closePrice)

            // High wick (always >= bodyMax)
            val highFactor = 0.1 + ((index * 3 + 5) % 10) * 0.05
            val highPrice = bodyMax + (if (diff > 0.0) diff * highFactor else closePrice * 0.003)

            // Low wick (always <= bodyMin)
            val lowFactor = 0.1 + ((index * 2 + 7) % 10) * 0.05
            val lowPrice = (bodyMin - (if (diff > 0.0) diff * lowFactor else closePrice * 0.003)).coerceAtLeast(0.01)

            CandleData(
                open = openPrice,
                high = highPrice,
                low = lowPrice,
                close = closePrice
            )
        }
    }

    val maxPrice = remember(candles) { candles.maxOf { it.high } * 1.01 }
    val minPrice = remember(candles) { candles.minOf { it.low } * 0.99 }
    val priceRange = maxPrice - minPrice

    // Indicators states
    var showZigZag by remember { mutableStateOf(true) }
    var showDeMarker by remember { mutableStateOf(false) }
    var showForceIndex by remember { mutableStateOf(false) }

    // Computations
    val zigZagPoints = remember(candles, showZigZag) {
        if (showZigZag) calculateZigZag(candles, deviationPercent = 1.0) else emptyList()
    }
    val deMarkerValues = remember(candles, showDeMarker) {
        if (showDeMarker) calculateDeMarker(candles, period = 5) else emptyList()
    }
    val forceIndexValues = remember(candles, showForceIndex) {
        if (showForceIndex) calculateForceIndex(candles, period = 3) else emptyList()
    }

    var activeIndex by remember { mutableStateOf<Int?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        // OHLC Panel showing details of the hovered candle or the latest candle
        val displayCandle = if (activeIndex != null && activeIndex!! in candles.indices) {
            candles[activeIndex!!]
        } else {
            candles.last()
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("candlestick_ohlc_panel"),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.Start),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (activeIndex != null) "Selected:" else "Latest Price:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            
            OhlcItem(label = "O", value = displayCandle.open, color = MaterialTheme.colorScheme.onSurface)
            OhlcItem(label = "H", value = displayCandle.high, color = Color(0xFF10B981))
            OhlcItem(label = "L", value = displayCandle.low, color = Color(0xFFEF4444))
            OhlcItem(label = "C", value = displayCandle.close, color = if (displayCandle.close >= displayCandle.open) Color(0xFF10B981) else Color(0xFFEF4444))
        }

        // Indicator Toggle Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IndicatorChip(
                label = "ZigZag",
                isSelected = showZigZag,
                onClick = { showZigZag = !showZigZag },
                activeColor = Color(0xFFF59E0B)
            )
            IndicatorChip(
                label = "DeMarker",
                isSelected = showDeMarker,
                onClick = { showDeMarker = !showDeMarker },
                activeColor = Color(0xFF3B82F6)
            )
            IndicatorChip(
                label = "Force Index",
                isSelected = showForceIndex,
                onClick = { showForceIndex = !showForceIndex },
                activeColor = Color(0xFF8B5CF6)
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val width = constraints.maxWidth.toFloat()
            val height = constraints.maxHeight.toFloat()

            // Leave 60dp on the right for y-axis labels
            val density = LocalDensity.current
            val rightLabelWidthPx = with(density) { 60.dp.toPx() }
            val chartWidth = width - rightLabelWidthPx

            // We can handle gesture input directly on the Box container
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(candles) {
                        detectTapGestures(
                            onPress = { offset ->
                                val slotWidth = chartWidth / candles.size
                                val index = (offset.x / slotWidth).toInt().coerceIn(0, candles.size - 1)
                                activeIndex = index
                                tryAwaitRelease()
                                activeIndex = null
                            }
                        )
                    }
                    .pointerInput(candles) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val slotWidth = chartWidth / candles.size
                                val index = (offset.x / slotWidth).toInt().coerceIn(0, candles.size - 1)
                                activeIndex = index
                            },
                            onDragEnd = {
                                activeIndex = null
                            },
                            onDragCancel = {
                                activeIndex = null
                            },
                            onDrag = { change, _ ->
                                val slotWidth = chartWidth / candles.size
                                val index = (change.position.x / slotWidth).toInt().coerceIn(0, candles.size - 1)
                                activeIndex = index
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Draw "Graphy" Grid paper background
                    val horizGridCount = 10
                    val vertGridCount = 15

                    // Horizontal grid lines
                    for (i in 0..horizGridCount) {
                        val y = height * (i.toFloat() / horizGridCount)
                        drawLine(
                            color = Color.Gray.copy(alpha = 0.07f),
                            start = Offset(0f, y),
                            end = Offset(chartWidth, y),
                            strokeWidth = 1f
                        )
                    }

                    // Vertical grid lines
                    for (i in 0..vertGridCount) {
                        val x = chartWidth * (i.toFloat() / vertGridCount)
                        drawLine(
                            color = Color.Gray.copy(alpha = 0.07f),
                            start = Offset(x, 0f),
                            end = Offset(x, height),
                            strokeWidth = 1f
                        )
                    }

                    // Draw Candlesticks
                    val slotWidth = chartWidth / candles.size
                    val candleWidth = slotWidth * 0.7f
                    val wickWidth = 3f

                    candles.forEachIndexed { index, candle ->
                        val isBullish = candle.close >= candle.open
                        val color = if (isBullish) Color(0xFF10B981) else Color(0xFFEF4444)

                        val centerX = index * slotWidth + slotWidth / 2f
                        
                        // Map values to screen Y coordinates
                        val highY = height - (((candle.high - minPrice) / priceRange) * height).toFloat()
                        val lowY = height - (((candle.low - minPrice) / priceRange) * height).toFloat()
                        val openY = height - (((candle.open - minPrice) / priceRange) * height).toFloat()
                        val closeY = height - (((candle.close - minPrice) / priceRange) * height).toFloat()

                        // 1. Draw Wick (high to low)
                        drawLine(
                            color = color,
                            start = Offset(centerX, highY),
                            end = Offset(centerX, lowY),
                            strokeWidth = wickWidth
                        )

                        // 2. Draw Body
                        val bodyTop = minOf(openY, closeY)
                        val bodyBottom = maxOf(openY, closeY)
                        val bodyHeight = abs(openY - closeY).coerceAtLeast(4f) // Ensure body is always visible even if flat

                        drawRect(
                            color = color,
                            topLeft = Offset(centerX - candleWidth / 2f, bodyTop),
                            size = Size(candleWidth, bodyHeight)
                        )
                    }

                    // Draw ZigZag overlay if active
                    if (showZigZag && zigZagPoints.isNotEmpty()) {
                        val path = Path()
                        zigZagPoints.forEachIndexed { pointIndex, (candleIdx, price) ->
                            val cx = candleIdx * slotWidth + slotWidth / 2f
                            val cy = height - (((price - minPrice) / priceRange) * height).toFloat()
                            if (pointIndex == 0) {
                                path.moveTo(cx, cy)
                            } else {
                                path.lineTo(cx, cy)
                            }
                        }
                        
                        // Draw the ZigZag line
                        drawPath(
                            path = path,
                            color = Color(0xFFF59E0B),
                            style = Stroke(width = 4f, cap = StrokeCap.Round)
                        )

                        // Draw turning points
                        zigZagPoints.forEach { (candleIdx, price) ->
                            val cx = candleIdx * slotWidth + slotWidth / 2f
                            val cy = height - (((price - minPrice) / priceRange) * height).toFloat()
                            drawCircle(
                                color = Color(0xFFF59E0B),
                                radius = 5f,
                                center = Offset(cx, cy)
                            )
                        }
                    }

                    // Draw vertical and horizontal crosshairs if a candle is highlighted
                    activeIndex?.let { activeIdx ->
                        if (activeIdx in candles.indices) {
                            val activeCandle = candles[activeIdx]
                            val centerX = activeIdx * slotWidth + slotWidth / 2f
                            val closeY = height - (((activeCandle.close - minPrice) / priceRange) * height).toFloat()

                            // Vertical highlight line
                            drawLine(
                                color = Color.Gray.copy(alpha = 0.5f),
                                start = Offset(centerX, 0f),
                                end = Offset(centerX, height),
                                strokeWidth = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                            )

                            // Horizontal highlight line
                            drawLine(
                                color = Color.Gray.copy(alpha = 0.5f),
                                start = Offset(0f, closeY),
                                end = Offset(chartWidth, closeY),
                                strokeWidth = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                            )

                            // Circle marker on the close price intersection
                            drawCircle(
                                color = if (activeCandle.close >= activeCandle.open) Color(0xFF10B981) else Color(0xFFEF4444),
                                radius = 8f,
                                center = Offset(centerX, closeY)
                            )
                        }
                    }
                }

                // Y-Axis labels aligned to the right (overlay)
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(60.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    val labelPrices = listOf(maxPrice, maxPrice - priceRange * 0.33, maxPrice - priceRange * 0.66, minPrice)
                    labelPrices.forEach { price ->
                        Text(
                            text = String.format("%.2f", price),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
            }
        }

        // 2. DeMarker Oscillator Sub-chart Pane
        if (showDeMarker && deMarkerValues.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DeMarker (5)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF3B82F6),
                        fontWeight = FontWeight.Bold
                    )
                    val currentDeMVal = if (activeIndex != null && activeIndex!! in deMarkerValues.indices) {
                        deMarkerValues[activeIndex!!]
                    } else {
                        deMarkerValues.lastOrNull() ?: 0.5
                    }
                    Text(
                        text = String.format("%.2f", currentDeMVal),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF3B82F6),
                        fontWeight = FontWeight.Bold
                    )
                }
                
                BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    val pWidth = constraints.maxWidth.toFloat()
                    val pHeight = constraints.maxHeight.toFloat()
                    val pDensity = LocalDensity.current
                    val pRightLabelWidthPx = with(pDensity) { 60.dp.toPx() }
                    val pChartWidth = pWidth - pRightLabelWidthPx

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Draw graphy grid
                        val horizCount = 4
                        for (i in 0..horizCount) {
                            val y = pHeight * (i.toFloat() / horizCount)
                            drawLine(
                                color = Color.Gray.copy(alpha = 0.05f),
                                start = Offset(0f, y),
                                end = Offset(pChartWidth, y),
                                strokeWidth = 1f
                            )
                        }
                        val vertCount = 15
                        for (i in 0..vertCount) {
                            val x = pChartWidth * (i.toFloat() / vertCount)
                            drawLine(
                                color = Color.Gray.copy(alpha = 0.05f),
                                start = Offset(x, 0f),
                                end = Offset(x, pHeight),
                                strokeWidth = 1f
                            )
                        }

                        // Draw 0.3 and 0.7 bounds lines
                        val y30 = pHeight * 0.7f
                        val y70 = pHeight * 0.3f
                        drawLine(
                            color = Color(0xFF10B981).copy(alpha = 0.4f),
                            start = Offset(0f, y30),
                            end = Offset(pChartWidth, y30),
                            strokeWidth = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                        )
                        drawLine(
                            color = Color(0xFFEF4444).copy(alpha = 0.4f),
                            start = Offset(0f, y70),
                            end = Offset(pChartWidth, y70),
                            strokeWidth = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                        )

                        // Draw DeMarker continuous line
                        val slotWidth = pChartWidth / deMarkerValues.size
                        val path = Path()
                        deMarkerValues.forEachIndexed { idx, valAtIdx ->
                            val x = idx * slotWidth + slotWidth / 2f
                            val y = pHeight - (valAtIdx * pHeight).toFloat()
                            if (idx == 0) {
                                path.moveTo(x, y)
                            } else {
                                path.lineTo(x, y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = Color(0xFF3B82F6),
                            style = Stroke(width = 3f, cap = StrokeCap.Round)
                        )

                        // Draw highlight pointer
                        activeIndex?.let { activeIdx ->
                            if (activeIdx in deMarkerValues.indices) {
                                val x = activeIdx * slotWidth + slotWidth / 2f
                                val y = pHeight - (deMarkerValues[activeIdx] * pHeight).toFloat()
                                drawLine(
                                    color = Color.Gray.copy(alpha = 0.4f),
                                    start = Offset(x, 0f),
                                    end = Offset(x, pHeight),
                                    strokeWidth = 1f
                                )
                                drawCircle(
                                    color = Color(0xFF3B82F6),
                                    radius = 5f,
                                    center = Offset(x, y)
                                )
                            }
                        }
                    }

                    // Y-Axis labels for DeMarker
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(60.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text("1.0", style = MaterialTheme.typography.labelSmall, fontSize = 7.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.padding(end = 4.dp))
                        Text("0.7", style = MaterialTheme.typography.labelSmall, fontSize = 7.sp, color = Color(0xFFEF4444).copy(alpha = 0.6f), modifier = Modifier.padding(end = 4.dp))
                        Text("0.3", style = MaterialTheme.typography.labelSmall, fontSize = 7.sp, color = Color(0xFF10B981).copy(alpha = 0.6f), modifier = Modifier.padding(end = 4.dp))
                        Text("0.0", style = MaterialTheme.typography.labelSmall, fontSize = 7.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.padding(end = 4.dp))
                    }
                }
            }
        }

        // 3. Force Index Oscillator Sub-chart Pane
        if (showForceIndex && forceIndexValues.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Force Index (3)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF8B5CF6),
                        fontWeight = FontWeight.Bold
                    )
                    val currentFIVal = if (activeIndex != null && activeIndex!! in forceIndexValues.indices) {
                        forceIndexValues[activeIndex!!]
                    } else {
                        forceIndexValues.lastOrNull() ?: 0.0
                    }
                    Text(
                        text = String.format("%.1f", currentFIVal),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF8B5CF6),
                        fontWeight = FontWeight.Bold
                    )
                }

                val maxFI = remember(forceIndexValues) { maxOf(forceIndexValues.maxOrNull() ?: 1.0, 1.0) }
                val minFI = remember(forceIndexValues) { minOf(forceIndexValues.minOrNull() ?: -1.0, -1.0) }
                val fiRange = maxFI - minFI

                BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    val pWidth = constraints.maxWidth.toFloat()
                    val pHeight = constraints.maxHeight.toFloat()
                    val pDensity = LocalDensity.current
                    val pRightLabelWidthPx = with(pDensity) { 60.dp.toPx() }
                    val pChartWidth = pWidth - pRightLabelWidthPx

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Draw graphy grid
                        val horizCount = 4
                        for (i in 0..horizCount) {
                            val y = pHeight * (i.toFloat() / horizCount)
                            drawLine(
                                color = Color.Gray.copy(alpha = 0.05f),
                                start = Offset(0f, y),
                                end = Offset(pChartWidth, y),
                                strokeWidth = 1f
                            )
                        }
                        val vertCount = 15
                        for (i in 0..vertCount) {
                            val x = pChartWidth * (i.toFloat() / vertCount)
                            drawLine(
                                color = Color.Gray.copy(alpha = 0.05f),
                                start = Offset(x, 0f),
                                end = Offset(x, pHeight),
                                strokeWidth = 1f
                            )
                        }

                        // Zero baseline line
                        val yZero = pHeight - (((0.0 - minFI) / fiRange) * pHeight).toFloat()
                        drawLine(
                            color = Color.Gray.copy(alpha = 0.4f),
                            start = Offset(0f, yZero),
                            end = Offset(pChartWidth, yZero),
                            strokeWidth = 1f
                        )

                        // Draw Force Index continuous line
                        val slotWidth = pChartWidth / forceIndexValues.size
                        val path = Path()
                        forceIndexValues.forEachIndexed { idx, valAtIdx ->
                            val x = idx * slotWidth + slotWidth / 2f
                            val y = pHeight - (((valAtIdx - minFI) / fiRange) * pHeight).toFloat()
                            if (idx == 0) {
                                path.moveTo(x, y)
                            } else {
                                path.lineTo(x, y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = Color(0xFF8B5CF6),
                            style = Stroke(width = 3f, cap = StrokeCap.Round)
                        )

                        // Draw highlight pointer
                        activeIndex?.let { activeIdx ->
                            if (activeIdx in forceIndexValues.indices) {
                                val x = activeIdx * slotWidth + slotWidth / 2f
                                val y = pHeight - (((forceIndexValues[activeIdx] - minFI) / fiRange) * pHeight).toFloat()
                                drawLine(
                                    color = Color.Gray.copy(alpha = 0.4f),
                                    start = Offset(x, 0f),
                                    end = Offset(x, pHeight),
                                    strokeWidth = 1f
                                )
                                drawCircle(
                                    color = Color(0xFF8B5CF6),
                                    radius = 5f,
                                    center = Offset(x, y)
                                )
                            }
                        }
                    }

                    // Y-Axis labels for Force Index
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(60.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(String.format("%.0f", maxFI), style = MaterialTheme.typography.labelSmall, fontSize = 7.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.padding(end = 4.dp))
                        Text("0", style = MaterialTheme.typography.labelSmall, fontSize = 7.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), modifier = Modifier.padding(end = 4.dp))
                        Text(String.format("%.0f", minFI), style = MaterialTheme.typography.labelSmall, fontSize = 7.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.padding(end = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun OhlcItem(
    label: String,
    value: Double,
    color: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(2.dp))
        Text(
            text = String.format("%.2f", value),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun IndicatorChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isSelected) activeColor.copy(alpha = 0.15f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isSelected) activeColor else Color.Gray.copy(alpha = 0.5f))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) activeColor else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

// Indicator Logic

fun calculateZigZag(candles: List<CandleData>, deviationPercent: Double = 1.0): List<Pair<Int, Double>> {
    if (candles.isEmpty()) return emptyList()
    val points = mutableListOf<Pair<Int, Double>>()
    
    var lastValue = candles[0].close
    var lastIdx = 0
    var isSearchingHigh = true
    
    points.add(Pair(0, lastValue))
    
    for (i in 1 until candles.size) {
        val currentHigh = candles[i].high
        val currentLow = candles[i].low
        
        if (isSearchingHigh) {
            if (currentHigh > lastValue) {
                lastValue = currentHigh
                lastIdx = i
            } else if (currentLow < lastValue * (1.0 - deviationPercent / 100.0)) {
                points.add(Pair(lastIdx, lastValue))
                lastValue = currentLow
                lastIdx = i
                isSearchingHigh = false
            }
        } else {
            if (currentLow < lastValue) {
                lastValue = currentLow
                lastIdx = i
            } else if (currentHigh > lastValue * (1.0 + deviationPercent / 100.0)) {
                points.add(Pair(lastIdx, lastValue))
                lastValue = currentHigh
                lastIdx = i
                isSearchingHigh = true
            }
        }
    }
    
    if (points.last().first != candles.lastIndex) {
        points.add(Pair(candles.lastIndex, candles.last().close))
    }
    
    return points
}

fun calculateDeMarker(candles: List<CandleData>, period: Int = 5): List<Double> {
    if (candles.size < 2) return List(candles.size) { 0.5 }
    
    val deM = mutableListOf<Double>()
    val deMax = DoubleArray(candles.size)
    val deMin = DoubleArray(candles.size)
    
    for (i in 1 until candles.size) {
        val highDiff = candles[i].high - candles[i - 1].high
        deMax[i] = if (highDiff > 0) highDiff else 0.0
        
        val lowDiff = candles[i - 1].low - candles[i].low
        deMin[i] = if (lowDiff > 0) lowDiff else 0.0
    }
    
    for (i in candles.indices) {
        if (i < period) {
            deM.add(0.5)
        } else {
            var sumMax = 0.0
            var sumMin = 0.0
            for (j in (i - period + 1)..i) {
                sumMax += deMax[j]
                sumMin += deMin[j]
            }
            val total = sumMax + sumMin
            if (total == 0.0) {
                deM.add(0.5)
            } else {
                deM.add(sumMax / total)
            }
        }
    }
    return deM
}

fun calculateForceIndex(candles: List<CandleData>, period: Int = 3): List<Double> {
    if (candles.size < 2) return List(candles.size) { 0.0 }
    
    val rawFI = DoubleArray(candles.size)
    for (i in 1 until candles.size) {
        val volume = (candles[i].high - candles[i].low) * 1000.0 + 500.0
        rawFI[i] = (candles[i].close - candles[i - 1].close) * volume
    }
    rawFI[0] = 0.0
    
    val smoothedFI = mutableListOf<Double>()
    for (i in candles.indices) {
        if (i < period) {
            smoothedFI.add(rawFI[i])
        } else {
            var sum = 0.0
            for (j in (i - period + 1)..i) {
                sum += rawFI[j]
            }
            smoothedFI.add(sum / period)
        }
    }
    return smoothedFI
}
