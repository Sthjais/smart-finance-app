package com.example.data

import com.example.domain.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.io.File
import java.util.UUID

class FinanceRepository(private val dao: FinanceDao) {

    @Suppress("UNCHECKED_CAST")
    val householdStateFlow: Flow<HouseholdState> = combine(
        dao.observeMembers(),
        dao.observeTransactions(),
        dao.observeGoals(),
        dao.observeContributions(),
        dao.observeLoans(),
        dao.observeInvestments(),
        dao.observeBillDeadlines(),
        dao.observeRecurring(),
        dao.observeSavedCalculations(),
        dao.observeInsightStatuses(),
        dao.observeAuditLogs(),
        dao.observeMarketOverview(),
        dao.observeSettings(),
        dao.observeCategoryBudgets(),
        dao.observeNetWorthSnapshots(),
        dao.observeCustomCategories(),
        dao.observeSplitGroups(),
        dao.observeSplitExpenses(),
    ) { arr: Array<Any?> ->
        val members = (arr[0] as List<FamilyMemberEntity>).map { it.toDomain() }
        val txs = (arr[1] as List<TransactionEntity>).map { it.toDomain() }
        val goals = (arr[2] as List<SavingsGoalEntity>).map { it.toDomain() }
        val contribs = (arr[3] as List<GoalContributionEntity>).map { it.toDomain() }
        val loans = (arr[4] as List<LoanEntity>).map { it.toDomain() }
        val invs = (arr[5] as List<InvestmentEntity>).map { it.toDomain() }
        val bills = (arr[6] as List<BillDeadlineEntity>).map { it.toDomain() }
        val recs = (arr[7] as List<RecurringScheduleEntity>).map { it.toDomain() }
        val calcs = (arr[8] as List<SavedCalculationEntity>).map { it.toDomain() }
        val insights = (arr[9] as List<InsightStatusEntity>).map { it.toDomain() }
        val logs = (arr[10] as List<AuditLogEntity>).map { it.toDomain() }
        val market = (arr[11] as MarketOverviewEntity?)?.toDomain() ?: CachedMarketOverview()
        val settings = (arr[12] as AppSettingsEntity?)?.toDomain() ?: AppSettings()
        val budgets = (arr[13] as List<CategoryBudgetEntity>).map { it.toDomain() }
        val snapshots = (arr[14] as List<NetWorthSnapshotEntity>).map { it.toDomain() }
        val customCats = (arr[15] as List<CustomCategoryEntity>).map { it.toDomain() }
        val splitGroups = (arr[16] as List<SplitGroupEntity>).map { it.toDomain() }
        val splitExpenses = (arr[17] as List<SplitExpenseEntity>).map { it.toDomain() }
        HouseholdState(
            members = members,
            transactions = txs,
            goals = goals,
            contributions = contribs,
            loans = loans,
            investments = invs,
            billDeadlines = bills,
            recurringSchedules = recs,
            savedCalculations = calcs,
            insightStatuses = insights,
            auditLogs = logs,
            categoryBudgets = budgets,
            netWorthSnapshots = snapshots,
            customCategories = customCats,
            splitGroups = splitGroups,
            splitExpenses = splitExpenses,
            marketOverview = market,
            settings = settings,
        )
    }

    suspend fun isOnboardingNeeded(): Boolean {
        val current = dao.getSettingsOnce()
        return current == null || (!current.onboardingCompleted && !current.hasSeededSampleData)
    }

    suspend fun startBlankWorkspace(
        primaryName: String,
        monthlyIncomePaise: Long,
        openingBalancePaise: Long,
        language: String,
        themePalette: String,
        darkMode: Boolean,
    ) {
        dao.clearMembers()
        dao.clearTransactions()
        dao.clearGoals()
        dao.clearContributions()
        dao.clearLoans()
        dao.clearInvestments()
        dao.clearDeadlines()
        dao.clearRecurring()
        dao.clearCalculations()
        dao.clearInsights()
        dao.clearCategoryBudgets()
        dao.clearNetWorthSnapshots()
        dao.clearCustomCategories()
        dao.clearSplitGroups()
        dao.clearSplitExpenses()
        dao.clearAuditLogs()

        dao.upsertMember(
            FamilyMemberEntity(
                id = "m_primary",
                name = primaryName.trim().ifBlank { "Me" },
                role = "Primary",
                avatarColorHex = 0xFF2563EBL,
                monthlyIncomePaise = monthlyIncomePaise.coerceAtLeast(0L),
                pinHash = "",
            )
        )
        dao.upsertSettings(
            AppSettingsEntity.fromDomain(
                AppSettings(
                    darkMode = darkMode,
                    useSystemTheme = false,
                    themePalette = themePalette,
                    language = language,
                    openingBalancePaise = openingBalancePaise.coerceAtLeast(0L),
                    hasSeededSampleData = true,
                    onboardingCompleted = true,
                )
            )
        )
        log("Blank Setup", "Started fresh household ledger for ${primaryName.trim().ifBlank { "Me" }}")
    }

    suspend fun resetToSampleData() {
        val seed = SeedData.buildSharmaFamily()
        dao.clearMembers()
        dao.clearTransactions()
        dao.clearGoals()
        dao.clearContributions()
        dao.clearLoans()
        dao.clearInvestments()
        dao.clearDeadlines()
        dao.clearRecurring()
        dao.clearCalculations()
        dao.clearInsights()
        dao.clearCategoryBudgets()
        dao.clearNetWorthSnapshots()

        dao.upsertMembers(seed.members.map(FamilyMemberEntity::fromDomain))
        dao.upsertTransactions(seed.transactions.map(TransactionEntity::fromDomain))
        dao.upsertGoals(seed.goals.map(SavingsGoalEntity::fromDomain))
        dao.upsertContributions(seed.contributions.map(GoalContributionEntity::fromDomain))
        dao.upsertLoans(seed.loans.map(LoanEntity::fromDomain))
        dao.upsertInvestments(seed.investments.map(InvestmentEntity::fromDomain))
        dao.upsertBillDeadlines(seed.billDeadlines.map(BillDeadlineEntity::fromDomain))
        dao.upsertRecurring(seed.recurringSchedules.map(RecurringScheduleEntity::fromDomain))
        dao.upsertCategoryBudgets(seed.categoryBudgets.map(CategoryBudgetEntity::fromDomain))
        dao.upsertNetWorthSnapshots(seed.netWorthSnapshots.map(NetWorthSnapshotEntity::fromDomain))
        dao.upsertMarketOverview(MarketOverviewEntity.fromDomain(seed.marketOverview))
        dao.upsertSettings(
            AppSettingsEntity.fromDomain(
                seed.settings.copy(hasSeededSampleData = true, onboardingCompleted = true)
            )
        )
        log("Sample Data Loaded", "Initialized Sharma Family offline household ledger")
    }

    suspend fun freshStartWipeAllData(keepSettings: AppSettings) {
        dao.clearMembers()
        dao.clearTransactions()
        dao.clearGoals()
        dao.clearContributions()
        dao.clearLoans()
        dao.clearInvestments()
        dao.clearDeadlines()
        dao.clearRecurring()
        dao.clearCalculations()
        dao.clearInsights()
        dao.clearCategoryBudgets()
        dao.clearNetWorthSnapshots()
        dao.clearCustomCategories()
        dao.clearSplitGroups()
        dao.clearSplitExpenses()
        dao.clearAuditLogs()

        // Seed a single empty primary profile so the user can add entries immediately
        dao.upsertMember(
            FamilyMemberEntity(
                id = "m_primary",
                name = "Me",
                role = "Primary",
                avatarColorHex = 0xFF2563EBL,
                monthlyIncomePaise = 0L,
                pinHash = "",
            )
        )
        dao.upsertSettings(
            AppSettingsEntity.fromDomain(
                keepSettings.copy(
                    openingBalancePaise = 0L,
                    planningIncomeOverridePaise = 0L,
                    selectedMemberId = null,
                    lastSyncedMonthBanner = "",
                    hasSeededSampleData = true,
                    onboardingCompleted = true,
                    lastClosedMonth = "",
                )
            )
        )
        log("Fresh Start", "All financial records cleared for a clean start")
    }

    suspend fun replaceState(state: HouseholdState) {
        dao.clearMembers()
        dao.clearTransactions()
        dao.clearGoals()
        dao.clearContributions()
        dao.clearLoans()
        dao.clearInvestments()
        dao.clearDeadlines()
        dao.clearCategoryBudgets()
        dao.clearRecurring()
        dao.clearNetWorthSnapshots()
        dao.clearCalculations()
        dao.clearInsights()
        dao.clearCustomCategories()
        dao.clearSplitGroups()
        dao.clearSplitExpenses()

        dao.upsertMembers(state.members.map(FamilyMemberEntity::fromDomain))
        dao.upsertTransactions(state.transactions.map(TransactionEntity::fromDomain))
        dao.upsertGoals(state.goals.map(SavingsGoalEntity::fromDomain))
        dao.upsertContributions(state.contributions.map(GoalContributionEntity::fromDomain))
        dao.upsertLoans(state.loans.map(LoanEntity::fromDomain))
        dao.upsertInvestments(state.investments.map(InvestmentEntity::fromDomain))
        dao.upsertBillDeadlines(state.billDeadlines.map(BillDeadlineEntity::fromDomain))
        dao.upsertCategoryBudgets(state.categoryBudgets.map(CategoryBudgetEntity::fromDomain))
        dao.upsertRecurring(state.recurringSchedules.map(RecurringScheduleEntity::fromDomain))
        dao.upsertNetWorthSnapshots(state.netWorthSnapshots.map(NetWorthSnapshotEntity::fromDomain))
        dao.upsertCalculations(state.savedCalculations.map(SavedCalculationEntity::fromDomain))
        dao.upsertInsightStatuses(state.insightStatuses.map(InsightStatusEntity::fromDomain))
        dao.upsertCustomCategories(state.customCategories.map(CustomCategoryEntity::fromDomain))
        dao.upsertSplitGroups(state.splitGroups.map(SplitGroupEntity::fromDomain))
        dao.upsertSplitExpenses(state.splitExpenses.map(SplitExpenseEntity::fromDomain))
        dao.upsertSettings(AppSettingsEntity.fromDomain(state.settings))
    }

    suspend fun upsertMember(m: FamilyMember) {
        dao.upsertMember(FamilyMemberEntity.fromDomain(m))
        log("Member Saved", "${m.name} (${m.role})")
    }

    suspend fun deleteMember(id: String) {
        dao.deleteMember(id)
        log("Member Removed", id)
    }

    suspend fun upsertTransaction(t: TxRecord) {
        dao.upsertTransaction(TransactionEntity.fromDomain(t))
        log("Transaction Saved", "${t.type} ${Money.formatINR(t.amountPaise)} — ${t.description.ifBlank { t.category }}")
    }

    suspend fun upsertTransactions(list: List<TxRecord>, source: String) {
        dao.upsertTransactions(list.map(TransactionEntity::fromDomain))
        log("Bulk Import ($source)", "Imported ${list.size} transactions")
    }

    suspend fun deleteTransaction(id: String) {
        dao.deleteTransaction(id)
        log("Transaction Deleted", id)
    }

    suspend fun upsertGoal(g: SavingsGoal) {
        dao.upsertGoal(SavingsGoalEntity.fromDomain(g))
        log("Goal Saved", g.name)
    }

    suspend fun deleteGoal(id: String) {
        dao.deleteContributionsForGoal(id)
        dao.deleteGoal(id)
        log("Goal Deleted", id)
    }

    suspend fun addGoalContribution(c: GoalContribution) {
        dao.upsertContribution(GoalContributionEntity.fromDomain(c))
        log("Goal Contribution", Money.formatINR(c.amountPaise))
    }

    suspend fun upsertLoan(l: LoanRecord) {
        dao.upsertLoan(LoanEntity.fromDomain(l))
        log("Loan Saved", l.name)
    }

    suspend fun deleteLoan(id: String) {
        dao.deleteLoan(id)
        log("Loan Removed", id)
    }

    suspend fun upsertInvestment(i: InvestmentRecord) {
        dao.upsertInvestment(InvestmentEntity.fromDomain(i))
        log("Investment Saved", i.name)
    }

    suspend fun upsertInvestments(list: List<InvestmentRecord>) {
        dao.upsertInvestments(list.map(InvestmentEntity::fromDomain))
    }

    suspend fun deleteInvestment(id: String) {
        dao.deleteInvestment(id)
        log("Investment Removed", id)
    }

    suspend fun upsertBillDeadline(b: BillDeadline) {
        dao.upsertBillDeadline(BillDeadlineEntity.fromDomain(b))
    }

    suspend fun deleteBillDeadline(id: String) {
        dao.deleteBillDeadline(id)
    }

    suspend fun updateRecurring(r: RecurringSchedule) {
        dao.upsertSingleRecurring(RecurringScheduleEntity.fromDomain(r))
    }

    suspend fun saveCalculation(calc: SavedCalculation) {
        dao.upsertCalculation(SavedCalculationEntity.fromDomain(calc))
    }

    suspend fun deleteCalculation(id: String) {
        dao.deleteCalculation(id)
    }

    suspend fun setInsightStatus(id: String, status: String) {
        dao.upsertInsightStatus(InsightStatusEntity(id, status, System.currentTimeMillis()))
    }

    suspend fun saveMarketOverview(overview: CachedMarketOverview) {
        dao.upsertMarketOverview(MarketOverviewEntity.fromDomain(overview))
    }

    suspend fun updateSettings(settings: AppSettings) {
        dao.upsertSettings(AppSettingsEntity.fromDomain(settings))
    }

    suspend fun log(action: String, detail: String) {
        dao.insertAuditLog(AuditLogEntity(UUID.randomUUID().toString(), System.currentTimeMillis(), action, detail))
    }

    suspend fun upsertCategoryBudget(budget: CategoryBudget) {
        dao.upsertCategoryBudget(CategoryBudgetEntity.fromDomain(budget))
    }

    suspend fun deleteCategoryBudget(category: String) {
        dao.deleteCategoryBudget(category)
    }

    suspend fun upsertNetWorthSnapshot(snapshot: NetWorthSnapshot) {
        dao.upsertNetWorthSnapshot(NetWorthSnapshotEntity.fromDomain(snapshot))
    }

    suspend fun upsertCustomCategory(cat: CustomCategory) {
        dao.upsertCustomCategory(CustomCategoryEntity.fromDomain(cat))
        log("Custom Category", "${cat.name} (${cat.type})")
    }

    suspend fun deleteCustomCategory(id: String) {
        dao.deleteCustomCategory(id)
    }

    suspend fun upsertSplitGroup(group: SplitGroup) {
        dao.upsertSplitGroup(SplitGroupEntity.fromDomain(group))
        log("Split Group Saved", group.name)
    }

    suspend fun deleteSplitGroup(id: String) {
        dao.deleteSplitExpensesForGroup(id)
        dao.deleteSplitGroup(id)
        log("Split Group Deleted", id)
    }

    suspend fun upsertSplitExpense(exp: SplitExpense) {
        dao.upsertSplitExpense(SplitExpenseEntity.fromDomain(exp))
        log("Split Entry", "${exp.title} ${Money.formatINR(exp.amountPaise)}")
    }

    suspend fun deleteSplitExpense(id: String) {
        dao.deleteSplitExpense(id)
    }

    fun getDatabaseSizeBytes(dbFile: File): Long = if (dbFile.exists()) dbFile.length() else 0L
}

