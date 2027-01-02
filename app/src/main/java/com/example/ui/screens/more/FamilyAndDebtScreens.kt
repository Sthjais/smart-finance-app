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
import com.example.ui.components.SffFormDialog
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

        SffFormDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(if (editing == null) "Add Family Member" else "Edit Member") },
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
        ) {
            OutlinedTextField(name, { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("Primary", "Spouse", "Parent", "Child", "Dependent")) { r ->
                    FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r) })
                }
            }
            OutlinedTextField(inc, { inc = it }, label = { Text("Expected Monthly Income ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(pin, { if (it.length <= 4) pin = it.filter(Char::isDigit) }, label = { Text("Optional 4-digit Member PIN") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true, modifier = Modifier.fillMaxWidth())
        }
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
    var editingLoan by remember { mutableStateOf<LoanRecord?>(null) }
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
                val isHi = lang == "hi"
                val activeLoanCount = remember(state.loans) { state.loans.count { it.remainingPaise > 0L } }
                val bestMonths = minOf(comparison.snowballMonths, comparison.avalancheMonths)
                val bestInterest = minOf(comparison.snowballInterestPaise, comparison.avalancheInterestPaise)
                val extraMonthsSaved = (comparison.baselineMonths - bestMonths).coerceAtLeast(0)
                val extraInterestSaved = (comparison.baselineInterestPaise - bestInterest).coerceAtLeast(0L)
                SffCard {
                    Text(
                        if (isHi) "जल्दी लोन खत्म करने की योजना" else "Fastest Loan-Closing Planner",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (isHi) "जानें अतिरिक्त मासिक राशि से कितने महीने और कितना ब्याज बचेगा।"
                        else "See how extra monthly payment cuts your EMI tenure and interest.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (isHi) "अतिरिक्त मासिक भुगतान" else "Extra Monthly Payment",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            Money.formatINR(extraPaise, hide),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = (extraPaise / 100L).toFloat().coerceIn(0f, 50000f),
                        onValueChange = { extraMonthlyText = "%.0f".format(it) },
                        valueRange = 0f..50000f,
                        steps = 49,
                        modifier = Modifier.testTag("debt_extra_emi_slider"),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val presets = listOf(0 to "₹0", 2000 to "+₹2,000", 5000 to "+₹5,000", 10000 to "+₹10,000", 25000 to "+₹25,000")
                        items(presets) { (rupees, lbl) ->
                            val isSelected = (extraPaise / 100L).toInt() == rupees
                            FilterChip(
                                selected = isSelected,
                                onClick = { extraMonthlyText = rupees.toString() },
                                label = { Text(lbl) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("debt_extra_chip_$rupees"),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = extraMonthlyText,
                        onValueChange = { extraMonthlyText = it },
                        label = { Text(if (isHi) "अतिरिक्त मासिक राशि ₹" else "Extra Monthly Payment ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("debt_extra_emi_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    // Live savings vs ₹0 extra payment — always responds visibly to the slider
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (extraPaise > 0L) extras.positive.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (extraPaise > 0L) extras.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                if (extraPaise <= 0L) {
                                    if (isHi) "सिर्फ़ नियमित EMI: ${comparison.baselineMonths} माह • कुल ब्याज ${Money.formatINRCompact(comparison.baselineInterestPaise, hide)}"
                                    else "Regular EMI only: ${comparison.baselineMonths} mo • Total interest ${Money.formatINRCompact(comparison.baselineInterestPaise, hide)}"
                                } else {
                                    if (isHi) "₹0 अतिरिक्त की तुलना में: $extraMonthsSaved माह जल्दी बंद • ${Money.formatINR(extraInterestSaved, hide)} ब्याज बचत"
                                    else "Vs paying ₹0 extra: closes $extraMonthsSaved mo earlier • saves ${Money.formatINR(extraInterestSaved, hide)} interest"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            if (extraPaise > 0L) {
                                Text(
                                    if (isHi) "नियमित: ${comparison.baselineMonths} माह (${Money.formatINRCompact(comparison.baselineInterestPaise, hide)} ब्याज) → अब: $bestMonths माह (${Money.formatINRCompact(bestInterest, hide)} ब्याज)"
                                    else "Regular: ${comparison.baselineMonths} mo (${Money.formatINRCompact(comparison.baselineInterestPaise, hide)} int) → With extra: $bestMonths mo (${Money.formatINRCompact(bestInterest, hide)} int)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    if (isHi) "छोटा लोन पहले" else "Smallest Loan First",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    if (isHi) "EMIs जल्दी कम हों" else "Fewer EMIs faster",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (comparison.firstSmallestLoanName.isNotBlank()) {
                                    Text(
                                        "1st: ${comparison.firstSmallestLoanName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                                Text("${comparison.snowballMonths} mo", fontWeight = FontWeight.Bold)
                                Text("Int: ${Money.formatINRCompact(comparison.snowballInterestPaise, hide)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    if (isHi) "ज़्यादा ब्याज पहले" else "Highest Interest First",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    if (isHi) "सबसे कम कुल ब्याज" else "Lowest total interest",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (comparison.firstHighestRateLoanName.isNotBlank()) {
                                    Text(
                                        "1st: ${comparison.firstHighestRateLoanName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                                Text("${comparison.avalancheMonths} mo", fontWeight = FontWeight.Bold, color = extras.positive)
                                Text("Int: ${Money.formatINRCompact(comparison.avalancheInterestPaise, hide)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val insightLine = when {
                        activeLoanCount <= 1 -> if (isHi) {
                            "आपके पास अभी 1 सक्रिय लोन है — दोनों तरीके एक जैसे काम करते हैं।"
                        } else {
                            "You have 1 active loan — both plans work the same. Extra monthly payment directly reduces tenure."
                        }
                        comparison.samePayoffOrder || comparison.savedInterestPaise < 50_000L -> if (isHi) {
                            "दोनों तरीकों में लगभग वही क्रम और वही ब्याज है (छोटा लोन पहले = ज़्यादा ब्याज वाला)।"
                        } else {
                            "Both plans give nearly the same result because your smallest loan also has the highest interest rate — focus extra money there first."
                        }
                        comparison.recommended == "Avalanche" -> if (isHi) {
                            "सुझाव: ज़्यादा ब्याज वाला लोन पहले बंद करें — ${Money.formatINR(comparison.savedInterestPaise, hide)} अतिरिक्त ब्याज बचत।"
                        } else {
                            "Tip: Close the highest-interest loan first to save an extra ${Money.formatINR(comparison.savedInterestPaise, hide)} in interest."
                        }
                        else -> if (isHi) {
                            "सुझाव: छोटा लोन पहले बंद करें — EMIs जल्दी कम होंगी।"
                        } else {
                            "Tip: Close the smallest loan first to free up monthly cash flow sooner."
                        }
                    }
                    Text(
                        insightLine,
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
                        Row {
                            IconButton(
                                onClick = { editingLoan = loan; showAdd = true },
                                modifier = Modifier.testTag("edit_loan_btn_${loan.id}"),
                            ) {
                                Icon(Icons.Default.Edit, "Edit loan", Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteLoan(loan.id) }) {
                                Icon(Icons.Default.DeleteOutline, "Delete loan", Modifier.size(18.dp))
                            }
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
        val editing = editingLoan
        var name by remember(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
        var lender by remember(editing?.id) { mutableStateOf(editing?.lender.orEmpty()) }
        var bal by remember(editing?.id) { mutableStateOf(editing?.remainingPaise?.takeIf { it > 0L }?.let { "%.0f".format(Money.fromPaise(it)) }.orEmpty()) }
        var rate by remember(editing?.id) { mutableStateOf(editing?.annualInterestPct?.toString() ?: "9.0") }
        var emi by remember(editing?.id) { mutableStateOf(editing?.emiPaise?.takeIf { it > 0L }?.let { "%.0f".format(Money.fromPaise(it)) }.orEmpty()) }
        var months by remember(editing?.id) { mutableStateOf((editing?.tenureMonthsRemaining ?: 60).toString()) }
        var dueDay by remember(editing?.id) { mutableStateOf((editing?.dueDayOfMonth ?: 5).toString()) }
        SffFormDialog(
            onDismissRequest = { showAdd = false; editingLoan = null },
            title = { Text(if (editing == null) "Add Loan / EMI" else "Edit Loan / EMI") },
            confirmButton = {
                Button(
                    onClick = {
                        val p = Money.parseRupeesToPaise(bal)
                        val r = rate.toDoubleOrNull() ?: 9.0
                        val m = months.toIntOrNull()?.coerceAtLeast(1) ?: 60
                        val d = (dueDay.toIntOrNull() ?: editing?.dueDayOfMonth ?: 5).coerceIn(1, 28)
                        val emiP = Money.parseRupeesToPaise(emi).takeIf { it > 0L } ?: Calculators.calculateEmi(p, r, m).monthlyEmiPaise
                        if (name.isNotBlank() && p >= 0L && (editing != null || p > 0L)) {
                            onSaveLoan(
                                LoanRecord(
                                    id = editing?.id ?: "l_${UUID.randomUUID().toString().take(8)}",
                                    name = name.trim(),
                                    lender = lender.trim().ifBlank { "Bank" },
                                    memberId = editing?.memberId ?: state.members.firstOrNull()?.id.orEmpty(),
                                    principalPaise = editing?.principalPaise?.takeIf { it >= p } ?: p,
                                    remainingPaise = p,
                                    annualInterestPct = r,
                                    emiPaise = emiP,
                                    dueDayOfMonth = d,
                                    tenureMonthsRemaining = m,
                                    updatedAt = System.currentTimeMillis(),
                                )
                            )
                            showAdd = false
                            editingLoan = null
                        }
                    },
                    modifier = Modifier.testTag("save_loan_btn"),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false; editingLoan = null }) { Text("Cancel") } },
        ) {
            OutlinedTextField(name, { name = it }, label = { Text("Loan Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(lender, { lender = it }, label = { Text("Lender / Bank") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(bal, { bal = it }, label = { Text("Remaining Balance ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(rate, { rate = it }, label = { Text("Rate %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(months, { months = it }, label = { Text("Months") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(emi, { emi = it }, label = { Text("Monthly EMI ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1.4f), singleLine = true)
                OutlinedTextField(dueDay, { dueDay = it.filter(Char::isDigit).take(2) }, label = { Text("Due Day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.8f), singleLine = true)
            }
        }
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
        SffFormDialog(
            onDismissRequest = { prepayLoanTarget = null },
            title = { Text("Prepay ${loan.name}") },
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
        ) {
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(5000 to "+₹5k", 10000 to "+₹10k", 25000 to "+₹25k", 50000 to "+₹50k")) { (amt, lbl) ->
                    FilterChip(
                        selected = (prepayPaise / 100L).toInt() == amt,
                        onClick = { amountText = amt.toString() },
                        label = { Text(lbl) },
                        shape = CircleShape,
                    )
                }
            }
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
    }
}
