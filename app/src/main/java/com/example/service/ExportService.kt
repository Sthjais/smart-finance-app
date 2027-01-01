package com.example.service

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.domain.*
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates genuine 12-sheet Excel (.xlsx), printable PDF (.pdf), UTF-8 CSV (.csv),
 * and shares files securely via Android FileProvider.
 */
object ExportService {

    private fun exportDir(context: Context): File = File(context.cacheDir, "exports").apply { mkdirs() }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun exportCsv(context: Context, state: HouseholdState): File {
        val outFile = File(exportDir(context), "SmartFamilyFinance_${LocalDate.now()}.csv")
        val membersById = state.members.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("Date,Type,AmountINR,Category,Description,Member,ToMember,PaymentMethod,TaxSection,GST_INR")
        state.transactions.sortedByDescending { it.date }.forEach { t ->
            val m = membersById[t.memberId]?.name ?: t.memberId
            val toM = t.toMemberId?.let { membersById[it]?.name ?: it } ?: ""
            sb.appendLine(
                listOf(
                    t.date, t.type, "%.2f".format(Money.fromPaise(t.amountPaise)),
                    csvEscape(t.category), csvEscape(t.description), csvEscape(m),
                    csvEscape(toM), csvEscape(t.paymentMethod), csvEscape(t.taxSection),
                    "%.2f".format(Money.fromPaise(t.gstPaise)),
                ).joinToString(",")
            )
        }
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    fun exportPdfReport(context: Context, state: HouseholdState): File {
        val outFile = File(exportDir(context), "SmartFamilyFinance_Report_${LocalDate.now()}.pdf")
        val doc = PdfDocument()
        val ym = YearMonth.now().toString()
        val cf = AccountingEngine.calculateMonthlyCashFlow(
            state.transactions, ym, state.settings.openingBalancePaise,
            state.settings.planningIncomeOverridePaise,
            state.members.sumOf { it.monthlyIncomePaise },
        )
        val nw = AccountingEngine.calculateNetWorth(state)
        val tax = AccountingEngine.taxSectionTotalsPaise(state)

        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply { color = Color.rgb(4, 120, 87); textSize = 18f; isFakeBoldText = true }
        val sectionPaint = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 13f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { color = Color.rgb(51, 65, 85); textSize = 10.5f }
        val mutedPaint = Paint().apply { color = Color.rgb(100, 116, 139); textSize = 9f }

        var y = 44f
        canvas.drawText("Super Finance — Household Report", 36f, y, titlePaint)
        y += 18f
        canvas.drawText("Generated: ${LocalDate.now()}  |  Active Month: $ym  |  Rule: $TAX_RULE_VERSION", 36f, y, mutedPaint)
        y += 26f

        canvas.drawText("1. Household Net Worth", 36f, y, sectionPaint); y += 16f
        canvas.drawText("Net Worth: ${Money.formatINR(nw.netWorthPaise)}   |   Liquid Cash: ${Money.formatINR(nw.liquidCashPaise)}", 36f, y, bodyPaint); y += 14f
        canvas.drawText("Savings Goals: ${Money.formatINR(nw.totalSavingsPaise)}   |   Investments: ${Money.formatINR(nw.totalInvestmentsValuePaise)}   |   Debt: ${Money.formatINR(nw.totalDebtPaise)}", 36f, y, bodyPaint); y += 22f

        canvas.drawText("2. Monthly Cash Flow Equation ($ym)", 36f, y, sectionPaint); y += 16f
        canvas.drawText("Opening: ${Money.formatINR(cf.openingBalancePaise)} + Income: ${Money.formatINR(cf.incomePaise)} - Expense: ${Money.formatINR(cf.expensePaise)}", 36f, y, bodyPaint); y += 14f
        canvas.drawText("- Savings: ${Money.formatINR(cf.savingsPaise)} - Debt/EMI: ${Money.formatINR(cf.debtPaymentPaise)} = Closing: ${Money.formatINR(cf.closingBalancePaise)}", 36f, y, bodyPaint); y += 22f

        canvas.drawText("3. Tax Deductions Summary ($TAX_RULE_VERSION)", 36f, y, sectionPaint); y += 16f
        canvas.drawText("80C: ${Money.formatINR(tax.section80CPaise)} / ₹1,50,000  |  80D: ${Money.formatINR(tax.section80DPaise)}  |  80CCD(1B) NPS: ${Money.formatINR(tax.section80CCD1BPaise)} / ₹50,000", 36f, y, bodyPaint); y += 22f

        canvas.drawText("4. Recent Transactions (Latest 24)", 36f, y, sectionPaint); y += 16f
        val membersById = state.members.associateBy { it.id }
        state.transactions.sortedByDescending { it.date }.take(24).forEach { t ->
            if (y > 800f) return@forEach
            val line = "${t.date}  |  ${t.type.uppercase()}  |  ${Money.formatINR(t.amountPaise)}  |  ${t.category} — ${t.description.take(28)} (${membersById[t.memberId]?.name?.substringBefore(" ").orEmpty()})"
            canvas.drawText(line, 36f, y, bodyPaint)
            y += 14f
        }

        doc.finishPage(page)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    data class FinancialYearSummary(
        val fyStartYear: Int,
        val fyLabel: String,
        val startIso: String,
        val endIso: String,
        val entryCount: Int,
        val incomePaise: Long,
        val expensePaise: Long,
        val savingsPaise: Long,
        val debtPaise: Long,
        val netCashFlowPaise: Long,
        val savingsRatePct: Double,
        val gstPaise: Long,
        val section80CPaise: Long,
        val section80DPaise: Long,
        val section80CCD1BPaise: Long,
        val hraRentPaise: Long,
        val topCategories: List<Pair<String, Long>>,
        val memberRows: List<Triple<String, Pair<Long, Long>, Long>>,
    )

    fun computeFinancialYearSummary(state: HouseholdState, fyStartYear: Int): FinancialYearSummary {
        val fyEndYear = fyStartYear + 1
        val shortEnd = (fyEndYear % 100).toString().padStart(2, '0')
        val fyLabel = "FY $fyStartYear-$shortEnd"
        val startIso = "$fyStartYear-04-01"
        val endIso = "$fyEndYear-03-31"

        val fyTxs = state.transactions
            .filter { it.date >= startIso && it.date <= endIso }
            .sortedBy { it.date }

        val incomePaise = fyTxs.filter { it.type == TxType.INCOME.key }.sumOf { it.amountPaise }
        val expensePaise = fyTxs.filter { it.type == TxType.EXPENSE.key }.sumOf { it.amountPaise }
        val savingsPaise = fyTxs.filter { it.type == TxType.SAVING.key }.sumOf { it.amountPaise }
        val debtPaise = fyTxs.filter { it.type == TxType.DEBT_PAYMENT.key }.sumOf { it.amountPaise }
        val gstPaise = fyTxs.sumOf { it.gstPaise }
        val netCashFlowPaise = incomePaise - expensePaise - savingsPaise - debtPaise
        val savingsRatePct = if (incomePaise > 0L) ((savingsPaise * 100.0) / incomePaise.toDouble()) else 0.0

        val sec80C = fyTxs.filter { it.taxSection.equals("80C", ignoreCase = true) }.sumOf { it.amountPaise }
        val sec80D = fyTxs.filter { it.taxSection.equals("80D", ignoreCase = true) }.sumOf { it.amountPaise }
        val sec80CCD1B = fyTxs.filter {
            it.taxSection.equals("80CCD(1B)", ignoreCase = true) || it.taxSection.equals("80CCD1B", ignoreCase = true)
        }.sumOf { it.amountPaise }
        val hraRent = fyTxs.filter {
            it.type == TxType.EXPENSE.key && it.category.contains("rent", ignoreCase = true)
        }.sumOf { it.amountPaise }

        val topCategories = fyTxs
            .filter { it.type == TxType.EXPENSE.key }
            .groupBy { it.category.ifBlank { "Other" } }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }
            .entries
            .sortedByDescending { it.value }
            .take(12)
            .map { it.key to it.value }

        val membersById = state.members.associateBy { it.id }
        val memberRows = state.members.map { m ->
            val mTxs = fyTxs.filter { it.memberId == m.id }
            val inc = mTxs.filter { it.type == TxType.INCOME.key }.sumOf { it.amountPaise }
            val exp = mTxs.filter { it.type == TxType.EXPENSE.key }.sumOf { it.amountPaise }
            val sav = mTxs.filter { it.type == TxType.SAVING.key }.sumOf { it.amountPaise }
            Triple(m.name, inc to exp, sav)
        }.filter { it.second.first > 0L || it.second.second > 0L || it.third > 0L }
            .ifEmpty {
                fyTxs.groupBy { it.memberId }.map { (mid, mTxs) ->
                    val name = membersById[mid]?.name ?: mid.ifBlank { "Household" }
                    val inc = mTxs.filter { it.type == TxType.INCOME.key }.sumOf { it.amountPaise }
                    val exp = mTxs.filter { it.type == TxType.EXPENSE.key }.sumOf { it.amountPaise }
                    val sav = mTxs.filter { it.type == TxType.SAVING.key }.sumOf { it.amountPaise }
                    Triple(name, inc to exp, sav)
                }
            }

        return FinancialYearSummary(
            fyStartYear = fyStartYear,
            fyLabel = fyLabel,
            startIso = startIso,
            endIso = endIso,
            entryCount = fyTxs.size,
            incomePaise = incomePaise,
            expensePaise = expensePaise,
            savingsPaise = savingsPaise,
            debtPaise = debtPaise,
            netCashFlowPaise = netCashFlowPaise,
            savingsRatePct = savingsRatePct,
            gstPaise = gstPaise,
            section80CPaise = sec80C,
            section80DPaise = sec80D,
            section80CCD1BPaise = sec80CCD1B,
            hraRentPaise = hraRent,
            topCategories = topCategories,
            memberRows = memberRows,
        )
    }

    /**
     * Generates a Full Indian Financial Year (1 April – 31 March) Summary PDF
     * tailored for ITR filing & CA review.
     */
    fun exportFinancialYearPdf(context: Context, state: HouseholdState, fyStartYear: Int): File {
        val summary = computeFinancialYearSummary(state, fyStartYear)
        val shortEnd = ((fyStartYear + 1) % 100).toString().padStart(2, '0')
        val outFile = File(exportDir(context), "SuperFinance_ITR_Summary_FY_${fyStartYear}_${shortEnd}.pdf")

        val fyLabel = summary.fyLabel
        val startIso = summary.startIso
        val endIso = summary.endIso
        val incomePaise = summary.incomePaise
        val expensePaise = summary.expensePaise
        val savingsPaise = summary.savingsPaise
        val debtPaise = summary.debtPaise
        val gstPaise = summary.gstPaise
        val netCashFlowPaise = summary.netCashFlowPaise
        val savingsRatePct = summary.savingsRatePct
        val sec80C = summary.section80CPaise
        val sec80D = summary.section80DPaise
        val sec80CCD1B = summary.section80CCD1BPaise
        val hraRent = summary.hraRentPaise
        val topCategories = summary.topCategories
        val memberRows = summary.memberRows
        val entryCount = summary.entryCount

        val doc = PdfDocument()
        val titlePaint = Paint().apply { color = Color.rgb(4, 120, 87); textSize = 17f; isFakeBoldText = true }
        val sectionPaint = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 12.5f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { color = Color.rgb(51, 65, 85); textSize = 10f }
        val boldBodyPaint = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 10f; isFakeBoldText = true }
        val mutedPaint = Paint().apply { color = Color.rgb(100, 116, 139); textSize = 9f }
        val dividerPaint = Paint().apply { color = Color.rgb(226, 232, 240); strokeWidth = 1f }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas
        var y = 44f

        fun ensureSpace(needed: Float) {
            if (y + needed > 800f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = 44f
            }
        }

        // Header
        canvas.drawText("Super Finance — $fyLabel Summary (ITR / CA Prep)", 36f, y, titlePaint)
        y += 17f
        canvas.drawText(
            "Period: ${DateDisplayFormat.toDisplay(startIso)} to ${DateDisplayFormat.toDisplay(endIso)}  |  Generated: ${DateDisplayFormat.toDisplay(LocalDate.now().toString())}  |  Entries: $entryCount",
            36f,
            y,
            mutedPaint,
        )
        y += 10f
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 20f

        // 1. Annual Totals
        ensureSpace(95f)
        canvas.drawText("1. Annual Cash Flow Totals", 36f, y, sectionPaint); y += 16f
        canvas.drawText("Total Income: ${Money.formatINR(incomePaise)}    |    Total Expenses: ${Money.formatINR(expensePaise)}", 36f, y, bodyPaint); y += 14f
        canvas.drawText("Savings & SIPs: ${Money.formatINR(savingsPaise)}    |    Debt / EMI Paid: ${Money.formatINR(debtPaise)}", 36f, y, bodyPaint); y += 14f
        canvas.drawText("Net Cash Flow: ${Money.formatINR(netCashFlowPaise)}    |    Savings Rate: ${"%.1f".format(savingsRatePct)}%", 36f, y, boldBodyPaint); y += 14f
        canvas.drawText("Total GST Recorded on Receipts: ${Money.formatINR(gstPaise)}", 36f, y, bodyPaint); y += 22f

        // 2. Tax Deductions Summary
        ensureSpace(88f)
        canvas.drawText("2. Tax Deductions Summary ($TAX_RULE_VERSION)", 36f, y, sectionPaint); y += 16f
        canvas.drawText("Section 80C: ${Money.formatINR(sec80C)}  (Cap: ₹1,50,000)", 36f, y, bodyPaint); y += 14f
        canvas.drawText("Section 80D (Health Insurance): ${Money.formatINR(sec80D)}", 36f, y, bodyPaint); y += 14f
        canvas.drawText("Section 80CCD(1B) NPS: ${Money.formatINR(sec80CCD1B)}  (Cap: ₹50,000)", 36f, y, bodyPaint); y += 14f
        canvas.drawText("HRA Rent Paid (Logged Rent Category): ${Money.formatINR(hraRent)}", 36f, y, bodyPaint); y += 22f

        // 3. Category-wise Expense Breakdown
        ensureSpace(40f + topCategories.size * 14f)
        canvas.drawText("3. Expense Breakdown by Category", 36f, y, sectionPaint); y += 16f
        if (topCategories.isEmpty()) {
            canvas.drawText("No expense transactions recorded in $fyLabel.", 36f, y, mutedPaint); y += 16f
        } else {
            val expDenom = expensePaise.coerceAtLeast(1L).toDouble()
            topCategories.forEach { (cat, amt) ->
                ensureSpace(16f)
                val pct = (amt * 100.0 / expDenom)
                canvas.drawText(cat.take(32), 36f, y, bodyPaint)
                canvas.drawText(Money.formatINR(amt), 320f, y, boldBodyPaint)
                canvas.drawText("${"%.1f".format(pct)}%", 465f, y, mutedPaint)
                y += 14f
            }
            y += 10f
        }

        // 4. Member-wise Contributions
        ensureSpace(40f + memberRows.size * 15f)
        canvas.drawText("4. Member-wise Annual Summary", 36f, y, sectionPaint); y += 16f
        if (memberRows.isEmpty()) {
            canvas.drawText("No member-tagged entries recorded in $fyLabel.", 36f, y, mutedPaint); y += 16f
        } else {
            memberRows.forEach { (name, incExp, sav) ->
                ensureSpace(16f)
                canvas.drawText(
                    "${name.take(18)}  |  Inc: ${Money.formatINR(incExp.first)}  |  Exp: ${Money.formatINR(incExp.second)}  |  Sav: ${Money.formatINR(sav)}",
                    36f,
                    y,
                    bodyPaint,
                )
                y += 14f
            }
            y += 12f
        }

        // Footer note
        ensureSpace(30f)
        canvas.drawLine(36f, y, 559f, y, dividerPaint)
        y += 14f
        canvas.drawText(
            "Generated offline by Super Finance. Verify deduction eligibility with your Chartered Accountant before ITR filing.",
            36f,
            y,
            mutedPaint,
        )

        doc.finishPage(page)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    /**
     * Builds a genuine 12-sheet OOXML .xlsx workbook natively using ZipOutputStream.
     */
    fun exportExcel12Sheets(context: Context, state: HouseholdState): File {
        val outFile = File(exportDir(context), "SmartFamilyFinance_12Sheet_${LocalDate.now()}.xlsx")
        val ym = YearMonth.now().toString()
        val membersById = state.members.associateBy { it.id }
        val cf = AccountingEngine.calculateMonthlyCashFlow(
            state.transactions, ym, state.settings.openingBalancePaise,
            state.settings.planningIncomeOverridePaise, state.members.sumOf { it.monthlyIncomePaise },
        )
        val nw = AccountingEngine.calculateNetWorth(state)
        val tax = AccountingEngine.taxSectionTotalsPaise(state)

        val sheets: List<Pair<String, List<List<String>>>> = listOf(
            "Dashboard" to listOf(
                listOf("Metric", "Value (INR)"),
                listOf("Net Worth", fmt(nw.netWorthPaise)),
                listOf("Liquid Cash", fmt(nw.liquidCashPaise)),
                listOf("Savings Corpus", fmt(nw.totalSavingsPaise)),
                listOf("Investments Value", fmt(nw.totalInvestmentsValuePaise)),
                listOf("Total Debt", fmt(nw.totalDebtPaise)),
                listOf("Safe-to-Spend / Day", fmt(cf.safeToSpendPerDayPaise)),
            ),
            "CashFlow" to listOf(
                listOf("Component", "Amount (INR)"),
                listOf("Month", ym),
                listOf("Opening Balance", fmt(cf.openingBalancePaise)),
                listOf("Income", fmt(cf.incomePaise)),
                listOf("Expenses", fmt(cf.expensePaise)),
                listOf("Savings", fmt(cf.savingsPaise)),
                listOf("Debt / EMI", fmt(cf.debtPaymentPaise)),
                listOf("Closing Balance", fmt(cf.closingBalancePaise)),
                listOf("Internal Transfers (Excluded)", fmt(cf.transferVolumePaise)),
            ),
            "Transactions" to (listOf(listOf("Date", "Type", "Amount INR", "Category", "Description", "Member", "Method", "Tax")) +
                state.transactions.map { listOf(it.date, it.type, fmt(it.amountPaise), it.category, it.description, membersById[it.memberId]?.name ?: "", it.paymentMethod, it.taxSection) }),
            "Family" to (listOf(listOf("Name", "Role", "Expected Income INR")) +
                state.members.map { listOf(it.name, it.role, fmt(it.monthlyIncomePaise)) }),
            "SavingsGoals" to (listOf(listOf("Goal", "Category", "Target INR", "Saved INR", "Target Date", "Priority")) +
                state.goals.map { g ->
                    val saved = state.contributions.filter { it.goalId == g.id }.sumOf { it.amountPaise }
                    listOf(g.name, g.category, fmt(g.targetPaise), fmt(saved), g.targetDate, g.priority)
                }),
            "Contributions" to (listOf(listOf("Date", "Goal ID", "Member", "Amount INR", "Note")) +
                state.contributions.map { listOf(it.date, it.goalId, membersById[it.memberId]?.name ?: "", fmt(it.amountPaise), it.note) }),
            "Loans" to (listOf(listOf("Loan", "Lender", "Remaining INR", "Rate %", "EMI INR", "Due Day", "Months Left")) +
                state.loans.map { listOf(it.name, it.lender, fmt(it.remainingPaise), it.annualInterestPct.toString(), fmt(it.emiPaise), it.dueDayOfMonth.toString(), it.tenureMonthsRemaining.toString()) }),
            "Investments" to (listOf(listOf("Name", "Type", "Member", "Invested INR", "Current INR", "Units", "Symbol", "Tax Sec")) +
                state.investments.map { listOf(it.name, it.assetType, membersById[it.memberId]?.name ?: "", fmt(it.investedPaise), fmt(it.currentValuePaise), it.units.toString(), it.symbol, it.taxSection) }),
            "BillsAndTax" to (listOf(listOf("Title", "Category", "Amount INR", "Due Date", "Recurrence", "Paid")) +
                state.billDeadlines.map { listOf(it.title, it.category, fmt(it.amountPaise), it.dueDate, it.recurrence, if (it.isPaid) "Yes" else "No") }),
            "TaxSummary" to listOf(
                listOf("Section", "Logged INR", "Cap INR"),
                listOf("80C", fmt(tax.section80CPaise), "150000.00"),
                listOf("80D", fmt(tax.section80DPaise), "50000.00"),
                listOf("80CCD(1B) NPS", fmt(tax.section80CCD1BPaise), "50000.00"),
                listOf("HRA Rent", fmt(tax.annualRentEstimatePaise), "-"),
            ),
            "Strategies" to (listOf(listOf("#", "Group", "Strategy", "Split Needs/Wants/Save")) +
                StrategyEngine.ALL_STRATEGIES.map { listOf(it.number.toString(), it.group, it.name, "${it.needsPct}/${it.wantsPct}/${it.saveDebtPct}") }),
            "Markets" to listOf(
                listOf("Asset", "Value (INR)"),
                listOf("USD/INR", "%.2f".format(state.marketOverview.usdInr)),
                listOf("Gold 24K / 1g", fmt(state.marketOverview.gold24kPerGramPaise)),
                listOf("Silver 999 / 1g", fmt(state.marketOverview.silver999PerGramPaise)),
                listOf("Platinum / 1g", fmt(state.marketOverview.platinumPerGramPaise)),
                listOf("NIFTY 50", "%.2f".format(state.marketOverview.nifty50)),
                listOf("SENSEX", "%.2f".format(state.marketOverview.sensex)),
            ),
        )

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            fun put(path: String, xml: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            val sheetOverrides = sheets.indices.joinToString("") { i ->
                """<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
            }
            put(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>$sheetOverrides</Types>"""
            )
            put(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""
            )
            val sheetEntries = sheets.mapIndexed { i, (name, _) ->
                """<sheet name="${xmlEscape(name.take(31))}" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
            }.joinToString("")
            put(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>$sheetEntries</sheets></workbook>"""
            )
            val wbRels = sheets.indices.joinToString("") { i ->
                """<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>"""
            }
            put(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$wbRels</Relationships>"""
            )
            sheets.forEachIndexed { idx, (_, rows) ->
                val rowsXml = rows.mapIndexed { rIdx, cols ->
                    val cells = cols.mapIndexed { cIdx, v ->
                        val ref = "${colLetter(cIdx)}${rIdx + 1}"
                        """<c r="$ref" t="inlineStr"><is><t>${xmlEscape(v)}</t></is></c>"""
                    }.joinToString("")
                    """<row r="${rIdx + 1}">$cells</row>"""
                }.joinToString("")
                put(
                    "xl/worksheets/sheet${idx + 1}.xml",
                    """<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>$rowsXml</sheetData></worksheet>"""
                )
            }
        }
        return outFile
    }

    private fun fmt(paise: Long): String = "%.2f".format(Money.fromPaise(paise))
    private fun csvEscape(s: String): String = "\"${s.replace("\"", "\"\"")}\""
    private fun xmlEscape(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun colLetter(idx: Int): String = ('A' + (idx % 26)).toString()
}
