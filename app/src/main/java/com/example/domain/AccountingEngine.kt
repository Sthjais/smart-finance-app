package com.example.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max
import kotlin.math.roundToLong

data class MonthlyCashFlow(
    val yearMonth: String,
    val openingBalancePaise: Long,
    val incomePaise: Long,
    val expensePaise: Long,
    val savingsPaise: Long,
    val debtPaymentPaise: Long,
    val transferVolumePaise: Long,
    val closingBalancePaise: Long,
    val safeToSpendRemainingPaise: Long,
    val safeToSpendPerDayPaise: Long,
    val daysLeftInMonth: Int,
)

data class NetWorthSummary(
    val liquidCashPaise: Long,
    val totalSavingsPaise: Long,
    val totalInvestmentsValuePaise: Long,
    val totalInvestmentsCostPaise: Long,
    val totalDebtPaise: Long,
    val netWorthPaise: Long,
)

data class MemberContributionSummary(
    val member: FamilyMember,
    val incomePaise: Long,
    val expensePaise: Long,
    val savingsPaise: Long,
    val debtPaymentPaise: Long,
)

/**
 * Exact accounting invariants:
 * - Closing = Opening + Income - Expense - Savings - DebtPayment
 * - NetWorth = LiquidCash + TotalSavings + TotalInvestmentsValue - TotalDebt
 * - Internal transfers (type == "transfer") NEVER enter household Income/Expense/Savings totals.
 */
object AccountingEngine {

    fun filterByMember(transactions: List<TxRecord>, memberId: String?): List<TxRecord> {
        if (memberId.isNullOrBlank()) return transactions
        return transactions.filter { it.memberId == memberId || it.toMemberId == memberId }
    }

    fun calculateMonthlyCashFlow(
        transactions: List<TxRecord>,
        yearMonth: String,
        openingBalancePaise: Long,
        planningIncomeOverridePaise: Long,
        expectedMonthlyIncomePaise: Long,
        today: LocalDate = LocalDate.now(),
        selectedMemberId: String? = null,
    ): MonthlyCashFlow {
        val monthTxs = filterByMember(transactions, selectedMemberId)
            .filter { it.date.startsWith(yearMonth) }

        var income = 0L
        var expense = 0L
        var savings = 0L
        var debt = 0L
        var transfers = 0L

        for (tx in monthTxs) {
            when (tx.type) {
                TxType.INCOME.key -> {
                    if (selectedMemberId == null || tx.memberId == selectedMemberId) income += tx.amountPaise
                }
                TxType.EXPENSE.key -> {
                    if (selectedMemberId == null || tx.memberId == selectedMemberId) expense += tx.amountPaise
                }
                TxType.SAVING.key -> {
                    if (selectedMemberId == null || tx.memberId == selectedMemberId) savings += tx.amountPaise
                }
                TxType.DEBT_PAYMENT.key -> {
                    if (selectedMemberId == null || tx.memberId == selectedMemberId) debt += tx.amountPaise
                }
                TxType.TRANSFER.key -> {
                    transfers += tx.amountPaise
                }
            }
        }

        val closing = openingBalancePaise + income - expense - savings - debt

        val effectiveIncome = when {
            planningIncomeOverridePaise > 0L -> planningIncomeOverridePaise
            income > 0L -> income
            else -> expectedMonthlyIncomePaise
        }
        val remaining = max(0L, effectiveIncome - (expense + savings + debt))

        val ym = runCatching { YearMonth.parse(yearMonth) }.getOrElse { YearMonth.from(today) }
        val daysLeft = when {
            ym == YearMonth.from(today) -> max(1, ym.lengthOfMonth() - today.dayOfMonth + 1)
            ym.isAfter(YearMonth.from(today)) -> ym.lengthOfMonth()
            else -> 1
        }
        val safePerDay = (remaining.toDouble() / daysLeft.toDouble()).roundToLong()

        return MonthlyCashFlow(
            yearMonth = yearMonth,
            openingBalancePaise = openingBalancePaise,
            incomePaise = income,
            expensePaise = expense,
            savingsPaise = savings,
            debtPaymentPaise = debt,
            transferVolumePaise = transfers,
            closingBalancePaise = closing,
            safeToSpendRemainingPaise = remaining,
            safeToSpendPerDayPaise = safePerDay,
            daysLeftInMonth = daysLeft,
        )
    }

    fun calculateNetWorth(state: HouseholdState, selectedMemberId: String? = null): NetWorthSummary {
        val txs = filterByMember(state.transactions, selectedMemberId)
        var netTxCash = 0L
        for (tx in txs) {
            when (tx.type) {
                TxType.INCOME.key -> if (selectedMemberId == null || tx.memberId == selectedMemberId) netTxCash += tx.amountPaise
                TxType.EXPENSE.key -> if (selectedMemberId == null || tx.memberId == selectedMemberId) netTxCash -= tx.amountPaise
                TxType.SAVING.key -> if (selectedMemberId == null || tx.memberId == selectedMemberId) netTxCash -= tx.amountPaise
                TxType.DEBT_PAYMENT.key -> if (selectedMemberId == null || tx.memberId == selectedMemberId) netTxCash -= tx.amountPaise
                TxType.TRANSFER.key -> {
                    if (selectedMemberId != null) {
                        if (tx.memberId == selectedMemberId) netTxCash -= tx.amountPaise
                        if (tx.toMemberId == selectedMemberId) netTxCash += tx.amountPaise
                    }
                }
            }
        }
        val liquidCash = state.settings.openingBalancePaise + netTxCash
        val contribs = if (selectedMemberId == null) state.contributions else state.contributions.filter { it.memberId == selectedMemberId }
        val totalSavings = contribs.sumOf { it.amountPaise }
        val investments = if (selectedMemberId == null) state.investments else state.investments.filter { it.memberId == selectedMemberId }
        val invValue = investments.sumOf { it.currentValuePaise }
        val invCost = investments.sumOf { it.investedPaise }
        val loans = if (selectedMemberId == null) state.loans else state.loans.filter { it.memberId == selectedMemberId }
        val totalDebt = loans.sumOf { it.remainingPaise }
        val netWorth = liquidCash + totalSavings + invValue - totalDebt

        return NetWorthSummary(
            liquidCashPaise = liquidCash,
            totalSavingsPaise = totalSavings,
            totalInvestmentsValuePaise = invValue,
            totalInvestmentsCostPaise = invCost,
            totalDebtPaise = totalDebt,
            netWorthPaise = netWorth,
        )
    }

    fun calculateMemberContributions(
        members: List<FamilyMember>,
        transactions: List<TxRecord>,
        yearMonth: String,
    ): List<MemberContributionSummary> {
        val monthTxs = transactions.filter { it.date.startsWith(yearMonth) && it.type != TxType.TRANSFER.key }
        return members.map { m ->
            val mt = monthTxs.filter { it.memberId == m.id }
            MemberContributionSummary(
                member = m,
                incomePaise = mt.filter { it.type == TxType.INCOME.key }.sumOf { it.amountPaise },
                expensePaise = mt.filter { it.type == TxType.EXPENSE.key }.sumOf { it.amountPaise },
                savingsPaise = mt.filter { it.type == TxType.SAVING.key }.sumOf { it.amountPaise },
                debtPaymentPaise = mt.filter { it.type == TxType.DEBT_PAYMENT.key }.sumOf { it.amountPaise },
            )
        }
    }

    fun detectDuplicateIds(transactions: List<TxRecord>): Set<String> {
        val seen = mutableMapOf<String, String>()
        val dupes = mutableSetOf<String>()
        for (tx in transactions) {
            val key = "${tx.date}|${tx.type}|${tx.amountPaise}|${tx.category.lowercase().trim()}"
            val prev = seen[key]
            if (prev != null) {
                dupes.add(prev)
                dupes.add(tx.id)
            } else {
                seen[key] = tx.id
            }
        }
        return dupes
    }

    fun expenseByCategory(transactions: List<TxRecord>, yearMonth: String, memberId: String? = null): List<Pair<String, Long>> {
        return filterByMember(transactions, memberId)
            .filter { it.date.startsWith(yearMonth) && it.type == TxType.EXPENSE.key }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }
            .toList()
            .sortedByDescending { it.second }
    }

    fun lastFiveMonthsTrend(
        transactions: List<TxRecord>,
        anchorMonth: String,
        memberId: String? = null,
    ): List<Triple<String, Long, Long>> {
        val ym = runCatching { YearMonth.parse(anchorMonth) }.getOrElse { YearMonth.now() }
        val filtered = filterByMember(transactions, memberId)
        return (4 downTo 0).map { offset ->
            val target = ym.minusMonths(offset.toLong())
            val prefix = target.toString()
            val mTxs = filtered.filter { it.date.startsWith(prefix) }
            val inc = mTxs.filter { it.type == TxType.INCOME.key }.sumOf { it.amountPaise }
            val exp = mTxs.filter { it.type == TxType.EXPENSE.key }.sumOf { it.amountPaise }
            Triple(target.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, inc, exp)
        }
    }

    fun advanceDueDate(dueDate: String, recurrence: String): String {
        val date = runCatching { LocalDate.parse(dueDate) }.getOrElse { LocalDate.now() }
        return when (recurrence.lowercase()) {
            "monthly" -> date.plusMonths(1).toString()
            "quarterly" -> date.plusMonths(3).toString()
            "yearly" -> date.plusYears(1).toString()
            else -> dueDate
        }
    }

    fun taxSectionTotalsPaise(state: HouseholdState): TaxTrackerTotals {
        val tx80C = state.transactions.filter { it.taxSection == "80C" }.sumOf { it.amountPaise }
        val inv80C = state.investments.filter { it.taxSection == "80C" || it.assetType in listOf("PPF", "EPF") }.sumOf { it.investedPaise.coerceAtMost(15_000_000L) }
        val sec80C = (tx80C + inv80C).coerceAtLeast(0L)
        val sec80D = state.transactions.filter { it.taxSection == "80D" }.sumOf { it.amountPaise }
        val txNps = state.transactions.filter { it.taxSection == "80CCD1B" }.sumOf { it.amountPaise }
        val invNps = state.investments.filter { it.taxSection == "80CCD1B" || it.assetType == "NPS" }.sumOf { it.investedPaise }
        val sec80CCD1B = txNps + invNps
        val hraRent = state.transactions.filter { it.taxSection == "HRA" || it.category == "Rent & Housing" }.sumOf { it.amountPaise }
        return TaxTrackerTotals(
            section80CPaise = sec80C,
            section80DPaise = sec80D,
            section80CCD1BPaise = sec80CCD1B,
            annualRentEstimatePaise = hraRent,
        )
    }
}

data class TaxTrackerTotals(
    val section80CPaise: Long,
    val section80DPaise: Long,
    val section80CCD1BPaise: Long,
    val annualRentEstimatePaise: Long,
)

data class PeriodMetrics(
    val label: String,
    val incomePaise: Long,
    val expensePaise: Long,
    val savingsPaise: Long,
    val debtPaise: Long,
) {
    val netCashFlowPaise: Long get() = incomePaise - expensePaise - savingsPaise - debtPaise
    val savingsRatePct: Double get() = if (incomePaise > 0L) (savingsPaise.toDouble() / incomePaise.toDouble()) * 100.0 else 0.0
}

data class CategoryBudgetStatus(
    val category: String,
    val spentPaise: Long,
    val limitPaise: Long,
    val rolloverPaise: Long = 0L,
) {
    val effectiveLimitPaise: Long get() = limitPaise + rolloverPaise
    val pctUsed: Float get() = if (effectiveLimitPaise > 0L) spentPaise.toFloat() / effectiveLimitPaise.toFloat() else 0f
    val isOverBudget: Boolean get() = effectiveLimitPaise > 0L && spentPaise > effectiveLimitPaise
    val isNearLimit: Boolean get() = effectiveLimitPaise > 0L && !isOverBudget && pctUsed >= 0.8f
}

object PeriodAnalytics {
    fun summarizeMonth(transactions: List<TxRecord>, yearMonth: String): PeriodMetrics {
        val list = transactions.filter { it.date.startsWith(yearMonth) && it.type != TxType.TRANSFER.key }
        return summarizeList(yearMonth, list)
    }

    /** Indian Financial Year runs April 1 to March 31 (e.g., startYear=2026 => FY 2026-27). */
    fun summarizeFinancialYear(transactions: List<TxRecord>, startYear: Int): PeriodMetrics {
        val start = "${startYear}-04-01"
        val end = "${startYear + 1}-03-31"
        val list = transactions.filter { it.date >= start && it.date <= end && it.type != TxType.TRANSFER.key }
        val shortEnd = ((startYear + 1) % 100).toString().padStart(2, '0')
        return summarizeList("FY $startYear-$shortEnd", list)
    }

    private fun summarizeList(label: String, list: List<TxRecord>): PeriodMetrics {
        return PeriodMetrics(
            label = label,
            incomePaise = list.filter { it.type == TxType.INCOME.key }.sumOf { it.amountPaise },
            expensePaise = list.filter { it.type == TxType.EXPENSE.key }.sumOf { it.amountPaise },
            savingsPaise = list.filter { it.type == TxType.SAVING.key }.sumOf { it.amountPaise },
            debtPaise = list.filter { it.type == TxType.DEBT_PAYMENT.key }.sumOf { it.amountPaise },
        )
    }

    fun categoryBudgetStatuses(
        transactions: List<TxRecord>,
        budgets: List<CategoryBudget>,
        yearMonth: String,
        memberId: String? = null,
        rolloverCategories: Set<String> = emptySet(),
    ): List<CategoryBudgetStatus> {
        val scoped = AccountingEngine.filterByMember(transactions, memberId)
        val spentByCat = scoped
            .filter { it.date.startsWith(yearMonth) && it.type == TxType.EXPENSE.key }
            .groupBy { it.category }
            .mapValues { (_, l) -> l.sumOf { it.amountPaise } }
        val prevSpentByCat = if (rolloverCategories.isEmpty()) {
            emptyMap()
        } else {
            val prevYm = runCatching { YearMonth.parse(yearMonth).minusMonths(1).toString() }.getOrNull()
            if (prevYm == null) {
                emptyMap()
            } else {
                scoped
                    .filter { it.date.startsWith(prevYm) && it.type == TxType.EXPENSE.key }
                    .groupBy { it.category }
                    .mapValues { (_, l) -> l.sumOf { it.amountPaise } }
            }
        }
        return budgets
            .filter { it.monthlyLimitPaise > 0L }
            .map { b ->
                val rollover = if (b.category in rolloverCategories) {
                    val prevSpent = prevSpentByCat[b.category] ?: 0L
                    (b.monthlyLimitPaise - prevSpent).coerceAtLeast(0L)
                } else {
                    0L
                }
                CategoryBudgetStatus(
                    category = b.category,
                    spentPaise = spentByCat[b.category] ?: 0L,
                    limitPaise = b.monthlyLimitPaise,
                    rolloverPaise = rollover,
                )
            }
            .sortedByDescending { it.pctUsed }
    }

    /**
     * Projects end-of-month closing balance after unpaid bills due by end of the active month
     * and unsynced recurring outflows (avoiding double-counting matching titles).
     */
    fun calculateCashflowForecast(
        currentClosingPaise: Long,
        billDeadlines: List<BillDeadline>,
        recurringSchedules: List<RecurringSchedule>,
        yearMonth: String,
    ): CashflowForecast {
        val monthEnd = runCatching { YearMonth.parse(yearMonth).atEndOfMonth().toString() }
            .getOrDefault("$yearMonth-31")
        val pendingBills = billDeadlines.filter { !it.isPaid && it.amountPaise > 0L && it.dueDate <= monthEnd }
        val pendingBillsPaise = pendingBills.sumOf { it.amountPaise }
        val billTitles = pendingBills.map { it.title.trim().lowercase() }.toSet()

        val pendingRecurring = recurringSchedules.filter { r ->
            r.type != TxType.INCOME.key &&
                r.amountPaise > 0L &&
                r.lastSyncedMonth != yearMonth &&
                r.title.trim().lowercase() !in billTitles
        }
        val pendingRecurringPaise = pendingRecurring.sumOf { it.amountPaise }
        val totalPending = pendingBillsPaise + pendingRecurringPaise

        return CashflowForecast(
            currentClosingPaise = currentClosingPaise,
            pendingBillsPaise = pendingBillsPaise,
            pendingRecurringPaise = pendingRecurringPaise,
            pendingCount = pendingBills.size + pendingRecurring.size,
            totalPendingOutflowPaise = totalPending,
            projectedClosingPaise = currentClosingPaise - totalPending,
        )
    }

    private val ESSENTIAL_CATEGORIES = setOf(
        "groceries", "rent & housing", "utilities", "electricity", "water", "gas",
        "healthcare", "medical", "insurance", "education", "school fees",
        "transport & fuel", "fuel", "home loan emi", "car loan emi", "personal loan emi", "emi",
    )

    /**
     * Estimates how many months of essential household expenses liquid cash + emergency savings cover.
     * Averages up to the last 3 months that have expenses (falling back to all expenses if no essential tags).
     */
    fun calculateEmergencyRunway(
        liquidCorpusPaise: Long,
        transactions: List<TxRecord>,
        activeMonth: String,
        targetMonths: Int = 6,
    ): EmergencyRunwayStatus {
        val safeCorpus = liquidCorpusPaise.coerceAtLeast(0L)
        val anchor = runCatching { YearMonth.parse(activeMonth) }.getOrElse { YearMonth.now() }
        val monthsToCheck = (0L..2L).map { anchor.minusMonths(it).toString() }
        val essentialsByMonth = monthsToCheck.mapNotNull { ym ->
            val monthTxs = transactions.filter {
                it.date.startsWith(ym) && (it.type == TxType.EXPENSE.key || it.type == TxType.DEBT_PAYMENT.key)
            }
            if (monthTxs.isEmpty()) null
            else {
                val ess = monthTxs.filter { it.category.trim().lowercase() in ESSENTIAL_CATEGORIES }.sumOf { it.amountPaise }
                if (ess > 0L) ess else monthTxs.sumOf { it.amountPaise }
            }
        }
        val avgEssential = if (essentialsByMonth.isNotEmpty()) {
            essentialsByMonth.sum() / essentialsByMonth.size.toLong()
        } else 0L
        val monthsCovered = if (avgEssential > 0L) safeCorpus.toDouble() / avgEssential.toDouble() else 0.0
        val progress = if (targetMonths > 0) (monthsCovered / targetMonths.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
        val tier = when {
            avgEssential <= 0L -> "none"
            monthsCovered >= targetMonths -> "strong"
            monthsCovered >= 3.0 -> "building"
            else -> "critical"
        }
        return EmergencyRunwayStatus(
            liquidCorpusPaise = safeCorpus,
            avgMonthlyEssentialPaise = avgEssential,
            monthsCovered = monthsCovered,
            targetMonths = targetMonths,
            progressPct = progress,
            statusTier = tier,
        )
    }

    /**
     * Breaks down monthly expenses by normalized payment mode (UPI, Card, Cash, NetBanking, Other).
     */
    fun paymentMethodBreakdown(
        transactions: List<TxRecord>,
        yearMonth: String,
        memberId: String? = null,
    ): List<PaymentModeShare> {
        val expenses = AccountingEngine.filterByMember(transactions, memberId)
            .filter { it.date.startsWith(yearMonth) && it.type == TxType.EXPENSE.key && it.amountPaise > 0L }
        if (expenses.isEmpty()) return emptyList()
        val total = expenses.sumOf { it.amountPaise }.coerceAtLeast(1L)
        return expenses
            .groupBy { normalizePaymentMode(it.paymentMethod) }
            .map { (mode, list) ->
                val sum = list.sumOf { it.amountPaise }
                PaymentModeShare(
                    mode = mode,
                    amountPaise = sum,
                    txCount = list.size,
                    pct = (sum.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                )
            }
            .sortedByDescending { it.amountPaise }
    }

    private fun normalizePaymentMode(raw: String): String {
        val lower = raw.trim().lowercase()
        return when {
            lower.contains("upi") || lower.contains("gpay") || lower.contains("phonepe") || lower.contains("paytm") -> "UPI"
            lower.contains("card") || lower.contains("credit") || lower.contains("debit") -> "Card"
            lower.contains("cash") -> "Cash"
            lower.contains("net") || lower.contains("bank") || lower.contains("imps") || lower.contains("neft") || lower.contains("auto") -> "NetBanking"
            else -> "Other"
        }
    }
}

data class CashflowForecast(
    val currentClosingPaise: Long,
    val pendingBillsPaise: Long,
    val pendingRecurringPaise: Long,
    val pendingCount: Int,
    val totalPendingOutflowPaise: Long,
    val projectedClosingPaise: Long,
)

data class EmergencyRunwayStatus(
    val liquidCorpusPaise: Long,
    val avgMonthlyEssentialPaise: Long,
    val monthsCovered: Double,
    val targetMonths: Int,
    val progressPct: Float,
    val statusTier: String, // "none" | "critical" | "building" | "strong"
)

data class PaymentModeShare(
    val mode: String,
    val amountPaise: Long,
    val txCount: Int,
    val pct: Float,
)
