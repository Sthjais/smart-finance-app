package com.example.domain

import org.json.JSONArray
import org.json.JSONObject

data class MergeReport(
    val mergedState: HouseholdState,
    val addedTransactions: Int,
    val skippedDuplicates: Int,
    val addedGoals: Int,
    val addedMembers: Int,
    val addedInvestments: Int,
    val addedLoans: Int,
    val addedDeadlines: Int,
    val addedBudgets: Int = 0,
    val addedCustomCategories: Int = 0,
    val addedSplitGroups: Int = 0,
    val addedSplitExpenses: Int = 0,
)

data class BackupExtras(
    val autoTagRules: List<AutoTagRule>? = null,
    val smartDefaultsJson: JSONObject? = null,
    val rolloverCategoriesJson: JSONArray? = null,
    val splitUpiJson: JSONObject? = null,
    val alertScheduleJson: JSONObject? = null,
)

data class BackupRestorePreview(
    val isFullReplace: Boolean,
    val addedTransactions: Int,
    val skippedDuplicates: Int,
    val addedGoals: Int,
    val addedLoans: Int,
    val addedBills: Int,
    val addedBudgets: Int,
    val addedInvestments: Int,
    val addedSplitItems: Int,
    val hasAutoTagRules: Boolean,
    val autoTagRuleCount: Int,
    val hasSmartDefaults: Boolean,
    val hasRolloverPrefs: Boolean,
    val rolloverCategoryCount: Int,
    val hasSplitUpiPrefs: Boolean = false,
    val splitUpiCount: Int = 0,
    val hasAlertSchedule: Boolean = false,
)

/**
 * Complete v4 Backup & Multi-Device Conflict-Free JSON Sync Bundle.
 * Covers ALL 15 household tables plus portable AppSettings (excluding device-bound secrets),
 * Auto-Tag Rules, Smart Defaults, Budget Rollover toggles, Split UPI IDs, and Alert Schedule
 * while staying backward-compatible with v1–v3 bundles.
 */
object SyncEngine {

    const val BUNDLE_VERSION = 4

    fun exportStateToJson(
        state: HouseholdState,
        autoTagRules: List<AutoTagRule> = emptyList(),
        smartDefaultsJson: JSONObject? = null,
        rolloverCategoriesJson: JSONArray? = null,
        splitUpiJson: JSONObject? = null,
        alertScheduleJson: JSONObject? = null,
    ): String {
        val root = JSONObject()
        root.put("version", BUNDLE_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val members = JSONArray()
        state.members.forEach { m ->
            members.put(JSONObject().apply {
                put("id", m.id); put("name", m.name); put("role", m.role)
                put("avatarColorHex", m.avatarColorHex); put("monthlyIncomePaise", m.monthlyIncomePaise)
                put("pinHash", m.pinHash)
            })
        }
        root.put("members", members)

        val txs = JSONArray()
        state.transactions.forEach { t ->
            txs.put(JSONObject().apply {
                put("id", t.id); put("date", t.date); put("type", t.type)
                put("amountPaise", t.amountPaise); put("category", t.category)
                put("description", t.description); put("memberId", t.memberId)
                put("toMemberId", t.toMemberId ?: JSONObject.NULL)
                put("paymentMethod", t.paymentMethod); put("tags", t.tags)
                put("receiptPath", t.receiptPath ?: JSONObject.NULL)
                put("gstPaise", t.gstPaise); put("taxSection", t.taxSection)
                put("updatedAt", t.updatedAt)
            })
        }
        root.put("transactions", txs)

        val goals = JSONArray()
        state.goals.forEach { g ->
            goals.put(JSONObject().apply {
                put("id", g.id); put("name", g.name); put("category", g.category)
                put("targetPaise", g.targetPaise); put("targetDate", g.targetDate)
                put("ownerMemberId", g.ownerMemberId ?: JSONObject.NULL)
                put("priority", g.priority); put("updatedAt", g.updatedAt)
            })
        }
        root.put("goals", goals)

        val contribs = JSONArray()
        state.contributions.forEach { c ->
            contribs.put(JSONObject().apply {
                put("id", c.id); put("goalId", c.goalId); put("memberId", c.memberId)
                put("amountPaise", c.amountPaise); put("date", c.date); put("note", c.note)
            })
        }
        root.put("contributions", contribs)

        val loans = JSONArray()
        state.loans.forEach { l ->
            loans.put(JSONObject().apply {
                put("id", l.id); put("name", l.name); put("lender", l.lender)
                put("memberId", l.memberId); put("principalPaise", l.principalPaise)
                put("remainingPaise", l.remainingPaise); put("annualInterestPct", l.annualInterestPct)
                put("emiPaise", l.emiPaise); put("dueDayOfMonth", l.dueDayOfMonth)
                put("tenureMonthsRemaining", l.tenureMonthsRemaining); put("updatedAt", l.updatedAt)
            })
        }
        root.put("loans", loans)

        val invs = JSONArray()
        state.investments.forEach { i ->
            invs.put(JSONObject().apply {
                put("id", i.id); put("name", i.name); put("assetType", i.assetType)
                put("memberId", i.memberId); put("investedPaise", i.investedPaise)
                put("currentValuePaise", i.currentValuePaise); put("units", i.units)
                put("symbol", i.symbol); put("latestPricePaise", i.latestPricePaise)
                put("annualReturnPct", i.annualReturnPct); put("taxSection", i.taxSection)
                put("lastUpdatedAt", i.lastUpdatedAt)
            })
        }
        root.put("investments", invs)

        val bills = JSONArray()
        state.billDeadlines.forEach { b ->
            bills.put(JSONObject().apply {
                put("id", b.id); put("title", b.title); put("category", b.category)
                put("amountPaise", b.amountPaise); put("dueDate", b.dueDate)
                put("recurrence", b.recurrence); put("memberId", b.memberId ?: JSONObject.NULL)
                put("isPaid", b.isPaid); put("paidDate", b.paidDate ?: JSONObject.NULL)
            })
        }
        root.put("billDeadlines", bills)

        // v2 tables
        val budgets = JSONArray()
        state.categoryBudgets.forEach { b ->
            budgets.put(JSONObject().apply {
                put("category", b.category); put("monthlyLimitPaise", b.monthlyLimitPaise)
            })
        }
        root.put("categoryBudgets", budgets)

        val recs = JSONArray()
        state.recurringSchedules.forEach { r ->
            recs.put(JSONObject().apply {
                put("id", r.id); put("title", r.title); put("type", r.type)
                put("amountPaise", r.amountPaise); put("category", r.category)
                put("memberId", r.memberId); put("paymentMethod", r.paymentMethod)
                put("dayOfMonth", r.dayOfMonth); put("lastSyncedMonth", r.lastSyncedMonth)
            })
        }
        root.put("recurringSchedules", recs)

        val snaps = JSONArray()
        state.netWorthSnapshots.forEach { s ->
            snaps.put(JSONObject().apply {
                put("yearMonth", s.yearMonth); put("netWorthPaise", s.netWorthPaise)
                put("assetsPaise", s.assetsPaise); put("debtPaise", s.debtPaise)
            })
        }
        root.put("netWorthSnapshots", snaps)

        val calcs = JSONArray()
        state.savedCalculations.forEach { c ->
            calcs.put(JSONObject().apply {
                put("id", c.id); put("calculatorType", c.calculatorType)
                put("title", c.title); put("summary", c.summary); put("createdAt", c.createdAt)
            })
        }
        root.put("savedCalculations", calcs)

        val insights = JSONArray()
        state.insightStatuses.forEach { ins ->
            insights.put(JSONObject().apply {
                put("id", ins.id); put("status", ins.status); put("updatedAt", ins.updatedAt)
            })
        }
        root.put("insightStatuses", insights)

        val customCats = JSONArray()
        state.customCategories.forEach { cc ->
            customCats.put(JSONObject().apply {
                put("id", cc.id); put("name", cc.name); put("type", cc.type)
            })
        }
        root.put("customCategories", customCats)

        val splitGroups = JSONArray()
        state.splitGroups.forEach { sg ->
            splitGroups.put(JSONObject().apply {
                put("id", sg.id); put("name", sg.name); put("kind", sg.kind)
                put("participantsCsv", sg.participantsCsv); put("createdAt", sg.createdAt)
            })
        }
        root.put("splitGroups", splitGroups)

        val splitExpenses = JSONArray()
        state.splitExpenses.forEach { se ->
            splitExpenses.put(JSONObject().apply {
                put("id", se.id); put("groupId", se.groupId); put("title", se.title)
                put("amountPaise", se.amountPaise); put("paidBy", se.paidBy)
                put("splitMode", se.splitMode); put("splitsSpec", se.splitsSpec)
                put("participantsCsv", se.participantsCsv); put("category", se.category)
                put("date", se.date); put("isSettlement", se.isSettlement); put("createdAt", se.createdAt)
            })
        }
        root.put("splitExpenses", splitExpenses)

        val s = state.settings
        root.put(
            "settings",
            JSONObject().apply {
                put("darkMode", s.darkMode)
                put("useSystemTheme", s.useSystemTheme)
                put("themePalette", s.themePalette)
                put("language", s.language)
                put("fontScale", s.fontScale.toDouble())
                put("hideAmounts", s.hideAmounts)
                put("activeStrategyId", s.activeStrategyId)
                put("planningIncomeOverridePaise", s.planningIncomeOverridePaise)
                put("openingBalancePaise", s.openingBalancePaise)
                put("syncOnOpen", s.syncOnOpen)
                put("autoLockMinutes", s.autoLockMinutes)
                put("eveningReminderEnabled", s.eveningReminderEnabled)
                put("eveningReminderTime", s.eveningReminderTime)
                put("showMarketsTab", s.showMarketsTab)
                put("lastClosedMonth", s.lastClosedMonth)
                put("lastBackupAtMillis", s.lastBackupAtMillis)
            }
        )

        if (autoTagRules.isNotEmpty()) {
            val rulesArr = JSONArray()
            autoTagRules.forEach { r ->
                rulesArr.put(JSONObject().apply {
                    put("id", r.id)
                    put("keyword", r.keyword)
                    put("category", r.category)
                    put("paymentMethod", r.paymentMethod.orEmpty())
                    put("tag", r.tag.orEmpty())
                })
            }
            root.put("autoTagRules", rulesArr)
        }
        if (smartDefaultsJson != null && smartDefaultsJson.length() > 0) {
            root.put("smartDefaults", smartDefaultsJson)
        }
        if (rolloverCategoriesJson != null && rolloverCategoriesJson.length() > 0) {
            root.put("budgetRolloverCategories", rolloverCategoriesJson)
        }
        if (splitUpiJson != null && splitUpiJson.length() > 0) {
            root.put("splitUpiIds", splitUpiJson)
        }
        if (alertScheduleJson != null && alertScheduleJson.length() > 0) {
            root.put("alertSchedule", alertScheduleJson)
        }

        return root.toString(2)
    }

    /**
     * Parses optional v4 preference extras (Auto-Tag Rules, Smart Defaults, Budget Rollover).
     * Returns null fields for legacy v1–v3 bundles so existing user prefs are left untouched.
     */
    fun parseBackupExtras(jsonStr: String): BackupExtras {
        val root = JSONObject(jsonStr)
        val rules = if (root.has("autoTagRules") && !root.isNull("autoTagRules")) {
            val arr = root.optJSONArray("autoTagRules")
            if (arr != null) {
                buildList<AutoTagRule> {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val kw = o.optString("keyword").trim()
                        val cat = o.optString("category").trim()
                        if (kw.isNotEmpty() && cat.isNotEmpty()) {
                            add(
                                AutoTagRule(
                                    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                                    keyword = kw,
                                    category = cat,
                                    paymentMethod = o.optString("paymentMethod").takeIf { it.isNotBlank() },
                                    tag = o.optString("tag").takeIf { it.isNotBlank() },
                                )
                            )
                        }
                    }
                }
            } else null
        } else null
        val defaults = root.optJSONObject("smartDefaults")?.takeIf { it.length() > 0 }
        val rollovers = root.optJSONArray("budgetRolloverCategories")
        val splitUpis = root.optJSONObject("splitUpiIds")?.takeIf { it.length() > 0 }
        val alertSchedule = root.optJSONObject("alertSchedule")?.takeIf { it.length() > 0 }
        return BackupExtras(
            autoTagRules = rules,
            smartDefaultsJson = defaults,
            rolloverCategoriesJson = rollovers,
            splitUpiJson = splitUpis,
            alertScheduleJson = alertSchedule,
        )
    }

    fun parseStateFromJson(jsonStr: String, fallbackSettings: AppSettings = AppSettings()): HouseholdState {
        val root = JSONObject(jsonStr)
        val members = mutableListOf<FamilyMember>()
        root.optJSONArray("members")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                members.add(
                    FamilyMember(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        role = o.optString("role", "Member"),
                        avatarColorHex = o.optLong("avatarColorHex", 0xFF047857),
                        monthlyIncomePaise = o.optLong("monthlyIncomePaise", 0L),
                        pinHash = o.optString("pinHash", ""),
                    )
                )
            }
        }
        val txs = mutableListOf<TxRecord>()
        root.optJSONArray("transactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                txs.add(
                    TxRecord(
                        id = o.getString("id"),
                        date = o.getString("date"),
                        type = o.getString("type"),
                        amountPaise = o.getLong("amountPaise"),
                        category = o.optString("category", "Other"),
                        description = o.optString("description", ""),
                        memberId = o.optString("memberId", ""),
                        toMemberId = if (o.isNull("toMemberId")) null else o.optString("toMemberId"),
                        paymentMethod = o.optString("paymentMethod", "UPI"),
                        tags = o.optString("tags", ""),
                        receiptPath = if (o.isNull("receiptPath")) null else o.optString("receiptPath"),
                        gstPaise = o.optLong("gstPaise", 0L),
                        taxSection = o.optString("taxSection", ""),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val goals = mutableListOf<SavingsGoal>()
        root.optJSONArray("goals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                goals.add(
                    SavingsGoal(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        category = o.optString("category", "Custom"),
                        targetPaise = o.getLong("targetPaise"),
                        targetDate = o.optString("targetDate", "2027-12-31"),
                        ownerMemberId = if (o.isNull("ownerMemberId")) null else o.optString("ownerMemberId"),
                        priority = o.optString("priority", "Medium"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val contribs = mutableListOf<GoalContribution>()
        root.optJSONArray("contributions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                contribs.add(
                    GoalContribution(
                        id = o.getString("id"),
                        goalId = o.getString("goalId"),
                        memberId = o.getString("memberId"),
                        amountPaise = o.getLong("amountPaise"),
                        date = o.getString("date"),
                        note = o.optString("note", ""),
                    )
                )
            }
        }
        val loans = mutableListOf<LoanRecord>()
        root.optJSONArray("loans")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                loans.add(
                    LoanRecord(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        lender = o.optString("lender", ""),
                        memberId = o.optString("memberId", ""),
                        principalPaise = o.getLong("principalPaise"),
                        remainingPaise = o.getLong("remainingPaise"),
                        annualInterestPct = o.optDouble("annualInterestPct", 9.0),
                        emiPaise = o.getLong("emiPaise"),
                        dueDayOfMonth = o.optInt("dueDayOfMonth", 5),
                        tenureMonthsRemaining = o.optInt("tenureMonthsRemaining", 12),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val invs = mutableListOf<InvestmentRecord>()
        root.optJSONArray("investments")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                invs.add(
                    InvestmentRecord(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        assetType = o.optString("assetType", "Other"),
                        memberId = o.optString("memberId", ""),
                        investedPaise = o.getLong("investedPaise"),
                        currentValuePaise = o.getLong("currentValuePaise"),
                        units = o.optDouble("units", 0.0),
                        symbol = o.optString("symbol", ""),
                        latestPricePaise = o.optLong("latestPricePaise", 0L),
                        annualReturnPct = o.optDouble("annualReturnPct", 0.0),
                        taxSection = o.optString("taxSection", ""),
                        lastUpdatedAt = o.optLong("lastUpdatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val bills = mutableListOf<BillDeadline>()
        root.optJSONArray("billDeadlines")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                bills.add(
                    BillDeadline(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        category = o.optString("category", "Utility"),
                        amountPaise = o.getLong("amountPaise"),
                        dueDate = o.getString("dueDate"),
                        recurrence = o.optString("recurrence", "monthly"),
                        memberId = if (o.isNull("memberId")) null else o.optString("memberId"),
                        isPaid = o.optBoolean("isPaid", false),
                        paidDate = if (o.isNull("paidDate")) null else o.optString("paidDate"),
                    )
                )
            }
        }
        val budgets = mutableListOf<CategoryBudget>()
        root.optJSONArray("categoryBudgets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                budgets.add(CategoryBudget(o.getString("category"), o.getLong("monthlyLimitPaise")))
            }
        }
        val recs = mutableListOf<RecurringSchedule>()
        root.optJSONArray("recurringSchedules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                recs.add(
                    RecurringSchedule(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        type = o.optString("type", TxType.EXPENSE.key),
                        amountPaise = o.getLong("amountPaise"),
                        category = o.optString("category", "Other"),
                        memberId = o.optString("memberId", ""),
                        paymentMethod = o.optString("paymentMethod", "UPI"),
                        dayOfMonth = o.optInt("dayOfMonth", 1),
                        lastSyncedMonth = o.optString("lastSyncedMonth", ""),
                    )
                )
            }
        }
        val snaps = mutableListOf<NetWorthSnapshot>()
        root.optJSONArray("netWorthSnapshots")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                snaps.add(
                    NetWorthSnapshot(
                        yearMonth = o.getString("yearMonth"),
                        netWorthPaise = o.getLong("netWorthPaise"),
                        assetsPaise = o.getLong("assetsPaise"),
                        debtPaise = o.getLong("debtPaise"),
                    )
                )
            }
        }
        val calcs = mutableListOf<SavedCalculation>()
        root.optJSONArray("savedCalculations")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                calcs.add(
                    SavedCalculation(
                        id = o.getString("id"),
                        calculatorType = o.optString("calculatorType", "SIP"),
                        title = o.optString("title", ""),
                        summary = o.optString("summary", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val insights = mutableListOf<InsightStatus>()
        root.optJSONArray("insightStatuses")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                insights.add(
                    InsightStatus(
                        id = o.getString("id"),
                        status = o.optString("status", "dismissed"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val customCats = mutableListOf<CustomCategory>()
        root.optJSONArray("customCategories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                customCats.add(CustomCategory(o.getString("id"), o.getString("name"), o.optString("type", TxType.EXPENSE.key)))
            }
        }
        val splitGroups = mutableListOf<SplitGroup>()
        root.optJSONArray("splitGroups")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                splitGroups.add(
                    SplitGroup(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        kind = o.optString("kind", "tour"),
                        participantsCsv = o.optString("participantsCsv", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val splitExpenses = mutableListOf<SplitExpense>()
        root.optJSONArray("splitExpenses")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                splitExpenses.add(
                    SplitExpense(
                        id = o.getString("id"),
                        groupId = o.getString("groupId"),
                        title = o.optString("title", ""),
                        amountPaise = o.getLong("amountPaise"),
                        paidBy = o.optString("paidBy", ""),
                        splitMode = o.optString("splitMode", "equal"),
                        splitsSpec = o.optString("splitsSpec", ""),
                        participantsCsv = o.optString("participantsCsv", ""),
                        category = o.optString("category", "Travel"),
                        date = o.optString("date", ""),
                        isSettlement = o.optBoolean("isSettlement", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
            }
        }
        val restoredSettings = root.optJSONObject("settings")?.let { so ->
            fallbackSettings.copy(
                darkMode = so.optBoolean("darkMode", fallbackSettings.darkMode),
                useSystemTheme = so.optBoolean("useSystemTheme", fallbackSettings.useSystemTheme),
                themePalette = so.optString("themePalette", fallbackSettings.themePalette),
                language = so.optString("language", fallbackSettings.language),
                fontScale = so.optDouble("fontScale", fallbackSettings.fontScale.toDouble()).toFloat().coerceIn(0.85f, 1.32f),
                hideAmounts = so.optBoolean("hideAmounts", fallbackSettings.hideAmounts),
                activeStrategyId = so.optString("activeStrategyId", fallbackSettings.activeStrategyId),
                planningIncomeOverridePaise = so.optLong("planningIncomeOverridePaise", fallbackSettings.planningIncomeOverridePaise),
                openingBalancePaise = so.optLong("openingBalancePaise", fallbackSettings.openingBalancePaise),
                syncOnOpen = so.optBoolean("syncOnOpen", fallbackSettings.syncOnOpen),
                // Device-bound security stays safely reset on restore so user is never locked out
                appPinHash = "",
                biometricEnabled = false,
                autoLockMinutes = so.optInt("autoLockMinutes", fallbackSettings.autoLockMinutes),
                eveningReminderEnabled = so.optBoolean("eveningReminderEnabled", fallbackSettings.eveningReminderEnabled),
                eveningReminderTime = so.optString("eveningReminderTime", fallbackSettings.eveningReminderTime),
                showMarketsTab = so.optBoolean("showMarketsTab", fallbackSettings.showMarketsTab),
                lastClosedMonth = so.optString("lastClosedMonth", fallbackSettings.lastClosedMonth),
                lastBackupAtMillis = so.optLong("lastBackupAtMillis", fallbackSettings.lastBackupAtMillis),
                hasSeededSampleData = true,
                onboardingCompleted = true,
            )
        } ?: fallbackSettings.copy(hasSeededSampleData = true, onboardingCompleted = true)

        return HouseholdState(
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
            categoryBudgets = budgets,
            netWorthSnapshots = snaps,
            customCategories = customCats,
            splitGroups = splitGroups,
            splitExpenses = splitExpenses,
            settings = restoredSettings,
        )
    }

    fun mergeStates(local: HouseholdState, incoming: HouseholdState): MergeReport {
        val localMembers = local.members.associateBy { it.id }.toMutableMap()
        var addedMembers = 0
        incoming.members.forEach { m ->
            if (!localMembers.containsKey(m.id)) {
                localMembers[m.id] = m
                addedMembers++
            }
        }

        val localFingerprints = local.transactions.map { it.fingerprint }.toMutableSet()
        val localTxById = local.transactions.associateBy { it.id }.toMutableMap()
        var addedTx = 0
        var skippedDupes = 0
        incoming.transactions.forEach { tx ->
            if (localFingerprints.contains(tx.fingerprint)) {
                skippedDupes++
            } else {
                val existing = localTxById[tx.id]
                if (existing == null || tx.updatedAt > existing.updatedAt) {
                    localTxById[tx.id] = tx
                    localFingerprints.add(tx.fingerprint)
                    addedTx++
                } else {
                    skippedDupes++
                }
            }
        }

        val localGoals = local.goals.associateBy { it.id }.toMutableMap()
        var addedGoals = 0
        incoming.goals.forEach { g ->
            if (!localGoals.containsKey(g.id)) { localGoals[g.id] = g; addedGoals++ }
        }

        val localContribs = local.contributions.associateBy { it.id }.toMutableMap()
        incoming.contributions.forEach { c -> if (!localContribs.containsKey(c.id)) localContribs[c.id] = c }

        val localLoans = local.loans.associateBy { it.id }.toMutableMap()
        var addedLoans = 0
        incoming.loans.forEach { l ->
            if (!localLoans.containsKey(l.id)) { localLoans[l.id] = l; addedLoans++ }
        }

        val localInvs = local.investments.associateBy { it.id }.toMutableMap()
        var addedInvs = 0
        incoming.investments.forEach { inv ->
            if (!localInvs.containsKey(inv.id)) { localInvs[inv.id] = inv; addedInvs++ }
        }

        val localBills = local.billDeadlines.associateBy { it.id }.toMutableMap()
        var addedBills = 0
        incoming.billDeadlines.forEach { b ->
            if (!localBills.containsKey(b.id)) { localBills[b.id] = b; addedBills++ }
        }

        val localBudgets = local.categoryBudgets.associateBy { it.category }.toMutableMap()
        var addedBudgets = 0
        incoming.categoryBudgets.forEach { b ->
            if (!localBudgets.containsKey(b.category)) { localBudgets[b.category] = b; addedBudgets++ }
        }

        val localRecs = local.recurringSchedules.associateBy { it.id }.toMutableMap()
        incoming.recurringSchedules.forEach { r -> if (!localRecs.containsKey(r.id)) localRecs[r.id] = r }

        val localSnaps = local.netWorthSnapshots.associateBy { it.yearMonth }.toMutableMap()
        incoming.netWorthSnapshots.forEach { s -> if (!localSnaps.containsKey(s.yearMonth)) localSnaps[s.yearMonth] = s }

        val localCalcs = local.savedCalculations.associateBy { it.id }.toMutableMap()
        incoming.savedCalculations.forEach { c -> if (!localCalcs.containsKey(c.id)) localCalcs[c.id] = c }

        val localInsights = local.insightStatuses.associateBy { it.id }.toMutableMap()
        incoming.insightStatuses.forEach { ins ->
            val cur = localInsights[ins.id]
            if (cur == null || ins.updatedAt > cur.updatedAt) localInsights[ins.id] = ins
        }

        val localCustomCats = local.customCategories.associateBy { it.id }.toMutableMap()
        val localCatNames = local.customCategories.map { "${it.type}|${it.name.lowercase().trim()}" }.toMutableSet()
        var addedCats = 0
        incoming.customCategories.forEach { cc ->
            val key = "${cc.type}|${cc.name.lowercase().trim()}"
            if (!localCustomCats.containsKey(cc.id) && !localCatNames.contains(key)) {
                localCustomCats[cc.id] = cc
                localCatNames.add(key)
                addedCats++
            }
        }

        val localGroups = local.splitGroups.associateBy { it.id }.toMutableMap()
        var addedGroups = 0
        incoming.splitGroups.forEach { g ->
            if (!localGroups.containsKey(g.id)) { localGroups[g.id] = g; addedGroups++ }
        }

        val localSplitExps = local.splitExpenses.associateBy { it.id }.toMutableMap()
        var addedSplitExps = 0
        incoming.splitExpenses.forEach { e ->
            if (!localSplitExps.containsKey(e.id)) { localSplitExps[e.id] = e; addedSplitExps++ }
        }

        return MergeReport(
            mergedState = local.copy(
                members = localMembers.values.toList(),
                transactions = localTxById.values.sortedByDescending { it.date },
                goals = localGoals.values.toList(),
                contributions = localContribs.values.toList(),
                loans = localLoans.values.toList(),
                investments = localInvs.values.toList(),
                billDeadlines = localBills.values.sortedBy { it.dueDate },
                categoryBudgets = localBudgets.values.sortedBy { it.category },
                recurringSchedules = localRecs.values.sortedBy { it.dayOfMonth },
                netWorthSnapshots = localSnaps.values.sortedBy { it.yearMonth },
                savedCalculations = localCalcs.values.sortedByDescending { it.createdAt },
                insightStatuses = localInsights.values.toList(),
                customCategories = localCustomCats.values.sortedBy { it.name },
                splitGroups = localGroups.values.sortedByDescending { it.createdAt },
                splitExpenses = localSplitExps.values.sortedByDescending { it.date },
            ),
            addedTransactions = addedTx,
            skippedDuplicates = skippedDupes,
            addedGoals = addedGoals,
            addedMembers = addedMembers,
            addedInvestments = addedInvs,
            addedLoans = addedLoans,
            addedDeadlines = addedBills,
            addedBudgets = addedBudgets,
            addedCustomCategories = addedCats,
            addedSplitGroups = addedGroups,
            addedSplitExpenses = addedSplitExps,
        )
    }

    fun buildRestorePreview(
        local: HouseholdState,
        incoming: HouseholdState,
        extras: BackupExtras,
        isFullReplace: Boolean,
    ): BackupRestorePreview {
        return if (isFullReplace) {
            BackupRestorePreview(
                isFullReplace = true,
                addedTransactions = incoming.transactions.size,
                skippedDuplicates = 0,
                addedGoals = incoming.goals.size,
                addedLoans = incoming.loans.size,
                addedBills = incoming.billDeadlines.size,
                addedBudgets = incoming.categoryBudgets.size,
                addedInvestments = incoming.investments.size,
                addedSplitItems = incoming.splitGroups.size + incoming.splitExpenses.size,
                hasAutoTagRules = extras.autoTagRules != null,
                autoTagRuleCount = extras.autoTagRules?.size ?: 0,
                hasSmartDefaults = extras.smartDefaultsJson != null,
                hasRolloverPrefs = extras.rolloverCategoriesJson != null,
                rolloverCategoryCount = extras.rolloverCategoriesJson?.length() ?: 0,
                hasSplitUpiPrefs = extras.splitUpiJson != null,
                splitUpiCount = extras.splitUpiJson?.length() ?: 0,
                hasAlertSchedule = extras.alertScheduleJson != null,
            )
        } else {
            val report = mergeStates(local, incoming)
            BackupRestorePreview(
                isFullReplace = false,
                addedTransactions = report.addedTransactions,
                skippedDuplicates = report.skippedDuplicates,
                addedGoals = report.addedGoals,
                addedLoans = report.addedLoans,
                addedBills = report.addedDeadlines,
                addedBudgets = report.addedBudgets,
                addedInvestments = report.addedInvestments,
                addedSplitItems = report.addedSplitGroups + report.addedSplitExpenses,
                hasAutoTagRules = extras.autoTagRules != null,
                autoTagRuleCount = extras.autoTagRules?.size ?: 0,
                hasSmartDefaults = extras.smartDefaultsJson != null,
                hasRolloverPrefs = extras.rolloverCategoriesJson != null,
                rolloverCategoryCount = extras.rolloverCategoriesJson?.length() ?: 0,
                hasSplitUpiPrefs = extras.splitUpiJson != null,
                splitUpiCount = extras.splitUpiJson?.length() ?: 0,
                hasAlertSchedule = extras.alertScheduleJson != null,
            )
        }
    }
}
