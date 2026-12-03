package com.example.data.market

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface YahooFinanceApi {
    @GET("v8/finance/chart/{symbol}")
    suspend fun getStockChart(
        @Path("symbol") symbol: String,
        @Query("interval") interval: String = "5m",
        @Query("range") range: String = "1d",
        @Query("includePrePost") includePrePost: Boolean = true
    ): YahooChartResponse

    @GET("v1/finance/search")
    suspend fun searchSymbols(
        @Query("q") query: String,
        @Query("quotesCount") quotesCount: Int = 10,
        @Query("newsCount") newsCount: Int = 0
    ): YahooSearchResponse
}

@JsonClass(generateAdapter = true)
data class YahooChartResponse(
    @Json(name = "chart") val chart: YahooChartBody? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartBody(
    @Json(name = "result") val result: List<YahooChartResult>? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartResult(
    @Json(name = "meta") val meta: YahooChartMeta? = null,
    @Json(name = "timestamp") val timestamp: List<Long>? = null,
    @Json(name = "indicators") val indicators: YahooChartIndicators? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartMeta(
    @Json(name = "currency") val currency: String? = null,
    @Json(name = "symbol") val symbol: String? = null,
    @Json(name = "exchangeName") val exchangeName: String? = null,
    @Json(name = "shortName") val shortName: String? = null,
    @Json(name = "longName") val longName: String? = null,
    @Json(name = "regularMarketPrice") val regularMarketPrice: Double? = null,
    @Json(name = "regularMarketTime") val regularMarketTime: Long? = null,
    @Json(name = "chartPreviousClose") val chartPreviousClose: Double? = null,
    @Json(name = "previousClose") val previousClose: Double? = null,
    @Json(name = "regularMarketDayHigh") val regularMarketDayHigh: Double? = null,
    @Json(name = "regularMarketDayLow") val regularMarketDayLow: Double? = null,
    @Json(name = "regularMarketVolume") val regularMarketVolume: Long? = null,
    @Json(name = "currentTradingPeriod") val currentTradingPeriod: YahooTradingPeriods? = null
)

@JsonClass(generateAdapter = true)
data class YahooTradingPeriods(
    @Json(name = "pre") val pre: YahooPeriodWindow? = null,
    @Json(name = "regular") val regular: YahooPeriodWindow? = null,
    @Json(name = "post") val post: YahooPeriodWindow? = null
)

@JsonClass(generateAdapter = true)
data class YahooPeriodWindow(
    @Json(name = "start") val start: Long? = null,
    @Json(name = "end") val end: Long? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartIndicators(
    @Json(name = "quote") val quote: List<YahooQuoteSeries>? = null
)

@JsonClass(generateAdapter = true)
data class YahooQuoteSeries(
    @Json(name = "close") val close: List<Double?>? = null,
    @Json(name = "open") val open: List<Double?>? = null,
    @Json(name = "high") val high: List<Double?>? = null,
    @Json(name = "low") val low: List<Double?>? = null,
    @Json(name = "volume") val volume: List<Long?>? = null
)

@JsonClass(generateAdapter = true)
data class YahooSearchResponse(
    @Json(name = "quotes") val quotes: List<YahooSearchQuote>? = null
)

@JsonClass(generateAdapter = true)
data class YahooSearchQuote(
    @Json(name = "symbol") val symbol: String? = null,
    @Json(name = "shortname") val shortname: String? = null,
    @Json(name = "longname") val longname: String? = null,
    @Json(name = "exchDisp") val exchDisp: String? = null,
    @Json(name = "quoteType") val quoteType: String? = null
)
