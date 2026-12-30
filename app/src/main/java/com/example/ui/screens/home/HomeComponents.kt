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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AppStrings
import com.example.domain.Money
import com.example.domain.NetWorthSnapshot
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.theme.*
import kotlin.math.abs

/**
 * Deterministic 0–100 Household Financial Health Score computed locally from real balances.
 */
fun computeHealthScore(
    incomePaise: Long,
    expensePaise: Long,
    savingsPaise: Long,
    debtPaymentPaise: Long,
    totalAssetsPaise: Long,
    totalDebtPaise: Long,
): Int {
    if (incomePaise <= 0L && totalAssetsPaise <= 0L) return 50
    var score = 40
    if (incomePaise > 0L) {
        val saveRate = (savingsPaise.toDouble() / incomePaise.toDouble()) * 100.0
        val dti = (debtPaymentPaise.toDouble() / incomePaise.toDouble()) * 100.0
        val burnRate = (expensePaise.toDouble() / incomePaise.toDouble()) * 100.0
        score += when {
            saveRate >= 25 -> 25
            saveRate >= 15 -> 18
            saveRate >= 8 -> 10
            else -> 3
        }
        score += when {
            dti <= 20 -> 15
            dti <= 35 -> 10
            dti <= 45 -> 4
            else -> 0
        }
        score += when {
            burnRate <= 50 -> 10
            burnRate <= 70 -> 6
            else -> 1
        }
    }
    if (totalAssetsPaise > 0L) {
        val debtRatio = totalDebtPaise.toDouble() / totalAssetsPaise.toDouble()
        score += when {
            debtRatio <= 0.35 -> 10
            debtRatio <= 0.65 -> 6
            else -> 2
        }
    }
    return score.coerceIn(10, 100)
}

@Composable
fun NetWorthHeroCard(
    netWorthPaise: Long,
    liquidCashPaise: Long,
    totalSavingsPaise: Long,
    totalInvestmentsPaise: Long,
    totalDebtPaise: Long,
    healthScore: Int,
    hideAmounts: Boolean,
    language: String,
    modifier: Modifier = Modifier,
) {
    val totalAssets = liquidCashPaise + totalSavingsPaise + totalInvestmentsPaise
    val debtToAssetPct = if (totalAssets > 0L) ((totalDebtPaise * 100L) / totalAssets).coerceIn(0L, 100L).toInt() else 0
    val animatedScore by animateFloatAsState(
        targetValue = (healthScore / 100f).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "health_score_anim",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF043C2E), HeroStart, HeroMid, HeroEnd),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 600f),
                )
            )
            .padding(20.dp),
    ) {
        // Decorative atmospheric glow arcs
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF34D399).copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.12f),
                    radius = size.width * 0.55f,
                ),
                center = Offset(size.width * 0.92f, size.height * 0.12f),
                radius = size.width * 0.55f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFBBF24).copy(alpha = 0.11f), Color.Transparent),
                    center = Offset(size.width * 0.08f, size.height * 0.95f),
                    radius = size.width * 0.4f,
                ),
                center = Offset(size.width * 0.08f, size.height * 0.95f),
                radius = size.width * 0.4f,
            )
        }

        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        AppStrings.tr("net_worth", language),
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    MoneyText(
                        paise = netWorthPaise,
                        hideAmounts = hideAmounts,
                        color = Color.White,
                        fontSizeSp = 30f,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Assets ${Money.formatINRCompact(totalAssets, hideAmounts)}  •  Debt ${Money.formatINRCompact(totalDebtPaise, hideAmounts)}",
                        color = Color(0xFFA7F3D0),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }

                // Financial Health Score Circular Ring
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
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
                                    healthScore >= 75 -> Color(0xFF6EE7B7)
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
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                style = TabularMoneyStyle,
                            )
                            Text("HP", color = Color.White.copy(alpha = 0.7f), fontSize = 8.sp)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when {
                            healthScore >= 80 -> "Excellent"
                            healthScore >= 65 -> "Strong"
                            healthScore >= 45 -> "Fair"
                            else -> "Needs Focus"
                        },
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HeroPillStat("Cash", liquidCashPaise, Color(0xFFA7F3D0), hideAmounts, Modifier.weight(1f))
                HeroPillStat("Savings", totalSavingsPaise, Color(0xFF99F6E4), hideAmounts, Modifier.weight(1f))
                HeroPillStat("Invested", totalInvestmentsPaise, Color.White, hideAmounts, Modifier.weight(1f))
            }

            if (totalDebtPaise > 0L) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Debt-to-Asset Ratio",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        "$debtToAssetPct%",
                        color = Color(0xFFFDE68A),
                        style = TabularMoneyStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.16f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((debtToAssetPct / 100f).coerceIn(0.02f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFFBBF24)),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroPillStat(label: String, paise: Long, accent: Color, hide: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.11f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            MoneyText(paise, hide, color = accent, fontSizeSp = 13f, fontWeight = FontWeight.Bold, compact = true)
        }
    }
}

@Composable
fun QuickActionDock(
    onAddEntry: () -> Unit,
    onScanBill: () -> Unit,
    onImportSms: () -> Unit,
    onSyncRecurring: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickActionTile(Icons.Default.AddCircleOutline, "Add", MaterialTheme.colorScheme.primary, "qa_add", onAddEntry, Modifier.weight(1f))
        QuickActionTile(Icons.Default.DocumentScanner, "Scan Bill", SavingTeal, "qa_scan", onScanBill, Modifier.weight(1f))
        QuickActionTile(Icons.Default.Sms, "SMS / CSV", TransferBlue, "qa_sms", onImportSms, Modifier.weight(1f))
        QuickActionTile(Icons.Default.Sync, "Sync Dues", DebtAmber, "qa_sync", onSyncRecurring, Modifier.weight(1f))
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
    Surface(
        modifier = modifier
            .height(66.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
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
    size: Dp = 54.dp,
    strokeWidth: Dp = 5.5.dp,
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
            style = TabularMoneyStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
fun MonthPulseCard(
    monthLabel: String,
    incomePaise: Long,
    expensePaise: Long,
    prevExpensePaise: Long,
    savingsPaise: Long,
    debtPaymentPaise: Long,
    safePerDayPaise: Long,
    daysLeft: Int,
    hideAmounts: Boolean,
    language: String,
    onClick: () -> Unit,
) {
    val restOfIncome = incomePaise - expensePaise - savingsPaise - debtPaymentPaise
    val denom = incomePaise.coerceAtLeast(1L).toFloat()
    val expFrac = (expensePaise / denom).coerceIn(0f, 1f)
    val saveFrac = (savingsPaise / denom).coerceIn(0f, (1f - expFrac).coerceAtLeast(0f))
    val debtFrac = (debtPaymentPaise / denom).coerceIn(0f, (1f - expFrac - saveFrac).coerceAtLeast(0f))
    val restFrac = (1f - expFrac - saveFrac - debtFrac).coerceAtLeast(0f)

    val deltaPct = if (prevExpensePaise > 0L) {
        (((expensePaise - prevExpensePaise).toDouble() / prevExpensePaise.toDouble()) * 100.0).toInt()
    } else null

    SffCard(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("home_month_summary_card"),
        contentPadding = 16.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${AppStrings.tr("month_overview", language)} • $monthLabel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${AppStrings.tr("income", language)}: ${Money.formatINR(incomePaise, hideAmounts)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (deltaPct != null) {
                        val less = deltaPct <= 0
                        Text(
                            "${if (less) "↓" else "↑"} ${abs(deltaPct)}% vs last mo",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (less) IncomeGreen else ExpenseRose,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open Ledger",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = ExpenseRose.copy(alpha = 0.08f),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(AppStrings.tr("total_expense", language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(3.dp))
                    MoneyText(expensePaise, hideAmounts, color = ExpenseRose, fontSizeSp = 18f, fontWeight = FontWeight.Bold)
                    Text("${(expFrac * 100).toInt()}% of income", style = MaterialTheme.typography.labelSmall, color = ExpenseRose)
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = (if (restOfIncome >= 0L) IncomeGreen else ExpenseRose).copy(alpha = 0.09f),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(AppStrings.tr("rest_of_income", language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(3.dp))
                    MoneyText(restOfIncome, hideAmounts, color = if (restOfIncome >= 0L) IncomeGreen else ExpenseRose, fontSizeSp = 18f, fontWeight = FontWeight.Bold)
                    Text("After exp, save & EMI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        // Safe-to-Spend inline strip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Speed, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(AppStrings.tr("safe_to_spend", language), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MoneyText(safePerDayPaise, hideAmounts, color = MaterialTheme.colorScheme.primary, fontSizeSp = 14f, fontWeight = FontWeight.Bold)
                    Text("(${daysLeft}d)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (expFrac > 0f) Box(Modifier.weight(expFrac).fillMaxHeight().background(ExpenseRose))
            if (saveFrac > 0f) Box(Modifier.weight(saveFrac).fillMaxHeight().background(SavingTeal))
            if (debtFrac > 0f) Box(Modifier.weight(debtFrac).fillMaxHeight().background(DebtAmber))
            if (restFrac > 0f) Box(Modifier.weight(restFrac).fillMaxHeight().background(IncomeGreen))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MiniLegendDot(ExpenseRose, "${(expFrac * 100).toInt()}% Exp")
            MiniLegendDot(SavingTeal, "${(saveFrac * 100).toInt()}% Save")
            MiniLegendDot(DebtAmber, "${(debtFrac * 100).toInt()}% EMI")
            MiniLegendDot(IncomeGreen, "${(restFrac * 100).toInt()}% Left")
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
    val progress = if (goalTargetPaise > 0L) (totalSavedPaise.toFloat() / goalTargetPaise.toFloat()).coerceIn(0f, 1f) else 0f
    SffCard(
        modifier = Modifier.clickable(onClick = onClick).testTag("home_saving_block"),
        contentPadding = 16.dp,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircularGauge(progress = progress, color = SavingTeal, centerText = "${(progress * 100).toInt()}%")
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(AppStrings.tr("total_saving_money", language), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoneyText(totalSavedPaise, hideAmounts, color = SavingTeal, fontSizeSp = 21f, fontWeight = FontWeight.Bold)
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
                MoneyText(thisMonthSavedPaise, hideAmounts, fontSizeSp = 13f, fontWeight = FontWeight.Bold, compact = true)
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
    val totalRepaid = (totalPrincipalPaise - totalPendingPaise).coerceAtLeast(0L)
    val repaidRatio = if (totalPrincipalPaise > 0L) (totalRepaid.toFloat() / totalPrincipalPaise.toFloat()).coerceIn(0f, 1f) else 0f

    SffCard(
        modifier = Modifier.clickable(onClick = onClick).testTag("home_loan_block"),
        contentPadding = 16.dp,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (activeLoanCount > 0) {
                CircularGauge(progress = repaidRatio, color = IncomeGreen, centerText = "${(repaidRatio * 100).toInt()}%")
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(AppStrings.tr("loan_emi_repayment", language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), color = IncomeGreen.copy(alpha = 0.08f)) {
                    Column(Modifier.padding(10.dp)) {
                        Text(AppStrings.tr("repaid_so_far", language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(totalRepaid, hideAmounts, color = IncomeGreen, fontSizeSp = 15f, fontWeight = FontWeight.Bold, compact = true)
                    }
                }
                Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), color = DebtAmber.copy(alpha = 0.1f)) {
                    Column(Modifier.padding(10.dp)) {
                        Text(AppStrings.tr("pending_balance", language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoneyText(totalPendingPaise, hideAmounts, color = DebtAmber, fontSizeSp = 15f, fontWeight = FontWeight.Bold, compact = true)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${AppStrings.tr("monthly_emi", language)}: ${Money.formatINR(totalMonthlyEmiPaise, hideAmounts)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${AppStrings.tr("paid_this_month", language)}: ${Money.formatINRCompact(paidThisMonthPaise, hideAmounts)}", style = MaterialTheme.typography.labelSmall, color = IncomeGreen, fontWeight = FontWeight.SemiBold)
            }
            if (!extraEmiHint.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            extraEmiHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MiniLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun TrendBarChartCard(
    title: String,
    trend: List<Triple<String, Long, Long>>,
    hideAmounts: Boolean,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    SffCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniLegendDot(IncomeGreen, "Income")
                MiniLegendDot(ExpenseRose, "Expense")
            }
        }
        Spacer(Modifier.height(12.dp))
        val maxVal = trend.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1L) ?: 1L
        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
            val chartH = size.height - 8f
            // Subtle horizontal gridlines
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = chartH * (1f - frac)
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2f)
            }
            val slotW = size.width / trend.size.coerceAtLeast(1)
            val barW = (slotW * 0.28f).coerceAtMost(28f)
            trend.forEachIndexed { i, (_, inc, exp) ->
                val cx = i * slotW + slotW / 2f
                val incH = (inc.toFloat() / maxVal.toFloat()) * chartH
                val expH = (exp.toFloat() / maxVal.toFloat()) * chartH
                drawRoundRect(IncomeGreen, Offset(cx - barW - 3f, chartH - incH), Size(barW, incH), CornerRadius(8f, 8f))
                drawRoundRect(ExpenseRose, Offset(cx + 3f, chartH - expH), Size(barW, expH), CornerRadius(8f, 8f))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            trend.forEach { (lbl, inc, exp) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(lbl, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        Money.formatINRCompact(inc - exp, hideAmounts),
                        style = TabularMoneyStyle.copy(fontSize = 9.sp),
                        color = if (inc >= exp) IncomeGreen else ExpenseRose,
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
) {
    val palette = listOf(Color(0xFF059669), Color(0xFF0D9488), Color(0xFFD97706), Color(0xFFE11D48), Color(0xFF2563EB), Color(0xFF7C3AED))
    val totalExp = catBreakdown.sumOf { it.second }.coerceAtLeast(1L)
    SffCard {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    var start = -90f
                    catBreakdown.forEachIndexed { i, (_, amt) ->
                        val sweep = (amt.toFloat() / totalExp.toFloat()) * 360f
                        drawArc(
                            color = palette[i % palette.size],
                            startAngle = start,
                            sweepAngle = (sweep - 2f).coerceAtLeast(2f),
                            useCenter = false,
                            style = Stroke(width = 22f, cap = StrokeCap.Round),
                        )
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MoneyText(totalExp, hideAmounts, fontSizeSp = 13f, fontWeight = FontWeight.Bold, compact = true)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                catBreakdown.forEachIndexed { i, (cat, amt) ->
                    val pct = (amt * 100L / totalExp).toInt()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(Modifier.size(9.dp).clip(CircleShape).background(palette[i % palette.size]))
                            Spacer(Modifier.width(6.dp))
                            Text(cat, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            "$pct% • ${Money.formatINRCompact(amt, hideAmounts)}",
                            style = TabularMoneyStyle.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NetWorthGrowthChartCard(
    snapshots: List<NetWorthSnapshot>,
    hideAmounts: Boolean,
) {
    val ordered = snapshots.sortedBy { it.yearMonth }.takeLast(6)
    if (ordered.size < 2) return
    val first = ordered.first()
    val latest = ordered.last()
    val delta = latest.netWorthPaise - first.netWorthPaise
    val positive = delta >= 0L
    val lineColor = if (positive) IncomeGreen else ExpenseRose
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    SffCard(modifier = Modifier.testTag("home_net_worth_chart")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Net Worth Growth", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Last ${ordered.size} months snapshot",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = lineColor.copy(alpha = 0.12f),
            ) {
                Text(
                    text = "${if (positive) "+" else ""}${Money.formatINRCompact(delta, hideAmounts)}",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = TabularMoneyStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = lineColor,
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        val minVal = ordered.minOf { it.netWorthPaise }
        val maxVal = ordered.maxOf { it.netWorthPaise }
        val span = (maxVal - minVal).coerceAtLeast(1L).toFloat()

        Canvas(modifier = Modifier.fillMaxWidth().height(136.dp)) {
            val topPad = 14f
            val bottomPad = 14f
            val usableH = size.height - topPad - bottomPad
            listOf(0f, 0.5f, 1f).forEach { f ->
                val y = topPad + usableH * f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2f)
            }
            val pts = ordered.mapIndexed { idx, snap ->
                val x = if (ordered.size == 1) size.width / 2f else (idx.toFloat() / (ordered.size - 1).toFloat()) * size.width
                val norm = (snap.netWorthPaise - minVal).toFloat() / span
                val y = topPad + usableH * (1f - norm)
                Offset(x, y)
            }
            val linePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                    val prev = pts[i - 1]
                    val cur = pts[i]
                    val cx = (prev.x + cur.x) / 2f
                    cubicTo(cx, prev.y, cx, cur.y, cur.x, cur.y)
                }
            }
            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, size.height)
                lineTo(pts.first().x, size.height)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                    startY = 0f,
                    endY = size.height,
                ),
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            pts.forEach { pt ->
                drawCircle(Color.White, radius = 6.5f, center = pt)
                drawCircle(lineColor, radius = 4.5f, center = pt)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ordered.forEach { snap ->
                val shortLbl = snap.yearMonth.takeLast(2).let { mm ->
                    when (mm) {
                        "01" -> "Jan"; "02" -> "Feb"; "03" -> "Mar"; "04" -> "Apr"
                        "05" -> "May"; "06" -> "Jun"; "07" -> "Jul"; "08" -> "Aug"
                        "09" -> "Sep"; "10" -> "Oct"; "11" -> "Nov"; "12" -> "Dec"
                        else -> snap.yearMonth
                    }
                }
                Text(
                    shortLbl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
