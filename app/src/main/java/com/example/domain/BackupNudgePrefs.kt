package com.example.domain

import android.content.Context

/**
 * Tracks snooze state and eligibility for the non-intrusive 14-day backup reminder banner on Home.
 */
object BackupNudgePrefs {
    private const val PREFS_NAME = "sff_backup_nudge"
    private const val KEY_SNOOZED_UNTIL = "snoozed_until_millis"
    const val OVERDUE_DAYS = 14L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun shouldShowNudge(
        lastBackupAtMillis: Long,
        txCount: Int,
        snoozedUntilMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        if (txCount < 3) return false
        if (nowMillis < snoozedUntilMillis) return false
        if (lastBackupAtMillis <= 0L) return true
        val daysSince = ((nowMillis - lastBackupAtMillis).coerceAtLeast(0L)) / DAY_MS
        return daysSince >= OVERDUE_DAYS
    }

    fun shouldShowNudge(
        context: Context,
        settings: AppSettings,
        txCount: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val snoozedUntil = prefs.getLong(KEY_SNOOZED_UNTIL, 0L)
        return shouldShowNudge(settings.lastBackupAtMillis, txCount, snoozedUntil, nowMillis)
    }

    fun snooze(context: Context, days: Int = 7, nowMillis: Long = System.currentTimeMillis()) {
        val until = nowMillis + days.toLong() * DAY_MS
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_SNOOZED_UNTIL, until)
            .apply()
    }

    fun clearSnooze(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SNOOZED_UNTIL)
            .apply()
    }
}
