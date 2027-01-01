package com.example.service

import android.content.Context
import android.content.Intent
import android.graphics.*
import com.example.domain.*
import java.io.File
import java.io.FileOutputStream
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Generates a crisp, shareable 1080×1350 PNG Monthly Summary card for family WhatsApp/chat sharing.
 * Strictly honors the global privacy mask (₹••••••) when hideAmounts is enabled.
 */
object SummaryCardSharer {

    data class MonthlySummaryCardData(
        val monthLabel: String,
        val incomePaise: Long,
        val expensePaise: Long,
        val savingsPaise: Long,
        val debtPaise: Long,
        val netCashPaise: Long,
        val savingsRatePct: Double,
        val topCategories: List<Pair<String, Long>>,
    )

    fun buildCardData(state: HouseholdState, yearMonth: String): MonthlySummaryCardData {
        val expectedInc = state.members.sumOf { it.monthlyIncomePaise }
        val cf = AccountingEngine.calculateMonthlyCashFlow(
            transactions = state.transactions,
            yearMonth = yearMonth,
            openingBalancePaise = state.settings.openingBalancePaise,
            planningIncomeOverridePaise = state.settings.planningIncomeOverridePaise,
            expectedMonthlyIncomePaise = expectedInc,
            selectedMemberId = state.settings.selectedMemberId,
        )
        val topCats = state.transactions
            .filter {
                it.type == TxType.EXPENSE.key &&
                    it.date.startsWith(yearMonth) &&
                    (state.settings.selectedMemberId == null || it.memberId == state.settings.selectedMemberId)
            }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }
            .entries
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key to it.value }

        val label = runCatching {
            YearMonth.parse(yearMonth).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
        }.getOrDefault(yearMonth)

        val saveBase = maxOf(cf.incomePaise, 1L)
        val rate = if (cf.incomePaise > 0L) (cf.savingsPaise.toDouble() / saveBase.toDouble()) * 100.0 else 0.0
        val netCash = cf.incomePaise - cf.expensePaise - cf.savingsPaise - cf.debtPaymentPaise

        return MonthlySummaryCardData(
            monthLabel = label,
            incomePaise = cf.incomePaise,
            expensePaise = cf.expensePaise,
            savingsPaise = cf.savingsPaise,
            debtPaise = cf.debtPaymentPaise,
            netCashPaise = netCash,
            savingsRatePct = rate,
            topCategories = topCats,
        )
    }

    fun renderPng(
        context: Context,
        state: HouseholdState,
        yearMonth: String,
        accentStart: Int = Color.parseColor("#0F172A"),
        accentEnd: Int = Color.parseColor("#1D4ED8"),
    ): File {
        val data = buildCardData(state, yearMonth)
        val hide = state.settings.hideAmounts
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Background canvas
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Top hero gradient banner
        val heroRect = RectF(48f, 48f, w - 48f, 520f)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(48f, 48f, w - 48f, 520f, accentStart, accentEnd, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(heroRect, 48f, 48f, heroPaint)

        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val mutedWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(205, 255, 255, 255) }
        val darkInk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        val slateInk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#64748B") }
        val positive = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#10B981") }
        val alert = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }

        mutedWhite.textSize = 36f
        mutedWhite.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("SUPER FINANCE • ${data.monthLabel.uppercase()}", 96f, 132f, mutedWhite)

        mutedWhite.textSize = 30f
        mutedWhite.typeface = Typeface.DEFAULT
        canvas.drawText("Total Monthly Spend", 96f, 212f, mutedWhite)

        white.textSize = 96f
        white.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(Money.formatINR(data.expensePaise, hide), 96f, 326f, white)

        // Pill badge: Savings rate
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(56, 255, 255, 255) }
        canvas.drawRoundRect(RectF(96f, 376f, 540f, 456f), 40f, 40f, pillPaint)
        white.textSize = 32f
        white.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Savings Rate: ${"%.1f".format(data.savingsRatePct)}%", 132f, 428f, white)

        // 2x2 KPI Summary Card
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val kpiRect = RectF(48f, 560f, w - 48f, 830f)
        canvas.drawRoundRect(kpiRect, 36f, 36f, cardPaint)
        canvas.drawRoundRect(kpiRect, 36f, 36f, borderPaint)

        fun drawStat(x: Float, y: Float, label: String, value: String, valueColor: Int) {
            slateInk.textSize = 28f
            canvas.drawText(label, x, y, slateInk)
            val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = valueColor
                textSize = 46f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(value, x, y + 58f, vp)
        }

        drawStat(96f, 636f, "Income", Money.formatINR(data.incomePaise, hide), Color.parseColor("#10B981"))
        drawStat(560f, 636f, "Savings & SIP", Money.formatINR(data.savingsPaise, hide), Color.parseColor("#2563EB"))
        drawStat(96f, 752f, "Debt / EMI", Money.formatINR(data.debtPaise, hide), Color.parseColor("#D97706"))
        drawStat(
            560f,
            752f,
            "Net Cash Left",
            Money.formatINR(data.netCashPaise, hide),
            if (data.netCashPaise >= 0L) Color.parseColor("#0F172A") else Color.parseColor("#EF4444"),
        )

        // Top 3 Expense Categories Card
        val catRect = RectF(48f, 870f, w - 48f, 1210f)
        canvas.drawRoundRect(catRect, 36f, 36f, cardPaint)
        canvas.drawRoundRect(catRect, 36f, 36f, borderPaint)

        darkInk.textSize = 36f
        darkInk.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Top 3 Expense Categories", 96f, 944f, darkInk)

        val barColors = listOf(Color.parseColor("#2563EB"), Color.parseColor("#10B981"), Color.parseColor("#F59E0B"))
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
        val maxCat = data.topCategories.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
        val denom = data.expensePaise.coerceAtLeast(1L)

        if (data.topCategories.isEmpty()) {
            slateInk.textSize = 32f
            canvas.drawText("No expenses recorded for this month.", 96f, 1030f, slateInk)
        } else {
            data.topCategories.forEachIndexed { idx, (cat, amt) ->
                val yBase = 1020f + idx * 80f
                val pct = (amt * 100L / denom).toInt()
                darkInk.textSize = 30f
                darkInk.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText(cat, 96f, yBase, darkInk)

                val valText = "${Money.formatINRCompact(amt, hide)} ($pct%)"
                val tw = alert.apply { textSize = 28f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }.measureText(valText)
                canvas.drawText(valText, w - 96f - tw, yBase, alert.apply { color = barColors[idx % barColors.size] })

                val barW = (w - 192f)
                canvas.drawRoundRect(RectF(96f, yBase + 16f, 96f + barW, yBase + 36f), 10f, 10f, trackPaint)
                val fillW = (amt.toFloat() / maxCat.toFloat()).coerceIn(0.04f, 1f) * barW
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColors[idx % barColors.size] }
                canvas.drawRoundRect(RectF(96f, yBase + 16f, 96f + fillW, yBase + 36f), 10f, 10f, fillPaint)
            }
        }

        // Footer
        slateInk.textSize = 26f
        val footer = "Generated offline with Super Finance"
        val fw = slateInk.measureText(footer)
        canvas.drawText(footer, (w - fw) / 2f, 1285f, slateInk)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Summary_${yearMonth}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bmp.recycle()
        return file
    }

    fun shareMonthlySummaryCard(context: Context, state: HouseholdState, yearMonth: String) {
        val file = renderPng(context, state, yearMonth)
        ExportService.shareFile(context, file, "image/png", "Share Monthly Summary Card")
    }

    /**
     * Generates a clean bilingual (EN/HI) monthly closing summary message ideal for WhatsApp/family sharing.
     * Strictly honors `state.settings.hideAmounts` privacy masking.
     */
    fun buildWhatsAppSummaryText(
        state: HouseholdState,
        yearMonth: String,
        language: String = "en",
    ): String {
        val data = buildCardData(state, yearMonth)
        val hide = state.settings.hideAmounts
        val topLines = if (data.topCategories.isEmpty()) {
            if (language == "hi") "  • कोई खर्च दर्ज नहीं" else "  • No expenses recorded"
        } else {
            data.topCategories.joinToString("\n") { (cat, amt) ->
                val catLabel = AppStrings.categoryLabel(cat, language)
                "  • $catLabel: ${Money.formatINR(amt, hide)}"
            }
        }
        val winLine = when {
            data.savingsRatePct >= 25.0 ->
                if (language == "hi") "शानदार बचत दर (${"%.1f".format(data.savingsRatePct)}%)!"
                else "Strong savings rate (${"%.1f".format(data.savingsRatePct)}%)!"
            data.netCashPaise > 0L ->
                if (language == "hi") "इस महीने सकारात्मक अधिशेष: ${Money.formatINR(data.netCashPaise, hide)}"
                else "Positive surplus kept in bank: ${Money.formatINR(data.netCashPaise, hide)}"
            else ->
                if (language == "hi") "अगले महीने खर्च पर थोड़ा और नियंत्रण रखें।"
                else "Track top categories closely next month."
        }
        return if (language == "hi") {
            buildString {
                appendLine("*सुपर फाइनेंस — ${data.monthLabel} मासिक सारांश*")
                appendLine("━━━━━━━━━━━━━━━━")
                appendLine("आय: ${Money.formatINR(data.incomePaise, hide)}")
                appendLine("कुल खर्च: ${Money.formatINR(data.expensePaise, hide)}")
                appendLine("बचत / SIP: ${Money.formatINR(data.savingsPaise, hide)} (${"%.1f".format(data.savingsRatePct)}%)")
                if (data.debtPaise > 0L) appendLine("ऋण / EMI: ${Money.formatINR(data.debtPaise, hide)}")
                appendLine("शुद्ध शेष: ${Money.formatINR(data.netCashPaise, hide)}")
                appendLine()
                appendLine("*शीर्ष खर्च श्रेणियाँ:*")
                appendLine(topLines)
                appendLine()
                appendLine("मुख्य उपलब्धि: $winLine")
                append("_सुपर फाइनेंस (ऑफलाइन) द्वारा तैयार_")
            }
        } else {
            buildString {
                appendLine("*Super Finance — ${data.monthLabel} Closing Summary*")
                appendLine("━━━━━━━━━━━━━━━━")
                appendLine("Income: ${Money.formatINR(data.incomePaise, hide)}")
                appendLine("Total Spend: ${Money.formatINR(data.expensePaise, hide)}")
                appendLine("Saved / SIP: ${Money.formatINR(data.savingsPaise, hide)} (${"%.1f".format(data.savingsRatePct)}%)")
                if (data.debtPaise > 0L) appendLine("Debt / EMI: ${Money.formatINR(data.debtPaise, hide)}")
                appendLine("Net Surplus: ${Money.formatINR(data.netCashPaise, hide)}")
                appendLine()
                appendLine("*Top 3 Categories:*")
                appendLine(topLines)
                appendLine()
                appendLine("Highlight: $winLine")
                append("_Generated offline with Super Finance_")
            }
        }
    }

    fun shareWhatsAppSummary(
        context: Context,
        state: HouseholdState,
        yearMonth: String,
        language: String = "en",
    ) {
        val text = buildWhatsAppSummaryText(state, yearMonth, language)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(
            sendIntent,
            if (language == "hi") "मासिक सारांश साझा करें" else "Share Monthly Summary",
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
