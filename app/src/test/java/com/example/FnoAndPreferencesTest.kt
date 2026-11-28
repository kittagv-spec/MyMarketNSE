package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.FnoBuildupType
import com.example.data.model.FnoFeedMode
import com.example.data.model.MarketTrendsSnapshot
import com.example.data.model.NseStockMeta
import com.example.data.model.SectorTrend
import com.example.data.model.StockQuote
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.preferences.ThemePreference
import com.example.data.remote.NseUniverse
import com.example.data.remote.YahooChartMeta
import com.example.data.remote.YahooChartResult
import com.example.data.remote.YahooIndicators
import com.example.data.remote.YahooQuoteItem
import com.example.data.remote.YahooQuoteSeries
import com.example.data.repository.NseFnoRepository
import com.example.data.repository.NseMarketRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FnoAndPreferencesTest {

    private val repo = NseFnoRepository()
    private val marketRepo = NseMarketRepository()

    private fun quote(
        symbol: String,
        shortSymbol: String,
        price: Double,
        changePct: Double,
        volume: Long,
        dayLow: Double = price * 0.99,
        dayHigh: Double = price * 1.01,
        isIndex: Boolean = false
    ) = StockQuote(
        symbol = symbol,
        shortSymbol = shortSymbol,
        companyName = shortSymbol,
        sector = "Banking",
        price = price,
        previousClose = price / (1.0 + changePct / 100.0),
        change = price - (price / (1.0 + changePct / 100.0)),
        changePercent = changePct,
        dayHigh = dayHigh,
        dayLow = dayLow,
        fiftyTwoWeekHigh = price * 1.15,
        fiftyTwoWeekLow = price * 0.85,
        volume = volume,
        isIndex = isIndex
    )

    @Test
    fun parseOptionChainJson_computesPcrWallsAndMaxPain() {
        val sampleJson = """
            {
              "records": {
                "underlyingValue": 24510.0,
                "data": [
                  {
                    "strikePrice": 24400,
                    "CE": { "openInterest": 120000, "changeinOpenInterest": 1000, "impliedVolatility": 13.2 },
                    "PE": { "openInterest": 450000, "changeinOpenInterest": 25000, "impliedVolatility": 14.1 }
                  },
                  {
                    "strikePrice": 24500,
                    "CE": { "openInterest": 300000, "changeinOpenInterest": 15000, "impliedVolatility": 12.8 },
                    "PE": { "openInterest": 350000, "changeinOpenInterest": 12000, "impliedVolatility": 13.4 }
                  },
                  {
                    "strikePrice": 24600,
                    "CE": { "openInterest": 600000, "changeinOpenInterest": 40000, "impliedVolatility": 12.5 },
                    "PE": { "openInterest": 150000, "changeinOpenInterest": -5000, "impliedVolatility": 13.9 }
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = repo.parseOptionChainJson(sampleJson)
        assertNotNull(parsed)
        parsed!!
        assertEquals(24510.0, parsed.underlyingValue, 0.01)
        assertEquals(24600.0, parsed.callWallStrike!!, 0.01)
        assertEquals(24400.0, parsed.putWallStrike!!, 0.01)
        assertEquals(24500.0, parsed.maxPainStrike!!, 0.01)
        assertTrue(parsed.pcrOi!! in 0.92..0.94)
        assertEquals(3, parsed.strikeBars.size)
    }

    @Test
    fun buildSnapshot_usesLiveUnderlyingAndVixWhenOptionChainUnavailable() {
        val stocks = listOf(
            quote("RELIANCE.NS", "RELIANCE", 1300.0, 2.2, 12_000_000L, dayLow = 1270.0, dayHigh = 1305.0),
            quote("HDFCBANK.NS", "HDFCBANK", 1720.0, -1.8, 18_000_000L, dayLow = 1715.0, dayHigh = 1755.0),
            quote("SBIN.NS", "SBIN", 815.0, 0.4, 8_000_000L, dayLow = 805.0, dayHigh = 816.0)
        )
        val marketSnapshot = MarketTrendsSnapshot(
            indices = listOf(
                quote("^NSEI", "NIFTY 50", 24500.0, 0.75, 0L, isIndex = true),
                quote("^NSEBANK", "BANK NIFTY", 52200.0, 0.45, 0L, isIndex = true),
                quote("^INDIAVIX", "INDIA VIX", 14.2, -3.0, 0L, isIndex = true)
            ),
            allStocks = stocks,
            topGainers = stocks.take(1),
            topLosers = stocks.drop(1).take(1),
            mostActive = stocks,
            advancingCount = 2,
            decliningCount = 1,
            sectorPerformance = listOf(SectorTrend("Banking", -0.7, 2))
        )

        val fno = repo.buildSnapshot(
            marketSnapshot = marketSnapshot,
            benchmarkSymbol = "NIFTY",
            liveOptionChain = null,
            liveTopContracts = emptyList()
        )

        assertEquals(FnoFeedMode.LIVE_UNDERLYING_DERIVATIVES, fno.feedMode)
        assertEquals(24500.0, fno.benchmarkSpot, 0.01)
        assertNotNull(fno.expectedDailyMovePts)
        assertNotNull(fno.expectedWeeklyMovePts)
        assertTrue(fno.expectedWeeklyMovePts!! > fno.expectedDailyMovePts!!)
        assertEquals(3, fno.activeContracts.size)
        val reliance = fno.activeContracts.first { it.shortSymbol == "RELIANCE" }
        assertEquals(NseUniverse.lotSizeFor("RELIANCE.NS"), reliance.lotSize)
        assertEquals(FnoBuildupType.LONG_BUILDUP, reliance.buildup)
        val hdfc = fno.activeContracts.first { it.shortSymbol == "HDFCBANK" }
        assertEquals(FnoBuildupType.SHORT_BUILDUP, hdfc.buildup)
    }

    @Test
    fun appPreferencesRepository_persistsThemeAndFnoSwitches() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = AppPreferencesRepository(context)

        prefsRepo.setThemePreference(ThemePreference.LIGHT)
        assertEquals(ThemePreference.LIGHT, prefsRepo.preferences.value.themePreference)

        prefsRepo.toggleDarkLight(currentlyDark = false)
        assertEquals(ThemePreference.DARK, prefsRepo.preferences.value.themePreference)

        prefsRepo.setShowFnoActivities(false)
        assertFalse(prefsRepo.preferences.value.showFnoActivities)

        val reloaded = AppPreferencesRepository(context)
        assertEquals(ThemePreference.DARK, reloaded.preferences.value.themePreference)
        assertFalse(reloaded.preferences.value.showFnoActivities)
    }

    @Test
    fun buildMarketTrendsSnapshot_strictlyFiltersGainersAndLosers() {
        val quotes = listOf(
            quote("^NSEI", "NIFTY 50", 24500.0, 0.5, 0L, isIndex = true),
            quote("TRENT.NS", "TRENT", 6200.0, 3.4, 2_000_000L),
            quote("BEL.NS", "BEL", 310.0, 1.8, 15_000_000L),
            quote("ITC.NS", "ITC", 480.0, 0.0, 10_000_000L),
            quote("TCS.NS", "TCS", 4100.0, -0.9, 3_000_000L),
            quote("INFY.NS", "INFY", 1850.0, -2.5, 5_000_000L)
        )

        val snapshot = marketRepo.buildMarketTrendsSnapshot(quotes)

        assertEquals(listOf("TRENT", "BEL"), snapshot.topGainers.map { it.shortSymbol })
        assertTrue(snapshot.topGainers.all { it.changePercent > 0.0 })

        assertEquals(listOf("INFY", "TCS"), snapshot.topLosers.map { it.shortSymbol })
        assertTrue(snapshot.topLosers.all { it.changePercent < 0.0 })
        assertEquals(2, snapshot.advancingCount)
        assertEquals(2, snapshot.decliningCount)
    }

    @Test
    fun mergeQuoteSources_prefersOfficialAndBatchAndFallsBackToDailyClose() {
        val meta = NseStockMeta("RELIANCE.NS", "RELIANCE", "Reliance Industries Ltd", "Energy")
        val chart = YahooChartResult(
            meta = YahooChartMeta(
                symbol = "RELIANCE.NS",
                regularMarketPrice = 1326.0,
                chartPreviousClose = 1326.0
            ),
            indicators = YahooIndicators(
                quote = listOf(YahooQuoteSeries(close = listOf(1310.0, 1320.0, 1326.0)))
            )
        )

        // When chartPreviousClose is stale (= currentPrice), dailyPriorClose gives accurate change%
        val fallbackQuote = marketRepo.mergeQuoteSources(
            meta = meta,
            nseOfficial = null,
            yahooBatch = null,
            chartResult = chart,
            dailyPriorClose = 1300.0
        )!!
        assertEquals(1300.0, fallbackQuote.previousClose, 0.01)
        assertEquals(2.0, fallbackQuote.changePercent, 0.01)
        assertEquals(3, fallbackQuote.sparklineCloses.size)

        // When Yahoo v7 batch quote is present, use its authoritative changePercent + chart sparkline
        val batchQuote = marketRepo.mergeQuoteSources(
            meta = meta,
            nseOfficial = null,
            yahooBatch = YahooQuoteItem(
                symbol = "RELIANCE.NS",
                regularMarketPrice = 1339.0,
                regularMarketPreviousClose = 1300.0,
                regularMarketChange = 39.0,
                regularMarketChangePercent = 3.0
            ),
            chartResult = chart,
            dailyPriorClose = null
        )!!
        assertEquals(1339.0, batchQuote.price, 0.01)
        assertEquals(3.0, batchQuote.changePercent, 0.01)
        assertEquals(3, batchQuote.sparklineCloses.size)

        // Verify NSE index constituent JSON parser
        val nseJson = """
            {
              "data": [
                { "symbol": "NIFTY 50", "lastPrice": 24500.0, "previousClose": 24400.0, "change": 100.0, "pChange": 0.41, "dayHigh": 24550.0, "dayLow": 24380.0 },
                { "symbol": "BEL", "lastPrice": 315.0, "previousClose": 300.0, "change": 15.0, "pChange": 5.0, "dayHigh": 318.0, "dayLow": 302.0, "totalTradedVolume": 22000000 }
              ]
            }
        """.trimIndent()
        val parsedNse = marketRepo.parseNseIndexFeedJson(nseJson)
        assertEquals(5.0, parsedNse["BEL.NS"]!!.changePercent, 0.01)
        assertEquals(24500.0, parsedNse["^NSEI"]!!.lastPrice, 0.01)
    }

    @Test
    fun parseNseVariationsJson_prefersAllSecOverNifty50() {
        val variationsGainersJson = """
            {
              "NIFTY": {
                "data": [
                  { "symbol": "TCS", "series": "EQ", "ltp": 4040.0, "prev_price": 4000.0, "perChange": 1.0, "high_price": 4050.0, "low_price": 3990.0, "trade_quantity": 1200000 }
                ]
              },
              "allSec": {
                "data": [
                  { "symbol": "MAZDOCK", "series": "EQ", "ltp": 4620.0, "prev_price": 4200.0, "perChange": 10.0, "high_price": 4650.0, "low_price": 4210.0, "trade_quantity": 5500000 },
                  { "symbol": "COCHINSHIP", "series": "EQ", "ltp": 1712.0, "prev_price": 1600.0, "perChange": 7.0, "high_price": 1720.0, "low_price": 1605.0, "trade_quantity": 4200000 },
                  { "symbol": "BADROW", "series": "EQ", "ltp": 98.0, "prev_price": 100.0, "perChange": -2.0 }
                ]
              }
            }
        """.trimIndent()

        val allNseGainers = marketRepo.parseNseVariationsJson(variationsGainersJson, expectPositive = true)
        assertEquals(listOf("MAZDOCK.NS", "COCHINSHIP.NS"), allNseGainers.map { it.symbol })
        assertEquals(10.0, allNseGainers.first().changePercent, 0.01)

        val variationsLosersJson = """
            {
              "allSec": {
                "data": [
                  { "symbol": "KAYNES", "series": "EQ", "ltp": 4500.0, "prev_price": 5000.0, "perChange": -10.0, "high_price": 4950.0, "low_price": 4480.0, "trade_quantity": 1800000 }
                ]
              }
            }
        """.trimIndent()
        val allNseLosers = marketRepo.parseNseVariationsJson(variationsLosersJson, expectPositive = false)
        assertEquals(listOf("KAYNES.NS"), allNseLosers.map { it.symbol })
        assertEquals(-10.0, allNseLosers.first().changePercent, 0.01)

        val activeJson = """
            {
              "data": [
                { "symbol": "DIXON", "lastPrice": 15200.0, "previousClose": 14800.0, "pChange": 2.7, "quantityTraded": 950000 }
              ]
            }
        """.trimIndent()
        val active = marketRepo.parseNseMostActiveJson(activeJson)
        assertEquals(1, active.size)
        assertEquals("DIXON.NS", active.first().symbol)
        assertEquals(950000L, active.first().volume)
    }
}
