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

    @Test
    fun voiceCommandParserExtractsExpenseIncomeAndPaymentMethod() {
        val grocery = VoiceCommandParser.parse("Spent 450 on groceries at DMart via UPI", "m1")
        assertNotNull(grocery)
        assertEquals(Money.toPaise(450.0), grocery!!.amountPaise)
        assertEquals("expense", grocery.type)
        assertEquals("Groceries", grocery.category)
        assertEquals("UPI", grocery.paymentMethod)

        val salary = VoiceCommandParser.parse("Received salary 85000", "m1")
        assertNotNull(salary)
        assertEquals(Money.toPaise(85_000.0), salary!!.amountPaise)
        assertEquals("income", salary.type)
        assertEquals("Salary", salary.category)

        val coffee = VoiceCommandParser.parse("Coffee 250 card", "m1")
        assertNotNull(coffee)
        assertEquals("Dining & Food", coffee!!.category)
        assertEquals("Card", coffee.paymentMethod)
        assertEquals(Money.toPaise(250.0), coffee.amountPaise)
    }

    @Test
    fun voiceCommandParserHandlesHindiAndHinglishCommands() {
        val chai = VoiceCommandParser.parse("Chai 20 rupey UPI", "m1")
        assertNotNull(chai)
        assertEquals(Money.toPaise(20.0), chai!!.amountPaise)
        assertEquals("expense", chai.type)
        assertEquals("Dining & Food", chai.category)
        assertEquals("UPI", chai.paymentMethod)

        val chaiDevanagari = VoiceCommandParser.parse("चाय 20 रुपये UPI", "m1")
        assertNotNull(chaiDevanagari)
        assertEquals(Money.toPaise(20.0), chaiDevanagari!!.amountPaise)
        assertEquals("expense", chaiDevanagari.type)
        assertEquals("Dining & Food", chaiDevanagari.category)
        assertEquals("UPI", chaiDevanagari.paymentMethod)

        val doodh = VoiceCommandParser.parse("दूध ६० रुपए कैश", "m1")
        assertNotNull(doodh)
        assertEquals(Money.toPaise(60.0), doodh!!.amountPaise)
        assertEquals("Groceries", doodh.category)
        assertEquals("Cash", doodh.paymentMethod)

        val auto = VoiceCommandParser.parse("Auto pachaas", "m1")
        assertNotNull(auto)
        assertEquals(Money.toPaise(50.0), auto!!.amountPaise)
        assertEquals("Transport & Fuel", auto.category)
        assertEquals("UPI", auto.paymentMethod)

        val tankha = VoiceCommandParser.parse("Tankha 80000", "m1")
        assertNotNull(tankha)
        assertEquals(Money.toPaise(80_000.0), tankha!!.amountPaise)
        assertEquals("income", tankha.type)
        assertEquals("Salary", tankha.category)

        val bachat = VoiceCommandParser.parse("Bachat 10000 SIP", "m1")
        assertNotNull(bachat)
        assertEquals(Money.toPaise(10_000.0), bachat!!.amountPaise)
        assertEquals("saving", bachat.type)
        assertEquals("Mutual Fund SIP", bachat.category)

        val emi = VoiceCommandParser.parse("Ghar ka EMI 25000", "m1")
        assertNotNull(emi)
        assertEquals(Money.toPaise(25_000.0), emi!!.amountPaise)
        assertEquals("debt_payment", emi.type)
        assertEquals("Home Loan EMI", emi.category)
    }

    @Test
    fun splitEngineEqualCustomPercentAndRemainderInvariance() {
        val group = SplitGroup(id = "g1", name = "Goa Tour", kind = "tour", participantsCsv = "Amit, Priya, Rahul")

        // ₹100.00 split 3 ways = 3334, 3333, 3333 (sum == 10000 paise)
        val equalExp = SplitExpense(
            id = "e1", groupId = "g1", title = "Cab", amountPaise = 10_000L,
            paidBy = "Amit", splitMode = "equal", participantsCsv = "Amit, Priya, Rahul", date = "2026-12-20",
        )
        val eqShares = SplitEngine.computeSharesForExpense(group.participants, equalExp)
        assertEquals(10_000L, eqShares.values.sum())
        assertEquals(3_334L, eqShares["Amit"])
        assertEquals(3_333L, eqShares["Priya"])
        assertEquals(3_333L, eqShares["Rahul"])

        // Custom rupee split
        val customExp = SplitExpense(
            id = "e2", groupId = "g1", title = "Dinner", amountPaise = 100_000L,
            paidBy = "Priya", splitMode = "custom", splitsSpec = "Amit:500,Priya:300,Rahul:200",
            participantsCsv = "Amit, Priya, Rahul", date = "2026-12-21",
        )
        val cuShares = SplitEngine.computeSharesForExpense(group.participants, customExp)
        assertEquals(50_000L, cuShares["Amit"])
        assertEquals(30_000L, cuShares["Priya"])
        assertEquals(20_000L, cuShares["Rahul"])

        // Percent split remainder invariance
        val pctExp = SplitExpense(
            id = "e3", groupId = "g1", title = "Hotel", amountPaise = 10_001L,
            paidBy = "Amit", splitMode = "percent", splitsSpec = "Amit:50,Priya:25,Rahul:25",
            participantsCsv = "Amit, Priya, Rahul", date = "2026-12-22",
        )
        val pctShares = SplitEngine.computeSharesForExpense(group.participants, pctExp)
        assertEquals(10_001L, pctShares.values.sum())
    }

    @Test
    fun splitEngineSimplifiesDebtsAndClearsWithSettlement() {
        val group = SplitGroup(id = "g1", name = "Manali Trip", kind = "tour", participantsCsv = "A, B, C")
        val expenses = listOf(
            SplitExpense("e1", "g1", "Stay", 300_000L, paidBy = "A", date = "2026-12-10"),
        )
        val summary = SplitEngine.summarizeGroup(group, expenses)
        assertEquals(300_000L, summary.totalSpendPaise)
        assertEquals(100_000L, summary.perPersonAvgPaise)
        assertEquals(2, summary.settlements.size)
        assertEquals(200_000L, summary.settlements.sumOf { it.amountPaise })

        val settled = expenses + listOf(
            SplitExpense("s1", "g1", "Settle", 100_000L, paidBy = "B", participantsCsv = "A", date = "2026-12-11", isSettlement = true),
            SplitExpense("s2", "g1", "Settle", 100_000L, paidBy = "C", participantsCsv = "A", date = "2026-12-11", isSettlement = true),
        )
        val afterSettle = SplitEngine.summarizeGroup(group, settled)
        assertTrue(afterSettle.settlements.isEmpty())
    }

    @Test
    fun sinkingFundTemplatesComputeMonthlyNeedAndAreValid() {
        assertTrue(SinkingFundTemplates.ALL.size >= 8)
        // ₹30,000 over 10 months = ₹3,000/month
        assertEquals(Money.toPaise(3_000.0), SinkingFundTemplates.monthlySaveNeededPaise(Money.toPaise(30_000.0), 10))
        // Rounding up on non-even division: 100 paise / 3 = 34 paise
        assertEquals(34L, SinkingFundTemplates.monthlySaveNeededPaise(100L, 3))
        assertEquals("2027-10-01", SinkingFundTemplates.suggestedTargetDate(10, LocalDate.of(2026, 12, 1)))
    }

    @Test
    fun appStringsHindiLocalizationAndFallbacks() {
        assertEquals("बिल स्प्लिट और ग्रुप टूर", AppStrings.tr("bill_split", "hi"))
        assertEquals("किराना / सब्जी", AppStrings.categoryLabel("Groceries", "hi"))
        assertEquals("Groceries", AppStrings.categoryLabel("Groceries", "en"))
        assertEquals("Custom Pet Care", AppStrings.categoryLabel("Custom Pet Care", "hi"))
        assertEquals("खर्च", AppStrings.txTypeLabel("expense", "hi"))
        assertEquals("Expenses", AppStrings.txTypeLabel("expense", "en"))
        assertEquals("unknown_key_xyz", AppStrings.tr("unknown_key_xyz", "hi"))
    }

    @Test
    fun txFingerprintDistinguishesPaymentMethodAndTags() {
        val base = TxRecord(
            id = "a", date = "2026-12-10", type = "expense", amountPaise = 20_000L,
            category = "Dining & Food", description = "Cafe", memberId = "m1",
            paymentMethod = "UPI", tags = "work",
        )
        val diffPayment = base.copy(id = "b", paymentMethod = "Cash")
        val diffTags = base.copy(id = "c", tags = "family")
        val exactSameMeta = base.copy(id = "d", paymentMethod = " upi ", tags = " Work ")

        assertNotEquals(base.fingerprint, diffPayment.fingerprint)
        assertNotEquals(base.fingerprint, diffTags.fingerprint)
        assertEquals(base.fingerprint, exactSameMeta.fingerprint)
    }

    @Test
    fun syncEngineMergeCoversAllNewV2Tables() {
        val incoming = HouseholdState(
            members = listOf(FamilyMember("m1", "Amit", "Self", Money.toPaise(100_000.0), 0xFF2563EBL)),
            transactions = listOf(TxRecord("t1", "2026-12-05", "expense", 150_000L, "Groceries", "DMart", "m1")),
            categoryBudgets = listOf(CategoryBudget("Groceries", 1_500_000L)),
            recurringSchedules = listOf(RecurringSchedule(id = "r1", title = "Rent", type = "expense", amountPaise = 2_500_000L, category = "Rent & Housing", memberId = "m1", paymentMethod = "UPI", dayOfMonth = 1)),
            netWorthSnapshots = listOf(NetWorthSnapshot("2026-12", 10_000_000L, 40_000_000L, 30_000_000L)),
            savedCalculations = listOf(SavedCalculation("sc1", "SIP", "10Y Plan", "₹15L")),
            insightStatuses = listOf(InsightStatus("ins1", "acknowledged")),
            customCategories = listOf(CustomCategory("cc1", "Pet Care", "expense")),
            splitGroups = listOf(SplitGroup("sg1", "Goa Trip", "tour", "Amit, Priya")),
            splitExpenses = listOf(SplitExpense("se1", "sg1", "Hotel", 600_000L, "Amit", date = "2026-12-10")),
        )
        val report = SyncEngine.mergeStates(HouseholdState(), incoming)
        assertEquals(1, report.addedTransactions)
        assertEquals(1, report.addedBudgets)
        assertEquals(1, report.addedCustomCategories)
        assertEquals(1, report.addedSplitGroups)
        assertEquals(1, report.addedSplitExpenses)
        assertEquals(1, report.mergedState.recurringSchedules.size)
        assertEquals(1, report.mergedState.netWorthSnapshots.size)
        assertEquals(1, report.mergedState.savedCalculations.size)
        assertEquals(1, report.mergedState.insightStatuses.size)
    }

    @Test
    fun subscriptionDetectorFindsRecurringBillsAndFlagsPriceHikes() {
        val txs = listOf(
            // Netflix increased from ₹649 -> ₹799 (+₹150, +23.1%) -> HIKE!
            TxRecord("n1", "2026-10-15", "expense", 64_900L, "Subscriptions", "Netflix", "m1"),
            TxRecord("n2", "2026-11-15", "expense", 64_900L, "Subscriptions", "Netflix", "m1"),
            TxRecord("n3", "2026-12-15", "expense", 79_900L, "Subscriptions", "Netflix", "m1"),
            // Broadband steady at ₹999 -> detected, no hike
            TxRecord("b1", "2026-11-05", "expense", 99_900L, "Utilities", "Jio Fiber", "m1"),
            TxRecord("b2", "2026-12-05", "expense", 99_900L, "Utilities", "Jio Fiber", "m1"),
            // One-time shopping -> ignored
            TxRecord("s1", "2026-12-08", "expense", 300_000L, "Shopping", "Jacket", "m1"),
        )
        val scan = SubscriptionDetector.scan(txs)
        assertEquals(2, scan.subscriptions.size)
        assertEquals(1, scan.hikeCount)
        assertEquals(79_900L + 99_900L, scan.totalMonthlyBurnPaise)
        val netflix = scan.subscriptions.first { it.title == "Netflix" }
        assertTrue(netflix.isPriceHike)
        assertEquals(15_000L, netflix.priceHikePaise)
        assertEquals(3, netflix.monthsSeen)
        val jio = scan.subscriptions.first { it.title == "Jio Fiber" }
        assertFalse(jio.isPriceHike)
    }

    @Test
    fun summaryCardDataComputesTopCategoriesAndSavingsRate() {
        val state = HouseholdState(
            members = listOf(FamilyMember("m1", "Priya", "Self", 10_000_000L, 0xFF2563EBL)),
            transactions = listOf(
                TxRecord("1", "2026-12-01", "income", 10_000_000L, "Salary", "Salary", "m1"),
                TxRecord("2", "2026-12-03", "expense", 2_500_000L, "Rent & Housing", "Rent", "m1"),
                TxRecord("3", "2026-12-05", "expense", 1_000_000L, "Groceries", "DMart", "m1"),
                TxRecord("4", "2026-12-06", "expense", 500_000L, "Dining & Food", "Cafe", "m1"),
                TxRecord("5", "2026-12-07", "expense", 200_000L, "Transport & Fuel", "Fuel", "m1"),
                TxRecord("6", "2026-12-08", "saving", 2_000_000L, "SIP", "Nifty SIP", "m1"),
                TxRecord("7", "2026-12-09", "debt_payment", 1_000_000L, "Car Loan EMI", "EMI", "m1"),
            ),
        )
        val card = com.example.service.SummaryCardSharer.buildCardData(state, "2026-12")
        assertEquals(10_000_000L, card.incomePaise)
        assertEquals(4_200_000L, card.expensePaise)
        assertEquals(2_000_000L, card.savingsPaise)
        assertEquals(1_000_000L, card.debtPaise)
        assertEquals(2_800_000L, card.netCashPaise)
        assertEquals(20.0, card.savingsRatePct, 0.01)
        assertEquals(3, card.topCategories.size)
        assertEquals("Rent & Housing", card.topCategories[0].first)
        assertEquals("Groceries", card.topCategories[1].first)
        assertEquals("Dining & Food", card.topCategories[2].first)
    }

    @Test
    fun safAutoBackupAgeWeeklyScheduleAndFyArchiveFilter() {
        val dayMs = 24L * 60L * 60L * 1000L
        val now = 100L * dayMs

        val never = com.example.service.SafAutoBackup.formatBackupAge(0L, now, "en")
        assertEquals("never", never.tier)

        val fresh = com.example.service.SafAutoBackup.formatBackupAge(now - 2L * dayMs, now, "en")
        assertEquals("fresh", fresh.tier)

        val warn = com.example.service.SafAutoBackup.formatBackupAge(now - 10L * dayMs, now, "en")
        assertEquals("warn", warn.tier)

        val overdue = com.example.service.SafAutoBackup.formatBackupAge(now - 20L * dayMs, now, "en")
        assertEquals("overdue", overdue.tier)

        val enabledStale = AppSettings(autoBackupEnabled = true, backupFolderUri = "content://tree/abc", lastBackupAtMillis = now - 8L * dayMs)
        assertTrue(com.example.service.SafAutoBackup.shouldRunWeeklyBackup(enabledStale, now))

        val enabledFresh = enabledStale.copy(lastBackupAtMillis = now - 3L * dayMs)
        assertFalse(com.example.service.SafAutoBackup.shouldRunWeeklyBackup(enabledFresh, now))

        val txs = listOf(
            TxRecord("a", "2025-03-31", "expense", 100L, "Other", "PrevFY", "m1"),
            TxRecord("b", "2025-04-01", "expense", 200L, "Other", "StartFY", "m1"),
            TxRecord("c", "2026-03-31", "expense", 300L, "Other", "EndFY", "m1"),
            TxRecord("d", "2026-04-01", "expense", 400L, "Other", "NextFY", "m1"),
        )
        val fy25 = com.example.service.SafAutoBackup.filterForFinancialYear(txs, 2025)
        assertEquals(listOf("b", "c"), fy25.map { it.id })
        assertEquals("SFF_Archive_FY_2025-26.json", com.example.service.SafAutoBackup.fyFileName(2025))
    }

    @Test
    fun lumpSumLoanPrepaymentReducesBalanceTenureAndInterest() {
        val loan = LoanRecord(
            id = "l1", name = "Home Loan", lender = "SBI", memberId = "m1",
            principalPaise = Money.toPaise(20_00_000.0),
            remainingPaise = Money.toPaise(15_00_000.0),
            annualInterestPct = 9.0,
            emiPaise = Money.toPaise(20_000.0),
            dueDayOfMonth = 5,
            tenureMonthsRemaining = 115,
        )
        val impact = Calculators.calculateLumpSumPrepaymentImpact(loan, Money.toPaise(2_00_000.0))
        assertEquals(Money.toPaise(13_00_000.0), impact.newBalancePaise)
        assertTrue("Expected months saved > 0, got ${impact.monthsSaved}", impact.monthsSaved > 0)
        assertTrue("Expected interest saved > ₹2,00,000, got ${impact.interestSavedPaise}", impact.interestSavedPaise > Money.toPaise(2_00_000.0))

        // Full payoff edge case
        val payoff = Calculators.calculateLumpSumPrepaymentImpact(loan, Money.toPaise(20_00_000.0))
        assertEquals(0L, payoff.newBalancePaise)
        assertEquals(0, payoff.newTenureMonths)
        assertTrue(payoff.monthsSaved > 0)
    }

    @Test
    fun superFinanceRenameThemesAndMoneyScoreBreakdown() {
        assertEquals("Super Finance", AppStrings.tr("app_title", "en"))
        assertEquals("सुपर फाइनेंस", AppStrings.tr("app_title", "hi"))
        assertEquals(6, com.example.ui.theme.AVAILABLE_THEME_PALETTES.size)
        assertTrue(com.example.ui.theme.AVAILABLE_THEME_PALETTES.any { it.id == com.example.ui.theme.ThemePaletteIds.GLASS })

        val breakdown = com.example.ui.screens.home.computeMoneyScoreBreakdown(
            incomePaise = Money.toPaise(100_000.0),
            expensePaise = Money.toPaise(45_000.0),
            savingsPaise = Money.toPaise(25_000.0),
            debtPaymentPaise = Money.toPaise(15_000.0),
            totalAssetsPaise = Money.toPaise(10_00_000.0),
            totalDebtPaise = Money.toPaise(2_00_000.0),
        )
        assertEquals(100, breakdown.totalScore)
        assertEquals(
            breakdown.totalScore,
            com.example.ui.screens.home.computeHealthScore(
                incomePaise = Money.toPaise(100_000.0),
                expensePaise = Money.toPaise(45_000.0),
                savingsPaise = Money.toPaise(25_000.0),
                debtPaymentPaise = Money.toPaise(15_000.0),
                totalAssetsPaise = Money.toPaise(10_00_000.0),
                totalDebtPaise = Money.toPaise(2_00_000.0),
            ),
        )
        assertEquals(25, breakdown.savingsPts)
        assertEquals(15, breakdown.emiPts)
        assertEquals(10, breakdown.spendPts)
        assertEquals(10, breakdown.debtAssetPts)
    }

    @Test
    fun cashflowForecastAndGlobalSearchWorkAccurately() {
        // Default fresh installs use cleaner 5-tab bar
        assertFalse(AppSettings().showMarketsTab)

        // Cashflow forecast deducts unpaid bills + unsynced recurring outflows without double-counting matching title
        val bills = listOf(
            BillDeadline("b1", "Home Loan EMI", "EMI", Money.toPaise(25_000.0), "2026-12-28", "monthly", isPaid = false),
            BillDeadline("b2", "Paid Bill", "Utility", Money.toPaise(5_000.0), "2026-12-10", "monthly", isPaid = true),
            BillDeadline("b3", "Next Month Bill", "Utility", Money.toPaise(8_000.0), "2027-01-05", "monthly", isPaid = false),
        )
        val recs = listOf(
            RecurringSchedule("r1", "home loan emi", "debt_payment", Money.toPaise(25_000.0), "Home Loan EMI", "m1", "Auto-Debit", 28, lastSyncedMonth = ""),
            RecurringSchedule("r2", "Society Maintenance", "expense", Money.toPaise(3_500.0), "Utilities", "m1", "UPI", 5, lastSyncedMonth = ""),
            RecurringSchedule("r3", "Salary", "income", Money.toPaise(80_000.0), "Salary", "m1", "NetBanking", 1, lastSyncedMonth = ""),
        )
        val fc = PeriodAnalytics.calculateCashflowForecast(
            currentClosingPaise = Money.toPaise(100_000.0),
            billDeadlines = bills,
            recurringSchedules = recs,
            yearMonth = "2026-12",
        )
        assertEquals(Money.toPaise(25_000.0), fc.pendingBillsPaise)
        assertEquals(Money.toPaise(3_500.0), fc.pendingRecurringPaise)
        assertEquals(2, fc.pendingCount)
        assertEquals(Money.toPaise(71_500.0), fc.projectedClosingPaise)

        // Global search matches across Transactions, Bills, Loans, Goals & Split Expenses
        val state = HouseholdState(
            transactions = listOf(TxRecord("t1", "2026-12-08", "expense", 150_000L, "Groceries", "Goa Snacks", "m1")),
            billDeadlines = listOf(BillDeadline("b1", "Goa Flight Insurance", "Insurance", 99_900L, "2026-12-20", "once")),
            loans = listOf(LoanRecord("l1", "Goa Resort Loan", "HDFC", "m1", 500_000L, 250_000L, 10.0, 20_000L, 5, 13)),
            goals = listOf(SavingsGoal("g1", "Goa Family Trip", "Vacation", 5_000_000L, "2027-03-01")),
            splitExpenses = listOf(SplitExpense("se1", "sg1", "Goa Hotel", 600_000L, "Amit", date = "2026-12-10")),
        )
        val hits = GlobalSearchEngine.search(state, "goa")
        assertEquals(5, hits.size)
        assertEquals(
            setOf(
                GlobalSearchKind.TRANSACTION,
                GlobalSearchKind.BILL,
                GlobalSearchKind.LOAN,
                GlobalSearchKind.GOAL,
                GlobalSearchKind.SPLIT_EXPENSE,
            ),
            hits.map { it.kind }.toSet(),
        )
    }

    @Test
    fun dateDisplayFormatRoundTripsIsoAndDdMmYyyySafely() {
        assertEquals("25-12-2026", DateDisplayFormat.toDisplay("2026-12-25"))
        assertEquals("25-12-2026", DateDisplayFormat.toDisplay("25-12-2026"))
        assertEquals("2026-12-25", DateDisplayFormat.toIso("25-12-2026"))
        assertEquals("2026-12-25", DateDisplayFormat.toIso("2026-12-25"))
        assertEquals("", DateDisplayFormat.toDisplay(""))
        assertEquals("invalid-date", DateDisplayFormat.toDisplay("invalid-date"))

        val millis = DateDisplayFormat.isoToUtcMillis("2026-04-01")
        assertEquals("2026-04-01", DateDisplayFormat.utcMillisToIso(millis))
    }

    @Test
    fun marketDataClientBullionIncludesIndiaDutyAndGstAndAccurate1DayChange() {
        // $3,000/oz at ₹86.00/USD => spot = (3000 * 86) / 31.1034768 = ₹8,294.89/g
        // With 6% import duty + 3% GST (factor 1.0918) => ₹9,056.36/g
        val spotPaise = com.example.service.MarketDataClient.computeIndiaBullionPerGramPaise(3000.0, 86.0, includeIndiaDutyAndGst = false)
        val retailPaise = com.example.service.MarketDataClient.computeIndiaBullionPerGramPaise(3000.0, 86.0, includeIndiaDutyAndGst = true)
        assertTrue("Expected retail ($retailPaise) > spot ($spotPaise)", retailPaise > spotPaise)
        val ratio = retailPaise.toDouble() / spotPaise.toDouble()
        assertEquals(com.example.service.MarketDataClient.INDIA_BULLION_FACTOR, ratio, 0.001)

        // 22K should be 22/24 of 24K
        val g22k = com.example.service.MarketDataClient.computeGold22kPerGramPaise(retailPaise)
        assertEquals(retailPaise * (22.0 / 24.0), g22k.toDouble(), 2.0)

        // 1-day change must prefer metaPreviousClose / dailyCloses over 5-day chartPreviousClose
        val pctFromPrev = com.example.service.MarketDataClient.computeOneDayChangePct(
            latestPrice = 102.0,
            metaPreviousClose = 100.0,
            dailyCloses = listOf(90.0, 95.0, 100.0, 102.0),
            chartPreviousClose = 85.0,
        )
        assertEquals(2.0, pctFromPrev, 0.001)

        val pctFromCloses = com.example.service.MarketDataClient.computeOneDayChangePct(
            latestPrice = 105.0,
            metaPreviousClose = null,
            dailyCloses = listOf(90.0, 95.0, 100.0, 105.0),
            chartPreviousClose = 85.0,
        )
        assertEquals(5.0, pctFromCloses, 0.001)
    }

    @Test
    fun splitEngineBuildsBilingualEnglishAndHindiShareSummaries() {
        val group = SplitGroup("g1", "Goa Trip", "tour", "Amit, Priya")
        val expenses = listOf(SplitExpense("e1", "g1", "Hotel", 200_000L, paidBy = "Amit", date = "2026-12-10"))
        val summary = SplitEngine.summarizeGroup(group, expenses)

        val en = SplitEngine.buildShareSummaryText(group, summary, hideAmounts = false, language = "en")
        assertTrue(en.contains("Bill Split Summary"))
        assertTrue(en.contains("Priya pays Amit"))

        val hi = SplitEngine.buildShareSummaryText(group, summary, hideAmounts = false, language = "hi")
        assertTrue(hi.contains("बिल स्प्लिट सारांश"))
        assertTrue(hi.contains("Priya → Amit"))
        assertTrue(hi.contains("देंगे"))

        val masked = SplitEngine.buildShareSummaryText(group, summary, hideAmounts = true, language = "hi")
        assertTrue(masked.contains(Money.MASKED))
        assertFalse(masked.contains("2,000"))
    }

    @Test
    fun amountCalculatorEvaluatesExpressionsPrecedenceAndEdgeCases() {
        assertEquals(20_500L, AmountCalculator.evaluateToPaise("120+85"))
        assertEquals(13_500L, AmountCalculator.evaluateToPaise("45*3"))
        assertEquals(13_500L, AmountCalculator.evaluateToPaise("45×3"))
        assertEquals(12_500L, AmountCalculator.evaluateToPaise("500÷4"))
        assertEquals(20_000L, AmountCalculator.evaluateToPaise("100+50*2"))
        assertEquals(20_550L, AmountCalculator.evaluateToPaise("120.25+85.25"))
        assertEquals(12_000L, AmountCalculator.evaluateToPaise("120+")) // ignores trailing op cleanly
        assertEquals(null, AmountCalculator.evaluateToPaise("100/0"))
        assertEquals(null, AmountCalculator.evaluateToPaise("10-25"))
        assertEquals("= ₹205", AmountCalculator.formatPreview("120+85"))
        assertEquals("= ₹205.50", AmountCalculator.formatPreview("120.25+85.25"))
        assertEquals(null, AmountCalculator.formatPreview("205")) // plain number shows no preview
        assertEquals("205", AmountCalculator.formatEditableRupees(20_500L))
        assertEquals("205.5", AmountCalculator.formatEditableRupees(20_550L))
    }

    @Test
    fun duplicateGuardDetectsExactAndNearDateDuplicatesAccurately() {
        val existing = listOf(
            TxRecord("t1", "2026-12-10", "expense", 45_000L, "Food", "Swiggy Order #991", "m1"),
            TxRecord("t2", "2026-12-05", "expense", 120_000L, "Groceries", "DMart Bandra", "m1"),
        )
        // Exact amount + same date => duplicate even with different description
        val sameDay = DuplicateGuard.findPotentialDuplicates(existing, 45_000L, "2026-12-10", "expense", "Lunch")
        assertEquals(listOf("t1"), sameDay.map { it.id })

        // ±1 day + overlapping merchant word => duplicate
        val nearDaySameMerchant = DuplicateGuard.findPotentialDuplicates(existing, 45_000L, "2026-12-11", "expense", "UPI Swiggy")
        assertEquals(listOf("t1"), nearDaySameMerchant.map { it.id })

        // ±1 day + totally unrelated merchant => NOT duplicate
        val nearDayDifferent = DuplicateGuard.findPotentialDuplicates(existing, 45_000L, "2026-12-11", "expense", "Apollo Pharmacy")
        assertTrue(nearDayDifferent.isEmpty())

        // Editing self via excludeId => NOT duplicate
        val selfEdit = DuplicateGuard.findPotentialDuplicates(existing, 45_000L, "2026-12-10", "expense", "Swiggy", excludeId = "t1")
        assertTrue(selfEdit.isEmpty())

        // Different type (income vs expense) => NOT duplicate
        val diffType = DuplicateGuard.findPotentialDuplicates(existing, 45_000L, "2026-12-10", "income", "Swiggy refund")
        assertTrue(diffType.isEmpty())
    }

    @Test
    fun autoTagRulesMatchPresetsLongestKeywordAndAppendTagWithoutDupes() {
        val swiggyRule = AutoTagRules.matchRule("Paid to SWIGGY INSTAMART", AutoTagRules.PRESET_INDIAN_RULES)
        assertEquals("Food", swiggyRule?.category)
        assertEquals("UPI", swiggyRule?.paymentMethod)
        assertEquals("delivery", swiggyRule?.tag)

        val customRules = listOf(
            AutoTagRule("r1", "uber", "Transport", "UPI", "commute"),
            AutoTagRule("r2", "uber eats", "Food", "Card", "delivery"),
        )
        val longest = AutoTagRules.matchRule("Uber Eats Dinner", customRules)
        assertEquals("r2", longest?.id)

        assertEquals("DMart #grocery", AutoTagRules.appendTag("DMart", "grocery"))
        assertEquals("DMart #grocery", AutoTagRules.appendTag("DMart #grocery", "#GROCERY"))
    }

    @Test
    fun summaryCardSharerBuildsBilingualWhatsAppClosingSummaryWithMask() {
        val state = HouseholdState(
            settings = AppSettings(hideAmounts = false),
            members = listOf(FamilyMember("m1", "Priya", "Self", 10_000_000L, 0xFF2563EBL)),
            transactions = listOf(
                TxRecord("1", "2026-12-01", "income", 10_000_000L, "Salary", "Salary", "m1"),
                TxRecord("2", "2026-12-03", "expense", 2_500_000L, "Groceries", "DMart", "m1"),
                TxRecord("3", "2026-12-05", "saving", 3_000_000L, "SIP", "Nifty SIP", "m1"),
            ),
        )
        val en = com.example.service.SummaryCardSharer.buildWhatsAppSummaryText(state, "2026-12", "en")
        assertTrue(en.contains("Super Finance"))
        assertTrue(en.contains("Closing Summary"))
        assertTrue(en.contains("Groceries"))
        assertTrue(en.contains("30.0%"))

        val hi = com.example.service.SummaryCardSharer.buildWhatsAppSummaryText(state, "2026-12", "hi")
        assertTrue(hi.contains("सुपर फाइनेंस"))
        assertTrue(hi.contains("मासिक सारांश"))
        assertTrue(hi.contains("मुख्य उपलब्धि"))

        val masked = com.example.service.SummaryCardSharer.buildWhatsAppSummaryText(
            state.copy(settings = AppSettings(hideAmounts = true)),
            "2026-12",
            "en",
        )
        assertTrue(masked.contains(Money.MASKED))
        assertFalse(masked.contains("25,000"))
    }

    @Test
    fun financialYearSummaryComputesAprilToMarchTotalsAndTaxDeductions() {
        val state = HouseholdState(
            members = listOf(FamilyMember("m1", "Amit", "Self", Money.toPaise(100_000.0), 0xFF2563EBL)),
            transactions = listOf(
                TxRecord("t1", "2026-04-10", "income", Money.toPaise(100_000.0), "Salary", "April Salary", "m1"),
                TxRecord("t2", "2026-07-15", "expense", Money.toPaise(25_000.0), "Rent & Housing", "Flat Rent", "m1", gstPaise = 0L),
                TxRecord("t3", "2026-12-01", "saving", Money.toPaise(50_000.0), "ELSS / 80C", "PPF Deposit", "m1", taxSection = "80C"),
                TxRecord("t4", "2027-02-10", "expense", Money.toPaise(12_000.0), "Insurance", "Health Policy", "m1", taxSection = "80D", gstPaise = Money.toPaise(1_800.0)),
                TxRecord("t5", "2027-03-31", "saving", Money.toPaise(10_000.0), "NPS", "NPS Tier 1", "m1", taxSection = "80CCD(1B)"),
                // Outside FY 2026-27 (must be excluded)
                TxRecord("t6", "2026-03-31", "expense", Money.toPaise(9_999.0), "Groceries", "Prev FY", "m1"),
                TxRecord("t7", "2027-04-01", "expense", Money.toPaise(8_888.0), "Groceries", "Next FY", "m1"),
            ),
        )
        val s = com.example.service.ExportService.computeFinancialYearSummary(state, fyStartYear = 2026)
        assertEquals("FY 2026-27", s.fyLabel)
        assertEquals(5, s.entryCount)
        assertEquals(Money.toPaise(100_000.0), s.incomePaise)
        assertEquals(Money.toPaise(37_000.0), s.expensePaise)
        assertEquals(Money.toPaise(60_000.0), s.savingsPaise)
        assertEquals(Money.toPaise(3_000.0), s.netCashFlowPaise)
        assertEquals(60.0, s.savingsRatePct, 0.01)
        assertEquals(Money.toPaise(1_800.0), s.gstPaise)
        assertEquals(Money.toPaise(50_000.0), s.section80CPaise)
        assertEquals(Money.toPaise(12_000.0), s.section80DPaise)
        assertEquals(Money.toPaise(10_000.0), s.section80CCD1BPaise)
        assertEquals(Money.toPaise(25_000.0), s.hraRentPaise)
        assertEquals("Rent & Housing", s.topCategories.first().first)
        assertEquals(1, s.memberRows.size)
        assertEquals("Amit", s.memberRows.first().first)
    }

    @Test
    fun budgetRolloverCarriesUnusedPriorMonthSurplusAndNeverGoesNegative() {
        val txs = listOf(
            // Prior month (2026-11): Groceries underspent by ₹2,000; Dining overspent by ₹1,000; Utilities underspent by ₹1,500
            TxRecord("p1", "2026-11-05", "expense", Money.toPaise(8_000.0), "Groceries", "DMart", "m1"),
            TxRecord("p2", "2026-11-10", "expense", Money.toPaise(6_000.0), "Dining & Food", "Cafe", "m1"),
            TxRecord("p3", "2026-11-15", "expense", Money.toPaise(3_500.0), "Utilities", "Power", "m1"),
            // Current month (2026-12): Groceries spent ₹10,500 (over base ₹10k, but UNDER effective ₹12k!)
            TxRecord("c1", "2026-12-03", "expense", Money.toPaise(10_500.0), "Groceries", "DMart", "m1"),
            TxRecord("c2", "2026-12-08", "expense", Money.toPaise(1_000.0), "Dining & Food", "Lunch", "m1"),
            TxRecord("c3", "2026-12-12", "expense", Money.toPaise(4_200.0), "Utilities", "Power", "m1"),
        )
        val budgets = listOf(
            CategoryBudget("Groceries", Money.toPaise(10_000.0)),
            CategoryBudget("Dining & Food", Money.toPaise(5_000.0)),
            CategoryBudget("Utilities", Money.toPaise(5_000.0)),
        )
        val rolloverCats = setOf("Groceries", "Dining & Food") // Utilities NOT opted in
        val statuses = PeriodAnalytics.categoryBudgetStatuses(
            transactions = txs,
            budgets = budgets,
            yearMonth = "2026-12",
            rolloverCategories = rolloverCats,
        ).associateBy { it.category }

        val groceries = statuses.getValue("Groceries")
        assertEquals(Money.toPaise(2_000.0), groceries.rolloverPaise)
        assertEquals(Money.toPaise(12_000.0), groceries.effectiveLimitPaise)
        assertFalse(groceries.isOverBudget)
        assertTrue(groceries.isNearLimit) // 10.5k / 12k = 87.5%

        val dining = statuses.getValue("Dining & Food")
        assertEquals(0L, dining.rolloverPaise) // never carries negative debt
        assertEquals(Money.toPaise(5_000.0), dining.effectiveLimitPaise)

        val utilities = statuses.getValue("Utilities")
        assertEquals(0L, utilities.rolloverPaise) // rollover disabled
        assertEquals(Money.toPaise(5_000.0), utilities.effectiveLimitPaise)
    }

    @Test
    fun backupNudgeTriggersAt14DaysRespectsTxCountAndSnooze() {
        val dayMs = 24L * 60L * 60L * 1000L
        val now = 200L * dayMs

        assertFalse(BackupNudgePrefs.shouldShowNudge(0L, txCount = 2, snoozedUntilMillis = 0L, nowMillis = now))
        assertTrue(BackupNudgePrefs.shouldShowNudge(0L, txCount = 3, snoozedUntilMillis = 0L, nowMillis = now))
        assertFalse(BackupNudgePrefs.shouldShowNudge(now - 13L * dayMs, txCount = 5, snoozedUntilMillis = 0L, nowMillis = now))
        assertTrue(BackupNudgePrefs.shouldShowNudge(now - 14L * dayMs, txCount = 5, snoozedUntilMillis = 0L, nowMillis = now))
        assertFalse(BackupNudgePrefs.shouldShowNudge(now - 20L * dayMs, txCount = 5, snoozedUntilMillis = now + 2L * dayMs, nowMillis = now))
        assertTrue(BackupNudgePrefs.shouldShowNudge(now - 20L * dayMs, txCount = 5, snoozedUntilMillis = now - 1L, nowMillis = now))
    }

    @Test
    fun alertSchedulePrefsFiltersByWindowAndCategories() {
        val today = LocalDate.of(2027, 1, 10)
        val bills = listOf(
            BillDeadline("b1", "Electricity", "Utility", Money.toPaise(2_000.0), "2027-01-11", "monthly"), // 1d away
            BillDeadline("b2", "Home Loan EMI", "EMI", Money.toPaise(25_000.0), "2027-01-12", "monthly"), // 2d away
            BillDeadline("b3", "Far Bill", "Utility", Money.toPaise(500.0), "2027-01-20", "monthly"), // 10d away -> excluded
            BillDeadline("b4", "Paid Bill", "Utility", Money.toPaise(800.0), "2027-01-10", "monthly", isPaid = true),
        )
        val recs = listOf(
            RecurringSchedule("r1", "Salary", "income", Money.toPaise(100_000.0), "Salary", "m1", "NetBanking", dayOfMonth = 10, lastSyncedMonth = ""),
            RecurringSchedule("r2", "Synced Rent", "expense", Money.toPaise(20_000.0), "Rent & Housing", "m1", "UPI", dayOfMonth = 10, lastSyncedMonth = "2027-01"),
        )
        val allOn = AlertScheduleConfig(enabled = true, daysBefore = 2, notifyBills = true, notifyEmis = true, notifyPayday = true)
        val hits = AlertSchedulePrefs.computeUpcomingAlerts(bills, recs, today, allOn)
        assertEquals(listOf("rec_r1_2027-01", "bill_b1", "bill_b2"), hits.map { it.id })

        val noEmi = allOn.copy(notifyEmis = false)
        assertFalse(AlertSchedulePrefs.computeUpcomingAlerts(bills, recs, today, noEmi).any { it.kind == DueAlertKind.EMI })

        val disabled = allOn.copy(enabled = false)
        assertTrue(AlertSchedulePrefs.computeUpcomingAlerts(bills, recs, today, disabled).isEmpty())
    }

    @Test
    fun splitUpiPrefsValidatesIdsAndBuildsPayUriAndShareLinks() {
        assertTrue(SplitUpiPrefs.isValidUpiId("amit.sharma@okaxis"))
        assertTrue(SplitUpiPrefs.isValidUpiId("priya_1@ybl"))
        assertFalse(SplitUpiPrefs.isValidUpiId("not-an-upi"))
        assertFalse(SplitUpiPrefs.isValidUpiId(""))

        val uri = SplitUpiPrefs.buildUpiPayUri("amit@okaxis", "Amit Sharma", 150_050L, "Goa split")
        assertTrue(uri.startsWith("upi://pay?pa=amit@okaxis"))
        assertTrue(uri.contains("am=1500.50"))
        assertTrue(uri.contains("cu=INR"))

        val group = SplitGroup("g1", "Goa Trip", "tour", "Amit, Priya")
        val summary = SplitEngine.summarizeGroup(
            group,
            listOf(SplitExpense("e1", "g1", "Hotel", 200_000L, paidBy = "Amit", date = "2026-12-10")),
        )
        val enWithUpi = SplitEngine.buildShareSummaryText(group, summary, hideAmounts = false, language = "en", upiByPerson = mapOf("Amit" to "amit@okaxis"))
        assertTrue(enWithUpi.contains("upi://pay?pa=amit@okaxis"))
        val maskedWithUpi = SplitEngine.buildShareSummaryText(group, summary, hideAmounts = true, language = "hi", upiByPerson = mapOf("Amit" to "amit@okaxis"))
        assertFalse(maskedWithUpi.contains("upi://pay"))
    }

    @Test
    fun emergencyRunwayAndPaymentModeBreakdownComputeAccurately() {
        val txs = listOf(
            TxRecord("1", "2026-11-05", "expense", Money.toPaise(20_000.0), "Groceries", "DMart", "m1", paymentMethod = "UPI"),
            TxRecord("2", "2026-11-06", "expense", Money.toPaise(10_000.0), "Dining & Food", "Party", "m1", paymentMethod = "Card"),
            TxRecord("3", "2026-12-05", "expense", Money.toPaise(30_000.0), "Rent & Housing", "Rent", "m1", paymentMethod = "NetBanking"),
            TxRecord("4", "2026-12-06", "expense", Money.toPaise(10_000.0), "Groceries", "Veg", "m1", paymentMethod = "GPay UPI"),
            TxRecord("5", "2026-12-08", "expense", Money.toPaise(10_000.0), "Dining & Food", "Cafe", "m1", paymentMethod = "Cash"),
        )
        // Essential avg across Nov (20k) and Dec (40k) = 30k/mo; liquid 180k => 6.0 mo ("strong")
        val runway = PeriodAnalytics.calculateEmergencyRunway(Money.toPaise(180_000.0), txs, "2026-12", targetMonths = 6)
        assertEquals(Money.toPaise(30_000.0), runway.avgMonthlyEssentialPaise)
        assertEquals(6.0, runway.monthsCovered, 0.01)
        assertEquals("strong", runway.statusTier)

        val lowRunway = PeriodAnalytics.calculateEmergencyRunway(Money.toPaise(60_000.0), txs, "2026-12", targetMonths = 6)
        assertEquals(2.0, lowRunway.monthsCovered, 0.01)
        assertEquals("critical", lowRunway.statusTier)

        val modes = PeriodAnalytics.paymentMethodBreakdown(txs, "2026-12")
        assertEquals(3, modes.size)
        assertEquals("NetBanking", modes[0].mode)
        assertEquals(0.6f, modes[0].pct, 0.01f)
        assertTrue(modes.any { it.mode == "UPI" && it.amountPaise == Money.toPaise(10_000.0) })
        assertTrue(modes.any { it.mode == "Cash" && it.amountPaise == Money.toPaise(10_000.0) })
    }

    @Test
    fun parseEveningReminderTimeHandlesValidAndInvalidInputs() {
        assertEquals(20 to 0, com.example.service.ReminderHelper.parseTimeHourMinute("20:00"))
        assertEquals(19 to 30, com.example.service.ReminderHelper.parseTimeHourMinute("19:30"))
        assertEquals(23 to 59, com.example.service.ReminderHelper.parseTimeHourMinute("99:99"))
        assertEquals(20 to 0, com.example.service.ReminderHelper.parseTimeHourMinute("bad-input"))
    }

    @Test
    fun loanClosingPlannerReportsBaselineSavingsAndOrder() {
        val home = LoanRecord("l1", "Home Loan", "HDFC", "m1", Money.toPaise(45_00_000.0), Money.toPaise(36_40_000.0), 8.65, Money.toPaise(38_500.0), 4, 156)
        val car = LoanRecord("l2", "Car Loan", "ICICI", "m1", Money.toPaise(7_50_000.0), Money.toPaise(3_85_000.0), 9.40, Money.toPaise(14_200.0), 5, 31)
        val sameOrderCmp = Calculators.compareSnowballVsAvalanche(listOf(home, car), Money.toPaise(5_000.0))
        assertTrue(sameOrderCmp.samePayoffOrder)
        assertEquals("Car Loan", sameOrderCmp.firstSmallestLoanName)
        assertEquals("Car Loan", sameOrderCmp.firstHighestRateLoanName)
        assertTrue(sameOrderCmp.baselineInterestPaise > sameOrderCmp.avalancheInterestPaise)
        assertTrue(sameOrderCmp.baselineMonths >= sameOrderCmp.avalancheMonths)

        val personal = LoanRecord("l3", "Personal Loan", "SBI", "m1", Money.toPaise(10_00_000.0), Money.toPaise(8_00_000.0), 14.0, Money.toPaise(25_000.0), 10, 42)
        val diffOrderCmp = Calculators.compareSnowballVsAvalanche(listOf(home, car, personal), Money.toPaise(10_000.0))
        assertFalse(diffOrderCmp.samePayoffOrder)
        assertEquals("Car Loan", diffOrderCmp.firstSmallestLoanName)
        assertEquals("Personal Loan", diffOrderCmp.firstHighestRateLoanName)
        assertEquals("Avalanche", diffOrderCmp.recommended)
        assertTrue(diffOrderCmp.savedInterestPaise > 0L)
    }

    @Test
    fun ledgerFilterEngineAndSortOrdersWork() {
        val txs = listOf(
            TxRecord("t1", "2026-12-02", "expense", 150_000L, "Groceries", "DMart", "m1", paymentMethod = "UPI"),
            TxRecord("t2", "2026-12-15", "expense", 45_000L, "Dining & Food", "Swiggy", "m1", paymentMethod = "Card"),
            TxRecord("t3", "2026-12-10", "income", 85_00_000L, "Salary", "Acme Corp", "m1", paymentMethod = "NetBanking"),
            TxRecord("t4", "2026-11-20", "expense", 20_000L, "Transport & Fuel", "Auto", "m1", paymentMethod = "Cash"),
        )
        // Sort: Newest -> Oldest
        val newest = LedgerFilterEngine.filterAndSort(txs, null, "2026-12", emptySet(), LedgerFilterQuery(period = "all", sortOrder = LedgerSortOrder.NEWEST_FIRST))
        assertEquals(listOf("t2", "t3", "t1", "t4"), newest.map { it.id })

        // Sort: Oldest -> Newest
        val oldest = LedgerFilterEngine.filterAndSort(txs, null, "2026-12", emptySet(), LedgerFilterQuery(period = "all", sortOrder = LedgerSortOrder.OLDEST_FIRST))
        assertEquals(listOf("t4", "t1", "t3", "t2"), oldest.map { it.id })

        // Sort: Amount Low -> High
        val lowHigh = LedgerFilterEngine.filterAndSort(txs, null, "2026-12", emptySet(), LedgerFilterQuery(period = "all", sortOrder = LedgerSortOrder.AMOUNT_LOW_HIGH))
        assertEquals(listOf("t4", "t2", "t1", "t3"), lowHigh.map { it.id })

        // Sort: Amount High -> Low
        val highLow = LedgerFilterEngine.filterAndSort(txs, null, "2026-12", emptySet(), LedgerFilterQuery(period = "all", sortOrder = LedgerSortOrder.AMOUNT_HIGH_LOW))
        assertEquals(listOf("t3", "t1", "t2", "t4"), highLow.map { it.id })

        // Sort: Title A -> Z
        val az = LedgerFilterEngine.filterAndSort(txs, null, "2026-12", emptySet(), LedgerFilterQuery(period = "all", sortOrder = LedgerSortOrder.TITLE_AZ))
        assertEquals(listOf("t3", "t4", "t1", "t2"), az.map { it.id })

        // Search by Indian DD-MM-YYYY date
        val byDate = LedgerFilterEngine.filterAndSort(txs, null, "2026-12", emptySet(), LedgerFilterQuery(period = "all", search = "15-12-2026"))
        assertEquals(listOf("t2"), byDate.map { it.id })

        // Custom date range (even if reversed)
        val range = LedgerFilterEngine.filterAndSort(
            txs, null, "2026-12", emptySet(),
            LedgerFilterQuery(period = "custom", customFromIso = "2026-12-12", customToIso = "2026-12-01"),
        )
        assertEquals(listOf("t3", "t1"), range.map { it.id })

        // Payment mode + amount range filter
        val payAmt = LedgerFilterEngine.filterAndSort(
            txs, null, "2026-12", emptySet(),
            LedgerFilterQuery(period = "all", paymentMethodFilter = "UPI", minAmountPaise = 100_000L, maxAmountPaise = 200_000L),
        )
        assertEquals(listOf("t1"), payAmt.map { it.id })

        // Last month period
        val lastMo = LedgerFilterEngine.filterAndSort(txs, null, "2026-12", emptySet(), LedgerFilterQuery(period = "last_month"))
        assertEquals(listOf("t4"), lastMo.map { it.id })

        // Net total
        assertEquals(85_00_000L - 150_000L - 45_000L, LedgerFilterEngine.computeNetPaise(txs.take(3)))
    }

    @Test
    fun statementParserCsvColumnMapperHandlesPreambleAndBothModes() {
        val hdfcStyle = """
            Account Statement
            Customer: Satish Sharma
            Date,Narration,Chq/Ref,Value Dt,Withdrawal Amt.,Deposit Amt.,Closing Balance
            01/12/2026,Opening Balance,,,,,50000.00
            05/12/2026,UPI-DMart Retail,123,05/12/2026,1450.00,,48550.00
            10-Dec-2026,NEFT SALARY CREDIT,456,10/12/2026,,85000.00,133550.00
        """.trimIndent()
        val preview = com.example.service.StatementParser.inspectCsv(hdfcStyle)!!
        assertEquals(2, preview.headerRowIndex)
        assertFalse(preview.suggestedMapping.useSingleAmountColumn)
        val existing = listOf(TxRecord("dup1", "2026-12-05", "expense", 145_000L, "Groceries", "DMart", "m1"))
        val rows = com.example.service.StatementParser.parseCsvWithMapping(hdfcStyle, preview.suggestedMapping, existing)
        assertEquals(2, rows.size)
        assertTrue(rows[0].isDuplicate)
        assertFalse(rows[0].selected)
        assertEquals("2026-12-10", rows[1].date)
        assertEquals(TxType.INCOME.key, rows[1].type)
        assertEquals(85_00_000L, rows[1].amountPaise)

        // Single Amount + Dr/Cr column mode with MM/DD/YYYY
        val singleColCsv = """
            Txn Date,Particulars,Amount,Dr/Cr
            12/18/2026,Swiggy Food,499.00,DR
            12/20/2026,Refund Amazon,1200.00,CR
        """.trimIndent()
        val p2 = com.example.service.StatementParser.inspectCsv(singleColCsv)!!
        assertTrue(p2.suggestedMapping.useSingleAmountColumn)
        val mapped = com.example.service.StatementParser.parseCsvWithMapping(
            singleColCsv,
            p2.suggestedMapping.copy(dateFormat = com.example.service.StatementParser.CsvDateFormat.MDY),
            emptyList(),
        )
        assertEquals(2, mapped.size)
        assertEquals("2026-12-18", mapped[0].date)
        assertEquals(TxType.EXPENSE.key, mapped[0].type)
        assertEquals(49_900L, mapped[0].amountPaise)
        assertEquals("2026-12-20", mapped[1].date)
        assertEquals(TxType.INCOME.key, mapped[1].type)
        assertEquals(120_000L, mapped[1].amountPaise)
    }

    @Test
    fun ledgerGroupByDateBuildsTodayYesterdayAndNetSubtotals() {
        val today = LocalDate.of(2027, 1, 2)
        val rows = listOf(
            TxRecord("t1", "2027-01-02", "income", 500_000L, "Salary", "Bonus", "m1"),
            TxRecord("t2", "2027-01-02", "expense", 120_000L, "Groceries", "DMart", "m1"),
            TxRecord("t3", "2027-01-01", "expense", 45_000L, "Dining & Food", "Swiggy", "m1"),
            TxRecord("t4", "2026-12-25", "transfer", 200_000L, "Transfer", "To Mom", "m1", toMemberId = "m2"),
            TxRecord("t5", "2026-12-25", "expense", 50_000L, "Shopping", "Gift", "m1"),
        )
        val en = LedgerFilterEngine.groupByDate(rows, language = "en", today = today)
        assertEquals(3, en.size)
        assertEquals("Today • 02-01-2027", en[0].label)
        assertEquals(listOf("t1", "t2"), en[0].entries.map { it.id })
        assertEquals(380_000L, en[0].netPaise)
        assertEquals("Yesterday • 01-01-2027", en[1].label)
        assertEquals(-45_000L, en[1].netPaise)
        assertEquals("25-12-2026", en[2].label)
        assertEquals(-50_000L, en[2].netPaise) // transfer excluded from net

        val hi = LedgerFilterEngine.groupByDate(rows, language = "hi", today = today)
        assertEquals("आज • 02-01-2027", hi[0].label)
        assertEquals("कल • 01-01-2027", hi[1].label)
        assertEquals("25-12-2026", hi[2].label)
    }
}

