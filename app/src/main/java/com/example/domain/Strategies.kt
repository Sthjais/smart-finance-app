package com.example.domain

data class FinanceStrategy(
    val id: String,
    val number: Int,
    val group: String, // "Budget Allocation" | "Savings" | "Debt"
    val name: String,
    val tagline: String,
    val needsPct: Int = 50,
    val wantsPct: Int = 30,
    val saveDebtPct: Int = 20,
    val targetMonthlyRule: (planningIncomePaise: Long, essentialPlusEmiPaise: Long) -> Long = { inc, _ -> Money.pctOfPaise(inc, 20.0) },
)

/**
 * Complete catalog of 24 Budgeting, Savings & Debt Strategies from the specification.
 */
object StrategyEngine {
    val ALL_STRATEGIES: List<FinanceStrategy> = listOf(
        // Budget Allocation (1–10)
        FinanceStrategy("s01_50_30_20", 1, "Budget Allocation", "50/30/20 Rule", "50% Needs, 30% Wants, 20% Savings & Debt", 50, 30, 20) { inc, _ -> Money.pctOfPaise(inc, 20.0) },
        FinanceStrategy("s02_70_20_10", 2, "Budget Allocation", "70/20/10 Rule", "70% Living, 20% Savings, 10% Debt/Charity", 70, 0, 30) { inc, _ -> Money.pctOfPaise(inc, 20.0) },
        FinanceStrategy("s03_60_20_20", 3, "Budget Allocation", "60/20/20 Rule", "60% Essentials, 20% Lifestyle, 20% Future", 60, 20, 20) { inc, _ -> Money.pctOfPaise(inc, 20.0) },
        FinanceStrategy("s04_80_20", 4, "Budget Allocation", "80/20 Rule", "Save 20% first, spend the remaining 80% freely", 80, 0, 20) { inc, _ -> Money.pctOfPaise(inc, 20.0) },
        FinanceStrategy("s05_zero_based", 5, "Budget Allocation", "Zero-Based Budget", "Assign every single rupee a purpose (Income − Plan = ₹0)", 55, 20, 25) { inc, _ -> Money.pctOfPaise(inc, 25.0) },
        FinanceStrategy("s06_pay_yourself_first", 6, "Budget Allocation", "Pay Yourself First", "Automate SIPs & goals on payday before discretionary spend", 50, 25, 25) { inc, _ -> Money.pctOfPaise(inc, 25.0) },
        FinanceStrategy("s07_envelope", 7, "Budget Allocation", "Digital Envelope System", "Cap groceries, dining, fuel & shopping in fixed envelopes", 55, 25, 20) { inc, _ -> Money.pctOfPaise(inc, 20.0) },
        FinanceStrategy("s08_reverse", 8, "Budget Allocation", "Reverse Budgeting", "Lock retirement & goal transfers first, skip micro-tracking", 50, 20, 30) { inc, _ -> Money.pctOfPaise(inc, 30.0) },
        FinanceStrategy("s09_values", 9, "Budget Allocation", "Values-Based Budget", "Cut low-joy expenses, fund family education, health & memories", 55, 20, 25) { inc, _ -> Money.pctOfPaise(inc, 25.0) },
        FinanceStrategy("s10_custom", 10, "Budget Allocation", "Custom Percentage Split", "Tailored household split aligned with your in-hand salary", 45, 25, 30) { inc, _ -> Money.pctOfPaise(inc, 30.0) },
        // Savings (11–20)
        FinanceStrategy("s11_52_week", 11, "Savings", "52-Week Savings Challenge", "Save ₹100 more each week for a painless annual corpus", 55, 25, 20) { _, _ -> Money.toPaise(10_500.0) },
        FinanceStrategy("s12_30_day", 12, "Savings", "30-Day Pause Rule", "Wait 30 days on non-essential purchases above ₹2,000", 55, 20, 25) { inc, _ -> Money.pctOfPaise(inc, 22.0) },
        FinanceStrategy("s13_no_spend", 13, "Savings", "No-Spend Weekend Challenge", "Designate 4 zero-discretionary days every month", 55, 15, 30) { inc, _ -> Money.pctOfPaise(inc, 25.0) },
        FinanceStrategy("s14_round_up", 14, "Savings", "Round-Up Savings", "Round every UPI spend up to the next ₹100 and stash the delta", 60, 20, 20) { inc, _ -> Money.pctOfPaise(inc, 15.0) },
        FinanceStrategy("s15_auto_monthly", 15, "Savings", "Automatic Monthly Savings", "Fixed standing instruction on the 2nd of every month", 50, 25, 25) { inc, _ -> Money.pctOfPaise(inc, 25.0) },
        FinanceStrategy("s16_emergency_6x", 16, "Savings", "Emergency Fund (6× Essential)", "Build 6 months of core household bills + EMIs in liquid FD/fund", 60, 15, 25) { _, ess -> ess * 6L / 12L },
        FinanceStrategy("s17_sinking_funds", 17, "Savings", "Sinking Funds Method", "Pre-save monthly for school fees, insurance & festival expenses", 55, 20, 25) { inc, _ -> Money.pctOfPaise(inc, 22.0) },
        FinanceStrategy("s18_incremental", 18, "Savings", "Incremental +1% Savings", "Raise your family savings rate by 1% every quarter", 50, 25, 25) { inc, _ -> Money.pctOfPaise(inc, 24.0) },
        FinanceStrategy("s19_goal_based", 19, "Savings", "Goal-Based Buckets", "Tie every saved rupee to House, Education, Marriage or Retirement", 50, 20, 30) { inc, _ -> Money.pctOfPaise(inc, 30.0) },
        FinanceStrategy("s20_expense_reduction", 20, "Savings", "Expense Reduction Sprint", "Audit subscriptions, groceries & utilities to cut 10% burn", 50, 20, 30) { inc, _ -> Money.pctOfPaise(inc, 28.0) },
        // Debt (21–24)
        FinanceStrategy("s21_snowball", 21, "Debt", "Debt Snowball Method", "Clear smallest balance loan first for rapid psychological wins", 50, 15, 35) { inc, _ -> Money.pctOfPaise(inc, 35.0) },
        FinanceStrategy("s22_avalanche", 22, "Debt", "Debt Avalanche Method", "Attack highest-interest loan first to minimize total interest paid", 50, 15, 35) { inc, _ -> Money.pctOfPaise(inc, 35.0) },
        FinanceStrategy("s23_extra_emi", 23, "Debt", "Extra EMI Repayment", "Pay 1 extra EMI every year to shave years off a Home Loan", 55, 15, 30) { inc, _ -> Money.pctOfPaise(inc, 30.0) },
        FinanceStrategy("s24_consolidation", 24, "Debt", "Debt Consolidation Check", "Compare combining high-APR cards into one lower-rate loan", 55, 15, 30) { inc, _ -> Money.pctOfPaise(inc, 30.0) },
    )

    fun byId(id: String): FinanceStrategy = ALL_STRATEGIES.firstOrNull { it.id == id } ?: ALL_STRATEGIES.first()
}
