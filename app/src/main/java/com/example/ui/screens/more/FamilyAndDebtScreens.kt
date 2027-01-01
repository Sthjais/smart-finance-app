package com.example.ui.screens.more

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.EmptyHint
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.theme.LocalSffTokens
import java.util.UUID

@Composable
fun FamilyManagementScreen(
    state: HouseholdState,
    onSaveMember: (FamilyMember) -> Unit,
    onDeleteMember: (String) -> Unit,
    onExportSyncBundle: () -> Unit,
    onImportSyncBundle: (Uri) -> Unit,
) {
    val hide = state.settings.hideAmounts
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FamilyMember?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportSyncBundle(uri)
    }

    val lang = state.settings.language
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                Text(AppStrings.tr("sync_title", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Export a JSON bundle from Phone A and merge on Phone B. Exact duplicate records are automatically skipped via content fingerprint.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onExportSyncBundle, modifier = Modifier.weight(1f).testTag("export_sync_btn")) {
                        Text("Export Bundle")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f).testTag("import_sync_btn"),
                    ) {
                        Text("Import & Merge")
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${AppStrings.tr("household_members", lang)} (${state.members.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = { editing = null; showAdd = true }, modifier = Modifier.testTag("add_member_btn")) {
                    Icon(Icons.Default.PersonAdd, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(AppStrings.tr("add", lang))
                }
            }
        }

        items(state.members, key = { it.id }) { m ->
            SffCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MemberAvatar(m, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${m.role} • Expected ${Money.formatINR(m.monthlyIncomePaise, hide)}/mo" + if (m.pinHash.isNotBlank()) " • PIN On" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { editing = m; showAdd = true }) {
                        Icon(Icons.Default.Edit, "Edit member", Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onDeleteMember(m.id) }) {
                        Icon(Icons.Default.DeleteOutline, "Delete member", Modifier.size(18.dp))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }

    if (showAdd) {
        var name by remember { mutableStateOf(editing?.name ?: "") }
        var role by remember { mutableStateOf(editing?.role ?: "Spouse") }
        var inc by remember { mutableStateOf(editing?.monthlyIncomePaise?.takeIf { it > 0 }?.let { "%.0f".format(Money.fromPaise(it)) } ?: "") }
        var pin by remember { mutableStateOf("") }
        val colors = listOf(0xFF047857L, 0xFF0D9488L, 0xFFD97706L, 0xFF2563EBL, 0xFFE11D48L, 0xFF7C3AEDL)
        var colorHex by remember { mutableStateOf(editing?.avatarColorHex ?: colors[state.members.size % colors.size]) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(if (editing == null) "Add Family Member" else "Edit Member") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Full Name") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Primary", "Spouse", "Parent", "Child", "Dependent")) { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r) })
                        }
                    }
                    OutlinedTextField(inc, { inc = it }, label = { Text("Expected Monthly Income ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(pin, { if (it.length <= 4) pin = it.filter(Char::isDigit) }, label = { Text("Optional 4-digit Member PIN") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        val hash = if (pin.length == 4) Money.hashPin(pin) else editing?.pinHash.orEmpty()
                        onSaveMember(
                            FamilyMember(
                                id = editing?.id ?: "m_${UUID.randomUUID().toString().take(8)}",
                                name = name.trim(),
                                role = role,
                                avatarColorHex = colorHex,
                                monthlyIncomePaise = Money.parseRupeesToPaise(inc),
                                pinHash = hash,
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
fun DebtManagerScreen(
    state: HouseholdState,
    onSaveLoan: (LoanRecord) -> Unit,
    onDeleteLoan: (String) -> Unit,
    onPrepayLoan: (LoanRecord, Long) -> Unit = { _, _ -> },
) {
    val hide = state.settings.hideAmounts
    val extras = LocalSffTokens.current
    var extraMonthlyText by remember { mutableStateOf("5000") }
    val extraPaise = Money.parseRupeesToPaise(extraMonthlyText)
    var showAdd by remember { mutableStateOf(false) }
    var scheduleLoan by remember { mutableStateOf<LoanRecord?>(null) }
    var prepayLoanTarget by remember { mutableStateOf<LoanRecord?>(null) }

    val comparison = remember(state.loans, extraPaise) {
        Calculators.compareSnowballVsAvalanche(state.loans, extraPaise)
    }
    val oneExtraPlan = remember(state.loans) {
        var maxMonthsSaved = 0
        var sumInterestSaved = 0L
        var sumExtraMonthly = 0L
        for (loan in state.loans) {
            val monthlyEquiv = loan.emiPaise / 12L
            if (monthlyEquiv > 0L && loan.remainingPaise > 0L && loan.tenureMonthsRemaining > 0) {
                val (ms, isv) = Calculators.calculatePrepaymentSavings(
                    principalPaise = loan.remainingPaise,
                    annualRatePct = loan.annualInterestPct,
                    tenureMonths = loan.tenureMonthsRemaining,
                    extraMonthlyPaise = monthlyEquiv,
                )
                maxMonthsSaved = maxOf(maxMonthsSaved, ms)
                sumInterestSaved += isv
                sumExtraMonthly += monthlyEquiv
            }
        }
        Triple(maxMonthsSaved, sumInterestSaved, sumExtraMonthly)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Total Remaining Debt", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        MoneyText(state.loans.sumOf { it.remainingPaise }, hide, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSizeSp = 24f, fontWeight = FontWeight.Bold)
                        Text("Monthly EMIs: ${Money.formatINR(state.loans.sumOf { it.emiPaise }, hide)}", style = MaterialTheme.typography.bodySmall)
                    }
                    FilledTonalButton(onClick = { showAdd = true }, modifier = Modifier.testTag("add_loan_btn")) {
                        Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                        Text("Loan")
                    }
                }
            }
        }

        if (state.loans.isNotEmpty()) {
            item {
                SffCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("1 Extra EMI / Year What-If", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Paying ${Money.formatINR(oneExtraPlan.third, hide)}/mo extra (~1 extra EMI yearly) can close loans up to ${oneExtraPlan.first} months earlier.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Estimated Interest Saved", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(oneExtraPlan.second, hide, color = extras.positive, fontSizeSp = 18f, fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = {
                                extraMonthlyText = "%.0f".format(Money.fromPaise(oneExtraPlan.third))
                            },
                            modifier = Modifier.testTag("apply_extra_emi_btn"),
                        ) {
                            Text("Simulate")
                        }
                    }
                }
            }

            item {
                val lang = state.settings.language
                SffCard {
                    Text(AppStrings.tr("snowball_vs_avalanche", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (lang == "hi") "अतिरिक्त मासिक भुगतान" else "Extra Monthly Repayment", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Money.formatINR(extraPaise, hide), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = (extraPaise / 100L).toFloat().coerceIn(0f, 25000f),
                        onValueChange = { extraMonthlyText = "%.0f".format(it) },
                        valueRange = 0f..25000f,
                        steps = 49,
                        modifier = Modifier.testTag("debt_extra_emi_slider"),
                    )
                    OutlinedTextField(
                        value = extraMonthlyText,
                        onValueChange = { extraMonthlyText = it },
                        label = { Text(if (lang == "hi") "अतिरिक्त मासिक राशि ₹" else "Extra Monthly Repayment ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Snowball", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${comparison.snowballMonths} mo", fontWeight = FontWeight.Bold)
                            Text("Int: ${Money.formatINRCompact(comparison.snowballInterestPaise, hide)}", style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Avalanche", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${comparison.avalancheMonths} mo", fontWeight = FontWeight.Bold, color = extras.positive)
                            Text("Int: ${Money.formatINRCompact(comparison.avalancheInterestPaise, hide)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Recommended: ${comparison.recommended} — saves ${Money.formatINR(comparison.savedInterestPaise, hide)} interest.",
                        style = MaterialTheme.typography.labelMedium,
                        color = extras.positive,
                    )
                }
            }
        }

        if (state.loans.isEmpty()) {
            item {
                EmptyHint(
                    message = "Debt-free! Tap + Loan if you wish to track an EMI.",
                    iconRes = com.example.R.drawable.ic_empty_loans,
                )
            }
        } else {
            items(state.loans, key = { it.id }) { loan ->
                SffCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(loan.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${loan.lender} • ${loan.annualInterestPct}% APR • Due ${loan.dueDayOfMonth}th", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteLoan(loan.id) }) {
                            Icon(Icons.Default.DeleteOutline, "Delete loan", Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(loan.remainingPaise, hide, color = extras.warning, fontSizeSp = 16f, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("EMI / mo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(loan.emiPaise, hide, fontSizeSp = 14f)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { scheduleLoan = loan }) {
                                Text("Schedule")
                            }
                            if (loan.remainingPaise > 0L) {
                                FilledTonalButton(
                                    onClick = { prepayLoanTarget = loan },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("prepay_loan_btn_${loan.id}"),
                                ) {
                                    Text("Prepay", fontWeight = FontWeight.Bold)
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
        var name by remember { mutableStateOf("") }
        var lender by remember { mutableStateOf("") }
        var bal by remember { mutableStateOf("") }
        var rate by remember { mutableStateOf("9.0") }
        var emi by remember { mutableStateOf("") }
        var months by remember { mutableStateOf("60") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Loan / EMI") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Loan Name") }, singleLine = true)
                    OutlinedTextField(lender, { lender = it }, label = { Text("Lender / Bank") }, singleLine = true)
                    OutlinedTextField(bal, { bal = it }, label = { Text("Remaining Balance ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(rate, { rate = it }, label = { Text("Rate %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(months, { months = it }, label = { Text("Months") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(emi, { emi = it }, label = { Text("Monthly EMI ₹ (auto if blank)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = Money.parseRupeesToPaise(bal)
                    val r = rate.toDoubleOrNull() ?: 9.0
                    val m = months.toIntOrNull()?.coerceAtLeast(1) ?: 60
                    val emiP = Money.parseRupeesToPaise(emi).takeIf { it > 0L } ?: Calculators.calculateEmi(p, r, m).monthlyEmiPaise
                    if (name.isNotBlank() && p > 0L) {
                        onSaveLoan(LoanRecord("l_${UUID.randomUUID().toString().take(8)}", name.trim(), lender.trim().ifBlank { "Bank" }, state.members.firstOrNull()?.id.orEmpty(), p, p, r, emiP, 5, m))
                        showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }

    scheduleLoan?.let { loan ->
        val rows = remember(loan, extraPaise) { Calculators.buildAmortizationSchedule(loan, extraPaise) }
        AlertDialog(
            onDismissRequest = { scheduleLoan = null },
            title = { Text("${loan.name} Amortization (${rows.size} mo)") },
            text = {
                LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(rows) { r ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("M${r.month}", style = MaterialTheme.typography.labelSmall)
                            Text("P: ${Money.formatINRCompact(r.principalPaise, hide)}", style = MaterialTheme.typography.labelSmall, color = extras.positive)
                            Text("I: ${Money.formatINRCompact(r.interestPaise, hide)}", style = MaterialTheme.typography.labelSmall, color = extras.warning)
                            Text("Bal: ${Money.formatINRCompact(r.balancePaise, hide)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { scheduleLoan = null }) { Text("Close") } },
        )
    }

    prepayLoanTarget?.let { loan ->
        var amountText by remember(loan.id) { mutableStateOf("") }
        val prepayPaise = Money.parseRupeesToPaise(amountText)
        val impact = remember(loan, prepayPaise) {
            Calculators.calculateLumpSumPrepaymentImpact(loan, prepayPaise)
        }
        AlertDialog(
            onDismissRequest = { prepayLoanTarget = null },
            title = { Text("Prepay ${loan.name}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Current Balance: ${Money.formatINR(loan.remainingPaise, hide)} • ${loan.tenureMonthsRemaining} EMIs left",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Lump-Sum Prepayment ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("prepay_amount_input"),
                    )
                    if (prepayPaise > 0L) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extras.positive.copy(alpha = 0.12f),
                            contentColor = extras.positive,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    if (impact.newBalancePaise == 0L) "Loan will be FULLY PAID OFF!"
                                    else "New Balance: ${Money.formatINR(impact.newBalancePaise, hide)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = extras.positive,
                                )
                                Text(
                                    "Saves ${impact.monthsSaved} months & ${Money.formatINR(impact.interestSavedPaise, hide)} interest",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.positive,
                                )
                            }
                        }
                    }
                    Text(
                        "Automatically logs an Extra Loan Repayment entry in your Ledger.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = prepayPaise > 0L,
                    onClick = {
                        onPrepayLoan(loan, prepayPaise)
                        prepayLoanTarget = null
                    },
                    modifier = Modifier.testTag("confirm_prepay_btn"),
                ) {
                    Text("Log Prepayment")
                }
            },
            dismissButton = {
                TextButton(onClick = { prepayLoanTarget = null }) { Text("Cancel") }
            },
        )
    }
}
