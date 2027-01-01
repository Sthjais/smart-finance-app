package com.example.domain

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * User-configurable and preset keyword -> category / paymentMethod / #tag auto-tagging rule.
 * Stored in SharedPreferences so Room schema stays cleanly at v6 with zero migration risk.
 */
data class AutoTagRule(
    val id: String = UUID.randomUUID().toString(),
    val keyword: String,
    val category: String,
    val paymentMethod: String? = null,
    val tag: String? = null
)

object AutoTagRules {

    val PRESET_INDIAN_RULES: List<AutoTagRule> = listOf(
        AutoTagRule(id = "preset_swiggy", keyword = "swiggy", category = "Food", paymentMethod = "UPI", tag = "delivery"),
        AutoTagRule(id = "preset_zomato", keyword = "zomato", category = "Food", paymentMethod = "UPI", tag = "delivery"),
        AutoTagRule(id = "preset_dmart", keyword = "dmart", category = "Groceries", paymentMethod = "UPI", tag = "grocery"),
        AutoTagRule(id = "preset_blinkit", keyword = "blinkit", category = "Groceries", paymentMethod = "UPI", tag = "quick"),
        AutoTagRule(id = "preset_bigbasket", keyword = "bigbasket", category = "Groceries", paymentMethod = "UPI", tag = "grocery"),
        AutoTagRule(id = "preset_zepto", keyword = "zepto", category = "Groceries", paymentMethod = "UPI", tag = "quick"),
        AutoTagRule(id = "preset_uber", keyword = "uber", category = "Transport", paymentMethod = "UPI", tag = "commute"),
        AutoTagRule(id = "preset_ola", keyword = "ola", category = "Transport", paymentMethod = "UPI", tag = "commute"),
        AutoTagRule(id = "preset_petrol", keyword = "petrol", category = "Transport", paymentMethod = "UPI", tag = "fuel"),
        AutoTagRule(id = "preset_hpcl", keyword = "hpcl", category = "Transport", paymentMethod = "UPI", tag = "fuel"),
        AutoTagRule(id = "preset_netflix", keyword = "netflix", category = "Entertainment", paymentMethod = "Card", tag = "subscription"),
        AutoTagRule(id = "preset_hotstar", keyword = "hotstar", category = "Entertainment", paymentMethod = "UPI", tag = "subscription"),
        AutoTagRule(id = "preset_spotify", keyword = "spotify", category = "Entertainment", paymentMethod = "UPI", tag = "subscription"),
        AutoTagRule(id = "preset_school", keyword = "school", category = "Education", paymentMethod = "Bank", tag = "fees"),
        AutoTagRule(id = "preset_tuition", keyword = "tuition", category = "Education", paymentMethod = "UPI", tag = "fees"),
        AutoTagRule(id = "preset_electricity", keyword = "electricity", category = "Utilities", paymentMethod = "UPI", tag = "bill"),
        AutoTagRule(id = "preset_jio", keyword = "jio", category = "Utilities", paymentMethod = "UPI", tag = "recharge"),
        AutoTagRule(id = "preset_airtel", keyword = "airtel", category = "Utilities", paymentMethod = "UPI", tag = "recharge")
    )

    /**
     * Returns the first rule whose keyword appears in [description] (case-insensitive),
     * preferring longer/more specific keywords first.
     */
    fun matchRule(description: String, rules: List<AutoTagRule>): AutoTagRule? {
        val haystack = description.trim().lowercase()
        if (haystack.isEmpty() || rules.isEmpty()) return null
        return rules
            .filter { it.keyword.isNotBlank() }
            .sortedByDescending { it.keyword.trim().length }
            .firstOrNull { rule -> haystack.contains(rule.keyword.trim().lowercase()) }
    }

    /**
     * Appends `#tag` (without duplicating) to a note/description string.
     */
    fun appendTag(existingNote: String, rawTag: String): String {
        val cleanTag = rawTag.trim().removePrefix("#").replace(Regex("\\s+"), "")
        if (cleanTag.isEmpty()) return existingNote
        val token = "#$cleanTag"
        val current = existingNote.trim()
        val hasTag = Regex("(?i)(^|\\s)#${Regex.escape(cleanTag)}(\\s|$)").containsMatchIn(current)
        if (hasTag) return existingNote
        return if (current.isEmpty()) token else "$current $token"
    }
}

object AutoTagRulePrefs {
    private const val PREFS_NAME = "sff_auto_tag_rules"
    private const val KEY_RULES_JSON = "rules_json"
    private const val KEY_INITIALIZED = "rules_initialized"

    fun loadRules(context: Context): List<AutoTagRule> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            return AutoTagRules.PRESET_INDIAN_RULES
        }
        val raw = prefs.getString(KEY_RULES_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val keyword = obj.optString("keyword").trim()
                    val category = obj.optString("category").trim()
                    if (keyword.isNotEmpty() && category.isNotEmpty()) {
                        add(
                            AutoTagRule(
                                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                keyword = keyword,
                                category = category,
                                paymentMethod = obj.optString("paymentMethod").takeIf { it.isNotBlank() },
                                tag = obj.optString("tag").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRules(context: Context, rules: List<AutoTagRule>) {
        val arr = JSONArray()
        rules.forEach { rule ->
            arr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("keyword", rule.keyword.trim())
                    put("category", rule.category.trim())
                    put("paymentMethod", rule.paymentMethod.orEmpty())
                    put("tag", rule.tag.orEmpty())
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INITIALIZED, true)
            .putString(KEY_RULES_JSON, arr.toString())
            .apply()
    }

    fun addRule(context: Context, rule: AutoTagRule): List<AutoTagRule> {
        val normalized = rule.copy(
            keyword = rule.keyword.trim(),
            category = rule.category.trim(),
            paymentMethod = rule.paymentMethod?.trim()?.takeIf { it.isNotEmpty() },
            tag = rule.tag?.trim()?.removePrefix("#")?.takeIf { it.isNotEmpty() }
        )
        val current = loadRules(context).filterNot {
            it.id == normalized.id || it.keyword.equals(normalized.keyword, ignoreCase = true)
        }
        val updated = listOf(normalized) + current
        saveRules(context, updated)
        return updated
    }

    fun deleteRule(context: Context, ruleId: String): List<AutoTagRule> {
        val updated = loadRules(context).filterNot { it.id == ruleId }
        saveRules(context, updated)
        return updated
    }

    fun restorePresets(context: Context): List<AutoTagRule> {
        val current = loadRules(context)
        val existingKeys = current.map { it.keyword.lowercase() }.toSet()
        val missing = AutoTagRules.PRESET_INDIAN_RULES.filterNot { it.keyword.lowercase() in existingKeys }
        val merged = current + missing
        saveRules(context, merged)
        return merged
    }
}
