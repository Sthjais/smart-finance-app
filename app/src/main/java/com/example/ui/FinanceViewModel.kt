package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.FinanceRepository
import com.example.domain.*
import com.example.service.*
import com.example.widget.SafeSpendWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToLong

enum class MainTab(val route: String) {
    HOME("home"),
    TRANSACTIONS("transactions"),
    BUDGET("budget"),
    SAVINGS("savings"),
    MARKETS("markets"),
    MORE("more"),
}

enum class MoreScreen(val route: String) {
    HUB("more_hub"),
    FAMILY("family"),
    DEBT("debt"),
    INVESTMENTS("investments"),
    MARKETS("markets"),
    CALENDAR("calendar"),
    TAX_TRACKER("tax_tracker"),
    CALCULATORS("calculators"),
    FREEDOM("freedom"),
    INSIGHTS("insights"),
    REPORTS_EXPORT("reports_export"),
    BILL_SPLIT("bill_split"),
    USER_GUIDE("user_guide"),
    SETTINGS("settings"),
    ABOUT_APP("about_app"),
}

data class UiBanner(val message: String, val isError: Boolean = false)

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    val repo = FinanceRepository(db.financeDao())

    val state: StateFlow<HouseholdState> = repo.householdStateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HouseholdState())

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _moreScreen = MutableStateFlow(MoreScreen.HUB)
    val moreScreen: StateFlow<MoreScreen> = _moreScreen.asStateFlow()

    private val _activeMonth = MutableStateFlow(YearMonth.now().toString())
    val activeMonth: StateFlow<String> = _activeMonth.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _pendingMemberUnlock = MutableStateFlow<FamilyMember?>(null)
    val pendingMemberUnlock: StateFlow<FamilyMember?> = _pendingMemberUnlock.asStateFlow()

    private val _unlockedMemberIds = MutableStateFlow<Set<String>>(emptySet())
    val unlockedMemberIds: StateFlow<Set<String>> = _unlockedMemberIds.asStateFlow()

    private val _isSyncingMarkets = MutableStateFlow(false)
    val isSyncingMarkets: StateFlow<Boolean> = _isSyncingMarkets.asStateFlow()

    private val _banner = MutableStateFlow<UiBanner?>(null)
    val banner: StateFlow<UiBanner?> = _banner.asStateFlow()

    private val _pendingCategoryFilter = MutableStateFlow<String?>(null)
    val pendingCategoryFilter: StateFlow<String?> = _pendingCategoryFilter.asStateFlow()

    private val _needsOnboarding = MutableStateFlow<Boolean?>(null)
    val needsOnboarding: StateFlow<Boolean?> = _needsOnboarding.asStateFlow()

    data class PendingRestore(
        val preview: BackupRestorePreview,
        val targetState: HouseholdState,
        val extras: BackupExtras,
    )

    private val _pendingRestore = MutableStateFlow<PendingRestore?>(null)
    val pendingRestore: StateFlow<PendingRestore?> = _pendingRestore.asStateFlow()

    private var hasAttemptedOpenSync = false
    private var hasAttemptedAutoBackup = false
    private var hasCheckedInitialLock = false
    private var backgroundedAtMillis = 0L
    private var lastWidgetKey = ""

    init {
        viewModelScope.launch {
            _needsOnboarding.value = repo.isOnboardingNeeded()
        }
        viewModelScope.launch {
            state.filter { it.settings.onboardingCompleted || it.settings.hasSeededSampleData }.collect { s ->
                if (_needsOnboarding.value == true) {
                    _needsOnboarding.value = false
                }
                if (!hasCheckedInitialLock) {
                    hasCheckedInitialLock = true
                    if (s.settings.appPinHash.isNotBlank()) {
                        _isLocked.value = true
                    }
                    if (!hasAttemptedOpenSync && s.settings.syncOnOpen && MarketDataClient.isOnline(getApplication())) {
                        hasAttemptedOpenSync = true
                        refreshMarketsNow(silentOffline = true)
                    }
                    if (!hasAttemptedAutoBackup && SafAutoBackup.shouldRunWeeklyBackup(s.settings)) {
                        hasAttemptedAutoBackup = true
                        runAutoBackupNow(getApplication(), silent = true)
                    }
                    com.example.service.MorningAlertScheduler.syncSchedule(getApplication())
                    com.example.service.EveningReminderScheduler.syncSchedule(
                        getApplication(),
                        s.settings.eveningReminderEnabled,
                        s.settings.eveningReminderTime,
                    )
                }
                pushWidgetUpdate(s)
            }
        }
    }

    fun completeBlankOnboarding(
        name: String,
        monthlyIncomePaise: Long,
        openingBalancePaise: Long,
        language: String,
        themePalette: String,
        darkMode: Boolean,
    ) = viewModelScope.launch {
        repo.startBlankWorkspace(name, monthlyIncomePaise, openingBalancePaise, language, themePalette, darkMode)
        _needsOnboarding.value = false
        showMessage("Welcome! Your clean ledger is ready.")
    }

    fun completeSampleOnboarding() = viewModelScope.launch {
        repo.resetToSampleData()
        _needsOnboarding.value = false
        showMessage("Sample data loaded — explore freely!")
    }

    fun restoreFromOnboarding(context: Context, uri: Uri, passphrase: String?) = viewModelScope.launch {
        val res = withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read backup file")
                val plain = if (!passphrase.isNullOrBlank()) CryptoBackup.decryptJson(raw, passphrase) else raw
                val restoredState = SyncEngine.parseStateFromJson(plain, state.value.settings)
                val extras = SyncEngine.parseBackupExtras(plain)
                restoredState to extras
            }
        }
        res.onSuccess { (restored, extras) ->
            repo.replaceState(restored)
            extras.autoTagRules?.let { AutoTagRulePrefs.saveRules(context, it) }
            extras.smartDefaultsJson?.let { SmartDefaultsPrefs.importFromJson(context, it) }
            extras.rolloverCategoriesJson?.let { BudgetRolloverPrefs.importFromJson(context, it) }
            extras.splitUpiJson?.let { SplitUpiPrefs.importFromJson(context, it) }
            extras.alertScheduleJson?.let {
                AlertSchedulePrefs.importFromJson(context, it)
                com.example.service.MorningAlertScheduler.syncSchedule(context)
            }
            com.example.service.EveningReminderScheduler.syncSchedule(
                context,
                restored.settings.eveningReminderEnabled,
                restored.settings.eveningReminderTime,
            )
            repo.log("Onboarding Restore", "Restored ${restored.transactions.size} transactions & settings")
            _needsOnboarding.value = false
            showMessage("Restored ${restored.transactions.size} entries, rules and settings!")
        }.onFailure {
            showMessage(
                if (!passphrase.isNullOrBlank()) "Wrong passphrase or invalid encrypted backup"
                else "Invalid backup JSON file",
                isError = true,
            )
        }
    }

    private fun pushWidgetUpdate(s: HouseholdState) {
        val ym = YearMonth.now().toString()
        val expected = s.members.sumOf { it.monthlyIncomePaise }
        val cf = AccountingEngine.calculateMonthlyCashFlow(
            s.transactions, ym, s.settings.openingBalancePaise, s.settings.planningIncomeOverridePaise, expected
        )
        val nw = AccountingEngine.calculateNetWorth(s)
        val incBase = maxOf(cf.incomePaise, s.settings.planningIncomeOverridePaise, expected)
        val rest = incBase - cf.expensePaise - cf.savingsPaise - cf.debtPaymentPaise
        val todayStr = LocalDate.now().toString()
        val todaySpent = s.transactions
            .filter { it.type == TxType.EXPENSE.key && it.date == todayStr }
            .sumOf { it.amountPaise }
        val key = "${cf.safeToSpendPerDayPaise}|$rest|${nw.totalSavingsPaise}|$todaySpent|${s.settings.hideAmounts}"
        if (key != lastWidgetKey) {
            lastWidgetKey = key
            SafeSpendWidgetProvider.updateCacheAndWidgets(
                context = getApplication(),
                safePerDayPaise = cf.safeToSpendPerDayPaise,
                restIncomePaise = rest,
                totalSavedPaise = nw.totalSavingsPaise,
                hideAmounts = s.settings.hideAmounts,
                todaySpentPaise = todaySpent,
            )
            // Keep current-month Net Worth snapshot fresh
            viewModelScope.launch {
                val assets = nw.liquidCashPaise + nw.totalSavingsPaise + nw.totalInvestmentsValuePaise
                repo.upsertNetWorthSnapshot(NetWorthSnapshot(ym, nw.netWorthPaise, assets, nw.totalDebtPaise))
            }
        }
    }

    fun onAppBackgrounded() {
        backgroundedAtMillis = System.currentTimeMillis()
    }

    fun onAppResumed() {
        val s = state.value.settings
        if (s.appPinHash.isNotBlank() && s.autoLockMinutes > 0 && backgroundedAtMillis > 0L) {
            val elapsedMs = System.currentTimeMillis() - backgroundedAtMillis
            if (elapsedMs >= s.autoLockMinutes * 60_000L) {
                _isLocked.value = true
                _unlockedMemberIds.value = emptySet()
            }
        }
        if (ReminderHelper.shouldShowEveningPrompt(s.eveningReminderEnabled, s.eveningReminderTime)) {
            ReminderHelper.postReminderNotification(getApplication(), isHindi = s.language == "hi")
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val ok = Money.verifyPin(pin, state.value.settings.appPinHash)
        if (ok) _isLocked.value = false
        return ok
    }

    fun unlockWithBiometric() {
        _isLocked.value = false
    }

    fun lockNow() {
        if (state.value.settings.appPinHash.isNotBlank()) {
            _isLocked.value = true
            _unlockedMemberIds.value = emptySet()
        }
    }

    fun dismissMemberPinDialog() {
        _pendingMemberUnlock.value = null
    }

    fun confirmMemberPin(pin: String): Boolean {
        val target = _pendingMemberUnlock.value ?: return false
        val ok = Money.verifyPin(pin, target.pinHash)
        if (ok) {
            _unlockedMemberIds.value = _unlockedMemberIds.value + target.id
            _pendingMemberUnlock.value = null
            val s = state.value.settings
            viewModelScope.launch { repo.updateSettings(s.copy(selectedMemberId = target.id)) }
        }
        return ok
    }

    fun lockMemberBack(memberId: String) {
        _unlockedMemberIds.value = _unlockedMemberIds.value - memberId
        if (state.value.settings.selectedMemberId == memberId) {
            val s = state.value.settings
            viewModelScope.launch { repo.updateSettings(s.copy(selectedMemberId = null)) }
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        if (tab != MainTab.MORE) _moreScreen.value = MoreScreen.HUB
    }

    fun openMoreScreen(screen: MoreScreen) {
        _selectedTab.value = MainTab.MORE
        _moreScreen.value = screen
    }

    fun backFromMoreScreen() {
        _moreScreen.value = if (_moreScreen.value == MoreScreen.ABOUT_APP) MoreScreen.SETTINGS else MoreScreen.HUB
    }

    fun openLedgerWithCategory(category: String) {
        _pendingCategoryFilter.value = category
        _selectedTab.value = MainTab.TRANSACTIONS
    }

    fun consumePendingCategoryFilter() {
        _pendingCategoryFilter.value = null
    }

    fun shiftMonth(delta: Long) {
        val cur = runCatching { YearMonth.parse(_activeMonth.value) }.getOrElse { YearMonth.now() }
        _activeMonth.value = cur.plusMonths(delta).toString()
    }

    fun setActiveMonth(yearMonth: String) {
        if (runCatching { YearMonth.parse(yearMonth) }.isSuccess) {
            _activeMonth.value = yearMonth
        }
    }

    fun clearBanner() {
        _banner.value = null
    }

    private fun showMessage(msg: String, isError: Boolean = false) {
        _banner.value = UiBanner(msg, isError)
    }

    // Settings
    fun toggleHideAmounts() {
        val s = state.value.settings
        viewModelScope.launch { repo.updateSettings(s.copy(hideAmounts = !s.hideAmounts)) }
    }

    fun toggleDarkMode(dark: Boolean) {
        val s = state.value.settings
        viewModelScope.launch { repo.updateSettings(s.copy(darkMode = dark, useSystemTheme = false)) }
    }

    fun setLanguage(lang: String) {
        val s = state.value.settings
        viewModelScope.launch { repo.updateSettings(s.copy(language = lang)) }
    }

    fun selectMemberFilter(memberId: String?) {
        if (memberId != null) {
            val member = state.value.members.firstOrNull { it.id == memberId }
            if (member != null && member.pinHash.isNotBlank() && member.id !in _unlockedMemberIds.value) {
                _pendingMemberUnlock.value = member
                return
            }
        }
        val s = state.value.settings
        viewModelScope.launch { repo.updateSettings(s.copy(selectedMemberId = memberId)) }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val s = state.value.settings
        val updated = transform(s)
        viewModelScope.launch { repo.updateSettings(updated) }
        if (updated.eveningReminderEnabled != s.eveningReminderEnabled ||
            updated.eveningReminderTime != s.eveningReminderTime
        ) {
            com.example.service.EveningReminderScheduler.syncSchedule(
                getApplication(),
                updated.eveningReminderEnabled,
                updated.eveningReminderTime,
            )
        }
    }

    // Transactions
    fun saveTransaction(tx: TxRecord) = viewModelScope.launch {
        repo.upsertTransaction(tx)
        showMessage("Saved ${tx.category}: ${Money.formatINR(tx.amountPaise, state.value.settings.hideAmounts)}")
        checkBudgetAlertAfterSave(tx)
    }

    fun saveImportedTransactions(rows: List<ParsedImportRow>, memberId: String, source: String) = viewModelScope.launch {
        val records = rows.filter { it.selected }.map { it.toTxRecord(memberId) }
        if (records.isEmpty()) return@launch
        repo.upsertTransactions(records, source)
        showMessage("Imported ${records.size} entries from $source")
    }

    fun deleteTransaction(id: String) = viewModelScope.launch {
        repo.deleteTransaction(id)
    }

    fun restoreTransaction(tx: TxRecord) = viewModelScope.launch {
        repo.upsertTransaction(tx.copy(updatedAt = System.currentTimeMillis()))
        showMessage("Restored: ${tx.description.ifBlank { tx.category }}")
    }

    fun deleteTransactionsBulk(ids: Set<String>) = viewModelScope.launch {
        ids.forEach { repo.deleteTransaction(it) }
    }

    fun restoreTransactionsBulk(txs: List<TxRecord>) = viewModelScope.launch {
        if (txs.isEmpty()) return@launch
        val now = System.currentTimeMillis()
        repo.upsertTransactions(txs.map { it.copy(updatedAt = now) }, "Undo Delete")
        showMessage("Restored ${txs.size} entries")
    }

    fun updateTransactionsBulkCategory(ids: Set<String>, category: String) = viewModelScope.launch {
        val trimmed = category.trim()
        if (ids.isEmpty() || trimmed.isBlank()) return@launch
        val now = System.currentTimeMillis()
        val updated = state.value.transactions
            .filter { it.id in ids }
            .map { it.copy(category = trimmed, updatedAt = now) }
        if (updated.isNotEmpty()) {
            repo.upsertTransactions(updated, "Bulk Category")
            showMessage("Updated ${updated.size} entries → $trimmed")
        }
    }

    fun addTagToTransactionsBulk(ids: Set<String>, rawTag: String) = viewModelScope.launch {
        val clean = rawTag.trim().removePrefix("#").trim()
        if (ids.isEmpty() || clean.isBlank()) return@launch
        val now = System.currentTimeMillis()
        val updated = state.value.transactions
            .filter { it.id in ids }
            .map { tx ->
                val list = tx.tags.split(",")
                    .map { it.trim().removePrefix("#") }
                    .filter { it.isNotBlank() }
                    .toMutableList()
                if (list.none { it.equals(clean, ignoreCase = true) }) {
                    list.add(clean)
                }
                tx.copy(tags = list.joinToString(", "), updatedAt = now)
            }
        if (updated.isNotEmpty()) {
            repo.upsertTransactions(updated, "Bulk Tag")
            showMessage("Added #$clean to ${updated.size} entries")
        }
    }

    fun repeatTransactionToday(tx: TxRecord) = viewModelScope.launch {
        val copy = tx.copy(
            id = UUID.randomUUID().toString(),
            date = LocalDate.now().toString(),
            updatedAt = System.currentTimeMillis(),
        )
        repo.upsertTransaction(copy)
        showMessage("Added ${copy.description.ifBlank { copy.category }}: ${Money.formatINR(copy.amountPaise, state.value.settings.hideAmounts)}")
        checkBudgetAlertAfterSave(copy)
    }

    private fun checkBudgetAlertAfterSave(tx: TxRecord) {
        if (tx.type != TxType.EXPENSE.key || tx.date.length < 7) return
        val ym = tx.date.take(7)
        val s = state.value
        val budget = s.categoryBudgets.firstOrNull { it.category.equals(tx.category, ignoreCase = true) } ?: return
        if (budget.monthlyLimitPaise <= 0L) return
        val rolloverCats = BudgetRolloverPrefs.getEnabledCategories(getApplication())
        val prevSpent = if (budget.category in rolloverCats) {
            val prevYm = runCatching { YearMonth.parse(ym).minusMonths(1).toString() }.getOrNull()
            if (prevYm != null) {
                s.transactions
                    .filter { it.date.startsWith(prevYm) && it.type == TxType.EXPENSE.key && it.category.equals(tx.category, ignoreCase = true) }
                    .sumOf { it.amountPaise }
            } else 0L
        } else 0L
        val rolloverBonus = if (budget.category in rolloverCats) (budget.monthlyLimitPaise - prevSpent).coerceAtLeast(0L) else 0L
        val effectiveLimit = budget.monthlyLimitPaise + rolloverBonus
        val currentSpent = s.transactions
            .filter { it.date.startsWith(ym) && it.type == TxType.EXPENSE.key && it.category.equals(tx.category, ignoreCase = true) }
            .sumOf { it.amountPaise }
        val totalWithNew = if (s.transactions.any { it.id == tx.id }) currentSpent else currentSpent + tx.amountPaise
        val pct = ((totalWithNew.toDouble() / effectiveLimit.toDouble()) * 100.0).toInt()
        val isOver = totalWithNew > effectiveLimit
        if (pct >= 80 || isOver) {
            ReminderHelper.postBudgetAlertIfNeeded(
                context = getApplication(),
                category = tx.category,
                yearMonth = ym,
                pctUsed = pct,
                isOverBudget = isOver,
                isHindi = s.settings.language == "hi",
            )
            val alertText = if (isOver) {
                "⚠ ${tx.category} exceeded monthly budget ($pct%)"
            } else {
                "⚠ ${tx.category} reached $pct% of monthly budget"
            }
            showMessage(alertText, isError = isOver)
        }
    }

    fun addSubscriptionToBillCalendar(sub: DetectedSubscription) = viewModelScope.launch {
        val existing = state.value.billDeadlines.any {
            it.title.trim().equals(sub.title.trim(), ignoreCase = true)
        }
        if (existing) {
            showMessage("${sub.title} is already on your Bill Calendar")
            return@launch
        }
        val nextDue = runCatching {
            val d = LocalDate.parse(sub.latestDate)
            val next = d.plusMonths(1)
            if (next.isBefore(LocalDate.now())) LocalDate.now().plusDays(7) else next
        }.getOrDefault(LocalDate.now().plusMonths(1))
        val bill = BillDeadline(
            id = "b_${UUID.randomUUID().toString().take(8)}",
            title = sub.title.trim(),
            category = if (sub.category.equals("Insurance", true)) "Insurance" else "Utility",
            amountPaise = sub.latestAmountPaise,
            dueDate = nextDue.toString(),
            recurrence = "monthly",
        )
        repo.upsertBillDeadline(bill)
        showMessage("Added ${sub.title} to Bill Calendar (due $nextDue)")
    }

    // Sync Recurring for active month
    fun syncRecurringForActiveMonth() = viewModelScope.launch {
        val ym = _activeMonth.value
        val recs = state.value.recurringSchedules
        val todayYm = runCatching { YearMonth.parse(ym) }.getOrElse { YearMonth.now() }
        var added = 0
        for (r in recs) {
            if (r.lastSyncedMonth == ym) continue
            val day = r.dayOfMonth.coerceIn(1, todayYm.lengthOfMonth())
            val tx = TxRecord(
                id = "rec_${r.id}_$ym",
                date = todayYm.atDay(day).toString(),
                type = r.type,
                amountPaise = r.amountPaise,
                category = r.category,
                description = "${r.title} (Recurring)",
                memberId = r.memberId,
                paymentMethod = r.paymentMethod,
            )
            repo.upsertTransaction(tx)
            repo.updateRecurring(r.copy(lastSyncedMonth = ym))
            added++
        }
        showMessage(if (added > 0) "Synced $added recurring entries for $ym" else "Recurring entries already synced for $ym")
    }

    fun confirmRecurringEntry(
        schedule: RecurringSchedule,
        actualAmountPaise: Long = schedule.amountPaise,
        dateIso: String = LocalDate.now().toString(),
    ) = viewModelScope.launch {
        val ym = dateIso.take(7).ifBlank { YearMonth.now().toString() }
        val amount = actualAmountPaise.coerceAtLeast(0L)
        if (amount > 0L) {
            repo.upsertTransaction(
                TxRecord(
                    id = "rec_${schedule.id}_$ym",
                    date = dateIso,
                    type = schedule.type,
                    amountPaise = amount,
                    category = schedule.category,
                    description = "${schedule.title} (Confirmed)",
                    memberId = schedule.memberId.ifBlank { state.value.members.firstOrNull()?.id.orEmpty() },
                    paymentMethod = schedule.paymentMethod,
                )
            )
        }
        repo.updateRecurring(schedule.copy(lastSyncedMonth = ym))
        showMessage("Confirmed ${schedule.title} (${Money.formatINRCompact(amount, state.value.settings.hideAmounts)})")
    }

    fun skipRecurringForMonth(schedule: RecurringSchedule, yearMonth: String = YearMonth.now().toString()) = viewModelScope.launch {
        repo.updateRecurring(schedule.copy(lastSyncedMonth = yearMonth))
        showMessage("Skipped ${schedule.title} for $yearMonth")
    }

    // Members
    fun saveMember(member: FamilyMember) = viewModelScope.launch {
        repo.upsertMember(member)
        showMessage("Saved member ${member.name}")
    }

    fun deleteMember(id: String) = viewModelScope.launch {
        if (state.value.members.size <= 1) {
            showMessage("Keep at least one family member", isError = true)
            return@launch
        }
        repo.deleteMember(id)
        showMessage("Member removed")
    }

    // Goals & Contributions
    fun saveGoal(goal: SavingsGoal) = viewModelScope.launch {
        repo.upsertGoal(goal)
        showMessage("Goal saved: ${goal.name}")
    }

    fun deleteGoal(id: String) = viewModelScope.launch {
        repo.deleteGoal(id)
        showMessage("Goal deleted")
    }

    fun addGoalContribution(goalId: String, memberId: String, amountPaise: Long, note: String) = viewModelScope.launch {
        repo.addGoalContribution(
            GoalContribution(
                id = UUID.randomUUID().toString(),
                goalId = goalId,
                memberId = memberId,
                amountPaise = amountPaise,
                date = LocalDate.now().toString(),
                note = note,
            )
        )
        showMessage("Contribution added: ${Money.formatINR(amountPaise, state.value.settings.hideAmounts)}")
    }

    // Loans
    fun saveLoan(loan: LoanRecord) = viewModelScope.launch {
        repo.upsertLoan(loan)
        showMessage("Loan saved: ${loan.name}")
    }

    fun deleteLoan(id: String) = viewModelScope.launch {
        repo.deleteLoan(id)
        showMessage("Loan deleted")
    }

    // Investments
    fun saveInvestment(inv: InvestmentRecord) = viewModelScope.launch {
        repo.upsertInvestment(inv)
        showMessage("Investment saved: ${inv.name}")
    }

    fun deleteInvestment(id: String) = viewModelScope.launch {
        repo.deleteInvestment(id)
        showMessage("Investment removed")
    }

    // Bill Deadlines
    fun saveBillDeadline(bill: BillDeadline) = viewModelScope.launch {
        repo.upsertBillDeadline(bill)
        showMessage("Deadline saved: ${bill.title}")
    }

    fun saveCategoryBudget(category: String, monthlyLimitPaise: Long) = viewModelScope.launch {
        if (monthlyLimitPaise <= 0L) {
            repo.deleteCategoryBudget(category)
            showMessage("Removed budget cap for $category")
        } else {
            repo.upsertCategoryBudget(CategoryBudget(category, monthlyLimitPaise))
            showMessage("Budget cap set for $category")
        }
    }

    fun markBillPaid(
        bill: BillDeadline,
        actualAmountPaise: Long = bill.amountPaise,
        paidDateIso: String = LocalDate.now().toString(),
        logToLedger: Boolean = true,
        showBanner: Boolean = true,
    ) = viewModelScope.launch {
        val effectiveDate = paidDateIso.trim().ifBlank { LocalDate.now().toString() }
        val effectiveAmount = actualAmountPaise.coerceAtLeast(0L)
        val currentState = state.value
        val postedNotes = mutableListOf<String>()

        // 1. Auto-post matching transaction to Ledger when opted in and amount > 0
        var postedTxId: String? = null
        if (logToLedger && effectiveAmount > 0L) {
            val txType = when (bill.category) {
                "EMI", "Credit Card" -> TxType.DEBT_PAYMENT.key
                "PPF/80C" -> TxType.SAVING.key
                else -> TxType.EXPENSE.key
            }
            val txCategory = when (bill.category) {
                "EMI" -> if (bill.title.contains("Home", true)) "Home Loan EMI" else if (bill.title.contains("Car", true)) "Car Loan EMI" else "Personal Loan EMI"
                "Credit Card" -> "Credit Card Bill"
                "PPF/80C" -> "PPF"
                "School Fees" -> "Education"
                "Utility" -> "Utilities"
                else -> bill.category
            }
            val memberId = bill.memberId ?: currentState.members.firstOrNull()?.id.orEmpty()
            val txId = "bill_${bill.id}_$effectiveDate"
            postedTxId = txId
            repo.upsertTransaction(
                TxRecord(
                    id = txId,
                    date = effectiveDate,
                    type = txType,
                    amountPaise = effectiveAmount,
                    category = txCategory,
                    description = "${bill.title} (Auto-posted)",
                    memberId = memberId,
                    paymentMethod = "Auto-Debit",
                    taxSection = if (bill.category == "PPF/80C") "80C" else if (bill.category == "Insurance") "80D" else "",
                )
            )
            postedNotes.add("logged ${Money.formatINR(effectiveAmount, currentState.settings.hideAmounts)}")
        }
        // 2. If EMI bill matches an active loan, reduce principal balance & pending EMIs
        var previousLoanSnapshot: LoanRecord? = null
        if (logToLedger && effectiveAmount > 0L && bill.category == "EMI") {
            val matched = currentState.loans.firstOrNull {
                bill.title.contains(it.name, true) || it.name.contains(bill.title.replace(" EMI", ""), true) || it.emiPaise == bill.amountPaise
            }
            if (matched != null && matched.remainingPaise > 0L) {
                previousLoanSnapshot = matched
                val monthlyRate = matched.annualInterestPct / 12.0 / 100.0
                val interestPart = (matched.remainingPaise * monthlyRate).roundToLong()
                val principalReduction = max(0L, effectiveAmount - interestPart).coerceAtMost(matched.remainingPaise)
                val updated = matched.copy(
                    remainingPaise = (matched.remainingPaise - principalReduction).coerceAtLeast(0L),
                    tenureMonthsRemaining = (matched.tenureMonthsRemaining - 1).coerceAtLeast(0),
                    updatedAt = System.currentTimeMillis(),
                )
                repo.upsertLoan(updated)
                postedNotes.add("${matched.name} ↓ ${Money.formatINRCompact(principalReduction, currentState.settings.hideAmounts)}")
            }
        }

        // Save undo snapshot persistently so accidental Mark Paid taps can be reversed even after app restart
        BillUndoPrefs.save(
            getApplication(),
            BillUndoSnapshot(
                previousBill = bill,
                postedTxId = postedTxId,
                previousLoan = previousLoanSnapshot,
            ),
        )

        // 3. Advance recurring due date or mark once-off paid
        if (bill.recurrence == "once") {
            repo.upsertBillDeadline(bill.copy(isPaid = true, paidDate = effectiveDate))
        } else {
            val nextDue = AccountingEngine.advanceDueDate(bill.dueDate, bill.recurrence)
            repo.upsertBillDeadline(bill.copy(dueDate = nextDue, isPaid = false, paidDate = effectiveDate))
            postedNotes.add("next due ${DateDisplayFormat.toDisplay(nextDue)}")
        }
        if (showBanner) {
            showMessage("Paid ${bill.title}" + if (postedNotes.isNotEmpty()) " (${postedNotes.joinToString(", ")})" else "")
        }
    }

    fun undoLastMarkBillPaid() = viewModelScope.launch {
        val ctx = getApplication<Application>()
        val snap = BillUndoPrefs.getLast(ctx) ?: return@launch
        BillUndoPrefs.remove(ctx, snap.previousBill.id)
        repo.upsertBillDeadline(snap.previousBill)
        snap.postedTxId?.let { repo.deleteTransaction(it) }
        snap.previousLoan?.let { repo.upsertLoan(it) }
        showMessage("Undid payment for ${snap.previousBill.title}")
    }

    fun markBillUnpaid(bill: BillDeadline) = viewModelScope.launch {
        val ctx = getApplication<Application>()
        val undoSnap = BillUndoPrefs.getForBill(ctx, bill.id)
        if (undoSnap != null) {
            BillUndoPrefs.remove(ctx, bill.id)
            repo.upsertBillDeadline(undoSnap.previousBill)
            undoSnap.postedTxId?.let { repo.deleteTransaction(it) }
            undoSnap.previousLoan?.let { repo.upsertLoan(it) }
            showMessage("Reverted ${bill.title} to Unpaid")
        } else {
            val txId = bill.paidDate?.let { "bill_${bill.id}_$it" }
            if (txId != null) {
                repo.deleteTransaction(txId)
            }
            repo.upsertBillDeadline(bill.copy(isPaid = false, paidDate = null))
            showMessage("Marked ${bill.title} as Unpaid")
        }
    }

    fun deleteBillDeadline(id: String) = viewModelScope.launch {
        BillUndoPrefs.remove(getApplication(), id)
        repo.deleteBillDeadline(id)
    }

    // Insights & Calculations
    fun setInsightStatus(id: String, status: String) = viewModelScope.launch {
        repo.setInsightStatus(id, status)
    }

    fun saveCalculation(type: String, title: String, summary: String) = viewModelScope.launch {
        repo.saveCalculation(SavedCalculation(UUID.randomUUID().toString(), type, title, summary))
        showMessage("Calculation saved")
    }

    fun deleteCalculation(id: String) = viewModelScope.launch {
        repo.deleteCalculation(id)
    }

    // Markets (Strictly on-open or manual tap — NO polling loop!)
    fun refreshMarketsNow(silentOffline: Boolean = false) = viewModelScope.launch {
        if (_isSyncingMarkets.value) return@launch
        if (!MarketDataClient.isOnline(getApplication())) {
            if (!silentOffline) showMessage("Offline — displaying cached rates", isError = false)
            return@launch
        }
        _isSyncingMarkets.value = true
        val res = MarketDataClient.syncOverviewAndHoldings(state.value.marketOverview, state.value.investments)
        repo.saveMarketOverview(res.overview)
        if (res.ok && res.updatedInvestments.isNotEmpty()) {
            repo.upsertInvestments(res.updatedInvestments)
        }
        _isSyncingMarkets.value = false
        if (!silentOffline) showMessage(res.message, isError = !res.ok)
    }

    // Exports & Encrypted Backups
    fun exportAndShare(context: Context, kind: String) = viewModelScope.launch {
        val current = state.value
        val result = withContext(Dispatchers.IO) {
            runCatching {
                when (kind) {
                    "xlsx" -> Triple(ExportService.exportExcel12Sheets(context, current), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Share 12-Sheet Excel")
                    "pdf" -> Triple(ExportService.exportPdfReport(context, current), "application/pdf", "Share PDF Report")
                    "csv" -> Triple(ExportService.exportCsv(context, current), "text/csv", "Share CSV Ledger")
                    "summary_card" -> Triple(
                        SummaryCardSharer.renderPng(context, current, _activeMonth.value),
                        "image/png",
                        "Share Monthly Summary Card",
                    )
                    "sync" -> {
                        val file = File(File(context.cacheDir, "exports").apply { mkdirs() }, "SFF_SyncBundle_${LocalDate.now()}.json")
                        val rules = AutoTagRulePrefs.loadRules(context)
                        val defaults = SmartDefaultsPrefs.exportToJson(context)
                        val rollovers = BudgetRolloverPrefs.exportToJson(context)
                        val splitUpis = SplitUpiPrefs.exportToJson(context)
                        val alertCfg = AlertSchedulePrefs.exportToJson(context)
                        file.writeText(SyncEngine.exportStateToJson(current, rules, defaults, rollovers, splitUpis, alertCfg), Charsets.UTF_8)
                        Triple(file, "application/json", "Share Multi-Device Sync Bundle")
                    }
                    else -> {
                        if (kind.startsWith("fy_pdf:")) {
                            val fyStart = kind.removePrefix("fy_pdf:").toIntOrNull() ?: SafAutoBackup.currentFyStartYear()
                            val shortEnd = ((fyStart + 1) % 100).toString().padStart(2, '0')
                            Triple(
                                ExportService.exportFinancialYearPdf(context, current, fyStart),
                                "application/pdf",
                                "Share FY $fyStart-$shortEnd ITR Summary PDF",
                            )
                        } else {
                            error("Unknown export")
                        }
                    }
                }
            }
        }
        result.onSuccess { (file, mime, title) ->
            ExportService.shareFile(context, file, mime, title)
            repo.log("Exported $kind", file.name)
            if (kind == "sync") {
                repo.updateSettings(state.value.settings.copy(lastBackupAtMillis = System.currentTimeMillis()))
                BackupNudgePrefs.clearSnooze(context)
            }
        }.onFailure {
            showMessage("Export failed: ${it.message}", isError = true)
        }
    }

    fun exportEncryptedBackup(context: Context, passphrase: String) = viewModelScope.launch {
        val current = state.value
        val res = withContext(Dispatchers.IO) {
            runCatching {
                val rules = AutoTagRulePrefs.loadRules(context)
                val defaults = SmartDefaultsPrefs.exportToJson(context)
                val rollovers = BudgetRolloverPrefs.exportToJson(context)
                val splitUpis = SplitUpiPrefs.exportToJson(context)
                val alertCfg = AlertSchedulePrefs.exportToJson(context)
                val plain = SyncEngine.exportStateToJson(current, rules, defaults, rollovers, splitUpis, alertCfg)
                val encrypted = CryptoBackup.encryptJson(plain, passphrase)
                val file = File(File(context.cacheDir, "exports").apply { mkdirs() }, "SFF_EncryptedBackup_${LocalDate.now()}.json")
                file.writeText(encrypted, Charsets.UTF_8)
                file
            }
        }
        res.onSuccess { file ->
            ExportService.shareFile(context, file, "application/json", "Save AES-256-GCM Encrypted Backup")
            repo.updateSettings(state.value.settings.copy(lastBackupAtMillis = System.currentTimeMillis()))
            BackupNudgePrefs.clearSnooze(context)
            repo.log("Encrypted Backup", "AES-256-GCM backup created")
            showMessage("Encrypted backup ready to save")
        }.onFailure {
            showMessage(it.message ?: "Encryption failed", isError = true)
        }
    }

    fun setBackupFolder(context: Context, treeUri: Uri) = viewModelScope.launch {
        SafAutoBackup.persistFolderPermission(context, treeUri)
        val updated = state.value.settings.copy(
            backupFolderUri = treeUri.toString(),
            autoBackupEnabled = true,
        )
        repo.updateSettings(updated)
        runAutoBackupNow(context, silent = false)
    }

    fun runAutoBackupNow(context: Context, silent: Boolean = false) = viewModelScope.launch {
        val current = state.value
        val uriStr = current.settings.backupFolderUri
        if (uriStr.isBlank()) {
            if (!silent) showMessage("Pick a backup folder first", isError = true)
            return@launch
        }
        val res = withContext(Dispatchers.IO) {
            SafAutoBackup.writeBackupToFolder(context, uriStr, current)
        }
        res.onSuccess { summary ->
            repo.updateSettings(state.value.settings.copy(lastBackupAtMillis = System.currentTimeMillis()))
            BackupNudgePrefs.clearSnooze(context)
            repo.log("SAF Auto-Backup", summary)
            if (!silent) showMessage("Saved auto-backup: $summary")
        }.onFailure {
            if (!silent) showMessage("Backup folder failed: ${it.message}", isError = true)
        }
    }

    fun prepayLoan(loan: LoanRecord, prepayPaise: Long) = viewModelScope.launch {
        if (prepayPaise <= 0L || loan.remainingPaise <= 0L) return@launch
        val applied = prepayPaise.coerceAtMost(loan.remainingPaise)
        val impact = Calculators.calculateLumpSumPrepaymentImpact(loan, applied)
        val updated = loan.copy(
            remainingPaise = impact.newBalancePaise,
            tenureMonthsRemaining = impact.newTenureMonths,
            updatedAt = System.currentTimeMillis(),
        )
        repo.upsertLoan(updated)
        repo.upsertTransaction(
            TxRecord(
                id = "prepay_${loan.id}_${System.currentTimeMillis()}",
                date = LocalDate.now().toString(),
                type = TxType.DEBT_PAYMENT.key,
                amountPaise = applied,
                category = "Extra Loan Repayment",
                description = "${loan.name} Prepayment",
                memberId = loan.memberId.ifBlank { state.value.members.firstOrNull()?.id.orEmpty() },
                paymentMethod = "NetBanking",
            )
        )
        val hide = state.value.settings.hideAmounts
        showMessage(
            "Prepaid ${Money.formatINRCompact(applied, hide)} on ${loan.name} — saved ${impact.monthsSaved} mo & ${Money.formatINRCompact(impact.interestSavedPaise, hide)} interest!"
        )
    }

    fun markMonthClosed(yearMonth: String) = viewModelScope.launch {
        repo.updateSettings(state.value.settings.copy(lastClosedMonth = yearMonth))
        showMessage("Surplus stays in your bank balance for $yearMonth")
    }

    fun earmarkLeftoverToGoal(goal: SavingsGoal, amountPaise: Long, yearMonth: String) = viewModelScope.launch {
        if (amountPaise <= 0L) return@launch
        val memberId = state.value.settings.selectedMemberId ?: state.value.members.firstOrNull()?.id.orEmpty()
        repo.addGoalContribution(
            GoalContribution(
                id = "close_gc_${goal.id}_$yearMonth",
                goalId = goal.id,
                memberId = memberId,
                amountPaise = amountPaise,
                date = LocalDate.now().toString(),
                note = "Month-end leftover from $yearMonth (kept in bank)",
            )
        )
        repo.updateSettings(state.value.settings.copy(lastClosedMonth = yearMonth))
        showMessage("Earmarked ${Money.formatINRCompact(amountPaise, state.value.settings.hideAmounts)} to ${goal.name}")
    }

    fun sweepLeftoverToEmergency(amountPaise: Long, yearMonth: String) = viewModelScope.launch {
        if (amountPaise <= 0L) return@launch
        val memberId = state.value.settings.selectedMemberId ?: state.value.members.firstOrNull()?.id.orEmpty()
        repo.upsertTransaction(
            TxRecord(
                id = "close_em_$yearMonth",
                date = LocalDate.now().toString(),
                type = TxType.SAVING.key,
                amountPaise = amountPaise,
                category = "Emergency Fund",
                description = "Surplus Buffer ($yearMonth — in bank)",
                memberId = memberId,
                paymentMethod = "Bank Transfer",
                tags = "buffer",
            )
        )
        repo.updateSettings(state.value.settings.copy(lastClosedMonth = yearMonth))
        showMessage("Tagged ${Money.formatINRCompact(amountPaise, state.value.settings.hideAmounts)} as Emergency Buffer")
    }

    fun dismissPendingRestore() {
        _pendingRestore.value = null
    }

    fun confirmPendingRestore(context: Context) = viewModelScope.launch {
        val pending = _pendingRestore.value ?: return@launch
        _pendingRestore.value = null
        repo.replaceState(pending.targetState)
        if (pending.preview.isFullReplace) {
            pending.extras.autoTagRules?.let { AutoTagRulePrefs.saveRules(context, it) }
            pending.extras.smartDefaultsJson?.let { SmartDefaultsPrefs.importFromJson(context, it) }
            pending.extras.rolloverCategoriesJson?.let { BudgetRolloverPrefs.importFromJson(context, it) }
            pending.extras.splitUpiJson?.let { SplitUpiPrefs.importFromJson(context, it) }
            pending.extras.alertScheduleJson?.let {
                AlertSchedulePrefs.importFromJson(context, it)
                com.example.service.MorningAlertScheduler.syncSchedule(context)
            }
            com.example.service.EveningReminderScheduler.syncSchedule(
                context,
                pending.targetState.settings.eveningReminderEnabled,
                pending.targetState.settings.eveningReminderTime,
            )
            repo.log("Encrypted Restore", "Restored ${pending.preview.addedTransactions} transactions")
            showMessage("Restored ${pending.preview.addedTransactions} transactions from backup")
        } else {
            pending.extras.autoTagRules?.let { incomingRules ->
                val localRules = AutoTagRulePrefs.loadRules(context)
                val existingKeywords = localRules.map { it.keyword.trim().lowercase() }.toSet()
                val newRules = incomingRules.filterNot { it.keyword.trim().lowercase() in existingKeywords }
                if (newRules.isNotEmpty()) AutoTagRulePrefs.saveRules(context, localRules + newRules)
            }
            pending.extras.smartDefaultsJson?.let { SmartDefaultsPrefs.importFromJson(context, it) }
            pending.extras.rolloverCategoriesJson?.let { BudgetRolloverPrefs.importFromJson(context, it) }
            pending.extras.splitUpiJson?.let { SplitUpiPrefs.importFromJson(context, it) }
            pending.extras.alertScheduleJson?.let {
                AlertSchedulePrefs.importFromJson(context, it)
                com.example.service.MorningAlertScheduler.syncSchedule(context)
            }
            com.example.service.EveningReminderScheduler.syncSchedule(
                context,
                pending.targetState.settings.eveningReminderEnabled,
                pending.targetState.settings.eveningReminderTime,
            )
            repo.log("Multi-Device Merge", "Added ${pending.preview.addedTransactions}, skipped ${pending.preview.skippedDuplicates} duplicates")
            showMessage("Merged! Added ${pending.preview.addedTransactions} tx, skipped ${pending.preview.skippedDuplicates} duplicates")
        }
    }

    fun importEncryptedBackup(context: Context, uri: Uri, passphrase: String) = viewModelScope.launch {
        val local = state.value
        val res = withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read file")
                val plain = CryptoBackup.decryptJson(raw, passphrase)
                val restored = SyncEngine.parseStateFromJson(plain, local.settings)
                val extras = SyncEngine.parseBackupExtras(plain)
                val preview = SyncEngine.buildRestorePreview(local, restored, extras, isFullReplace = true)
                PendingRestore(preview = preview, targetState = restored, extras = extras)
            }
        }
        res.onSuccess { pending ->
            _pendingRestore.value = pending
        }.onFailure {
            showMessage("Wrong passphrase or invalid backup file", isError = true)
        }
    }

    fun importSyncBundle(context: Context, uri: Uri) = viewModelScope.launch {
        val local = state.value
        val res = withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read bundle")
                val incoming = SyncEngine.parseStateFromJson(raw, local.settings)
                val extras = SyncEngine.parseBackupExtras(raw)
                val report = SyncEngine.mergeStates(local, incoming)
                val preview = SyncEngine.buildRestorePreview(local, incoming, extras, isFullReplace = false)
                PendingRestore(preview = preview, targetState = report.mergedState, extras = extras)
            }
        }
        res.onSuccess { pending ->
            _pendingRestore.value = pending
        }.onFailure {
            showMessage("Invalid Sync Bundle JSON", isError = true)
        }
    }

    fun setThemePalette(paletteId: String, defaultDark: Boolean) = viewModelScope.launch {
        val s = state.value.settings
        repo.updateSettings(s.copy(themePalette = paletteId, darkMode = defaultDark, useSystemTheme = false))
    }

    fun setFontScale(scale: Float) = viewModelScope.launch {
        val s = state.value.settings
        repo.updateSettings(s.copy(fontScale = scale.coerceIn(0.85f, 1.32f)))
    }

    fun saveCustomCategory(name: String, type: String) = viewModelScope.launch {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return@launch
        val cat = CustomCategory("cc_${UUID.randomUUID().toString().take(8)}", trimmed, type)
        repo.upsertCustomCategory(cat)
        showMessage("Added category: $trimmed")
    }

    fun deleteCustomCategory(id: String) = viewModelScope.launch {
        repo.deleteCustomCategory(id)
    }

    fun saveSplitGroup(group: SplitGroup) = viewModelScope.launch {
        repo.upsertSplitGroup(group)
        showMessage("Saved group: ${group.name}")
    }

    fun deleteSplitGroup(id: String) = viewModelScope.launch {
        repo.deleteSplitGroup(id)
        showMessage("Group deleted")
    }

    fun saveSplitExpense(exp: SplitExpense) = viewModelScope.launch {
        repo.upsertSplitExpense(exp)
        showMessage(if (exp.isSettlement) "Settlement recorded!" else "Split added: ${exp.title}")
    }

    fun deleteSplitExpense(id: String) = viewModelScope.launch {
        repo.deleteSplitExpense(id)
    }

    fun wipeAllDataFreshStart() = viewModelScope.launch {
        _unlockedMemberIds.value = emptySet()
        _pendingMemberUnlock.value = null
        repo.freshStartWipeAllData(state.value.settings)
        showMessage("All data deleted — fresh start ready")
    }

    fun resetSampleData() = viewModelScope.launch {
        repo.resetToSampleData()
        showMessage("Sharma Family sample dataset restored")
    }

    fun databaseSizeKb(): Long {
        val f = getApplication<Application>().getDatabasePath("smart_family_finance.db")
        return (repo.getDatabaseSizeBytes(f) / 1024L).coerceAtLeast(1L)
    }
}
