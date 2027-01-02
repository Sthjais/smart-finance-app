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
import com.example.ui.components.SffFormDialog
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
    var editingInvestment by remember { mutableStateOf<InvestmentRecord?>(null) }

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
                        Row {
                            IconButton(
                                onClick = { editingInvestment = inv; showAdd = true },
                                modifier = Modifier.testTag("edit_investment_btn_${inv.id}"),
                            ) {
                                Icon(Icons.Default.Edit, "Edit investment", Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteInvestment(inv.id) }) {
                                Icon(Icons.Default.DeleteOutline, "Delete", Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }

    if (showAdd) {
        val editing = editingInvestment
        val scope = rememberCoroutineScope()
        var name by remember(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
        var assetType by remember(editing?.id) { mutableStateOf(editing?.assetType ?: "Mutual Fund") }
        var invested by remember(editing?.id) { mutableStateOf(editing?.investedPaise?.takeIf { it > 0L }?.let { "%.0f".format(Money.fromPaise(it)) }.orEmpty()) }
        var currentVal by remember(editing?.id) { mutableStateOf(editing?.currentValuePaise?.takeIf { it > 0L }?.let { "%.0f".format(Money.fromPaise(it)) }.orEmpty()) }
        var units by remember(editing?.id) { mutableStateOf(editing?.units?.takeIf { it > 0.0 }?.toString().orEmpty()) }
        var symbol by remember(editing?.id) { mutableStateOf(editing?.symbol.orEmpty()) }
        var taxSec by remember(editing?.id) { mutableStateOf(editing?.taxSection.orEmpty()) }
        var mfQuery by remember { mutableStateOf("") }
        var mfResults by remember { mutableStateOf<List<MfSearchHit>>(emptyList()) }
        var memberId by remember(editing?.id) { mutableStateOf(editing?.memberId?.takeIf { it.isNotBlank() } ?: state.members.firstOrNull()?.id.orEmpty()) }

        SffFormDialog(
            onDismissRequest = { showAdd = false; editingInvestment = null },
            title = { Text(if (editing == null) "Add Investment" else "Edit Investment") },
            confirmButton = {
                Button(
                    onClick = {
                        val invP = Money.parseRupeesToPaise(invested)
                        val curP = Money.parseRupeesToPaise(currentVal).takeIf { it > 0L } ?: invP
                        if (name.isNotBlank() && invP > 0L) {
                            onSaveInvestment(
                                InvestmentRecord(
                                    id = editing?.id ?: "inv_${UUID.randomUUID().toString().take(8)}",
                                    name = name.trim(),
                                    assetType = assetType,
                                    memberId = memberId,
                                    investedPaise = invP,
                                    currentValuePaise = curP,
                                    units = units.toDoubleOrNull() ?: 0.0,
                                    symbol = symbol.trim(),
                                    latestPricePaise = editing?.latestPricePaise ?: 0L,
                                    annualReturnPct = editing?.annualReturnPct ?: 0.0,
                                    taxSection = taxSec,
                                    lastUpdatedAt = System.currentTimeMillis(),
                                )
                            )
                            showAdd = false
                            editingInvestment = null
                        }
                    },
                    modifier = Modifier.testTag("save_investment_btn"),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false; editingInvestment = null }) { Text("Cancel") } },
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(INVESTMENT_TYPES) { t ->
                    FilterChip(selected = assetType == t, onClick = {
                        assetType = t
                        if (t == "Gold") symbol = "GOLD_INR_GRAM"
                    }, label = { Text(t) })
                }
            }
            OutlinedTextField(name, { name = it }, label = { Text("Investment Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(invested, { invested = it }, label = { Text("Invested ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(currentVal, { currentVal = it }, label = { Text("Current ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(units, { units = it }, label = { Text("Units / g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(0.8f), singleLine = true)
                OutlinedTextField(symbol, { symbol = it }, label = { Text("AMFI / TCS.NS") }, modifier = Modifier.weight(1.2f), singleLine = true)
            }
            if (assetType in listOf("Mutual Fund", "SIP")) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(mfQuery, { mfQuery = it }, label = { Text("Search AMFI MF") }, modifier = Modifier.weight(1f), singleLine = true)
                    TextButton(onClick = { scope.launch { mfResults = MarketDataClient.searchMutualFunds(mfQuery) } }) {
                        Text("Find")
                    }
                }
                mfResults.take(4).forEach { hit ->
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("" to "No Tax Tag", "80C" to "80C", "80CCD1B" to "80CCD(1B)")) { (k, l) ->
                    FilterChip(selected = taxSec == k, onClick = { taxSec = k }, label = { Text(l) })
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.members) { m ->
                    FilterChip(selected = memberId == m.id, onClick = { memberId = m.id }, label = { Text(m.name.substringBefore(" ")) })
                }
            }
        }
    }
}

@Composable
fun CalendarScreen(
    state: HouseholdState,
    onSaveBill: (BillDeadline) -> Unit,
    onMarkPaid: (bill: BillDeadline, actualAmountPaise: Long, paidDateIso: String, logToLedger: Boolean) -> Unit,
    onMarkUnpaid: (BillDeadline) -> Unit = {},
    onDeleteBill: (String) -> Unit,
    onAddSubscriptionBill: (DetectedSubscription) -> Unit = {},
) {
    val hide = state.settings.hideAmounts
    val extras = LocalSffTokens.current
    var showAdd by remember { mutableStateOf(false) }
    var editingBill by remember { mutableStateOf<BillDeadline?>(null) }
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
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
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
                        if (bill.amountPaise > 0L) {
                            Spacer(Modifier.width(8.dp))
                            MoneyText(bill.amountPaise, hide, fontSizeSp = 14f, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!bill.isPaid) {
                            TextButton(onClick = { billPendingPaid = bill }, modifier = Modifier.testTag("mark_paid_${bill.id}")) {
                                Text("Mark Paid")
                            }
                        } else {
                            TextButton(
                                onClick = { onMarkUnpaid(bill) },
                                modifier = Modifier.testTag("mark_unpaid_${bill.id}"),
                            ) {
                                Text("Mark Unpaid")
                            }
                        }
                        if (!bill.isPaid && bill.paidDate != null && bill.paidDate == LocalDate.now().toString()) {
                            TextButton(
                                onClick = { onMarkUnpaid(bill) },
                                modifier = Modifier.testTag("undo_paid_${bill.id}"),
                            ) {
                                Text("Undo")
                            }
                        }
                        IconButton(
                            onClick = { editingBill = bill; showAdd = true },
                            modifier = Modifier.testTag("edit_bill_btn_${bill.id}"),
                        ) {
                            Icon(Icons.Default.Edit, "Edit bill", Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteBill(bill.id) }) {
                            Icon(Icons.Default.DeleteOutline, "Delete bill", Modifier.size(18.dp))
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
        val editing = editingBill
        var title by remember(editing?.id) { mutableStateOf(editing?.title.orEmpty()) }
        var cat by remember(editing?.id) { mutableStateOf(editing?.category ?: "Utility") }
        var amt by remember(editing?.id) { mutableStateOf(editing?.amountPaise?.takeIf { it > 0L }?.let { "%.0f".format(Money.fromPaise(it)) }.orEmpty()) }
        var due by remember(editing?.id) { mutableStateOf(editing?.dueDate ?: LocalDate.now().plusDays(7).toString()) }
        var rec by remember(editing?.id) { mutableStateOf(editing?.recurrence ?: "monthly") }
        SffFormDialog(
            onDismissRequest = { showAdd = false; editingBill = null },
            title = { Text(if (editing == null) "Add Bill / Tax Deadline" else "Edit Bill / Tax Deadline") },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onSaveBill(
                                BillDeadline(
                                    id = editing?.id ?: "b_${UUID.randomUUID().toString().take(8)}",
                                    title = title.trim(),
                                    category = cat,
                                    amountPaise = Money.parseRupeesToPaise(amt),
                                    dueDate = due.trim(),
                                    recurrence = rec,
                                    memberId = editing?.memberId,
                                    isPaid = editing?.isPaid ?: false,
                                    paidDate = editing?.paidDate,
                                )
                            )
                            showAdd = false
                            editingBill = null
                        }
                    },
                    modifier = Modifier.testTag("save_bill_btn"),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false; editingBill = null }) { Text("Cancel") } },
        ) {
            OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BILL_CATEGORIES) { c ->
                    FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c) })
                }
            }
            OutlinedTextField(amt, { amt = it }, label = { Text("Amount ₹ (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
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
    }

    billPendingPaid?.let { bill ->
        var amountInput by remember(bill.id) {
            mutableStateOf(
                if (bill.amountPaise > 0L) AmountCalculator.formatEditableRupees(bill.amountPaise) else ""
            )
        }
        var paidDate by remember(bill.id) { mutableStateOf(LocalDate.now().toString()) }
        var logToLedger by remember(bill.id) { mutableStateOf(true) }
        SffFormDialog(
            onDismissRequest = { billPendingPaid = null },
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = extras.positive) },
            title = { Text("Mark Paid • ${bill.title}") },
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
    }
}
