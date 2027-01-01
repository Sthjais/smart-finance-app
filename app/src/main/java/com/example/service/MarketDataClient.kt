package com.example.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.domain.CachedMarketOverview
import com.example.domain.InvestmentRecord
import com.example.domain.MarketQuote
import com.example.domain.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

data class MfSearchHit(val schemeCode: String, val schemeName: String)

data class MarketSyncResult(
    val overview: CachedMarketOverview,
    val updatedInvestments: List<InvestmentRecord>,
    val ok: Boolean,
    val message: String,
)

/**
 * Direct OkHttp market data client with India retail bullion pricing adjustments
 * (6% import duty + 3% GST) and zero-key secondary live fallbacks.
 * Triggered strictly ONCE on app open (when syncOnOpen && online) or manual button tap.
 * Zero background polling loops.
 */
object MarketDataClient {
    const val TROY_OZ_TO_GRAMS = 31.1034768
    const val INDIA_IMPORT_DUTY_PCT = 0.06 // 5% BCD + 1% AIDC (effective post-Budget 2024)
    const val INDIA_GST_PCT = 0.03         // 3% GST on gold/silver/platinum bullion
    const val INDIA_BULLION_FACTOR = (1.0 + INDIA_IMPORT_DUTY_PCT) * (1.0 + INDIA_GST_PCT) // 1.0918
    const val PURITY_22K_FACTOR = 22.0 / 24.0
    private const val FALLBACK_USD_INR = 86.8

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    /**
     * Pure helper converting international USD/troy-oz spot price to INR/gram (paise),
     * optionally including Indian import duty (6%) + GST (3%) for realistic retail pricing.
     */
    fun computeIndiaBullionPerGramPaise(
        usdPerOz: Double,
        usdInr: Double,
        includeIndiaDutyAndGst: Boolean = true,
    ): Long {
        if (usdPerOz <= 0.0 || usdInr <= 0.0) return 0L
        val spotInrPerGram = (usdPerOz * usdInr) / TROY_OZ_TO_GRAMS
        val adjusted = if (includeIndiaDutyAndGst) spotInrPerGram * INDIA_BULLION_FACTOR else spotInrPerGram
        return Money.toPaise(adjusted)
    }

    /**
     * Derives 22K (916) gold per gram from 24K (999) gold per gram using exact 22/24 purity ratio.
     */
    fun computeGold22kPerGramPaise(gold24kPerGramPaise: Long): Long =
        if (gold24kPerGramPaise <= 0L) 0L
        else (gold24kPerGramPaise * PURITY_22K_FACTOR).roundToLong()

    /**
     * Pure helper computing accurate 1-day percentage change (avoiding Yahoo's 5-day chartPreviousClose bug).
     */
    fun computeOneDayChangePct(
        latestPrice: Double,
        metaPreviousClose: Double?,
        dailyCloses: List<Double>,
        chartPreviousClose: Double?,
    ): Double {
        if (latestPrice <= 0.0) return 0.0
        val prevFromCloses = dailyCloses
            .filter { it.isFinite() && it > 0.0 }
            .let { list ->
                if (list.size >= 2) {
                    // Use previous trading day's close relative to latest quote
                    val last = list.last()
                    if (kotlin.math.abs(last - latestPrice) / latestPrice < 0.0005) list[list.size - 2]
                    else list.last()
                } else null
            }
        val basePrev = listOfNotNull(
            metaPreviousClose?.takeIf { it.isFinite() && it > 0.0 },
            prevFromCloses,
            chartPreviousClose?.takeIf { it.isFinite() && it > 0.0 },
        ).firstOrNull() ?: return 0.0
        return ((latestPrice - basePrev) / basePrev) * 100.0
    }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun fetchYahooQuote(ticker: String): Pair<Double, Double>? {
        return runCatching {
            val encoded = URLEncoder.encode(ticker, "UTF-8")
            val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=1d&range=5d"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) SuperFinance/1.0")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val result = JSONObject(body).optJSONObject("chart")
                    ?.optJSONArray("result")?.optJSONObject(0) ?: return null
                val meta = result.optJSONObject("meta") ?: return null
                val price = meta.optDouble("regularMarketPrice", 0.0)
                if (!price.isFinite() || price <= 0.0) return null

                val metaPrev = meta.optDouble("previousClose", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
                    ?: meta.optDouble("regularMarketPreviousClose", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
                val chartPrev = meta.optDouble("chartPreviousClose", Double.NaN).takeIf { it.isFinite() && it > 0.0 }

                val closesArr = result.optJSONObject("indicators")
                    ?.optJSONArray("quote")?.optJSONObject(0)
                    ?.optJSONArray("close")
                val closes = buildList {
                    if (closesArr != null) {
                        for (i in 0 until closesArr.length()) {
                            if (!closesArr.isNull(i)) {
                                val v = closesArr.optDouble(i, Double.NaN)
                                if (v.isFinite() && v > 0.0) add(v)
                            }
                        }
                    }
                }
                val pct = computeOneDayChangePct(price, metaPrev, closes, chartPrev)
                price to pct
            }
        }.getOrNull()
    }

    /** Secondary zero-key live USD/INR FX source. */
    private fun fetchOpenErUsdInr(): Double? {
        return runCatching {
            val req = Request.Builder()
                .url("https://open.er-api.com/v6/latest/USD")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val rates = JSONObject(body).optJSONObject("rates") ?: return null
                rates.optDouble("INR", Double.NaN).takeIf { it.isFinite() && it > 40.0 }
            }
        }.getOrNull()
    }

    /** Secondary zero-key live spot metal price in USD/troy-oz (XAU, XAG, XPT). */
    private fun fetchGoldApiSpotUsd(symbol: String): Double? {
        return runCatching {
            val req = Request.Builder()
                .url("https://api.gold-api.com/price/$symbol")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                JSONObject(body).optDouble("price", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
            }
        }.getOrNull()
    }

    private fun fetchAmfiNav(schemeCode: String): Double? {
        return runCatching {
            val url = "https://api.mfapi.in/mf/$schemeCode"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val data = JSONObject(body).optJSONArray("data") ?: return null
                if (data.length() == 0) return null
                data.getJSONObject(0).optString("nav").toDoubleOrNull()
            }
        }.getOrNull()
    }

    suspend fun searchMutualFunds(query: String): List<MfSearchHit> = withContext(Dispatchers.IO) {
        if (query.trim().length < 2) return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://api.mfapi.in/mf/search?q=$encoded"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONArray(resp.body?.string() ?: "[]")
                val hits = mutableListOf<MfSearchHit>()
                for (i in 0 until minOf(12, arr.length())) {
                    val o = arr.getJSONObject(i)
                    hits.add(MfSearchHit(o.optString("schemeCode"), o.optString("schemeName")))
                }
                hits
            }
        }.getOrDefault(emptyList())
    }

    suspend fun syncOverviewAndHoldings(
        currentOverview: CachedMarketOverview,
        investments: List<InvestmentRecord>,
    ): MarketSyncResult = withContext(Dispatchers.IO) {
        // Primary FX (OpenER is very reliable and updated daily from central bank rates) + Yahoo fallback
        val liveUsdInr = fetchOpenErUsdInr() ?: fetchYahooQuote("INR=X")?.first

        // Primary metals from gold-api.com spot feeds with Yahoo Finance futures fallback
        val goldUsd = fetchGoldApiSpotUsd("XAU") ?: fetchYahooQuote("GC=F")?.first
        val silverUsd = fetchGoldApiSpotUsd("XAG") ?: fetchYahooQuote("SI=F")?.first
        val platUsd = fetchGoldApiSpotUsd("XPT") ?: fetchYahooQuote("PL=F")?.first

        val nifty = fetchYahooQuote("^NSEI")
        val sensex = fetchYahooQuote("^BSESN")

        val usdInr = liveUsdInr ?: currentOverview.usdInr.takeIf { it > 40.0 } ?: FALLBACK_USD_INR
        val goldPerGramPaise = goldUsd?.let { computeIndiaBullionPerGramPaise(it, usdInr, includeIndiaDutyAndGst = true) }
            ?: currentOverview.gold24kPerGramPaise
        val silverPerGramPaise = silverUsd?.let { computeIndiaBullionPerGramPaise(it, usdInr, includeIndiaDutyAndGst = true) }
            ?: currentOverview.silver999PerGramPaise
        val platPerGramPaise = platUsd?.let { computeIndiaBullionPerGramPaise(it, usdInr, includeIndiaDutyAndGst = true) }
            ?: currentOverview.platinumPerGramPaise

        val quotesJson = JSONObject()
        val updatedInvestments = investments.map { inv ->
            val sym = inv.symbol.trim()
            if (sym.isBlank()) return@map inv
            val newPricePaise: Long? = when {
                sym.equals("GOLD_INR_GRAM", true) -> goldPerGramPaise.takeIf { it > 0L }
                sym.all { it.isDigit() } && sym.length in 5..7 -> fetchAmfiNav(sym)?.let { Money.toPaise(it) }
                else -> {
                    val ticker = if (sym.contains(".")) sym else "$sym.NS"
                    val q = fetchYahooQuote(ticker)
                    q?.let {
                        val inr = if (ticker.endsWith(".US", true)) it.first * usdInr else it.first
                        Money.toPaise(inr)
                    }
                }
            }
            if (newPricePaise != null && newPricePaise > 0L) {
                quotesJson.put(sym, newPricePaise)
                val newVal = if (inv.units > 0.0) (Money.fromPaise(newPricePaise) * inv.units).let { Money.toPaise(it) } else inv.currentValuePaise
                inv.copy(
                    latestPricePaise = newPricePaise,
                    currentValuePaise = newVal,
                    lastUpdatedAt = System.currentTimeMillis(),
                )
            } else inv
        }

        val anyLive = liveUsdInr != null || goldUsd != null || silverUsd != null || nifty != null || sensex != null
        val partialNote = when {
            !anyLive -> "Could not reach live feed — showing last cached rates"
            goldUsd == null && silverUsd == null -> "Indices updated; bullion feed temporarily unavailable"
            nifty == null && sensex == null -> "Bullion & FX updated; index feed temporarily unavailable"
            else -> ""
        }
        val overview = currentOverview.copy(
            fetchedAt = if (anyLive) System.currentTimeMillis() else currentOverview.fetchedAt,
            usdInr = usdInr,
            gold24kPerGramPaise = goldPerGramPaise,
            silver999PerGramPaise = silverPerGramPaise,
            platinumPerGramPaise = platPerGramPaise,
            nifty50 = nifty?.first ?: currentOverview.nifty50,
            niftyChangePct = nifty?.second ?: currentOverview.niftyChangePct,
            sensex = sensex?.first ?: currentOverview.sensex,
            sensexChangePct = sensex?.second ?: currentOverview.sensexChangePct,
            holdingQuotesJson = quotesJson.toString(),
            errorNote = partialNote,
        )

        MarketSyncResult(
            overview = overview,
            updatedInvestments = updatedInvestments,
            ok = anyLive,
            message = if (anyLive) "Live India INR rates updated (incl. 6% duty + 3% GST)" else "Offline — using cached rates",
        )
    }

    @Suppress("unused")
    fun parseQuote(symbol: String, name: String, paise: Long): MarketQuote =
        MarketQuote(symbol, name, paise)
}
