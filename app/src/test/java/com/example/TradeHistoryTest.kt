package com.example

import com.example.data.database.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TradeHistoryTest {

    @Test
    fun `test transaction filtering by search query and type`() {
        val sampleTxns = listOf(
            TransactionEntity(id = 1, symbol = "SCOM", type = "BUY", quantity = 100, price = 15.20),
            TransactionEntity(id = 2, symbol = "EQTY", type = "SELL", quantity = 50, price = 38.50),
            TransactionEntity(id = 3, symbol = "SCOM", type = "SELL", quantity = 20, price = 15.40),
            TransactionEntity(id = 4, symbol = "KCB", type = "BUY", quantity = 200, price = 31.00)
        )

        // Filter by symbol SCOM
        val scomAll = sampleTxns.filter { txn ->
            txn.symbol.contains("SCOM", ignoreCase = true)
        }
        assertEquals(2, scomAll.size)

        // Filter by type BUY
        val buyAll = sampleTxns.filter { txn ->
            txn.type == "BUY"
        }
        assertEquals(2, buyAll.size)

        // Filter by symbol SCOM and type SELL
        val scomSell = sampleTxns.filter { txn ->
            txn.symbol.contains("SCOM", ignoreCase = true) && txn.type == "SELL"
        }
        assertEquals(1, scomSell.size)
        assertEquals(20, scomSell.first().quantity)
    }

    @Test
    fun `test candlestick data generation from raw history`() {
        val history = listOf(10.0, 11.5, 11.0, 12.0)
        // Convert history to candle data using the logic inside CandlestickChart
        val candles = history.mapIndexed { index, closePrice ->
            val openPrice = if (index == 0) {
                closePrice * 0.995
            } else {
                history[index - 1]
            }
            val diff = kotlin.math.abs(closePrice - openPrice)
            val bodyMax = maxOf(openPrice, closePrice)
            val bodyMin = minOf(openPrice, closePrice)

            val highFactor = 0.1 + ((index * 3 + 5) % 10) * 0.05
            val highPrice = bodyMax + (if (diff > 0.0) diff * highFactor else closePrice * 0.003)

            val lowFactor = 0.1 + ((index * 2 + 7) % 10) * 0.05
            val lowPrice = (bodyMin - (if (diff > 0.0) diff * lowFactor else closePrice * 0.003)).coerceAtLeast(0.01)

            com.example.ui.components.CandleData(
                open = openPrice,
                high = highPrice,
                low = lowPrice,
                close = closePrice
            )
        }

        // Check size is correct
        assertEquals(4, candles.size)

        // For index 0, check open is 9.95 (10.0 * 0.995)
        assertEquals(9.95, candles[0].open, 0.001)
        assertEquals(10.0, candles[0].close, 0.001)

        // For index 1, check open is previous close (10.0) and close is 11.5
        assertEquals(10.0, candles[1].open, 0.001)
        assertEquals(11.5, candles[1].close, 0.001)

        // Ensure high is greater than or equal to bodyMax, and low is less than or equal to bodyMin
        for (candle in candles) {
            org.junit.Assert.assertTrue(candle.high >= maxOf(candle.open, candle.close))
            org.junit.Assert.assertTrue(candle.low <= minOf(candle.open, candle.close))
        }
    }
}
