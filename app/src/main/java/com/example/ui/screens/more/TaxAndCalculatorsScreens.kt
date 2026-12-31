package com.example.ui.screens.more

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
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
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.theme.LocalSffTokens

@Composable
fun TaxTrackerScreen(state: HouseholdState) {
    val hide = state.settings.hideAmounts
    val totals = remember(state.transactions, state.investments) { AccountingEngine.taxSectionTotalsPaise(state) }
    var annualIncomeText by remember {
        val est = (state.members.sumOf { it.monthlyIncomePaise } * 12L).coerceAtLeast(Money.toPaise(12_00_000.0))
        mutableStateOf("%.0f".format(Money.fromPaise(est)))
    }
    var hraAnnualText by remember { mutableStateOf("0") }
    var seniorParents by remember { mutableStateOf(false) }

    val cap80C = Money.toPaise(1_50_000.0)
    val cap80D = if (seniorParents) Money.toPaise(1_00_000.0) else Money.toPaise(50_000.0)
    val capNps = Money.toPaise(50_000.0)

    val comparison = remember(annualIncomeText, hraAnnualText, totals, seniorParents) {
        Calculators.compareTaxRegimes(
            grossAnnualIncomePaise = Money.parseRupeesToPaise(annualIncomeText),
            section80CPaise = totals.section80CPaise,
            section80DPaise = totals.section80DPaise,
            section80DParentsSenior = seniorParents,
            section80CCD1BPaise = totals.section80CCD1BPaise,
            hraExemptionPaise = Money.parseRupeesToPaise(hraAnnualText),
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text("Tax Regime Recommendation ($TAX_RULE_VERSION)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${comparison.recommendedRegime} Regime saves ${Money.formatINR(comparison.annualSavingsPaise, hide)} / yr",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("New Regime Tax", style = MaterialTheme.typography.labelSmall)
                        MoneyText(comparison.newRegimeTaxPaise, hide, fontSizeSp = 15f, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Old Regime Tax", style = MaterialTheme.typography.labelSmall)
                        MoneyText(comparison.oldRegimeTaxPaise, hide, fontSizeSp = 15f, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            SffCard {
                Text("Auto-Calculated Deduction Caps", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                TaxCapBar("Section 80C (PPF, EPF, ELSS)", totals.section80CPaise, cap80C, hide)
                Spacer(Modifier.height(10.dp))
                TaxCapBar("Section 80D (Health Insurance)", totals.section80DPaise, cap80D, hide)
                Spacer(Modifier.height(10.dp))
                TaxCapBar("Section 80CCD(1B) (NPS)", totals.section80CCD1BPaise, capNps, hide)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Senior Citizen Parents (80D ₹1L cap)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = seniorParents, onCheckedChange = { seniorParents = it })
                }
            }
        }

        item {
            SffCard {
                Text("Inputs for Comparison", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(annualIncomeText, { annualIncomeText = it }, label = { Text("Annual Gross Income ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(hraAnnualText, { hraAnnualText = it }, label = { Text("Eligible HRA Exemption ₹ / yr") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }
}

@Composable
private fun TaxCapBar(label: String, used: Long, cap: Long, hide: Boolean) {
    val extras = LocalSffTokens.current
    val pct = (used.toFloat() / cap.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text("${Money.formatINRCompact(used, hide)} / ${Money.formatINRCompact(cap, hide)}", style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { pct },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = if (pct >= 1f) extras.positive else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

private val ALL_CALC_NAMES = listOf(
    "Tax", "HRA", "SIP", "Lumpsum", "FD", "RD", "PPF", "CAGR", "EMI", "Prepay", "Inflation", "GST", "Term Ins."
)

@Composable
fun CalculatorsScreen(
    state: HouseholdState,
    onSaveCalculation: (type: String, title: String, summary: String) -> Unit,
    onDeleteCalculation: (String) -> Unit,
) {
    var selected by remember { mutableStateOf("SIP") }
    var a by remember { mutableStateOf("15000") }
    var b by remember { mutableStateOf("12") }
    var c by remember { mutableStateOf("10") }
    var d by remember { mutableStateOf("0") }
    var toggle by remember { mutableStateOf(false) }
    var showAllSaved by remember { mutableStateOf(false) }

    val resultSummary: Pair<String, String> = remember(selected, a, b, c, d, toggle) {
        val av = a.toDoubleOrNull() ?: 0.0
        val bv = b.toDoubleOrNull() ?: 0.0
        val cv = c.toIntOrNull()?.coerceIn(1, 50) ?: 10
        val dv = d.toDoubleOrNull() ?: 0.0
        when (selected) {
            "Tax" -> {
                val res = Calculators.compareTaxRegimes(Money.toPaise(av), Money.toPaise(bv), Money.toPaise(dv))
                "Best: ${res.recommendedRegime} Regime" to "New Tax: ${Money.formatINR(res.newRegimeTaxPaise)}  |  Old Tax: ${Money.formatINR(res.oldRegimeTaxPaise)}  |  Saves: ${Money.formatINR(res.annualSavingsPaise)}"
            }
            "HRA" -> {
                val ex = Calculators.calculateHraExemptionPaise(Money.toPaise(av), Money.toPaise(bv), Money.toPaise(dv), toggle)
                "Annual HRA Exemption" to Money.formatINR(ex)
            }
            "SIP" -> {
                val fv = Calculators.calculateSipFutureValuePaise(Money.toPaise(av), bv, cv, dv)
                "SIP Future Value ($cv yrs)" to Money.formatINR(fv)
            }
            "Lumpsum" -> {
                val fv = Calculators.calculateLumpsumPaise(Money.toPaise(av), bv, cv)
                "Lumpsum Value ($cv yrs)" to Money.formatINR(fv)
            }
            "FD" -> {
                val fv = Calculators.calculateFdPaise(Money.toPaise(av), bv, cv)
                "FD Maturity ($cv yrs, quarterly)" to Money.formatINR(fv)
            }
            "RD" -> {
                val fv = Calculators.calculateRdPaise(Money.toPaise(av), bv, cv)
                "RD Maturity ($cv yrs)" to Money.formatINR(fv)
            }
            "PPF" -> {
                val fv = Calculators.calculatePpfPaise(Money.toPaise(av), if (bv > 0) bv else 7.1, cv)
                "PPF Maturity ($cv yrs)" to Money.formatINR(fv)
            }
            "CAGR" -> {
                val pct = Calculators.calculateCagrPct(Money.toPaise(av), Money.toPaise(bv), cv.toDouble())
                "Annualized CAGR" to "${"%.2f".format(pct)}%"
            }
            "EMI" -> {
                val res = Calculators.calculateEmi(Money.toPaise(av), bv, cv * 12)
                "Monthly EMI" to "${Money.formatINR(res.monthlyEmiPaise)}  |  Total Int: ${Money.formatINRCompact(res.totalInterestPaise)}"
            }
            "Prepay" -> {
                val (savedM, savedI) = Calculators.calculatePrepaymentSavings(Money.toPaise(av), bv, cv * 12, Money.toPaise(dv))
                "Prepayment Savings" to "Saves $savedM months & ${Money.formatINR(savedI)} interest"
            }
            "Inflation" -> {
                val fv = Calculators.calculateInflationAdjustedPaise(Money.toPaise(av), bv, cv)
                "Future Cost ($cv yrs @ ${bv}%)" to Money.formatINR(fv)
            }
            "GST" -> {
                val (base, gst, tot) = Calculators.calculateGst(Money.toPaise(av), bv, toggle)
                "GST (${if (toggle) "Inclusive" else "Exclusive"})" to "Base ${Money.formatINR(base)} + GST ${Money.formatINR(gst)} = ${Money.formatINR(tot)}"
            }
            else -> { // Term Ins.
                val need = Calculators.calculateTermInsuranceNeedPaise(Money.toPaise(av), Money.toPaise(bv), Money.toPaise(dv), cv)
                "Recommended Term Cover" to Money.formatINR(need)
            }
        }
    }

    val labels = when (selected) {
        "Tax" -> Triple("Annual Income ₹", "80C Deduction ₹", "80D Deduction ₹")
        "HRA" -> Triple("Annual Basic ₹", "HRA Received ₹", "Annual Rent ₹")
        "SIP" -> Triple("Monthly SIP ₹", "Return % p.a.", "Step-Up % / yr")
        "Lumpsum", "FD", "Inflation" -> Triple("Amount ₹", "Rate % p.a.", "")
        "RD" -> Triple("Monthly Deposit ₹", "Rate % p.a.", "")
        "PPF" -> Triple("Annual Deposit ₹", "Rate % (7.1)", "")
        "CAGR" -> Triple("Initial ₹", "Final ₹", "")
        "EMI" -> Triple("Loan Principal ₹", "Interest % p.a.", "")
        "Prepay" -> Triple("Loan Principal ₹", "Interest % p.a.", "Extra Monthly ₹")
        "GST" -> Triple("Amount ₹", "GST Rate %", "")
        else -> Triple("Annual Income ₹", "Total Loans ₹", "Existing Savings ₹")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ALL_CALC_NAMES) { name ->
                    FilterChip(
                        selected = selected == name,
                        onClick = {
                            selected = name
                            when (name) {
                                "Tax" -> { a = "1400000"; b = "150000"; c = "1"; d = "25000" }
                                "HRA" -> { a = "720000"; b = "288000"; c = "1"; d = "300000" }
                                "SIP" -> { a = "15000"; b = "12"; c = "10"; d = "10" }
                                "CAGR" -> { a = "100000"; b = "250000"; c = "5"; d = "0" }
                                "EMI", "Prepay" -> { a = "3000000"; b = "8.75"; c = "15"; d = "5000" }
                                "GST" -> { a = "10000"; b = "18"; c = "1"; d = "0" }
                                "Term Ins." -> { a = "1500000"; b = "3500000"; c = "15"; d = "1000000" }
                                else -> { a = "100000"; b = "7.5"; c = "10"; d = "0" }
                            }
                        },
                        label = { Text(name) },
                        modifier = Modifier.testTag("calc_chip_$name"),
                    )
                }
            }
        }

        item {
            SffCard {
                Text("$selected Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(a, { a = it }, label = { Text(labels.first) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                if (selected != "Inflation" || true) {
                    OutlinedTextField(b, { b = it }, label = { Text(labels.second) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
                if (selected !in listOf("Tax", "HRA", "GST")) {
                    OutlinedTextField(c, { c = it }, label = { Text("Years") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
                if (labels.third.isNotBlank()) {
                    OutlinedTextField(d, { d = it }, label = { Text(labels.third) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
                if (selected == "GST" || selected == "HRA") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (selected == "GST") "Amount is GST-Inclusive" else "Metro City (50% cap)")
                        Switch(checked = toggle, onCheckedChange = { toggle = it })
                    }
                }
            }
        }

        item {
            SffCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(resultSummary.first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.height(4.dp))
                        Text(resultSummary.second, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    IconButton(onClick = { onSaveCalculation(selected, resultSummary.first, resultSummary.second) }) {
                        Icon(Icons.Default.BookmarkAdd, "Save calculation", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }

        if (state.savedCalculations.isNotEmpty()) {
            val shownCalcs = if (showAllSaved) state.savedCalculations else state.savedCalculations.take(3)
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent Saved Calculations (${state.savedCalculations.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (state.savedCalculations.size > 3) {
                        TextButton(onClick = { showAllSaved = !showAllSaved }, modifier = Modifier.testTag("toggle_all_calcs_btn")) {
                            Text(if (showAllSaved) "Show Top 3" else "Show All (${state.savedCalculations.size})")
                        }
                    }
                }
            }
            items(shownCalcs, key = { it.id }) { sc ->
                SffCard(contentPadding = 12.dp) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${sc.calculatorType} • ${sc.title}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(sc.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteCalculation(sc.id) }) {
                            Icon(Icons.Default.DeleteOutline, "Delete", Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }
}
