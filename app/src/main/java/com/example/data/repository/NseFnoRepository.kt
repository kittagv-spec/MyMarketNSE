package com.example.data.repository

import com.example.data.model.FnoActivitySnapshot
import com.example.data.model.FnoBuildupType
import com.example.data.model.FnoContractActivity
import com.example.data.model.FnoFeedMode
import com.example.data.model.FnoOptionStrikeBar
import com.example.data.model.MarketTrendsSnapshot
import com.example.data.model.StockQuote
import com.example.data.remote.NseUniverse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sqrt

class NseFnoRepository {

    private val cookieStore = ConcurrentHashMap<String, List<Cookie>>()

    private val nseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                    val existing = cookieStore[url.host].orEmpty().associateBy { it.name }.toMutableMap()
                    cookies.forEach { existing[it.name] = it }
                    cookieStore[url.host] = existing.values.toList()
                }

                override fun loadForRequest(url: HttpUrl): List<Cookie> {
                    return cookieStore[url.host].orEmpty()
                }
            })
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchFnoActivity(
        marketSnapshot: MarketTrendsSnapshot,
        benchmarkSymbol: String
    ): FnoActivitySnapshot = withContext(Dispatchers.IO) {
        val normalizedBenchmark = if (benchmarkSymbol.equals("BANKNIFTY", ignoreCase = true)) {
            "BANKNIFTY"
        } else {
            "NIFTY"
        }

        val liveOptionChain = tryFetchNseOptionChain(normalizedBenchmark)
        val liveTopContracts = if (liveOptionChain != null) tryFetchNseTopContracts() else emptyList()

        buildSnapshot(
            marketSnapshot = marketSnapshot,
            benchmarkSymbol = normalizedBenchmark,
            liveOptionChain = liveOptionChain,
            liveTopContracts = liveTopContracts
        )
    }

    internal fun buildSnapshot(
        marketSnapshot: MarketTrendsSnapshot,
        benchmarkSymbol: String,
        liveOptionChain: ParsedOptionChain?,
        liveTopContracts: List<FnoContractActivity>
    ): FnoActivitySnapshot {
        val targetIndexYahoo = if (benchmarkSymbol == "BANKNIFTY") "^NSEBANK" else "^NSEI"
        val benchmarkQuote = marketSnapshot.indices.firstOrNull {
            it.symbol.equals(targetIndexYahoo, ignoreCase = true)
        } ?: marketSnapshot.indices.firstOrNull()

        val vixQuote = marketSnapshot.indices.firstOrNull {
            it.symbol.equals("^INDIAVIX", ignoreCase = true)
        }

        val spot = liveOptionChain?.underlyingValue?.takeIf { it > 0.0 }
            ?: benchmarkQuote?.price
            ?: 0.0
        val vix = vixQuote?.price?.takeIf { it > 0.0 }

        val dailyMovePts = if (spot > 0.0 && vix != null) {
            spot * (vix / 100.0) / sqrt(252.0)
        } else null

        val weeklyMovePts = if (spot > 0.0 && vix != null) {
            spot * (vix / 100.0) / sqrt(52.0)
        } else null

        val underlyingActivities = buildUnderlyingDerivativesActivity(
            equities = marketSnapshot.allStocks,
            vix = vix
        )

        val contracts = if (liveTopContracts.isNotEmpty()) {
            liveTopContracts
        } else {
            underlyingActivities
        }

        val longCount = contracts.count { it.buildup == FnoBuildupType.LONG_BUILDUP }
        val shortCount = contracts.count { it.buildup == FnoBuildupType.SHORT_BUILDUP }
        val coveringCount = contracts.count { it.buildup == FnoBuildupType.SHORT_COVERING }
        val unwindingCount = contracts.count { it.buildup == FnoBuildupType.LONG_UNWINDING }

        return FnoActivitySnapshot(
            feedMode = if (liveOptionChain != null) {
                FnoFeedMode.NSE_OPTION_CHAIN
            } else {
                FnoFeedMode.LIVE_UNDERLYING_DERIVATIVES
            },
            benchmarkSymbol = benchmarkSymbol,
            benchmarkSpot = spot,
            benchmarkChangePct = benchmarkQuote?.changePercent ?: 0.0,
            indiaVix = vix,
            indiaVixChangePct = vixQuote?.changePercent,
            pcrOi = liveOptionChain?.pcrOi,
            maxPainStrike = liveOptionChain?.maxPainStrike,
            callWallStrike = liveOptionChain?.callWallStrike,
            putWallStrike = liveOptionChain?.putWallStrike,
            totalCallOi = liveOptionChain?.totalCallOi,
            totalPutOi = liveOptionChain?.totalPutOi,
            expectedDailyMovePts = dailyMovePts,
            expectedWeeklyMovePts = weeklyMovePts,
            strikeBars = liveOptionChain?.strikeBars.orEmpty(),
            activeContracts = contracts,
            longCount = longCount,
            shortCount = shortCount,
            coveringCount = coveringCount,
            unwindingCount = unwindingCount
        )
    }

    internal fun buildUnderlyingDerivativesActivity(
        equities: List<StockQuote>,
        vix: Double?
    ): List<FnoContractActivity> {
        val fnoEquities = equities.filter { NseUniverse.isFnoEligible(it.symbol) }
        val medianVolume = fnoEquities
            .map { it.volume }
            .filter { it > 0L }
            .sorted()
            .let { if (it.isEmpty()) 1L else it[it.size / 2].coerceAtLeast(1L) }

        return fnoEquities
            .map { quote ->
                val lotSize = NseUniverse.lotSizeFor(quote.symbol)
                val notional = quote.price * lotSize
                val turnover = quote.price * quote.volume.toDouble()
                val daySpan = (quote.dayHigh - quote.dayLow).coerceAtLeast(0.0)
                val rangePos = if (daySpan > 0.0) {
                    ((quote.price - quote.dayLow) / daySpan).coerceIn(0.0, 1.0)
                } else 0.5

                val volRelative = quote.volume.toDouble() / medianVolume.toDouble()
                val buildup = classifyUnderlyingBuildup(
                    changePercent = quote.changePercent,
                    intradayRangePos = rangePos,
                    relativeVolume = volRelative
                )

                FnoContractActivity(
                    symbol = quote.symbol,
                    shortSymbol = quote.shortSymbol,
                    contractLabel = "${quote.shortSymbol} F&O • Lot $lotSize",
                    expiryDate = "Near Month",
                    underlyingPrice = quote.price,
                    changePercent = quote.changePercent,
                    volume = quote.volume,
                    openInterest = null,
                    changeInOiPct = null,
                    lotSize = lotSize,
                    contractNotionalInr = notional,
                    turnoverInr = turnover,
                    intradayRangePos = rangePos,
                    buildup = buildup,
                    impliedVolPct = vix,
                    isLiveOi = false
                )
            }
            .sortedByDescending { it.turnoverInr }
    }

    internal fun classifyUnderlyingBuildup(
        changePercent: Double,
        intradayRangePos: Double,
        relativeVolume: Double
    ): FnoBuildupType {
        return when {
            changePercent >= 0.6 && (relativeVolume >= 0.85 || intradayRangePos >= 0.65) ->
                FnoBuildupType.LONG_BUILDUP
            changePercent <= -0.6 && (relativeVolume >= 0.85 || intradayRangePos <= 0.35) ->
                FnoBuildupType.SHORT_BUILDUP
            changePercent > 0.15 && intradayRangePos >= 0.6 ->
                FnoBuildupType.SHORT_COVERING
            changePercent < -0.15 && intradayRangePos <= 0.4 ->
                FnoBuildupType.LONG_UNWINDING
            else -> FnoBuildupType.NEUTRAL
        }
    }

    private fun warmNseCookiesIfNeeded() {
        val hasCookies = cookieStore["www.nseindia.com"]?.isNotEmpty() == true
        if (hasCookies) return
        try {
            val homeReq = Request.Builder()
                .url("https://www.nseindia.com/option-chain")
                .header("User-Agent", CHROME_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()
            nseClient.newCall(homeReq).execute().close()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private fun tryFetchNseOptionChain(benchmarkSymbol: String): ParsedOptionChain? {
        return try {
            warmNseCookiesIfNeeded()
            val req = Request.Builder()
                .url("https://www.nseindia.com/api/option-chain-indices?symbol=$benchmarkSymbol")
                .header("User-Agent", CHROME_UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Referer", "https://www.nseindia.com/option-chain")
                .get()
                .build()
            nseClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                if (!body.trimStart().startsWith("{")) return null
                parseOptionChainJson(body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun tryFetchNseTopContracts(): List<FnoContractActivity> {
        return try {
            warmNseCookiesIfNeeded()
            val req = Request.Builder()
                .url("https://www.nseindia.com/api/liveEquity-derivatives?index=top20_contracts")
                .header("User-Agent", CHROME_UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Referer", "https://www.nseindia.com/market-data/equity-derivatives-watch")
                .get()
                .build()
            nseClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                if (!body.trimStart().startsWith("{")) return emptyList()
                parseTopContractsJson(body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun parseOptionChainJson(json: String): ParsedOptionChain? {
        val root = JSONObject(json)
        val records = root.optJSONObject("records") ?: return null
        val filtered = root.optJSONObject("filtered")
        val underlyingValue = records.optDouble("underlyingValue", 0.0)
        val dataArray = (filtered?.optJSONArray("data") ?: records.optJSONArray("data")) ?: return null
        if (dataArray.length() == 0) return null

        val allStrikes = mutableListOf<FnoOptionStrikeBar>()
        var totalCeOi = 0L
        var totalPeOi = 0L

        for (i in 0 until dataArray.length()) {
            val row = dataArray.optJSONObject(i) ?: continue
            val strike = row.optDouble("strikePrice", 0.0)
            if (strike <= 0.0) continue

            val ce = row.optJSONObject("CE")
            val pe = row.optJSONObject("PE")
            val ceOi = ce?.optLong("openInterest", 0L) ?: 0L
            val peOi = pe?.optLong("openInterest", 0L) ?: 0L
            val ceChgOi = ce?.optLong("changeinOpenInterest", 0L) ?: 0L
            val peChgOi = pe?.optLong("changeinOpenInterest", 0L) ?: 0L
            val ceIv = ce?.optDouble("impliedVolatility", Double.NaN)?.takeIf { !it.isNaN() && it > 0.0 }
            val peIv = pe?.optDouble("impliedVolatility", Double.NaN)?.takeIf { !it.isNaN() && it > 0.0 }

            totalCeOi += ceOi
            totalPeOi += peOi
            allStrikes += FnoOptionStrikeBar(
                strike = strike,
                callOi = ceOi,
                putOi = peOi,
                callChangeOi = ceChgOi,
                putChangeOi = peChgOi,
                callIv = ceIv,
                putIv = peIv
            )
        }

        if (allStrikes.isEmpty() || (totalCeOi == 0L && totalPeOi == 0L)) return null

        val sortedStrikes = allStrikes.sortedBy { it.strike }
        val atmIdx = if (underlyingValue > 0.0) {
            sortedStrikes.indices.minByOrNull { abs(sortedStrikes[it].strike - underlyingValue) } ?: 0
        } else {
            sortedStrikes.size / 2
        }
        val windowStart = (atmIdx - 4).coerceAtLeast(0)
        val windowEnd = (atmIdx + 5).coerceAtMost(sortedStrikes.size)
        val atmWindow = sortedStrikes.subList(windowStart, windowEnd)

        val callWall = sortedStrikes.maxByOrNull { it.callOi }?.strike
        val putWall = sortedStrikes.maxByOrNull { it.putOi }?.strike
        val pcr = if (totalCeOi > 0L) totalPeOi.toDouble() / totalCeOi.toDouble() else null
        val maxPain = computeMaxPain(atmWindow)

        return ParsedOptionChain(
            underlyingValue = underlyingValue,
            pcrOi = pcr,
            maxPainStrike = maxPain,
            callWallStrike = callWall,
            putWallStrike = putWall,
            totalCallOi = totalCeOi,
            totalPutOi = totalPeOi,
            strikeBars = atmWindow
        )
    }

    private fun computeMaxPain(strikes: List<FnoOptionStrikeBar>): Double? {
        if (strikes.isEmpty()) return null
        return strikes.minByOrNull { candidate ->
            var loss = 0.0
            for (bar in strikes) {
                if (candidate.strike > bar.strike) {
                    loss += (candidate.strike - bar.strike) * bar.callOi.toDouble()
                } else if (candidate.strike < bar.strike) {
                    loss += (bar.strike - candidate.strike) * bar.putOi.toDouble()
                }
            }
            loss
        }?.strike
    }

    private fun parseTopContractsJson(json: String): List<FnoContractActivity> {
        val root = JSONObject(json)
        val data = root.optJSONArray("data") ?: return emptyList()
        val list = mutableListOf<FnoContractActivity>()
        for (i in 0 until minOf(data.length(), 20)) {
            val item = data.optJSONObject(i) ?: continue
            val underlying = item.optString("underlying").ifBlank { continue }
            val yahooSymbol = when (underlying.uppercase()) {
                "NIFTY" -> "^NSEI"
                "BANKNIFTY" -> "^NSEBANK"
                else -> "$underlying.NS"
            }
            val instType = item.optString("instrumentType")
            val strike = item.optDouble("strikePrice", 0.0)
            val optType = item.optString("optionType")
            val expiry = item.optString("expiryDate", "")
            val ltp = item.optDouble("lastPrice", item.optDouble("underlyingValue", 0.0))
            val underlyingSpot = item.optDouble("underlyingValue", ltp)
            val pctChange = item.optDouble("pChange", 0.0)
            val vol = item.optLong("numberOfContractsTraded", 0L)
            val oi = item.optLong("openInterest", 0L).takeIf { it > 0L }
            val chgOi = item.optDouble("changeinOpenInterest", Double.NaN).takeIf { !it.isNaN() }
            val lotSize = NseUniverse.lotSizeFor(yahooSymbol)
            val turnover = item.optDouble("totalTurnover", underlyingSpot * vol.toDouble())
            val label = buildString {
                append(underlying)
                if (strike > 0.0 && optType.isNotBlank() && optType != "-") {
                    append(" ${strike.roundToLong()} $optType")
                } else if (instType.startsWith("FUT")) {
                    append(" FUT")
                }
            }

            val buildup = when {
                pctChange > 0.25 && (chgOi ?: 0.0) > 0.0 -> FnoBuildupType.LONG_BUILDUP
                pctChange < -0.25 && (chgOi ?: 0.0) > 0.0 -> FnoBuildupType.SHORT_BUILDUP
                pctChange > 0.25 && (chgOi ?: 0.0) < 0.0 -> FnoBuildupType.SHORT_COVERING
                pctChange < -0.25 && (chgOi ?: 0.0) < 0.0 -> FnoBuildupType.LONG_UNWINDING
                else -> classifyUnderlyingBuildup(pctChange, 0.5, 1.0)
            }

            list += FnoContractActivity(
                symbol = yahooSymbol,
                shortSymbol = underlying,
                contractLabel = label,
                expiryDate = expiry,
                underlyingPrice = underlyingSpot,
                changePercent = pctChange,
                volume = vol,
                openInterest = oi,
                changeInOiPct = chgOi,
                lotSize = lotSize,
                contractNotionalInr = underlyingSpot * lotSize,
                turnoverInr = turnover,
                intradayRangePos = 0.5,
                buildup = buildup,
                impliedVolPct = null,
                isLiveOi = true
            )
        }
        return list
    }

    data class ParsedOptionChain(
        val underlyingValue: Double,
        val pcrOi: Double?,
        val maxPainStrike: Double?,
        val callWallStrike: Double?,
        val putWallStrike: Double?,
        val totalCallOi: Long?,
        val totalPutOi: Long?,
        val strikeBars: List<FnoOptionStrikeBar>
    )

    companion object {
        private const val CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
