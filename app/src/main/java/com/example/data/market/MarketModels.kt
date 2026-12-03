package com.example.data.market

enum class MarketRegion(val labelKo: String, val badgeKo: String) {
    US("미국", "US"),
    KR("국내", "KR")
}

enum class MarketSession(val labelKo: String, val shortLabelKo: String, val hoursEt: String, val hoursKstKr: String) {
    PRE_MARKET("프리마켓", "프리", "04:00 - 09:30 ET", "장전 시간외"),
    REGULAR("정규장", "정규", "09:30 - 16:00 ET", "09:00 - 15:30 KST"),
    AFTER_HOURS("애프터마켓", "애프터", "16:00 - 20:00 ET", "시간외 거래"),
    CLOSED("장 마감", "마감", "휴장", "KRX 마감")
}

data class IntradayPoint(
    val timestampSec: Long,
    val price: Double,
    val session: MarketSession
)

data class SessionQuote(
    val price: Double,
    val change: Double,
    val changePercent: Double,
    val timestampSec: Long
)

data class StockSessionData(
    val symbol: String,
    val companyName: String,
    val exchangeName: String,
    val currency: String,
    val previousClose: Double,
    val activeSession: MarketSession,
    val preMarket: SessionQuote?,
    val regularMarket: SessionQuote,
    val afterHours: SessionQuote?,
    val dayHigh: Double?,
    val dayLow: Double?,
    val volume: Long?,
    val chartPoints: List<IntradayPoint>,
    val preStartSec: Long?,
    val regularStartSec: Long?,
    val postStartSec: Long?,
    val fetchedAtMillis: Long
) {
    val isKoreanStock: Boolean
        get() = isKoreanSymbol(symbol) || currency.equals("KRW", ignoreCase = true)

    val region: MarketRegion
        get() = if (isKoreanStock) MarketRegion.KR else MarketRegion.US

    val sessionHoursLabel: String
        get() = if (isKoreanStock) activeSession.hoursKstKr else activeSession.hoursEt

    /**
     * Returns the most recent live price reflecting Pre-Market, Regular, or After-Hours trading.
     */
    val currentLivePrice: Double
        get() = when (activeSession) {
            MarketSession.PRE_MARKET -> preMarket?.price ?: regularMarket.price
            MarketSession.REGULAR -> regularMarket.price
            MarketSession.AFTER_HOURS -> afterHours?.price ?: regularMarket.price
            MarketSession.CLOSED -> afterHours?.price ?: regularMarket.price
        }

    val currentLiveChange: Double
        get() = currentLivePrice - previousClose

    val currentLiveChangePercent: Double
        get() = if (previousClose > 0.0) ((currentLivePrice - previousClose) / previousClose) * 100.0 else 0.0
}

data class StockSearchResult(
    val symbol: String,
    val shortName: String,
    val exchange: String,
    val quoteType: String,
    val region: MarketRegion = if (isKoreanSymbol(symbol)) MarketRegion.KR else MarketRegion.US
)

fun isKoreanSymbol(symbol: String): Boolean {
    val upper = symbol.trim().uppercase()
    return upper.endsWith(".KS") || upper.endsWith(".KQ")
}

fun currencyForSymbol(symbol: String, fetchedCurrency: String? = null): String {
    if (!fetchedCurrency.isNullOrBlank()) return fetchedCurrency.uppercase()
    return if (isKoreanSymbol(symbol)) "KRW" else "USD"
}
