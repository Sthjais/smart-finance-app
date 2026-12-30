package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.*
import com.example.ui.MoreScreen
import com.example.ui.components.*
import com.example.ui.screens.home.*
import com.example.ui.theme.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

@Composable
fun HomeScreen(
    state: HouseholdState,
    activeMonth: String,
    unlockedMemberIds: Set<String> = emptySet(),
    onLockMemberBack: (String) -> Unit = {},
    onShiftMonth: (Long) -> Unit,
    onSelectMember: (String?) -> Unit,
    onSyncRecurring: () -> Unit,
    onAddTx: () -> Unit,
    onScanReceipt: () -> Unit,
    onImportSms: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenSavings: () -> Unit,
    onOpenLedger: () -> Unit,
    onOpenMore: (MoreScreen) -> Unit,
    onEditTx: (TxRecord) -> Unit,
) {
    val lang = state.settings.language
    val hide = state.settings.hideAmounts
    val selectedMember = state.settings.selectedMemberId

    val expectedIncome = remember(state.members, selectedMember) {
        if (selectedMember == null) state.members.sumOf { it.monthlyIncomePaise }
        else state.members.firstOrNull { it.id == selectedMember }?.monthlyIncomePaise ?: 0L
    }
    val cashFlow = remember(state.transactions, activeMonth, state.settings, expectedIncome, selectedMember) {
        AccountingEngine.calculateMonthlyCashFlow(
            transactions = state.transactions,
            yearMonth = activeMonth,
            openingBalancePaise = state.settings.openingBalancePaise,
            planningIncomeOverridePaise = state.settings.planningIncomeOverridePaise,
            expectedMonthlyIncomePaise = expectedIncome,
            selectedMemberId = selectedMember,
        )
    }
    val prevExpensePaise = remember(state.transactions, activeMonth, selectedMember) {
        val prevYm = runCatching { YearMonth.parse(activeMonth).minusMonths(1).toString() }.getOrDefault("")
        if (prevYm.isBlank()) 0L
        else AccountingEngine.filterByMember(state.transactions, selectedMember)
            .filter { it.date.startsWith(prevYm) && it.type == TxType.EXPENSE.key }
            .sumOf { it.amountPaise }
    }
    val netWorth = remember(state, selectedMember) { AccountingEngine.calculateNetWorth(state, selectedMember) }
    val trend = remember(state.transactions, activeMonth, selectedMember) {
        AccountingEngine.lastFiveMonthsTrend(state.transactions, activeMonth, selectedMember)
    }
    val catBreakdown = remember(state.transactions, activeMonth, selectedMember) {
        AccountingEngine.expenseByCategory(state.transactions, activeMonth, selectedMember).take(6)
    }
    val memberContribs = remember(state.members, state.transactions, activeMonth) {
        AccountingEngine.calculateMemberContributions(state.members, state.transactions, activeMonth)
    }
    val insights = remember(state, cashFlow) { IntelligenceEngine.generate(state, cashFlow).take(3) }
    val activeStrategy = remember(state.settings.activeStrategyId) { StrategyEngine.byId(state.settings.activeStrategyId) }
    val upcomingBills = remember(state.billDeadlines) { state.billDeadlines.filter { !it.isPaid }.sortedBy { it.dueDate }.take(3) }
    val recentTxs = remember(state.transactions, selectedMember) {
        AccountingEngine.filterByMember(state.transactions, selectedMember).sortedByDescending { it.date }.take(5)
    }
    val membersById = remember(state.members) { state.members.associateBy { it.id } }
    val activeLoans = remember(state.loans, selectedMember) {
        if (selectedMember == null) state.loans else state.loans.filter { it.memberId == selectedMember }
    }
    val totalGoalTarget = remember(state.goals, selectedMember) {
        val g = if (selectedMember == null) state.goals else state.goals.filter { it.ownerMemberId == null || it.ownerMemberId == selectedMember }
        g.sumOf { it.targetPaise }
    }
    val monthLabel = remember(activeMonth) {
        runCatching {
            val ym = YearMonth.parse(activeMonth)
            "${ym.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${ym.year}"
        }.getOrDefault(activeMonth)
    }
    val incomeBase = maxOf(cashFlow.incomePaise, state.settings.planningIncomeOverridePaise, expectedIncome)
    val alertEnvelopes = remember(state.transactions, state.categoryBudgets, activeMonth, selectedMember) {
        PeriodAnalytics.categoryBudgetStatuses(state.transactions, state.categoryBudgets, activeMonth, selectedMember)
            .filter { it.isOverBudget || it.isNearLimit }
    }
    val extraEmiHint = remember(activeLoans, hide) {
        if (activeLoans.isEmpty()) null
        else {
            var totalMonthsSaved = 0
            var totalInterestSaved = 0L
            for (loan in activeLoans) {
                val extraMonthly = loan.emiPaise / 12L
                if (extraMonthly > 0L && loan.remainingPaise > 0L && loan.tenureMonthsRemaining > 0) {
                    val (mSaved, iSaved) = Calculators.calculatePrepaymentSavings(
                        principalPaise = loan.remainingPaise,
                        annualRatePct = loan.annualInterestPct,
                        tenureMonths = loan.tenureMonthsRemaining,
                        extraMonthlyPaise = extraMonthly,
                    )
                    totalMonthsSaved = maxOf(totalMonthsSaved, mSaved)
                    totalInterestSaved += iSaved
                }
            }
            if (totalInterestSaved > 0L) {
                "1 extra EMI/yr saves up to $totalMonthsSaved mo & ${Money.formatINRCompact(totalInterestSaved, hide)} interest"
            } else null
        }
    }
    val healthScore = remember(incomeBase, cashFlow, netWorth) {
        computeHealthScore(
            incomePaise = incomeBase,
            expensePaise = cashFlow.expensePaise,
            savingsPaise = cashFlow.savingsPaise,
            debtPaymentPaise = cashFlow.debtPaymentPaise,
            totalAssetsPaise = netWorth.liquidCashPaise + netWorth.totalSavingsPaise + netWorth.totalInvestmentsValuePaise,
            totalDebtPaise = netWorth.totalDebtPaise,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Compact Context Bar: Member filter pills + Month Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedMember == null,
                            onClick = { onSelectMember(null) },
                            label = { Text(AppStrings.tr("family", lang)) },
                            leadingIcon = { Icon(Icons.Default.Groups, null, Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("filter_member_all"),
                        )
                    }
                    items(state.members, key = { it.id }) { m ->
                        val isProtected = m.pinHash.isNotBlank()
                        val isUnlocked = m.id in unlockedMemberIds
                        FilterChip(
                            selected = selectedMember == m.id,
                            onClick = { onSelectMember(m.id) },
                            label = { Text(m.name.substringBefore(" ")) },
                            leadingIcon = {
                                if (isProtected && !isUnlocked) {
                                    Icon(Icons.Default.Lock, contentDescription = "PIN protected", modifier = Modifier.size(14.dp))
                                } else {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(m.avatarColorHex)))
                                }
                            },
                        )
                    }
                    val activeProtected = selectedMember?.takeIf { it in unlockedMemberIds }
                    if (activeProtected != null) {
                        item {
                            AssistChip(
                                onClick = { onLockMemberBack(activeProtected) },
                                label = { Text("Lock") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "Lock member", modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.testTag("lock_member_back_chip"),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (selectedMember == null) "Household Snapshot" else "${membersById[selectedMember]?.name?.substringBefore(" ")}'s Snapshot",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onShiftMonth(-1) }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", modifier = Modifier.size(20.dp))
                            }
                            Text(monthLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = { onShiftMonth(1) }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        // Executive Net Worth Hero Card + Health Score Gauge
        item {
            NetWorthHeroCard(
                netWorthPaise = netWorth.netWorthPaise,
                liquidCashPaise = netWorth.liquidCashPaise,
                totalSavingsPaise = netWorth.totalSavingsPaise,
                totalInvestmentsPaise = netWorth.totalInvestmentsValuePaise,
                totalDebtPaise = netWorth.totalDebtPaise,
                healthScore = healthScore,
                hideAmounts = hide,
                language = lang,
            )
        }

        // Quick Action Dock (Add, Scan Bill, SMS/CSV, Sync Dues)
        item {
            QuickActionDock(
                onAddEntry = onAddTx,
                onScanBill = onScanReceipt,
                onImportSms = onImportSms,
                onSyncRecurring = onSyncRecurring,
            )
        }

        // Month-Wise Pulse: Total Expense vs Rest of Income + Safe-to-Spend + Stacked Bar
        item {
            MonthPulseCard(
                monthLabel = monthLabel,
                incomePaise = incomeBase,
                expensePaise = cashFlow.expensePaise,
                prevExpensePaise = prevExpensePaise,
                savingsPaise = cashFlow.savingsPaise,
                debtPaymentPaise = cashFlow.debtPaymentPaise,
                safePerDayPaise = cashFlow.safeToSpendPerDayPaise,
                daysLeft = cashFlow.daysLeftInMonth,
                hideAmounts = hide,
                language = lang,
                onClick = onOpenLedger,
            )
        }

        // Saving Amount Block with Circular Progress Gauge
        item {
            SavingBlockCard(
                totalSavedPaise = netWorth.totalSavingsPaise,
                thisMonthSavedPaise = cashFlow.savingsPaise,
                goalTargetPaise = totalGoalTarget,
                investmentsPaise = netWorth.totalInvestmentsValuePaise,
                hideAmounts = hide,
                language = lang,
                onClick = onOpenSavings,
            )
        }

        // Budget Overspend / Near-Limit Alert Banner
        if (alertEnvelopes.isNotEmpty()) {
            val top = alertEnvelopes.first()
            val isOver = top.isOverBudget
            val bannerColor = if (isOver) ExpenseRose else DebtAmber
            item {
                SffCard(
                    modifier = Modifier.clickable(onClick = onOpenBudget).testTag("home_budget_alert_banner"),
                    containerColor = bannerColor.copy(alpha = 0.11f),
                    contentPadding = 12.dp,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WarningAmber, contentDescription = "Budget alert", tint = bannerColor, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (isOver) "${top.category} is over budget!" else "${top.category} is near budget limit",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = bannerColor,
                            )
                            Text(
                                "${Money.formatINRCompact(top.spentPaise, hide)} of ${Money.formatINRCompact(top.limitPaise, hide)} (${(top.pctUsed * 100).toInt()}%)" +
                                    if (alertEnvelopes.size > 1) " • +${alertEnvelopes.size - 1} more" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("View", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = bannerColor)
                    }
                }
            }
        }

        // Loan & EMI Repayment Block with Repaid % Ring + 1 Extra EMI/yr What-If hint
        item {
            LoanRepaymentBlockCard(
                activeLoanCount = activeLoans.size,
                pendingEmiCount = activeLoans.sumOf { it.tenureMonthsRemaining },
                totalPrincipalPaise = activeLoans.sumOf { it.principalPaise },
                totalPendingPaise = activeLoans.sumOf { it.remainingPaise },
                totalMonthlyEmiPaise = activeLoans.sumOf { it.emiPaise },
                paidThisMonthPaise = cashFlow.debtPaymentPaise,
                hideAmounts = hide,
                language = lang,
                extraEmiHint = extraEmiHint,
                onClick = { onOpenMore(MoreScreen.DEBT) },
            )
        }

        // 6-Month Net Worth Growth Chart
        if (state.netWorthSnapshots.size >= 2) {
            item {
                NetWorthGrowthChartCard(
                    snapshots = state.netWorthSnapshots,
                    hideAmounts = hide,
                )
            }
        }

        // Cash Flow Equation Strip + 6 Compact KPIs
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentPadding = 14.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(AppStrings.tr("cash_flow_eq", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onSyncRecurring, modifier = Modifier.testTag("sync_recurring_btn")) {
                        Icon(Icons.Default.Sync, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.tr("sync_recurring", lang), fontSize = 12.sp)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    EqStat(AppStrings.tr("opening", lang), cashFlow.openingBalancePaise, hide, MaterialTheme.colorScheme.onSecondaryContainer)
                    EqStat(AppStrings.tr("income", lang), cashFlow.incomePaise, hide, IncomeGreen)
                    EqStat(AppStrings.tr("closing", lang), cashFlow.closingBalancePaise, hide, MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    EqStat(AppStrings.tr("expense", lang), cashFlow.expensePaise, hide, ExpenseRose)
                    EqStat(AppStrings.tr("savings", lang), cashFlow.savingsPaise, hide, SavingTeal)
                    EqStat(AppStrings.tr("debt", lang), cashFlow.debtPaymentPaise, hide, DebtAmber)
                }
                if (cashFlow.transferVolumePaise > 0L) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Internal transfers excluded: ${Money.formatINR(cashFlow.transferVolumePaise, hide)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TransferBlue,
                    )
                }
            }
        }

        // Upcoming Bills & Deadlines with Urgency Tags
        item {
            val today = LocalDate.now()
            SffCard {
                SectionHeader(AppStrings.tr("upcoming_bills", lang), "View All", onOpenCalendar)
                if (upcomingBills.isEmpty()) {
                    Text("No pending deadlines.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    upcomingBills.forEachIndexed { idx, b ->
                        val daysAway = runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(b.dueDate)) }.getOrDefault(99L)
                        val urgencyColor = when {
                            daysAway < 0 -> ExpenseRose
                            daysAway <= 7 -> DebtAmber
                            else -> MaterialTheme.colorScheme.primary
                        }
                        val urgencyLabel = when {
                            daysAway < 0 -> "Overdue"
                            daysAway == 0L -> "Due today"
                            daysAway <= 30 -> "In ${daysAway}d"
                            else -> b.dueDate
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(b.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${b.category} • $urgencyLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = urgencyColor,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (b.amountPaise > 0L) {
                                MoneyText(b.amountPaise, hide, fontSizeSp = 14f, fontWeight = FontWeight.Bold)
                            } else {
                                Text("Filing", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (idx < upcomingBills.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }

        // Upgraded 5-Month Trend Chart
        item {
            TrendBarChartCard(
                title = AppStrings.tr("monthly_trend", lang),
                trend = trend,
                hideAmounts = hide,
            )
        }

        // Upgraded Expense Donut Chart with centered total
        if (catBreakdown.isNotEmpty()) {
            item {
                ExpenseDonutCard(
                    title = AppStrings.tr("expense_breakdown", lang),
                    catBreakdown = catBreakdown,
                    hideAmounts = hide,
                )
            }
        }

        // Active Strategy Progress
        item {
            val targetSave = activeStrategy.targetMonthlyRule(incomeBase, cashFlow.expensePaise + cashFlow.debtPaymentPaise)
            val progress = if (targetSave > 0L) (cashFlow.savingsPaise.toFloat() / targetSave.toFloat()).coerceIn(0f, 1f) else 0f
            SffCard {
                SectionHeader(AppStrings.tr("active_strategy", lang), "Change", onOpenBudget)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CircularGauge(progress = progress, color = SavingTeal, centerText = "${(progress * 100).toInt()}%", size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("#${activeStrategy.number} ${activeStrategy.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(activeStrategy.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        Text(
                            "${Money.formatINR(cashFlow.savingsPaise, hide)} / ${Money.formatINR(targetSave, hide)} target",
                            style = MaterialTheme.typography.labelSmall,
                            color = SavingTeal,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // Family Contributions Leaderboard
        item {
            SffCard {
                SectionHeader(AppStrings.tr("family_contributions", lang), "Manage", { onOpenMore(MoreScreen.FAMILY) })
                memberContribs.forEachIndexed { i, mc ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        MemberAvatar(mc.member, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(mc.member.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Inc ${Money.formatINRCompact(mc.incomePaise, hide)} • Exp ${Money.formatINRCompact(mc.expensePaise, hide)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Saved", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(mc.savingsPaise, hide, color = SavingTeal, fontSizeSp = 13f, fontWeight = FontWeight.Bold, compact = true)
                        }
                    }
                    if (i < memberContribs.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // Investment Mix
        if (state.investments.isNotEmpty()) {
            val totalInv = state.investments.sumOf { it.currentValuePaise }.coerceAtLeast(1L)
            val byType = state.investments.groupBy { it.assetType }.mapValues { (_, l) -> l.sumOf { it.currentValuePaise } }.toList().sortedByDescending { it.second }
            item {
                SffCard {
                    SectionHeader(AppStrings.tr("investment_mix", lang), "Portfolio", { onOpenMore(MoreScreen.INVESTMENTS) })
                    Spacer(Modifier.height(6.dp))
                    byType.take(4).forEach { (type, valPaise) ->
                        val pct = (valPaise * 100L / totalInv).toInt()
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("$type ($pct%)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            MoneyText(valPaise, hide, fontSizeSp = 12f, compact = true)
                        }
                        LinearProgressIndicator(
                            progress = { (valPaise.toFloat() / totalInv.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }
        }

        // Top 3 Insights
        if (insights.isNotEmpty()) {
            item {
                SffCard {
                    SectionHeader(AppStrings.tr("top_insights", lang), "All", { onOpenMore(MoreScreen.INSIGHTS) })
                    insights.forEachIndexed { idx, ins ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                            Icon(
                                when (ins.severity) {
                                    "warn" -> Icons.Default.WarningAmber
                                    "good" -> Icons.Default.CheckCircle
                                    else -> Icons.Default.Lightbulb
                                },
                                contentDescription = null,
                                tint = when (ins.severity) {
                                    "warn" -> DebtAmber
                                    "good" -> IncomeGreen
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(18.dp).padding(top = 2.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ins.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(ins.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (idx < insights.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }

        // Recent Activity
        item {
            SffCard {
                SectionHeader(AppStrings.tr("recent_activity", lang), "All", onOpenLedger)
                if (recentTxs.isEmpty()) {
                    EmptyHint(AppStrings.tr("no_data", lang))
                } else {
                    recentTxs.forEachIndexed { i, tx ->
                        val mem = membersById[tx.memberId]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditTx(tx) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MemberAvatar(mem, size = 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tx.description.ifBlank { tx.category }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${tx.date} • ${tx.category} • ${tx.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            MoneyText(tx.amountPaise, hide, color = txTypeColor(tx.type), fontSizeSp = 13f, fontWeight = FontWeight.SemiBold)
                        }
                        if (i < recentTxs.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun EqStat(label: String, paise: Long, hide: Boolean, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MoneyText(paise, hide, color = color, fontSizeSp = 13f, fontWeight = FontWeight.Bold, compact = true)
    }
}
