package com.example.ui.screens.more

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.HouseholdState
import com.example.domain.Money
import com.example.domain.NetWorthSnapshot
import com.example.domain.NetWorthSummary
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.theme.LocalSffTokens
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

@Composable
fun NetWorthHeroCard(
    state: HouseholdState,
    nw: NetWorthSummary,
    hideAmounts: Boolean,
) {
    val extras = LocalSffTokens.current
    val cash = nw.liquidCashPaise.coerceAtLeast(0L)
    val savings = nw.totalSavingsPaise.coerceAtLeast(0L)
    val invested = nw.totalInvestmentsValuePaise.coerceAtLeast(0L)
    val totalAssets = cash + savings + invested
    val totalDebt = nw.totalDebtPaise.coerceAtLeast(0L)

    val debtRatio = if (totalAssets > 0L) (totalDebt.toFloat() / totalAssets.toFloat()).coerceIn(0f, 1f) else 0f
    val cashFrac = if (totalAssets > 0L) cash.toFloat() / totalAssets.toFloat() else 0f
    val saveFrac = if (totalAssets > 0L) savings.toFloat() / totalAssets.toFloat() else 0f
    val invFrac = if (totalAssets > 0L) invested.toFloat() / totalAssets.toFloat() else 0f

    val snapshots = remember(state.netWorthSnapshots) {
        state.netWorthSnapshots.sortedBy { it.yearMonth }.takeLast(6)
    }
    val deltaPaise = if (snapshots.size >= 2) snapshots.last().netWorthPaise - snapshots.first().netWorthPaise else null

    val heroBrush = Brush.linearGradient(
        colors = listOf(extras.heroStart, extras.heroMid, extras.heroEnd),
    )

    Surface(
        shape = RoundedCornerShape(extras.cardCornerRadius),
        shadowElevation = if (extras.isDark) 0.dp else 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reports_net_worth_hero_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroBrush)
                .padding(20.dp),
        ) {
            // Subtle decorative ambient glows
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = extras.heroText.copy(alpha = 0.06f),
                    radius = size.minDimension * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.12f),
                )
                drawCircle(
                    color = extras.heroText.copy(alpha = 0.05f),
                    radius = size.minDimension * 0.45f,
                    center = Offset(size.width * 0.05f, size.height * 0.95f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = extras.heroSubText,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            "HOUSEHOLD NET WORTH",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                            fontWeight = FontWeight.Bold,
                            color = extras.heroSubText,
                        )
                    }
                    if (deltaPaise != null && deltaPaise != 0L) {
                        val up = deltaPaise >= 0L
                        Surface(
                            shape = CircleShape,
                            color = if (up) Color(0xFF10B981).copy(alpha = 0.28f) else Color(0xFFEF4444).copy(alpha = 0.28f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    if (up) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = if (up) Color(0xFFA7F3D0) else Color(0xFFFECACA),
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    if (hideAmounts) Money.MASKED
                                    else "${if (up) "+" else "-"}${Money.formatINRCompact(abs(deltaPaise), false)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    color = if (up) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                                )
                            }
                        }
                    }
                }

                // Hero amount
                MoneyText(
                    paise = nw.netWorthPaise,
                    hideAmounts = hideAmounts,
                    color = extras.heroText,
                    fontSizeSp = 32f,
                    fontWeight = FontWeight.Bold,
                )

                // Assets vs Debt summary pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HeroStatPill(
                        label = "Total Assets",
                        valuePaise = totalAssets,
                        dotColor = Color(0xFF6EE7B7),
                        hideAmounts = hideAmounts,
                        modifier = Modifier.weight(1f),
                        textColor = extras.heroText,
                        subTextColor = extras.heroSubText,
                    )
                    HeroStatPill(
                        label = "Total Debt",
                        valuePaise = totalDebt,
                        dotColor = Color(0xFFFCA5A5),
                        hideAmounts = hideAmounts,
                        modifier = Modifier.weight(1f),
                        textColor = extras.heroText,
                        subTextColor = extras.heroSubText,
                    )
                }

                // 3-Column mini breakdown: Cash / Savings / Invested
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(extras.heroText.copy(alpha = 0.11f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MiniAssetColumn("Cash", cash, Color(0xFF7DD3FC), hideAmounts, extras.heroText, extras.heroSubText)
                    MiniAssetColumn("Savings", savings, Color(0xFF6EE7B7), hideAmounts, extras.heroText, extras.heroSubText)
                    MiniAssetColumn("Invested", invested, Color(0xFFFCD34D), hideAmounts, extras.heroText, extras.heroSubText)
                }

                // Stacked Asset Allocation Bar
                if (totalAssets > 0L) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Asset Allocation",
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.heroSubText,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "Cash ${(cashFrac * 100).toInt()}% • Save ${(saveFrac * 100).toInt()}% • Inv ${(invFrac * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = extras.heroSubText,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(extras.heroText.copy(alpha = 0.16f)),
                        ) {
                            if (cashFrac > 0.01f) {
                                Box(Modifier.weight(cashFrac).fillMaxHeight().background(Color(0xFF7DD3FC)))
                            }
                            if (saveFrac > 0.01f) {
                                Box(Modifier.weight(saveFrac).fillMaxHeight().background(Color(0xFF6EE7B7)))
                            }
                            if (invFrac > 0.01f) {
                                Box(Modifier.weight(invFrac).fillMaxHeight().background(Color(0xFFFCD34D)))
                            }
                        }
                    }
                }

                // Debt-to-Asset bar
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    val ratioPct = (debtRatio * 100).toInt()
                    val statusText = when {
                        totalDebt == 0L -> "Debt-free"
                        ratioPct <= 30 -> "Healthy"
                        ratioPct <= 60 -> "Moderate"
                        else -> "High leverage"
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "Debt-to-Asset Ratio",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.heroSubText,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (hideAmounts) Money.MASKED else "$ratioPct% • $statusText",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = if (ratioPct <= 30) Color(0xFFA7F3D0) else if (ratioPct <= 60) Color(0xFFFDE68A) else Color(0xFFFECACA),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(extras.heroText.copy(alpha = 0.18f)),
                    ) {
                        if (debtRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(debtRatio.coerceAtLeast(0.03f))
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            ratioPct <= 30 -> Color(0xFF6EE7B7)
                                            ratioPct <= 60 -> Color(0xFFFCD34D)
                                            else -> Color(0xFFFCA5A5)
                                        }
                                    ),
                            )
                        }
                    }
                }

                // Compact household snapshot footer
                HorizontalDivider(color = extras.heroText.copy(alpha = 0.16f))
                Text(
                    "${state.transactions.size} entries  •  ${state.goals.size} goals  •  ${state.loans.size} loans  •  ${state.investments.size} holdings  •  ${state.members.size} members",
                    style = MaterialTheme.typography.labelSmall,
                    color = extras.heroSubText,
                )
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    valuePaise: Long,
    dotColor: Color,
    hideAmounts: Boolean,
    textColor: Color,
    subTextColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(textColor.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
            Text(label, style = MaterialTheme.typography.labelSmall, color = subTextColor)
        }
        MoneyText(
            paise = valuePaise,
            hideAmounts = hideAmounts,
            color = textColor,
            fontSizeSp = 17f,
            fontWeight = FontWeight.Bold,
            compact = true,
        )
    }
}

@Composable
private fun MiniAssetColumn(
    label: String,
    valuePaise: Long,
    dotColor: Color,
    hideAmounts: Boolean,
    textColor: Color,
    subTextColor: Color,
) {
    Column(horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
            Text(label, style = MaterialTheme.typography.labelSmall, color = subTextColor)
        }
        MoneyText(
            paise = valuePaise,
            hideAmounts = hideAmounts,
            color = textColor,
            fontSizeSp = 15f,
            fontWeight = FontWeight.SemiBold,
            compact = true,
        )
    }
}

@Composable
fun NetWorthGrowthCard(
    snapshots: List<NetWorthSnapshot>,
    hideAmounts: Boolean,
) {
    val extras = LocalSffTokens.current
    val ordered = remember(snapshots) { snapshots.sortedBy { it.yearMonth }.takeLast(6) }
    if (ordered.size < 2) {
        SffCard(modifier = Modifier.testTag("reports_net_worth_growth_empty")) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "Net Worth Trend",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Keep tracking across 2+ months to unlock your 6-month Net Worth growth curve.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }

    val firstVal = ordered.first().netWorthPaise
    val lastVal = ordered.last().netWorthPaise
    val delta = lastVal - firstVal
    val pct = if (abs(firstVal) > 0L) (delta.toDouble() / abs(firstVal).toDouble()) * 100.0 else 0.0
    val positive = delta >= 0L
    val lineColor = if (positive) extras.positive else extras.alert
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    SffCard(modifier = Modifier.testTag("reports_net_worth_growth_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    "Net Worth Growth Curve",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Last ${ordered.size} months snapshot",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = CircleShape,
                color = lineColor.copy(alpha = 0.14f),
                contentColor = lineColor,
            ) {
                Text(
                    if (hideAmounts) Money.MASKED
                    else "${if (positive) "+" else "-"}${Money.formatINRCompact(abs(delta), false)} (${if (positive) "+" else ""}${"%.1f".format(pct)}%)",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = lineColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
        ) {
            val minV = ordered.minOf { it.netWorthPaise }.toFloat()
            val maxV = ordered.maxOf { it.netWorthPaise }.toFloat()
            val range = (maxV - minV).takeIf { it > 0f } ?: 1f
            val padTop = 14.dp.toPx()
            val padBottom = 14.dp.toPx()
            val padSide = 10.dp.toPx()
            val usableW = (size.width - padSide * 2).coerceAtLeast(1f)
            val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)

            // Subtle horizontal guide lines
            repeat(3) { idx ->
                val y = padTop + usableH * (idx / 2f)
                drawLine(
                    color = gridColor.copy(alpha = 0.65f),
                    start = Offset(padSide, y),
                    end = Offset(size.width - padSide, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val pts = ordered.mapIndexed { idx, snap ->
                val x = padSide + usableW * (idx.toFloat() / (ordered.size - 1).coerceAtLeast(1))
                val norm = (snap.netWorthPaise.toFloat() - minV) / range
                val y = padTop + usableH * (1f - norm)
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.size - 1) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, size.height - padBottom)
                lineTo(pts.first().x, size.height - padBottom)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                    startY = padTop,
                    endY = size.height - padBottom,
                ),
            )

            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )

            pts.forEachIndexed { i, pt ->
                val radius = if (i == pts.lastIndex) 5.5.dp.toPx() else 3.5.dp.toPx()
                drawCircle(color = lineColor, radius = radius, center = pt)
                if (i == pts.lastIndex) {
                    drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = pt)
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ordered.forEach { snap ->
                val shortLbl = runCatching {
                    YearMonth.parse(snap.yearMonth).month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                }.getOrElse { snap.yearMonth.takeLast(2) }
                Text(
                    shortLbl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
