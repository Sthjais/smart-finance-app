package com.example.ui.screens.more

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.domain.*
import com.example.service.BiometricHelper
import com.example.service.MorningAlertScheduler
import com.example.service.ReceiptOcrHelper
import com.example.service.SafAutoBackup
import com.example.ui.components.MoneyText
import com.example.ui.components.PaymentModeSplitCard
import com.example.ui.components.SffCard
import com.example.ui.theme.AVAILABLE_THEME_PALETTES
import com.example.ui.theme.LocalSffTokens
import java.text.SimpleDateFormat
import java.time.YearMonth
import java.util.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun FreedomFireScreen(state: HouseholdState) {
    val lang = state.settings.language
    val hide = state.settings.hideAmounts
    val extras = LocalSffTokens.current
    val nw = remember(state) { AccountingEngine.calculateNetWorth(state) }
    val ym = YearMonth.now().toString()
    val cf = remember(state) {
        AccountingEngine.calculateMonthlyCashFlow(state.transactions, ym, state.settings.openingBalancePaise, state.settings.planningIncomeOverridePaise, state.members.sumOf { it.monthlyIncomePaise })
    }
    var monthlyExpRupees by remember {
        mutableFloatStateOf(Money.fromPaise(maxOf(cf.expensePaise, Money.toPaise(65_000.0))).toFloat().coerceIn(15_000f, 250_000f))
    }
    var sipMonthlyRupees by remember {
        mutableFloatStateOf(Money.fromPaise(maxOf(cf.savingsPaise, Money.toPaise(35_000.0))).toFloat().coerceIn(2_000f, 150_000f))
    }
    var returnPct by remember { mutableFloatStateOf(11.5f) }

    val expPaise = (monthlyExpRupees / 1000f).roundToLong() * 1000L * 100L
    val sipP = (sipMonthlyRupees / 500f).roundToLong() * 500L * 100L
    val r = (returnPct * 2f).roundToInt() / 2.0
    val fireNumber = Calculators.calculateFireNumberPaise(expPaise, 25)
    val currentCorpus = (nw.totalSavingsPaise + nw.totalInvestmentsValuePaise).coerceAtLeast(0L)
    val progress = if (fireNumber > 0L) (currentCorpus.toFloat() / fireNumber.toFloat()).coerceIn(0f, 1f) else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text(AppStrings.tr("fire_title", lang), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                MoneyText(fireNumber, hide, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSizeSp = 26f, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
                Spacer(Modifier.height(4.dp))
                Text(
                    if (lang == "hi") "${(progress * 100).toInt()}% पूर्ण (${Money.formatINRCompact(currentCorpus, hide)} वर्तमान पूंजी)"
                    else "${(progress * 100).toInt()}% reached (${Money.formatINRCompact(currentCorpus, hide)} corpus)",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        item {
            SffCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(AppStrings.tr("what_if", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (lang == "hi") "लक्ष्य मासिक खर्च" else "Target Monthly Expense", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Money.formatINR(expPaise, hide), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = monthlyExpRupees,
                    onValueChange = { monthlyExpRupees = it },
                    valueRange = 15_000f..250_000f,
                    modifier = Modifier.testTag("fire_expense_slider"),
                )

                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (lang == "hi") "मासिक SIP निवेश" else "Monthly SIP", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Money.formatINR(sipP, hide), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = extras.positive)
                }
                Slider(
                    value = sipMonthlyRupees,
                    onValueChange = { sipMonthlyRupees = it },
                    valueRange = 2_000f..150_000f,
                    modifier = Modifier.testTag("fire_sip_slider"),
                )

                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (lang == "hi") "अपेक्षित वार्षिक रिटर्न" else "Expected Annual Return", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${"%.1f".format(r)}%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = returnPct,
                    onValueChange = { returnPct = it },
                    valueRange = 6f..18f,
                    steps = 23,
                    modifier = Modifier.testTag("fire_return_slider"),
                )
            }
        }
        item {
            Text(AppStrings.tr("wealth_milestones", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(listOf(5, 10, 15, 20)) { yrs ->
            val projected = Calculators.calculateLumpsumPaise(currentCorpus, r, yrs) + Calculators.calculateSipFutureValuePaise(sipP, r, yrs)
            val achieved = projected >= fireNumber
            SffCard(contentPadding = 14.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(if (lang == "hi") "$yrs-वर्ष पड़ाव" else "$yrs-Year Milestone", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (achieved) (if (lang == "hi") "FIRE लक्ष्य प्राप्त" else "FIRE Achieved")
                            else "${((projected.toDouble() / fireNumber.coerceAtLeast(1L)) * 100).toInt()}% ${if (lang == "hi") "लक्ष्य का" else "of target"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (achieved) extras.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MoneyText(projected, hide, color = if (achieved) extras.positive else MaterialTheme.colorScheme.primary, fontSizeSp = 17f, fontWeight = FontWeight.Bold, compact = true)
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
    val lang = state.settings.language
    val extras = LocalSffTokens.current
    val cf = remember(state, activeMonth) {
        AccountingEngine.calculateMonthlyCashFlow(state.transactions, activeMonth, state.settings.openingBalancePaise, state.settings.planningIncomeOverridePaise, state.members.sumOf { it.monthlyIncomePaise })
    }
    val allInsights = remember(state, cf) { IntelligenceEngine.generate(state, cf) }
    val subScan = remember(state.transactions) { SubscriptionDetector.scan(state.transactions) }
    val paymentShares = remember(state.transactions, activeMonth, state.settings.selectedMemberId) {
        PeriodAnalytics.paymentMethodBreakdown(state.transactions, activeMonth, state.settings.selectedMemberId)
    }
    val statusMap = remember(state.insightStatuses) { state.insightStatuses.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (paymentShares.isNotEmpty()) {
            item {
                PaymentModeSplitCard(
                    shares = paymentShares,
                    hideAmounts = state.settings.hideAmounts,
                    language = lang,
                )
            }
        }
        if (subScan.subscriptions.isNotEmpty()) {
            item {
                SffCard(
                    containerColor = if (subScan.hikeCount > 0) extras.alert.copy(alpha = 0.08f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.testTag("insights_subscriptions_card"),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Autorenew, contentDescription = null, tint = if (subScan.hikeCount > 0) extras.alert else MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    if (lang == "hi") "आवर्ती सब्सक्रिप्शन स्कैनर" else "Recurring Subscriptions",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "${subScan.subscriptions.size} detected" + if (subScan.hikeCount > 0) " • ${subScan.hikeCount} price hike(s)!" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (subScan.hikeCount > 0) extras.alert else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        MoneyText(subScan.totalMonthlyBurnPaise, state.settings.hideAmounts, fontSizeSp = 15f, fontWeight = FontWeight.Bold, compact = true)
                    }
                    if (subScan.hikeCount > 0) {
                        Spacer(Modifier.height(6.dp))
                        subScan.subscriptions.filter { it.isPriceHike }.take(3).forEach { sub ->
                            Text(
                                "• ${sub.title}: ${Money.formatINR(sub.previousAmountPaise, state.settings.hideAmounts)} → ${Money.formatINR(sub.latestAmountPaise, state.settings.hideAmounts)} (+${"%.0f".format(sub.priceHikePct)}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.alert,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
        item { Text(AppStrings.tr("offline_insights_title", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(allInsights, key = { it.id }) { ins ->
            val st = statusMap[ins.id]?.status
            SffCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when (ins.severity) { "warn" -> Icons.Default.WarningAmber; "good" -> Icons.Default.CheckCircle; else -> Icons.Default.Lightbulb },
                        null,
                        tint = when (ins.severity) { "warn" -> extras.warning; "good" -> extras.positive; else -> MaterialTheme.colorScheme.primary },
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
                        TextButton(onClick = { onSetStatus(ins.id, "dismissed") }) { Text(AppStrings.tr("dismiss", lang)) }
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
    val lang = state.settings.language
    val hide = state.settings.hideAmounts
    val extras = LocalSffTokens.current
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
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            NetWorthHeroCard(state = state, nw = nw, hideAmounts = hide)
        }
        item {
            NetWorthGrowthCard(snapshots = state.netWorthSnapshots, hideAmounts = hide)
        }

        // Interactive Month-End & Year-over-Year (FY) Comparison
        item {
            SffCard(modifier = Modifier.testTag("reports_comparison_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(AppStrings.tr("period_yoy", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = compareMode == "month",
                            onClick = { compareMode = "month" },
                            label = { Text(AppStrings.tr("month", lang)) },
                            modifier = Modifier.testTag("compare_mode_month"),
                        )
                        FilterChip(
                            selected = compareMode == "fy",
                            onClick = { compareMode = "fy" },
                            label = { Text(AppStrings.tr("fy_yoy", lang)) },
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
                ComparisonRow(AppStrings.tr("income", lang), leftMetrics.incomePaise, rightMetrics.incomePaise, hide, higherIsBetter = true)
                ComparisonRow(AppStrings.tr("expense", lang), leftMetrics.expensePaise, rightMetrics.expensePaise, hide, higherIsBetter = false)
                ComparisonRow(AppStrings.tr("savings", lang), leftMetrics.savingsPaise, rightMetrics.savingsPaise, hide, higherIsBetter = true)
                ComparisonRow(AppStrings.tr("debt", lang), leftMetrics.debtPaise, rightMetrics.debtPaise, hide, higherIsBetter = false)
                ComparisonRow(if (lang == "hi") "शुद्ध नकदी" else "Net Cash", leftMetrics.netCashFlowPaise, rightMetrics.netCashFlowPaise, hide, higherIsBetter = true)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (lang == "hi") "बचत दर" else "Savings Rate", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = extras.positive)
                    Text(
                        "${"%.1f".format(leftMetrics.savingsRatePct)}% → ${"%.1f".format(rightMetrics.savingsRatePct)}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = extras.positive,
                    )
                }
                Spacer(Modifier.height(12.dp))
                PeriodComparisonBarChart(
                    leftLabel = leftMetrics.label,
                    rightLabel = rightMetrics.label,
                    leftMetrics = leftMetrics,
                    rightMetrics = rightMetrics,
                )
            }
        }

        item {
            ExportOptionCard(
                if (lang == "hi") "मासिक सारांश इमेज कार्ड (.png)" else "Shareable Monthly Summary Card (.png)",
                if (lang == "hi") "परिवार/व्हाट्सऐप पर साझा करने के लिए सुंदर ग्राफिक रिपोर्ट (गोपनीयता मास्क सुरक्षित)" else "Clean 1080×1350 graphic card with spend, savings rate & top 3 categories",
                Icons.Default.Image,
                "export_summary_card_btn",
                if (lang == "hi") "इमेज कार्ड साझा करें" else "Share Image Card",
            ) { onExport("summary_card") }
        }
        item {
            SffCard(modifier = Modifier.testTag("export_whatsapp_summary_card")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Share, null, tint = extras.positive, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (lang == "hi") "व्हाट्सऐप मासिक सारांश (EN / हिन्दी)" else "WhatsApp Monthly Summary (EN / Hindi)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (lang == "hi") "आय, खर्च, बचत, शीर्ष 3 श्रेणियाँ और मुख्य उपलब्धि टेक्स्ट संदेश में भेजें" else "Formatted text summary with income, spend, savings & top 3 categories",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onExport("whatsapp_en") },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).testTag("export_wa_en_btn"),
                    ) { Text("English") }
                    OutlinedButton(
                        onClick = { onExport("whatsapp_hi") },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).testTag("export_wa_hi_btn"),
                    ) { Text("हिन्दी") }
                }
            }
        }
        item {
            var selectedFyStart by remember(availableFyStarts) { mutableStateOf(availableFyStarts.first()) }
            val fyEndShort = ((selectedFyStart + 1) % 100).toString().padStart(2, '0')
            SffCard(modifier = Modifier.testTag("export_fy_pdf_card")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountBalance, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (lang == "hi") "वित्तीय वर्ष ITR / CA रिपोर्ट (.pdf)" else "Financial Year ITR / CA Report (.pdf)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (lang == "hi") "अप्रैल–मार्च का पूरा आय, खर्च, बचत, GST, 80C/80D/NPS व सदस्य-वार सारांश (CA फाइलिंग के लिए पूर्ण राशि सहित)।"
                            else "Full April–March summary of income, expenses, savings, GST, 80C/80D/NPS & member totals (unmasked for CA filing).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableFyStarts) { fyStart ->
                        val shortEnd = ((fyStart + 1) % 100).toString().padStart(2, '0')
                        FilterChip(
                            selected = selectedFyStart == fyStart,
                            onClick = { selectedFyStart = fyStart },
                            label = { Text("FY $fyStart-$shortEnd") },
                            shape = CircleShape,
                            modifier = Modifier.testTag("export_fy_chip_$fyStart"),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onExport("fy_pdf:$selectedFyStart") },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().testTag("export_fy_pdf_btn"),
                ) {
                    Text(
                        if (lang == "hi") "FY $selectedFyStart-$fyEndShort PDF एक्सपोर्ट करें"
                        else "Export FY $selectedFyStart-$fyEndShort ITR PDF",
                    )
                }
            }
        }
        item {
            ExportOptionCard("12-Sheet Excel Workbook (.xlsx)", "Dashboard, CashFlow, Transactions, Family, Goals, Contributions, Loans, Investments, BillsAndTax, TaxSummary, Strategies, Markets", Icons.Default.TableChart, "export_xlsx_btn", AppStrings.tr("export_share", lang)) { onExport("xlsx") }
        }
        item {
            ExportOptionCard("Printable Household Report (.pdf)", "Summary of Net Worth, Cash Flow Equation, Tax Deductions, and latest 24 transactions", Icons.Default.PictureAsPdf, "export_pdf_btn", AppStrings.tr("export_share", lang)) { onExport("pdf") }
        }
        item {
            ExportOptionCard("Ledger Export (.csv)", "UTF-8 spreadsheet of all transactions ready for Excel or Google Sheets", Icons.Default.GridOn, "export_csv_btn", AppStrings.tr("export_share", lang)) { onExport("csv") }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }
}

@Composable
private fun ComparisonRow(label: String, a: Long, b: Long, hide: Boolean, higherIsBetter: Boolean) {
    val extras = LocalSffTokens.current
    val diff = b - a
    val favorable = if (higherIsBetter) diff >= 0L else diff <= 0L
    val deltaColor = if (diff == 0L) MaterialTheme.colorScheme.onSurfaceVariant else if (favorable) extras.positive else extras.alert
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
private fun PeriodComparisonBarChart(
    leftLabel: String,
    rightLabel: String,
    leftMetrics: PeriodMetrics,
    rightMetrics: PeriodMetrics,
) {
    val extras = LocalSffTokens.current
    val colorA = MaterialTheme.colorScheme.outline
    val colorB = MaterialTheme.colorScheme.primary
    val groups = listOf(
        Triple("Inc", leftMetrics.incomePaise, rightMetrics.incomePaise),
        Triple("Exp", leftMetrics.expensePaise, rightMetrics.expensePaise),
        Triple("Sav", leftMetrics.savingsPaise, rightMetrics.savingsPaise),
        Triple("EMI", leftMetrics.debtPaise, rightMetrics.debtPaise),
    )
    val maxVal = groups.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1L) ?: 1L
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(colorA))
                Spacer(Modifier.width(4.dp))
                Text(leftLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(colorB))
                Spacer(Modifier.width(4.dp))
                Text(rightLabel, style = MaterialTheme.typography.labelSmall, color = extras.positive, fontWeight = FontWeight.SemiBold)
            }
        }
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
            val slotW = size.width / groups.size
            val barW = (slotW * 0.28f).coerceAtMost(36f)
            groups.forEachIndexed { idx, (_, a, b) ->
                val cx = idx * slotW + slotW / 2f
                val hA = if (a > 0L) ((a.toFloat() / maxVal.toFloat()) * size.height).coerceAtLeast(6f) else 0f
                val hB = if (b > 0L) ((b.toFloat() / maxVal.toFloat()) * size.height).coerceAtLeast(6f) else 0f
                if (hA > 0f) {
                    drawRoundRect(colorA, androidx.compose.ui.geometry.Offset(cx - barW - 3f, size.height - hA), androidx.compose.ui.geometry.Size(barW, hA), androidx.compose.ui.geometry.CornerRadius(8f, 8f))
                }
                if (hB > 0f) {
                    drawRoundRect(colorB, androidx.compose.ui.geometry.Offset(cx + 3f, size.height - hB), androidx.compose.ui.geometry.Size(barW, hB), androidx.compose.ui.geometry.CornerRadius(8f, 8f))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            groups.forEach { (lbl, _, _) ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ExportOptionCard(
    title: String,
    desc: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    buttonLabel: String,
    onClick: () -> Unit,
) {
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
        Button(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag)) { Text(buttonLabel) }
    }
}

@Composable
fun SettingsScreen(
    state: HouseholdState,
    dbSizeKb: Long,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSelectThemePalette: (String, Boolean) -> Unit = { _, _ -> },
    onSetFontScale: (Float) -> Unit = {},
    onAddCustomCategory: (name: String, type: String) -> Unit = { _, _ -> },
    onDeleteCustomCategory: (String) -> Unit = {},
    onLockNow: () -> Unit,
    onExportEncrypted: (String) -> Unit,
    onImportEncrypted: (Uri, String) -> Unit,
    onPickBackupFolder: (Uri) -> Unit = {},
    onRunAutoBackupNow: () -> Unit = {},
    onResetSampleData: () -> Unit,
    onFreshStartWipe: () -> Unit = {},
    onReplayTour: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
) {
    val s = state.settings
    val lang = s.language
    val haptics = LocalHapticFeedback.current
    var showSetPin by remember { mutableStateOf(false) }
    var showEncrypt by remember { mutableStateOf(false) }
    var showDecrypt by remember { mutableStateOf(false) }
    var showFreshStartConfirm by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var newCatName by remember { mutableStateOf("") }
    var newCatType by remember { mutableStateOf(TxType.EXPENSE.key) }

    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            showDecrypt = true
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            onPickBackupFolder(uri)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Color Palette Theme Selector
        item {
            SffCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(AppStrings.tr("theme_palette_title", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            if (lang == "hi") "6 श्रेष्ठ थीम" else "6 Curated",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    if (lang == "hi") "पूरे ऐप के बैकग्राउंड, कार्ड, टेक्स्ट और ग्राफ के रंग तुरंत बदलता है।"
                    else "Changes canvas, cards, text contrast, accents & chart colors across the whole app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AVAILABLE_THEME_PALETTES.forEach { pal ->
                        val selected = s.themePalette == pal.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable { onSelectThemePalette(pal.id, pal.defaultDark) }
                                .padding(12.dp)
                                .testTag("theme_palette_${pal.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Mini app-screen preview tile
                            Box(
                                modifier = Modifier
                                    .size(width = 56.dp, height = 42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.previewBg)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .padding(5.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(12.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(pal.previewAccent)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .height(14.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(pal.previewCard)
                                        )
                                        Box(
                                            Modifier
                                                .width(12.dp)
                                                .height(14.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(pal.previewAccent2)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(pal.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        if (pal.defaultDark) "Dark" else "Light",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(pal.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                            if (selected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Selected theme", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        item {
            SffCard {
                Text(AppStrings.tr("appearance_lang", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ToggleRow(AppStrings.tr("dark_mode_variant", lang), s.darkMode) { dark -> onUpdateSettings { it.copy(darkMode = dark, useSystemTheme = false) } }
                ToggleRow(AppStrings.tr("mask_amounts", lang), s.hideAmounts) { h -> onUpdateSettings { it.copy(hideAmounts = h) } }
                Spacer(Modifier.height(8.dp))
                Text(AppStrings.tr("language_label", lang), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = s.language == "en", onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onUpdateSettings { it.copy(language = "en") } }, label = { Text("English") }, shape = CircleShape)
                    FilterChip(selected = s.language == "hi", onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onUpdateSettings { it.copy(language = "hi") } }, label = { Text("हिन्दी (Hindi)") }, shape = CircleShape)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onReplayTour()
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().testTag("replay_tour_btn"),
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (lang == "hi") "ऐप टूर और टिप्स फिर से दिखाएं" else "Show App Tour & Tips Again")
                }
            }
        }

        // In-App Font Size Slider Card
        item {
            val pct = (s.fontScale * 100).roundToInt()
            SffCard(modifier = Modifier.testTag("font_size_card")) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(AppStrings.tr("font_size", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            "$pct%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(AppStrings.tr("font_size_hint", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Slider(
                    value = s.fontScale.coerceIn(0.85f, 1.30f),
                    onValueChange = { onSetFontScale(((it * 20f).roundToInt() / 20f).coerceIn(0.85f, 1.30f)) },
                    valueRange = 0.85f..1.30f,
                    steps = 8,
                    modifier = Modifier.testTag("font_size_slider"),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(0.90f to "Compact 90%", 1.00f to "Default 100%", 1.15f to "Large 115%", 1.30f to "XL 130%")) { (sc, lbl) ->
                        val isSel = abs(s.fontScale - sc) < 0.03f
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetFontScale(sc)
                            },
                            label = { Text(lbl) },
                            shape = CircleShape,
                            modifier = Modifier.testTag("font_preset_${(sc * 100).roundToInt()}"),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (lang == "hi") "नमूना: किराना और सब्जी" else "Preview: Monthly Groceries",
                            fontSize = (15f * s.fontScale).sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            "₹4,850",
                            fontSize = (18f * s.fontScale).sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Custom Categories Manager Card
        item {
            SffCard(modifier = Modifier.testTag("custom_categories_card")) {
                Text(AppStrings.tr("custom_categories", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (lang == "hi") "अपनी स्वयं की श्रेणियाँ जोड़ें (जैसे: पालतू जानवर, पूजा, साइड हसल)"
                    else "Create personal categories for expenses, income, savings or debt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(TxType.EXPENSE.key, TxType.INCOME.key, TxType.SAVING.key, TxType.DEBT_PAYMENT.key)) { tk ->
                        FilterChip(
                            selected = newCatType == tk,
                            onClick = { newCatType = tk },
                            label = { Text(AppStrings.txTypeLabel(tk, lang)) },
                            shape = CircleShape,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newCatName,
                        onValueChange = { newCatName = it },
                        label = { Text(if (lang == "hi") "श्रेणी का नाम" else "Category name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("new_custom_cat_input"),
                    )
                    Button(
                        enabled = newCatName.isNotBlank(),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAddCustomCategory(newCatName.trim(), newCatType)
                            newCatName = ""
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("add_custom_cat_btn"),
                    ) {
                        Text(AppStrings.tr("add", lang))
                    }
                }
                if (state.customCategories.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    state.customCategories.forEach { cat ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(AppStrings.txTypeLabel(cat.type, lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDeleteCustomCategory(cat.id)
                                },
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete category", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // Smart Auto-Tag Rules Manager Card
        item {
            val rulesContext = LocalContext.current
            var rules by remember { mutableStateOf(AutoTagRulePrefs.loadRules(rulesContext)) }
            var newKeyword by remember { mutableStateOf("") }
            var newRuleCat by remember { mutableStateOf(EXPENSE_CATEGORIES.firstOrNull() ?: "Food") }
            var newRuleTag by remember { mutableStateOf("") }
            var newRuleMethod by remember { mutableStateOf("UPI") }
            var showAllRules by remember { mutableStateOf(false) }

            SffCard(modifier = Modifier.testTag("auto_tag_rules_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (lang == "hi") "स्मार्ट ऑटो-टैग नियम" else "Smart Auto-Tag Rules",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(
                        onClick = {
                            rules = AutoTagRulePrefs.restorePresets(rulesContext)
                        },
                        modifier = Modifier.testTag("restore_rule_presets_btn"),
                    ) {
                        Text(if (lang == "hi") "प्रीसेट जोड़ें" else "Add Presets")
                    }
                }
                Text(
                    if (lang == "hi") "जैसे 'Swiggy' लिखते ही श्रेणी, UPI और #delivery अपने आप सेट हो जाएगा।"
                    else "Typing a keyword like 'Swiggy' or 'DMart' auto-fills category, method & #tag.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newKeyword,
                        onValueChange = { newKeyword = it },
                        label = { Text(if (lang == "hi") "कीवर्ड (जैसे zomato)" else "Keyword") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("auto_rule_keyword_input"),
                    )
                    OutlinedTextField(
                        value = newRuleTag,
                        onValueChange = { newRuleTag = it },
                        label = { Text("#Tag (opt)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f).testTag("auto_rule_tag_input"),
                    )
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EXPENSE_CATEGORIES.take(10)) { cat ->
                        FilterChip(
                            selected = newRuleCat == cat,
                            onClick = { newRuleCat = cat },
                            label = { Text(AppStrings.categoryLabel(cat, lang)) },
                            shape = CircleShape,
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PAYMENT_METHODS) { pm ->
                        FilterChip(
                            selected = newRuleMethod == pm,
                            onClick = { newRuleMethod = pm },
                            label = { Text(pm) },
                            shape = CircleShape,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    enabled = newKeyword.trim().isNotBlank(),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        rules = AutoTagRulePrefs.addRule(
                            rulesContext,
                            AutoTagRule(
                                keyword = newKeyword.trim(),
                                category = newRuleCat,
                                paymentMethod = newRuleMethod,
                                tag = newRuleTag.trim().removePrefix("#").takeIf { it.isNotBlank() },
                            ),
                        )
                        newKeyword = ""
                        newRuleTag = ""
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().testTag("add_auto_rule_btn"),
                ) {
                    Text(if (lang == "hi") "नियम जोड़ें" else "Save Auto-Tag Rule")
                }
                Spacer(Modifier.height(8.dp))
                val displayed = if (showAllRules) rules else rules.take(5)
                displayed.forEach { rule ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("\"${rule.keyword}\" → ${rule.category}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                buildString {
                                    rule.paymentMethod?.let { append(it) }
                                    rule.tag?.let {
                                        if (isNotEmpty()) append(" • ")
                                        append("#$it")
                                    }
                                }.ifBlank { if (lang == "hi") "श्रेणी ऑटो-फ़िल" else "Category auto-fill" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { rules = AutoTagRulePrefs.deleteRule(rulesContext, rule.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = if (lang == "hi") "नियम हटाएं" else "Delete rule", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                if (rules.size > 5) {
                    TextButton(onClick = { showAllRules = !showAllRules }) {
                        Text(
                            if (showAllRules) (if (lang == "hi") "कम दिखाएं" else "Show fewer")
                            else (if (lang == "hi") "सभी ${rules.size} नियम दिखाएं" else "Show all ${rules.size} rules")
                        )
                    }
                }
            }
        }

        item {
            SffCard {
                Text(AppStrings.tr("security_privacy", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showSetPin = true }, modifier = Modifier.weight(1f).testTag("set_pin_btn")) {
                        Text(if (s.appPinHash.isBlank()) (if (lang == "hi") "4-अंकों का PIN सेट करें" else "Set 4-Digit PIN") else (if (lang == "hi") "PIN बदलें" else "Change PIN"))
                    }
                    if (s.appPinHash.isNotBlank()) {
                        OutlinedButton(onClick = onLockNow) { Text(AppStrings.tr("lock_now", lang)) }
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
                            Text(if (lang == "hi") "फ़िंगरप्रिंट / फ़ेस अनलॉक" else "Fingerprint / Face Unlock", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (canBio) {
                                    if (lang == "hi") "बायोमेट्रिक से तुरंत खोलें (PIN विकल्प तैयार)"
                                    else "Unlock faster with biometrics (PIN fallback ready)"
                                } else {
                                    if (lang == "hi") "चालू करने के लिए Android सेटिंग में फ़िंगरप्रिंट/फ़ेस जोड़ें"
                                    else "Enroll fingerprint/face in Android Settings to enable"
                                },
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
                        Text(if (lang == "hi") "ऐप PIN लॉक हटाएं" else "Remove App PIN Lock", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (lang == "hi") "निष्क्रियता ऑटो-लॉक" else "Inactivity Auto-Lock",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val lockOpts = if (lang == "hi") {
                        listOf(0 to "बंद", 2 to "2 मि", 5 to "5 मि", 15 to "15 मि")
                    } else {
                        listOf(0 to "Off", 2 to "2 min", 5 to "5 min", 15 to "15 min")
                    }
                    items(lockOpts) { (mins, lbl) ->
                        FilterChip(selected = s.autoLockMinutes == mins, onClick = { onUpdateSettings { it.copy(autoLockMinutes = mins) } }, label = { Text(lbl) })
                    }
                }
            }
        }

        item {
            SffCard {
                Text(AppStrings.tr("market_sync_title", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                ToggleRow(if (lang == "hi") "नीचे बार में बाज़ार टैब दिखाएं" else "Show Markets Tab in Bottom Bar", s.showMarketsTab) { v -> onUpdateSettings { it.copy(showMarketsTab = v) } }
                Text(
                    if (lang == "hi") "बंद करने पर भी बाज़ार 'अधिक' मेनू में उपलब्ध रहेगा।" else "Even when hidden, Markets stays reachable under More.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                ToggleRow(if (lang == "hi") "ऐप खोलने पर लाइव भाव सिंक करें" else "Sync Live Prices on App Open", s.syncOnOpen) { v -> onUpdateSettings { it.copy(syncOnOpen = v) } }
                Text(
                    if (lang == "hi") "बैकग्राउंड में बार-बार डेटा नहीं कटता — ऑनलाइन होने पर ऐप खोलते ही एक बार सिंक होता है।"
                    else "Zero background polling loops — syncs once on open when online.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val alertCtx = LocalContext.current
                var hasNotifPerm by remember {
                    mutableStateOf(
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            ContextCompat.checkSelfPermission(alertCtx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    )
                }
                val notifPermLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    hasNotifPerm = granted
                }
                fun ensureNotifPermission() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                ToggleRow(
                    if (lang == "hi") "दैनिक शाम का रिमाइंडर (${s.eveningReminderTime})" else "Daily Evening Reminder (${s.eveningReminderTime})",
                    s.eveningReminderEnabled,
                ) { v ->
                    onUpdateSettings { it.copy(eveningReminderEnabled = v) }
                    if (v) ensureNotifPermission()
                }
                Text(
                    if (lang == "hi") "पूरी तरह ऑफ़लाइन शेड्यूल्ड अलर्ट — ऐप बंद होने पर भी याद दिलाएगा।"
                    else "100% offline scheduled reminder — notifies even when the app is closed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (s.eveningReminderEnabled) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("19:00" to "7 PM", "20:00" to "8 PM", "21:00" to "9 PM", "22:00" to "10 PM")) { (isoTime, label) ->
                            FilterChip(
                                selected = s.eveningReminderTime == isoTime,
                                onClick = { onUpdateSettings { it.copy(eveningReminderTime = isoTime) } },
                                label = { Text(label, maxLines = 1) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("evening_time_chip_$isoTime"),
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                var alertCfg by remember { mutableStateOf(AlertSchedulePrefs.load(alertCtx)) }
                fun updateAlertCfg(transform: (AlertScheduleConfig) -> AlertScheduleConfig) {
                    val next = transform(alertCfg)
                    alertCfg = next
                    AlertSchedulePrefs.save(alertCtx, next)
                    MorningAlertScheduler.syncSchedule(alertCtx)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (lang == "hi") "सुबह बिल और पे-डे अलर्ट (8:30 AM)" else "Morning Bill & Payday Alerts (8:30 AM)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (lang == "hi") "पूरी तरह ऑफ़लाइन — ऐप खोले बिना भी अलर्ट"
                            else "100% offline local alerts before due dates",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = alertCfg.enabled,
                        onCheckedChange = { v ->
                            updateAlertCfg { it.copy(enabled = v) }
                            if (v) ensureNotifPermission()
                        },
                        modifier = Modifier.testTag("morning_alerts_switch"),
                    )
                }
                if ((alertCfg.enabled || s.eveningReminderEnabled) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                    val extrasAlert = LocalSffTokens.current
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extrasAlert.warning.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth().testTag("notif_permission_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                if (lang == "hi") "अलर्ट पाने के लिए नोटिफिकेशन अनुमति दें।"
                                else "Allow notifications so alerts can appear.",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { ensureNotifPermission() },
                                modifier = Modifier.testTag("allow_notifications_btn"),
                            ) {
                                Text(if (lang == "hi") "अनुमति दें" else "Allow")
                            }
                        }
                    }
                }
                if (alertCfg.enabled) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(0, 1, 2, 3)) { d ->
                            val lbl = when (d) {
                                0 -> if (lang == "hi") "उसी दिन" else "Same day"
                                else -> if (lang == "hi") "$d दिन पहले" else "${d}d before"
                            }
                            FilterChip(
                                selected = alertCfg.daysBefore == d,
                                onClick = { updateAlertCfg { it.copy(daysBefore = d) } },
                                label = { Text(lbl, maxLines = 1) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("alert_days_chip_$d"),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = alertCfg.notifyBills,
                            onClick = { updateAlertCfg { it.copy(notifyBills = !it.notifyBills) } },
                            label = { Text(if (lang == "hi") "बिल" else "Bills") },
                            shape = CircleShape,
                            modifier = Modifier.testTag("alert_toggle_bills"),
                        )
                        FilterChip(
                            selected = alertCfg.notifyEmis,
                            onClick = { updateAlertCfg { it.copy(notifyEmis = !it.notifyEmis) } },
                            label = { Text("EMIs") },
                            shape = CircleShape,
                            modifier = Modifier.testTag("alert_toggle_emis"),
                        )
                        FilterChip(
                            selected = alertCfg.notifyPayday,
                            onClick = { updateAlertCfg { it.copy(notifyPayday = !it.notifyPayday) } },
                            label = { Text(if (lang == "hi") "पे-डे" else "Payday") },
                            shape = CircleShape,
                            modifier = Modifier.testTag("alert_toggle_payday"),
                        )
                    }
                }
            }
        }

        item {
            val extras = LocalSffTokens.current
            val age = remember(s.lastBackupAtMillis, lang) { SafAutoBackup.formatBackupAge(s.lastBackupAtMillis, lang = lang) }
            val badgeColor = when (age.tier) {
                "fresh" -> extras.positive
                "warn" -> extras.warning
                else -> extras.alert
            }
            SffCard(modifier = Modifier.testTag("backup_health_card")) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(AppStrings.tr("backup_storage", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Surface(shape = CircleShape, color = badgeColor.copy(alpha = 0.14f), contentColor = badgeColor) {
                        Text(
                            age.label,
                            color = badgeColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (lang == "hi") "लोकल Room डेटाबेस: $dbSizeKb KB • Android ऑटो-बैकअप चालू • सभी 15 टेबल, सेटिंग्स, UPI आईडी और नियम सेव (रसीद फ़ोटो छोड़कर)"
                    else "Local Room SQLite database: $dbSizeKb KB • Android Auto Backup enabled • All 15 tables + settings backed up (no receipts)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (lang == "hi") "ऐप संस्करण: v${BuildConfig.VERSION_NAME} (बिल्ड ${BuildConfig.VERSION_CODE}) • बिना डेटा खोए अपडेट के लिए समान साइनिंग की / Play Store ट्रैक उपयोग करें; पुनः इंस्टॉल से पहले AES-256 बैकअप लें।"
                    else "App Version: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) • Use the same signing key / Play Store track for seamless updates; export an AES-256 backup before reinstalling.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable { onOpenAbout() }
                        .padding(vertical = 2.dp)
                        .testTag("app_version_update_info"),
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showEncrypt = true }, modifier = Modifier.weight(1f).testTag("encrypted_backup_btn")) {
                        Text(if (lang == "hi") "AES-256 बैकअप" else "AES-256 Backup")
                    }
                    OutlinedButton(onClick = { restorePicker.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) {
                        Text(if (lang == "hi") "रीस्टोर करें" else "Restore")
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (lang == "hi") "साप्ताहिक ऑटो-बैकअप फ़ोल्डर (फ़ोन / ड्राइव फ़ोल्डर)" else "Weekly Auto-Backup Folder (Local / Drive)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (s.backupFolderUri.isBlank()) {
                        if (lang == "hi") "एक बार फ़ोल्डर चुनें — हर हफ़्ते बैकअप और वार्षिक FY संग्रह अपने आप सेव होगा।"
                        else "Pick a folder once — saves rolling backup + yearly FY archive automatically every week."
                    } else {
                        if (lang == "hi") "फ़ोल्डर जुड़ा है • SFF_AutoBackup_Latest.json और वार्षिक FY संग्रह ऑटो-सेव होते हैं।"
                        else "Folder connected • Auto-writes SFF_AutoBackup_Latest.json + yearly FY archive."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { folderPicker.launch(null) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).testTag("pick_backup_folder_btn"),
                    ) {
                        Text(
                            if (s.backupFolderUri.isBlank()) (if (lang == "hi") "फ़ोल्डर चुनें" else "Pick Folder")
                            else (if (lang == "hi") "फ़ोल्डर बदलें" else "Change Folder")
                        )
                    }
                    if (s.backupFolderUri.isNotBlank()) {
                        FilledTonalButton(
                            onClick = onRunAutoBackupNow,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).testTag("run_auto_backup_now_btn"),
                        ) {
                            Text(if (lang == "hi") "अभी बैकअप" else "Backup Now")
                        }
                    }
                }
                if (s.backupFolderUri.isNotBlank()) {
                    ToggleRow(if (lang == "hi") "साप्ताहिक ऑटो-बैकअप चालू" else "Auto-Backup Weekly on Open", s.autoBackupEnabled) { v ->
                        onUpdateSettings { it.copy(autoBackupEnabled = v) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onResetSampleData, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                    Text(AppStrings.tr("load_sample_btn", lang))
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { showFreshStartConfirm = true },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("fresh_start_wipe_btn"),
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(AppStrings.tr("fresh_start_btn", lang), fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            val receiptContext = LocalContext.current
            var receiptStats by remember { mutableStateOf(ReceiptOcrHelper.getStorageStats(receiptContext)) }
            var cleanupConfirmMode by remember { mutableStateOf<String?>(null) } // "90d" | "all"
            var cleanupStatus by remember { mutableStateOf<String?>(null) }
            val sizeLabel = remember(receiptStats.totalBytes) {
                val kb = receiptStats.totalBytes / 1024.0
                if (kb >= 1024.0) "${"%.1f".format(kb / 1024.0)} MB" else "${kb.roundToInt()} KB"
            }

            SffCard(modifier = Modifier.testTag("receipt_cleanup_card")) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (lang == "hi") "रसीद फ़ोटो सफ़ाई" else "Receipt Photo Cleanup",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(
                            "${receiptStats.count} • $sizeLabel",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (lang == "hi") "सिर्फ़ सेव की गई रसीद फ़ोटो हटती हैं — लेजर एंट्री पूरी तरह सुरक्षित रहती हैं।"
                    else "Frees space used by cached/scanned receipt images. Ledger entries are never deleted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                cleanupStatus?.let { note ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        note,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = receiptStats.count > 0,
                        onClick = { cleanupConfirmMode = "90d" },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).testTag("cleanup_receipts_90d_btn"),
                    ) {
                        Text(if (lang == "hi") "90 दिन से पुरानी" else "Older than 90d", maxLines = 1)
                    }
                    OutlinedButton(
                        enabled = receiptStats.count > 0,
                        onClick = { cleanupConfirmMode = "all" },
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f).testTag("cleanup_receipts_all_btn"),
                    ) {
                        Text(if (lang == "hi") "सभी फ़ोटो हटाएँ" else "Clear All", maxLines = 1)
                    }
                }
            }

            cleanupConfirmMode?.let { mode ->
                val isAll = mode == "all"
                AlertDialog(
                    onDismissRequest = { cleanupConfirmMode = null },
                    title = {
                        Text(
                            if (isAll) (if (lang == "hi") "सभी रसीद फ़ोटो हटाएँ?" else "Clear all receipt photos?")
                            else (if (lang == "hi") "90 दिन से पुरानी रसीद हटाएँ?" else "Delete receipts older than 90 days?")
                        )
                    },
                    text = {
                        Text(
                            if (lang == "hi") "लेजर में दर्ज लेनदेन और राशियाँ सुरक्षित रहेंगी; केवल फ़ोन में सेव इमेज फ़ाइलें हटेंगी।"
                            else "All ledger transactions and amounts will remain untouched. Only stored receipt image files will be removed."
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val (deleted, freed) = ReceiptOcrHelper.cleanupReceipts(
                                    context = receiptContext,
                                    olderThanDays = if (isAll) null else 90,
                                )
                                receiptStats = ReceiptOcrHelper.getStorageStats(receiptContext)
                                val freedKb = (freed / 1024.0)
                                val freedLabel = if (freedKb >= 1024.0) "${"%.1f".format(freedKb / 1024.0)} MB" else "${freedKb.roundToInt()} KB"
                                cleanupStatus = if (deleted == 0) {
                                    if (lang == "hi") "हटाने के लिए कोई रसीद नहीं मिली।" else "No matching receipt files to remove."
                                } else {
                                    if (lang == "hi") "$deleted रसीद फ़ोटो हटाई गईं ($freedLabel खाली हुआ)।"
                                    else "Removed $deleted receipt photo(s) • Freed $freedLabel."
                                }
                                cleanupConfirmMode = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAll) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("confirm_receipt_cleanup_btn"),
                        ) {
                            Text(if (lang == "hi") "पुष्टि करें" else "Delete Photos")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { cleanupConfirmMode = null }) {
                            Text(if (lang == "hi") "रद्द करें" else "Cancel")
                        }
                    },
                )
            }
        }

        item {
            var showDiagnostics by remember { mutableStateOf(false) }
            SffCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { showDiagnostics = !showDiagnostics }
                        .testTag("toggle_diagnostics_btn"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (lang == "hi") "एडवांस्ड / ऑडिट लॉग" else "Advanced & Diagnostics Log",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (showDiagnostics) "Tap to collapse" else "Tap to view latest local activity entries",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        if (showDiagnostics) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle audit log",
                    )
                }
                if (showDiagnostics) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(6.dp))
                    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
                    state.auditLogs.take(10).forEach { log ->
                        Text("${fmt.format(Date(log.timestamp))} • ${log.action}: ${log.detail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            SffCard(
                modifier = Modifier
                    .clickable { onOpenAbout() }
                    .testTag("open_about_app_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = "About app",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (lang == "hi") "सुपर फाइनेंस के बारे में" else "About Super Finance",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (lang == "hi") "संस्करण v${BuildConfig.VERSION_NAME} (बिल्ड ${BuildConfig.VERSION_CODE}) • नया क्या है व अपडेट जाँचें"
                            else "Version v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • What's New & verify update",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open About",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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

    if (showFreshStartConfirm) {
        AlertDialog(
            onDismissRequest = { showFreshStartConfirm = false },
            icon = { Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete All Data & Fresh Start?") },
            text = {
                Text(
                    "This permanently deletes all transactions, savings goals, loans, investments, budgets, bills, and history on this device so you can start completely fresh. Your chosen theme, language, and PIN lock will be kept.\n\nConsider creating an AES-256 backup first.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFreshStartWipe()
                        showFreshStartConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_fresh_start_btn"),
                ) {
                    Text("Delete Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFreshStartConfirm = false }) { Text("Cancel") }
            },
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
