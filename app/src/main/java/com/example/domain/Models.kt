package com.example.domain

/**
 * Canonical domain models mirroring Smart Family Finance specification.
 * All monetary amounts are strictly integer paise (Long, 1 INR = 100 paise).
 */
enum class TxType(val key: String, val label: String) {
    INCOME("income", "Income"),
    EXPENSE("expense", "Expense"),
    SAVING("saving", "Saving"),
    DEBT_PAYMENT("debt_payment", "Debt / EMI"),
    TRANSFER("transfer", "Transfer");

    companion object {
        fun fromKey(k: String): TxType = entries.firstOrNull { it.key == k } ?: EXPENSE
    }
}

data class FamilyMember(
    val id: String,
    val name: String,
    val role: String, // Primary, Spouse, Parent, Child, Dependent
    val avatarColorHex: Long,
    val monthlyIncomePaise: Long = 0L,
    val pinHash: String = "",
)

data class TxRecord(
    val id: String,
    val date: String, // yyyy-MM-dd
    val type: String, // income | expense | saving | debt_payment | transfer
    val amountPaise: Long,
    val category: String,
    val description: String,
    val memberId: String,
    val toMemberId: String? = null,
    val paymentMethod: String = "UPI", // UPI, Cash, Card, NetBanking, Auto-Debit
    val tags: String = "",
    val receiptPath: String? = null,
    val gstPaise: Long = 0L,
    val taxSection: String = "", // "", "80C", "80D", "80CCD1B", "HRA"
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val fingerprint: String
        get() = "$date|$type|$amountPaise|${category.lowercase().trim()}|${description.lowercase().trim()}|$memberId|${paymentMethod.lowercase().trim()}|${tags.lowercase().trim()}"
}

data class SavingsGoal(
    val id: String,
    val name: String,
    val category: String, // Emergency, House, Vehicle, Education, Marriage, Vacation, Retirement, Custom
    val targetPaise: Long,
    val targetDate: String, // yyyy-MM-dd
    val ownerMemberId: String? = null, // null = shared family goal
    val priority: String = "High",
    val updatedAt: Long = System.currentTimeMillis(),
)

data class GoalContribution(
    val id: String,
    val goalId: String,
    val memberId: String,
    val amountPaise: Long,
    val date: String,
    val note: String = "",
)

data class LoanRecord(
    val id: String,
    val name: String,
    val lender: String,
    val memberId: String,
    val principalPaise: Long,
    val remainingPaise: Long,
    val annualInterestPct: Double,
    val emiPaise: Long,
    val dueDayOfMonth: Int,
    val tenureMonthsRemaining: Int,
    val updatedAt: Long = System.currentTimeMillis(),
)

data class InvestmentRecord(
    val id: String,
    val name: String,
    val assetType: String, // FD, RD, PPF, EPF, NPS, Mutual Fund, SIP, Stock, Gold, Real Estate, Other
    val memberId: String,
    val investedPaise: Long,
    val currentValuePaise: Long,
    val units: Double = 0.0,
    val symbol: String = "", // AMFI code, NSE/BSE ticker, or GOLD_INR_GRAM
    val latestPricePaise: Long = 0L,
    val annualReturnPct: Double = 0.0,
    val taxSection: String = "", // "", "80C", "80CCD1B"
    val lastUpdatedAt: Long = System.currentTimeMillis(),
)

data class BillDeadline(
    val id: String,
    val title: String,
    val category: String, // EMI, Credit Card, Insurance, PPF/80C, Advance Tax, ITR, School Fees, Utility
    val amountPaise: Long,
    val dueDate: String, // yyyy-MM-dd
    val recurrence: String = "monthly", // once, monthly, quarterly, yearly
    val memberId: String? = null,
    val isPaid: Boolean = false,
    val paidDate: String? = null,
)

data class RecurringSchedule(
    val id: String,
    val title: String,
    val type: String,
    val amountPaise: Long,
    val category: String,
    val memberId: String,
    val paymentMethod: String,
    val dayOfMonth: Int,
    val lastSyncedMonth: String = "", // yyyy-MM
)

data class SavedCalculation(
    val id: String,
    val calculatorType: String,
    val title: String,
    val summary: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class InsightStatus(
    val id: String,
    val status: String, // accepted | dismissed
    val updatedAt: Long = System.currentTimeMillis(),
)

data class AuditLogEntry(
    val id: String,
    val timestamp: Long,
    val action: String,
    val detail: String,
)

data class MarketQuote(
    val symbol: String,
    val name: String,
    val pricePaise: Long,
    val changePct: Double = 0.0,
    val currency: String = "INR",
    val updatedAt: Long = System.currentTimeMillis(),
)

data class CachedMarketOverview(
    val fetchedAt: Long = 0L,
    val usdInr: Double = 0.0,
    val gold24kPerGramPaise: Long = 0L,
    val silver999PerGramPaise: Long = 0L,
    val platinumPerGramPaise: Long = 0L,
    val nifty50: Double = 0.0,
    val niftyChangePct: Double = 0.0,
    val sensex: Double = 0.0,
    val sensexChangePct: Double = 0.0,
    val holdingQuotesJson: String = "{}",
    val errorNote: String = "",
)

data class AppSettings(
    val darkMode: Boolean = false,
    val useSystemTheme: Boolean = false,
    val themePalette: String = "neobank", // neobank | dark_fintech | pastel | royal_indigo | emerald_forest | sunset_terracotta | ocean_teal
    val language: String = "en", // en | hi
    val fontScale: Float = 1.0f, // 0.88f..1.30f
    val hideAmounts: Boolean = false,
    val activeStrategyId: String = "s01_50_30_20",
    val planningIncomeOverridePaise: Long = 0L,
    val openingBalancePaise: Long = 18500000L, // ₹1,85,000
    val syncOnOpen: Boolean = true,
    val appPinHash: String = "",
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int = 0, // 0 = Off, 2, 5, 15
    val eveningReminderEnabled: Boolean = true,
    val eveningReminderTime: String = "20:00",
    val selectedMemberId: String? = null, // null = Combined Family
    val showMarketsTab: Boolean = false,
    val lastSyncedMonthBanner: String = "",
    val hasSeededSampleData: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val lastBackupAtMillis: Long = 0L,
    val backupFolderUri: String = "",
    val autoBackupEnabled: Boolean = false,
    val lastClosedMonth: String = "",
)

data class CategoryBudget(
    val category: String,
    val monthlyLimitPaise: Long,
)

data class NetWorthSnapshot(
    val yearMonth: String, // yyyy-MM
    val netWorthPaise: Long,
    val assetsPaise: Long,
    val debtPaise: Long,
)

data class CustomCategory(
    val id: String,
    val name: String,
    val type: String, // expense | income | saving | debt_payment
)

data class SplitGroup(
    val id: String,
    val name: String,
    val kind: String = "tour", // family | tour | roommates | event
    val participantsCsv: String, // comma-separated display names
    val createdAt: Long = System.currentTimeMillis(),
) {
    val participants: List<String>
        get() = participantsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
}

data class SplitExpense(
    val id: String,
    val groupId: String,
    val title: String,
    val amountPaise: Long,
    val paidBy: String,
    val splitMode: String = "equal", // equal | custom | percent
    val splitsSpec: String = "", // csv of "Name:value" (paise for custom, pct*100 or raw pct for percent)
    val participantsCsv: String = "", // participants included in this expense (empty = all)
    val category: String = "Travel",
    val date: String,
    val isSettlement: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class HouseholdState(
    val members: List<FamilyMember> = emptyList(),
    val transactions: List<TxRecord> = emptyList(),
    val goals: List<SavingsGoal> = emptyList(),
    val contributions: List<GoalContribution> = emptyList(),
    val loans: List<LoanRecord> = emptyList(),
    val investments: List<InvestmentRecord> = emptyList(),
    val billDeadlines: List<BillDeadline> = emptyList(),
    val recurringSchedules: List<RecurringSchedule> = emptyList(),
    val savedCalculations: List<SavedCalculation> = emptyList(),
    val insightStatuses: List<InsightStatus> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val categoryBudgets: List<CategoryBudget> = emptyList(),
    val netWorthSnapshots: List<NetWorthSnapshot> = emptyList(),
    val customCategories: List<CustomCategory> = emptyList(),
    val splitGroups: List<SplitGroup> = emptyList(),
    val splitExpenses: List<SplitExpense> = emptyList(),
    val marketOverview: CachedMarketOverview = CachedMarketOverview(),
    val settings: AppSettings = AppSettings(),
)

val EXPENSE_CATEGORIES = listOf(
    "Groceries", "Rent & Housing", "Utilities", "Transport & Fuel",
    "Dining & Food", "Medical & Health", "Education", "Shopping",
    "Entertainment", "Insurance", "Travel", "Gifts & Charity", "Subscriptions", "Other"
)

val INCOME_CATEGORIES = listOf(
    "Salary", "Business Income", "Freelance", "Rental Income",
    "Dividends", "Interest", "Bonus", "Refund", "Other Income"
)

val SAVING_CATEGORIES = listOf(
    "Emergency Fund", "PPF", "FD / RD", "Mutual Fund SIP", "Gold",
    "NPS", "EPF", "Goal Savings", "Other Saving"
)

val DEBT_CATEGORIES = listOf(
    "Home Loan EMI", "Car Loan EMI", "Personal Loan EMI", "Education Loan EMI",
    "Credit Card Bill", "Extra Loan Repayment", "Other Debt"
)

val PAYMENT_METHODS = listOf("UPI", "Card", "NetBanking", "Cash", "Auto-Debit")
val INVESTMENT_TYPES = listOf(
    "FD", "RD", "PPF", "EPF", "NPS", "Mutual Fund", "SIP", "Stock", "Gold", "Real Estate", "Other"
)
val GOAL_CATEGORIES = listOf(
    "Emergency", "House", "Vehicle", "Education", "Marriage", "Vacation", "Retirement", "Custom"
)
val BILL_CATEGORIES = listOf(
    "EMI", "Credit Card", "Insurance", "PPF/80C", "Advance Tax", "ITR", "School Fees", "Utility"
)
