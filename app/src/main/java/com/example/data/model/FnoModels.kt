package com.example.data.model

enum class FnoFeedMode(val badgeLabel: String) {
    NSE_OPTION_CHAIN("LIVE NSE OI CHAIN"),
    LIVE_UNDERLYING_DERIVATIVES("LIVE F&O SPOT • VIX & LOT DESK")
}

enum class FnoBuildupType(val label: String, val shortCode: String) {
    LONG_BUILDUP("Long Momentum", "LONG"),
    SHORT_BUILDUP("Short Pressure", "SHORT"),
    SHORT_COVERING("Short Covering", "COVER"),
    LONG_UNWINDING("Long Unwinding", "UNWIND"),
    NEUTRAL("Balanced Flow", "NEUT")
}

data class FnoOptionStrikeBar(
    val strike: Double,
    val callOi: Long,
    val putOi: Long,
    val callChangeOi: Long,
    val putChangeOi: Long,
    val callIv: Double?,
    val putIv: Double?
)

data class FnoContractActivity(
    val symbol: String,
    val shortSymbol: String,
    val contractLabel: String,
    val expiryDate: String,
    val underlyingPrice: Double,
    val changePercent: Double,
    val volume: Long,
    val openInterest: Long?,
    val changeInOiPct: Double?,
    val lotSize: Int,
    val contractNotionalInr: Double,
    val turnoverInr: Double,
    val intradayRangePos: Double,
    val buildup: FnoBuildupType,
    val impliedVolPct: Double?,
    val isLiveOi: Boolean
)

data class FnoActivitySnapshot(
    val feedMode: FnoFeedMode,
    val benchmarkSymbol: String,
    val benchmarkSpot: Double,
    val benchmarkChangePct: Double,
    val indiaVix: Double?,
    val indiaVixChangePct: Double?,
    val pcrOi: Double?,
    val maxPainStrike: Double?,
    val callWallStrike: Double?,
    val putWallStrike: Double?,
    val totalCallOi: Long?,
    val totalPutOi: Long?,
    val expectedDailyMovePts: Double?,
    val expectedWeeklyMovePts: Double?,
    val strikeBars: List<FnoOptionStrikeBar>,
    val activeContracts: List<FnoContractActivity>,
    val longCount: Int,
    val shortCount: Int,
    val coveringCount: Int,
    val unwindingCount: Int,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)
