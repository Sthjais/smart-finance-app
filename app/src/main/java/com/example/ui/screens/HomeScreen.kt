package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.*
import com.example.service.StatementParser
import com.example.ui.MoreScreen
import com.example.ui.components.*
import com.example.ui.screens.home.*
import com.example.ui.theme.LocalSffTokens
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
    onVoiceAdd: () -> Unit,
    onScanReceipt: () -> Unit,
    onImportSms: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenSavings: () -> Unit,
    onOpenLedger: () -> Unit,
    onOpenLedgerCategory: (String) -> Unit = {},
    onOpenMore: (MoreScreen) -> Unit,
    onEditTx: (TxRecord) -> Unit,
    onQuickRepeatTx: (TxRecord) -> Unit = {},
    onOpenMonthlyClosing: (Long) -> Unit = {},
    onLogClipboardTx: (TxRecord) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lang = state.settings.language
    val hide = state.settings.hideAmounts
    val selectedMember = state.settings.selectedMemberId
    val extras = LocalSffTokens.current
    val haptics = LocalHapticFeedback.current

    var dismissedClipHash by remember { mutableStateOf(0) }
    var clipCandidate by remember { mutableStateOf<Pair<Int, TxRecord>?>(null) }

    fun inspectClipboard() {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
            if (clipText.length < 14 || clipText.length > 600) {
                clipCandidate = null
                return
            }
            val lower = clipText.lowercase()
            val looksLikeBankMsg = listOf("debited", "credited", "spent", "paid", "upi", "rs", "inr", "₹", "acct", "card").count { lower.contains(it) } >= 2
            if (!looksLikeBankMsg) {
                clipCandidate = null
                return
            }
            val hash = clipText.hashCode()
            if (hash == dismissedClipHash) return
            val parsed = StatementParser.parseSmsBlock(clipText, state.transactions).firstOrNull { !it.isDuplicate && it.amountPaise > 0L }
            if (parsed != null) {
                val memId = selectedMember ?: state.members.firstOrNull()?.id.orEmpty()
                clipCandidate = hash to parsed.toTxRecord(memId)
            } else {
                clipCandidate = null
            }
        }
    }

    DisposableEffect(lifecycleOwner, state.transactions.size) {
        inspectClipboard()
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) inspectClipboard()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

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
        AccountingEngine.filterByMember(state.transactions, selectedMember).sortedByDescending { it.date }.take(6)
    }
    val topMonthExpenses = remember(state.transactions, activeMonth, selectedMember) {
        AccountingEngine.filterByMember(state.transactions, selectedMember)
            .filter { it.date.startsWith(activeMonth) && it.type == TxType.EXPENSE.key }
            .sortedByDescending { it.amountPaise }
            .take(3)
    }
    val quickRepeatItems = remember(state.transactions, selectedMember) {
        val expenses = AccountingEngine.filterByMember(state.transactions, selectedMember)
            .filter { it.type == TxType.EXPENSE.key && it.amountPaise > 0L }
        expenses.groupBy { "${it.description.trim().lowercase()}|${it.category}|${it.amountPaise}" }
            .values
            .sortedWith(compareByDescending<List<TxRecord>> { it.size }.thenByDescending { it.maxOf { t -> t.date } })
            .map { it.first() }
            .take(5)
    }
    val sevenDaySpend = remember(state.transactions, selectedMember) {
        val today = LocalDate.now()
        val filtered = AccountingEngine.filterByMember(state.transactions, selectedMember)
            .filter { it.type == TxType.EXPENSE.key }
        (6L downTo 0L).map { offset ->
            val d = today.minusDays(offset)
            val dateStr = d.toString()
            val lbl = d.dayOfWeek.name.take(2).lowercase().replaceFirstChar { it.uppercase() }
            lbl to filtered.filter { it.date == dateStr }.sumOf { it.amountPaise }
        }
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

    val (dailyAvgPaise, projectedMonthEndPaise) = remember(activeMonth, cashFlow.expensePaise) {
        val ym = runCatching { YearMonth.parse(activeMonth) }.getOrElse { YearMonth.now() }
        val today = LocalDate.now()
        val elapsed = if (ym == YearMonth.from(today)) today.dayOfMonth.coerceAtLeast(1) else ym.lengthOfMonth()
        val avg = cashFlow.expensePaise / elapsed.toLong()
        avg to (avg * ym.lengthOfMonth().toLong())
    }

    val envelopeStatuses = remember(state.transactions, state.categoryBudgets, activeMonth, selectedMember) {
        PeriodAnalytics.categoryBudgetStatuses(state.transactions, state.categoryBudgets, activeMonth, selectedMember)
    }
    val alertEnvelopes = remember(envelopeStatuses) {
        envelopeStatuses.filter { it.isOverBudget || it.isNearLimit }
    }
    val cashflowForecast = remember(cashFlow.closingBalancePaise, state.billDeadlines, state.recurringSchedules, activeMonth) {
        PeriodAnalytics.calculateCashflowForecast(
            currentClosingPaise = cashFlow.closingBalancePaise,
            billDeadlines = state.billDeadlines,
            recurringSchedules = state.recurringSchedules,
            yearMonth = activeMonth,
        )
    }
    val subScan = remember(state.transactions) { SubscriptionDetector.scan(state.transactions) }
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Context Bar: Pill Member Filters + Month Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedMember == null,
                            onClick = { onSelectMember(null) },
                            label = { Text(AppStrings.tr("family", lang), fontWeight = FontWeight.SemiBold) },
                            leadingIcon = { Icon(Icons.Default.Groups, null, Modifier.size(16.dp)) },
                            shape = CircleShape,
                            modifier = Modifier.testTag("filter_member_all"),
                        )
                    }
                    items(state.members, key = { it.id }) { m ->
                        val isProtected = m.pinHash.isNotBlank()
                        val isUnlocked = m.id in unlockedMemberIds
                        FilterChip(
                            selected = selectedMember == m.id,
                            onClick = { onSelectMember(m.id) },
                            label = { Text(m.name.substringBefore(" "), fontWeight = FontWeight.SemiBold) },
                            shape = CircleShape,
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
                                shape = CircleShape,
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
                        if (selectedMember == null) AppStrings.tr("spending_dashboard", lang) else "${membersById[selectedMember]?.name?.substringBefore(" ")} • ${AppStrings.tr("spending_dashboard", lang)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onShiftMonth(-1) }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", modifier = Modifier.size(20.dp))
                            }
                            Text(monthLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onShiftMonth(1) }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        // Compact Live Markets Ticker Pill (1-tap access since Markets lives in More on 5-tab bar)
        val mk = state.marketOverview
        if (mk.gold24kPerGramPaise > 0L || mk.nifty50 > 0.0 || mk.usdInr > 0.0) {
            item {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable { onOpenMore(MoreScreen.MARKETS) }
                        .testTag("home_markets_ticker_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.ShowChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            val parts = buildList {
                                if (mk.gold24kPerGramPaise > 0L) add("Gold ${Money.formatINRCompact(mk.gold24kPerGramPaise, hide)}/g")
                                if (mk.nifty50 > 0.0) add("Nifty ${String.format(java.util.Locale.US, "%.0f", mk.nifty50)}")
                                if (mk.usdInr > 0.0) add("USD ₹${String.format(java.util.Locale.US, "%.1f", mk.usdInr)}")
                            }
                            Text(
                                parts.joinToString("  •  "),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open Markets", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Primary Hero Card: Total Monthly Spend (NO Net Worth on Home)
        item {
            MonthlySpendHeroCard(
                monthLabel = monthLabel,
                incomePaise = incomeBase,
                expensePaise = cashFlow.expensePaise,
                prevExpensePaise = prevExpensePaise,
                savingsPaise = cashFlow.savingsPaise,
                debtPaymentPaise = cashFlow.debtPaymentPaise,
                safePerDayPaise = cashFlow.safeToSpendPerDayPaise,
                daysLeft = cashFlow.daysLeftInMonth,
                healthScore = healthScore,
                totalAssetsPaise = netWorth.liquidCashPaise + netWorth.totalSavingsPaise + netWorth.totalInvestmentsValuePaise,
                totalDebtPaise = netWorth.totalDebtPaise,
                pendingBillsPaise = cashflowForecast.totalPendingOutflowPaise,
                pendingBillsCount = cashflowForecast.pendingCount,
                projectedClosingPaise = cashflowForecast.projectedClosingPaise,
                hideAmounts = hide,
                language = lang,
                onOpenLedger = onOpenLedger,
            )
        }

        // 1-Tap Clipboard UPI/SMS Quick Paste Banner (zero SMS permission!)
        clipCandidate?.let { (hash, parsedTx) ->
            item {
                SffCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    contentPadding = 14.dp,
                    modifier = Modifier.testTag("home_clipboard_paste_card"),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (lang == "hi") "कॉपी किया गया लेन-देन जोड़ें?" else "Log copied transaction?",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "${parsedTx.description.ifBlank { parsedTx.category }} • ${Money.formatINRCompact(parsedTx.amountPaise, hide)} (${parsedTx.paymentMethod})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = {
                                dismissedClipHash = hash
                                clipCandidate = null
                            },
                            modifier = Modifier.testTag("clipboard_dismiss_btn"),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss copied transaction", modifier = Modifier.size(18.dp))
                        }
                        FilledTonalButton(
                            onClick = {
                                dismissedClipHash = hash
                                clipCandidate = null
                                onLogClipboardTx(parsedTx)
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("clipboard_log_btn"),
                        ) {
                            Text(if (lang == "hi") "जोड़ें" else "Log", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Quick Action Dock (Add, Voice, Scan, SMS/CSV)
        item {
            QuickActionDock(
                onAddEntry = onAddTx,
                onVoiceAdd = onVoiceAdd,
                onScanBill = onScanReceipt,
                onImportSms = onImportSms,
                language = lang,
            )
        }

        // Smart Leftover Cash Decision Card (bank cash always remains in bank!)
        val leftoverPaise = incomeBase - cashFlow.expensePaise - cashFlow.savingsPaise - cashFlow.debtPaymentPaise
        if (leftoverPaise > 0L && state.settings.lastClosedMonth != activeMonth) {
            item {
                SffCard(
                    modifier = Modifier
                        .clickable { onOpenMonthlyClosing(leftoverPaise) }
                        .testTag("home_leftover_cash_card"),
                    containerColor = extras.positive.copy(alpha = 0.10f),
                    contentPadding = 16.dp,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(extras.positive.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = extras.positive, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (lang == "hi") "बची हुई नकदी: ${Money.formatINRCompact(leftoverPaise, hide)}"
                                else "Leftover Cash: ${Money.formatINRCompact(leftoverPaise, hide)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = extras.positive,
                            )
                            Text(
                                if (lang == "hi") "पैसा बैंक में सुरक्षित है — तय करें कि इसका क्या करना है।"
                                else "Still in your bank — decide whether to keep, earmark to a goal, or prepay debt.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            if (lang == "hi") "चुनें" else "Decide",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = extras.positive,
                        )
                    }
                }
            }
        }

        // Quick-Repeat Frequent Expenses Strip
        if (quickRepeatItems.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        AppStrings.tr("quick_repeat", lang),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickRepeatItems, key = { "qr_${it.id}" }) { sample ->
                            AssistChip(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onQuickRepeatTx(sample)
                                },
                                shape = CircleShape,
                                leadingIcon = {
                                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                },
                                label = {
                                    Text(
                                        "${sample.description.ifBlank { AppStrings.categoryLabel(sample.category, lang) }.take(14)} • ${Money.formatINRCompact(sample.amountPaise, hide)}",
                                        maxLines = 1,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                modifier = Modifier.testTag("quick_repeat_${sample.id}"),
                            )
                        }
                    }
                }
            }
        }

        // Minimalist Expense Donut Chart for Category Breakdown
        if (catBreakdown.isNotEmpty()) {
            item {
                ExpenseDonutCard(
                    title = AppStrings.tr("expense_breakdown", lang),
                    catBreakdown = catBreakdown,
                    hideAmounts = hide,
                    onSelectCategory = onOpenLedgerCategory,
                )
            }
        }

        // Budget Pace & Cash Flow Allocation Bar
        item {
            MonthlyAllocationPaceCard(
                incomePaise = incomeBase,
                expensePaise = cashFlow.expensePaise,
                savingsPaise = cashFlow.savingsPaise,
                debtPaymentPaise = cashFlow.debtPaymentPaise,
                dailyAvgPaise = dailyAvgPaise,
                projectedMonthEndExpensePaise = projectedMonthEndPaise,
                hideAmounts = hide,
                onOpenBudget = onOpenBudget,
            )
        }

        // Overspend / Near-Limit Alert Banner
        if (alertEnvelopes.isNotEmpty()) {
            val top = alertEnvelopes.first()
            val isOver = top.isOverBudget
            val bannerColor = if (isOver) extras.alert else extras.warning
            item {
                SffCard(
                    modifier = Modifier.clickable(onClick = onOpenBudget).testTag("home_budget_alert_banner"),
                    containerColor = bannerColor.copy(alpha = 0.12f),
                    contentPadding = 16.dp,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WarningAmber, contentDescription = "Budget alert", tint = bannerColor, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (isOver) "${top.category} is over budget!" else "${top.category} is near budget limit",
                                style = MaterialTheme.typography.titleSmall,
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
                        Text("View", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = bannerColor)
                    }
                }
            }
        }

        // Subscription Renewal & Price-Hike Alert Card
        if (subScan.subscriptions.isNotEmpty()) {
            item {
                val hasHike = subScan.hikeCount > 0
                val cardTint = if (hasHike) extras.alert.copy(alpha = 0.10f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                val accent = if (hasHike) extras.alert else MaterialTheme.colorScheme.primary
                SffCard(
                    modifier = Modifier
                        .clickable(onClick = onOpenCalendar)
                        .testTag("home_subscriptions_alert_card"),
                    containerColor = cardTint,
                    contentPadding = 16.dp,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Autorenew, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (lang == "hi") {
                                    if (hasHike) "${subScan.hikeCount} सब्सक्रिप्शन महंगे हुए!" else "${subScan.subscriptions.size} आवर्ती सब्सक्रिप्शन"
                                } else {
                                    if (hasHike) "${subScan.hikeCount} Subscription Price Hike${if (subScan.hikeCount == 1) "" else "s"}" else "${subScan.subscriptions.size} Recurring Subscriptions"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                            )
                            Text(
                                if (lang == "hi") "अनुमानित ${Money.formatINRCompact(subScan.totalMonthlyBurnPaise, hide)}/माह • कैलेंडर में ट्रैक करें"
                                else "Est. ${Money.formatINRCompact(subScan.totalMonthlyBurnPaise, hide)}/mo • Tap to track in Bill Calendar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            if (lang == "hi") "देखें" else "Review",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                        )
                    }
                }
            }
        }

        // 7-Day Daily Spending Rhythm Bar Chart
        item {
            DailySpendingRhythmCard(dailySpend = sevenDaySpend, hideAmounts = hide)
        }

        // Top 3 Expenses / Merchants with Soft Pastel Circular Badges
        item {
            TopMerchantsCard(
                topTxs = topMonthExpenses,
                hideAmounts = hide,
                onEditTx = onEditTx,
                onOpenLedger = onOpenLedger,
            )
        }

        // Budget Envelopes Snapshot (top 3 caps right on Home)
        if (envelopeStatuses.isNotEmpty()) {
            item {
                SffCard {
                    SectionHeader("Category Envelopes", "Manage", onOpenBudget)
                    Spacer(Modifier.height(6.dp))
                    envelopeStatuses.take(3).forEachIndexed { idx, st ->
                        val barColor = when {
                            st.isOverBudget -> extras.alert
                            st.isNearLimit -> extras.warning
                            else -> extras.positive
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenLedgerCategory(st.category) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryIconBadge(st.category, size = 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(st.category, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${Money.formatINRCompact(st.spentPaise, hide)} / ${Money.formatINRCompact(st.limitPaise, hide)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = barColor,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                LinearProgressIndicator(
                                    progress = { st.pctUsed.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                )
                            }
                        }
                        if (idx < minOf(2, envelopeStatuses.lastIndex)) Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }

        // Saving Amount & Goals Progress Block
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

        // Loan & EMI Repayment Block + 1 Extra EMI/yr What-If Hint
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

        // Upcoming Bills & Deadlines with Urgency Tags
        item {
            val today = LocalDate.now()
            SffCard {
                SectionHeader(AppStrings.tr("upcoming_bills", lang), "View All", onOpenCalendar)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onSyncRecurring, shape = CircleShape, modifier = Modifier.testTag("sync_recurring_btn")) {
                        Icon(Icons.Default.Sync, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.tr("sync_recurring", lang), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (upcomingBills.isEmpty()) {
                    Text("No pending deadlines.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    upcomingBills.forEachIndexed { idx, b ->
                        val daysAway = runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(b.dueDate)) }.getOrDefault(99L)
                        val urgencyColor = when {
                            daysAway < 0 -> extras.alert
                            daysAway <= 7 -> extras.warning
                            else -> MaterialTheme.colorScheme.primary
                        }
                        val urgencyLabel = when {
                            daysAway < 0 -> "Overdue"
                            daysAway == 0L -> "Due today"
                            daysAway <= 30 -> "In ${daysAway}d"
                            else -> b.dueDate
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                CategoryIconBadge(b.category, size = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(b.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${b.category} • $urgencyLabel", style = MaterialTheme.typography.labelSmall, color = urgencyColor, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (b.amountPaise > 0L) {
                                MoneyText(b.amountPaise, hide, fontSizeSp = 15f, fontWeight = FontWeight.Bold)
                            } else {
                                Text("Filing", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (idx < upcomingBills.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }

        // 5-Month Trend Chart (Palette-aware: Lime & Mint in Dark Fintech!)
        item {
            TrendBarChartCard(
                title = AppStrings.tr("monthly_trend", lang),
                trend = trend,
                hideAmounts = hide,
            )
        }

        // Active Strategy Progress
        item {
            val targetSave = activeStrategy.targetMonthlyRule(incomeBase, cashFlow.expensePaise + cashFlow.debtPaymentPaise)
            val progress = if (targetSave > 0L) (cashFlow.savingsPaise.toFloat() / targetSave.toFloat()).coerceIn(0f, 1f) else 0f
            SffCard {
                SectionHeader(AppStrings.tr("active_strategy", lang), "Change", onOpenBudget)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CircularGauge(progress = progress, color = MaterialTheme.colorScheme.primary, centerText = "${(progress * 100).toInt()}%", size = 54.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("#${activeStrategy.number} ${activeStrategy.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(activeStrategy.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        Text(
                            "${Money.formatINR(cashFlow.savingsPaise, hide)} / ${Money.formatINR(targetSave, hide)} target",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.positive,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Family Contributions (only when >1 member)
        if (memberContribs.size > 1) {
            item {
                SffCard {
                    SectionHeader(AppStrings.tr("family_contributions", lang), "Manage", { onOpenMore(MoreScreen.FAMILY) })
                    memberContribs.forEachIndexed { i, mc ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            MemberAvatar(mc.member, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(mc.member.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("Inc ${Money.formatINRCompact(mc.incomePaise, hide)} • Spend ${Money.formatINRCompact(mc.expensePaise, hide)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Saved", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                MoneyText(mc.savingsPaise, hide, color = extras.positive, fontSizeSp = 14f, fontWeight = FontWeight.Bold, compact = true)
                            }
                        }
                        if (i < memberContribs.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }

        // Top 3 Smart Insights
        if (insights.isNotEmpty()) {
            item {
                SffCard {
                    SectionHeader(AppStrings.tr("top_insights", lang), "All", { onOpenMore(MoreScreen.INSIGHTS) })
                    insights.forEachIndexed { idx, ins ->
                        val tint = when (ins.severity) {
                            "warn" -> extras.warning
                            "good" -> extras.positive
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) {
                            Icon(
                                when (ins.severity) {
                                    "warn" -> Icons.Default.WarningAmber
                                    "good" -> Icons.Default.CheckCircle
                                    else -> Icons.Default.Lightbulb
                                },
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(20.dp).padding(top = 2.dp),
                            )
                            Spacer(Modifier.width(10.dp))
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

        // Recent Activity with Clean Pastel Circular Category Icons
        item {
            SffCard {
                SectionHeader(AppStrings.tr("recent_activity", lang), "View All", onOpenLedger)
                if (recentTxs.isEmpty()) {
                    EmptyHint("Tap + or Voice to log your first transaction!")
                } else {
                    recentTxs.forEachIndexed { i, tx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditTx(tx) }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryIconBadge(tx.category, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tx.description.ifBlank { tx.category },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${tx.date} • ${AppStrings.categoryLabel(tx.category, lang)} • ${tx.paymentMethod}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            MoneyText(tx.amountPaise, hide, color = txTypeColor(tx.type), fontSizeSp = 15f, fontWeight = FontWeight.Bold)
                        }
                        if (i < recentTxs.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(78.dp)) }
    }
}
