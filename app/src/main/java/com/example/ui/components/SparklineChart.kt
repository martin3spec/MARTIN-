package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun SparklineChart(
    history: List<Double>,
    color: Color,
    modifier: Modifier = Modifier,
    drawGradient: Boolean = true
) {
    if (history.size < 2) return

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val maxVal = history.maxOrNull() ?: 1.0
        val minVal = history.minOrNull() ?: 0.0
        val range = if (maxVal - minVal == 0.0) 1.0 else maxVal - minVal

        val points = history.mapIndexed { index, valAtIdx ->
            val x = index * (width / (history.size - 1))
            val y = height - (((valAtIdx - minVal) / range) * height).toFloat()
            Pair(x, y)
        }

        // Create line path
        val path = Path().apply {
            if (points.isNotEmpty()) {
                moveTo(points.first().first, points.first().second)
                for (i in 1 until points.size) {
                    val p = points[i]
                    // We can draw quadratic Bezier lines for smoother curves
                    val prev = points[i - 1]
                    val xc = (prev.first + p.first) / 2
                    val yc = (prev.second + p.second) / 2
                    quadraticTo(prev.first, prev.second, xc, yc)
                }
                lineTo(points.last().first, points.last().second)
            }
        }

        // Draw area gradient under the line
        if (drawGradient && points.isNotEmpty()) {
            val fillPath = Path().apply {
                addPath(path)
                lineTo(points.last().first, height)
                lineTo(points.first().first, height)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        color.copy(alpha = 0.3f),
                        color.copy(alpha = 0.00f)
                    ),
                    startY = 0f,
                    endY = height
                )
            )
        }

        // Draw line stroke
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 3f)
        )
    }
}
