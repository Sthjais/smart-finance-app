package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.*

@Entity(tableName = "family_members")
data class FamilyMemberEntity(
    @PrimaryKey val id: String,
    val name: String,
    val role: String,
    val avatarColorHex: Long,
    val monthlyIncomePaise: Long,
    val pinHash: String,
) {
    fun toDomain() = FamilyMember(id, name, role, avatarColorHex, monthlyIncomePaise, pinHash)
    companion object {
        fun fromDomain(m: FamilyMember) = FamilyMemberEntity(m.id, m.name, m.role, m.avatarColorHex, m.monthlyIncomePaise, m.pinHash)
    }
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val date: String,
    val type: String,
    val amountPaise: Long,
    val category: String,
    val description: String,
    val memberId: String,
    val toMemberId: String?,
    val paymentMethod: String,
    val tags: String,
    val receiptPath: String?,
    val gstPaise: Long,
    val taxSection: String,
    val updatedAt: Long,
) {
    fun toDomain() = TxRecord(id, date, type, amountPaise, category, description, memberId, toMemberId, paymentMethod, tags, receiptPath, gstPaise, taxSection, updatedAt)
    companion object {
        fun fromDomain(t: TxRecord) = TransactionEntity(t.id, t.date, t.type, t.amountPaise, t.category, t.description, t.memberId, t.toMemberId, t.paymentMethod, t.tags, t.receiptPath, t.gstPaise, t.taxSection, t.updatedAt)
    }
}

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val targetPaise: Long,
    val targetDate: String,
    val ownerMemberId: String?,
    val priority: String,
    val updatedAt: Long,
) {
    fun toDomain() = SavingsGoal(id, name, category, targetPaise, targetDate, ownerMemberId, priority, updatedAt)
    companion object {
        fun fromDomain(g: SavingsGoal) = SavingsGoalEntity(g.id, g.name, g.category, g.targetPaise, g.targetDate, g.ownerMemberId, g.priority, g.updatedAt)
    }
}

@Entity(tableName = "goal_contributions")
data class GoalContributionEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val memberId: String,
    val amountPaise: Long,
    val date: String,
    val note: String,
) {
    fun toDomain() = GoalContribution(id, goalId, memberId, amountPaise, date, note)
    companion object {
        fun fromDomain(c: GoalContribution) = GoalContributionEntity(c.id, c.goalId, c.memberId, c.amountPaise, c.date, c.note)
    }
}

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val lender: String,
    val memberId: String,
    val principalPaise: Long,
    val remainingPaise: Long,
    val annualInterestPct: Double,
    val emiPaise: Long,
    val dueDayOfMonth: Int,
    val tenureMonthsRemaining: Int,
    val updatedAt: Long,
) {
    fun toDomain() = LoanRecord(id, name, lender, memberId, principalPaise, remainingPaise, annualInterestPct, emiPaise, dueDayOfMonth, tenureMonthsRemaining, updatedAt)
    companion object {
        fun fromDomain(l: LoanRecord) = LoanEntity(l.id, l.name, l.lender, l.memberId, l.principalPaise, l.remainingPaise, l.annualInterestPct, l.emiPaise, l.dueDayOfMonth, l.tenureMonthsRemaining, l.updatedAt)
    }
}

@Entity(tableName = "investments")
data class InvestmentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val assetType: String,
    val memberId: String,
    val investedPaise: Long,
    val currentValuePaise: Long,
    val units: Double,
    val symbol: String,
    val latestPricePaise: Long,
    val annualReturnPct: Double,
    val taxSection: String,
    val lastUpdatedAt: Long,
) {
    fun toDomain() = InvestmentRecord(id, name, assetType, memberId, investedPaise, currentValuePaise, units, symbol, latestPricePaise, annualReturnPct, taxSection, lastUpdatedAt)
    companion object {
        fun fromDomain(i: InvestmentRecord) = InvestmentEntity(i.id, i.name, i.assetType, i.memberId, i.investedPaise, i.currentValuePaise, i.units, i.symbol, i.latestPricePaise, i.annualReturnPct, i.taxSection, i.lastUpdatedAt)
    }
}

@Entity(tableName = "bill_deadlines")
data class BillDeadlineEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val amountPaise: Long,
    val dueDate: String,
    val recurrence: String,
    val memberId: String?,
    val isPaid: Boolean,
    val paidDate: String?,
) {
    fun toDomain() = BillDeadline(id, title, category, amountPaise, dueDate, recurrence, memberId, isPaid, paidDate)
    companion object {
        fun fromDomain(b: BillDeadline) = BillDeadlineEntity(b.id, b.title, b.category, b.amountPaise, b.dueDate, b.recurrence, b.memberId, b.isPaid, b.paidDate)
    }
}

@Entity(tableName = "recurring_schedules")
data class RecurringScheduleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val type: String,
    val amountPaise: Long,
    val category: String,
    val memberId: String,
    val paymentMethod: String,
    val dayOfMonth: Int,
    val lastSyncedMonth: String,
) {
    fun toDomain() = RecurringSchedule(id, title, type, amountPaise, category, memberId, paymentMethod, dayOfMonth, lastSyncedMonth)
    companion object {
        fun fromDomain(r: RecurringSchedule) = RecurringScheduleEntity(r.id, r.title, r.type, r.amountPaise, r.category, r.memberId, r.paymentMethod, r.dayOfMonth, r.lastSyncedMonth)
    }
}

@Entity(tableName = "saved_calculations")
data class SavedCalculationEntity(
    @PrimaryKey val id: String,
    val calculatorType: String,
    val title: String,
    val summary: String,
    val createdAt: Long,
) {
    fun toDomain() = SavedCalculation(id, calculatorType, title, summary, createdAt)
    companion object {
        fun fromDomain(s: SavedCalculation) = SavedCalculationEntity(s.id, s.calculatorType, s.title, s.summary, s.createdAt)
    }
}

@Entity(tableName = "insight_statuses")
data class InsightStatusEntity(
    @PrimaryKey val id: String,
    val status: String,
    val updatedAt: Long,
) {
    fun toDomain() = InsightStatus(id, status, updatedAt)
    companion object {
        fun fromDomain(s: InsightStatus) = InsightStatusEntity(s.id, s.status, s.updatedAt)
    }
}

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val action: String,
    val detail: String,
) {
    fun toDomain() = AuditLogEntry(id, timestamp, action, detail)
    companion object {
        fun fromDomain(a: AuditLogEntry) = AuditLogEntity(a.id, a.timestamp, a.action, a.detail)
    }
}

@Entity(tableName = "market_overview_cache")
data class MarketOverviewEntity(
    @PrimaryKey val id: Int = 1,
    val fetchedAt: Long,
    val usdInr: Double,
    val gold24kPerGramPaise: Long,
    val silver999PerGramPaise: Long,
    val platinumPerGramPaise: Long,
    val nifty50: Double,
    val niftyChangePct: Double,
    val sensex: Double,
    val sensexChangePct: Double,
    val holdingQuotesJson: String,
    val errorNote: String,
) {
    fun toDomain() = CachedMarketOverview(fetchedAt, usdInr, gold24kPerGramPaise, silver999PerGramPaise, platinumPerGramPaise, nifty50, niftyChangePct, sensex, sensexChangePct, holdingQuotesJson, errorNote)
    companion object {
        fun fromDomain(c: CachedMarketOverview) = MarketOverviewEntity(1, c.fetchedAt, c.usdInr, c.gold24kPerGramPaise, c.silver999PerGramPaise, c.platinumPerGramPaise, c.nifty50, c.niftyChangePct, c.sensex, c.sensexChangePct, c.holdingQuotesJson, c.errorNote)
    }
}

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val darkMode: Boolean,
    val useSystemTheme: Boolean,
    val themePalette: String = "neobank",
    val language: String,
    val fontScale: Float = 1.0f,
    val hideAmounts: Boolean,
    val activeStrategyId: String,
    val planningIncomeOverridePaise: Long,
    val openingBalancePaise: Long,
    val syncOnOpen: Boolean,
    val appPinHash: String,
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int,
    val eveningReminderEnabled: Boolean,
    val eveningReminderTime: String,
    val selectedMemberId: String?,
    val showMarketsTab: Boolean = true,
    val lastSyncedMonthBanner: String,
    val hasSeededSampleData: Boolean,
    val onboardingCompleted: Boolean = true,
    val lastBackupAtMillis: Long = 0L,
    val backupFolderUri: String = "",
    val autoBackupEnabled: Boolean = false,
    val lastClosedMonth: String = "",
) {
    fun toDomain() = AppSettings(
        darkMode = darkMode,
        useSystemTheme = useSystemTheme,
        themePalette = themePalette,
        language = language,
        fontScale = fontScale,
        hideAmounts = hideAmounts,
        activeStrategyId = activeStrategyId,
        planningIncomeOverridePaise = planningIncomeOverridePaise,
        openingBalancePaise = openingBalancePaise,
        syncOnOpen = syncOnOpen,
        appPinHash = appPinHash,
        biometricEnabled = biometricEnabled,
        autoLockMinutes = autoLockMinutes,
        eveningReminderEnabled = eveningReminderEnabled,
        eveningReminderTime = eveningReminderTime,
        selectedMemberId = selectedMemberId,
        showMarketsTab = showMarketsTab,
        lastSyncedMonthBanner = lastSyncedMonthBanner,
        hasSeededSampleData = hasSeededSampleData,
        onboardingCompleted = onboardingCompleted,
        lastBackupAtMillis = lastBackupAtMillis,
        backupFolderUri = backupFolderUri,
        autoBackupEnabled = autoBackupEnabled,
        lastClosedMonth = lastClosedMonth,
    )
    companion object {
        fun fromDomain(s: AppSettings) = AppSettingsEntity(
            id = 1,
            darkMode = s.darkMode,
            useSystemTheme = s.useSystemTheme,
            themePalette = s.themePalette,
            language = s.language,
            fontScale = s.fontScale,
            hideAmounts = s.hideAmounts,
            activeStrategyId = s.activeStrategyId,
            planningIncomeOverridePaise = s.planningIncomeOverridePaise,
            openingBalancePaise = s.openingBalancePaise,
            syncOnOpen = s.syncOnOpen,
            appPinHash = s.appPinHash,
            biometricEnabled = s.biometricEnabled,
            autoLockMinutes = s.autoLockMinutes,
            eveningReminderEnabled = s.eveningReminderEnabled,
            eveningReminderTime = s.eveningReminderTime,
            selectedMemberId = s.selectedMemberId,
            showMarketsTab = s.showMarketsTab,
            lastSyncedMonthBanner = s.lastSyncedMonthBanner,
            hasSeededSampleData = s.hasSeededSampleData,
            onboardingCompleted = s.onboardingCompleted,
            lastBackupAtMillis = s.lastBackupAtMillis,
            backupFolderUri = s.backupFolderUri,
            autoBackupEnabled = s.autoBackupEnabled,
            lastClosedMonth = s.lastClosedMonth,
        )
    }
}

@Entity(tableName = "category_budgets")
data class CategoryBudgetEntity(
    @PrimaryKey val category: String,
    val monthlyLimitPaise: Long,
) {
    fun toDomain() = CategoryBudget(category, monthlyLimitPaise)
    companion object {
        fun fromDomain(b: CategoryBudget) = CategoryBudgetEntity(b.category, b.monthlyLimitPaise)
    }
}

@Entity(tableName = "net_worth_snapshots")
data class NetWorthSnapshotEntity(
    @PrimaryKey val yearMonth: String,
    val netWorthPaise: Long,
    val assetsPaise: Long,
    val debtPaise: Long,
) {
    fun toDomain() = NetWorthSnapshot(yearMonth, netWorthPaise, assetsPaise, debtPaise)
    companion object {
        fun fromDomain(n: NetWorthSnapshot) = NetWorthSnapshotEntity(n.yearMonth, n.netWorthPaise, n.assetsPaise, n.debtPaise)
    }
}

@Entity(tableName = "custom_categories")
data class CustomCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
) {
    fun toDomain() = CustomCategory(id, name, type)
    companion object {
        fun fromDomain(c: CustomCategory) = CustomCategoryEntity(c.id, c.name, c.type)
    }
}

@Entity(tableName = "split_groups")
data class SplitGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val participantsCsv: String,
    val createdAt: Long,
) {
    fun toDomain() = SplitGroup(id, name, kind, participantsCsv, createdAt)
    companion object {
        fun fromDomain(g: SplitGroup) = SplitGroupEntity(g.id, g.name, g.kind, g.participantsCsv, g.createdAt)
    }
}

@Entity(tableName = "split_expenses")
data class SplitExpenseEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val title: String,
    val amountPaise: Long,
    val paidBy: String,
    val splitMode: String,
    val splitsSpec: String,
    val participantsCsv: String,
    val category: String,
    val date: String,
    val isSettlement: Boolean,
    val createdAt: Long,
) {
    fun toDomain() = SplitExpense(id, groupId, title, amountPaise, paidBy, splitMode, splitsSpec, participantsCsv, category, date, isSettlement, createdAt)
    companion object {
        fun fromDomain(e: SplitExpense) = SplitExpenseEntity(e.id, e.groupId, e.title, e.amountPaise, e.paidBy, e.splitMode, e.splitsSpec, e.participantsCsv, e.category, e.date, e.isSettlement, e.createdAt)
    }
}


