package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import java.time.LocalTime

/**
 * One-shot evening expense reminder check executed on app open/resume (zero background polling loops).
 */
object ReminderHelper {
    private const val CHANNEL_ID = "sff_daily_reminder"
    private const val NOTIF_ID = 2001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_reminder),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            nm.createNotificationChannel(channel)
        }
    }

    private const val EVENING_DEDUP_PREFS = "sff_evening_reminder_log"

    fun parseTimeHourMinute(timeStr: String): Pair<Int, Int> {
        val parts = timeStr.trim().split(":")
        val hour = (parts.getOrNull(0)?.toIntOrNull() ?: 20).coerceIn(0, 23)
        val min = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)
        return hour to min
    }

    fun shouldShowEveningPrompt(enabled: Boolean, timeStr: String): Boolean {
        if (!enabled) return false
        val (hour, min) = parseTimeHourMinute(timeStr)
        val now = LocalTime.now()
        return !now.isBefore(LocalTime.of(hour, min))
    }

    fun postReminderNotification(
        context: Context,
        isHindi: Boolean = false,
        respectDailyDedup: Boolean = true,
    ): Boolean {
        val todayKey = java.time.LocalDate.now().toString()
        val dedupPrefs = context.getSharedPreferences(EVENING_DEDUP_PREFS, Context.MODE_PRIVATE)
        if (respectDailyDedup && dedupPrefs.getString("last_posted_day", "") == todayKey) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        val title = if (isHindi) "आज का खर्च दर्ज किया?" else context.getString(R.string.notif_reminder_title)
        val body = if (isHindi) "दिन का हिसाब पूरा करने के लिए आज के लेनदेन जोड़ें।" else context.getString(R.string.notif_reminder_body)
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID, notif)
        dedupPrefs.edit().putString("last_posted_day", todayKey).apply()
        return true
    }

    /**
     * Posts at most one 80% warning and one 100% overspent alert per category per month.
     * Respects Android 13+ POST_NOTIFICATIONS runtime permission safely.
     */
    fun postBudgetAlertIfNeeded(
        context: Context,
        category: String,
        yearMonth: String,
        pctUsed: Int,
        isOverBudget: Boolean,
        isHindi: Boolean = false,
    ): Boolean {
        val level = when {
            isOverBudget || pctUsed >= 100 -> 100
            pctUsed >= 80 -> 80
            else -> return false
        }
        val prefs = context.getSharedPreferences("sff_budget_alerts", Context.MODE_PRIVATE)
        val key = "$yearMonth|${category.lowercase()}|$level"
        if (prefs.getBoolean(key, false)) return false
        prefs.edit().putBoolean(key, true).apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        val title = if (isHindi) {
            if (level >= 100) "बजट सीमा पार: $category" else "बजट चेतावनी ($pctUsed%): $category"
        } else {
            if (level >= 100) "Budget Exceeded: $category" else "Budget Warning ($pctUsed%): $category"
        }
        val body = if (isHindi) {
            if (level >= 100) "इस महीने $category का बजट पार हो गया है।" else "$category का $pctUsed% बजट उपयोग हो चुका है।"
        } else {
            if (level >= 100) "You have crossed your monthly cap for $category." else "You have used $pctUsed% of your monthly $category cap."
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID + 10 + (key.hashCode() and 0xFF), notif)
        return true
    }

    fun postScheduledDueNotification(
        context: Context,
        title: String,
        body: String,
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID + 50, notif)
        return true
    }
}
