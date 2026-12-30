package com.example.domain

data class FinancialInsight(
    val id: String,
    val severity: String, // "good" | "tip" | "warn"
    val title: String,
    val detail: String,
    val actionLabel: String = "Got it",
)

/**
 * 100% offline deterministic rule-based money insights engine.
 */
object IntelligenceEngine {
    fun generate(state: HouseholdState, cashFlow: MonthlyCashFlow): List<FinancialInsight> {
        val list = mutableListOf<FinancialInsight>()
        val hide = state.settings.hideAmounts
        val income = maxOf(cashFlow.incomePaise, state.settings.planningIncomeOverridePaise)

        // 1. Savings rate check
        if (income > 0L) {
            val saveRate = (cashFlow.savingsPaise.toDouble() / income.toDouble()) * 100.0
            if (saveRate >= 20.0) {
                list.add(
                    FinancialInsight(
                        id = "ins_save_rate_good",
                        severity = "good",
                        title = "Strong savings rate (${"%.0f".format(saveRate)}%)",
                        detail = "You have parked ${Money.formatINR(cashFlow.savingsPaise, hide)} into savings this month — hitting the 20% benchmark.",
                        actionLabel = "Keep going",
                    )
                )
            } else {
                val gap = Money.pctOfPaise(income, 20.0) - cashFlow.savingsPaise
                list.add(
                    FinancialInsight(
                        id = "ins_save_rate_low",
                        severity = "tip",
                        title = "Savings rate below 20% (${"%.0f".format(saveRate)}%)",
                        detail = "Adding ${Money.formatINR(gap.coerceAtLeast(0L), hide)} more to goals/SIPs this month completes the 50/30/20 target.",
                        actionLabel = "Review budget",
                    )
                )
            }
        }

        // 2. Debt-to-income check
        if (income > 0L && cashFlow.debtPaymentPaise > 0L) {
            val dti = (cashFlow.debtPaymentPaise.toDouble() / income.toDouble()) * 100.0
            if (dti > 35.0) {
                list.add(
                    FinancialInsight(
                        id = "ins_dti_high",
                        severity = "warn",
                        title = "EMIs consume ${"%.0f".format(dti)}% of income",
                        detail = "Consider Debt Avalanche in Debt Manager to clear high-interest credit before taking new loans.",
                        actionLabel = "Optimize debt",
                    )
                )
            }
        }

        // 3. Emergency fund readiness
        val emergencySaved = state.goals.filter { it.category.equals("Emergency", true) }
            .sumOf { g -> state.contributions.filter { it.goalId == g.id }.sumOf { it.amountPaise } }
        val monthlyCore = maxOf(cashFlow.expensePaise + cashFlow.debtPaymentPaise, Money.toPaise(50_000.0))
        val target6x = monthlyCore * 6L
        if (emergencySaved < target6x) {
            list.add(
                FinancialInsight(
                    id = "ins_emergency_gap",
                    severity = "tip",
                    title = "Emergency fund at ${(emergencySaved * 100L / target6x.coerceAtLeast(1L))}% of 6× target",
                    detail = "Target ${Money.formatINRCompact(target6x, hide)} in liquid funds/FDs for 6 months of family security.",
                    actionLabel = "Top up goal",
                )
            )
        }

        // 4. Section 80C headroom
        val taxTotals = AccountingEngine.taxSectionTotalsPaise(state)
        val cap80C = Money.toPaise(1_50_000.0)
        if (taxTotals.section80CPaise < cap80C) {
            val left = cap80C - taxTotals.section80CPaise
            list.add(
                FinancialInsight(
                    id = "ins_80c_headroom",
                    severity = "tip",
                    title = "80C room remaining: ${Money.formatINRCompact(left, hide)}",
                    detail = "PPF, ELSS, or EPF contributions before March 31 reduce taxable income under the Old Regime.",
                    actionLabel = "Open Tax Tracker",
                )
            )
        }

        // 5. Duplicate entries warning
        val dupes = AccountingEngine.detectDuplicateIds(state.transactions)
        if (dupes.isNotEmpty()) {
            list.add(
                FinancialInsight(
                    id = "ins_dupes",
                    severity = "warn",
                    title = "${dupes.size} possible duplicate entries found",
                    detail = "Open Ledger to inspect flagged rows sharing the same date, type, amount, and category.",
                    actionLabel = "Inspect ledger",
                )
            )
        }

        // 6. Top expense category concentration
        val topCat = AccountingEngine.expenseByCategory(state.transactions, cashFlow.yearMonth).firstOrNull()
        if (topCat != null && cashFlow.expensePaise > 0L) {
            val pct = (topCat.second * 100L / cashFlow.expensePaise)
            if (pct >= 35L) {
                list.add(
                    FinancialInsight(
                        id = "ins_top_cat_${topCat.first}",
                        severity = "tip",
                        title = "${topCat.first} is $pct% of monthly spend",
                        detail = "Total ${Money.formatINR(topCat.second, hide)} this month. Setting a digital envelope helps trim surprises.",
                        actionLabel = "Set envelope",
                    )
                )
            }
        }

        // 7. Unpaid upcoming deadlines
        val unpaid = state.billDeadlines.count { !it.isPaid }
        if (unpaid > 0) {
            list.add(
                FinancialInsight(
                    id = "ins_bills_due",
                    severity = "good",
                    title = "$unpaid upcoming bill/tax deadlines tracked",
                    detail = "Mark bills paid in Calendar to auto-advance recurring monthly & yearly due dates.",
                    actionLabel = "View calendar",
                )
            )
        }

        return list
    }
}
