package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppDatabase
import com.example.domain.AlertSchedulePrefs
import com.example.domain.Money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Calendar

/**
 * Schedules and delivers offline morning Bill, EMI & Payday notifications via AlarmManager.setInexactRepeating
 * (zero SCHEDULE_EXACT_ALARM permission, zero network calls).
 */
object MorningAlertScheduler {
    const val ACTION_MORNING_ALERTS = "com.example.ACTION_MORNING_ALERTS"
    private const val REQ_CODE = 4201

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MorningAlertReceiver::class.java).apply {
            action = ACTION_MORNING_ALERTS
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun syncSchedule(context: Context) {
        val config = AlertSchedulePrefs.load(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = pendingIntent(context)
        if (!config.enabled) {
            am.cancel(pi)
            return
        }
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, config.alertHour)
            set(Calendar.MINUTE, config.alertMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        runCatching {
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pi,
            )
        }
    }
}

object EveningReminderScheduler {
    const val ACTION_EVENING_REMINDER = "com.example.ACTION_EVENING_REMINDER"
    private const val REQ_CODE = 4202

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MorningAlertReceiver::class.java).apply {
            action = ACTION_EVENING_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun syncSchedule(context: Context, enabled: Boolean, timeStr: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = pendingIntent(context)
        if (!enabled) {
            am.cancel(pi)
            return
        }
        val (hour, minute) = ReminderHelper.parseTimeHourMinute(timeStr)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        runCatching {
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pi,
            )
        }
    }
}

class MorningAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED) {
            MorningAlertScheduler.syncSchedule(context)
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settings = AppDatabase.getInstance(context).financeDao().getSettingsOnce()
                    if (settings != null) {
                        EveningReminderScheduler.syncSchedule(
                            context,
                            settings.eveningReminderEnabled,
                            settings.eveningReminderTime,
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        if (action == EveningReminderScheduler.ACTION_EVENING_REMINDER) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settings = AppDatabase.getInstance(context).financeDao().getSettingsOnce()
                    if (settings?.eveningReminderEnabled == true) {
                        ReminderHelper.postReminderNotification(
                            context = context,
                            isHindi = settings.language == "hi",
                            respectDailyDedup = true,
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        if (action != MorningAlertScheduler.ACTION_MORNING_ALERTS) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val config = AlertSchedulePrefs.load(context)
                if (!config.enabled) return@launch
                val today = LocalDate.now()
                val dedupPrefs = context.getSharedPreferences("sff_morning_alert_log", Context.MODE_PRIVATE)
                val todayKey = today.toString()
                if (dedupPrefs.getString("last_posted_day", "") == todayKey) return@launch

                val dao = AppDatabase.getInstance(context).financeDao()
                val settings = dao.getSettingsOnce()
                val bills = dao.observeBillDeadlines().first().map { it.toDomain() }
                val recurring = dao.observeRecurring().first().map { it.toDomain() }
                val alerts = AlertSchedulePrefs.computeUpcomingAlerts(bills, recurring, today, config)
                if (alerts.isEmpty()) return@launch

                val isHi = settings?.language == "hi"
                val hide = settings?.hideAmounts == true
                val first = alerts.first()
                val amountLabel = if (first.amountPaise > 0L) " (${Money.formatINRCompact(first.amountPaise, hide)})" else ""
                val title = if (isHi) {
                    if (alerts.size == 1) "आज / आगामी रिमाइंडर: ${first.title}"
                    else "${alerts.size} बिल / पे-डे रिमाइंडर"
                } else {
                    if (alerts.size == 1) "Upcoming: ${first.title}"
                    else "${alerts.size} Bills & Payday Reminders"
                }
                val whenText = when {
                    first.daysAway < 0L -> if (isHi) "${-first.daysAway} दिन बकाया" else "${-first.daysAway}d overdue"
                    first.daysAway == 0L -> if (isHi) "आज देय" else "Due today"
                    else -> if (isHi) "${first.daysAway} दिन में" else "In ${first.daysAway}d"
                }
                val body = if (alerts.size == 1) {
                    "$whenText$amountLabel"
                } else {
                    val more = alerts.size - 1
                    if (isHi) "${first.title}$amountLabel • $whenText + $more और"
                    else "${first.title}$amountLabel • $whenText + $more more"
                }

                ReminderHelper.postScheduledDueNotification(context, title, body)
                dedupPrefs.edit().putString("last_posted_day", todayKey).apply()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
