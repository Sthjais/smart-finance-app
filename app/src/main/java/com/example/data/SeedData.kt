package com.example.data

import com.example.domain.*
import java.time.LocalDate
import java.time.YearMonth

/**
 * Realistic Indian household seed data (Sharma Family) with 8 bill/tax deadlines,
 * 5-month history, shared & individual savings goals, loans, investments, and recurring items.
 */
object SeedData {
    fun buildSharmaFamily(): HouseholdState {
        val today = LocalDate.now()
        val ym0 = YearMonth.from(today)
        val ym1 = ym0.minusMonths(1)
        val ym2 = ym0.minusMonths(2)
        val ym3 = ym0.minusMonths(3)
        val ym4 = ym0.minusMonths(4)

        fun d(ym: YearMonth, day: Int): String = ym.atDay(day.coerceIn(1, ym.lengthOfMonth())).toString()

        val members = listOf(
            FamilyMember("m_rajesh", "Rajesh Sharma", "Primary", 0xFF047857, Money.toPaise(1_35_000.0)),
            FamilyMember("m_priya", "Priya Sharma", "Spouse", 0xFF0D9488, Money.toPaise(75_000.0)),
            FamilyMember("m_aarav", "Aarav Sharma", "Child", 0xFFD97706, 0L),
            FamilyMember("m_suresh", "Suresh Sharma", "Parent", 0xFF2563EB, Money.toPaise(28_000.0)),
        )

        val txs = listOf(
            // Current month
            TxRecord("t01", d(ym0, 1), TxType.INCOME.key, Money.toPaise(1_35_000.0), "Salary", "TCS Monthly Salary", "m_rajesh", paymentMethod = "NetBanking"),
            TxRecord("t02", d(ym0, 2), TxType.INCOME.key, Money.toPaise(75_000.0), "Salary", "Design Studio Salary", "m_priya", paymentMethod = "NetBanking"),
            TxRecord("t03", d(ym0, 3), TxType.INCOME.key, Money.toPaise(28_000.0), "Rental Income", "Pension & Rental", "m_suresh", paymentMethod = "Auto-Debit"),
            TxRecord("t04", d(ym0, 4), TxType.DEBT_PAYMENT.key, Money.toPaise(38_500.0), "Home Loan EMI", "HDFC Home Loan EMI", "m_rajesh", paymentMethod = "Auto-Debit"),
            TxRecord("t05", d(ym0, 5), TxType.DEBT_PAYMENT.key, Money.toPaise(14_200.0), "Car Loan EMI", "ICICI Car Loan EMI", "m_priya", paymentMethod = "Auto-Debit"),
            TxRecord("t06", d(ym0, 6), TxType.SAVING.key, Money.toPaise(25_000.0), "Mutual Fund SIP", "Nifty 50 + Flexi Cap SIP", "m_rajesh", paymentMethod = "Auto-Debit", taxSection = "80C"),
            TxRecord("t07", d(ym0, 7), TxType.SAVING.key, Money.toPaise(12_500.0), "PPF", "Monthly PPF Deposit", "m_priya", paymentMethod = "NetBanking", taxSection = "80C"),
            TxRecord("t08", d(ym0, 8), TxType.EXPENSE.key, Money.toPaise(9_450.0), "Groceries", "DMart Monthly Ration", "m_priya", paymentMethod = "UPI"),
            TxRecord("t09", d(ym0, 9), TxType.EXPENSE.key, Money.toPaise(4_280.0), "Utilities", "BESCOM Electricity & Gas", "m_rajesh", paymentMethod = "UPI"),
            TxRecord("t10", d(ym0, 10), TxType.EXPENSE.key, Money.toPaise(6_800.0), "Education", "Aarav School Bus & Tuition", "m_priya", paymentMethod = "Card"),
            TxRecord("t11", d(ym0, 11), TxType.EXPENSE.key, Money.toPaise(3_650.0), "Transport & Fuel", "Petrol HPCL Pump", "m_rajesh", paymentMethod = "Card"),
            TxRecord("t12", d(ym0, 12), TxType.EXPENSE.key, Money.toPaise(2_850.0), "Dining & Food", "Family Weekend Dinner", "m_rajesh", paymentMethod = "UPI", gstPaise = Money.toPaise(135.70)),
            TxRecord("t13", d(ym0, 13), TxType.EXPENSE.key, Money.toPaise(18_500.0), "Insurance", "Star Health Family Floater", "m_rajesh", paymentMethod = "Card", taxSection = "80D"),
            TxRecord("t14", d(ym0, 14), TxType.TRANSFER.key, Money.toPaise(10_000.0), "Internal Transfer", "Household Allowance to Priya", "m_rajesh", toMemberId = "m_priya", paymentMethod = "UPI"),
            TxRecord("t15", d(ym0, 15), TxType.EXPENSE.key, Money.toPaise(2_190.0), "Medical & Health", "Apollo Pharmacy Checkup", "m_suresh", paymentMethod = "UPI", taxSection = "80D"),

            // Previous 4 months for 5-month trend bar chart
            TxRecord("t1_i1", d(ym1, 1), TxType.INCOME.key, Money.toPaise(2_28_000.0), "Salary", "Combined Household Income", "m_rajesh", paymentMethod = "NetBanking"),
            TxRecord("t1_e1", d(ym1, 10), TxType.EXPENSE.key, Money.toPaise(68_400.0), "Groceries", "Household Living Expenses", "m_priya", paymentMethod = "UPI"),
            TxRecord("t1_s1", d(ym1, 6), TxType.SAVING.key, Money.toPaise(42_000.0), "Mutual Fund SIP", "Monthly SIP & PPF", "m_rajesh", paymentMethod = "Auto-Debit", taxSection = "80C"),
            TxRecord("t1_d1", d(ym1, 5), TxType.DEBT_PAYMENT.key, Money.toPaise(52_700.0), "Home Loan EMI", "Home & Car EMIs", "m_rajesh", paymentMethod = "Auto-Debit"),

            TxRecord("t2_i1", d(ym2, 1), TxType.INCOME.key, Money.toPaise(2_34_000.0), "Salary", "Combined Income + Bonus", "m_rajesh", paymentMethod = "NetBanking"),
            TxRecord("t2_e1", d(ym2, 12), TxType.EXPENSE.key, Money.toPaise(74_200.0), "Groceries", "Household & Festival Spend", "m_priya", paymentMethod = "Card"),
            TxRecord("t2_s1", d(ym2, 7), TxType.SAVING.key, Money.toPaise(45_000.0), "NPS", "NPS Tier-1 + SIP", "m_rajesh", paymentMethod = "Auto-Debit", taxSection = "80CCD1B"),
            TxRecord("t2_d1", d(ym2, 5), TxType.DEBT_PAYMENT.key, Money.toPaise(52_700.0), "Home Loan EMI", "Home & Car EMIs", "m_rajesh", paymentMethod = "Auto-Debit"),

            TxRecord("t3_i1", d(ym3, 1), TxType.INCOME.key, Money.toPaise(2_24_000.0), "Salary", "Combined Household Income", "m_rajesh", paymentMethod = "NetBanking"),
            TxRecord("t3_e1", d(ym3, 15), TxType.EXPENSE.key, Money.toPaise(62_900.0), "Utilities", "Household Living Expenses", "m_rajesh", paymentMethod = "UPI"),
            TxRecord("t3_s1", d(ym3, 6), TxType.SAVING.key, Money.toPaise(38_500.0), "PPF", "SIP & PPF Allocation", "m_priya", paymentMethod = "Auto-Debit", taxSection = "80C"),
            TxRecord("t3_d1", d(ym3, 5), TxType.DEBT_PAYMENT.key, Money.toPaise(52_700.0), "Home Loan EMI", "Home & Car EMIs", "m_rajesh", paymentMethod = "Auto-Debit"),

            TxRecord("t4_i1", d(ym4, 1), TxType.INCOME.key, Money.toPaise(2_20_000.0), "Salary", "Combined Household Income", "m_rajesh", paymentMethod = "NetBanking"),
            TxRecord("t4_e1", d(ym4, 11), TxType.EXPENSE.key, Money.toPaise(65_500.0), "Groceries", "Household Living Expenses", "m_priya", paymentMethod = "UPI"),
            TxRecord("t4_s1", d(ym4, 8), TxType.SAVING.key, Money.toPaise(36_000.0), "Goal Savings", "Monthly Goal Savings", "m_rajesh", paymentMethod = "Auto-Debit"),
            TxRecord("t4_d1", d(ym4, 5), TxType.DEBT_PAYMENT.key, Money.toPaise(52_700.0), "Home Loan EMI", "Home & Car EMIs", "m_rajesh", paymentMethod = "Auto-Debit"),
        )

        val goals = listOf(
            SavingsGoal("g_emergency", "Emergency Fund (6M)", "Emergency", Money.toPaise(6_00_000.0), today.plusMonths(8).toString(), null, "High"),
            SavingsGoal("g_edu", "Aarav Higher Education", "Education", Money.toPaise(25_00_000.0), today.plusYears(6).toString(), "m_aarav", "High"),
            SavingsGoal("g_vacation", "Kerala Family Trip", "Vacation", Money.toPaise(1_20_000.0), today.plusMonths(5).toString(), null, "Medium"),
            SavingsGoal("g_home_prepay", "Home Loan Prepayment", "House", Money.toPaise(5_00_000.0), today.plusYears(2).toString(), "m_rajesh", "High"),
        )

        val contribs = listOf(
            GoalContribution("c1", "g_emergency", "m_rajesh", Money.toPaise(2_10_000.0), d(ym1, 10), "Initial liquid reserve"),
            GoalContribution("c2", "g_emergency", "m_priya", Money.toPaise(1_45_000.0), d(ym0, 7), "FD top-up"),
            GoalContribution("c3", "g_edu", "m_rajesh", Money.toPaise(4_20_000.0), d(ym2, 14), "PPF + Index corpus"),
            GoalContribution("c4", "g_edu", "m_suresh", Money.toPaise(1_00_000.0), d(ym3, 19), "Grandfather gift"),
            GoalContribution("c5", "g_vacation", "m_priya", Money.toPaise(68_000.0), d(ym0, 9), "Holiday recurring"),
            GoalContribution("c6", "g_home_prepay", "m_rajesh", Money.toPaise(1_55_000.0), d(ym1, 20), "Bonus allocation"),
        )

        val loans = listOf(
            LoanRecord("l_home", "HDFC Home Loan", "HDFC Bank", "m_rajesh", Money.toPaise(45_00_000.0), Money.toPaise(36_40_000.0), 8.65, Money.toPaise(38_500.0), 4, 156),
            LoanRecord("l_car", "ICICI Car Loan", "ICICI Bank", "m_priya", Money.toPaise(7_50_000.0), Money.toPaise(3_85_000.0), 9.40, Money.toPaise(14_200.0), 5, 31),
        )

        val investments = listOf(
            InvestmentRecord("inv_nifty", "UTI Nifty 50 Index Fund", "Mutual Fund", "m_rajesh", Money.toPaise(4_80_000.0), Money.toPaise(6_15_000.0), 3820.5, "120716", Money.toPaise(160.97), 13.8, "80C"),
            InvestmentRecord("inv_ppf", "SBI Public Provident Fund", "PPF", "m_priya", Money.toPaise(3_60_000.0), Money.toPaise(4_28_000.0), 0.0, "", 0L, 7.1, "80C"),
            InvestmentRecord("inv_nps", "NPS Tier-I Equity Mix", "NPS", "m_rajesh", Money.toPaise(1_50_000.0), Money.toPaise(1_84_500.0), 0.0, "", 0L, 11.2, "80CCD1B"),
            InvestmentRecord("inv_tcs", "TCS Equity Shares", "Stock", "m_rajesh", Money.toPaise(1_95_000.0), Money.toPaise(2_18_400.0), 56.0, "TCS.NS", Money.toPaise(3900.0), 9.5, ""),
            InvestmentRecord("inv_gold", "Sovereign Gold / 24K", "Gold", "m_priya", Money.toPaise(2_10_000.0), Money.toPaise(2_72_000.0), 32.0, "GOLD_INR_GRAM", Money.toPaise(8500.0), 12.1, ""),
            InvestmentRecord("inv_fd", "HDFC Emergency FD", "FD", "m_suresh", Money.toPaise(2_50_000.0), Money.toPaise(2_68_750.0), 0.0, "", 0L, 7.25, ""),
        )

        val bills = listOf(
            BillDeadline("b1", "HDFC Home Loan EMI", "EMI", Money.toPaise(38_500.0), d(ym0.plusMonths(1), 4), "monthly", "m_rajesh"),
            BillDeadline("b2", "ICICI Car Loan EMI", "EMI", Money.toPaise(14_200.0), d(ym0.plusMonths(1), 5), "monthly", "m_priya"),
            BillDeadline("b3", "HDFC Regalia Credit Card", "Credit Card", Money.toPaise(19_450.0), today.plusDays(6).toString(), "monthly", "m_rajesh"),
            BillDeadline("b4", "BESCOM Electricity Bill", "Utility", Money.toPaise(3_600.0), today.plusDays(11).toString(), "monthly", "m_rajesh"),
            BillDeadline("b5", "Aarav School Quarterly Fee", "School Fees", Money.toPaise(24_000.0), today.plusDays(19).toString(), "quarterly", "m_priya"),
            BillDeadline("b6", "LIC Term Plan Renewal", "Insurance", Money.toPaise(14_800.0), today.plusMonths(2).toString(), "yearly", "m_rajesh"),
            BillDeadline("b7", "PPF / 80C FY Deadline", "PPF/80C", Money.toPaise(25_000.0), "${if (today.monthValue <= 3) today.year else today.year + 1}-03-31", "yearly", null),
            BillDeadline("b8", "ITR Filing Deadline", "ITR", 0L, "${if (today.monthValue <= 7) today.year else today.year + 1}-07-31", "yearly", null),
        )

        val recurring = listOf(
            RecurringSchedule("r1", "TCS Monthly Salary", TxType.INCOME.key, Money.toPaise(1_35_000.0), "Salary", "m_rajesh", "NetBanking", 1, ym0.toString()),
            RecurringSchedule("r2", "Design Studio Salary", TxType.INCOME.key, Money.toPaise(75_000.0), "Salary", "m_priya", "NetBanking", 2, ym0.toString()),
            RecurringSchedule("r3", "HDFC Home Loan EMI", TxType.DEBT_PAYMENT.key, Money.toPaise(38_500.0), "Home Loan EMI", "m_rajesh", "Auto-Debit", 4, ym0.toString()),
            RecurringSchedule("r4", "ICICI Car Loan EMI", TxType.DEBT_PAYMENT.key, Money.toPaise(14_200.0), "Car Loan EMI", "m_priya", "Auto-Debit", 5, ym0.toString()),
            RecurringSchedule("r5", "Nifty 50 + Flexi Cap SIP", TxType.SAVING.key, Money.toPaise(25_000.0), "Mutual Fund SIP", "m_rajesh", "Auto-Debit", 6, ym0.toString()),
        )

        val marketSeed = CachedMarketOverview(
            fetchedAt = 0L,
            usdInr = 84.50,
            gold24kPerGramPaise = Money.toPaise(8500.0),
            silver999PerGramPaise = Money.toPaise(98.5),
            platinumPerGramPaise = Money.toPaise(2840.0),
            nifty50 = 24250.0,
            niftyChangePct = 0.0,
            sensex = 79850.0,
            sensexChangePct = 0.0,
            errorNote = "Cached baseline — tap Refresh Rates Now while online for live quotes",
        )

        val categoryBudgets = listOf(
            CategoryBudget("Groceries", Money.toPaise(12_000.0)),
            CategoryBudget("Utilities", Money.toPaise(5_000.0)),
            CategoryBudget("Dining & Food", Money.toPaise(4_500.0)),
            CategoryBudget("Transport & Fuel", Money.toPaise(5_000.0)),
            CategoryBudget("Education", Money.toPaise(8_000.0)),
            CategoryBudget("Medical & Health", Money.toPaise(4_000.0)),
            CategoryBudget("Shopping", Money.toPaise(6_000.0)),
        )

        val ym5 = ym0.minusMonths(5)
        val nwSnapshots = listOf(
            NetWorthSnapshot(ym5.toString(), Money.toPaise(-9_80_000.0), Money.toPaise(32_20_000.0), Money.toPaise(42_00_000.0)),
            NetWorthSnapshot(ym4.toString(), Money.toPaise(-8_40_000.0), Money.toPaise(33_25_000.0), Money.toPaise(41_65_000.0)),
            NetWorthSnapshot(ym3.toString(), Money.toPaise(-7_10_000.0), Money.toPaise(34_20_000.0), Money.toPaise(41_30_000.0)),
            NetWorthSnapshot(ym2.toString(), Money.toPaise(-5_65_000.0), Money.toPaise(35_30_000.0), Money.toPaise(40_95_000.0)),
            NetWorthSnapshot(ym1.toString(), Money.toPaise(-4_35_000.0), Money.toPaise(36_25_000.0), Money.toPaise(40_60_000.0)),
            NetWorthSnapshot(ym0.toString(), Money.toPaise(-3_12_000.0), Money.toPaise(37_13_000.0), Money.toPaise(40_25_000.0)),
        )

        return HouseholdState(
            members = members,
            transactions = txs,
            goals = goals,
            contributions = contribs,
            loans = loans,
            investments = investments,
            billDeadlines = bills,
            recurringSchedules = recurring,
            categoryBudgets = categoryBudgets,
            netWorthSnapshots = nwSnapshots,
            marketOverview = marketSeed,
            settings = AppSettings(hasSeededSampleData = true),
        )
    }
}
