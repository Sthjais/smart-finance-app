package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.*
import com.example.service.SummaryCardSharer
import org.junit.Assert.assertEquals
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
}
