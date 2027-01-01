package com.example.domain

import android.content.Context
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

/**
 * Stores optional per-group participant UPI IDs in SharedPreferences so Room stays at v6.
 */
object SplitUpiPrefs {
    private const val PREFS_NAME = "sff_split_upi"

    private fun key(groupId: String, personName: String): String =
        "${groupId.trim()}|${personName.trim().lowercase(Locale.ROOT)}"

    fun isValidUpiId(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        val regex = Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z]{2,64}$")
        return regex.matches(trimmed)
    }

    fun buildUpiPayUri(
        upiId: String,
        payeeName: String,
        amountPaise: Long,
        note: String = "Bill Split Settlement",
    ): String {
        val cleanUpi = upiId.trim()
        if (!isValidUpiId(cleanUpi)) return ""
        val rupees = (amountPaise.coerceAtLeast(0L) / 100.0)
        val amtStr = String.format(Locale.US, "%.2f", rupees)
        val encName = URLEncoder.encode(payeeName.trim().ifBlank { "Friend" }, "UTF-8").replace("+", "%20")
        val encNote = URLEncoder.encode(note.trim().take(60).ifBlank { "Settlement" }, "UTF-8").replace("+", "%20")
        return if (amountPaise > 0L) {
            "upi://pay?pa=$cleanUpi&pn=$encName&am=$amtStr&cu=INR&tn=$encNote"
        } else {
            "upi://pay?pa=$cleanUpi&pn=$encName&cu=INR&tn=$encNote"
        }
    }

    fun getUpiMap(context: Context, groupId: String, participants: Collection<String>): Map<String, String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return buildMap {
            for (name in participants) {
                val clean = name.trim()
                val v = prefs.getString(key(groupId, clean), "").orEmpty().trim()
                if (v.isNotEmpty()) put(clean, v)
            }
        }
    }

    fun saveUpiMap(context: Context, groupId: String, map: Map<String, String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        map.forEach { (person, upi) ->
            val k = key(groupId, person)
            val trimmed = upi.trim()
            if (trimmed.isEmpty()) editor.remove(k) else editor.putString(k, trimmed)
        }
        editor.apply()
    }

    fun exportToJson(context: Context): JSONObject {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return JSONObject().apply {
            prefs.all.forEach { (k, v) ->
                if (v is String && v.isNotBlank()) put(k, v)
            }
        }
    }

    fun importFromJson(context: Context, obj: JSONObject) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k, "").trim()
            if (v.isNotEmpty()) editor.putString(k, v)
        }
        editor.apply()
    }
}
