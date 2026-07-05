package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.repository.StockPrice
import com.example.ui.components.LiveTickerTape
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiveTickerTapeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun tickerTape_displaysStocksAndHandlesClicks() {
        var clickedSymbol: String? = null
        val testStocks = listOf(
            StockPrice("SCOM", "Safaricom PLC", 15.20, 15.10, 8500000, 15.40, 15.05, listOf(15.0, 15.1, 15.2)),
            StockPrice("EQTY", "Equity Group", 44.50, 44.00, 2100000, 45.00, 43.80, listOf(43.8, 44.2, 44.5))
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                LiveTickerTape(
                    stocks = testStocks,
                    onStockClick = { clickedSymbol = it }
                )
            }
        }

        // Verify live ticker tape container is displayed
        composeTestRule.onNodeWithTag("live_ticker_tape").assertIsDisplayed()

        // Verify "LIVE TICKER" badge is displayed
        composeTestRule.onNodeWithText("LIVE TICKER").assertIsDisplayed()

        // Verify stock ticker items are displayed
        composeTestRule.onNodeWithTag("ticker_item_SCOM").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ticker_item_EQTY").assertIsDisplayed()

        // Verify text content
        composeTestRule.onNodeWithText("SCOM").assertIsDisplayed()
        composeTestRule.onNodeWithText("EQTY").assertIsDisplayed()

        // Perform click and check interaction
        composeTestRule.onNodeWithTag("ticker_item_SCOM").performClick()
        assertEquals("SCOM", clickedSymbol)
    }
}
