package com.example.domain

import android.content.Context
import com.example.service.StatementParser
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stores named CSV bank statement column-mapping profiles in SharedPreferences
 * (e.g. HDFC, SBI, ICICI, Axis) so monthly imports apply in one tap. Room stays at v6.
 */
data class SavedCsvProfile(
    val name: String,
    val mapping: StatementParser.CsvColumnMapping,
)

object CsvProfilePrefs {
    private const val PREFS_NAME = "sff_csv_profiles"
    private const val KEY_PROFILES = "profiles_json"

    fun loadAll(context: Context): List<SavedCsvProfile> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROFILES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isEmpty()) continue
                    val fmtName = obj.optString("dateFormat", StatementParser.CsvDateFormat.AUTO.name)
                    val dateFormat = StatementParser.CsvDateFormat.entries.firstOrNull { it.name == fmtName }
                        ?: StatementParser.CsvDateFormat.AUTO
                    add(
                        SavedCsvProfile(
                            name = name,
                            mapping = StatementParser.CsvColumnMapping(
                                headerRowIndex = obj.optInt("headerRowIndex", 0),
                                dateCol = obj.optInt("dateCol", 0),
                                descCol = obj.optInt("descCol", 1),
                                useSingleAmountColumn = obj.optBoolean("useSingleAmountColumn", false),
                                debitCol = obj.optInt("debitCol", 2),
                                creditCol = obj.optInt("creditCol", 3),
                                amountCol = obj.optInt("amountCol", 2),
                                drCrCol = obj.optInt("drCrCol", -1),
                                dateFormat = dateFormat,
                            ),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, profile: SavedCsvProfile): List<SavedCsvProfile> {
        val cleanName = profile.name.trim()
        if (cleanName.isEmpty()) return loadAll(context)
        val current = loadAll(context).filterNot { it.name.equals(cleanName, ignoreCase = true) }
        val updated = listOf(profile.copy(name = cleanName)) + current
        persist(context, updated)
        return updated
    }

    fun delete(context: Context, name: String): List<SavedCsvProfile> {
        val updated = loadAll(context).filterNot { it.name.equals(name.trim(), ignoreCase = true) }
        persist(context, updated)
        return updated
    }

    private fun persist(context: Context, profiles: List<SavedCsvProfile>) {
        val arr = JSONArray()
        profiles.take(12).forEach { p ->
            val m = p.mapping
            arr.put(
                JSONObject().apply {
                    put("name", p.name)
                    put("headerRowIndex", m.headerRowIndex)
                    put("dateCol", m.dateCol)
                    put("descCol", m.descCol)
                    put("useSingleAmountColumn", m.useSingleAmountColumn)
                    put("debitCol", m.debitCol)
                    put("creditCol", m.creditCol)
                    put("amountCol", m.amountCol)
                    put("drCrCol", m.drCrCol)
                    put("dateFormat", m.dateFormat.name)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROFILES, arr.toString())
            .apply()
    }
}
