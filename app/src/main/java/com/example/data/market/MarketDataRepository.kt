package com.example.data.market

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

data class PopularStockPreset(
    val symbol: String,
    val nameKo: String,
    val exchange: String,
    val region: MarketRegion,
    val aliases: List<String> = emptyList()
)

val POPULAR_KR_STOCKS = listOf(
    PopularStockPreset("005930.KS", "삼성전자", "KOSPI", MarketRegion.KR, listOf("삼전", "samsung")),
    PopularStockPreset("000660.KS", "SK하이닉스", "KOSPI", MarketRegion.KR, listOf("하이닉스", "하닉", "hynix")),
    PopularStockPreset("373220.KS", "LG에너지솔루션", "KOSPI", MarketRegion.KR, listOf("엔솔", "엘지엔솔")),
    PopularStockPreset("207940.KS", "삼성바이오로직스", "KOSPI", MarketRegion.KR, listOf("삼바", "바이오")),
    PopularStockPreset("005380.KS", "현대차", "KOSPI", MarketRegion.KR, listOf("현대자동차", "hyundai")),
    PopularStockPreset("000270.KS", "기아", "KOSPI", MarketRegion.KR, listOf("기아차", "kia")),
    PopularStockPreset("068270.KS", "셀트리온", "KOSPI", MarketRegion.KR, listOf("celltrion")),
    PopularStockPreset("035420.KS", "NAVER", "KOSPI", MarketRegion.KR, listOf("네이버")),
    PopularStockPreset("035720.KS", "카카오", "KOSPI", MarketRegion.KR, listOf("kakao")),
    PopularStockPreset("105560.KS", "KB금융", "KOSPI", MarketRegion.KR, listOf("국민은행")),
    PopularStockPreset("055550.KS", "신한지주", "KOSPI", MarketRegion.KR, listOf("신한금융")),
    PopularStockPreset("005490.KS", "POSCO홀딩스", "KOSPI", MarketRegion.KR, listOf("포스코", "포스코홀딩스")),
    PopularStockPreset("006400.KS", "삼성SDI", "KOSPI", MarketRegion.KR, listOf("에스디아이")),
    PopularStockPreset("051910.KS", "LG화학", "KOSPI", MarketRegion.KR, listOf("엘지화학")),
    PopularStockPreset("012450.KS", "한화에어로스페이스", "KOSPI", MarketRegion.KR, listOf("한화에어로", "방산")),
    PopularStockPreset("034020.KS", "두산에너빌리티", "KOSPI", MarketRegion.KR, listOf("두산", "원전")),
    PopularStockPreset("329180.KS", "HD현대중공업", "KOSPI", MarketRegion.KR, listOf("현대중공업", "조선")),
    PopularStockPreset("042700.KS", "한미반도체", "KOSPI", MarketRegion.KR, listOf("한미")),
    PopularStockPreset("028260.KS", "삼성물산", "KOSPI", MarketRegion.KR),
    PopularStockPreset("012330.KS", "현대모비스", "KOSPI", MarketRegion.KR, listOf("모비스")),
    PopularStockPreset("352820.KS", "하이브", "KOSPI", MarketRegion.KR, listOf("hybe", "bts")),
    PopularStockPreset("259960.KS", "크래프톤", "KOSPI", MarketRegion.KR, listOf("krafton")),
    PopularStockPreset("003230.KS", "삼양식품", "KOSPI", MarketRegion.KR, listOf("불닭")),
    PopularStockPreset("323410.KS", "카카오뱅크", "KOSPI", MarketRegion.KR, listOf("카뱅")),
    PopularStockPreset("017670.KS", "SK텔레콤", "KOSPI", MarketRegion.KR, listOf("에스케이텔레콤", "skt")),
    PopularStockPreset("015760.KS", "한국전력", "KOSPI", MarketRegion.KR, listOf("한전")),
    PopularStockPreset("090430.KS", "아모레퍼시픽", "KOSPI", MarketRegion.KR, listOf("아모레")),
    PopularStockPreset("196170.KQ", "알테오젠", "KOSDAQ", MarketRegion.KR, listOf("alteogen")),
    PopularStockPreset("247540.KQ", "에코프로비엠", "KOSDAQ", MarketRegion.KR, listOf("에코프로bm")),
    PopularStockPreset("086520.KQ", "에코프로", "KOSDAQ", MarketRegion.KR, listOf("ecopro")),
    PopularStockPreset("028300.KQ", "HLB", "KOSDAQ", MarketRegion.KR, listOf("에이치엘비")),
    PopularStockPreset("277810.KQ", "레인보우로보틱스", "KOSDAQ", MarketRegion.KR, listOf("로봇", "레인보우")),
    PopularStockPreset("141080.KQ", "리가켐바이오", "KOSDAQ", MarketRegion.KR, listOf("리가켐")),
    PopularStockPreset("035900.KQ", "JYP Ent.", "KOSDAQ", MarketRegion.KR, listOf("제이와이피", "jyp")),
    PopularStockPreset("041510.KQ", "에스엠", "KOSDAQ", MarketRegion.KR, listOf("sm")),
    PopularStockPreset("069500.KS", "KODEX 200", "KOSPI ETF", MarketRegion.KR, listOf("코덱스200", "코스피200")),
    PopularStockPreset("360750.KS", "TIGER 미국S&P500", "KOSPI ETF", MarketRegion.KR, listOf("타이거", "에스앤피")),
    PopularStockPreset("133690.KS", "TIGER 미국나스닥100", "KOSPI ETF", MarketRegion.KR, listOf("나스닥100", "타이거")),
    PopularStockPreset("122630.KS", "KODEX 레버리지", "KOSPI ETF", MarketRegion.KR, listOf("레버리지"))
)

val POPULAR_US_STOCKS = listOf(
    PopularStockPreset("NVDA", "엔비디아 (NVIDIA)", "NASDAQ", MarketRegion.US, listOf("엔비디아", "nvidia")),
    PopularStockPreset("AAPL", "애플 (Apple)", "NASDAQ", MarketRegion.US, listOf("애플", "apple")),
    PopularStockPreset("TSLA", "테슬라 (Tesla)", "NASDAQ", MarketRegion.US, listOf("테슬라", "tesla")),
    PopularStockPreset("MSFT", "마이크로소프트", "NASDAQ", MarketRegion.US, listOf("마소", "microsoft")),
    PopularStockPreset("AMZN", "아마존 (Amazon)", "NASDAQ", MarketRegion.US, listOf("아마존", "amazon")),
    PopularStockPreset("META", "메타 (Meta)", "NASDAQ", MarketRegion.US, listOf("메타", "페이스북")),
    PopularStockPreset("GOOGL", "알파벳 A (Google)", "NASDAQ", MarketRegion.US, listOf("구글", "알파벳")),
    PopularStockPreset("AMD", "AMD", "NASDAQ", MarketRegion.US, listOf("암드")),
    PopularStockPreset("PLTR", "팔란티어 (Palantir)", "NASDAQ", MarketRegion.US, listOf("팔란티어")),
    PopularStockPreset("QQQ", "Invesco QQQ", "NASDAQ ETF", MarketRegion.US, listOf("나스닥")),
    PopularStockPreset("SPY", "SPDR S&P 500", "NYSE ETF", MarketRegion.US, listOf("스파이")),
    PopularStockPreset("SOXL", "반도체 3배 (SOXL)", "NYSE ETF", MarketRegion.US, listOf("속슬"))
)

private val KR_NAME_BY_SYMBOL: Map<String, String> = POPULAR_KR_STOCKS.associate { it.symbol to it.nameKo }

class MarketDataRepository {

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept", "application/json")
                .build()
            chain.proceed(request)
        }
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val primaryApi: YahooFinanceApi = Retrofit.Builder()
        .baseUrl("https://query1.finance.yahoo.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(YahooFinanceApi::class.java)

    private val fallbackApi: YahooFinanceApi = Retrofit.Builder()
        .baseUrl("https://query2.finance.yahoo.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(YahooFinanceApi::class.java)

    suspend fun fetchUsdKrwRate(): Double? = withContext(Dispatchers.IO) {
        val response = try {
            primaryApi.getStockChart(symbol = "KRW=X", interval = "5m", range = "1d", includePrePost = false)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            try {
                fallbackApi.getStockChart(symbol = "KRW=X", interval = "5m", range = "1d", includePrePost = false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return@withContext null
            }
        }
        val meta = response.chart?.result?.firstOrNull()?.meta
        val rate = meta?.regularMarketPrice ?: meta?.previousClose
        rate?.takeIf { it in 800.0..2500.0 }
    }

    suspend fun fetchQuotes(symbols: List<String>): Map<String, StockSessionData> = withContext(Dispatchers.IO) {
        val uniqueSymbols = symbols
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .distinct()

        if (uniqueSymbols.isEmpty()) return@withContext emptyMap()

        coroutineScope {
            uniqueSymbols.map { symbol ->
                async {
                    symbol to fetchSingleStock(symbol)
                }
            }.awaitAll()
                .mapNotNull { (symbol, data) -> data?.let { symbol to it } }
                .toMap()
        }
    }

    suspend fun fetchSingleStock(symbol: String): StockSessionData? = withContext(Dispatchers.IO) {
        val normalized = symbol.trim().uppercase()
        val response = try {
            primaryApi.getStockChart(symbol = normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (primaryErr: Exception) {
            Log.w(TAG, "Primary host failed for $normalized: ${primaryErr.message}")
            try {
                fallbackApi.getStockChart(symbol = normalized)
            } catch (e: CancellationException) {
                throw e
            } catch (fallbackErr: Exception) {
                Log.e(TAG, "Both hosts failed for $normalized: ${fallbackErr.message}")
                return@withContext null
            }
        }

        val result = response.chart?.result?.firstOrNull() ?: return@withContext null
        val meta = result.meta ?: return@withContext null

        val preWindow = meta.currentTradingPeriod?.pre
        val regWindow = meta.currentTradingPeriod?.regular
        val postWindow = meta.currentTradingPeriod?.post

        val timestamps = result.timestamp.orEmpty()
        val closes = result.indicators?.quote?.firstOrNull()?.close.orEmpty()

        val allPoints = mutableListOf<IntradayPoint>()
        val prePoints = mutableListOf<IntradayPoint>()
        val regularPoints = mutableListOf<IntradayPoint>()
        val postPoints = mutableListOf<IntradayPoint>()

        val pointCount = minOf(timestamps.size, closes.size)
        for (i in 0 until pointCount) {
            val price = closes[i] ?: continue
            if (price <= 0.0) continue
            val ts = timestamps[i]
            val session = classifyTimestamp(ts, preWindow, regWindow, postWindow)
            val point = IntradayPoint(timestampSec = ts, price = price, session = session)
            allPoints.add(point)
            when (session) {
                MarketSession.PRE_MARKET -> prePoints.add(point)
                MarketSession.REGULAR -> regularPoints.add(point)
                MarketSession.AFTER_HOURS -> postPoints.add(point)
                MarketSession.CLOSED -> Unit
            }
        }

        val prevClose = meta.chartPreviousClose
            ?: meta.previousClose
            ?: allPoints.firstOrNull()?.price
            ?: meta.regularMarketPrice
            ?: return@withContext null

        val regularPrice = meta.regularMarketPrice
            ?: regularPoints.lastOrNull()?.price
            ?: allPoints.lastOrNull()?.price
            ?: prevClose

        val regularQuote = SessionQuote(
            price = regularPrice,
            change = regularPrice - prevClose,
            changePercent = calcPercent(regularPrice, prevClose),
            timestampSec = meta.regularMarketTime ?: regularPoints.lastOrNull()?.timestampSec ?: 0L
        )

        val preQuote = prePoints.lastOrNull()?.let { pt ->
            SessionQuote(
                price = pt.price,
                change = pt.price - prevClose,
                changePercent = calcPercent(pt.price, prevClose),
                timestampSec = pt.timestampSec
            )
        }

        val postQuote = postPoints.lastOrNull()?.let { pt ->
            SessionQuote(
                price = pt.price,
                change = pt.price - regularPrice,
                changePercent = calcPercent(pt.price, regularPrice),
                timestampSec = pt.timestampSec
            )
        }

        val resolvedSymbol = meta.symbol ?: normalized
        val nowSec = System.currentTimeMillis() / 1000L
        val activeSession = determineActiveSession(nowSec, preWindow, regWindow, postWindow, preQuote, postQuote)
        val currency = currencyForSymbol(resolvedSymbol, meta.currency)
        val displayCompanyName = KR_NAME_BY_SYMBOL[resolvedSymbol]
            ?: meta.shortName?.takeIf { it.isNotBlank() }
            ?: meta.longName?.takeIf { it.isNotBlank() }
            ?: resolvedSymbol
        val displayExchange = when {
            resolvedSymbol.endsWith(".KS") -> "KOSPI"
            resolvedSymbol.endsWith(".KQ") -> "KOSDAQ"
            else -> meta.exchangeName ?: "US"
        }

        StockSessionData(
            symbol = resolvedSymbol,
            companyName = displayCompanyName,
            exchangeName = displayExchange,
            currency = currency,
            previousClose = prevClose,
            activeSession = activeSession,
            preMarket = preQuote,
            regularMarket = regularQuote,
            afterHours = postQuote,
            dayHigh = meta.regularMarketDayHigh,
            dayLow = meta.regularMarketDayLow,
            volume = meta.regularMarketVolume,
            chartPoints = allPoints,
            preStartSec = preWindow?.start,
            regularStartSec = regWindow?.start,
            postStartSec = postWindow?.start,
            fetchedAtMillis = System.currentTimeMillis()
        )
    }

    suspend fun searchStocks(query: String): List<StockSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val lower = trimmed.lowercase()

        // 1. Instant local match for Korean Hangul names, aliases, and US Hangul aliases
        val presetMatches = (POPULAR_KR_STOCKS + POPULAR_US_STOCKS)
            .filter { preset ->
                preset.symbol.lowercase().contains(lower) ||
                    preset.nameKo.lowercase().contains(lower) ||
                    preset.aliases.any { it.lowercase().contains(lower) }
            }
            .map { preset ->
                StockSearchResult(
                    symbol = preset.symbol,
                    shortName = preset.nameKo,
                    exchange = preset.exchange,
                    quoteType = "EQUITY",
                    region = preset.region
                )
            }

        // 2. If user typed a 6-digit Korean stock code (e.g. 005930), offer direct KOSPI (.KS) & KOSDAQ (.KQ)
        val numericCodeMatches = if (trimmed.matches(Regex("^\\d{6}$"))) {
            listOf(
                StockSearchResult(
                    symbol = "$trimmed.KS",
                    shortName = KR_NAME_BY_SYMBOL["$trimmed.KS"] ?: "코스피 종목 ($trimmed)",
                    exchange = "KOSPI",
                    quoteType = "EQUITY",
                    region = MarketRegion.KR
                ),
                StockSearchResult(
                    symbol = "$trimmed.KQ",
                    shortName = KR_NAME_BY_SYMBOL["$trimmed.KQ"] ?: "코스닥 종목 ($trimmed)",
                    exchange = "KOSDAQ",
                    quoteType = "EQUITY",
                    region = MarketRegion.KR
                )
            )
        } else emptyList()

        // 3. Query Yahoo Finance remote search API
        val remoteResults = try {
            val response = try {
                primaryApi.searchSymbols(query = trimmed)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                fallbackApi.searchSymbols(query = trimmed)
            }
            response.quotes.orEmpty()
                .filter { q ->
                    val sym = q.symbol.orEmpty()
                    val type = q.quoteType.orEmpty().uppercase()
                    sym.isNotBlank() && sym.length <= 12 && (type == "EQUITY" || type == "ETF")
                }
                .map { q ->
                    val sym = q.symbol.orEmpty().uppercase()
                    StockSearchResult(
                        symbol = sym,
                        shortName = KR_NAME_BY_SYMBOL[sym] ?: q.shortname ?: q.longname ?: sym,
                        exchange = when {
                            sym.endsWith(".KS") -> "KOSPI"
                            sym.endsWith(".KQ") -> "KOSDAQ"
                            else -> q.exchDisp ?: "US"
                        },
                        quoteType = q.quoteType ?: "EQUITY",
                        region = if (isKoreanSymbol(sym)) MarketRegion.KR else MarketRegion.US
                    )
                }
        } catch (e: CancellationException) {
            throw e
        } catch (err: Exception) {
            Log.w(TAG, "Remote search failed for $trimmed: ${err.message}")
            emptyList()
        }

        (presetMatches + numericCodeMatches + remoteResults)
            .distinctBy { it.symbol }
            .take(16)
    }

    private fun classifyTimestamp(
        ts: Long,
        pre: YahooPeriodWindow?,
        reg: YahooPeriodWindow?,
        post: YahooPeriodWindow?
    ): MarketSession {
        if (pre?.start != null && pre.end != null && ts >= pre.start && ts < pre.end) {
            return MarketSession.PRE_MARKET
        }
        if (reg?.start != null && reg.end != null && ts >= reg.start && ts <= reg.end) {
            return MarketSession.REGULAR
        }
        if (post?.start != null && post.end != null && ts >= post.start && ts <= post.end) {
            return MarketSession.AFTER_HOURS
        }
        return when {
            reg?.start != null && ts < reg.start -> MarketSession.PRE_MARKET
            reg?.end != null && ts > reg.end -> MarketSession.AFTER_HOURS
            else -> MarketSession.REGULAR
        }
    }

    private fun determineActiveSession(
        nowSec: Long,
        pre: YahooPeriodWindow?,
        reg: YahooPeriodWindow?,
        post: YahooPeriodWindow?,
        preQuote: SessionQuote?,
        postQuote: SessionQuote?
    ): MarketSession {
        if (pre?.start != null && pre.end != null && nowSec in pre.start until pre.end) {
            return MarketSession.PRE_MARKET
        }
        if (reg?.start != null && reg.end != null && nowSec in reg.start..reg.end) {
            return MarketSession.REGULAR
        }
        if (post?.start != null && post.end != null && nowSec in post.start..post.end) {
            return MarketSession.AFTER_HOURS
        }
        if (postQuote != null && post?.end != null && nowSec > post.end) {
            return MarketSession.CLOSED
        }
        if (preQuote != null && reg?.start != null && nowSec < reg.start) {
            return MarketSession.PRE_MARKET
        }
        return MarketSession.CLOSED
    }

    private fun calcPercent(current: Double, base: Double): Double {
        return if (base > 0.0) ((current - base) / base) * 100.0 else 0.0
    }

    private companion object {
        const val TAG = "MarketDataRepo"
    }
}
