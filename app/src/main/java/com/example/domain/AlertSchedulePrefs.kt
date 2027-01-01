package com.example.domain

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class AlertScheduleConfig(
    val enabled: Boolean = true,
    val daysBefore: Int = 2, // 0 = same day, 1, 2, 3
    val notifyBills: Boolean = true,
    val notifyEmis: Boolean = true,
    val notifyPayday: Boolean = true,
    val alertHour: Int = 8,
    val alertMinute: Int = 30,
)

enum class DueAlertKind { BILL, EMI, PAYDAY, RECURRING }

data class DueAlertItem(
    val id: String,
    val title: String,
    val kind: DueAlertKind,
    val amountPaise: Long,
    val daysAway: Long, // 0 = due today, <0 = overdue, >0 = upcoming
    val dueDateIso: String,
)

/**
 * Stores offline morning alert preferences in SharedPreferences so Room stays at v6.
 */
object AlertSchedulePrefs {
    private const val PREFS_NAME = "sff_alert_schedule"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_DAYS_BEFORE = "days_before"
    private const val KEY_NOTIFY_BILLS = "notify_bills"
    private const val KEY_NOTIFY_EMIS = "notify_emis"
    private const val KEY_NOTIFY_PAYDAY = "notify_payday"
    private const val KEY_HOUR = "alert_hour"
    private const val KEY_MINUTE = "alert_minute"

    fun load(context: Context): AlertScheduleConfig {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AlertScheduleConfig(
            enabled = p.getBoolean(KEY_ENABLED, true),
            daysBefore = p.getInt(KEY_DAYS_BEFORE, 2).coerceIn(0, 3),
            notifyBills = p.getBoolean(KEY_NOTIFY_BILLS, true),
            notifyEmis = p.getBoolean(KEY_NOTIFY_EMIS, true),
            notifyPayday = p.getBoolean(KEY_NOTIFY_PAYDAY, true),
            alertHour = p.getInt(KEY_HOUR, 8).coerceIn(6, 12),
            alertMinute = p.getInt(KEY_MINUTE, 30).coerceIn(0, 59),
        )
    }

    fun save(context: Context, config: AlertScheduleConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putInt(KEY_DAYS_BEFORE, config.daysBefore.coerceIn(0, 3))
            .putBoolean(KEY_NOTIFY_BILLS, config.notifyBills)
            .putBoolean(KEY_NOTIFY_EMIS, config.notifyEmis)
            .putBoolean(KEY_NOTIFY_PAYDAY, config.notifyPayday)
            .putInt(KEY_HOUR, config.alertHour.coerceIn(6, 12))
            .putInt(KEY_MINUTE, config.alertMinute.coerceIn(0, 59))
            .apply()
    }

    fun exportToJson(context: Context): JSONObject {
        val c = load(context)
        return JSONObject().apply {
            put("enabled", c.enabled)
            put("daysBefore", c.daysBefore)
            put("notifyBills", c.notifyBills)
            put("notifyEmis", c.notifyEmis)
            put("notifyPayday", c.notifyPayday)
            put("alertHour", c.alertHour)
            put("alertMinute", c.alertMinute)
        }
    }

    fun importFromJson(context: Context, obj: JSONObject) {
        val cur = load(context)
        save(
            context,
            AlertScheduleConfig(
                enabled = obj.optBoolean("enabled", cur.enabled),
                daysBefore = obj.optInt("daysBefore", cur.daysBefore).coerceIn(0, 3),
                notifyBills = obj.optBoolean("notifyBills", cur.notifyBills),
                notifyEmis = obj.optBoolean("notifyEmis", cur.notifyEmis),
                notifyPayday = obj.optBoolean("notifyPayday", cur.notifyPayday),
                alertHour = obj.optInt("alertHour", cur.alertHour).coerceIn(6, 12),
                alertMinute = obj.optInt("alertMinute", cur.alertMinute).coerceIn(0, 59),
            ),
        )
    }

    /**
     * Pure-Kotlin evaluator returning due/overdue/upcoming bills, EMIs, and payday entries
     * matching the configured lead-time window.
     */
    fun computeUpcomingAlerts(
        bills: List<BillDeadline>,
        recurring: List<RecurringSchedule>,
        today: LocalDate,
        config: AlertScheduleConfig,
    ): List<DueAlertItem> {
        if (!config.enabled) return emptyList()
        val windowDays = config.daysBefore.coerceIn(0, 3).toLong()
        val currentYm = YearMonth.from(today).toString()
        val results = mutableListOf<DueAlertItem>()

        for (bill in bills) {
            if (bill.isPaid) continue
            val due = runCatching { LocalDate.parse(bill.dueDate) }.getOrNull() ?: continue
            val daysAway = ChronoUnit.DAYS.between(today, due)
            if (daysAway > windowDays) continue
            val isEmi = bill.category.equals("EMI", ignoreCase = true) ||
                bill.title.contains("emi", ignoreCase = true)
            if (isEmi && !config.notifyEmis) continue
            if (!isEmi && !config.notifyBills) continue
            results += DueAlertItem(
                id = "bill_${bill.id}",
                title = bill.title,
                kind = if (isEmi) DueAlertKind.EMI else DueAlertKind.BILL,
                amountPaise = bill.amountPaise,
                daysAway = daysAway,
                dueDateIso = bill.dueDate,
            )
        }

        for (rec in recurring) {
            if (rec.lastSyncedMonth == currentYm) continue
            val ym = YearMonth.from(today)
            val clampedDay = rec.dayOfMonth.coerceIn(1, ym.lengthOfMonth())
            val recDate = ym.atDay(clampedDay)
            val daysAway = ChronoUnit.DAYS.between(today, recDate)
            if (daysAway > windowDays) continue
            val isPayday = rec.type == TxType.INCOME.key
            val isEmi = rec.type == TxType.DEBT_PAYMENT.key
            when {
                isPayday && !config.notifyPayday -> continue
                isEmi && !config.notifyEmis -> continue
                !isPayday && !isEmi && !config.notifyBills -> continue
            }
            results += DueAlertItem(
                id = "rec_${rec.id}_$currentYm",
                title = rec.title,
                kind = when {
                    isPayday -> DueAlertKind.PAYDAY
                    isEmi -> DueAlertKind.EMI
                    else -> DueAlertKind.RECURRING
                },
                amountPaise = rec.amountPaise,
                daysAway = daysAway,
                dueDateIso = recDate.toString(),
            )
        }

        return results.sortedWith(compareBy<DueAlertItem> { it.daysAway }.thenByDescending { it.kind == DueAlertKind.PAYDAY })
    }
}
