package com.example

import com.example.data.ai.AiTrendRepository
import com.example.data.indicators.TechnicalIndicators
import com.example.data.model.ChartRange
import com.example.data.model.MarketTrendsSnapshot
import com.example.data.model.OhlcCandle
import com.example.data.model.SectorTrend
import com.example.data.model.StockQuote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuantitativeTrendEngineTest {

    private val engine = AiTrendRepository()

    private fun sampleQuote(
        symbol: String,
        shortSymbol: String,
        sector: String,
        price: Double,
        changePct: Double,
        volume: Long = 2_000_000L,
        isIndex: Boolean = false
    ) = StockQuote(
        symbol = symbol,
        shortSymbol = shortSymbol,
        companyName = shortSymbol,
        sector = sector,
        price = price,
        previousClose = price / (1.0 + changePct / 100.0),
        change = price - (price / (1.0 + changePct / 100.0)),
        changePercent = changePct,
        dayHigh = price * 1.01,
        dayLow = price * 0.99,
        fiftyTwoWeekHigh = price * 1.2,
        fiftyTwoWeekLow = price * 0.8,
        volume = volume,
        isIndex = isIndex
    )

    @Test
    fun analyzeMarketPulse_bullishBreadthProducesRiskOn() {
        val stocks = (1..20).map { i ->
            sampleQuote("S$i.NS", "S$i", if (i % 2 == 0) "IT" else "Banking", 1000.0 + i, 1.4)
        }
        val snapshot = MarketTrendsSnapshot(
            indices = listOf(
                sampleQuote("^NSEI", "NIFTY 50", "Index", 24500.0, 1.25, isIndex = true),
                sampleQuote("^NSEBANK", "BANK NIFTY", "Banking", 52100.0, 1.1, isIndex = true),
                sampleQuote("^INDIAVIX", "INDIA VIX", "Volatility", 12.8, -4.5, isIndex = true)
            ),
            allStocks = stocks,
            topGainers = stocks.take(5),
            topLosers = emptyList(),
            mostActive = stocks.take(5),
            advancingCount = 18,
            decliningCount = 2,
            sectorPerformance = listOf(
                SectorTrend("IT", 1.8, 10),
                SectorTrend("Banking", 1.2, 10)
            )
        )

        val pulse = engine.analyzeMarketPulse(snapshot)
        assertEquals("RISK_ON", pulse.marketRegime)
        assertTrue(pulse.sentimentScore in 65..95)
        assertTrue(pulse.leadingSectors.isNotEmpty())
        assertTrue(pulse.executiveBrief.contains("Nifty 50"))
    }

    @Test
    fun analyzeMarketPulse_bearishBreadthAndHighVixProducesRiskOff() {
        val stocks = (1..20).map { i ->
            sampleQuote("B$i.NS", "B$i", "Metals", 500.0 + i, -2.1)
        }
        val snapshot = MarketTrendsSnapshot(
            indices = listOf(
                sampleQuote("^NSEI", "NIFTY 50", "Index", 23200.0, -1.6, isIndex = true),
                sampleQuote("^NSEBANK", "BANK NIFTY", "Banking", 49500.0, -1.9, isIndex = true),
                sampleQuote("^INDIAVIX", "INDIA VIX", "Volatility", 22.4, 8.5, isIndex = true)
            ),
            allStocks = stocks,
            topGainers = emptyList(),
            topLosers = stocks.take(5),
            mostActive = stocks.take(5),
            advancingCount = 2,
            decliningCount = 18,
            sectorPerformance = listOf(
                SectorTrend("Metals", -2.4, 10),
                SectorTrend("Banking", -1.9, 10)
            )
        )

        val pulse = engine.analyzeMarketPulse(snapshot)
        assertEquals("RISK_OFF", pulse.marketRegime)
        assertTrue(pulse.sentimentScore in 8..38)
        assertTrue(pulse.riskWatch.contains("VIX") || pulse.riskWatch.contains("lagging"))
    }

    @Test
    fun predictStockTrend_uptrendYieldsBullishAndValidTargets() {
        val candles = (1..40).map { i ->
            val base = 1000.0 + i * 6.0
            OhlcCandle(
                timestampSec = 1_700_000_000L + i * 86_400L,
                open = base - 2.0,
                high = base + 5.0,
                low = base - 4.0,
                close = base,
                volume = 1_000_000L
            )
        }
        val analysis = TechnicalIndicators.analyze(candles)
        val quote = sampleQuote("RELIANCE.NS", "RELIANCE", "Energy", candles.last().close, 1.2)

        val forecast = engine.predictStockTrend(quote, ChartRange.THREE_MONTHS, analysis, null)
        assertEquals("BULLISH", forecast.outlook)
        assertTrue(forecast.confidencePct in 48..92)
        assertTrue(forecast.projectedTargetLow < quote.price)
        assertTrue(forecast.projectedTargetHigh > quote.price)
        assertTrue(forecast.keyDrivers.isNotEmpty())
    }
}
