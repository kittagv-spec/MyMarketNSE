package com.example.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class YahooChartResponse(
    val chart: YahooChartPayload? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartPayload(
    val result: List<YahooChartResult>? = null,
    val error: YahooChartError? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartError(
    val code: String? = null,
    val description: String? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartResult(
    val meta: YahooChartMeta? = null,
    val timestamp: List<Long?>? = null,
    val indicators: YahooIndicators? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartMeta(
    val symbol: String? = null,
    val currency: String? = null,
    val exchangeName: String? = null,
    val shortName: String? = null,
    val longName: String? = null,
    val marketState: String? = null,
    val regularMarketPrice: Double? = null,
    val regularMarketPreviousClose: Double? = null,
    val chartPreviousClose: Double? = null,
    val previousClose: Double? = null,
    val regularMarketDayHigh: Double? = null,
    val regularMarketDayLow: Double? = null,
    val fiftyTwoWeekHigh: Double? = null,
    val fiftyTwoWeekLow: Double? = null,
    val regularMarketVolume: Long? = null
)

@JsonClass(generateAdapter = true)
data class YahooIndicators(
    val quote: List<YahooQuoteSeries>? = null
)

@JsonClass(generateAdapter = true)
data class YahooQuoteSeries(
    val open: List<Double?>? = null,
    val high: List<Double?>? = null,
    val low: List<Double?>? = null,
    val close: List<Double?>? = null,
    val volume: List<Long?>? = null
)

@JsonClass(generateAdapter = true)
data class YahooSearchResponse(
    val quotes: List<YahooSearchQuote>? = null
)

@JsonClass(generateAdapter = true)
data class YahooSearchQuote(
    val symbol: String? = null,
    val shortname: String? = null,
    val shortName: String? = null,
    val longname: String? = null,
    val longName: String? = null,
    val exchange: String? = null,
    val exchDisp: String? = null,
    val quoteType: String? = null,
    val sector: String? = null,
    val sectorDisp: String? = null
)

@JsonClass(generateAdapter = true)
data class YahooQuoteSummaryResponse(
    val quoteSummary: YahooQuoteSummaryPayload? = null
)

@JsonClass(generateAdapter = true)
data class YahooQuoteSummaryPayload(
    val result: List<YahooQuoteSummaryResult>? = null
)

@JsonClass(generateAdapter = true)
data class YahooQuoteSummaryResult(
    val assetProfile: YahooAssetProfile? = null,
    val summaryDetail: YahooSummaryDetail? = null,
    val defaultKeyStatistics: YahooKeyStats? = null,
    val financialData: YahooFinancialData? = null,
    val price: YahooPriceModule? = null
)

@JsonClass(generateAdapter = true)
data class YahooAssetProfile(
    val sector: String? = null,
    val industry: String? = null,
    val longBusinessSummary: String? = null
)

@JsonClass(generateAdapter = true)
data class YahooSummaryDetail(
    val marketCap: YahooRawValue? = null,
    val trailingPE: YahooRawValue? = null,
    val forwardPE: YahooRawValue? = null,
    val dividendYield: YahooRawValue? = null,
    val beta: YahooRawValue? = null,
    val fiftyTwoWeekHigh: YahooRawValue? = null,
    val fiftyTwoWeekLow: YahooRawValue? = null,
    val averageVolume10days: YahooRawValue? = null
)

@JsonClass(generateAdapter = true)
data class YahooKeyStats(
    val bookValue: YahooRawValue? = null,
    val priceToBook: YahooRawValue? = null,
    val trailingEps: YahooRawValue? = null
)

@JsonClass(generateAdapter = true)
data class YahooFinancialData(
    val returnOnEquity: YahooRawValue? = null,
    val debtToEquity: YahooRawValue? = null,
    val profitMargins: YahooRawValue? = null,
    val revenueGrowth: YahooRawValue? = null
)

@JsonClass(generateAdapter = true)
data class YahooPriceModule(
    val shortName: String? = null,
    val longName: String? = null,
    val marketCap: YahooRawValue? = null
)

@JsonClass(generateAdapter = true)
data class YahooRawValue(
    val raw: Double? = null,
    val fmt: String? = null
)

@JsonClass(generateAdapter = true)
data class YahooQuoteResponse(
    val quoteResponse: YahooQuotePayload? = null
)

@JsonClass(generateAdapter = true)
data class YahooQuotePayload(
    val result: List<YahooQuoteItem>? = null
)

@JsonClass(generateAdapter = true)
data class YahooQuoteItem(
    val symbol: String? = null,
    val shortName: String? = null,
    val longName: String? = null,
    val currency: String? = null,
    val exchange: String? = null,
    val quoteType: String? = null,
    val sector: String? = null,
    val sectorDisp: String? = null,
    val marketState: String? = null,
    val regularMarketPrice: Double? = null,
    val regularMarketChange: Double? = null,
    val regularMarketChangePercent: Double? = null,
    val regularMarketPreviousClose: Double? = null,
    val regularMarketDayHigh: Double? = null,
    val regularMarketDayLow: Double? = null,
    val fiftyTwoWeekHigh: Double? = null,
    val fiftyTwoWeekLow: Double? = null,
    val regularMarketVolume: Long? = null
)

@JsonClass(generateAdapter = true)
data class YahooScreenerResponse(
    val finance: YahooScreenerPayload? = null
)

@JsonClass(generateAdapter = true)
data class YahooScreenerPayload(
    val result: List<YahooScreenerResult>? = null
)

@JsonClass(generateAdapter = true)
data class YahooScreenerResult(
    val quotes: List<YahooQuoteItem>? = null
)
