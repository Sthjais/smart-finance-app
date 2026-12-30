package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.EmptyHint
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.theme.SavingTeal
import java.time.LocalDate
import java.util.UUID

@Composable
fun SavingsScreen(
    state: HouseholdState,
    onSaveGoal: (SavingsGoal) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onAddContribution: (goalId: String, memberId: String, amountPaise: Long, note: String) -> Unit,
) {
    val hide = state.settings.hideAmounts
    val membersById = remember(state.members) { state.members.associateBy { it.id } }

    var showNewGoal by remember { mutableStateOf(false) }
    var contribGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    val totalTarget = remember(state.goals) { state.goals.sumOf { it.targetPaise } }
    val totalSaved = remember(state.contributions) { state.contributions.sumOf { it.amountPaise } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Total Saved Corpus", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        MoneyText(totalSaved, hide, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSizeSp = 24f, fontWeight = FontWeight.Bold)
                        Text("of ${Money.formatINRCompact(totalTarget, hide)} total target", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                    }
                    FilledTonalButton(onClick = { showNewGoal = true }, modifier = Modifier.testTag("add_goal_btn")) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Goal")
                    }
                }
            }
        }

        if (state.goals.isEmpty()) {
            item { EmptyHint("No savings goals yet. Tap + Goal to create one.") }
        } else {
            items(state.goals, key = { it.id }) { goal ->
                val gContribs = state.contributions.filter { it.goalId == goal.id }
                val saved = gContribs.sumOf { it.amountPaise }
                val pct = if (goal.targetPaise > 0L) (saved.toFloat() / goal.targetPaise.toFloat()).coerceIn(0f, 1f) else 0f
                val ownerLabel = goal.ownerMemberId?.let { membersById[it]?.name } ?: "Shared Family Goal"
                SffCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${goal.category} • $ownerLabel • Target ${goal.targetDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteGoal(goal.id) }) {
                            Icon(Icons.Default.DeleteOutline, "Delete goal", Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp)),
                        color = SavingTeal,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${(pct * 100).toInt()}% • ${Money.formatINR(saved, hide)} / ${Money.formatINR(goal.targetPaise, hide)}", style = MaterialTheme.typography.labelSmall)
                        TextButton(onClick = { contribGoal = goal }, modifier = Modifier.testTag("contribute_${goal.id}")) {
                            Text("+ Contribute")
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
            title = { Text("New Savings Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Goal Name") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GOAL_CATEGORIES) { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(target, { target = it }, label = { Text("Target Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(targetDate, { targetDate = it }, label = { Text("Target Date (YYYY-MM-DD)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val paise = Money.parseRupeesToPaise(target)
                    if (name.isNotBlank() && paise > 0L) {
                        onSaveGoal(SavingsGoal(UUID.randomUUID().toString(), name.trim(), cat, paise, targetDate))
                        showNewGoal = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNewGoal = false }) { Text("Cancel") } },
        )
    }

    contribGoal?.let { g ->
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var memberId by remember { mutableStateOf(state.members.firstOrNull()?.id.orEmpty()) }
        AlertDialog(
            onDismissRequest = { contribGoal = null },
            title = { Text("Contribute to ${g.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(amount, { amount = it }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.members) { m ->
                            FilterChip(selected = memberId == m.id, onClick = { memberId = m.id }, label = { Text(m.name.substringBefore(" ")) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = Money.parseRupeesToPaise(amount)
                    if (p > 0L) {
                        onAddContribution(g.id, memberId, p, note.trim())
                        contribGoal = null
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { contribGoal = null }) { Text("Cancel") } },
        )
    }
}
