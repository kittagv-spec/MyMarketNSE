package com.example

import com.example.data.indicators.TechnicalIndicators
import com.example.data.model.OhlcCandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TechnicalIndicatorsTest {

    @Test
    fun computeSma_returnsExpectedWindowAverages() {
        val values = listOf(10.0, 20.0, 30.0, 40.0, 50.0)
        val sma3 = TechnicalIndicators.computeSma(values, 3)
        assertEquals(listOf(null, null, 20.0, 30.0, 40.0), sma3)
    }

    @Test
    fun computeEma_matchesSeedAndContinuity() {
        val values = (1..15).map { it * 10.0 }
        val ema9 = TechnicalIndicators.computeEma(values, 9)
        assertNotNull(ema9[8])
        assertEquals(50.0, ema9[8]!!, 1e-4)
        assertTrue(ema9.last()!! > ema9[8]!!)
    }

    @Test
    fun analyze_computesRsiMacdBollingerSummary() {
        val candles = (1..45).map { idx ->
            val close = 200.0 + idx * 2.5
            OhlcCandle(
                timestampSec = 1_700_000_000L + idx * 86_400L,
                open = close - 1.0,
                high = close + 3.0,
                low = close - 2.0,
                close = close,
                volume = 500_000L
            )
        }
        val result = TechnicalIndicators.analyze(candles)
        assertEquals(45, result.candles.size)
        assertNotNull(result.latestRsi)
        assertTrue(result.latestRsi!! in 50.0..100.0)
        assertNotNull(result.latestMacd)
        assertNotNull(result.latestMacdSignal)
        assertNotNull(result.latestBbPercentB)
        assertTrue(result.periodHigh >= result.periodLow)
    }
}
