package com.example.ui.screens.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import com.example.ui.components.SffDatePickerField
import com.example.ui.theme.LocalSffTokens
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
    val extras = LocalSffTokens.current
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
                            color = if (totalPnl >= 0) extras.positive else extras.alert,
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
                                color = if (pnl >= 0) extras.positive else extras.alert,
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
    onMarkPaid: (bill: BillDeadline, actualAmountPaise: Long, paidDateIso: String, logToLedger: Boolean) -> Unit,
    onDeleteBill: (String) -> Unit,
    onAddSubscriptionBill: (DetectedSubscription) -> Unit = {},
) {
    val hide = state.settings.hideAmounts
    val extras = LocalSffTokens.current
    var showAdd by remember { mutableStateOf(false) }
    var billPendingPaid by remember { mutableStateOf<BillDeadline?>(null) }
    val subScan = remember(state.transactions) { SubscriptionDetector.scan(state.transactions) }
    val billTitlesLower = remember(state.billDeadlines) {
        state.billDeadlines.map { it.title.trim().lowercase() }.toSet()
    }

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
                            "${bill.category} • Due ${DateDisplayFormat.toDisplay(bill.dueDate)} • ${bill.recurrence.replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (bill.paidDate != null) {
                            Text("Last paid: ${DateDisplayFormat.toDisplay(bill.paidDate)}", style = MaterialTheme.typography.labelSmall, color = extras.positive)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (bill.amountPaise > 0L) {
                            MoneyText(bill.amountPaise, hide, fontSizeSp = 14f, fontWeight = FontWeight.Bold)
                        }
                        Row {
                            if (!bill.isPaid) {
                                TextButton(onClick = { billPendingPaid = bill }, modifier = Modifier.testTag("mark_paid_${bill.id}")) {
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
        if (subScan.subscriptions.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Detected Subscriptions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    MoneyText(subScan.totalMonthlyBurnPaise, hide, color = MaterialTheme.colorScheme.primary, fontSizeSp = 13.5f, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Auto-detected from your recurring expenses${if (subScan.hikeCount > 0) " • ${subScan.hikeCount} price hike${if (subScan.hikeCount == 1) "" else "s"} flagged" else ""}.",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (subScan.hikeCount > 0) extras.alert else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(subScan.subscriptions, key = { "sub_${it.key}" }) { sub ->
                val alreadyTracked = sub.title.trim().lowercase() in billTitlesLower
                SffCard(
                    containerColor = if (sub.isPriceHike) extras.alert.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(sub.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (sub.isPriceHike) {
                                    Surface(shape = CircleShape, color = extras.alert.copy(alpha = 0.16f), contentColor = extras.alert) {
                                        Text(
                                            "+${String.format(java.util.Locale.US, "%.0f", sub.priceHikePct)}% hike",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = extras.alert,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                "${sub.category} • ${sub.monthsSeen} mo seen • Last ${DateDisplayFormat.toDisplay(sub.latestDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            MoneyText(sub.latestAmountPaise, hide, fontSizeSp = 14f, fontWeight = FontWeight.Bold)
                            if (alreadyTracked) {
                                Text("Tracked", style = MaterialTheme.typography.labelSmall, color = extras.positive, fontWeight = FontWeight.SemiBold)
                            } else {
                                TextButton(
                                    onClick = { onAddSubscriptionBill(sub) },
                                    modifier = Modifier.testTag("track_sub_${sub.key.hashCode()}"),
                                ) {
                                    Text("Track Bill")
                                }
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
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BILL_CATEGORIES) { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(amt, { amt = it }, label = { Text("Amount ₹ (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    SffDatePickerField(
                        isoDate = due,
                        onIsoDateSelected = { due = it },
                        label = "Due Date (DD-MM-YYYY)",
                        testTag = "bill_due_date_picker",
                        modifier = Modifier.fillMaxWidth(),
                    )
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

    billPendingPaid?.let { bill ->
        var amountInput by remember(bill.id) {
            mutableStateOf(
                if (bill.amountPaise > 0L) AmountCalculator.formatEditableRupees(bill.amountPaise) else ""
            )
        }
        var paidDate by remember(bill.id) { mutableStateOf(LocalDate.now().toString()) }
        var logToLedger by remember(bill.id) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { billPendingPaid = null },
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = extras.positive) },
            title = { Text("Mark Paid • ${bill.title}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Edit the actual paid amount if this bill varied (e.g. electricity, gas, or credit card).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Actual Paid Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("mark_paid_amount_input"),
                    )
                    SffDatePickerField(
                        isoDate = paidDate,
                        onIsoDateSelected = { paidDate = it },
                        label = "Paid Date (DD-MM-YYYY)",
                        testTag = "mark_paid_date_picker",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Log in Ledger", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "Auto-add expense & update matching EMI balance",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = logToLedger,
                            onCheckedChange = { logToLedger = it },
                            modifier = Modifier.testTag("mark_paid_log_switch"),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalPaise = Money.parseRupeesToPaise(amountInput)
                        onMarkPaid(bill, finalPaise, paidDate, logToLedger)
                        billPendingPaid = null
                    },
                    modifier = Modifier.testTag("mark_paid_confirm_btn"),
                ) { Text("Confirm Paid") }
            },
            dismissButton = {
                TextButton(onClick = { billPendingPaid = null }) { Text("Cancel") }
            },
        )
    }
}
