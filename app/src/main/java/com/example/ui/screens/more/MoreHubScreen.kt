package com.example.ui.screens.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AppStrings
import com.example.ui.MoreScreen
import com.example.ui.components.SffCard

private data class HubItem(val screen: MoreScreen, val titleKey: String, val subtitle: String, val icon: ImageVector)

@Composable
fun MoreHubScreen(language: String, onOpen: (MoreScreen) -> Unit) {
    val items = listOf(
        HubItem(MoreScreen.FAMILY, "family_mgmt", "Members, PIN locks & multi-device sync merge", Icons.Default.Groups),
        HubItem(MoreScreen.DEBT, "debt_loans", "EMIs, Snowball vs Avalanche & amortization", Icons.Default.CreditCard),
        HubItem(MoreScreen.INVESTMENTS, "investments", "FD, PPF, NPS, MF (AMFI search), Stocks, Gold", Icons.Default.TrendingUp),
        HubItem(MoreScreen.CALENDAR, "bill_calendar", "Bills, renewals, Mar 31 80C & Jul 31 ITR", Icons.Default.CalendarMonth),
        HubItem(MoreScreen.TAX_TRACKER, "tax_tracker", "80C / 80D / NPS caps & Old vs New Regime", Icons.Default.ReceiptLong),
        HubItem(MoreScreen.CALCULATORS, "calculators", "Tax, HRA, SIP, FD, RD, PPF, CAGR, EMI, GST & more", Icons.Default.Calculate),
        HubItem(MoreScreen.FREEDOM, "freedom_fire", "FIRE number & 5 / 10 / 15 / 20-year milestones", Icons.Default.Flag),
        HubItem(MoreScreen.INSIGHTS, "insights", "Offline rule-based household money alerts", Icons.Default.Lightbulb),
        HubItem(MoreScreen.REPORTS_EXPORT, "reports_export", "12-sheet Excel (.xlsx), PDF & CSV exports", Icons.Default.Description),
        HubItem(MoreScreen.SETTINGS, "settings_privacy", "Theme, Hindi, PIN lock, AES-256 backup & logs", Icons.Default.Settings),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(AppStrings.tr("more_hub", language), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        items(items) { item ->
            SffCard(
                modifier = Modifier
                    .clickable { onOpen(item.screen) }
                    .testTag("more_item_${item.screen.route}"),
                contentPadding = 14.dp,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(item.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(AppStrings.tr(item.titleKey, language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }
}
