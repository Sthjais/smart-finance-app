package com.example.ui.screens.more

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.service.BiometricHelper
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.theme.DebtAmber
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.SavingTeal
import java.text.SimpleDateFormat
import java.time.YearMonth
import java.util.*
import kotlin.math.abs

@Composable
fun FreedomFireScreen(state: HouseholdState) {
    val hide = state.settings.hideAmounts
    val nw = remember(state) { AccountingEngine.calculateNetWorth(state) }
    val ym = YearMonth.now().toString()
    val cf = remember(state) {
        AccountingEngine.calculateMonthlyCashFlow(state.transactions, ym, state.settings.openingBalancePaise, state.settings.planningIncomeOverridePaise, state.members.sumOf { it.monthlyIncomePaise })
    }
    var monthlyExpText by remember { mutableStateOf("%.0f".format(Money.fromPaise(maxOf(cf.expensePaise, Money.toPaise(65_000.0))))) }
    var sipMonthlyText by remember { mutableStateOf("%.0f".format(Money.fromPaise(maxOf(cf.savingsPaise, Money.toPaise(35_000.0))))) }
    var returnPctText by remember { mutableStateOf("11.5") }

    val expPaise = Money.parseRupeesToPaise(monthlyExpText)
    val fireNumber = Calculators.calculateFireNumberPaise(expPaise, 25)
    val currentCorpus = (nw.totalSavingsPaise + nw.totalInvestmentsValuePaise).coerceAtLeast(0L)
    val progress = if (fireNumber > 0L) (currentCorpus.toFloat() / fireNumber.toFloat()).coerceIn(0f, 1f) else 0f
    val r = returnPctText.toDoubleOrNull() ?: 11.5
    val sipP = Money.parseRupeesToPaise(sipMonthlyText)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text("FIRE Freedom Number (25× Annual Spend)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                MoneyText(fireNumber, hide, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSizeSp = 26f, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
                Spacer(Modifier.height(4.dp))
                Text("${(progress * 100).toInt()}% reached (${Money.formatINRCompact(currentCorpus, hide)} corpus)", style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            SffCard {
                OutlinedTextField(monthlyExpText, { monthlyExpText = it }, label = { Text("Target Monthly Expense ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(sipMonthlyText, { sipMonthlyText = it }, label = { Text("Monthly SIP ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(returnPctText, { returnPctText = it }, label = { Text("Return %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(0.7f), singleLine = true)
                }
            }
        }
        item {
            Text("Wealth Milestones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(listOf(5, 10, 15, 20)) { yrs ->
            val projected = Calculators.calculateLumpsumPaise(currentCorpus, r, yrs) + Calculators.calculateSipFutureValuePaise(sipP, r, yrs)
            val achieved = projected >= fireNumber
            SffCard(contentPadding = 14.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("$yrs-Year Milestone", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(if (achieved) "FIRE Achieved" else "${((projected.toDouble() / fireNumber.coerceAtLeast(1L)) * 100).toInt()}% of target", style = MaterialTheme.typography.bodySmall, color = if (achieved) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    MoneyText(projected, hide, color = if (achieved) IncomeGreen else MaterialTheme.colorScheme.primary, fontSizeSp = 17f, fontWeight = FontWeight.Bold, compact = true)
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }
}

@Composable
fun InsightsScreen(
    state: HouseholdState,
    activeMonth: String,
    onSetStatus: (id: String, status: String) -> Unit,
) {
    val cf = remember(state, activeMonth) {
        AccountingEngine.calculateMonthlyCashFlow(state.transactions, activeMonth, state.settings.openingBalancePaise, state.settings.planningIncomeOverridePaise, state.members.sumOf { it.monthlyIncomePaise })
    }
    val allInsights = remember(state, cf) { IntelligenceEngine.generate(state, cf) }
    val statusMap = remember(state.insightStatuses) { state.insightStatuses.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Text("Deterministic Offline Money Insights", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(allInsights, key = { it.id }) { ins ->
            val st = statusMap[ins.id]?.status
            SffCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when (ins.severity) { "warn" -> Icons.Default.WarningAmber; "good" -> Icons.Default.CheckCircle; else -> Icons.Default.Lightbulb },
                        null,
                        tint = when (ins.severity) { "warn" -> DebtAmber; "good" -> IncomeGreen; else -> MaterialTheme.colorScheme.primary },
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(ins.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Text(ins.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (st != null) {
                        Text(st.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    } else {
                        TextButton(onClick = { onSetStatus(ins.id, "dismissed") }) { Text("Dismiss") }
                        TextButton(onClick = { onSetStatus(ins.id, "accepted") }) { Text(ins.actionLabel) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }
}

@Composable
fun ReportsExportScreen(
    state: HouseholdState,
    onExport: (String) -> Unit,
) {
    val hide = state.settings.hideAmounts
    val nw = remember(state) { AccountingEngine.calculateNetWorth(state) }

    val availableMonths = remember(state.transactions) {
        val fromTx = state.transactions.mapNotNull { it.date.take(7).takeIf { ym -> ym.length == 7 } }.toSet()
        val nowYm = YearMonth.now()
        val defaults = (0L..5L).map { nowYm.minusMonths(it).toString() }.toSet()
        (fromTx + defaults).sortedDescending()
    }
    val availableFyStarts = remember(state.transactions) {
        val nowYm = YearMonth.now()
        val curFyStart = if (nowYm.monthValue >= 4) nowYm.year else nowYm.year - 1
        val fromTx = state.transactions.mapNotNull {
            val y = it.date.take(4).toIntOrNull() ?: return@mapNotNull null
            val m = it.date.drop(5).take(2).toIntOrNull() ?: return@mapNotNull null
            if (m >= 4) y else y - 1
        }.toSet()
        (fromTx + setOf(curFyStart - 1, curFyStart)).sortedDescending()
    }

    var compareMode by remember { mutableStateOf("month") } // "month" | "fy"
    var leftMonth by remember(availableMonths) { mutableStateOf(availableMonths.getOrElse(1) { availableMonths.first() }) }
    var rightMonth by remember(availableMonths) { mutableStateOf(availableMonths.first()) }
    var leftFy by remember(availableFyStarts) { mutableStateOf(availableFyStarts.getOrElse(1) { availableFyStarts.first() }) }
    var rightFy by remember(availableFyStarts) { mutableStateOf(availableFyStarts.first()) }

    val leftMetrics = remember(state.transactions, compareMode, leftMonth, leftFy) {
        if (compareMode == "month") PeriodAnalytics.summarizeMonth(state.transactions, leftMonth)
        else PeriodAnalytics.summarizeFinancialYear(state.transactions, leftFy)
    }
    val rightMetrics = remember(state.transactions, compareMode, rightMonth, rightFy) {
        if (compareMode == "month") PeriodAnalytics.summarizeMonth(state.transactions, rightMonth)
        else PeriodAnalytics.summarizeFinancialYear(state.transactions, rightFy)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                Text("Consolidated Household Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Transactions: ${state.transactions.size}  •  Goals: ${state.goals.size}  •  Loans: ${state.loans.size}  •  Investments: ${state.investments.size}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                Text("Net Worth: ${Money.formatINR(nw.netWorthPaise, hide)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }

        // Interactive Month-End & Year-over-Year (FY) Comparison
        item {
            SffCard(modifier = Modifier.testTag("reports_comparison_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Period & YoY Comparison", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = compareMode == "month",
                            onClick = { compareMode = "month" },
                            label = { Text("Month") },
                            modifier = Modifier.testTag("compare_mode_month"),
                        )
                        FilterChip(
                            selected = compareMode == "fy",
                            onClick = { compareMode = "fy" },
                            label = { Text("FY YoY") },
                            modifier = Modifier.testTag("compare_mode_fy"),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (compareMode == "month") {
                    Text("Compare A:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableMonths.take(12)) { ym ->
                            FilterChip(selected = leftMonth == ym, onClick = { leftMonth = ym }, label = { Text(ym) })
                        }
                    }
                    Text("vs B:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableMonths.take(12)) { ym ->
                            FilterChip(selected = rightMonth == ym, onClick = { rightMonth = ym }, label = { Text(ym) })
                        }
                    }
                } else {
                    Text("Compare Financial Year A:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableFyStarts) { yr ->
                            val lbl = "FY $yr-${((yr + 1) % 100).toString().padStart(2, '0')}"
                            FilterChip(selected = leftFy == yr, onClick = { leftFy = yr }, label = { Text(lbl) })
                        }
                    }
                    Text("vs Financial Year B:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableFyStarts) { yr ->
                            val lbl = "FY $yr-${((yr + 1) % 100).toString().padStart(2, '0')}"
                            FilterChip(selected = rightFy == yr, onClick = { rightFy = yr }, label = { Text(lbl) })
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("Metric", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f))
                    Text(leftMetrics.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(rightMetrics.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("Delta", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f))
                }
                Spacer(Modifier.height(6.dp))
                ComparisonRow("Income", leftMetrics.incomePaise, rightMetrics.incomePaise, hide, higherIsBetter = true)
                ComparisonRow("Expense", leftMetrics.expensePaise, rightMetrics.expensePaise, hide, higherIsBetter = false)
                ComparisonRow("Savings", leftMetrics.savingsPaise, rightMetrics.savingsPaise, hide, higherIsBetter = true)
                ComparisonRow("Debt / EMI", leftMetrics.debtPaise, rightMetrics.debtPaise, hide, higherIsBetter = false)
                ComparisonRow("Net Cash", leftMetrics.netCashFlowPaise, rightMetrics.netCashFlowPaise, hide, higherIsBetter = true)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Savings Rate", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = SavingTeal)
                    Text(
                        "${"%.1f".format(leftMetrics.savingsRatePct)}% → ${"%.1f".format(rightMetrics.savingsRatePct)}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = SavingTeal,
                    )
                }
            }
        }

        item {
            ExportOptionCard("12-Sheet Excel Workbook (.xlsx)", "Dashboard, CashFlow, Transactions, Family, Goals, Contributions, Loans, Investments, BillsAndTax, TaxSummary, Strategies, Markets", Icons.Default.TableChart, "export_xlsx_btn") { onExport("xlsx") }
        }
        item {
            ExportOptionCard("Printable Household Report (.pdf)", "Summary of Net Worth, Cash Flow Equation, Tax Deductions, and latest 24 transactions", Icons.Default.PictureAsPdf, "export_pdf_btn") { onExport("pdf") }
        }
        item {
            ExportOptionCard("Ledger Export (.csv)", "UTF-8 spreadsheet of all transactions ready for Excel or Google Sheets", Icons.Default.GridOn, "export_csv_btn") { onExport("csv") }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }
}

@Composable
private fun ComparisonRow(label: String, a: Long, b: Long, hide: Boolean, higherIsBetter: Boolean) {
    val diff = b - a
    val favorable = if (higherIsBetter) diff >= 0L else diff <= 0L
    val deltaColor = if (diff == 0L) MaterialTheme.colorScheme.onSurfaceVariant else if (favorable) IncomeGreen else ExpenseRose
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.1f))
        Text(Money.formatINRCompact(a, hide), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
        Text(Money.formatINRCompact(b, hide), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            if (hide) Money.MASKED else "${if (diff > 0) "+" else if (diff < 0) "-" else ""}${Money.formatINRCompact(abs(diff), false)}",
            style = MaterialTheme.typography.labelSmall,
            color = deltaColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(0.9f),
        )
    }
}

@Composable
private fun ExportOptionCard(title: String, desc: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tag: String, onClick: () -> Unit) {
    SffCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag)) { Text("Generate & Share") }
    }
}

@Composable
fun SettingsScreen(
    state: HouseholdState,
    dbSizeKb: Long,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onLockNow: () -> Unit,
    onExportEncrypted: (String) -> Unit,
    onImportEncrypted: (Uri, String) -> Unit,
    onResetSampleData: () -> Unit,
) {
    val s = state.settings
    var showSetPin by remember { mutableStateOf(false) }
    var showEncrypt by remember { mutableStateOf(false) }
    var showDecrypt by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            showDecrypt = true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard {
                Text("Appearance & Language", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                ToggleRow("Dark Mode", s.darkMode) { dark -> onUpdateSettings { it.copy(darkMode = dark, useSystemTheme = false) } }
                ToggleRow("Mask All Amounts (₹••••••)", s.hideAmounts) { h -> onUpdateSettings { it.copy(hideAmounts = h) } }
                Spacer(Modifier.height(8.dp))
                Text("Language", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = s.language == "en", onClick = { onUpdateSettings { it.copy(language = "en") } }, label = { Text("English") })
                    FilterChip(selected = s.language == "hi", onClick = { onUpdateSettings { it.copy(language = "hi") } }, label = { Text("हिन्दी (Hindi)") })
                }
            }
        }

        item {
            SffCard {
                Text("Security & Privacy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showSetPin = true }, modifier = Modifier.weight(1f).testTag("set_pin_btn")) {
                        Text(if (s.appPinHash.isBlank()) "Set 4-Digit PIN" else "Change PIN")
                    }
                    if (s.appPinHash.isNotBlank()) {
                        OutlinedButton(onClick = onLockNow) { Text("Lock Now") }
                    }
                }
                if (s.appPinHash.isNotBlank()) {
                    val context = LocalContext.current
                    val canBio = remember(context) { BiometricHelper.canAuthenticate(context) }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Fingerprint / Face Unlock", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (canBio) "Unlock faster with biometrics (PIN fallback ready)"
                                else "Enroll fingerprint/face in Android Settings to enable",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = s.biometricEnabled && canBio,
                            enabled = canBio,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(biometricEnabled = enabled) } },
                            modifier = Modifier.testTag("biometric_toggle"),
                        )
                    }
                    TextButton(onClick = { onUpdateSettings { it.copy(appPinHash = "", biometricEnabled = false, autoLockMinutes = 0) } }) {
                        Text("Remove App PIN Lock", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Inactivity Auto-Lock", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0 to "Off", 2 to "2 min", 5 to "5 min", 15 to "15 min")) { (mins, lbl) ->
                        FilterChip(selected = s.autoLockMinutes == mins, onClick = { onUpdateSettings { it.copy(autoLockMinutes = mins) } }, label = { Text(lbl) })
                    }
                }
            }
        }

        item {
            SffCard {
                Text("Market Sync & Reminders", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                ToggleRow("Sync Live Prices on App Open", s.syncOnOpen) { v -> onUpdateSettings { it.copy(syncOnOpen = v) } }
                Text("Zero background polling loops — syncs once on open when online.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                ToggleRow("Daily Evening Reminder (${s.eveningReminderTime})", s.eveningReminderEnabled) { v -> onUpdateSettings { it.copy(eveningReminderEnabled = v) } }
            }
        }

        item {
            SffCard {
                Text("Encrypted Backup & Storage", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Local Room SQLite database: $dbSizeKb KB • 100% on-device", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showEncrypt = true }, modifier = Modifier.weight(1f).testTag("encrypted_backup_btn")) {
                        Text("AES-256 Backup")
                    }
                    OutlinedButton(onClick = { restorePicker.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) {
                        Text("Restore")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onResetSampleData, modifier = Modifier.fillMaxWidth()) {
                    Text("Reset to Sharma Family Sample Data")
                }
            }
        }

        item {
            SffCard {
                Text("Local Audit Log (Latest 10)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
                state.auditLogs.take(10).forEach { log ->
                    Text("${fmt.format(Date(log.timestamp))} • ${log.action}: ${log.detail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }

    if (showSetPin) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSetPin = false },
            title = { Text("Set 4-Digit App PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4) newPin = it.filter(Char::isDigit) },
                    label = { Text("4-digit PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(enabled = newPin.length == 4, onClick = {
                    onUpdateSettings { it.copy(appPinHash = Money.hashPin(newPin)) }
                    showSetPin = false
                }) { Text("Save PIN") }
            },
            dismissButton = { TextButton(onClick = { showSetPin = false }) { Text("Cancel") } },
        )
    }

    if (showEncrypt) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEncrypt = false },
            title = { Text("Create AES-256-GCM Backup") },
            text = {
                OutlinedTextField(pass, { pass = it }, label = { Text("Backup Passphrase (min 4 chars)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
            },
            confirmButton = {
                Button(enabled = pass.length >= 4, onClick = { onExportEncrypted(pass); showEncrypt = false }) { Text("Encrypt & Share") }
            },
            dismissButton = { TextButton(onClick = { showEncrypt = false }) { Text("Cancel") } },
        )
    }

    if (showDecrypt && pendingRestoreUri != null) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDecrypt = false },
            title = { Text("Restore Encrypted Backup") },
            text = {
                OutlinedTextField(pass, { pass = it }, label = { Text("Backup Passphrase") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
            },
            confirmButton = {
                Button(enabled = pass.isNotBlank(), onClick = {
                    pendingRestoreUri?.let { onImportEncrypted(it, pass) }
                    showDecrypt = false
                }) { Text("Decrypt & Restore") }
            },
            dismissButton = { TextButton(onClick = { showDecrypt = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
