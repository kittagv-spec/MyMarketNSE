package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

interface NseMarketApiService {
    @GET("v8/finance/chart/{symbol}")
    suspend fun getChart(
        @Path("symbol") symbol: String,
        @Query("range") range: String = "1d",
        @Query("interval") interval: String = "5m",
        @Query("includePrePost") includePrePost: Boolean = false
    ): YahooChartResponse

    @GET("v10/finance/quoteSummary/{symbol}")
    suspend fun getQuoteSummary(
        @Path("symbol") symbol: String,
        @Query("modules") modules: String = "assetProfile,summaryDetail,defaultKeyStatistics,financialData,price",
        @Query("crumb") crumb: String? = null
    ): YahooQuoteSummaryResponse

    @GET("v1/finance/search")
    suspend fun searchSymbols(
        @Query("q") query: String,
        @Query("quotesCount") quotesCount: Int = 15,
        @Query("newsCount") newsCount: Int = 0
    ): YahooSearchResponse

    @GET("v7/finance/quote")
    suspend fun getBatchQuotes(
        @Query("symbols") symbols: String,
        @Query("crumb") crumb: String? = null
    ): YahooQuoteResponse

    @POST("v1/finance/screener")
    suspend fun runScreener(
        @Body body: RequestBody,
        @Query("crumb") crumb: String? = null,
        @Query("lang") lang: String = "en-IN",
        @Query("region") region: String = "IN",
        @Query("formatted") formatted: Boolean = false
    ): YahooScreenerResponse
}

object NseApiClient {
    private val cookieStore = ConcurrentHashMap<String, List<Cookie>>()

    private val memoryCookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            cookieStore[url.host] = cookies
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            return cookieStore[url.host].orEmpty()
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(memoryCookieJar)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    )
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val primaryService: NseMarketApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://query1.finance.yahoo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(NseMarketApiService::class.java)
    }

    val fallbackService: NseMarketApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://query2.finance.yahoo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(NseMarketApiService::class.java)
    }

    @Volatile
    private var cachedCrumb: String? = null

    suspend fun fetchOrGetCrumb(): String? = withContext(Dispatchers.IO) {
        cachedCrumb?.let { return@withContext it }
        try {
            val initReq = Request.Builder().url("https://fc.yahoo.com").get().build()
            okHttpClient.newCall(initReq).execute().close()
            val crumbReq = Request.Builder()
                .url("https://query1.finance.yahoo.com/v1/test/getcrumb")
                .get()
                .build()
            okHttpClient.newCall(crumbReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string()?.trim()
                    if (!body.isNullOrBlank() && !body.contains("Too Many", ignoreCase = true)) {
                        cachedCrumb = body
                        return@withContext body
                    }
                }
            }
        } catch (_: Exception) {
        }
        null
    }
}
