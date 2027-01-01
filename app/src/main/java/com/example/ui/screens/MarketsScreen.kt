package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AppStrings
import com.example.domain.HouseholdState
import com.example.domain.Money
import com.example.service.MarketDataClient
import com.example.ui.components.EmptyHint
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun MarketsScreen(
    state: HouseholdState,
    isSyncing: Boolean,
    onRefreshNow: () -> Unit,
) {
    val lang = state.settings.language
    val hide = state.settings.hideAmounts
    val extras = LocalSffTokens.current
    val ov = state.marketOverview
    val investedHoldings = remember(state.investments) { state.investments.filter { it.investedPaise > 0L || it.units > 0.0 } }
    val syncedStr = remember(ov.fetchedAt) {
        if (ov.fetchedAt <= 0L) AppStrings.tr("offline_cached", lang)
        else SimpleDateFormat("dd-MM-yyyy, hh:mm a", Locale.getDefault()).format(Date(ov.fetchedAt))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(AppStrings.tr("live_spot", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${AppStrings.tr("last_synced", lang)}: $syncedStr", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = onRefreshNow,
                        enabled = !isSyncing,
                        modifier = Modifier.testTag("refresh_markets_btn"),
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.Refresh, null, Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.tr("refresh", lang))
                    }
                }
                if (ov.errorNote.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(ov.errorNote, style = MaterialTheme.typography.labelSmall, color = extras.warning)
                }
            }
        }

        // Precious Metals in INR
        item {
            Text(AppStrings.tr("precious_metals", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            val gold22kPerGram = remember(ov.gold24kPerGramPaise) {
                MarketDataClient.computeGold22kPerGramPaise(ov.gold24kPerGramPaise)
            }
            SffCard {
                MetalRow(
                    if (lang == "hi") "सोना 24K (999)" else "Gold 24K (999)",
                    "1g", ov.gold24kPerGramPaise, "10g", ov.gold24kPerGramPaise * 10L, GoldMetal, hide,
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                MetalRow(
                    if (lang == "hi") "सोना 22K (916)" else "Gold 22K (916)",
                    "1g", gold22kPerGram, "10g", gold22kPerGram * 10L, GoldMetal.copy(alpha = 0.85f), hide,
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                MetalRow(
                    if (lang == "hi") "चांदी 999" else "Silver 999",
                    "1g", ov.silver999PerGramPaise, "1kg", ov.silver999PerGramPaise * 1000L, SilverMetal, hide,
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                MetalRow(
                    if (lang == "hi") "प्लैटिनम" else "Platinum",
                    "1g", ov.platinumPerGramPaise, "10g", ov.platinumPerGramPaise * 10L, PlatinumMetal, hide,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (lang == "hi") "अनुमानित भारतीय खुदरा दर (अंतर्राष्ट्रीय स्पॉट + 6% आयात शुल्क + 3% GST)। जौहरी की मेकिंग चार्ज अलग हो सकती है।"
                    else "Est. India retail bullion (intl. spot + 6% import duty + 3% GST). Jeweller making charges vary.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Indices & FX
        item {
            Text(AppStrings.tr("indices_fx", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IndexCard("NIFTY 50", ov.nifty50, ov.niftyChangePct, Modifier.weight(1f))
                IndexCard("SENSEX", ov.sensex, ov.sensexChangePct, Modifier.weight(1f))
                SffCard(modifier = Modifier.weight(0.85f), contentPadding = 12.dp) {
                    Text("USD / INR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text("₹${"%.2f".format(ov.usdInr)}", style = TabularMoneyStyle, fontWeight = FontWeight.Bold)
                    Text("Spot FX", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // ONLY Invested Holdings
        item {
            Text("${AppStrings.tr("your_holdings", lang)} (${investedHoldings.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (investedHoldings.isEmpty()) {
            item { EmptyHint("Add investments under More → Investment Tracker to monitor them here.") }
        } else {
            items(investedHoldings, key = { it.id }) { inv ->
                val pnl = inv.currentValuePaise - inv.investedPaise
                val pnlPct = if (inv.investedPaise > 0L) (pnl.toDouble() / inv.investedPaise.toDouble()) * 100.0 else 0.0
                SffCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(inv.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                buildString {
                                    append(inv.assetType)
                                    if (inv.symbol.isNotBlank()) append(" • ${inv.symbol}")
                                    if (inv.units > 0.0) append(" • ${"%.2f".format(inv.units)} units")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            MoneyText(inv.currentValuePaise, hide, fontSizeSp = 15f, fontWeight = FontWeight.Bold)
                            Text(
                                "${if (pnl >= 0) "+" else ""}${Money.formatINRCompact(pnl, hide)} (${"%.1f".format(pnlPct)}%)",
                                style = TabularMoneyStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = if (pnl >= 0) extras.positive else extras.alert,
                            )
                        }
                    }
                    if (inv.latestPricePaise > 0L) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Latest Price/NAV: ${Money.formatINR(inv.latestPricePaise, hide, showPaise = true)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }
}

@Composable
private fun MetalRow(name: String, u1: String, p1: Long, u2: String, p2: Long, accent: androidx.compose.ui.graphics.Color, hide: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 16.dp)) {
            Text(u1, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MoneyText(p1, hide, fontSizeSp = 13f)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(u2, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MoneyText(p2, hide, fontSizeSp = 13f, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun IndexCard(label: String, value: Double, pct: Double, modifier: Modifier = Modifier) {
    val extras = LocalSffTokens.current
    SffCard(modifier = modifier, contentPadding = 12.dp) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text("%,.0f".format(value), style = TabularMoneyStyle, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(
            "${if (pct >= 0) "+" else ""}${"%.2f".format(pct)}%",
            style = MaterialTheme.typography.labelSmall,
            color = if (pct >= 0) extras.positive else extras.alert,
        )
    }
}
