package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    // Members
    @Query("SELECT * FROM family_members ORDER BY id ASC")
    fun observeMembers(): Flow<List<FamilyMemberEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(item: FamilyMemberEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembers(items: List<FamilyMemberEntity>)
    @Query("DELETE FROM family_members WHERE id = :id")
    suspend fun deleteMember(id: String)

    // Transactions
    @Query("SELECT * FROM transactions ORDER BY date DESC, updatedAt DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(item: TransactionEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(items: List<TransactionEntity>)
    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: String)
    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    // Goals & Contributions
    @Query("SELECT * FROM savings_goals ORDER BY targetDate ASC")
    fun observeGoals(): Flow<List<SavingsGoalEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(item: SavingsGoalEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(items: List<SavingsGoalEntity>)
    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteGoal(id: String)
    @Query("DELETE FROM goal_contributions WHERE goalId = :goalId")
    suspend fun deleteContributionsForGoal(goalId: String)

    @Query("SELECT * FROM goal_contributions ORDER BY date DESC")
    fun observeContributions(): Flow<List<GoalContributionEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContribution(item: GoalContributionEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContributions(items: List<GoalContributionEntity>)

    // Loans
    @Query("SELECT * FROM loans ORDER BY remainingPaise DESC")
    fun observeLoans(): Flow<List<LoanEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoan(item: LoanEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoans(items: List<LoanEntity>)
    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoan(id: String)

    // Investments
    @Query("SELECT * FROM investments ORDER BY currentValuePaise DESC")
    fun observeInvestments(): Flow<List<InvestmentEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvestment(item: InvestmentEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvestments(items: List<InvestmentEntity>)
    @Query("DELETE FROM investments WHERE id = :id")
    suspend fun deleteInvestment(id: String)

    // Bill Deadlines
    @Query("SELECT * FROM bill_deadlines ORDER BY isPaid ASC, dueDate ASC")
    fun observeBillDeadlines(): Flow<List<BillDeadlineEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBillDeadline(item: BillDeadlineEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBillDeadlines(items: List<BillDeadlineEntity>)
    @Query("DELETE FROM bill_deadlines WHERE id = :id")
    suspend fun deleteBillDeadline(id: String)

    // Recurring Schedules
    @Query("SELECT * FROM recurring_schedules ORDER BY dayOfMonth ASC")
    fun observeRecurring(): Flow<List<RecurringScheduleEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurring(items: List<RecurringScheduleEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSingleRecurring(item: RecurringScheduleEntity)
    @Query("DELETE FROM recurring_schedules WHERE id = :id")
    suspend fun deleteRecurring(id: String)

    // Saved Calculations
    @Query("SELECT * FROM saved_calculations ORDER BY createdAt DESC")
    fun observeSavedCalculations(): Flow<List<SavedCalculationEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalculation(item: SavedCalculationEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalculations(items: List<SavedCalculationEntity>)
    @Query("DELETE FROM saved_calculations WHERE id = :id")
    suspend fun deleteCalculation(id: String)

    // Insight Statuses
    @Query("SELECT * FROM insight_statuses")
    fun observeInsightStatuses(): Flow<List<InsightStatusEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInsightStatus(item: InsightStatusEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInsightStatuses(items: List<InsightStatusEntity>)

    // Audit Logs
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(item: AuditLogEntity)

    // Market Cache
    @Query("SELECT * FROM market_overview_cache WHERE id = 1")
    fun observeMarketOverview(): Flow<MarketOverviewEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMarketOverview(item: MarketOverviewEntity)

    // Settings
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>
    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(item: AppSettingsEntity)

    // Category Budgets
    @Query("SELECT * FROM category_budgets ORDER BY category ASC")
    fun observeCategoryBudgets(): Flow<List<CategoryBudgetEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategoryBudget(item: CategoryBudgetEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategoryBudgets(items: List<CategoryBudgetEntity>)
    @Query("DELETE FROM category_budgets WHERE category = :category")
    suspend fun deleteCategoryBudget(category: String)

    // Net Worth Snapshots
    @Query("SELECT * FROM net_worth_snapshots ORDER BY yearMonth ASC")
    fun observeNetWorthSnapshots(): Flow<List<NetWorthSnapshotEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNetWorthSnapshot(item: NetWorthSnapshotEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNetWorthSnapshots(items: List<NetWorthSnapshotEntity>)

    // Custom Categories
    @Query("SELECT * FROM custom_categories ORDER BY name ASC")
    fun observeCustomCategories(): Flow<List<CustomCategoryEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomCategory(item: CustomCategoryEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomCategories(items: List<CustomCategoryEntity>)
    @Query("DELETE FROM custom_categories WHERE id = :id")
    suspend fun deleteCustomCategory(id: String)

    // Split Groups & Expenses
    @Query("SELECT * FROM split_groups ORDER BY createdAt DESC")
    fun observeSplitGroups(): Flow<List<SplitGroupEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSplitGroup(item: SplitGroupEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSplitGroups(items: List<SplitGroupEntity>)
    @Query("DELETE FROM split_groups WHERE id = :id")
    suspend fun deleteSplitGroup(id: String)
    @Query("SELECT * FROM split_expenses ORDER BY date DESC, createdAt DESC")
    fun observeSplitExpenses(): Flow<List<SplitExpenseEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSplitExpense(item: SplitExpenseEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSplitExpenses(items: List<SplitExpenseEntity>)
    @Query("DELETE FROM split_expenses WHERE id = :id")
    suspend fun deleteSplitExpense(id: String)
    @Query("DELETE FROM split_expenses WHERE groupId = :groupId")
    suspend fun deleteSplitExpensesForGroup(groupId: String)

    // Wipe for reset/restore
    @Query("DELETE FROM family_members") suspend fun clearMembers()
    @Query("DELETE FROM savings_goals") suspend fun clearGoals()
    @Query("DELETE FROM goal_contributions") suspend fun clearContributions()
    @Query("DELETE FROM loans") suspend fun clearLoans()
    @Query("DELETE FROM investments") suspend fun clearInvestments()
    @Query("DELETE FROM bill_deadlines") suspend fun clearDeadlines()
    @Query("DELETE FROM recurring_schedules") suspend fun clearRecurring()
    @Query("DELETE FROM saved_calculations") suspend fun clearCalculations()
    @Query("DELETE FROM insight_statuses") suspend fun clearInsights()
    @Query("DELETE FROM category_budgets") suspend fun clearCategoryBudgets()
    @Query("DELETE FROM net_worth_snapshots") suspend fun clearNetWorthSnapshots()
    @Query("DELETE FROM custom_categories") suspend fun clearCustomCategories()
    @Query("DELETE FROM split_groups") suspend fun clearSplitGroups()
    @Query("DELETE FROM split_expenses") suspend fun clearSplitExpenses()
    @Query("DELETE FROM audit_logs") suspend fun clearAuditLogs()
}

@Database(
    entities = [
        FamilyMemberEntity::class,
        TransactionEntity::class,
        SavingsGoalEntity::class,
        GoalContributionEntity::class,
        LoanEntity::class,
        InvestmentEntity::class,
        BillDeadlineEntity::class,
        RecurringScheduleEntity::class,
        SavedCalculationEntity::class,
        InsightStatusEntity::class,
        AuditLogEntity::class,
        MarketOverviewEntity::class,
        AppSettingsEntity::class,
        CategoryBudgetEntity::class,
        NetWorthSnapshotEntity::class,
        CustomCategoryEntity::class,
        SplitGroupEntity::class,
        SplitExpenseEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN biometricEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS `category_budgets` (`category` TEXT NOT NULL, `monthlyLimitPaise` INTEGER NOT NULL, PRIMARY KEY(`category`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `net_worth_snapshots` (`yearMonth` TEXT NOT NULL, `netWorthPaise` INTEGER NOT NULL, `assetsPaise` INTEGER NOT NULL, `debtPaise` INTEGER NOT NULL, PRIMARY KEY(`yearMonth`))")
            }
        }

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN themePalette TEXT NOT NULL DEFAULT 'neobank'")
            }
        }

        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN fontScale REAL NOT NULL DEFAULT 1.0")
                db.execSQL("CREATE TABLE IF NOT EXISTS `custom_categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `split_groups` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `participantsCsv` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `split_expenses` (`id` TEXT NOT NULL, `groupId` TEXT NOT NULL, `title` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `paidBy` TEXT NOT NULL, `splitMode` TEXT NOT NULL, `splitsSpec` TEXT NOT NULL, `participantsCsv` TEXT NOT NULL, `category` TEXT NOT NULL, `date` TEXT NOT NULL, `isSettlement` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            }
        }

        private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN showMarketsTab INTEGER NOT NULL DEFAULT 1")
            }
        }

        internal val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN onboardingCompleted INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN lastBackupAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN backupFolderUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN autoBackupEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN lastClosedMonth TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "smart_family_finance.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build().also { INSTANCE = it }
            }
        }
    }
}

