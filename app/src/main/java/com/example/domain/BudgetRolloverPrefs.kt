package com.example.domain

import android.content.Context
import org.json.JSONArray

/**
 * Per-category Monthly Budget Rollover preferences stored in SharedPreferences
 * so Room schema remains cleanly at v6 with zero migration risk.
 */
object BudgetRolloverPrefs {
    private const val PREFS_NAME = "sff_budget_rollover"
    private const val KEY_ENABLED_CATEGORIES = "rollover_enabled_categories"

    fun getEnabledCategories(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_ENABLED_CATEGORIES, emptySet())?.toSet() ?: emptySet()
    }

    fun isEnabled(context: Context, category: String): Boolean {
        return category in getEnabledCategories(context)
    }

    fun setEnabled(context: Context, category: String, enabled: Boolean): Set<String> {
        val updated = getEnabledCategories(context).toMutableSet()
        if (enabled) updated.add(category) else updated.remove(category)
        save(context, updated)
        return updated
    }

    fun setAll(context: Context, categories: Collection<String>, enabled: Boolean): Set<String> {
        val updated = if (enabled) categories.filter { it.isNotBlank() }.toSet() else emptySet()
        save(context, updated)
        return updated
    }

    fun exportToJson(context: Context): JSONArray {
        val arr = JSONArray()
        getEnabledCategories(context).sorted().forEach { arr.put(it) }
        return arr
    }

    fun importFromJson(context: Context, arr: JSONArray) {
        val set = buildSet<String> {
            for (i in 0 until arr.length()) {
                val cat = arr.optString(i, "").trim()
                if (cat.isNotEmpty()) add(cat)
            }
        }
        save(context, set)
    }

    private fun save(context: Context, categories: Set<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ENABLED_CATEGORIES, categories)
            .apply()
    }
}
