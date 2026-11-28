package com.example.data.indicators

import com.example.data.model.OhlcCandle
import com.example.data.model.TechnicalAnalysisResult
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object TechnicalIndicators {

    data class BollingerSeries(
        val upper: List<Double?>,
        val middle: List<Double?>,
        val lower: List<Double?>
    )

    data class MacdSeries(
        val macdLine: List<Double?>,
        val signalLine: List<Double?>,
        val histogram: List<Double?>
    )

    fun computeSma(values: List<Double>, period: Int): List<Double?> {
        if (period <= 0 || values.isEmpty()) return List(values.size) { null }
        val result = MutableList<Double?>(values.size) { null }
        var sum = 0.0
        for (i in values.indices) {
            sum += values[i]
            if (i >= period) sum -= values[i - period]
            if (i >= period - 1) result[i] = sum / period
        }
        return result
    }

    fun computeEma(values: List<Double>, period: Int): List<Double?> {
        if (period <= 0 || values.size < period) return List(values.size) { null }
        val result = MutableList<Double?>(values.size) { null }
        var initialSum = 0.0
        for (i in 0 until period) initialSum += values[i]
        var ema = initialSum / period
        result[period - 1] = ema
        val k = 2.0 / (period + 1.0)
        for (i in period until values.size) {
            ema = values[i] * k + ema * (1.0 - k)
            result[i] = ema
        }
        return result
    }

    fun computeBollingerBands(
        values: List<Double>,
        period: Int = 20,
        stdMultiplier: Double = 2.0
    ): BollingerSeries {
        val middle = computeSma(values, period)
        val upper = MutableList<Double?>(values.size) { null }
        val lower = MutableList<Double?>(values.size) { null }
        for (i in (period - 1) until values.size) {
            val mean = middle[i] ?: continue
            var variance = 0.0
            for (j in (i - period + 1)..i) {
                val diff = values[j] - mean
                variance += diff * diff
            }
            val stdDev = sqrt(variance / period)
            upper[i] = mean + stdMultiplier * stdDev
            lower[i] = mean - stdMultiplier * stdDev
        }
        return BollingerSeries(upper = upper, middle = middle, lower = lower)
    }

    fun computeRsi(values: List<Double>, period: Int = 14): List<Double?> {
        if (values.size <= period) return List(values.size) { null }
        val result = MutableList<Double?>(values.size) { null }
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val delta = values[i] - values[i - 1]
            if (delta >= 0) gainSum += delta else lossSum += -delta
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        result[period] = calcRsiValue(avgGain, avgLoss)

        for (i in (period + 1) until values.size) {
            val delta = values[i] - values[i - 1]
            val gain = max(0.0, delta)
            val loss = max(0.0, -delta)
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
            result[i] = calcRsiValue(avgGain, avgLoss)
        }
        return result
    }

    private fun calcRsiValue(avgGain: Double, avgLoss: Double): Double {
        if (avgLoss == 0.0) return if (avgGain == 0.0) 50.0 else 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    fun computeMacd(
        values: List<Double>,
        fastPeriod: Int = 12,
        slowPeriod: Int = 26,
        signalPeriod: Int = 9
    ): MacdSeries {
        val fast = computeEma(values, fastPeriod)
        val slow = computeEma(values, slowPeriod)
        val macdLine = MutableList<Double?>(values.size) { null }
        val nonNullIndices = mutableListOf<Int>()
        val nonNullMacd = mutableListOf<Double>()

        for (i in values.indices) {
            val f = fast[i]
            val s = slow[i]
            if (f != null && s != null) {
                val m = f - s
                macdLine[i] = m
                nonNullIndices += i
                nonNullMacd += m
            }
        }

        val signalSub = computeEma(nonNullMacd, signalPeriod)
        val signalLine = MutableList<Double?>(values.size) { null }
        val histogram = MutableList<Double?>(values.size) { null }

        for (k in nonNullIndices.indices) {
            val idx = nonNullIndices[k]
            val sig = signalSub[k]
            signalLine[idx] = sig
            if (sig != null) {
                histogram[idx] = (macdLine[idx] ?: 0.0) - sig
            }
        }
        return MacdSeries(macdLine = macdLine, signalLine = signalLine, histogram = histogram)
    }

    fun analyze(candles: List<OhlcCandle>): TechnicalAnalysisResult {
        if (candles.isEmpty()) {
            return TechnicalAnalysisResult(
                candles = emptyList(),
                ema9 = emptyList(),
                ema21 = emptyList(),
                bollingerUpper = emptyList(),
                bollingerMiddle = emptyList(),
                bollingerLower = emptyList(),
                rsi14 = emptyList(),
                macdLine = emptyList(),
                macdSignal = emptyList(),
                macdHistogram = emptyList(),
                periodHigh = 0.0,
                periodLow = 0.0,
                periodReturnPct = 0.0,
                annualizedVolatilityPct = 0.0,
                avgVolume = 0L,
                latestRsi = null,
                latestMacd = null,
                latestMacdSignal = null,
                latestBbPercentB = null,
                trendSignalSummary = "No OHLC candles available"
            )
        }

        val closes = candles.map { it.close }
        val ema9 = computeEma(closes, 9)
        val ema21 = computeEma(closes, 21)
        val bb = computeBollingerBands(closes, 20, 2.0)
        val rsi = computeRsi(closes, 14)
        val macd = computeMacd(closes, 12, 26, 9)

        val periodHigh = candles.maxOf { it.high }
        val periodLow = candles.minOf { it.low }
        val firstClose = candles.first().close
        val lastClose = candles.last().close
        val periodReturnPct = if (firstClose > 0.0) ((lastClose - firstClose) / firstClose) * 100.0 else 0.0

        val logReturns = mutableListOf<Double>()
        for (i in 1 until closes.size) {
            if (closes[i - 1] > 0.0 && closes[i] > 0.0) {
                logReturns += ln(closes[i] / closes[i - 1])
            }
        }
        val annualizedVol = if (logReturns.size >= 2) {
            val mean = logReturns.average()
            val variance = logReturns.sumOf { (it - mean) * (it - mean) } / (logReturns.size - 1)
            sqrt(variance) * sqrt(252.0) * 100.0
        } else 0.0

        val nonZeroVolumes = candles.mapNotNull { c -> c.volume.takeIf { it > 0L } }
        val avgVolume = if (nonZeroVolumes.isNotEmpty()) nonZeroVolumes.average().toLong() else 0L

        val latestRsi = rsi.lastOrNull { it != null }
        val latestMacd = macd.macdLine.lastOrNull { it != null }
        val latestSignal = macd.signalLine.lastOrNull { it != null }
        val latestBbUpper = bb.upper.lastOrNull { it != null }
        val latestBbLower = bb.lower.lastOrNull { it != null }
        val latestBbPercentB = if (latestBbUpper != null && latestBbLower != null && latestBbUpper > latestBbLower) {
            min(1.5, max(-0.5, (lastClose - latestBbLower) / (latestBbUpper - latestBbLower)))
        } else null

        val summary = buildSignalSummary(
            lastClose = lastClose,
            ema9 = ema9.lastOrNull { it != null },
            ema21 = ema21.lastOrNull { it != null },
            rsi = latestRsi,
            macd = latestMacd,
            signal = latestSignal,
            bbPercentB = latestBbPercentB
        )

        return TechnicalAnalysisResult(
            candles = candles,
            ema9 = ema9,
            ema21 = ema21,
            bollingerUpper = bb.upper,
            bollingerMiddle = bb.middle,
            bollingerLower = bb.lower,
            rsi14 = rsi,
            macdLine = macd.macdLine,
            macdSignal = macd.signalLine,
            macdHistogram = macd.histogram,
            periodHigh = periodHigh,
            periodLow = periodLow,
            periodReturnPct = periodReturnPct,
            annualizedVolatilityPct = annualizedVol,
            avgVolume = avgVolume,
            latestRsi = latestRsi,
            latestMacd = latestMacd,
            latestMacdSignal = latestSignal,
            latestBbPercentB = latestBbPercentB,
            trendSignalSummary = summary
        )
    }

    private fun buildSignalSummary(
        lastClose: Double,
        ema9: Double?,
        ema21: Double?,
        rsi: Double?,
        macd: Double?,
        signal: Double?,
        bbPercentB: Double?
    ): String {
        val parts = mutableListOf<String>()
        if (ema9 != null && ema21 != null) {
            parts += when {
                ema9 > ema21 && lastClose > ema9 -> "Bullish EMA Stack"
                ema9 < ema21 && lastClose < ema9 -> "Bearish EMA Stack"
                else -> "EMA Consolidation"
            }
        }
        if (rsi != null) {
            parts += when {
                rsi >= 70.0 -> "RSI Overbought"
                rsi <= 30.0 -> "RSI Oversold"
                rsi >= 55.0 -> "Positive Momentum"
                rsi <= 45.0 -> "Soft Momentum"
                else -> "Neutral RSI"
            }
        }
        if (macd != null && signal != null) {
            parts += if (macd >= signal) "MACD Positive" else "MACD Negative"
        }
        if (bbPercentB != null) {
            parts += when {
                bbPercentB >= 0.85 -> "Upper Band Test"
                bbPercentB <= 0.15 -> "Lower Band Test"
                else -> "Mid-Channel"
            }
        }
        return if (parts.isEmpty()) "Insufficient History" else parts.joinToString(" • ")
    }
}
