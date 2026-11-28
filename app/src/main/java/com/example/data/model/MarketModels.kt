package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ChartRange(
    val label: String,
    val apiRange: String,
    val apiInterval: String
) {
    ONE_DAY("1D", "1d", "5m"),
    ONE_WEEK("1W", "5d", "15m"),
    ONE_MONTH("1M", "1mo", "1d"),
    THREE_MONTHS("3M", "3mo", "1d"),
    SIX_MONTHS("6M", "6mo", "1d"),
    ONE_YEAR("1Y", "1y", "1d"),
    TWO_YEARS("2Y", "2y", "1wk")
}

enum class ChartStyle(val label: String) {
    CANDLESTICK("Candles"),
    LINE_AREA("Line")
}

enum class AlertConditionType(
    val label: String,
    val shortBadge: String,
    val unitPrefix: String,
    val unitSuffix: String
) {
    PRICE_ABOVE("Price Above", "Above", "₹", ""),
    PRICE_BELOW("Price Below", "Below", "₹", ""),
    PCT_CHANGE_UP("Day Gain % Above", "+% Move", "+", "%"),
    PCT_CHANGE_DOWN("Day Drop % Below", "-% Move", "-", "%"),
    RSI_OVERBOUGHT("RSI(14) Overbought", "RSI >", "RSI ", ""),
    RSI_OVERSOLD("RSI(14) Oversold", "RSI <", "RSI ", "");

    companion object {
        fun fromRaw(raw: String?): AlertConditionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRICE_ABOVE
    }
}

enum class AlertStatus(val label: String) {
    ACTIVE("Active"),
    TRIGGERED("Triggered"),
    PAUSED("Paused");

    companion object {
        fun fromRaw(raw: String?): AlertStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

data class NseStockMeta(
    val symbol: String,
    val shortSymbol: String,
    val companyName: String,
    val sector: String,
    val isIndex: Boolean = false
)

data class StockQuote(
    val symbol: String,
    val shortSymbol: String,
    val companyName: String,
    val sector: String,
    val price: Double,
    val previousClose: Double,
    val change: Double,
    val changePercent: Double,
    val dayHigh: Double,
    val dayLow: Double,
    val fiftyTwoWeekHigh: Double,
    val fiftyTwoWeekLow: Double,
    val volume: Long,
    val currency: String = "INR",
    val marketState: String = "REGULAR",
    val lastUpdatedMillis: Long = System.currentTimeMillis(),
    val isIndex: Boolean = false,
    val sparklineCloses: List<Double> = emptyList()
)

data class OhlcCandle(
    val timestampSec: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long
)

data class TechnicalAnalysisResult(
    val candles: List<OhlcCandle>,
    val ema9: List<Double?>,
    val ema21: List<Double?>,
    val bollingerUpper: List<Double?>,
    val bollingerMiddle: List<Double?>,
    val bollingerLower: List<Double?>,
    val rsi14: List<Double?>,
    val macdLine: List<Double?>,
    val macdSignal: List<Double?>,
    val macdHistogram: List<Double?>,
    val periodHigh: Double,
    val periodLow: Double,
    val periodReturnPct: Double,
    val annualizedVolatilityPct: Double,
    val avgVolume: Long,
    val latestRsi: Double?,
    val latestMacd: Double?,
    val latestMacdSignal: Double?,
    val latestBbPercentB: Double?,
    val trendSignalSummary: String
)

data class SectorTrend(
    val sector: String,
    val avgChangePercent: Double,
    val stockCount: Int
)

data class MarketTrendsSnapshot(
    val indices: List<StockQuote>,
    val allStocks: List<StockQuote>,
    val topGainers: List<StockQuote>,
    val topLosers: List<StockQuote>,
    val mostActive: List<StockQuote>,
    val advancingCount: Int,
    val decliningCount: Int,
    val sectorPerformance: List<SectorTrend>,
    val fetchedAtMillis: Long = System.currentTimeMillis(),
    val marketScopeLabel: String = "All NSE Equities"
)

data class SearchStockResult(
    val symbol: String,
    val shortSymbol: String,
    val companyName: String,
    val exchange: String,
    val sector: String
)

data class StockFundamentals(
    val symbol: String,
    val sector: String,
    val industry: String,
    val marketCapInr: Double?,
    val trailingPe: Double?,
    val forwardPe: Double?,
    val priceToBook: Double?,
    val bookValue: Double?,
    val epsTtm: Double?,
    val dividendYieldPct: Double?,
    val beta: Double?,
    val roePct: Double?,
    val debtToEquity: Double?,
    val profitMarginPct: Double?,
    val revenueGrowthPct: Double?,
    val fiftyTwoWeekHigh: Double?,
    val fiftyTwoWeekLow: Double?,
    val avgVolume10Day: Long?,
    val businessSummary: String?
)

@Keep
@IgnoreExtraProperties
data class WatchlistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val displayName: String = "",
    val sector: String = "NSE",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val displayName: String = "",
    val conditionType: String = AlertConditionType.PRICE_ABOVE.name,
    val targetValue: Double = 0.0,
    val status: String = AlertStatus.ACTIVE.name,
    val triggeredPrice: Double? = null,
    val triggeredAt: Timestamp? = null,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedConditionType(): AlertConditionType = AlertConditionType.fromRaw(conditionType)
    fun parsedStatus(): AlertStatus = AlertStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PortfolioHolding(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val displayName: String = "",
    val sector: String = "NSE",
    val quantity: Double = 0.0,
    val avgBuyPrice: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
