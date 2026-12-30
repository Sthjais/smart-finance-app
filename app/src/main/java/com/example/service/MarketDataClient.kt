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

data class MfSearchHit(val schemeCode: String, val schemeName: String)

data class MarketSyncResult(
    val overview: CachedMarketOverview,
    val updatedInvestments: List<InvestmentRecord>,
    val ok: Boolean,
    val message: String,
)

/**
 * Direct OkHttp market data client implementing exact APK_BUILD_GUIDE contracts.
 * Triggered strictly ONCE on app open (when syncOnOpen && online) or manual button tap.
 * Zero background polling loops.
 */
object MarketDataClient {
    private const val TROY_OZ_TO_GRAMS = 31.1034768

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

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
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) SmartFamilyFinance/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val result = JSONObject(body).optJSONObject("chart")
                    ?.optJSONArray("result")?.optJSONObject(0) ?: return null
                val meta = result.optJSONObject("meta") ?: return null
                val price = meta.optDouble("regularMarketPrice", 0.0)
                val prev = meta.optDouble("chartPreviousClose", meta.optDouble("previousClose", price))
                val pct = if (prev > 0.0) ((price - prev) / prev) * 100.0 else 0.0
                if (price > 0.0) price to pct else null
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
        val usdInrPair = fetchYahooQuote("INR=X")
        val goldUsd = fetchYahooQuote("GC=F")
        val silverUsd = fetchYahooQuote("SI=F")
        val platUsd = fetchYahooQuote("PL=F")
        val nifty = fetchYahooQuote("^NSEI")
        val sensex = fetchYahooQuote("^BSESN")

        val usdInr = usdInrPair?.first ?: currentOverview.usdInr.takeIf { it > 0.0 } ?: 84.5
        val goldPerGramPaise = goldUsd?.let { Money.toPaise((it.first * usdInr) / TROY_OZ_TO_GRAMS) }
            ?: currentOverview.gold24kPerGramPaise
        val silverPerGramPaise = silverUsd?.let { Money.toPaise((it.first * usdInr) / TROY_OZ_TO_GRAMS) }
            ?: currentOverview.silver999PerGramPaise
        val platPerGramPaise = platUsd?.let { Money.toPaise((it.first * usdInr) / TROY_OZ_TO_GRAMS) }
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

        val anyLive = usdInrPair != null || goldUsd != null || nifty != null || sensex != null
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
            errorNote = if (anyLive) "" else "Could not reach live feed — showing last cached rates",
        )

        MarketSyncResult(
            overview = overview,
            updatedInvestments = updatedInvestments,
            ok = anyLive,
            message = if (anyLive) "Live INR rates updated" else "Offline — using cached rates",
        )
    }

    @Suppress("unused")
    fun parseQuote(symbol: String, name: String, paise: Long): MarketQuote =
        MarketQuote(symbol, name, paise)
}
