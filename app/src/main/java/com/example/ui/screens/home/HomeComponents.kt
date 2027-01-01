package com.example.ui.screens.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AppStrings
import com.example.domain.DateDisplayFormat
import com.example.domain.Money
import com.example.domain.TxRecord
import com.example.ui.components.AnimatedMoneyText
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.theme.*
import kotlin.math.abs

data class MoneyScoreBreakdown(
    val totalScore: Int,
    val savingsPts: Int,
    val savingsRatePct: Int,
    val emiPts: Int,
    val emiRatioPct: Int,
    val spendPts: Int,
    val spendRatioPct: Int,
    val debtAssetPts: Int,
    val debtAssetRatioPct: Int,
    val hasIncome: Boolean,
    val hasAssets: Boolean,
)

/**
 * Deterministic 0–100 Household Money Score breakdown computed locally from real balances.
 */
fun computeMoneyScoreBreakdown(
    incomePaise: Long,
    expensePaise: Long,
    savingsPaise: Long,
    debtPaymentPaise: Long,
    totalAssetsPaise: Long,
    totalDebtPaise: Long,
): MoneyScoreBreakdown {
    if (incomePaise <= 0L && totalAssetsPaise <= 0L) {
        return MoneyScoreBreakdown(
            totalScore = 50,
            savingsPts = 0, savingsRatePct = 0,
            emiPts = 0, emiRatioPct = 0,
            spendPts = 0, spendRatioPct = 0,
            debtAssetPts = 0, debtAssetRatioPct = 0,
            hasIncome = false, hasAssets = false,
        )
    }
    var savingsPts = 0
    var saveRate = 0
    var emiPts = 0
    var dti = 0
    var spendPts = 0
    var burnRate = 0
    if (incomePaise > 0L) {
        saveRate = ((savingsPaise.toDouble() / incomePaise.toDouble()) * 100.0).toInt()
        dti = ((debtPaymentPaise.toDouble() / incomePaise.toDouble()) * 100.0).toInt()
        burnRate = ((expensePaise.toDouble() / incomePaise.toDouble()) * 100.0).toInt()
        savingsPts = when {
            saveRate >= 25 -> 25
            saveRate >= 15 -> 18
            saveRate >= 8 -> 10
            else -> 3
        }
        emiPts = when {
            dti <= 20 -> 15
            dti <= 35 -> 10
            dti <= 45 -> 4
            else -> 0
        }
        spendPts = when {
            burnRate <= 50 -> 10
            burnRate <= 70 -> 6
            else -> 1
        }
    }
    var debtAssetPts = 0
    var debtRatioPct = 0
    if (totalAssetsPaise > 0L) {
        val debtRatio = totalDebtPaise.toDouble() / totalAssetsPaise.toDouble()
        debtRatioPct = (debtRatio * 100.0).toInt()
        debtAssetPts = when {
            debtRatio <= 0.35 -> 10
            debtRatio <= 0.65 -> 6
            else -> 2
        }
    }
    val total = (40 + savingsPts + emiPts + spendPts + debtAssetPts).coerceIn(10, 100)
    return MoneyScoreBreakdown(
        totalScore = total,
        savingsPts = savingsPts, savingsRatePct = saveRate,
        emiPts = emiPts, emiRatioPct = dti,
        spendPts = spendPts, spendRatioPct = burnRate,
        debtAssetPts = debtAssetPts, debtAssetRatioPct = debtRatioPct,
        hasIncome = incomePaise > 0L, hasAssets = totalAssetsPaise > 0L,
    )
}

fun computeHealthScore(
    incomePaise: Long,
    expensePaise: Long,
    savingsPaise: Long,
    debtPaymentPaise: Long,
    totalAssetsPaise: Long,
    totalDebtPaise: Long,
): Int = computeMoneyScoreBreakdown(
    incomePaise, expensePaise, savingsPaise, debtPaymentPaise, totalAssetsPaise, totalDebtPaise,
).totalScore

/**
 * Primary Home Hero Card: Total Monthly Spend & Cash Flow Pulse (replaces Household Net Worth on Home).
 * Uses theme-driven gradient, 32sp bold tabular currency, tappable /100 Money Score ring, and Safe-to-Spend strip.
 */
@Composable
fun MonthlySpendHeroCard(
    monthLabel: String,
    incomePaise: Long,
    expensePaise: Long,
    prevExpensePaise: Long,
    savingsPaise: Long,
    debtPaymentPaise: Long,
    safePerDayPaise: Long,
    daysLeft: Int,
    healthScore: Int,
    totalAssetsPaise: Long = 0L,
    totalDebtPaise: Long = 0L,
    pendingBillsPaise: Long = 0L,
    pendingBillsCount: Int = 0,
    projectedClosingPaise: Long = 0L,
    hideAmounts: Boolean,
    language: String,
    onOpenLedger: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = LocalSffTokens.current
    var showScoreDialog by remember { mutableStateOf(false) }
    val scoreBreakdown = remember(incomePaise, expensePaise, savingsPaise, debtPaymentPaise, totalAssetsPaise, totalDebtPaise) {
        computeMoneyScoreBreakdown(incomePaise, expensePaise, savingsPaise, debtPaymentPaise, totalAssetsPaise, totalDebtPaise)
    }
    val restOfIncome = incomePaise - expensePaise - savingsPaise - debtPaymentPaise
    val spentPct = if (incomePaise > 0L) ((expensePaise.toDouble() / incomePaise.toDouble()) * 100.0).toInt() else 0
    val deltaPct = if (prevExpensePaise > 0L) {
        (((expensePaise - prevExpensePaise).toDouble() / prevExpensePaise.toDouble()) * 100.0).toInt()
    } else null
    val animatedScore by animateFloatAsState(
        targetValue = (healthScore / 100f).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "health_score_anim",
    )
    val heroShape = RoundedCornerShape(extras.cardCornerRadius + 4.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(extras.heroStart, extras.heroMid, extras.heroEnd),
                    start = Offset(0f, 0f),
                    end = Offset(950f, 650f),
                )
            )
            .border(1.dp, Color.White.copy(alpha = if (extras.isDark) 0.08f else 0.14f), heroShape)
            .clickable(onClick = onOpenLedger)
            .padding(22.dp)
            .testTag("home_spend_hero_card"),
    ) {
        // Subtle ambient radial sheen
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(extras.barPrimary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.1f),
                    radius = size.width * 0.52f,
                ),
                center = Offset(size.width * 0.92f, size.height * 0.1f),
                radius = size.width * 0.52f,
            )
        }

        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${AppStrings.tr("total_expense", language)} • $monthLabel",
                        color = extras.heroText.copy(alpha = 0.82f),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    AnimatedMoneyText(
                        paise = expensePaise,
                        hideAmounts = hideAmounts,
                        color = extras.heroText,
                        fontSizeSp = 32f,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                            Text(
                                "$spentPct% of income",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                color = extras.heroText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (deltaPct != null) {
                            val less = deltaPct <= 0
                            Surface(
                                shape = CircleShape,
                                color = (if (less) Color(0xFF10B981) else Color(0xFFEF4444)).copy(alpha = 0.28f),
                            ) {
                                Text(
                                    "${if (less) "↓" else "↑"} ${abs(deltaPct)}% vs last mo",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    color = if (less) Color(0xFFA7F3D0) else Color(0xFFFECACA),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // Tappable /100 Money Score Circular Ring
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showScoreDialog = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("home_money_score_btn"),
                ) {
                    Box(modifier = Modifier.size(66.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = Color.White.copy(alpha = 0.18f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = when {
                                    healthScore >= 75 -> Color(0xFF84CC16)
                                    healthScore >= 50 -> Color(0xFFFDE68A)
                                    else -> Color(0xFFFDA4AF)
                                },
                                startAngle = -90f,
                                sweepAngle = animatedScore * 360f,
                                useCenter = false,
                                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "$healthScore",
                                color = extras.heroText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                style = TabularMoneyStyle,
                            )
                            Text(
                                "/100",
                                color = extras.heroText.copy(alpha = 0.78f),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            if (language == "hi") {
                                when {
                                    healthScore >= 80 -> "बढ़िया"
                                    healthScore >= 60 -> "अच्छा"
                                    healthScore >= 45 -> "सामान्य"
                                    else -> "सुधारें"
                                }
                            } else {
                                when {
                                    healthScore >= 80 -> "Great"
                                    healthScore >= 60 -> "Good"
                                    healthScore >= 45 -> "Fair"
                                    else -> "Low"
                                }
                            },
                            color = extras.heroSubText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Icon(
                            Icons.Default.Info,
                            contentDescription = if (language == "hi") "मनी स्कोर विवरण" else "Money Score details",
                            tint = extras.heroSubText.copy(alpha = 0.85f),
                            modifier = Modifier.size(11.dp),
                        )
                    }
                    Text(
                        if (language == "hi") "मनी स्कोर" else "Money Score",
                        color = extras.heroText.copy(alpha = 0.72f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroPillStat(AppStrings.tr("income_label", language), incomePaise, Color(0xFFBBF7D0), hideAmounts, Modifier.weight(1f))
                HeroPillStat(AppStrings.tr("left_label", language), restOfIncome, if (restOfIncome >= 0L) Color(0xFF86EFAC) else Color(0xFFFECACA), hideAmounts, Modifier.weight(1f))
                HeroPillStat(AppStrings.tr("saved_label", language), savingsPaise, Color(0xFFBAE6FD), hideAmounts, Modifier.weight(1f))
                HeroPillStat(AppStrings.tr("emi_label", language), debtPaymentPaise, Color(0xFFFDE68A), hideAmounts, Modifier.weight(1f))
            }

            Spacer(Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.14f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = extras.heroSubText, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            AppStrings.tr("safe_to_spend", language),
                            color = extras.heroText,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MoneyText(safePerDayPaise, hideAmounts, color = extras.heroText, fontSizeSp = 15f, fontWeight = FontWeight.Bold)
                        Text("($daysLeft d)", color = extras.heroSubText, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (pendingBillsCount > 0 && pendingBillsPaise > 0L) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .testTag("home_cashflow_forecast_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (language == "hi") "$pendingBillsCount बाकी बिल (${Money.formatINRCompact(pendingBillsPaise, hideAmounts)}) के बाद:"
                        else "After $pendingBillsCount pending bill${if (pendingBillsCount == 1) "" else "s"} (${Money.formatINRCompact(pendingBillsPaise, hideAmounts)}):",
                        color = extras.heroSubText.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (language == "hi") "अनुमानित ${Money.formatINRCompact(projectedClosingPaise, hideAmounts)}"
                        else "Proj. ${Money.formatINRCompact(projectedClosingPaise, hideAmounts)}",
                        color = if (projectedClosingPaise >= 0L) Color(0xFFBBF7D0) else Color(0xFFFECACA),
                        style = TabularMoneyStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }

    if (showScoreDialog) {
        MoneyScoreBreakdownDialog(
            score = healthScore,
            breakdown = scoreBreakdown,
            language = language,
            onDismiss = { showScoreDialog = false },
        )
    }
}

@Composable
private fun MoneyScoreBreakdownDialog(
    score: Int,
    breakdown: MoneyScoreBreakdown,
    language: String,
    onDismiss: () -> Unit,
) {
    val isHi = language == "hi"
    val rating = when {
        score >= 80 -> if (isHi) "बढ़िया (Great)" else "Great"
        score >= 60 -> if (isHi) "अच्छा (Good)" else "Good"
        score >= 45 -> if (isHi) "सामान्य (Fair)" else "Fair"
        else -> if (isHi) "सुधार आवश्यक (Low)" else "Needs Care"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(if (isHi) "मनी स्कोर: $score / 100" else "Money Score: $score / 100", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (isHi) "स्थिति: $rating — यह स्कोर बताता है कि इस महीने आपकी आय, बचत, खर्च और लोन का संतुलन कितना मजबूत है।"
                    else "Rating: $rating — A quick 0–100 score showing how healthy your income, savings, spending & debt balance is this month.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ScoreRowItem(
                    label = if (isHi) "बचत दर (Savings Rate)" else "Savings Rate",
                    detail = if (breakdown.hasIncome) "${breakdown.savingsRatePct}% of income" else "Add income to score",
                    points = breakdown.savingsPts,
                    maxPoints = 25,
                )
                ScoreRowItem(
                    label = if (isHi) "EMI / लोन बोझ" else "EMI / Loan Load",
                    detail = if (breakdown.hasIncome) "${breakdown.emiRatioPct}% of income" else "Add income to score",
                    points = breakdown.emiPts,
                    maxPoints = 15,
                )
                ScoreRowItem(
                    label = if (isHi) "मासिक खर्च (Spending)" else "Monthly Spending",
                    detail = if (breakdown.hasIncome) "${breakdown.spendRatioPct}% of income" else "Add income to score",
                    points = breakdown.spendPts,
                    maxPoints = 10,
                )
                ScoreRowItem(
                    label = if (isHi) "कर्ज़ बनाम संपत्ति" else "Debt vs. Assets",
                    detail = if (breakdown.hasAssets) "${breakdown.debtAssetRatioPct}% debt ratio" else "Add savings/investments",
                    points = breakdown.debtAssetPts,
                    maxPoints = 10,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        if (isHi) "बेस स्कोर 40 अंक है। 25%+ बचत, 20% से कम EMI और 50% से कम खर्च पर पूरा 100/100 स्कोर मिलता है।"
                        else "Starts with 40 base points. Aim for 25%+ savings, ≤20% EMI load, ≤50% spending & low debt-to-assets to hit 100.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isHi) "समझ गया" else "Got It", fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
private fun ScoreRowItem(label: String, detail: String, points: Int, maxPoints: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "+$points / $maxPoints",
                style = TabularMoneyStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        LinearProgressIndicator(
            progress = { (points.toFloat() / maxPoints.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HeroPillStat(label: String, paise: Long, accent: Color, hide: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.11f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Text(label, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            MoneyText(paise, hide, color = accent, fontSizeSp = 13.5f, fontWeight = FontWeight.Bold, compact = true)
        }
    }
}

@Composable
fun QuickActionDock(
    onAddEntry: () -> Unit,
    onVoiceAdd: () -> Unit,
    onScanBill: () -> Unit,
    onImportSms: () -> Unit,
    language: String = "en",
    modifier: Modifier = Modifier,
) {
    val extras = LocalSffTokens.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuickActionTile(Icons.Default.AddCircleOutline, AppStrings.tr("add", language), MaterialTheme.colorScheme.primary, "qa_add", onAddEntry, Modifier.weight(1f))
        QuickActionTile(Icons.Default.Mic, AppStrings.tr("voice", language), extras.positive, "qa_voice", onVoiceAdd, Modifier.weight(1f))
        QuickActionTile(Icons.Default.DocumentScanner, AppStrings.tr("scan", language), extras.warning, "qa_scan", onScanBill, Modifier.weight(1f))
        QuickActionTile(Icons.Default.Sms, "SMS/CSV", MaterialTheme.colorScheme.secondary, "qa_sms", onImportSms, Modifier.weight(1f))
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = LocalSffTokens.current
    val radius = extras.cardCornerRadius
    val tileBg = if (extras.isGlass) {
        (if (extras.isDark) Color(0xFF0F203A) else Color.White).copy(alpha = if (extras.isDark) 0.64f else 0.76f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val tileBorder = if (extras.isGlass) {
        if (extras.isDark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.90f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(radius))
            .border(1.dp, tileBorder, RoundedCornerShape(radius))
            .clickable(onClick = onClick)
            .testTag(tag),
        color = tileBg,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.height(5.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun CircularGauge(
    progress: Float,
    color: Color,
    centerText: String,
    size: Dp = 56.dp,
    strokeWidth: Dp = 6.dp,
) {
    val anim by animateFloatAsState(progress.coerceIn(0f, 1f), spring(), label = "gauge")
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(track, -90f, 360f, false, style = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round))
            drawArc(color, -90f, anim * 360f, false, style = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round))
        }
        Text(
            centerText,
            style = TabularMoneyStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
        )
    }
}

/**
 * Advanced Burn-Rate & Monthly Allocation card: projects end-of-month spending pace.
 */
@Composable
fun MonthlyAllocationPaceCard(
    incomePaise: Long,
    expensePaise: Long,
    savingsPaise: Long,
    debtPaymentPaise: Long,
    dailyAvgPaise: Long,
    projectedMonthEndExpensePaise: Long,
    hideAmounts: Boolean,
    onOpenBudget: () -> Unit,
) {
    val extras = LocalSffTokens.current
    val denom = incomePaise.coerceAtLeast(1L).toFloat()
    val expFrac = (expensePaise / denom).coerceIn(0f, 1f)
    val saveFrac = (savingsPaise / denom).coerceIn(0f, (1f - expFrac).coerceAtLeast(0f))
    val debtFrac = (debtPaymentPaise / denom).coerceIn(0f, (1f - expFrac - saveFrac).coerceAtLeast(0f))
    val restFrac = (1f - expFrac - saveFrac - debtFrac).coerceAtLeast(0f)
    val willOverspend = incomePaise > 0L && projectedMonthEndExpensePaise > incomePaise

    SffCard(modifier = Modifier.clickable(onClick = onOpenBudget).testTag("home_pace_card")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Cash Flow Pace & Allocation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Avg ${Money.formatINRCompact(dailyAvgPaise, hideAmounts)}/day  •  Est. ${Money.formatINRCompact(projectedMonthEndExpensePaise, hideAmounts)} month-end",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (willOverspend) extras.alert else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open budget", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (expFrac > 0f) Box(Modifier.weight(expFrac).fillMaxHeight().background(extras.alert))
            if (saveFrac > 0f) Box(Modifier.weight(saveFrac).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
            if (debtFrac > 0f) Box(Modifier.weight(debtFrac).fillMaxHeight().background(extras.warning))
            if (restFrac > 0f) Box(Modifier.weight(restFrac).fillMaxHeight().background(extras.positive))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MiniLegendDot(extras.alert, "${(expFrac * 100).toInt()}% Spend")
            MiniLegendDot(MaterialTheme.colorScheme.primary, "${(saveFrac * 100).toInt()}% Save")
            MiniLegendDot(extras.warning, "${(debtFrac * 100).toInt()}% EMI")
            MiniLegendDot(extras.positive, "${(restFrac * 100).toInt()}% Left")
        }
    }
}

/**
 * Last 7 days daily spending rhythm bar chart.
 */
@Composable
fun DailySpendingRhythmCard(
    dailySpend: List<Pair<String, Long>>, // day label to expense paise
    hideAmounts: Boolean,
) {
    val extras = LocalSffTokens.current
    val maxVal = dailySpend.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
    val weekTotal = dailySpend.sumOf { it.second }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val barColor = extras.barPrimary

    SffCard(modifier = Modifier.testTag("home_daily_rhythm_card")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("7-Day Spending Rhythm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Daily expense velocity", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            MoneyText(weekTotal, hideAmounts, color = barColor, fontSizeSp = 16f, fontWeight = FontWeight.Bold, compact = true)
        }
        Spacer(Modifier.height(14.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(112.dp)) {
            val slotW = size.width / dailySpend.size.coerceAtLeast(1)
            val barW = (slotW * 0.44f).coerceAtMost(38f)
            dailySpend.forEachIndexed { idx, (_, amt) ->
                val x = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(trackColor, Offset(x, 0f), Size(barW, size.height), CornerRadius(14f, 14f))
                val h = if (amt > 0L) ((amt.toFloat() / maxVal.toFloat()) * size.height).coerceAtLeast(10f) else 0f
                if (h > 0f) {
                    drawRoundRect(barColor, Offset(x, size.height - h), Size(barW, h), CornerRadius(14f, 14f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            dailySpend.forEach { (dayLbl, _) ->
                Text(dayLbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Top 3 Largest Expenses / Merchants of the active month with soft pastel circular category icons.
 */
@Composable
fun TopMerchantsCard(
    topTxs: List<TxRecord>,
    hideAmounts: Boolean,
    onEditTx: (TxRecord) -> Unit,
    onOpenLedger: () -> Unit,
) {
    val extras = LocalSffTokens.current
    SffCard(modifier = Modifier.testTag("home_top_merchants_card")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Top Expenses This Month", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onOpenLedger, shape = CircleShape) { Text("All") }
        }
        if (topTxs.isEmpty()) {
            Text("No expenses logged for this month yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Spacer(Modifier.height(4.dp))
            topTxs.forEachIndexed { idx, tx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditTx(tx) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryIconBadge(tx.category, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            tx.description.ifBlank { tx.category },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${tx.category} • ${DateDisplayFormat.toDisplay(tx.date)} • ${tx.paymentMethod}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    MoneyText(tx.amountPaise, hideAmounts, color = extras.alert, fontSizeSp = 15f, fontWeight = FontWeight.Bold)
                }
                if (idx < topTxs.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
fun SavingBlockCard(
    totalSavedPaise: Long,
    thisMonthSavedPaise: Long,
    goalTargetPaise: Long,
    investmentsPaise: Long,
    hideAmounts: Boolean,
    language: String,
    onClick: () -> Unit,
) {
    val extras = LocalSffTokens.current
    val progress = if (goalTargetPaise > 0L) (totalSavedPaise.toFloat() / goalTargetPaise.toFloat()).coerceIn(0f, 1f) else 0f
    SffCard(modifier = Modifier.clickable(onClick = onClick).testTag("home_saving_block")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircularGauge(progress = progress, color = extras.positive, centerText = "${(progress * 100).toInt()}%")
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(AppStrings.tr("total_saving_money", language), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoneyText(totalSavedPaise, hideAmounts, color = extras.positive, fontSizeSp = 22f, fontWeight = FontWeight.Bold)
                Text(
                    "Target ${Money.formatINRCompact(goalTargetPaise, hideAmounts)}  •  Inv ${Money.formatINRCompact(investmentsPaise, hideAmounts)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(AppStrings.tr("this_month_saved", language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoneyText(thisMonthSavedPaise, hideAmounts, fontSizeSp = 15f, fontWeight = FontWeight.Bold, compact = true)
            }
        }
    }
}

@Composable
fun LoanRepaymentBlockCard(
    activeLoanCount: Int,
    pendingEmiCount: Int,
    totalPrincipalPaise: Long,
    totalPendingPaise: Long,
    totalMonthlyEmiPaise: Long,
    paidThisMonthPaise: Long,
    hideAmounts: Boolean,
    language: String,
    extraEmiHint: String? = null,
    onClick: () -> Unit,
) {
    val extras = LocalSffTokens.current
    val totalRepaid = (totalPrincipalPaise - totalPendingPaise).coerceAtLeast(0L)
    val repaidRatio = if (totalPrincipalPaise > 0L) (totalRepaid.toFloat() / totalPrincipalPaise.toFloat()).coerceIn(0f, 1f) else 0f

    SffCard(modifier = Modifier.clickable(onClick = onClick).testTag("home_loan_block")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (activeLoanCount > 0) {
                CircularGauge(progress = repaidRatio, color = extras.positive, centerText = "${(repaidRatio * 100).toInt()}%")
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(AppStrings.tr("loan_emi_repayment", language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (activeLoanCount == 0) AppStrings.tr("no_active_loans", language)
                    else "$activeLoanCount ${AppStrings.tr("active_loans", language)} • $pendingEmiCount ${AppStrings.tr("pending_emis", language)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open Debt Manager", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (activeLoanCount > 0) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = extras.positive.copy(alpha = 0.10f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(AppStrings.tr("repaid_so_far", language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(totalRepaid, hideAmounts, color = extras.positive, fontSizeSp = 16f, fontWeight = FontWeight.Bold, compact = true)
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = extras.warning.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(AppStrings.tr("pending_balance", language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(totalPendingPaise, hideAmounts, color = extras.warning, fontSizeSp = 16f, fontWeight = FontWeight.Bold, compact = true)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${AppStrings.tr("monthly_emi", language)}: ${Money.formatINR(totalMonthlyEmiPaise, hideAmounts)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${AppStrings.tr("paid_this_month", language)}: ${Money.formatINRCompact(paidThisMonthPaise, hideAmounts)}", style = MaterialTheme.typography.labelSmall, color = extras.positive, fontWeight = FontWeight.Bold)
            }
            if (!extraEmiHint.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(modifier = Modifier.fillMaxWidth(), shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(extraEmiHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun MiniLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun TrendBarChartCard(
    title: String,
    trend: List<Triple<String, Long, Long>>,
    hideAmounts: Boolean,
) {
    val extras = LocalSffTokens.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val incColor = extras.barPrimary
    val expColor = extras.barSecondary

    SffCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniLegendDot(incColor, "Income")
                MiniLegendDot(expColor, "Spend")
            }
        }
        Spacer(Modifier.height(14.dp))
        val maxVal = trend.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1L) ?: 1L
        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
            val chartH = size.height - 8f
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = chartH * (1f - frac)
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2f)
            }
            val slotW = size.width / trend.size.coerceAtLeast(1)
            val barW = (slotW * 0.28f).coerceAtMost(30f)
            trend.forEachIndexed { i, (_, inc, exp) ->
                val cx = i * slotW + slotW / 2f
                val incH = (inc.toFloat() / maxVal.toFloat()) * chartH
                val expH = (exp.toFloat() / maxVal.toFloat()) * chartH
                drawRoundRect(incColor, Offset(cx - barW - 3f, chartH - incH), Size(barW, incH), CornerRadius(10f, 10f))
                drawRoundRect(expColor, Offset(cx + 3f, chartH - expH), Size(barW, expH), CornerRadius(10f, 10f))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            trend.forEach { (lbl, inc, exp) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(lbl, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        Money.formatINRCompact(inc - exp, hideAmounts),
                        style = TabularMoneyStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = if (inc >= exp) extras.positive else extras.alert,
                    )
                }
            }
        }
    }
}

@Composable
fun ExpenseDonutCard(
    title: String,
    catBreakdown: List<Pair<String, Long>>,
    hideAmounts: Boolean,
    onSelectCategory: (String) -> Unit = {},
) {
    val extras = LocalSffTokens.current
    val palette = when (extras.paletteId) {
        ThemePaletteIds.DARK_FINTECH -> listOf(
            Color(0xFF84CC16), Color(0xFF10B981), Color(0xFF38BDF8), Color(0xFFFBBF24), Color(0xFFFB7185), Color(0xFFA78BFA),
        )
        ThemePaletteIds.PASTEL -> listOf(
            Color(0xFF7C3AED), Color(0xFF10B981), Color(0xFFFB923C), Color(0xFF38BDF8), Color(0xFFF43F5E), Color(0xFFFACC15),
        )
        ThemePaletteIds.ROYAL_INDIGO -> listOf(
            Color(0xFF4338CA), Color(0xFFD97706), Color(0xFF059669), Color(0xFF0EA5E9), Color(0xFFE11D48), Color(0xFF7C3AED),
        )
        ThemePaletteIds.EMERALD_FOREST -> listOf(
            Color(0xFF047857), Color(0xFF0D9488), Color(0xFF65A30D), Color(0xFFD97706), Color(0xFFE11D48), Color(0xFF0284C7),
        )
        ThemePaletteIds.GLASS -> listOf(
            Color(0xFF06B6D4), Color(0xFF6366F1), Color(0xFF10B981), Color(0xFFF43F5E), Color(0xFFA855F7), Color(0xFFF59E0B),
        )
        else -> listOf(
            Color(0xFF2563EB), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFF0EA5E9), Color(0xFF7C3AED),
        )
    }
    val totalExp = catBreakdown.sumOf { it.second }.coerceAtLeast(1L)
    SffCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Tap to filter", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(134.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    var start = -90f
                    catBreakdown.forEachIndexed { i, (_, amt) ->
                        val sweep = (amt.toFloat() / totalExp.toFloat()) * 360f
                        drawArc(
                            color = palette[i % palette.size],
                            startAngle = start,
                            sweepAngle = (sweep - 2.5f).coerceAtLeast(2f),
                            useCenter = false,
                            style = Stroke(width = 24f, cap = StrokeCap.Round),
                        )
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MoneyText(totalExp, hideAmounts, fontSizeSp = 15f, fontWeight = FontWeight.Bold, compact = true)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                catBreakdown.forEachIndexed { i, (cat, amt) ->
                    val pct = (amt * 100L / totalExp).toInt()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectCategory(cat) }
                            .padding(horizontal = 6.dp, vertical = 5.dp)
                            .testTag("donut_cat_$cat"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(palette[i % palette.size]))
                            Spacer(Modifier.width(8.dp))
                            Text(cat, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            "$pct% • ${Money.formatINRCompact(amt, hideAmounts)}",
                            style = TabularMoneyStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
