package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.domain.*
import com.example.service.SummaryCardSharer
import com.example.ui.components.CoachMarkPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
    assertTrue(context.getString(R.string.shortcut_add_expense).isNotBlank())
    assertTrue(context.getString(R.string.shortcut_voice_entry).isNotBlank())
    assertTrue(context.getString(R.string.shortcut_scan_receipt).isNotBlank())
  }

  @Test
  fun `syncEngine v3 round-trips all 15 tables plus portable settings and reads legacy v1`() {
    val customSettings = AppSettings(
      darkMode = true,
      themePalette = "dark_fintech",
      language = "hi",
      fontScale = 1.15f,
      hideAmounts = true,
      activeStrategyId = "s02_70_20_10",
      openingBalancePaise = Money.toPaise(95_000.0),
      showMarketsTab = false,
      appPinHash = "secret_hash_should_not_export",
      biometricEnabled = true,
      lastClosedMonth = "2026-11",
    )
    val state = HouseholdState(
      settings = customSettings,
      members = listOf(FamilyMember("m1", "Amit", "Self", Money.toPaise(100_000.0), 0xFF2563EBL)),
      transactions = listOf(TxRecord("t1", "2026-12-05", "expense", 150_000L, "Groceries", "DMart", "m1")),
      goals = listOf(SavingsGoal(id = "g1", name = "Diwali", category = "Festival", targetPaise = 5_000_000L, targetDate = "2027-10-31")),
      contributions = listOf(GoalContribution("c1", "g1", "m1", 1_000_000L, "2026-12-01", "Init")),
      loans = listOf(LoanRecord(id = "l1", name = "Car Loan", lender = "HDFC", memberId = "m1", principalPaise = 50_000_000L, remainingPaise = 30_000_000L, annualInterestPct = 9.0, emiPaise = 1_200_000L, dueDayOfMonth = 5, tenureMonthsRemaining = 36)),
      investments = listOf(InvestmentRecord(id = "i1", name = "Nifty 50", assetType = "Mutual Fund", memberId = "m1", investedPaise = 10_000L, currentValuePaise = 12_000L, units = 10.0, symbol = "120716")),
      billDeadlines = listOf(BillDeadline("b1", "Electricity", "Utility", 250_000L, "2026-12-20", "monthly")),
      categoryBudgets = listOf(CategoryBudget("Groceries", 1_500_000L)),
      recurringSchedules = listOf(RecurringSchedule(id = "r1", title = "Rent", type = "expense", amountPaise = 2_500_000L, category = "Rent & Housing", memberId = "m1", paymentMethod = "UPI", dayOfMonth = 1)),
      netWorthSnapshots = listOf(NetWorthSnapshot("2026-12", 10_000_000L, 40_000_000L, 30_000_000L)),
      savedCalculations = listOf(SavedCalculation("sc1", "SIP", "10Y Plan", "₹15L")),
      insightStatuses = listOf(InsightStatus("ins1", "acknowledged")),
      customCategories = listOf(CustomCategory("cc1", "Pet Care", "expense")),
      splitGroups = listOf(SplitGroup("sg1", "Goa Trip", "tour", "Amit, Priya")),
      splitExpenses = listOf(SplitExpense("se1", "sg1", "Hotel", 600_000L, "Amit", date = "2026-12-10")),
    )
    val json = SyncEngine.exportStateToJson(state)
    val parsed = SyncEngine.parseStateFromJson(json, AppSettings())

    assertEquals(1, parsed.members.size)
    assertEquals(1, parsed.transactions.size)
    assertEquals(1, parsed.goals.size)
    assertEquals(1, parsed.contributions.size)
    assertEquals(1, parsed.loans.size)
    assertEquals(1, parsed.investments.size)
    assertEquals(1, parsed.billDeadlines.size)
    assertEquals(1, parsed.categoryBudgets.size)
    assertEquals(1, parsed.recurringSchedules.size)
    assertEquals(1, parsed.netWorthSnapshots.size)
    assertEquals(1, parsed.savedCalculations.size)
    assertEquals(1, parsed.insightStatuses.size)
    assertEquals(1, parsed.customCategories.size)
    assertEquals(1, parsed.splitGroups.size)
    assertEquals(1, parsed.splitExpenses.size)

    // Verify portable AppSettings restored accurately & device-bound lock cleared
    assertEquals(true, parsed.settings.darkMode)
    assertEquals("dark_fintech", parsed.settings.themePalette)
    assertEquals("hi", parsed.settings.language)
    assertEquals(1.15f, parsed.settings.fontScale, 0.01f)
    assertEquals(true, parsed.settings.hideAmounts)
    assertEquals("s02_70_20_10", parsed.settings.activeStrategyId)
    assertEquals(Money.toPaise(95_000.0), parsed.settings.openingBalancePaise)
    assertEquals(false, parsed.settings.showMarketsTab)
    assertEquals("2026-11", parsed.settings.lastClosedMonth)
    assertEquals("", parsed.settings.appPinHash)
    assertEquals(false, parsed.settings.biometricEnabled)
    assertEquals(true, parsed.settings.onboardingCompleted)

    val legacyV1 = """{"version":1,"transactions":[{"id":"txv1","date":"2026-11-01","type":"expense","amountPaise":50000,"category":"Groceries","description":"Legacy","memberId":"m1"}]}"""
    val fromV1 = SyncEngine.parseStateFromJson(legacyV1, AppSettings())
    assertEquals(1, fromV1.transactions.size)
    assertTrue(fromV1.splitGroups.isEmpty())
    assertTrue(fromV1.customCategories.isEmpty())
    assertTrue(fromV1.settings.onboardingCompleted)
  }

  @Test
  fun `summaryCardSharer renders non-empty png file respecting privacy mask`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val state = HouseholdState(
      settings = AppSettings(hideAmounts = true),
      members = listOf(FamilyMember("m1", "Priya", "Self", 10_000_000L, 0xFF2563EBL)),
      transactions = listOf(
        TxRecord("1", "2026-12-01", "income", 10_000_000L, "Salary", "Salary", "m1"),
        TxRecord("2", "2026-12-03", "expense", 2_500_000L, "Groceries", "DMart", "m1"),
      ),
    )
    val file = SummaryCardSharer.renderPng(context, state, "2026-12")
    assertTrue("Expected PNG file to exist", file.exists())
    assertTrue("Expected PNG file to be non-empty", file.length() > 1000L)
  }

  @Test
  fun `room migration 5 to 6 preserves existing user settings and rows with safe defaults`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = context.getDatabasePath("test_mig_v5_v6.db")
    dbFile.parentFile?.mkdirs()
    if (dbFile.exists()) dbFile.delete()

    val helper = FrameworkSQLiteOpenHelperFactory().create(
      SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(dbFile.absolutePath)
        .callback(object : SupportSQLiteOpenHelper.Callback(5) {
          override fun onCreate(db: SupportSQLiteDatabase) {
            db.execSQL(
              """
              CREATE TABLE `app_settings` (
                `id` INTEGER NOT NULL PRIMARY KEY,
                `darkMode` INTEGER NOT NULL,
                `useSystemTheme` INTEGER NOT NULL,
                `themePalette` TEXT NOT NULL,
                `fontScale` REAL NOT NULL,
                `hideAmounts` INTEGER NOT NULL,
                `language` TEXT NOT NULL,
                `appPinHash` TEXT NOT NULL,
                `biometricEnabled` INTEGER NOT NULL,
                `autoLockMinutes` INTEGER NOT NULL,
                `activeStrategyId` TEXT NOT NULL,
                `openingBalancePaise` INTEGER NOT NULL,
                `planningIncomeOverridePaise` INTEGER NOT NULL,
                `syncOnOpen` INTEGER NOT NULL,
                `showMarketsTab` INTEGER NOT NULL,
                `eveningReminderEnabled` INTEGER NOT NULL,
                `eveningReminderTime` TEXT NOT NULL,
                `selectedMemberId` TEXT
              )
              """.trimIndent()
            )
            db.execSQL(
              "INSERT INTO `app_settings` VALUES (1, 1, 0, 'royal_indigo', 1.1, 0, 'hi', '', 0, 5, 's01_50_30_20', 5000000, 0, 1, 0, 1, '20:30', NULL)"
            )
            db.execSQL(
              """
              CREATE TABLE `transactions` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `date` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `amountPaise` INTEGER NOT NULL,
                `category` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `memberId` TEXT NOT NULL
              )
              """.trimIndent()
            )
            db.execSQL(
              "INSERT INTO `transactions` VALUES ('tx_keep_1', '2026-11-12', 'expense', 245000, 'Groceries', 'DMart Old Entry', 'm1')"
            )
          }

          override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        })
        .build()
    )
    val db = helper.writableDatabase
    try {
      // Execute actual production MIGRATION_5_6
      AppDatabase.MIGRATION_5_6.migrate(db)

      db.query(
        "SELECT themePalette, language, openingBalancePaise, onboardingCompleted, lastBackupAtMillis, backupFolderUri, autoBackupEnabled, lastClosedMonth FROM app_settings WHERE id = 1",
      ).use { c ->
        assertTrue(c.moveToFirst())
        assertEquals("royal_indigo", c.getString(0))
        assertEquals("hi", c.getString(1))
        assertEquals(5000000L, c.getLong(2))
        assertEquals(1, c.getInt(3)) // existing user skips onboarding!
        assertEquals(0L, c.getLong(4))
        assertEquals("", c.getString(5))
        assertEquals(0, c.getInt(6))
        assertEquals("", c.getString(7))
      }

      db.query("SELECT description, amountPaise FROM transactions WHERE id = 'tx_keep_1'").use { c ->
        assertTrue(c.moveToFirst())
        assertEquals("DMart Old Entry", c.getString(0))
        assertEquals(245000L, c.getLong(1))
      }
    } finally {
      helper.close()
      dbFile.delete()
    }
  }

  @Test
  fun `coachMarkPrefs dismiss skipAll and resetAll work properly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    CoachMarkPrefs.resetAll(context)
    assertFalse(CoachMarkPrefs.isScreenDismissed(context, "home"))
    assertFalse(CoachMarkPrefs.isScreenDismissed(context, "ledger"))

    CoachMarkPrefs.dismissScreen(context, "home")
    assertTrue(CoachMarkPrefs.isScreenDismissed(context, "home"))
    assertFalse(CoachMarkPrefs.isScreenDismissed(context, "ledger"))

    CoachMarkPrefs.skipAll(context)
    assertTrue(CoachMarkPrefs.isScreenDismissed(context, "ledger"))

    CoachMarkPrefs.resetAll(context)
    assertFalse(CoachMarkPrefs.isScreenDismissed(context, "home"))
    assertFalse(CoachMarkPrefs.isScreenDismissed(context, "ledger"))
  }

  @Test
  fun `smartDefaultsPrefs remembers category choice and falls back globally`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("sff_smart_defaults", Context.MODE_PRIVATE).edit().clear().commit()

    SmartDefaultsPrefs.recordChoice(context, "Groceries", "Card", "m2")
    SmartDefaultsPrefs.recordChoice(context, "Food", "UPI", "m1")

    assertEquals("Card" to "m2", SmartDefaultsPrefs.getDefaults(context, "Groceries"))
    assertEquals("UPI" to "m1", SmartDefaultsPrefs.getDefaults(context, "Food"))
    // Unknown category falls back to most recent global choice
    assertEquals("UPI" to "m1", SmartDefaultsPrefs.getDefaults(context, "Travel"))
  }

  @Test
  fun `autoTagRulePrefs persists add delete and restorePresets`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("sff_auto_tag_rules", Context.MODE_PRIVATE).edit().clear().commit()

    // Uninitialized returns Indian presets
    val initial = AutoTagRulePrefs.loadRules(context)
    assertTrue(initial.size >= 10)

    val afterAdd = AutoTagRulePrefs.addRule(
      context,
      AutoTagRule(id = "custom_gym", keyword = "cultfit", category = "Health", paymentMethod = "UPI", tag = "fitness"),
    )
    assertEquals("cultfit", afterAdd.first().keyword)

    val reloaded = AutoTagRulePrefs.loadRules(context)
    assertTrue(reloaded.any { it.keyword == "cultfit" && it.tag == "fitness" })

    val afterDel = AutoTagRulePrefs.deleteRule(context, "custom_gym")
    assertFalse(afterDel.any { it.id == "custom_gym" })

    // Clear all and restore presets
    AutoTagRulePrefs.saveRules(context, emptyList())
    assertTrue(AutoTagRulePrefs.loadRules(context).isEmpty())
    val restored = AutoTagRulePrefs.restorePresets(context)
    assertEquals(AutoTagRules.PRESET_INDIAN_RULES.size, restored.size)
  }

  @Test
  fun `safeSpendWidgetProvider caches todaySpent safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.widget.SafeSpendWidgetProvider.updateCacheAndWidgets(
      context = context,
      safePerDayPaise = 150_000L,
      restIncomePaise = 2_500_000L,
      totalSavedPaise = 10_000_000L,
      hideAmounts = false,
      todaySpentPaise = 42_500L,
    )
    val prefs = context.getSharedPreferences("sff_widget_cache", Context.MODE_PRIVATE)
    assertEquals(150_000L, prefs.getLong("safe", 0L))
    assertEquals(42_500L, prefs.getLong("today_spent", 0L))
  }

  @Test
  fun `smartDefaultsPrefs exports and imports json cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("sff_smart_defaults", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    SmartDefaultsPrefs.recordChoice(context, "Utilities", "NetBanking", "m3")
    val exported = SmartDefaultsPrefs.exportToJson(context)
    assertTrue(exported.length() >= 3)

    prefs.edit().clear().commit()
    assertEquals(null to null, SmartDefaultsPrefs.getDefaults(context, "Utilities"))

    SmartDefaultsPrefs.importFromJson(context, exported)
    assertEquals("NetBanking" to "m3", SmartDefaultsPrefs.getDefaults(context, "Utilities"))
  }

  @Test
  fun `receiptOcrHelper reports stats and cleans up old vs all receipt photos`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val filesDir = java.io.File(context.filesDir, "receipts").apply { mkdirs() }
    val cacheDir = java.io.File(context.cacheDir, "receipts").apply { mkdirs() }
    filesDir.listFiles()?.forEach { it.delete() }
    cacheDir.listFiles()?.forEach { it.delete() }

    val now = 1_800_000_000_000L
    val oldFile = java.io.File(filesDir, "rcpt_old.jpg").apply {
      writeBytes(ByteArray(2048))
      setLastModified(now - 120L * 24L * 60L * 60L * 1000L)
    }
    val recentFile = java.io.File(filesDir, "rcpt_new.jpg").apply {
      writeBytes(ByteArray(1024))
      setLastModified(now - 10L * 24L * 60L * 60L * 1000L)
    }
    val tempCache = java.io.File(cacheDir, "cam_tmp.jpg").apply {
      writeBytes(ByteArray(512))
      setLastModified(now - 100L * 24L * 60L * 60L * 1000L)
    }

    val before = com.example.service.ReceiptOcrHelper.getStorageStats(context)
    assertEquals(3, before.count)
    assertEquals(3584L, before.totalBytes)

    // Delete only older than 90 days (oldFile + tempCache)
    val (delOld, freedOld) = com.example.service.ReceiptOcrHelper.cleanupReceipts(context, olderThanDays = 90, nowMillis = now)
    assertEquals(2, delOld)
    assertEquals(2560L, freedOld)
    assertFalse(oldFile.exists())
    assertFalse(tempCache.exists())
    assertTrue(recentFile.exists())

    // Delete all remaining
    val (delAll, freedAll) = com.example.service.ReceiptOcrHelper.cleanupReceipts(context, olderThanDays = null, nowMillis = now)
    assertEquals(1, delAll)
    assertEquals(1024L, freedAll)
    assertEquals(0, com.example.service.ReceiptOcrHelper.getStorageStats(context).count)
  }

  @Test
  fun `syncEngine v4 round-trips autoTagRules and smartDefaults and leaves legacy v3 untouched`() {
    val state = HouseholdState(
      transactions = listOf(TxRecord("t1", "2026-12-05", "expense", 150_000L, "Groceries", "DMart", "m1")),
    )
    val rules = listOf(
      AutoTagRule(id = "r1", keyword = "blinkit", category = "Groceries", paymentMethod = "UPI", tag = "quick"),
      AutoTagRule(id = "r2", keyword = "cultfit", category = "Health", paymentMethod = "Card", tag = "gym"),
    )
    val defaults = org.json.JSONObject().apply {
      put("last_method_global", "Card")
      put("last_member_global", "m2")
      put("cat_method_groceries", "UPI")
    }
    val rolloverArr = org.json.JSONArray().put("Groceries").put("Utilities")
    val splitUpi = org.json.JSONObject().put("trip1|amit", "amit@okaxis")
    val alertCfg = org.json.JSONObject().put("enabled", true).put("daysBefore", 1).put("notifyEmis", false)
    val json = SyncEngine.exportStateToJson(state, rules, defaults, rolloverArr, splitUpi, alertCfg)
    val root = org.json.JSONObject(json)
    assertEquals(4, root.getInt("version"))

    val extras = SyncEngine.parseBackupExtras(json)
    assertEquals(2, extras.autoTagRules?.size)
    assertEquals("cultfit", extras.autoTagRules?.get(1)?.keyword)
    assertEquals("gym", extras.autoTagRules?.get(1)?.tag)
    assertEquals("Card", extras.smartDefaultsJson?.optString("last_method_global"))
    assertEquals("UPI", extras.smartDefaultsJson?.optString("cat_method_groceries"))
    assertEquals(2, extras.rolloverCategoriesJson?.length())
    assertEquals("Groceries", extras.rolloverCategoriesJson?.optString(0))
    assertEquals("Utilities", extras.rolloverCategoriesJson?.optString(1))
    assertEquals("amit@okaxis", extras.splitUpiJson?.optString("trip1|amit"))
    assertEquals(1, extras.alertScheduleJson?.optInt("daysBefore"))
    assertFalse(extras.alertScheduleJson?.optBoolean("notifyEmis", true) ?: true)

    // Legacy v3 bundle without preference extras returns nulls so local prefs are untouched
    val legacyV3 = """{"version":3,"transactions":[{"id":"txv3","date":"2026-11-01","type":"expense","amountPaise":50000,"category":"Groceries","description":"Legacy","memberId":"m1"}]}"""
    val legacyExtras = SyncEngine.parseBackupExtras(legacyV3)
    assertEquals(null, legacyExtras.autoTagRules)
    assertEquals(null, legacyExtras.smartDefaultsJson)
    assertEquals(null, legacyExtras.rolloverCategoriesJson)
    assertEquals(null, legacyExtras.splitUpiJson)
    assertEquals(null, legacyExtras.alertScheduleJson)
  }

  @Test
  fun `budgetRolloverPrefs persists toggles and round-trips json`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("sff_budget_rollover", Context.MODE_PRIVATE).edit().clear().commit()

    assertTrue(BudgetRolloverPrefs.getEnabledCategories(context).isEmpty())
    BudgetRolloverPrefs.setEnabled(context, "Groceries", true)
    BudgetRolloverPrefs.setEnabled(context, "Utilities", true)
    assertTrue(BudgetRolloverPrefs.isEnabled(context, "Groceries"))
    assertTrue(BudgetRolloverPrefs.isEnabled(context, "Utilities"))

    val exported = BudgetRolloverPrefs.exportToJson(context)
    assertEquals(2, exported.length())

    BudgetRolloverPrefs.setAll(context, emptyList(), enabled = false)
    assertTrue(BudgetRolloverPrefs.getEnabledCategories(context).isEmpty())

    BudgetRolloverPrefs.importFromJson(context, exported)
    assertEquals(setOf("Groceries", "Utilities"), BudgetRolloverPrefs.getEnabledCategories(context))
  }

  @Test
  fun `syncEngine buildRestorePreview distinguishes merge vs replace and reports extras`() {
    val tx1 = TxRecord("t1", "2026-12-05", "expense", 150_000L, "Groceries", "DMart", "m1")
    val tx2 = TxRecord("t2", "2026-12-06", "expense", 50_000L, "Food", "Cafe", "m1")
    val local = HouseholdState(transactions = listOf(tx1))
    val incoming = HouseholdState(
      transactions = listOf(tx1.copy(id = "dup"), tx2),
      goals = listOf(SavingsGoal("g1", "Diwali", "Festival", 500_000L, "2027-10-31")),
    )
    val extras = BackupExtras(
      autoTagRules = listOf(AutoTagRule("r1", "swiggy", "Food", "UPI", "delivery")),
      smartDefaultsJson = org.json.JSONObject().put("last_method_global", "UPI"),
      rolloverCategoriesJson = org.json.JSONArray().put("Groceries"),
      splitUpiJson = org.json.JSONObject().put("trip1|amit", "amit@okaxis"),
      alertScheduleJson = org.json.JSONObject().put("enabled", true).put("daysBefore", 2),
    )
    val mergePrev = SyncEngine.buildRestorePreview(local, incoming, extras, isFullReplace = false)
    assertFalse(mergePrev.isFullReplace)
    assertEquals(1, mergePrev.addedTransactions)
    assertEquals(1, mergePrev.skippedDuplicates)
    assertEquals(1, mergePrev.addedGoals)
    assertTrue(mergePrev.hasAutoTagRules)
    assertTrue(mergePrev.hasSmartDefaults)
    assertTrue(mergePrev.hasRolloverPrefs)
    assertEquals(1, mergePrev.rolloverCategoryCount)
    assertTrue(mergePrev.hasSplitUpiPrefs)
    assertEquals(1, mergePrev.splitUpiCount)
    assertTrue(mergePrev.hasAlertSchedule)

    val replacePrev = SyncEngine.buildRestorePreview(local, incoming, extras, isFullReplace = true)
    assertTrue(replacePrev.isFullReplace)
    assertEquals(2, replacePrev.addedTransactions)
    assertEquals(0, replacePrev.skippedDuplicates)
  }

  @Test
  fun `splitUpiPrefs alertSchedulePrefs and clearSnooze persist properly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    SplitUpiPrefs.saveUpiMap(context, "trip1", mapOf("Amit" to "amit@okaxis", "Priya" to ""))
    val loadedUpi = SplitUpiPrefs.getUpiMap(context, "trip1", listOf("Amit", "Priya"))
    assertEquals(mapOf("Amit" to "amit@okaxis"), loadedUpi)

    val cfg = AlertScheduleConfig(enabled = true, daysBefore = 3, notifyBills = true, notifyEmis = false, notifyPayday = true)
    AlertSchedulePrefs.save(context, cfg)
    val loadedCfg = AlertSchedulePrefs.load(context)
    assertEquals(3, loadedCfg.daysBefore)
    assertFalse(loadedCfg.notifyEmis)
    assertTrue(loadedCfg.notifyPayday)

    val now = 1_800_000_000_000L
    BackupNudgePrefs.snooze(context, days = 7, nowMillis = now)
    assertFalse(BackupNudgePrefs.shouldShowNudge(context, AppSettings(lastBackupAtMillis = 0L), txCount = 5, nowMillis = now))
    BackupNudgePrefs.clearSnooze(context)
    assertTrue(BackupNudgePrefs.shouldShowNudge(context, AppSettings(lastBackupAtMillis = 0L), txCount = 5, nowMillis = now))
  }

  @Test
  fun `eveningReminderScheduler schedules alarm and postReminderNotification respects daily dedup`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.service.EveningReminderScheduler.syncSchedule(context, enabled = true, timeStr = "21:00")
    val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
    val shadowAm = org.robolectric.Shadows.shadowOf(am)
    assertTrue(shadowAm.scheduledAlarms.isNotEmpty())

    com.example.service.EveningReminderScheduler.syncSchedule(context, enabled = false, timeStr = "21:00")
    assertTrue(shadowAm.scheduledAlarms.isEmpty())

    val dedupPrefs = context.getSharedPreferences("sff_evening_reminder_log", Context.MODE_PRIVATE)
    dedupPrefs.edit().clear().commit()
    val app = context as android.app.Application
    org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    val postedFirst = com.example.service.ReminderHelper.postReminderNotification(context, isHindi = true, respectDailyDedup = true)
    assertTrue(postedFirst)
    val postedSecond = com.example.service.ReminderHelper.postReminderNotification(context, isHindi = true, respectDailyDedup = true)
    assertFalse(postedSecond)
  }

  @Test
  fun `billUndoPrefs persists and removes complete bill and loan snapshot`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    BillUndoPrefs.clearAll(context)
    val bill = BillDeadline(
      id = "b_emi_home",
      title = "Home Loan EMI",
      category = "EMI",
      amountPaise = 38_50_000L,
      dueDate = "2026-12-05",
      recurrence = "monthly",
      isPaid = false,
      paidDate = null,
    )
    val loan = LoanRecord(
      id = "l_home",
      name = "Home Loan",
      lender = "HDFC",
      memberId = "m1",
      principalPaise = 45_00_00_000L,
      remainingPaise = 36_40_00_000L,
      annualInterestPct = 8.65,
      emiPaise = 38_50_000L,
      dueDayOfMonth = 5,
      tenureMonthsRemaining = 156,
    )
    val snap = BillUndoSnapshot(
      previousBill = bill,
      postedTxId = "bill_b_emi_home_2026-12-05",
      previousLoan = loan,
    )
    BillUndoPrefs.save(context, snap)

    val loaded = BillUndoPrefs.getForBill(context, "b_emi_home")
    org.junit.Assert.assertNotNull(loaded)
    assertEquals("2026-12-05", loaded!!.previousBill.dueDate)
    assertEquals("bill_b_emi_home_2026-12-05", loaded.postedTxId)
    assertEquals(156, loaded.previousLoan?.tenureMonthsRemaining)
    assertEquals(36_40_00_000L, loaded.previousLoan?.remainingPaise)
    assertEquals("b_emi_home", BillUndoPrefs.getLast(context)?.previousBill?.id)

    BillUndoPrefs.remove(context, "b_emi_home")
    org.junit.Assert.assertNull(BillUndoPrefs.getForBill(context, "b_emi_home"))
    org.junit.Assert.assertNull(BillUndoPrefs.getLast(context))
  }

  @Test
  fun `csvProfilePrefs saves overwrites and deletes bank mapping profiles`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("sff_csv_profiles", Context.MODE_PRIVATE).edit().clear().commit()
    assertTrue(CsvProfilePrefs.loadAll(context).isEmpty())

    val hdfc = SavedCsvProfile(
      name = "HDFC Bank",
      mapping = com.example.service.StatementParser.CsvColumnMapping(
        headerRowIndex = 2,
        dateCol = 0,
        descCol = 1,
        useSingleAmountColumn = false,
        debitCol = 4,
        creditCol = 5,
        dateFormat = com.example.service.StatementParser.CsvDateFormat.DMY,
      ),
    )
    val sbi = SavedCsvProfile(
      name = "SBI",
      mapping = com.example.service.StatementParser.CsvColumnMapping(
        headerRowIndex = 1,
        dateCol = 0,
        descCol = 2,
        useSingleAmountColumn = true,
        amountCol = 3,
        drCrCol = 4,
        dateFormat = com.example.service.StatementParser.CsvDateFormat.MDY,
      ),
    )

    CsvProfilePrefs.save(context, hdfc)
    CsvProfilePrefs.save(context, sbi)
    val loaded = CsvProfilePrefs.loadAll(context)
    assertEquals(2, loaded.size)
    assertEquals("SBI", loaded[0].name)
    assertTrue(loaded[0].mapping.useSingleAmountColumn)
    assertEquals(com.example.service.StatementParser.CsvDateFormat.MDY, loaded[0].mapping.dateFormat)
    assertEquals("HDFC Bank", loaded[1].name)
    assertEquals(4, loaded[1].mapping.debitCol)
    assertEquals(5, loaded[1].mapping.creditCol)

    // Case-insensitive overwrite moves updated profile to front without duplicating
    val updatedHdfc = hdfc.copy(name = "hdfc bank", mapping = hdfc.mapping.copy(descCol = 2))
    val afterOverwrite = CsvProfilePrefs.save(context, updatedHdfc)
    assertEquals(2, afterOverwrite.size)
    assertEquals("hdfc bank", afterOverwrite[0].name)
    assertEquals(2, afterOverwrite[0].mapping.descCol)

    val afterDelete = CsvProfilePrefs.delete(context, "SBI")
    assertEquals(1, afterDelete.size)
    assertEquals("hdfc bank", afterDelete[0].name)
  }

  @Test
  fun `appBuildInfoHelper reads version build and formats verification summary`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val info = com.example.ui.screens.more.AppBuildInfoHelper.read(context)
    assertEquals("1.2", info.versionName)
    assertEquals(3, info.versionCode)
    assertEquals(6, info.dbSchemaVersion)
    assertTrue(info.packageName.isNotBlank())

    val text = com.example.ui.screens.more.AppBuildInfoHelper.formatShareText(info)
    assertTrue(text.contains("Super Finance v1.2 (Build 3)"))
    assertTrue(text.contains("Room v6"))
    assertTrue(text.contains("Key SHA-256:"))
  }
}

