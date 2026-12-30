package com.example

import com.example.domain.*
import com.example.service.StatementParser
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class FinanceCoreUnitTest {

    @Test
    fun cashFlowEquationAndTransferIsolation() {
        val txs = listOf(
            TxRecord("1", "2026-12-01", "income", Money.toPaise(100_000.0), "Salary", "Salary", "m1"),
            TxRecord("2", "2026-12-05", "expense", Money.toPaise(30_000.0), "Groceries", "DMart", "m1"),
            TxRecord("3", "2026-12-06", "saving", Money.toPaise(20_000.0), "SIP", "Nifty SIP", "m1"),
            TxRecord("4", "2026-12-07", "debt_payment", Money.toPaise(15_000.0), "Home Loan EMI", "EMI", "m1"),
            // Internal transfer MUST NEVER change income/expense/savings/closing!
            TxRecord("5", "2026-12-08", "transfer", Money.toPaise(25_000.0), "Internal Transfer", "Allowance", "m1", toMemberId = "m2"),
        )
        val cf = AccountingEngine.calculateMonthlyCashFlow(
            transactions = txs,
            yearMonth = "2026-12",
            openingBalancePaise = Money.toPaise(50_000.0),
            planningIncomeOverridePaise = 0L,
            expectedMonthlyIncomePaise = Money.toPaise(100_000.0),
            today = LocalDate.of(2026, 12, 10),
        )
        assertEquals(Money.toPaise(100_000.0), cf.incomePaise)
        assertEquals(Money.toPaise(30_000.0), cf.expensePaise)
        assertEquals(Money.toPaise(20_000.0), cf.savingsPaise)
        assertEquals(Money.toPaise(15_000.0), cf.debtPaymentPaise)
        assertEquals(Money.toPaise(25_000.0), cf.transferVolumePaise)
        // Closing = 50k + 100k - 30k - 20k - 15k = 85k
        assertEquals(Money.toPaise(85_000.0), cf.closingBalancePaise)
    }

    @Test
    fun fy2025_26NewRegimeRebateUpTo12L() {
        // Gross ₹12,75,000 - ₹75,000 std ded = ₹12,00,000 taxable -> ₹0 tax under New Regime 87A rebate
        val res = Calculators.compareTaxRegimes(grossAnnualIncomePaise = Money.toPaise(12_75_000.0))
        assertEquals(Money.toPaise(12_00_000.0), res.newRegimeTaxablePaise)
        assertEquals(0L, res.newRegimeTaxPaise)
        assertEquals("New", res.recommendedRegime)
    }

    @Test
    fun privacyMaskHidesAllAmounts() {
        assertEquals(Money.MASKED, Money.formatINR(Money.toPaise(123_456.0), hideAmounts = true))
        assertEquals(Money.MASKED, Money.formatINRCompact(Money.toPaise(12_50_000.0), hideAmounts = true))
        assertEquals("₹1,23,456", Money.formatINR(Money.toPaise(123_456.0), hideAmounts = false))
    }

    @Test
    fun smsParserExtractsIndianMerchantAndDuplicateFlags() {
        val existing = listOf(
            TxRecord("e1", "2026-12-12", "expense", Money.toPaise(1450.0), "Groceries", "DMart Retail", "m1")
        )
        val sms = "Dear Customer, Rs.1,450.00 debited from A/c XX1234 via UPI to DMart Retail on 12-12-2026."
        val parsed = StatementParser.parseSmsBlock(sms, existing)
        assertEquals(1, parsed.size)
        assertEquals(Money.toPaise(1450.0), parsed[0].amountPaise)
        assertEquals("Groceries", parsed[0].category)
        assertEquals("UPI", parsed[0].paymentMethod)
        assertTrue(parsed[0].isDuplicate)
    }

    @Test
    fun conflictFreeSyncSkipsIdenticalFingerprintDuplicates() {
        val tx = TxRecord("t1", "2026-12-10", "expense", Money.toPaise(500.0), "Dining & Food", "Cafe", "m1")
        val newTx = TxRecord("t2", "2026-12-11", "income", Money.toPaise(2500.0), "Freelance", "Design", "m1")
        val local = HouseholdState(transactions = listOf(tx))
        val incoming = HouseholdState(transactions = listOf(tx.copy(id = "different_id"), newTx))
        val report = SyncEngine.mergeStates(local, incoming)
        assertEquals(1, report.addedTransactions)
        assertEquals(1, report.skippedDuplicates)
        assertEquals(2, report.mergedState.transactions.size)
    }

    @Test
    fun allTwentyFourStrategiesPresent() {
        assertEquals(24, StrategyEngine.ALL_STRATEGIES.size)
        assertEquals(10, StrategyEngine.ALL_STRATEGIES.count { it.group == "Budget Allocation" })
        assertEquals(10, StrategyEngine.ALL_STRATEGIES.count { it.group == "Savings" })
        assertEquals(4, StrategyEngine.ALL_STRATEGIES.count { it.group == "Debt" })
    }

    @Test
    fun advanceRecurringBillDueDate() {
        assertEquals("2027-01-15", AccountingEngine.advanceDueDate("2026-12-15", "monthly"))
        assertEquals("2027-03-15", AccountingEngine.advanceDueDate("2026-12-15", "quarterly"))
        assertEquals("2027-12-15", AccountingEngine.advanceDueDate("2026-12-15", "yearly"))
    }

    @Test
    fun periodAnalyticsFinancialYearIsolatesAprilToMarchAndTransfers() {
        val txs = listOf(
            TxRecord("a1", "2025-03-31", "income", Money.toPaise(50_000.0), "Salary", "Mar25", "m1"),
            TxRecord("a2", "2025-04-01", "income", Money.toPaise(100_000.0), "Salary", "Apr25", "m1"),
            TxRecord("a3", "2026-03-31", "expense", Money.toPaise(40_000.0), "Groceries", "Mar26", "m1"),
            TxRecord("a4", "2026-01-10", "saving", Money.toPaise(25_000.0), "PPF", "PPF", "m1"),
            TxRecord("a5", "2026-02-15", "transfer", Money.toPaise(90_000.0), "Transfer", "Internal", "m1", toMemberId = "m2"),
            TxRecord("a6", "2026-04-01", "income", Money.toPaise(120_000.0), "Salary", "Apr26", "m1"),
        )
        val fy25 = PeriodAnalytics.summarizeFinancialYear(txs, 2025)
        assertEquals("FY 2025-26", fy25.label)
        assertEquals(Money.toPaise(100_000.0), fy25.incomePaise)
        assertEquals(Money.toPaise(40_000.0), fy25.expensePaise)
        assertEquals(Money.toPaise(25_000.0), fy25.savingsPaise)
        assertEquals(Money.toPaise(35_000.0), fy25.netCashFlowPaise)
        assertEquals(25.0, fy25.savingsRatePct, 0.01)

        val fy26 = PeriodAnalytics.summarizeFinancialYear(txs, 2026)
        assertEquals("FY 2026-27", fy26.label)
        assertEquals(Money.toPaise(120_000.0), fy26.incomePaise)
    }

    @Test
    fun categoryBudgetStatusesFlagsOverAndNearLimit() {
        val txs = listOf(
            TxRecord("1", "2026-12-02", "expense", Money.toPaise(12_500.0), "Groceries", "DMart", "m1"),
            TxRecord("2", "2026-12-05", "expense", Money.toPaise(4_200.0), "Dining & Food", "Cafe", "m1"),
            TxRecord("3", "2026-12-06", "expense", Money.toPaise(2_000.0), "Utilities", "Power", "m1"),
        )
        val budgets = listOf(
            CategoryBudget("Groceries", Money.toPaise(10_000.0)),      // 125% -> OVER
            CategoryBudget("Dining & Food", Money.toPaise(5_000.0)),   // 84% -> NEAR
            CategoryBudget("Utilities", Money.toPaise(5_000.0)),       // 40% -> OK
        )
        val statuses = PeriodAnalytics.categoryBudgetStatuses(txs, budgets, "2026-12")
        assertEquals(3, statuses.size)
        assertEquals("Groceries", statuses[0].category)
        assertTrue(statuses[0].isOverBudget)
        assertFalse(statuses[0].isNearLimit)
        assertEquals("Dining & Food", statuses[1].category)
        assertFalse(statuses[1].isOverBudget)
        assertTrue(statuses[1].isNearLimit)
        assertEquals("Utilities", statuses[2].category)
        assertFalse(statuses[2].isOverBudget)
        assertFalse(statuses[2].isNearLimit)
    }

    @Test
    fun healthScoreRewardsHighSavingsAndLowDebt() {
        val strong = com.example.ui.screens.home.computeHealthScore(
            incomePaise = Money.toPaise(150_000.0),
            expensePaise = Money.toPaise(50_000.0),
            savingsPaise = Money.toPaise(50_000.0),
            debtPaymentPaise = Money.toPaise(15_000.0),
            totalAssetsPaise = Money.toPaise(2_000_000.0),
            totalDebtPaise = Money.toPaise(200_000.0),
        )
        val strained = com.example.ui.screens.home.computeHealthScore(
            incomePaise = Money.toPaise(100_000.0),
            expensePaise = Money.toPaise(85_000.0),
            savingsPaise = Money.toPaise(2_000.0),
            debtPaymentPaise = Money.toPaise(50_000.0),
            totalAssetsPaise = Money.toPaise(200_000.0),
            totalDebtPaise = Money.toPaise(900_000.0),
        )
        assertTrue("Expected strong score >= 90, got $strong", strong >= 90)
        assertTrue("Expected strained score < strong", strained < strong)
    }
}
