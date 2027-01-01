package com.example.domain

import android.content.Context
import org.json.JSONObject

/**
 * Remembers the last used payment method and family member per category,
 * with a global last-used fallback for 2-second transaction logging.
 */
object SmartDefaultsPrefs {
    private const val PREFS_NAME = "sff_smart_defaults"
    private const val KEY_LAST_METHOD = "last_method_global"
    private const val KEY_LAST_MEMBER = "last_member_global"
    private const val KEY_CAT_METHOD_PREFIX = "cat_method_"
    private const val KEY_CAT_MEMBER_PREFIX = "cat_member_"

    fun recordChoice(
        context: Context,
        category: String,
        paymentMethod: String?,
        memberId: String?
    ) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        val keyCat = sanitizeKey(category)
        if (!paymentMethod.isNullOrBlank()) {
            editor.putString(KEY_LAST_METHOD, paymentMethod)
            if (keyCat.isNotEmpty()) {
                editor.putString(KEY_CAT_METHOD_PREFIX + keyCat, paymentMethod)
            }
        }
        if (!memberId.isNullOrBlank()) {
            editor.putString(KEY_LAST_MEMBER, memberId)
            if (keyCat.isNotEmpty()) {
                editor.putString(KEY_CAT_MEMBER_PREFIX + keyCat, memberId)
            }
        }
        editor.apply()
    }

    /**
     * Returns Pair(paymentMethod, memberId) preferring category-specific history,
     * falling back to the global last-used choice.
     */
    fun getDefaults(context: Context, category: String): Pair<String?, String?> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val keyCat = sanitizeKey(category)
        val method = (if (keyCat.isNotEmpty()) prefs.getString(KEY_CAT_METHOD_PREFIX + keyCat, null) else null)
            ?: prefs.getString(KEY_LAST_METHOD, null)
        val member = (if (keyCat.isNotEmpty()) prefs.getString(KEY_CAT_MEMBER_PREFIX + keyCat, null) else null)
            ?: prefs.getString(KEY_LAST_MEMBER, null)
        return method to member
    }

    fun exportToJson(context: Context): JSONObject {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val obj = JSONObject()
        prefs.all.forEach { (k, v) ->
            if (v is String && v.isNotBlank()) obj.put(k, v)
        }
        return obj
    }

    fun importFromJson(context: Context, obj: JSONObject) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optString(k, "")
            if (v.isNotBlank()) editor.putString(k, v)
        }
        editor.apply()
    }

    private fun sanitizeKey(category: String): String {
        return category.trim().lowercase().replace(Regex("[^a-z0-9_]"), "_")
    }
}
