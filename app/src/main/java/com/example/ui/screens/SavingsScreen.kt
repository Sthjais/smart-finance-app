package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.EmptyHint
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.components.SffDatePickerField
import com.example.ui.theme.LocalSffTokens
import java.time.LocalDate
import java.util.UUID
import kotlin.math.ceil

@Composable
fun SavingsScreen(
    state: HouseholdState,
    onSaveGoal: (SavingsGoal) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onAddContribution: (goalId: String, memberId: String, amountPaise: Long, note: String) -> Unit,
) {
    val lang = state.settings.language
    val hide = state.settings.hideAmounts
    val extras = LocalSffTokens.current
    val haptics = LocalHapticFeedback.current
    val membersById = remember(state.members) { state.members.associateBy { it.id } }

    var showNewGoal by remember { mutableStateOf(false) }
    var contribGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var expandedWhatIfId by remember { mutableStateOf<String?>(null) }

    val totalTarget = remember(state.goals) { state.goals.sumOf { it.targetPaise } }
    val totalSaved = remember(state.contributions) { state.contributions.sumOf { it.amountPaise } }
    val emergencyRunway = remember(state, totalSaved) {
        val nw = AccountingEngine.calculateNetWorth(state)
        val emergencyGoalSaved = state.goals
            .filter { it.category.contains("emergency", ignoreCase = true) || it.name.contains("emergency", ignoreCase = true) }
            .sumOf { g -> state.contributions.filter { it.goalId == g.id }.sumOf { it.amountPaise } }
        val liquidCorpus = (nw.liquidCashPaise.coerceAtLeast(0L) + emergencyGoalSaved).coerceAtLeast(0L)
        val ym = java.time.YearMonth.now().toString()
        PeriodAnalytics.calculateEmergencyRunway(liquidCorpus, state.transactions, ym, targetMonths = 6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(AppStrings.tr("total_saved_corpus", lang), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        MoneyText(totalSaved, hide, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSizeSp = 24f, fontWeight = FontWeight.Bold)
                        Text(
                            "${if (lang == "hi") "कुल लक्ष्य" else "of"} ${Money.formatINRCompact(totalTarget, hide)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                    FilledTonalButton(onClick = { showNewGoal = true }, shape = CircleShape, modifier = Modifier.testTag("add_goal_btn")) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.tr("goal_label", lang))
                    }
                }
                if (emergencyRunway.avgMonthlyEssentialPaise > 0L) {
                    val runwayColor = when (emergencyRunway.statusTier) {
                        "strong" -> extras.positive
                        "building" -> extras.warning
                        else -> extras.alert
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f))
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().testTag("savings_emergency_runway"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (lang == "hi") "इमरजेंसी फ़ंड रनवे" else "Emergency Fund Runway",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Surface(
                            shape = CircleShape,
                            color = runwayColor.copy(alpha = 0.18f),
                            contentColor = runwayColor,
                        ) {
                            Text(
                                if (hide) "${Money.MASKED} / 6m"
                                else if (lang == "hi") "${String.format(java.util.Locale.US, "%.1f", emergencyRunway.monthsCovered)} / 6 माह"
                                else "${String.format(java.util.Locale.US, "%.1f", emergencyRunway.monthsCovered)} / 6 mo",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { emergencyRunway.progressPct },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        color = runwayColor,
                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (lang == "hi") "लिक्विड नकदी ${Money.formatINRCompact(emergencyRunway.liquidCorpusPaise, hide)} • ज़रूरी खर्च ~${Money.formatINRCompact(emergencyRunway.avgMonthlyEssentialPaise, hide)}/माह"
                        else "Liquid ${Money.formatINRCompact(emergencyRunway.liquidCorpusPaise, hide)} • Essentials ~${Money.formatINRCompact(emergencyRunway.avgMonthlyEssentialPaise, hide)}/mo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.80f),
                    )
                }
            }
        }

        // Festival & Annual Sinking-Fund Templates
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(AppStrings.tr("templates", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(SinkingFundTemplates.ALL, key = { it.id }) { tpl ->
                        val monthlyNeeded = SinkingFundTemplates.monthlySaveNeededPaise(tpl.targetPaise, tpl.monthsAhead)
                        SffCard(
                            modifier = Modifier
                                .width(205.dp)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSaveGoal(
                                        SavingsGoal(
                                            id = "g_${tpl.id}_${UUID.randomUUID().toString().take(4)}",
                                            name = if (lang == "hi") tpl.nameHi else tpl.name,
                                            category = tpl.category,
                                            targetPaise = tpl.targetPaise,
                                            targetDate = SinkingFundTemplates.suggestedTargetDate(tpl.monthsAhead),
                                            priority = tpl.priority,
                                        )
                                    )
                                }
                                .testTag("template_goal_${tpl.id}"),
                            contentPadding = 14.dp,
                        ) {
                            Text(if (lang == "hi") tpl.nameHi else tpl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(tpl.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Spacer(Modifier.height(6.dp))
                            MoneyText(tpl.targetPaise, hide, color = MaterialTheme.colorScheme.primary, fontSizeSp = 15f, fontWeight = FontWeight.Bold, compact = true)
                            Text(
                                "${Money.formatINRCompact(monthlyNeeded, hide)}/${if (lang == "hi") "माह" else "mo"} • ${tpl.monthsAhead}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.positive,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        if (state.goals.isEmpty()) {
            item { EmptyHint(if (lang == "hi") "अभी कोई लक्ष्य नहीं है। ऊपर दिए टेम्पलेट पर टैप करें।" else "No savings goals yet. Tap a template above or + Goal to create one.") }
        } else {
            items(state.goals, key = { it.id }) { goal ->
                val gContribs = state.contributions.filter { it.goalId == goal.id }
                val saved = gContribs.sumOf { it.amountPaise }
                val remaining = (goal.targetPaise - saved).coerceAtLeast(0L)
                val pct = if (goal.targetPaise > 0L) (saved.toFloat() / goal.targetPaise.toFloat()).coerceIn(0f, 1f) else 0f
                val ownerLabel = goal.ownerMemberId?.let { membersById[it]?.name } ?: if (lang == "hi") "साझा परिवार लक्ष्य" else "Shared Family Goal"
                val showSlider = expandedWhatIfId == goal.id
                var monthlySimRupees by remember(goal.id) { mutableFloatStateOf(5000f) }

                SffCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${goal.category} • $ownerLabel • ${DateDisplayFormat.toDisplay(goal.targetDate)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteGoal(goal.id) }) {
                            Icon(Icons.Default.DeleteOutline, AppStrings.tr("delete", lang), Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape),
                        color = extras.positive,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${(pct * 100).toInt()}% • ${Money.formatINRCompact(saved, hide)} / ${Money.formatINRCompact(goal.targetPaise, hide)}", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (remaining > 0L) {
                                TextButton(
                                    onClick = { expandedWhatIfId = if (showSlider) null else goal.id },
                                    modifier = Modifier.testTag("goal_what_if_${goal.id}"),
                                ) {
                                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(if (lang == "hi") "अगर" else "What-If")
                                }
                            }
                            TextButton(onClick = { contribGoal = goal }, modifier = Modifier.testTag("contribute_${goal.id}")) {
                                Text(AppStrings.tr("contribute", lang))
                            }
                        }
                    }

                    // Interactive Goal What-If Slider
                    AnimatedVisibility(visible = showSlider && remaining > 0L) {
                        val simPaise = Money.toPaise(monthlySimRupees.toDouble()).coerceAtLeast(100_00L)
                        val monthsNeeded = ceil(remaining.toDouble() / simPaise.toDouble()).toInt().coerceAtLeast(1)
                        val finishDate = DateDisplayFormat.toDisplay(LocalDate.now().plusMonths(monthsNeeded.toLong()).toString())
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    if (lang == "hi") "मासिक बचत सिमुलेशन" else "If I save monthly",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "${Money.formatINRCompact(simPaise, hide)}/mo",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = monthlySimRupees,
                                onValueChange = { monthlySimRupees = it },
                                valueRange = 500f..50000f,
                                steps = 98,
                                modifier = Modifier.testTag("goal_slider_${goal.id}"),
                            )
                            Text(
                                if (lang == "hi") "लक्ष्य लगभग $monthsNeeded महीनों में ($finishDate) पूरा होगा।"
                                else "Goal reached in ~$monthsNeeded months (est. $finishDate).",
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.positive,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }

    if (showNewGoal) {
        var name by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("Emergency") }
        var target by remember { mutableStateOf("") }
        var targetDate by remember { mutableStateOf(LocalDate.now().plusYears(1).toString()) }
        AlertDialog(
            onDismissRequest = { showNewGoal = false },
            title = { Text(AppStrings.tr("new_goal", lang)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(name, { name = it }, label = { Text(if (lang == "hi") "लक्ष्य का नाम" else "Goal Name") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GOAL_CATEGORIES) { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) }, shape = CircleShape)
                        }
                    }
                    OutlinedTextField(target, { target = it }, label = { Text(if (lang == "hi") "लक्ष्य राशि (₹)" else "Target Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    SffDatePickerField(
                        isoDate = targetDate,
                        onIsoDateSelected = { targetDate = it },
                        label = if (lang == "hi") "लक्ष्य तिथि (DD-MM-YYYY)" else "Target Date (DD-MM-YYYY)",
                        confirmLabel = AppStrings.tr("save", lang),
                        cancelLabel = AppStrings.tr("cancel", lang),
                        testTag = "goal_target_date_picker",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val paise = Money.parseRupeesToPaise(target)
                    if (name.isNotBlank() && paise > 0L) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSaveGoal(SavingsGoal(UUID.randomUUID().toString(), name.trim(), cat, paise, targetDate))
                        showNewGoal = false
                    }
                }) { Text(AppStrings.tr("save", lang)) }
            },
            dismissButton = { TextButton(onClick = { showNewGoal = false }) { Text(AppStrings.tr("cancel", lang)) } },
        )
    }

    contribGoal?.let { g ->
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var memberId by remember { mutableStateOf(state.members.firstOrNull()?.id.orEmpty()) }
        AlertDialog(
            onDismissRequest = { contribGoal = null },
            title = { Text("${AppStrings.tr("contribute", lang)} • ${g.name}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(amount, { amount = it }, label = { Text(if (lang == "hi") "राशि (₹)" else "Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(note, { note = it }, label = { Text(if (lang == "hi") "नोट (वैकल्पिक)" else "Note (optional)") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.members) { m ->
                            FilterChip(selected = memberId == m.id, onClick = { memberId = m.id }, label = { Text(m.name.substringBefore(" ")) }, shape = CircleShape)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = Money.parseRupeesToPaise(amount)
                    if (p > 0L) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAddContribution(g.id, memberId, p, note.trim())
                        contribGoal = null
                    }
                }) { Text(AppStrings.tr("add", lang)) }
            },
            dismissButton = { TextButton(onClick = { contribGoal = null }) { Text(AppStrings.tr("cancel", lang)) } },
        )
    }
}
