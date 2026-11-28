package com.example.data.ai

import com.example.data.model.AlertConditionType
import com.example.data.model.ChartRange
import com.example.data.model.MarketTrendsSnapshot
import com.example.data.model.StockFundamentals
import com.example.data.model.StockQuote
import com.example.data.model.TechnicalAnalysisResult
import com.example.data.remote.NseUniverse
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class AiStockForecast(
    val outlook: String,
    val confidencePct: Int,
    val horizon: String,
    val projectedTargetLow: Double,
    val projectedTargetHigh: Double,
    val keyDrivers: List<String>,
    val actionableInsight: String,
    val suggestedAlertType: AlertConditionType,
    val suggestedAlertTarget: Double
)

data class AiMarketPulse(
    val marketRegime: String,
    val sentimentScore: Int,
    val executiveBrief: String,
    val leadingSectors: List<String>,
    val riskWatch: String,
    val actionableThemes: List<String>
)

/**
 * On-device quantitative NSE trend & technical intelligence engine.
 * Synthesizes live market breadth, sector momentum, VIX, OHLCV regression,
 * EMA(9/21), MACD(12,26,9), RSI(14), Bollinger Bands(20,2), and fundamentals
 * without requiring any external token or Firebase App Check attestation.
 */
class AiTrendRepository {

    fun predictStockTrend(
        quote: StockQuote,
        range: ChartRange,
        analysis: TechnicalAnalysisResult,
        fundamentals: StockFundamentals?
    ): AiStockForecast {
        val candles = analysis.candles
        val price = quote.price.takeIf { it > 0.0 } ?: candles.lastOrNull()?.close ?: 1.0
        val latestEma9 = analysis.ema9.lastOrNull { it != null }
        val latestEma21 = analysis.ema21.lastOrNull { it != null }
        val latestBbUpper = analysis.bollingerUpper.lastOrNull { it != null }
        val latestBbLower = analysis.bollingerLower.lastOrNull { it != null }
        val latestBbMid = analysis.bollingerMiddle.lastOrNull { it != null }
        val latestRsi = analysis.latestRsi
        val latestMacd = analysis.latestMacd
        val latestSignal = analysis.latestMacdSignal
        val latestHist = analysis.macdHistogram.lastOrNull { it != null }
        val prevHist = analysis.macdHistogram.dropLast(1).lastOrNull { it != null }

        var score = 0.0
        val drivers = mutableListOf<String>()

        // 1. EMA 9 / 21 Trend Alignment
        if (latestEma9 != null && latestEma21 != null) {
            val spreadPct = ((latestEma9 - latestEma21) / latestEma21) * 100.0
            when {
                latestEma9 > latestEma21 && price >= latestEma9 -> {
                    score += 18.0
                    drivers += "Bullish EMA alignment: price (${fmt(price, quote.isIndex)}) holds above EMA(9) ${fmt(latestEma9, quote.isIndex)} & EMA(21) ${fmt(latestEma21, quote.isIndex)} (+${"%.2f".format(Locale.ENGLISH, spreadPct)}%)."
                }
                latestEma9 < latestEma21 && price <= latestEma9 -> {
                    score -= 18.0
                    drivers += "Bearish EMA alignment: price trades below EMA(9) ${fmt(latestEma9, quote.isIndex)} & EMA(21) ${fmt(latestEma21, quote.isIndex)} (${"%.2f".format(Locale.ENGLISH, spreadPct)}%)."
                }
                price > latestEma21 -> {
                    score += 7.0
                    drivers += "Price holds above medium-term EMA(21) support at ${fmt(latestEma21, quote.isIndex)}."
                }
                else -> {
                    score -= 7.0
                    drivers += "Price remains capped below EMA(21) resistance at ${fmt(latestEma21, quote.isIndex)}."
                }
            }
        }

        // 2. MACD(12,26,9) Momentum & Histogram Slope
        if (latestMacd != null && latestSignal != null && latestHist != null) {
            val expanding = prevHist != null && abs(latestHist) > abs(prevHist)
            when {
                latestHist > 0.0 -> {
                    score += if (expanding) 16.0 else 10.0
                    drivers += "MACD bullish (${"%.2f".format(Locale.ENGLISH, latestMacd)} vs signal ${"%.2f".format(Locale.ENGLISH, latestSignal)}); histogram ${if (expanding) "expanding" else "positive"} at +${"%.2f".format(Locale.ENGLISH, latestHist)}."
                }
                latestHist < 0.0 -> {
                    score -= if (expanding) 16.0 else 10.0
                    drivers += "MACD bearish (${"%.2f".format(Locale.ENGLISH, latestMacd)} vs signal ${"%.2f".format(Locale.ENGLISH, latestSignal)}); histogram at ${"%.2f".format(Locale.ENGLISH, latestHist)}."
                }
            }
        }

        // 3. RSI(14) Momentum & Mean-Reversion Extremes
        if (latestRsi != null) {
            when {
                latestRsi >= 72.0 -> {
                    score -= 6.0
                    drivers += "RSI(14) overbought at ${"%.1f".format(Locale.ENGLISH, latestRsi)} — elevated pullback/consolidation risk."
                }
                latestRsi in 55.0..71.99 -> {
                    score += 12.0
                    drivers += "RSI(14) shows healthy upward momentum at ${"%.1f".format(Locale.ENGLISH, latestRsi)} without extreme overextension."
                }
                latestRsi <= 28.0 -> {
                    score += 6.0
                    drivers += "RSI(14) oversold at ${"%.1f".format(Locale.ENGLISH, latestRsi)} — near-term relief bounce zone."
                }
                latestRsi in 28.01..45.0 -> {
                    score -= 12.0
                    drivers += "RSI(14) reflects weak momentum at ${"%.1f".format(Locale.ENGLISH, latestRsi)}."
                }
                else -> {
                    drivers += "RSI(14) neutral at ${"%.1f".format(Locale.ENGLISH, latestRsi)}."
                }
            }
        }

        // 4. Bollinger Bands(20,2) %B & Recent Regression Slope
        val bbPctB = analysis.latestBbPercentB
        if (bbPctB != null && latestBbUpper != null && latestBbLower != null) {
            val pctLabel = "${(bbPctB * 100.0).roundToInt()}%"
            when {
                bbPctB >= 0.85 -> {
                    score += 6.0
                    drivers += "Trading near upper Bollinger Band (${fmt(latestBbUpper, quote.isIndex)}, %B $pctLabel) — strong trend or upper-band resistance."
                }
                bbPctB <= 0.15 -> {
                    score -= 6.0
                    drivers += "Testing lower Bollinger Band (${fmt(latestBbLower, quote.isIndex)}, %B $pctLabel) — stretched downside."
                }
                else -> {
                    drivers += "Bollinger %B at $pctLabel inside ${fmt(latestBbLower, quote.isIndex)}–${fmt(latestBbUpper, quote.isIndex)} envelope."
                }
            }
        }

        val regressionSlopePct = computeNormalizedSlopePct(candles.takeLast(15).map { it.close })
        if (abs(regressionSlopePct) >= 0.15) {
            score += (regressionSlopePct * 8.0).coerceIn(-12.0, 12.0)
        }

        // 5. Volume & Valuation Context
        if (analysis.avgVolume > 0L && quote.volume > 0L) {
            val volRatio = quote.volume.toDouble() / analysis.avgVolume.toDouble()
            if (volRatio >= 1.25) {
                val boost = if (quote.changePercent >= 0.0) 6.0 else -6.0
                score += boost
                drivers += "Volume surge (${"%.2f".format(Locale.ENGLISH, volRatio)}x avg) confirms ${if (quote.changePercent >= 0) "buying" else "selling"} conviction."
            }
        }
        if (fundamentals != null && (fundamentals.trailingPe != null || fundamentals.roePct != null)) {
            val pePart = fundamentals.trailingPe?.let { "P/E ${"%.1f".format(Locale.ENGLISH, it)}x" }
            val roePart = fundamentals.roePct?.let { "ROE ${"%.1f".format(Locale.ENGLISH, it)}%" }
            val betaPart = fundamentals.beta?.let { "Beta ${"%.2f".format(Locale.ENGLISH, it)}" }
            val parts = listOfNotNull(pePart, roePart, betaPart)
            if (parts.isNotEmpty()) {
                drivers += "Fundamentals (${fundamentals.sector}): ${parts.joinToString(" • ")}."
            }
        }

        val outlook = when {
            score >= 12.0 -> "BULLISH"
            score <= -12.0 -> "BEARISH"
            else -> "NEUTRAL"
        }

        val confidencePct = (50.0 + min(42.0, abs(score) * 0.85)).roundToInt().coerceIn(48, 92)

        // Volatility-scaled 5-session corridor grounded in Bollinger & recent swings
        val fiveSessionSigma = ((analysis.annualizedVolatilityPct.coerceIn(10.0, 75.0)) / 100.0) * sqrt(5.0 / 252.0)
        val recentCloses = candles.takeLast(20)
        val swingLow = recentCloses.minOfOrNull { it.low }?.takeIf { it > 0.0 } ?: (price * (1.0 - fiveSessionSigma))
        val swingHigh = recentCloses.maxOfOrNull { it.high }?.takeIf { it > 0.0 } ?: (price * (1.0 + fiveSessionSigma))

        val rawSupport = listOfNotNull(
            latestBbLower,
            latestEma21?.takeIf { it < price },
            swingLow,
            price * (1.0 - fiveSessionSigma * 1.15)
        ).filter { it > 0.0 && it < price }
            .maxOrNull() ?: (price * (1.0 - fiveSessionSigma.coerceAtLeast(0.02)))

        val rawTarget = listOfNotNull(
            latestBbUpper,
            swingHigh.takeIf { it > price },
            price * (1.0 + fiveSessionSigma * 1.35)
        ).filter { it > price }
            .minOrNull() ?: (price * (1.0 + fiveSessionSigma.coerceAtLeast(0.025)))

        val targetLow = min(rawSupport, price * 0.992)
        val targetHigh = max(rawTarget, price * 1.008)

        val horizon = when (range) {
            ChartRange.ONE_DAY, ChartRange.ONE_WEEK -> "2-5 Trading Sessions"
            ChartRange.ONE_MONTH, ChartRange.THREE_MONTHS -> "5-10 Trading Sessions"
            else -> "2-4 Weeks"
        }

        val (suggestedType, suggestedTarget) = when {
            latestRsi != null && latestRsi >= 68.0 -> AlertConditionType.RSI_OVERBOUGHT to 75.0
            latestRsi != null && latestRsi <= 33.0 -> AlertConditionType.RSI_OVERSOLD to 28.0
            outlook == "BEARISH" -> AlertConditionType.PRICE_BELOW to roundTwo(targetLow)
            else -> AlertConditionType.PRICE_ABOVE to roundTwo(targetHigh)
        }

        val actionableInsight = buildStockInsight(
            symbol = quote.shortSymbol,
            outlook = outlook,
            price = price,
            support = targetLow,
            resistance = targetHigh,
            rsi = latestRsi,
            bbMid = latestBbMid,
            isIndex = quote.isIndex
        )

        return AiStockForecast(
            outlook = outlook,
            confidencePct = confidencePct,
            horizon = horizon,
            projectedTargetLow = roundTwo(targetLow),
            projectedTargetHigh = roundTwo(targetHigh),
            keyDrivers = drivers.take(4),
            actionableInsight = actionableInsight,
            suggestedAlertType = suggestedType,
            suggestedAlertTarget = suggestedTarget
        )
    }

    fun analyzeMarketPulse(snapshot: MarketTrendsSnapshot): AiMarketPulse {
        val nifty = snapshot.indices.firstOrNull { it.symbol.equals("^NSEI", ignoreCase = true) }
        val bankNifty = snapshot.indices.firstOrNull { it.symbol.equals("^NSEBANK", ignoreCase = true) }
        val vix = snapshot.indices.firstOrNull { it.symbol.equals("^INDIAVIX", ignoreCase = true) }

        val totalTracked = (snapshot.advancingCount + snapshot.decliningCount).coerceAtLeast(1)
        val advRatio = snapshot.advancingCount.toDouble() / totalTracked.toDouble()

        val niftyPct = nifty?.changePercent ?: 0.0
        val bankPct = bankNifty?.changePercent ?: 0.0
        val positiveSectorsCount = snapshot.sectorPerformance.count { it.avgChangePercent > 0.0 }
        val sectorPosRatio = if (snapshot.sectorPerformance.isNotEmpty()) {
            positiveSectorsCount.toDouble() / snapshot.sectorPerformance.size.toDouble()
        } else 0.5

        var sentiment = 50.0
        sentiment += (advRatio - 0.5) * 44.0
        sentiment += (niftyPct * 7.0).coerceIn(-16.0, 16.0)
        sentiment += (bankPct * 4.0).coerceIn(-10.0, 10.0)
        sentiment += (sectorPosRatio - 0.5) * 16.0
        if (vix != null) {
            if (vix.price >= 20.0) sentiment -= 8.0
            else if (vix.price <= 13.5) sentiment += 4.0
            if (vix.changePercent >= 4.0) sentiment -= 6.0
        }

        val score = sentiment.roundToInt().coerceIn(8, 95)

        val regime = when {
            score >= 62 && advRatio >= 0.55 -> "RISK_ON"
            score <= 38 || (vix != null && vix.price >= 21.0 && niftyPct < -0.5) -> "RISK_OFF"
            score in 39..48 || (vix != null && vix.changePercent > 4.0) -> "CAUTIOUS"
            else -> "CONSOLIDATING"
        }

        val sortedSectors = snapshot.sectorPerformance.sortedByDescending { it.avgChangePercent }
        val leadingSectors = sortedSectors
            .filter { it.avgChangePercent > 0.0 }
            .ifEmpty { sortedSectors }
            .take(3)
            .map { "${it.sector} (${formatSignedPct(it.avgChangePercent)})" }

        val laggingSector = sortedSectors.lastOrNull()
        val topGainer = snapshot.topGainers.firstOrNull()
        val topLoser = snapshot.topLosers.firstOrNull()
        val mostActive = snapshot.mostActive.firstOrNull()

        val niftySummary = nifty?.let {
            "Nifty 50 at ${fmt(it.price, isIndex = true)} (${formatSignedPct(it.changePercent)})"
        } ?: "NSE equities"

        val vixSummary = vix?.let {
            "India VIX stands at ${"%.2f".format(Locale.ENGLISH, it.price)} (${formatSignedPct(it.changePercent)})."
        } ?: ""

        val executiveBrief = "$niftySummary with ${snapshot.advancingCount} advancing vs ${snapshot.decliningCount} declining stocks across tracked Nifty heavyweights. $vixSummary".trim()

        val riskWatch = buildString {
            if (vix != null && vix.changePercent >= 3.0) {
                append("Volatility spike: India VIX up ${formatSignedPct(vix.changePercent)} to ${"%.2f".format(Locale.ENGLISH, vix.price)}. ")
            }
            if (laggingSector != null && laggingSector.avgChangePercent < 0.0) {
                append("${laggingSector.sector} sector lagging at ${formatSignedPct(laggingSector.avgChangePercent)}")
                if (topLoser != null) {
                    append(" (${topLoser.shortSymbol} ${formatSignedPct(topLoser.changePercent)}).")
                } else {
                    append(".")
                }
            } else if (topLoser != null) {
                append("Watch downside follow-through in ${topLoser.shortSymbol} (${formatSignedPct(topLoser.changePercent)}).")
            } else {
                append("Monitor intraday Nifty support and volume breadth for reversal signals.")
            }
        }.trim()

        val themes = mutableListOf<String>()
        if (topGainer != null) {
            themes += "Momentum leader: ${topGainer.shortSymbol} (${topGainer.sector}) up ${formatSignedPct(topGainer.changePercent)}."
        }
        if (sortedSectors.isNotEmpty()) {
            val topSec = sortedSectors.first()
            themes += "Sector rotation: ${topSec.sector} leads with ${formatSignedPct(topSec.avgChangePercent)} average move across ${topSec.stockCount} stocks."
        }
        if (mostActive != null) {
            themes += "Volume focus: ${mostActive.shortSymbol} leads liquidity (${formatSignedPct(mostActive.changePercent)}); align entries with RSI(14) & Bollinger bands."
        }

        return AiMarketPulse(
            marketRegime = regime,
            sentimentScore = score,
            executiveBrief = executiveBrief,
            leadingSectors = leadingSectors,
            riskWatch = riskWatch,
            actionableThemes = themes
        )
    }

    private fun computeNormalizedSlopePct(closes: List<Double>): Double {
        if (closes.size < 4) return 0.0
        val n = closes.size.toDouble()
        val meanX = (n - 1.0) / 2.0
        val meanY = closes.average().takeIf { it > 0.0 } ?: return 0.0
        var num = 0.0
        var den = 0.0
        closes.forEachIndexed { i, y ->
            val dx = i - meanX
            num += dx * (y - meanY)
            den += dx * dx
        }
        if (den == 0.0) return 0.0
        val slopePerBar = num / den
        return (slopePerBar / meanY) * 100.0
    }

    private fun buildStockInsight(
        symbol: String,
        outlook: String,
        price: Double,
        support: Double,
        resistance: Double,
        rsi: Double?,
        bbMid: Double?,
        isIndex: Boolean
    ): String {
        val supStr = fmt(support, isIndex)
        val resStr = fmt(resistance, isIndex)
        return when (outlook) {
            "BULLISH" -> {
                if (rsi != null && rsi >= 70.0) {
                    "$symbol shows strong upward trend but RSI is stretched; watch for pullbacks toward $supStr before chasing resistance near $resStr."
                } else {
                    "$symbol maintains bullish trend confluence; holding support at $supStr keeps upside open toward $resStr."
                }
            }
            "BEARISH" -> {
                if (rsi != null && rsi <= 30.0) {
                    "$symbol is in oversold territory with downside pressure; wait for stabilization above $supStr or a reclaim of ${bbMid?.let { fmt(it, isIndex) } ?: resStr}."
                } else {
                    "$symbol faces overhead supply below ${bbMid?.let { fmt(it, isIndex) } ?: resStr}; monitor key support at $supStr for breakdown risk."
                }
            }
            else -> {
                "$symbol is consolidating inside the $supStr–$resStr corridor (spot ${fmt(price, isIndex)}); watch for a volume-backed break above $resStr or below $supStr."
            }
        }
    }

    private fun fmt(value: Double, isIndex: Boolean): String {
        val prefix = if (isIndex) "" else "₹"
        return "$prefix${"%.2f".format(Locale.ENGLISH, value)}"
    }

    private fun formatSignedPct(value: Double): String {
        val sign = if (value >= 0.0) "+" else "-"
        return "$sign${"%.2f".format(Locale.ENGLISH, abs(value))}%"
    }

    private fun roundTwo(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}
