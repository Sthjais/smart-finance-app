package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.components.SffFormDialog
import com.example.ui.theme.LocalSffTokens

@Composable
fun BudgetScreen(
    state: HouseholdState,
    activeMonth: String,
    onSelectStrategy: (String) -> Unit,
    onSavePlanningIncome: (Long) -> Unit,
    onSaveCategoryBudget: (String, Long) -> Unit = { _, _ -> },
) {
    val lang = state.settings.language
    val hide = state.settings.hideAmounts
    val extras = LocalSffTokens.current
    val expectedInc = remember(state.members) { state.members.sumOf { it.monthlyIncomePaise } }
    val cashFlow = remember(state.transactions, activeMonth, state.settings, expectedInc) {
        AccountingEngine.calculateMonthlyCashFlow(
            state.transactions, activeMonth, state.settings.openingBalancePaise,
            state.settings.planningIncomeOverridePaise, expectedInc,
        )
    }

    var incomeInput by remember(state.settings.planningIncomeOverridePaise) {
        mutableStateOf(
            if (state.settings.planningIncomeOverridePaise > 0L)
                "%.0f".format(Money.fromPaise(state.settings.planningIncomeOverridePaise))
            else ""
        )
    }
    var groupFilter by remember { mutableStateOf("All") }
    var showAllStrategies by remember { mutableStateOf(false) }
    var editingEnvelope by remember { mutableStateOf<Pair<String, Long>?>(null) } // category to currentLimitPaise

    val subScan = remember(state.transactions) { SubscriptionDetector.scan(state.transactions) }

    val context = LocalContext.current
    var rolloverCategories by remember { mutableStateOf(BudgetRolloverPrefs.getEnabledCategories(context)) }
    val envelopeStatuses = remember(state.transactions, state.categoryBudgets, activeMonth, state.settings.selectedMemberId, rolloverCategories) {
        PeriodAnalytics.categoryBudgetStatuses(
            transactions = state.transactions,
            budgets = state.categoryBudgets,
            yearMonth = activeMonth,
            memberId = state.settings.selectedMemberId,
            rolloverCategories = rolloverCategories,
        )
    }

    val autoBaseIncome = maxOf(cashFlow.incomePaise, expectedInc)
    val hasOverride = state.settings.planningIncomeOverridePaise > 0L
    val baseIncome = if (hasOverride) state.settings.planningIncomeOverridePaise else autoBaseIncome
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val allFilteredStrategies = remember(groupFilter) {
        if (groupFilter == "All") StrategyEngine.ALL_STRATEGIES
        else StrategyEngine.ALL_STRATEGIES.filter { it.group == groupFilter }
    }
    val strategies = remember(allFilteredStrategies, showAllStrategies, state.settings.activeStrategyId, groupFilter) {
        if (showAllStrategies || groupFilter != "All") {
            allFilteredStrategies
        } else {
            val top = allFilteredStrategies.take(5)
            val activeStrat = allFilteredStrategies.firstOrNull { it.id == state.settings.activeStrategyId }
            if (activeStrat != null && top.none { it.id == activeStrat.id }) listOf(activeStrat) + top.take(4) else top
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(AppStrings.tr("planning_budget", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (hasOverride) {
                        TextButton(
                            onClick = {
                                incomeInput = ""
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                onSavePlanningIncome(0L)
                            },
                            modifier = Modifier.testTag("reset_planning_income_btn"),
                        ) {
                            Text(if (lang == "hi") "रीसेट" else "Reset")
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (hasOverride) {
                        if (lang == "hi") "सक्रिय ओवरराइड: ${Money.formatINR(baseIncome, hide)} / माह"
                        else "Override active: ${Money.formatINR(baseIncome, hide)} / month"
                    } else {
                        if (lang == "hi") "सक्रिय आधार (ऑटो): ${Money.formatINR(baseIncome, hide)} / माह"
                        else "Active base (auto): ${Money.formatINR(baseIncome, hide)} / month"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (hasOverride) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (hasOverride) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = incomeInput,
                        onValueChange = { incomeInput = it },
                        label = { Text(if (lang == "hi") "मासिक वेतन ओवरराइड ₹" else "Override Salary ₹") },
                        placeholder = { Text("e.g. 150000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("planning_income_input"),
                    )
                    Button(
                        onClick = {
                            val parsed = Money.parseRupeesToPaise(incomeInput.replace(",", "").trim())
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onSavePlanningIncome(parsed)
                        },
                        modifier = Modifier.height(52.dp).testTag("save_planning_income_btn"),
                    ) {
                        Text(AppStrings.tr("save", lang))
                    }
                }
            }
        }

        item {
            val active = StrategyEngine.byId(state.settings.activeStrategyId)
            val targetSave = active.targetMonthlyRule(baseIncome, cashFlow.expensePaise + cashFlow.debtPaymentPaise)
            SffCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text("Active: #${active.number} ${active.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(4.dp))
                Text(active.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Needs (${active.needsPct}%)", style = MaterialTheme.typography.labelSmall)
                        MoneyText(Money.pctOfPaise(baseIncome, active.needsPct.toDouble()), hide, fontSizeSp = 13f, compact = true)
                    }
                    Column {
                        Text("Wants (${active.wantsPct}%)", style = MaterialTheme.typography.labelSmall)
                        MoneyText(Money.pctOfPaise(baseIncome, active.wantsPct.toDouble()), hide, fontSizeSp = 13f, compact = true)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Save/Debt", style = MaterialTheme.typography.labelSmall)
                        MoneyText(targetSave, hide, color = extras.positive, fontSizeSp = 13f, compact = true)
                    }
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { if (targetSave > 0L) (cashFlow.savingsPaise.toFloat() / targetSave.toFloat()).coerceIn(0f, 1f) else 0f },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Category Budget Envelopes + Overspend Alerts
        item {
            SffCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            AppStrings.tr("category_envelopes", lang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        val overCount = envelopeStatuses.count { it.isOverBudget }
                        val nearCount = envelopeStatuses.count { it.isNearLimit }
                        Text(
                            when {
                                overCount > 0 -> "$overCount over budget • $nearCount near limit"
                                nearCount > 0 -> "$nearCount approaching monthly cap"
                                envelopeStatuses.isEmpty() -> if (lang == "hi") "ज्यादा खर्च रोकने के लिए मासिक सीमा तय करें" else "Set monthly ₹ caps to catch overspending early"
                                else -> if (lang == "hi") "सभी ${envelopeStatuses.size} सीमाएं नियंत्रण में हैं" else "All ${envelopeStatuses.size} envelopes are on track"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                overCount > 0 -> extras.alert
                                nearCount > 0 -> extras.warning
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    val allExpCats = remember(state.customCategories) {
                        (EXPENSE_CATEGORIES + state.customCategories.filter { it.type == TxType.EXPENSE.key }.map { it.name }).distinct()
                    }
                    FilledTonalButton(
                        onClick = {
                            val firstUnset = allExpCats.firstOrNull { cat ->
                                state.categoryBudgets.none { it.category == cat }
                            } ?: allExpCats.first()
                            editingEnvelope = firstUnset to 500_000L
                        },
                        modifier = Modifier.testTag("add_budget_envelope_btn"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.tr("set_cap", lang))
                    }
                }

                if (envelopeStatuses.isNotEmpty()) {
                    val configuredCats = remember(state.categoryBudgets) { state.categoryBudgets.map { it.category } }
                    val anyRolloverOn = configuredCats.any { it in rolloverCategories }
                    val totalRolledPaise = envelopeStatuses.sumOf { it.rolloverPaise }
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth().testTag("budget_rollover_master_row"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (lang == "hi") "बचा बजट अगले महीने ले जाएं" else "Roll Over Unused Budget",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    if (anyRolloverOn) {
                                        if (totalRolledPaise > 0L) {
                                            if (lang == "hi") "${Money.formatINRCompact(totalRolledPaise, hide)} पिछले माह से जुड़ा"
                                            else "+${Money.formatINRCompact(totalRolledPaise, hide)} carried in from last month"
                                        } else {
                                            if (lang == "hi") "चालू — बिना खर्च राशि अगले माह जुड़ेगी"
                                            else "Active — unspent amounts carry forward"
                                        }
                                    } else {
                                        if (lang == "hi") "बंद — हर महीने सीमा रीसेट होगी"
                                        else "Off — caps reset to base limit each month"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (totalRolledPaise > 0L) extras.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = anyRolloverOn,
                                onCheckedChange = { enable ->
                                    rolloverCategories = BudgetRolloverPrefs.setAll(context, configuredCats, enable)
                                },
                                modifier = Modifier.testTag("budget_rollover_master_switch"),
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    envelopeStatuses.forEachIndexed { idx, st ->
                        val barColor = when {
                            st.isOverBudget -> extras.alert
                            st.isNearLimit -> extras.warning
                            else -> extras.positive
                        }
                        val pctInt = (st.pctUsed * 100f).toInt()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingEnvelope = st.category to st.limitPaise }
                                .padding(vertical = 6.dp)
                                .testTag("envelope_${st.category}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    if (st.isOverBudget || st.isNearLimit) {
                                        Icon(
                                            Icons.Default.WarningAmber,
                                            contentDescription = if (st.isOverBudget) "Over budget" else "Near limit",
                                            tint = barColor,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(st.category, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    if (st.rolloverPaise > 0L) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(shape = RoundedCornerShape(6.dp), color = extras.positive.copy(alpha = 0.14f), contentColor = extras.positive) {
                                            Text(
                                                "+${Money.formatINRCompact(st.rolloverPaise, hide)}",
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extras.positive,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    if (st.isOverBudget) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(shape = RoundedCornerShape(6.dp), color = extras.alert.copy(alpha = 0.14f), contentColor = extras.alert) {
                                            Text(
                                                "OVER",
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extras.alert,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${Money.formatINRCompact(st.spentPaise, hide)} / ${Money.formatINRCompact(st.effectiveLimitPaise, hide)} ($pctInt%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = barColor,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Edit cap",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            LinearProgressIndicator(
                                progress = { st.pctUsed.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                color = barColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                        if (idx < envelopeStatuses.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }

        // Detected Recurring Subscriptions & Price-Hike Alerts
        if (subScan.subscriptions.isNotEmpty()) {
            item {
                SffCard(modifier = Modifier.testTag("budget_subscriptions_card")) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (lang == "hi") "आवर्ती बिल और सब्सक्रिप्शन" else "Detected Subscriptions & Bills",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (subScan.hikeCount > 0) "${subScan.hikeCount} price hike alert(s) • ${subScan.subscriptions.size} repeating"
                                else "${subScan.subscriptions.size} monthly repeating expense(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (subScan.hikeCount > 0) extras.alert else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        MoneyText(subScan.totalMonthlyBurnPaise, hide, color = MaterialTheme.colorScheme.primary, fontSizeSp = 15f, fontWeight = FontWeight.Bold, compact = true)
                    }
                    Spacer(Modifier.height(8.dp))
                    subScan.subscriptions.take(5).forEachIndexed { idx, sub ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(sub.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${AppStrings.categoryLabel(sub.category, lang)} • ${sub.monthsSeen} mo • ${sub.paymentMethod}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                MoneyText(sub.latestAmountPaise, hide, fontSizeSp = 14f, fontWeight = FontWeight.Bold)
                                if (sub.isPriceHike) {
                                    Text(
                                        "↑ +${Money.formatINRCompact(sub.priceHikePaise, hide)} (${"%.0f".format(sub.priceHikePct)}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extras.alert,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        if (idx < minOf(4, subScan.subscriptions.lastIndex)) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "Budget Allocation", "Savings", "Debt")) { grp ->
                    FilterChip(selected = groupFilter == grp, onClick = { groupFilter = grp }, label = { Text(grp) })
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (groupFilter == "All" && !showAllStrategies)
                        (if (lang == "hi") "शीर्ष 5 बजट रणनीतियाँ" else "Top 5 Recommended Strategies")
                    else AppStrings.tr("strategies_24", lang),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (groupFilter == "All") {
                    TextButton(
                        onClick = { showAllStrategies = !showAllStrategies },
                        modifier = Modifier.testTag("toggle_all_strategies_btn"),
                    ) {
                        Text(if (showAllStrategies) "Show Top 5" else "Show All 24")
                    }
                }
            }
        }

        items(strategies, key = { it.id }) { strat ->
            val selected = strat.id == state.settings.activeStrategyId
            SffCard(
                modifier = Modifier
                    .clickable { onSelectStrategy(strat.id) }
                    .testTag("strategy_${strat.id}"),
                containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("#${strat.number} • ${strat.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(strat.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${strat.group}  |  Target: ${Money.formatINR(strat.targetMonthlyRule(baseIncome, cashFlow.expensePaise + cashFlow.debtPaymentPaise), hide)}/mo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (selected) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(64.dp)) }
    }

    editingEnvelope?.let { (initialCat, initialLimitPaise) ->
        var selectedCat by remember(initialCat) { mutableStateOf(initialCat) }
        var limitText by remember(initialCat, initialLimitPaise) {
            mutableStateOf(if (initialLimitPaise > 0L) "%.0f".format(Money.fromPaise(initialLimitPaise)) else "")
        }
        var rolloverEnabled by remember(initialCat) { mutableStateOf(initialCat in rolloverCategories) }
        SffFormDialog(
            onDismissRequest = { editingEnvelope = null },
            title = { Text("Set Category Monthly Cap") },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = Money.parseRupeesToPaise(limitText)
                        onSaveCategoryBudget(selectedCat, parsed)
                        rolloverCategories = BudgetRolloverPrefs.setEnabled(context, selectedCat, if (parsed > 0L) rolloverEnabled else false)
                        editingEnvelope = null
                    },
                    modifier = Modifier.testTag("envelope_save_btn"),
                ) {
                    Text(AppStrings.tr("save", lang))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.categoryBudgets.any { it.category == selectedCat }) {
                        TextButton(onClick = {
                            onSaveCategoryBudget(selectedCat, 0L)
                            editingEnvelope = null
                        }) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { editingEnvelope = null }) { Text("Cancel") }
                }
            },
        ) {
            val pickerCats = remember(state.customCategories) {
                (EXPENSE_CATEGORIES + state.customCategories.filter { it.type == TxType.EXPENSE.key }.map { it.name }).distinct()
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(pickerCats) { cat ->
                    FilterChip(
                        selected = selectedCat == cat,
                        onClick = {
                            selectedCat = cat
                            val existing = state.categoryBudgets.firstOrNull { it.category == cat }?.monthlyLimitPaise ?: 0L
                            if (existing > 0L) limitText = "%.0f".format(Money.fromPaise(existing))
                            rolloverEnabled = cat in rolloverCategories
                        },
                        label = { Text(AppStrings.categoryLabel(cat, lang)) },
                    )
                }
            }
            OutlinedTextField(
                value = limitText,
                onValueChange = { limitText = it },
                label = { Text("Monthly Limit ₹") },
                placeholder = { Text("e.g. 12000 (0 to remove)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("envelope_limit_input"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (lang == "hi") "बची राशि अगले महीने जोड़ें" else "Roll over unused amount",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        if (lang == "hi") "चालू माह का बचा बजट अगले माह जुड़ेगा" else "Carries unspent surplus into next month",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = rolloverEnabled,
                    onCheckedChange = { rolloverEnabled = it },
                    modifier = Modifier.testTag("envelope_rollover_switch"),
                )
            }
        }
    }
}
