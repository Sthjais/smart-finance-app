package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.domain.Money

/**
 * Native Android home-screen widget displaying Safe-to-Spend Today, Rest of Income,
 * Total Saved Money, and a one-tap + Add shortcut deep-linking straight to TransactionModal.
 */
class SafeSpendWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildRemoteViews(context))
        }
    }

    companion object {
        const val EXTRA_QUICK_ADD = "sff_quick_add_tx"
        const val EXTRA_QUICK_METHOD = "sff_quick_method"
        private const val PREFS = "sff_widget_cache"

        fun updateCacheAndWidgets(
            context: Context,
            safePerDayPaise: Long,
            restIncomePaise: Long,
            totalSavedPaise: Long,
            hideAmounts: Boolean,
            todaySpentPaise: Long = 0L,
        ) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong("safe", safePerDayPaise)
                .putLong("rest", restIncomePaise)
                .putLong("saved", totalSavedPaise)
                .putLong("today_spent", todaySpentPaise)
                .putBoolean("hide", hideAmounts)
                .apply()

            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SafeSpendWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val rv = buildRemoteViews(context)
                ids.forEach { mgr.updateAppWidget(it, rv) }
            }
        }

        private fun buildRemoteViews(context: Context): RemoteViews {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val hide = prefs.getBoolean("hide", false)
            val safe = prefs.getLong("safe", 0L)
            val rest = prefs.getLong("rest", 0L)
            val saved = prefs.getLong("saved", 0L)
            val todaySpent = prefs.getLong("today_spent", 0L)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context, 100, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val addIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_QUICK_ADD, true)
            }
            val addPending = PendingIntent.getActivity(
                context, 101, addIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val upiIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_QUICK_ADD, true)
                putExtra(EXTRA_QUICK_METHOD, "UPI")
            }
            val upiPending = PendingIntent.getActivity(
                context, 102, upiIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val cashIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_QUICK_ADD, true)
                putExtra(EXTRA_QUICK_METHOD, "Cash")
            }
            val cashPending = PendingIntent.getActivity(
                context, 103, cashIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return RemoteViews(context.packageName, R.layout.widget_safe_spend).apply {
                setTextViewText(R.id.widget_safe_amount, Money.formatINR(safe, hide))
                setTextViewText(R.id.widget_today_spent, "Today: ${Money.formatINRCompact(todaySpent, hide)}")
                setTextViewText(R.id.widget_rest_income, "Left: ${Money.formatINRCompact(rest, hide)}")
                setTextViewText(R.id.widget_total_saved, "Saved: ${Money.formatINRCompact(saved, hide)}")
                setOnClickPendingIntent(R.id.widget_root, openPending)
                setOnClickPendingIntent(R.id.widget_add_btn, addPending)
                setOnClickPendingIntent(R.id.widget_add_upi_btn, upiPending)
                setOnClickPendingIntent(R.id.widget_add_cash_btn, cashPending)
            }
        }
    }
}
