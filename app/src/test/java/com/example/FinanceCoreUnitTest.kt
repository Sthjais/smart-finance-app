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
        assertEquals(5, com.example.ui.theme.AVAILABLE_THEME_PALETTES.size)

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
}
