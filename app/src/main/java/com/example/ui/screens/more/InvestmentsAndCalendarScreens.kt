package com.example.ui.screens.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.service.MarketDataClient
import com.example.service.MfSearchHit
import com.example.ui.components.EmptyHint
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeGreen
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

@Composable
fun InvestmentsScreen(
    state: HouseholdState,
    onSaveInvestment: (InvestmentRecord) -> Unit,
    onDeleteInvestment: (String) -> Unit,
) {
    val hide = state.settings.hideAmounts
    val membersById = remember(state.members) { state.members.associateBy { it.id } }
    var showAdd by remember { mutableStateOf(false) }

    val totalInv = state.investments.sumOf { it.investedPaise }
    val totalCur = state.investments.sumOf { it.currentValuePaise }
    val totalPnl = totalCur - totalInv

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Portfolio Value", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        MoneyText(totalCur, hide, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSizeSp = 24f, fontWeight = FontWeight.Bold)
                        Text(
                            "P&L: ${if (totalPnl >= 0) "+" else ""}${Money.formatINR(totalPnl, hide)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (totalPnl >= 0) IncomeGreen else ExpenseRose,
                        )
                    }
                    FilledTonalButton(onClick = { showAdd = true }, modifier = Modifier.testTag("add_investment_btn")) {
                        Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                        Text("Add")
                    }
                }
            }
        }

        if (state.investments.isEmpty()) {
            item { EmptyHint("No investments yet. Tap + Add to link Mutual Funds (AMFI), Stocks, or Gold.") }
        } else {
            items(state.investments, key = { it.id }) { inv ->
                val pnl = inv.currentValuePaise - inv.investedPaise
                SffCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(inv.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                buildString {
                                    append("${inv.assetType} • ${membersById[inv.memberId]?.name?.substringBefore(" ").orEmpty()}")
                                    if (inv.symbol.isNotBlank()) append(" • ${inv.symbol}")
                                    if (inv.taxSection.isNotBlank()) append(" • ${inv.taxSection}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            MoneyText(inv.currentValuePaise, hide, fontSizeSp = 15f, fontWeight = FontWeight.Bold)
                            Text(
                                "${if (pnl >= 0) "+" else ""}${Money.formatINRCompact(pnl, hide)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pnl >= 0) IncomeGreen else ExpenseRose,
                            )
                        }
                        IconButton(onClick = { onDeleteInvestment(inv.id) }) {
                            Icon(Icons.Default.DeleteOutline, "Delete", Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }

    if (showAdd) {
        val scope = rememberCoroutineScope()
        var name by remember { mutableStateOf("") }
        var assetType by remember { mutableStateOf("Mutual Fund") }
        var invested by remember { mutableStateOf("") }
        var currentVal by remember { mutableStateOf("") }
        var units by remember { mutableStateOf("") }
        var symbol by remember { mutableStateOf("") }
        var taxSec by remember { mutableStateOf("") }
        var mfQuery by remember { mutableStateOf("") }
        var mfResults by remember { mutableStateOf<List<MfSearchHit>>(emptyList()) }
        var memberId by remember { mutableStateOf(state.members.firstOrNull()?.id.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Investment") },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(INVESTMENT_TYPES) { t ->
                                FilterChip(selected = assetType == t, onClick = {
                                    assetType = t
                                    if (t == "Gold") symbol = "GOLD_INR_GRAM"
                                }, label = { Text(t) })
                            }
                        }
                    }
                    item { OutlinedTextField(name, { name = it }, label = { Text("Investment Name") }, singleLine = true) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(invested, { invested = it }, label = { Text("Invested ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(currentVal, { currentVal = it }, label = { Text("Current ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(units, { units = it }, label = { Text("Units / g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(0.8f), singleLine = true)
                            OutlinedTextField(symbol, { symbol = it }, label = { Text("AMFI / TCS.NS") }, modifier = Modifier.weight(1.2f), singleLine = true)
                        }
                    }
                    if (assetType in listOf("Mutual Fund", "SIP")) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(mfQuery, { mfQuery = it }, label = { Text("Search AMFI MF") }, modifier = Modifier.weight(1f), singleLine = true)
                                TextButton(onClick = { scope.launch { mfResults = MarketDataClient.searchMutualFunds(mfQuery) } }) {
                                    Text("Find")
                                }
                            }
                        }
                        items(mfResults.take(4)) { hit ->
                            Text(
                                "${hit.schemeCode} — ${hit.schemeName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable {
                                    symbol = hit.schemeCode
                                    name = hit.schemeName.take(40)
                                    mfResults = emptyList()
                                }.padding(vertical = 4.dp),
                            )
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("" to "No Tax Tag", "80C" to "80C", "80CCD1B" to "80CCD(1B)")) { (k, l) ->
                                FilterChip(selected = taxSec == k, onClick = { taxSec = k }, label = { Text(l) })
                            }
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.members) { m ->
                                FilterChip(selected = memberId == m.id, onClick = { memberId = m.id }, label = { Text(m.name.substringBefore(" ")) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val invP = Money.parseRupeesToPaise(invested)
                    val curP = Money.parseRupeesToPaise(currentVal).takeIf { it > 0L } ?: invP
                    if (name.isNotBlank() && invP > 0L) {
                        onSaveInvestment(
                            InvestmentRecord(
                                id = "inv_${UUID.randomUUID().toString().take(8)}",
                                name = name.trim(),
                                assetType = assetType,
                                memberId = memberId,
                                investedPaise = invP,
                                currentValuePaise = curP,
                                units = units.toDoubleOrNull() ?: 0.0,
                                symbol = symbol.trim(),
                                taxSection = taxSec,
                            )
                        )
                        showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun CalendarScreen(
    state: HouseholdState,
    onSaveBill: (BillDeadline) -> Unit,
    onMarkPaid: (BillDeadline) -> Unit,
    onDeleteBill: (String) -> Unit,
) {
    val hide = state.settings.hideAmounts
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Bills, Renewals & Tax Deadlines", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = { showAdd = true }, modifier = Modifier.testTag("add_bill_btn")) {
                    Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                    Text("Add")
                }
            }
        }
        items(state.billDeadlines.sortedWith(compareBy({ it.isPaid }, { it.dueDate })), key = { it.id }) { bill ->
            SffCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(bill.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${bill.category} • Due ${bill.dueDate} • ${bill.recurrence.replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (bill.paidDate != null) {
                            Text("Last paid: ${bill.paidDate}", style = MaterialTheme.typography.labelSmall, color = IncomeGreen)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (bill.amountPaise > 0L) {
                            MoneyText(bill.amountPaise, hide, fontSizeSp = 14f, fontWeight = FontWeight.Bold)
                        }
                        Row {
                            if (!bill.isPaid) {
                                TextButton(onClick = { onMarkPaid(bill) }, modifier = Modifier.testTag("mark_paid_${bill.id}")) {
                                    Text("Mark Paid")
                                }
                            }
                            IconButton(onClick = { onDeleteBill(bill.id) }) {
                                Icon(Icons.Default.DeleteOutline, "Delete bill", Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("Utility") }
        var amt by remember { mutableStateOf("") }
        var due by remember { mutableStateOf(LocalDate.now().plusDays(7).toString()) }
        var rec by remember { mutableStateOf("monthly") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Bill / Tax Deadline") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BILL_CATEGORIES) { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(amt, { amt = it }, label = { Text("Amount ₹ (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(due, { due = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("once", "monthly", "quarterly", "yearly")) { r ->
                            FilterChip(selected = rec == r, onClick = { rec = r }, label = { Text(r.replaceFirstChar { it.uppercase() }) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onSaveBill(BillDeadline("b_${UUID.randomUUID().toString().take(8)}", title.trim(), cat, Money.parseRupeesToPaise(amt), due.trim(), rec))
                        showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}
