package com.example.data.repository

import com.example.data.indicators.TechnicalIndicators
import com.example.data.model.ChartRange
import com.example.data.model.MarketTrendsSnapshot
import com.example.data.model.NseStockMeta
import com.example.data.model.OhlcCandle
import com.example.data.model.SearchStockResult
import com.example.data.model.SectorTrend
import com.example.data.model.StockFundamentals
import com.example.data.model.StockQuote
import com.example.data.model.TechnicalAnalysisResult
import com.example.data.remote.NseApiClient
import com.example.data.remote.NseUniverse
import com.example.data.remote.YahooChartResponse
import com.example.data.remote.YahooChartResult
import com.example.data.remote.YahooQuoteItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class NseMarketRepository {

    private val semaphore = Semaphore(8)
    private val nseWarmMutex = Mutex()
    private val nseCookieStore = ConcurrentHashMap<String, List<Cookie>>()

    private val nseHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                    val existing = nseCookieStore[url.host].orEmpty().associateBy { it.name }.toMutableMap()
                    cookies.forEach { existing[it.name] = it }
                    nseCookieStore[url.host] = existing.values.toList()
                }

                override fun loadForRequest(url: HttpUrl): List<Cookie> {
                    return nseCookieStore[url.host].orEmpty()
                }
            })
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private suspend fun fetchChartWithFallback(
        symbol: String,
        range: String,
        interval: String
    ): YahooChartResponse {
        return try {
            NseApiClient.primaryService.getChart(
                symbol = symbol,
                range = range,
                interval = interval
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            NseApiClient.fallbackService.getChart(
                symbol = symbol,
                range = range,
                interval = interval
            )
        }
    }

    suspend fun fetchMarketTrends(): Result<MarketTrendsSnapshot> = withContext(Dispatchers.IO) {
        try {
            val allTrackedMeta = NseUniverse.indices + NseUniverse.trackedEquities
            val trackedSymbols = allTrackedMeta.map { it.symbol }

            val snapshot = coroutineScope {
                val nseBroadDeferred = async { tryFetchNseBroadIndexFeed() }
                val nseGainersDeferred = async { tryFetchNseMarketVariations(isGainers = true) }
                val nseLosersDeferred = async { tryFetchNseMarketVariations(isGainers = false) }
                val nseActiveDeferred = async { tryFetchNseMostActiveSecurities() }

                val yahooGainersDeferred = async { tryFetchYahooNsiScreener(ScreenerMode.GAINERS) }
                val yahooLosersDeferred = async { tryFetchYahooNsiScreener(ScreenerMode.LOSERS) }
                val yahooActiveDeferred = async { tryFetchYahooNsiScreener(ScreenerMode.MOST_ACTIVE) }

                val batchYahooDeferred = async { tryFetchBatchYahooQuotes(trackedSymbols) }

                val nseBroadMap = nseBroadDeferred.await()
                val nseGainersRaw = nseGainersDeferred.await()
                val nseLosersRaw = nseLosersDeferred.await()
                val nseActiveRaw = nseActiveDeferred.await()

                val yahooGainersRaw = yahooGainersDeferred.await()
                val yahooLosersRaw = yahooLosersDeferred.await()
                val yahooActiveRaw = yahooActiveDeferred.await()

                val batchYahooMap = batchYahooDeferred.await().toMutableMap()

                // Enrich any All-NSE symbols returned by NSE variations/active feeds that aren't in tracked batch
                val extraMoverSymbols = (nseGainersRaw + nseLosersRaw + nseActiveRaw + nseBroadMap.values)
                    .map { it.symbol.uppercase() }
                    .distinct()
                    .filter { it !in batchYahooMap && it != "^NSEI" }
                    .take(100)

                if (extraMoverSymbols.isNotEmpty()) {
                    batchYahooMap.putAll(tryFetchBatchYahooQuotes(extraMoverSymbols))
                }

                // Fallback chart fetches if batch Yahoo quotes completely failed
                val fallbackChartMap = if (batchYahooMap.isEmpty()) {
                    allTrackedMeta.take(54).map { meta ->
                        async {
                            semaphore.withPermit {
                                meta.symbol.uppercase() to tryFetchChartResult(meta.symbol, "1d", "15m")
                            }
                        }
                    }.awaitAll().toMap()
                } else {
                    emptyMap()
                }

                // Build index quotes + broad equity pool
                val mergedEquityMap = LinkedHashMap<String, StockQuote>()
                val indices = mutableListOf<StockQuote>()

                NseUniverse.indices.forEach { meta ->
                    val key = meta.symbol.uppercase()
                    val quote = mergeQuoteSources(
                        meta = meta,
                        nseOfficial = nseBroadMap[key],
                        yahooBatch = batchYahooMap[key],
                        chartResult = fallbackChartMap[key]
                    )
                    if (quote != null) indices += quote
                }

                // First populate from NSE Broad feed (e.g., NIFTY 500)
                nseBroadMap.values
                    .filterNot { it.symbol.startsWith("^") }
                    .forEach { nseItem ->
                        val meta = metaForSymbol(nseItem.symbol, batchYahooMap[nseItem.symbol.uppercase()])
                        mergeQuoteSources(
                            meta = meta,
                            nseOfficial = nseItem,
                            yahooBatch = batchYahooMap[nseItem.symbol.uppercase()],
                            chartResult = null
                        )?.let { mergedEquityMap[it.symbol.uppercase()] = it }
                    }

                // Add tracked universe equities (preserving NSE official feed where present)
                NseUniverse.trackedEquities.forEach { meta ->
                    val key = meta.symbol.uppercase()
                    if (!mergedEquityMap.containsKey(key)) {
                        val chartRes = fallbackChartMap[key]
                        val needsDaily = batchYahooMap[key]?.regularMarketPreviousClose == null &&
                            chartRes != null &&
                            chartRes.meta?.regularMarketPreviousClose == null &&
                            chartRes.meta?.previousClose == null
                        val dailyPrev = if (needsDaily) {
                            semaphore.withPermit { fetchPriorDailyClose(meta.symbol) }
                        } else null

                        mergeQuoteSources(
                            meta = meta,
                            nseOfficial = null,
                            yahooBatch = batchYahooMap[key],
                            chartResult = chartRes,
                            dailyPriorClose = dailyPrev
                        )?.let { mergedEquityMap[key] = it }
                    }
                }

                // Merge Yahoo NSI screener items into equity pool
                val yahooGainerQuotes = yahooGainersRaw.mapNotNull { item ->
                    val sym = item.symbol?.trim()?.uppercase() ?: return@mapNotNull null
                    if (!sym.endsWith(".NS")) return@mapNotNull null
                    val meta = metaForSymbol(sym, item)
                    mergeQuoteSources(meta = meta, nseOfficial = null, yahooBatch = item, chartResult = null)
                        ?.also { mergedEquityMap.putIfAbsent(sym, it) }
                }
                val yahooLoserQuotes = yahooLosersRaw.mapNotNull { item ->
                    val sym = item.symbol?.trim()?.uppercase() ?: return@mapNotNull null
                    if (!sym.endsWith(".NS")) return@mapNotNull null
                    val meta = metaForSymbol(sym, item)
                    mergeQuoteSources(meta = meta, nseOfficial = null, yahooBatch = item, chartResult = null)
                        ?.also { mergedEquityMap.putIfAbsent(sym, it) }
                }
                val yahooActiveQuotes = yahooActiveRaw.mapNotNull { item ->
                    val sym = item.symbol?.trim()?.uppercase() ?: return@mapNotNull null
                    if (!sym.endsWith(".NS")) return@mapNotNull null
                    val meta = metaForSymbol(sym, item)
                    mergeQuoteSources(meta = meta, nseOfficial = null, yahooBatch = item, chartResult = null)
                        ?.also { mergedEquityMap.putIfAbsent(sym, it) }
                }

                // Convert NSE official all-securities gainers/losers/active into enriched StockQuotes
                val nseGainerQuotes = nseGainersRaw.mapNotNull { nseItem ->
                    val key = nseItem.symbol.uppercase()
                    val meta = metaForSymbol(key, batchYahooMap[key])
                    mergeQuoteSources(meta = meta, nseOfficial = nseItem, yahooBatch = batchYahooMap[key], chartResult = null)
                        ?.also { mergedEquityMap[key] = it }
                }
                val nseLoserQuotes = nseLosersRaw.mapNotNull { nseItem ->
                    val key = nseItem.symbol.uppercase()
                    val meta = metaForSymbol(key, batchYahooMap[key])
                    mergeQuoteSources(meta = meta, nseOfficial = nseItem, yahooBatch = batchYahooMap[key], chartResult = null)
                        ?.also { mergedEquityMap[key] = it }
                }
                val nseActiveQuotes = nseActiveRaw.mapNotNull { nseItem ->
                    val key = nseItem.symbol.uppercase()
                    val meta = metaForSymbol(key, batchYahooMap[key])
                    mergeQuoteSources(meta = meta, nseOfficial = nseItem, yahooBatch = batchYahooMap[key], chartResult = null)
                        ?.also { mergedEquityMap.putIfAbsent(key, it) }
                }

                val hasNseAllMovers = nseGainerQuotes.isNotEmpty() || nseLoserQuotes.isNotEmpty() || nseBroadMap.size > 60
                val hasYahooAllMovers = yahooGainerQuotes.isNotEmpty() || yahooLoserQuotes.isNotEmpty()
                val scopeLabel = when {
                    hasNseAllMovers -> "All NSE Securities"
                    hasYahooAllMovers -> "All NSE (Market Screener)"
                    else -> "NSE Broad (${mergedEquityMap.size} Stocks)"
                }

                // Priority: Official All-NSE -> Yahoo NSI Market Screener -> Broad Equity Universe
                val rawGainers = when {
                    nseGainerQuotes.isNotEmpty() -> nseGainerQuotes
                    yahooGainerQuotes.isNotEmpty() -> yahooGainerQuotes
                    else -> mergedEquityMap.values.toList()
                }
                val rawLosers = when {
                    nseLoserQuotes.isNotEmpty() -> nseLoserQuotes
                    yahooLoserQuotes.isNotEmpty() -> yahooLoserQuotes
                    else -> mergedEquityMap.values.toList()
                }
                val rawActive = when {
                    nseActiveQuotes.isNotEmpty() -> nseActiveQuotes
                    yahooActiveQuotes.isNotEmpty() -> yahooActiveQuotes
                    else -> mergedEquityMap.values.toList()
                }

                val topGainers = rawGainers
                    .filter { it.changePercent > 0.0 }
                    .distinctBy { it.symbol.uppercase() }
                    .sortedByDescending { it.changePercent }
                    .take(15)
                val topLosers = rawLosers
                    .filter { it.changePercent < 0.0 }
                    .distinctBy { it.symbol.uppercase() }
                    .sortedBy { it.changePercent }
                    .take(15)
                val mostActive = rawActive
                    .distinctBy { it.symbol.uppercase() }
                    .sortedByDescending { it.price * it.volume.toDouble() }
                    .take(15)

                // Fetch intraday 1d/15m sparklines for visible indices & top movers cleanly in parallel
                val sparklineSymbols = (indices.map { it.symbol } +
                    topGainers.map { it.symbol } +
                    topLosers.map { it.symbol } +
                    mostActive.map { it.symbol })
                    .distinct()
                    .filter { sym ->
                        val existing = fallbackChartMap[sym.uppercase()]
                        existing == null
                    }

                val sparklineMap = sparklineSymbols.map { sym ->
                    async {
                        semaphore.withPermit {
                            val closes = tryFetchChartResult(sym, "1d", "15m")
                                ?.indicators?.quote?.firstOrNull()?.close?.filterNotNull()
                                ?.takeLast(24)
                                .orEmpty()
                            sym.uppercase() to closes
                        }
                    }
                }.awaitAll().toMap()

                fun attachSparkline(q: StockQuote): StockQuote {
                    if (q.sparklineCloses.size >= 2) return q
                    val spark = sparklineMap[q.symbol.uppercase()].orEmpty()
                    return if (spark.size >= 2) q.copy(sparklineCloses = spark) else q
                }

                val enrichedIndices = indices.map(::attachSparkline)
                val enrichedGainers = topGainers.map(::attachSparkline)
                val enrichedLosers = topLosers.map(::attachSparkline)
                val enrichedActive = mostActive.map(::attachSparkline)
                val enrichedAll = mergedEquityMap.values
                    .map(::attachSparkline)
                    .sortedByDescending { it.changePercent }

                buildMarketTrendsSnapshot(
                    indices = enrichedIndices,
                    equities = enrichedAll,
                    topGainersOverride = enrichedGainers,
                    topLosersOverride = enrichedLosers,
                    mostActiveOverride = enrichedActive,
                    marketScopeLabel = scopeLabel
                )
            }

            if (snapshot.indices.isEmpty() && snapshot.allStocks.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Unable to reach live NSE market feeds. Check your internet connection.")
                )
            }

            Result.success(snapshot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun buildMarketTrendsSnapshot(
        quotes: List<StockQuote>,
        marketScopeLabel: String = "All NSE Equities"
    ): MarketTrendsSnapshot {
        val indexSymbols = NseUniverse.indices.map { it.symbol.uppercase() }.toSet()
        val indices = quotes.filter { it.isIndex || it.symbol.uppercase() in indexSymbols }
        val equities = quotes.filterNot { it.isIndex || it.symbol.uppercase() in indexSymbols }
        return buildMarketTrendsSnapshot(
            indices = indices,
            equities = equities,
            marketScopeLabel = marketScopeLabel
        )
    }

    private fun buildMarketTrendsSnapshot(
        indices: List<StockQuote>,
        equities: List<StockQuote>,
        topGainersOverride: List<StockQuote>? = null,
        topLosersOverride: List<StockQuote>? = null,
        mostActiveOverride: List<StockQuote>? = null,
        marketScopeLabel: String = "All NSE Equities"
    ): MarketTrendsSnapshot {
        val gainers = (topGainersOverride ?: equities)
            .filter { it.changePercent > 0.0 }
            .sortedByDescending { it.changePercent }
            .take(15)
        val losers = (topLosersOverride ?: equities)
            .filter { it.changePercent < 0.0 }
            .sortedBy { it.changePercent }
            .take(15)
        val mostActive = (mostActiveOverride ?: equities)
            .sortedByDescending { it.price * it.volume.toDouble() }
            .take(15)
        val advancing = equities.count { it.changePercent > 0.0 }
        val declining = equities.count { it.changePercent < 0.0 }

        val sectorPerformance = equities
            .groupBy { it.sector }
            .map { (sector, list) ->
                SectorTrend(
                    sector = sector,
                    avgChangePercent = list.map { it.changePercent }.average(),
                    stockCount = list.size
                )
            }
            .sortedByDescending { it.avgChangePercent }

        return MarketTrendsSnapshot(
            indices = indices,
            allStocks = equities.sortedByDescending { it.changePercent },
            topGainers = gainers,
            topLosers = losers,
            mostActive = mostActive,
            advancingCount = advancing,
            decliningCount = declining,
            sectorPerformance = sectorPerformance,
            fetchedAtMillis = System.currentTimeMillis(),
            marketScopeLabel = marketScopeLabel
        )
    }

    suspend fun fetchQuotesForSymbols(symbols: List<String>): Map<String, StockQuote> =
        withContext(Dispatchers.IO) {
            val distinct = symbols.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (distinct.isEmpty()) return@withContext emptyMap()

            coroutineScope {
                val nseDeferred = async {
                    if (distinct.any { it.endsWith(".NS", ignoreCase = true) || it == "^NSEI" }) {
                        tryFetchNseBroadIndexFeed()
                    } else emptyMap()
                }
                val batchYahooDeferred = async { tryFetchBatchYahooQuotes(distinct) }
                val chartDeferred = distinct.map { sym ->
                    async {
                        semaphore.withPermit {
                            sym to tryFetchChartResult(sym, "1d", "15m")
                        }
                    }
                }

                val nseOfficialMap = nseDeferred.await()
                val batchYahooMap = batchYahooDeferred.await()
                val chartResultsMap = chartDeferred.awaitAll().toMap()

                distinct.map { sym ->
                    async {
                        val key = sym.uppercase()
                        val meta = metaForSymbol(sym, batchYahooMap[key])
                        val nseQuote = nseOfficialMap[key]
                        val yahooBatch = batchYahooMap[key]
                        val chartResult = chartResultsMap[sym]

                        val needsDailyCloseCheck = nseQuote == null &&
                            yahooBatch?.regularMarketPreviousClose == null &&
                            chartResult?.meta?.regularMarketPreviousClose == null &&
                            chartResult?.meta?.previousClose == null

                        val dailyPrevClose = if (needsDailyCloseCheck) {
                            semaphore.withPermit { fetchPriorDailyClose(sym) }
                        } else null

                        val quote = mergeQuoteSources(
                            meta = meta,
                            nseOfficial = nseQuote,
                            yahooBatch = yahooBatch,
                            chartResult = chartResult,
                            dailyPriorClose = dailyPrevClose
                        )
                        if (quote != null) sym to quote else null
                    }
                }.awaitAll().filterNotNull().toMap()
            }
        }

    suspend fun fetchHistoricalAnalysis(
        symbol: String,
        range: ChartRange
    ): Result<Pair<StockQuote, TechnicalAnalysisResult>> = withContext(Dispatchers.IO) {
        try {
            val response = fetchChartWithFallback(symbol, range.apiRange, range.apiInterval)
            val result = response.chart?.result?.firstOrNull()
                ?: return@withContext Result.failure(
                    IllegalStateException(
                        response.chart?.error?.description ?: "No chart data returned for $symbol"
                    )
                )
            val batchYahoo = tryFetchBatchYahooQuotes(listOf(symbol))[symbol.uppercase()]
            val meta = metaForSymbol(
                symbol = symbol,
                yahooItem = batchYahoo,
                fallbackCompanyName = result.meta?.longName ?: result.meta?.shortName
            )
            val dailyPrior = if (
                batchYahoo?.regularMarketPreviousClose == null &&
                result.meta?.regularMarketPreviousClose == null &&
                result.meta?.previousClose == null
            ) {
                fetchPriorDailyClose(symbol)
            } else null

            val quote = mergeQuoteSources(
                meta = meta,
                nseOfficial = null,
                yahooBatch = batchYahoo,
                chartResult = result,
                dailyPriorClose = dailyPrior
            ) ?: return@withContext Result.failure(IllegalStateException("Missing price metadata for $symbol"))
            val candles = parseCandles(result)
            val analysis = TechnicalIndicators.analyze(candles)
            Result.success(quote to analysis)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchFundamentals(symbol: String, fallbackQuote: StockQuote? = null): StockFundamentals? =
        withContext(Dispatchers.IO) {
            try {
                val crumb = NseApiClient.fetchOrGetCrumb()
                val summary = try {
                    NseApiClient.primaryService.getQuoteSummary(symbol = symbol, crumb = crumb)
                } catch (_: Exception) {
                    NseApiClient.fallbackService.getQuoteSummary(symbol = symbol, crumb = crumb)
                }
                val res = summary.quoteSummary?.result?.firstOrNull() ?: return@withContext null
                val meta = NseUniverse.findMeta(symbol)
                val profile = res.assetProfile
                val detail = res.summaryDetail
                val stats = res.defaultKeyStatistics
                val fin = res.financialData
                val price = res.price

                StockFundamentals(
                    symbol = symbol,
                    sector = profile?.sector?.takeIf { it.isNotBlank() } ?: meta?.sector ?: fallbackQuote?.sector ?: "NSE",
                    industry = profile?.industry ?: "NSE Listed Equity",
                    marketCapInr = detail?.marketCap?.raw ?: price?.marketCap?.raw,
                    trailingPe = detail?.trailingPE?.raw,
                    forwardPe = detail?.forwardPE?.raw,
                    priceToBook = stats?.priceToBook?.raw,
                    bookValue = stats?.bookValue?.raw,
                    epsTtm = stats?.trailingEps?.raw,
                    dividendYieldPct = detail?.dividendYield?.raw?.let { it * 100.0 },
                    beta = detail?.beta?.raw,
                    roePct = fin?.returnOnEquity?.raw?.let { it * 100.0 },
                    debtToEquity = fin?.debtToEquity?.raw,
                    profitMarginPct = fin?.profitMargins?.raw?.let { it * 100.0 },
                    revenueGrowthPct = fin?.revenueGrowth?.raw?.let { it * 100.0 },
                    fiftyTwoWeekHigh = detail?.fiftyTwoWeekHigh?.raw ?: fallbackQuote?.fiftyTwoWeekHigh,
                    fiftyTwoWeekLow = detail?.fiftyTwoWeekLow?.raw ?: fallbackQuote?.fiftyTwoWeekLow,
                    avgVolume10Day = detail?.averageVolume10days?.raw?.toLong(),
                    businessSummary = profile?.longBusinessSummary
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    suspend fun fetchLatestRsi14(symbol: String): Double? = withContext(Dispatchers.IO) {
        try {
            val response = fetchChartWithFallback(symbol, ChartRange.THREE_MONTHS.apiRange, ChartRange.THREE_MONTHS.apiInterval)
            val result = response.chart?.result?.firstOrNull() ?: return@withContext null
            val candles = parseCandles(result)
            if (candles.size < 16) return@withContext null
            TechnicalIndicators.computeRsi(candles.map { it.close }, 14).lastOrNull { it != null }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun searchNseStocks(query: String): Result<List<SearchStockResult>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext Result.success(emptyList())
        try {
            val localMatches = (NseUniverse.indices + NseUniverse.trackedEquities).filter { meta ->
                meta.shortSymbol.contains(trimmed, ignoreCase = true) ||
                    meta.companyName.contains(trimmed, ignoreCase = true) ||
                    meta.sector.contains(trimmed, ignoreCase = true)
            }.map { meta ->
                SearchStockResult(
                    symbol = meta.symbol,
                    shortSymbol = meta.shortSymbol,
                    companyName = meta.companyName,
                    exchange = if (meta.isIndex) "NSE INDEX" else "NSE",
                    sector = meta.sector
                )
            }

            val remote = try {
                NseApiClient.primaryService.searchSymbols(trimmed, quotesCount = 15, newsCount = 0)
            } catch (_: Exception) {
                NseApiClient.fallbackService.searchSymbols(trimmed, quotesCount = 15, newsCount = 0)
            }

            val remoteMatches = remote.quotes.orEmpty()
                .filter { q ->
                    val sym = q.symbol.orEmpty().uppercase()
                    val ex = q.exchange.orEmpty().uppercase()
                    sym.endsWith(".NS") || sym.endsWith(".BO") || ex == "NSI" || ex == "BSE" || sym.startsWith("^NSE") || sym.startsWith("^CNX")
                }
                .mapNotNull { q ->
                    val sym = q.symbol?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val name = q.longName ?: q.longname ?: q.shortName ?: q.shortname ?: sym
                    val meta = NseUniverse.findMeta(sym)
                    SearchStockResult(
                        symbol = sym,
                        shortSymbol = meta?.shortSymbol ?: NseUniverse.toShortSymbol(sym),
                        companyName = name,
                        exchange = q.exchDisp ?: q.exchange ?: "NSE",
                        sector = q.sectorDisp ?: q.sector ?: meta?.sector ?: "NSE"
                    )
                }

            val merged = (localMatches + remoteMatches)
                .distinctBy { it.symbol.uppercase() }
                .take(20)
            Result.success(merged)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun metaForSymbol(
        symbol: String,
        yahooItem: YahooQuoteItem?,
        fallbackCompanyName: String? = null
    ): NseStockMeta {
        NseUniverse.findMeta(symbol)?.let { return it }
        val shortSym = NseUniverse.toShortSymbol(symbol)
        val rawSector = yahooItem?.sectorDisp?.takeIf { it.isNotBlank() }
            ?: yahooItem?.sector?.takeIf { it.isNotBlank() }
        return NseStockMeta(
            symbol = symbol,
            shortSymbol = shortSym,
            companyName = yahooItem?.longName?.takeIf { it.isNotBlank() }
                ?: yahooItem?.shortName?.takeIf { it.isNotBlank() }
                ?: fallbackCompanyName?.takeIf { it.isNotBlank() }
                ?: shortSym,
            sector = normalizeYahooSector(rawSector),
            isIndex = symbol.startsWith("^")
        )
    }

    private fun normalizeYahooSector(raw: String?): String {
        if (raw.isNullOrBlank()) return "NSE"
        return when {
            raw.contains("Financial", ignoreCase = true) -> "Financials"
            raw.contains("Technology", ignoreCase = true) -> "IT"
            raw.contains("Healthcare", ignoreCase = true) -> "Pharma"
            raw.contains("Consumer Cyclical", ignoreCase = true) -> "Consumer"
            raw.contains("Consumer Defensive", ignoreCase = true) -> "FMCG"
            raw.contains("Industrials", ignoreCase = true) -> "Industrials"
            raw.contains("Basic Materials", ignoreCase = true) -> "Materials"
            raw.contains("Utilities", ignoreCase = true) -> "Power"
            raw.contains("Communication", ignoreCase = true) -> "Telecom"
            raw.contains("Real Estate", ignoreCase = true) -> "Realty"
            else -> raw
        }
    }

    private suspend fun tryFetchBatchYahooQuotes(symbols: List<String>): Map<String, YahooQuoteItem> {
        if (symbols.isEmpty()) return emptyMap()
        return try {
            val crumb = NseApiClient.fetchOrGetCrumb()
            val resultMap = mutableMapOf<String, YahooQuoteItem>()
            for (chunk in symbols.chunked(50)) {
                val joined = chunk.joinToString(",")
                val response = try {
                    NseApiClient.primaryService.getBatchQuotes(symbols = joined, crumb = crumb)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    NseApiClient.fallbackService.getBatchQuotes(symbols = joined, crumb = crumb)
                }
                response.quoteResponse?.result.orEmpty().forEach { item ->
                    val sym = item.symbol?.trim()?.uppercase() ?: return@forEach
                    resultMap[sym] = item
                }
            }
            resultMap
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private enum class ScreenerMode { GAINERS, LOSERS, MOST_ACTIVE }

    private suspend fun tryFetchYahooNsiScreener(mode: ScreenerMode): List<YahooQuoteItem> {
        return try {
            val crumb = NseApiClient.fetchOrGetCrumb()
            val operands = JSONArray().apply {
                put(JSONObject().put("operator", "EQ").put("operands", JSONArray().put("region").put("in")))
                put(JSONObject().put("operator", "EQ").put("operands", JSONArray().put("exchange").put("NSI")))
                put(JSONObject().put("operator", "GT").put("operands", JSONArray().put("dayvolume").put(10000)))
                put(JSONObject().put("operator", "GT").put("operands", JSONArray().put("lastclosemarketcap.lasttwelvemonths").put(500000000L)))
                when (mode) {
                    ScreenerMode.GAINERS ->
                        put(JSONObject().put("operator", "GT").put("operands", JSONArray().put("percentchange").put(0)))
                    ScreenerMode.LOSERS ->
                        put(JSONObject().put("operator", "LT").put("operands", JSONArray().put("percentchange").put(0)))
                    ScreenerMode.MOST_ACTIVE -> Unit
                }
            }

            val payload = JSONObject().apply {
                put("size", 25)
                put("offset", 0)
                put("quoteType", "EQUITY")
                put(
                    "sortField",
                    if (mode == ScreenerMode.MOST_ACTIVE) "dayvolume" else "percentchange"
                )
                put("sortType", if (mode == ScreenerMode.LOSERS) "ASC" else "DESC")
                put(
                    "query",
                    JSONObject()
                        .put("operator", "AND")
                        .put("operands", operands)
                )
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val body = payload.toString().toRequestBody(mediaType)
            val resp = try {
                NseApiClient.primaryService.runScreener(body = body, crumb = crumb)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                NseApiClient.fallbackService.runScreener(
                    body = payload.toString().toRequestBody(mediaType),
                    crumb = crumb
                )
            }

            resp.finance?.result?.firstOrNull()?.quotes.orEmpty()
                .filter { q ->
                    val sym = q.symbol.orEmpty().uppercase()
                    val price = q.regularMarketPrice ?: 0.0
                    val pct = q.regularMarketChangePercent ?: 0.0
                    val vol = q.regularMarketVolume ?: 0L
                    sym.endsWith(".NS") && price > 0.0 && vol > 0L && abs(pct) <= 100.0
                }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun warmNseCookiesIfNeeded() {
        nseWarmMutex.withLock {
            if (!nseCookieStore["www.nseindia.com"].isNullOrEmpty()) return@withLock
            try {
                val warmReq = Request.Builder()
                    .url("https://www.nseindia.com/market-data/live-equity-market")
                    .header("User-Agent", CHROME_UA)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .get()
                    .build()
                nseHttpClient.newCall(warmReq).execute().close()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun tryFetchNseBroadIndexFeed(): Map<String, NseOfficialQuote> {
        warmNseCookiesIfNeeded()
        // Try NIFTY 500 first for broad All-NSE coverage, fallback to NIFTY 50
        val nifty500 = fetchNseIndexJson("https://www.nseindia.com/api/equity-stockIndices?index=NIFTY%20500")
        if (nifty500.size > 10) return nifty500
        return fetchNseIndexJson("https://www.nseindia.com/api/equity-stockIndices?index=NIFTY%2050")
    }

    private fun fetchNseIndexJson(url: String): Map<String, NseOfficialQuote> {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", CHROME_UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Referer", "https://www.nseindia.com/market-data/live-equity-market")
                .get()
                .build()
            nseHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyMap()
                val body = resp.body?.string() ?: return emptyMap()
                if (!body.trimStart().startsWith("{")) return emptyMap()
                parseNseIndexFeedJson(body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private suspend fun tryFetchNseMarketVariations(isGainers: Boolean): List<NseOfficialQuote> {
        return try {
            warmNseCookiesIfNeeded()
            val param = if (isGainers) "gainers" else "loosers"
            val req = Request.Builder()
                .url("https://www.nseindia.com/api/live-analysis-variations?index=$param")
                .header("User-Agent", CHROME_UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Referer", "https://www.nseindia.com/market-data/top-gainers-losers")
                .get()
                .build()
            nseHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                if (!body.trimStart().startsWith("{")) return emptyList()
                parseNseVariationsJson(body, expectPositive = isGainers)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun tryFetchNseMostActiveSecurities(): List<NseOfficialQuote> {
        return try {
            warmNseCookiesIfNeeded()
            val req = Request.Builder()
                .url("https://www.nseindia.com/api/live-analysis-most-active-securities?index=value")
                .header("User-Agent", CHROME_UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Referer", "https://www.nseindia.com/market-data/most-active-equities")
                .get()
                .build()
            nseHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                if (!body.trimStart().startsWith("{")) return emptyList()
                parseNseMostActiveJson(body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun parseNseVariationsJson(json: String, expectPositive: Boolean): List<NseOfficialQuote> {
        val root = JSONObject(json)
        // Prefer "allSec" (All NSE Securities); fall back to other market-wide buckets before NIFTY
        val candidateKeys = listOf("allSec", "SecGtn20", "SecLtn20", "FOSec", "NIFTYNEXT50", "NIFTY")
        var dataArray: JSONArray? = null
        for (key in candidateKeys) {
            val arr = root.optJSONObject(key)?.optJSONArray("data")
            if (arr != null && arr.length() > 0) {
                dataArray = arr
                break
            }
        }
        val finalArray = dataArray ?: root.optJSONArray("data") ?: return emptyList()

        val list = mutableListOf<NseOfficialQuote>()
        for (i in 0 until finalArray.length()) {
            val row = finalArray.optJSONObject(i) ?: continue
            val rawSym = row.optString("symbol").trim()
            if (rawSym.isBlank()) continue
            val series = row.optString("series").trim().uppercase()
            if (series.isNotEmpty() && series !in setOf("EQ", "BE", "ST", "SM", "BZ")) continue

            val ltp = row.optDouble("ltp", row.optDouble("lastPrice", 0.0))
            val prevClose = row.optDouble("prev_price", row.optDouble("previousClose", 0.0))
            if (ltp <= 0.0 || prevClose <= 0.0) continue

            val change = ltp - prevClose
            val computedPct = (change / prevClose) * 100.0
            val rawPerChange = row.optDouble("perChange", Double.NaN).takeIf { !it.isNaN() }
                ?: row.optDouble("pChange", Double.NaN).takeIf { !it.isNaN() }
            val pChange = rawPerChange ?: computedPct
            if (expectPositive && pChange <= 0.0) continue
            if (!expectPositive && pChange >= 0.0) continue

            val dayHigh = row.optDouble("high_price", row.optDouble("dayHigh", ltp)).takeIf { it > 0.0 } ?: ltp
            val dayLow = row.optDouble("low_price", row.optDouble("dayLow", ltp)).takeIf { it > 0.0 } ?: ltp
            val volume = row.optLong("trade_quantity", row.optLong("totalTradedVolume", 0L)).coerceAtLeast(0L)

            list += NseOfficialQuote(
                symbol = "${rawSym.uppercase()}.NS",
                lastPrice = ltp,
                previousClose = prevClose,
                change = change,
                changePercent = pChange,
                dayHigh = dayHigh,
                dayLow = dayLow,
                fiftyTwoWeekHigh = dayHigh,
                fiftyTwoWeekLow = dayLow,
                volume = volume
            )
        }
        return list
    }

    internal fun parseNseMostActiveJson(json: String): List<NseOfficialQuote> {
        val root = JSONObject(json)
        val data = root.optJSONArray("data") ?: return emptyList()
        val list = mutableListOf<NseOfficialQuote>()
        for (i in 0 until data.length()) {
            val row = data.optJSONObject(i) ?: continue
            val rawSym = row.optString("symbol").trim()
            if (rawSym.isBlank()) continue
            val lastPrice = row.optDouble("lastPrice", row.optDouble("ltp", 0.0))
            val prevClose = row.optDouble("previousClose", row.optDouble("prev_price", 0.0))
            if (lastPrice <= 0.0 || prevClose <= 0.0) continue
            val change = lastPrice - prevClose
            val pChange = row.optDouble("pChange", row.optDouble("perChange", (change / prevClose) * 100.0))
            val dayHigh = row.optDouble("dayHigh", lastPrice).takeIf { it > 0.0 } ?: lastPrice
            val dayLow = row.optDouble("dayLow", lastPrice).takeIf { it > 0.0 } ?: lastPrice
            val volume = row.optLong("quantityTraded", row.optLong("totalTradedVolume", 0L)).coerceAtLeast(0L)

            list += NseOfficialQuote(
                symbol = "${rawSym.uppercase()}.NS",
                lastPrice = lastPrice,
                previousClose = prevClose,
                change = change,
                changePercent = pChange,
                dayHigh = dayHigh,
                dayLow = dayLow,
                fiftyTwoWeekHigh = row.optDouble("yearHigh", dayHigh).takeIf { it > 0.0 } ?: dayHigh,
                fiftyTwoWeekLow = row.optDouble("yearLow", dayLow).takeIf { it > 0.0 } ?: dayLow,
                volume = volume
            )
        }
        return list
    }

    internal fun parseNseIndexFeedJson(json: String): Map<String, NseOfficialQuote> {
        val root = JSONObject(json)
        val data = root.optJSONArray("data") ?: return emptyMap()
        val result = mutableMapOf<String, NseOfficialQuote>()
        for (i in 0 until data.length()) {
            val row = data.optJSONObject(i) ?: continue
            val rawSym = row.optString("symbol").trim()
            if (rawSym.isBlank()) continue
            val lastPrice = row.optDouble("lastPrice", 0.0)
            val prevClose = row.optDouble("previousClose", 0.0)
            if (lastPrice <= 0.0 || prevClose <= 0.0) continue
            val change = row.optDouble("change", lastPrice - prevClose)
            val pChange = row.optDouble("pChange", ((lastPrice - prevClose) / prevClose) * 100.0)
            val dayHigh = row.optDouble("dayHigh", lastPrice).takeIf { it > 0.0 } ?: lastPrice
            val dayLow = row.optDouble("dayLow", lastPrice).takeIf { it > 0.0 } ?: lastPrice
            val yearHigh = row.optDouble("yearHigh", dayHigh).takeIf { it > 0.0 } ?: dayHigh
            val yearLow = row.optDouble("yearLow", dayLow).takeIf { it > 0.0 } ?: dayLow
            val volume = row.optLong("totalTradedVolume", 0L).coerceAtLeast(0L)

            val yahooSym = when {
                rawSym.equals("NIFTY 50", ignoreCase = true) -> "^NSEI"
                rawSym.equals("NIFTY 500", ignoreCase = true) -> null
                rawSym.contains(" ") -> null
                else -> "${rawSym.uppercase()}.NS"
            } ?: continue
            result[yahooSym] = NseOfficialQuote(
                symbol = yahooSym,
                lastPrice = lastPrice,
                previousClose = prevClose,
                change = change,
                changePercent = pChange,
                dayHigh = dayHigh,
                dayLow = dayLow,
                fiftyTwoWeekHigh = yearHigh,
                fiftyTwoWeekLow = yearLow,
                volume = volume
            )
        }
        return result
    }

    private suspend fun tryFetchChartResult(
        symbol: String,
        range: String,
        interval: String
    ): YahooChartResult? {
        return try {
            fetchChartWithFallback(symbol, range, interval).chart?.result?.firstOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchPriorDailyClose(symbol: String): Double? {
        return try {
            val result = tryFetchChartResult(symbol, "5d", "1d") ?: return null
            val closes = result.indicators?.quote?.firstOrNull()?.close?.filterNotNull()?.filter { it > 0.0 }.orEmpty()
            if (closes.size >= 2) {
                closes[closes.lastIndex - 1]
            } else {
                result.meta?.regularMarketPreviousClose ?: result.meta?.previousClose
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    internal fun mergeQuoteSources(
        meta: NseStockMeta,
        nseOfficial: NseOfficialQuote?,
        yahooBatch: YahooQuoteItem?,
        chartResult: YahooChartResult?,
        dailyPriorClose: Double? = null
    ): StockQuote? {
        val chartMeta = chartResult?.meta
        val closes = chartResult?.indicators?.quote?.firstOrNull()?.close?.filterNotNull().orEmpty()
        val highs = chartResult?.indicators?.quote?.firstOrNull()?.high?.filterNotNull().orEmpty()
        val lows = chartResult?.indicators?.quote?.firstOrNull()?.low?.filterNotNull().orEmpty()
        val volumes = chartResult?.indicators?.quote?.firstOrNull()?.volume?.filterNotNull().orEmpty()

        val sparkline = closes.takeLast(24)

        if (nseOfficial != null && nseOfficial.lastPrice > 0.0 && nseOfficial.previousClose > 0.0) {
            return StockQuote(
                symbol = meta.symbol,
                shortSymbol = meta.shortSymbol,
                companyName = yahooBatch?.longName?.takeIf { it.isNotBlank() }
                    ?: yahooBatch?.shortName?.takeIf { it.isNotBlank() }
                    ?: meta.companyName,
                sector = meta.sector,
                price = nseOfficial.lastPrice,
                previousClose = nseOfficial.previousClose,
                change = nseOfficial.change,
                changePercent = nseOfficial.changePercent,
                dayHigh = nseOfficial.dayHigh,
                dayLow = nseOfficial.dayLow,
                fiftyTwoWeekHigh = yahooBatch?.fiftyTwoWeekHigh ?: nseOfficial.fiftyTwoWeekHigh,
                fiftyTwoWeekLow = yahooBatch?.fiftyTwoWeekLow ?: nseOfficial.fiftyTwoWeekLow,
                volume = nseOfficial.volume.takeIf { it > 0L } ?: yahooBatch?.regularMarketVolume ?: chartMeta?.regularMarketVolume ?: volumes.sum(),
                currency = "INR",
                marketState = chartMeta?.marketState ?: yahooBatch?.marketState ?: "REGULAR",
                lastUpdatedMillis = System.currentTimeMillis(),
                isIndex = meta.isIndex,
                sparklineCloses = sparkline
            )
        }

        if (yahooBatch != null && (yahooBatch.regularMarketPrice ?: 0.0) > 0.0) {
            val price = yahooBatch.regularMarketPrice!!
            val prevClose = yahooBatch.regularMarketPreviousClose?.takeIf { it > 0.0 }
                ?: chartMeta?.regularMarketPreviousClose?.takeIf { it > 0.0 }
                ?: chartMeta?.previousClose?.takeIf { it > 0.0 }
                ?: dailyPriorClose?.takeIf { it > 0.0 }
                ?: chartMeta?.chartPreviousClose?.takeIf { it > 0.0 }
                ?: price
            val change = yahooBatch.regularMarketChange ?: (price - prevClose)
            val changePct = yahooBatch.regularMarketChangePercent
                ?: if (prevClose > 0.0) ((price - prevClose) / prevClose) * 100.0 else 0.0
            val dayHigh = yahooBatch.regularMarketDayHigh ?: chartMeta?.regularMarketDayHigh ?: highs.maxOrNull() ?: price
            val dayLow = yahooBatch.regularMarketDayLow ?: chartMeta?.regularMarketDayLow ?: lows.minOrNull() ?: price

            return StockQuote(
                symbol = yahooBatch.symbol ?: meta.symbol,
                shortSymbol = meta.shortSymbol,
                companyName = yahooBatch.longName ?: yahooBatch.shortName ?: meta.companyName,
                sector = meta.sector,
                price = price,
                previousClose = prevClose,
                change = change,
                changePercent = changePct,
                dayHigh = dayHigh,
                dayLow = dayLow,
                fiftyTwoWeekHigh = yahooBatch.fiftyTwoWeekHigh ?: chartMeta?.fiftyTwoWeekHigh ?: dayHigh,
                fiftyTwoWeekLow = yahooBatch.fiftyTwoWeekLow ?: chartMeta?.fiftyTwoWeekLow ?: dayLow,
                volume = yahooBatch.regularMarketVolume ?: chartMeta?.regularMarketVolume ?: volumes.sum(),
                currency = yahooBatch.currency ?: chartMeta?.currency ?: "INR",
                marketState = yahooBatch.marketState ?: chartMeta?.marketState ?: "REGULAR",
                lastUpdatedMillis = System.currentTimeMillis(),
                isIndex = meta.isIndex,
                sparklineCloses = sparkline
            )
        }

        val resolvedMeta = chartMeta ?: return null
        val currentPrice = resolvedMeta.regularMarketPrice ?: closes.lastOrNull() ?: return null
        val prevClose = resolvedMeta.regularMarketPreviousClose?.takeIf { it > 0.0 }
            ?: resolvedMeta.previousClose?.takeIf { it > 0.0 }
            ?: dailyPriorClose?.takeIf { it > 0.0 }
            ?: resolvedMeta.chartPreviousClose?.takeIf { it > 0.0 }
            ?: currentPrice
        val change = currentPrice - prevClose
        val changePct = if (prevClose > 0.0) (change / prevClose) * 100.0 else 0.0
        val dayHigh = resolvedMeta.regularMarketDayHigh ?: highs.maxOrNull() ?: currentPrice
        val dayLow = resolvedMeta.regularMarketDayLow ?: lows.minOrNull() ?: currentPrice
        val volume = resolvedMeta.regularMarketVolume ?: volumes.sum()

        return StockQuote(
            symbol = resolvedMeta.symbol ?: meta.symbol,
            shortSymbol = meta.shortSymbol,
            companyName = resolvedMeta.longName ?: resolvedMeta.shortName ?: meta.companyName,
            sector = meta.sector,
            price = currentPrice,
            previousClose = prevClose,
            change = change,
            changePercent = changePct,
            dayHigh = dayHigh,
            dayLow = dayLow,
            fiftyTwoWeekHigh = resolvedMeta.fiftyTwoWeekHigh ?: dayHigh,
            fiftyTwoWeekLow = resolvedMeta.fiftyTwoWeekLow ?: dayLow,
            volume = volume,
            currency = resolvedMeta.currency ?: "INR",
            marketState = resolvedMeta.marketState ?: "REGULAR",
            lastUpdatedMillis = System.currentTimeMillis(),
            isIndex = meta.isIndex,
            sparklineCloses = sparkline
        )
    }

    private fun parseCandles(result: YahooChartResult): List<OhlcCandle> {
        val timestamps = result.timestamp.orEmpty()
        val series = result.indicators?.quote?.firstOrNull() ?: return emptyList()
        val opens = series.open.orEmpty()
        val highs = series.high.orEmpty()
        val lows = series.low.orEmpty()
        val closes = series.close.orEmpty()
        val volumes = series.volume.orEmpty()

        val candles = mutableListOf<OhlcCandle>()
        val count = minOf(timestamps.size, closes.size)
        for (i in 0 until count) {
            val ts = timestamps[i] ?: continue
            val close = closes.getOrNull(i) ?: continue
            val open = opens.getOrNull(i) ?: close
            val high = highs.getOrNull(i) ?: maxOf(open, close)
            val low = lows.getOrNull(i) ?: minOf(open, close)
            val vol = volumes.getOrNull(i) ?: 0L
            if (close > 0.0 && high >= low) {
                candles += OhlcCandle(
                    timestampSec = ts,
                    open = open,
                    high = high,
                    low = low,
                    close = close,
                    volume = vol
                )
            }
        }
        return candles
    }

    internal data class NseOfficialQuote(
        val symbol: String,
        val lastPrice: Double,
        val previousClose: Double,
        val change: Double,
        val changePercent: Double,
        val dayHigh: Double,
        val dayLow: Double,
        val fiftyTwoWeekHigh: Double,
        val fiftyTwoWeekLow: Double,
        val volume: Long
    )

    companion object {
        private const val CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
