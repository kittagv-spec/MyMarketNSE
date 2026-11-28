package com.example

import com.example.data.model.PortfolioHolding
import com.example.data.model.StockQuote
import com.example.ui.viewmodel.PortfolioValuationCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class PortfolioValuationTest {

    @Test
    fun compute_calculatesMarketValuePnlAndAllocations() {
        val holdings = listOf(
            PortfolioHolding(
                id = "TCS_NS",
                userId = "u1",
                symbol = "TCS.NS",
                displayName = "Tata Consultancy Services",
                sector = "IT",
                quantity = 10.0,
                avgBuyPrice = 3500.0
            ),
            PortfolioHolding(
                id = "INFY_NS",
                userId = "u1",
                symbol = "INFY.NS",
                displayName = "Infosys",
                sector = "IT",
                quantity = 20.0,
                avgBuyPrice = 1500.0
            )
        )

        val quotes = mapOf(
            "TCS.NS" to StockQuote(
                symbol = "TCS.NS",
                shortSymbol = "TCS",
                companyName = "TCS",
                sector = "IT",
                price = 4000.0,
                previousClose = 3900.0,
                change = 100.0,
                changePercent = 2.56,
                dayHigh = 4020.0,
                dayLow = 3920.0,
                fiftyTwoWeekHigh = 4200.0,
                fiftyTwoWeekLow = 3300.0,
                volume = 1_000_000L
            ),
            "INFY.NS" to StockQuote(
                symbol = "INFY.NS",
                shortSymbol = "INFY",
                companyName = "Infosys",
                sector = "IT",
                price = 1800.0,
                previousClose = 1820.0,
                change = -20.0,
                changePercent = -1.10,
                dayHigh = 1830.0,
                dayLow = 1790.0,
                fiftyTwoWeekHigh = 1900.0,
                fiftyTwoWeekLow = 1350.0,
                volume = 1_500_000L
            )
        )

        val summary = PortfolioValuationCalculator.compute(holdings, quotes)
        assertEquals(2, summary.holdingsCount)
        assertEquals(76_000.0, summary.totalMarketValue, 1e-2)
        assertEquals(65_000.0, summary.totalInvestedValue, 1e-2)
        assertEquals(11_000.0, summary.totalProfitLossAmount, 1e-2)
        assertEquals((11_000.0 / 65_000.0) * 100.0, summary.totalProfitLossPercent, 1e-2)
        assertEquals(600.0, summary.todayProfitLossAmount, 1e-2)

        val tcs = summary.holdings.first { it.holding.symbol == "TCS.NS" }
        assertEquals((40_000.0 / 76_000.0) * 100.0, tcs.allocationPercent, 1e-2)
    }

    @Test
    fun compute_handlesMissingCostBasisGracefully() {
        val holdings = listOf(
            PortfolioHolding(
                id = "SBIN_NS",
                userId = "u1",
                symbol = "SBIN.NS",
                displayName = "State Bank of India",
                sector = "Banking",
                quantity = 50.0,
                avgBuyPrice = 0.0
            )
        )
        val quotes = mapOf(
            "SBIN.NS" to StockQuote(
                symbol = "SBIN.NS",
                shortSymbol = "SBIN",
                companyName = "SBI",
                sector = "Banking",
                price = 800.0,
                previousClose = 790.0,
                change = 10.0,
                changePercent = 1.26,
                dayHigh = 805.0,
                dayLow = 788.0,
                fiftyTwoWeekHigh = 900.0,
                fiftyTwoWeekLow = 600.0,
                volume = 5_000_000L
            )
        )

        val summary = PortfolioValuationCalculator.compute(holdings, quotes)
        assertEquals(40_000.0, summary.totalMarketValue, 1e-2)
        assertEquals(0.0, summary.totalInvestedValue, 1e-2)
        assertEquals(0.0, summary.totalProfitLossAmount, 1e-2)
        assertEquals(500.0, summary.todayProfitLossAmount, 1e-2)
    }
}
