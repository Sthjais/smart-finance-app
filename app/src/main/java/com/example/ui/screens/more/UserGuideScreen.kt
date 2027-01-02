package com.example.ui.screens.more

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.SffCard
import com.example.ui.theme.LocalSffTokens

private data class GuideSection(
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val steps: List<String>,
)

@Composable
fun UserGuideScreen() {
    val extras = LocalSffTokens.current
    val sections = remember {
        listOf(
            GuideSection(
                title = "Fresh-Install Onboarding & Reset",
                summary = "100% offline — no login needed, your money stays on your phone.",
                icon = Icons.Outlined.RocketLaunch,
                steps = listOf(
                    "On first launch, choose Start Fresh (blank ledger with your name, income, opening balance, language & theme), Try Sample Data, or Restore a JSON/encrypted backup.",
                    "Anytime you want to wipe everything and restart cleanly, open More → Settings & Privacy → tap \"Fresh Start — Delete All Data\".",
                ),
            ),
            GuideSection(
                title = "Voice Entry, Clipboard Paste & Scan",
                summary = "Log UPI/bank alerts in 1 tap with zero SMS permission.",
                icon = Icons.Outlined.Mic,
                steps = listOf(
                    "Clipboard Quick Paste: Copy any bank or UPI debit/credit SMS, then open Home — a \"Log copied transaction?\" banner lets you prefill and save in 1 tap.",
                    "Voice Entry: Tap \"Voice\" on Home and speak naturally in English, Hinglish (\"Chai 20 rupey UPI\"), or Hindi (\"दूध 60 रुपए कैश\").",
                    "Receipt Scan & CSV Import: Scan paper bills on-device with OCR or import bank CSV / multi-line SMS alerts with automatic duplicate detection.",
                ),
            ),
            GuideSection(
                title = "Home Dashboard, Money Score & Forecast",
                summary = "See monthly spend, safe-to-spend, pending bills & score breakdown.",
                icon = Icons.Outlined.Dashboard,
                steps = listOf(
                    "The Hero Card shows Total Monthly Spend, % of income used, Safe-to-Spend per day, and your Projected Month-End Balance after pending bills and EMIs.",
                    "Tap the /100 Money Score ring (Great / Good / Fair / Low) to inspect the exact 4-part score breakdown and improvement tips.",
                    "When you have surplus income at month-end, the Leftover Cash card lets you keep it safely in the bank, earmark it to a goal, sweep to emergency buffer, or jump to loan prepayment.",
                    "A compact live Markets ticker pill on Home gives 1-tap access to Gold, Nifty & USD/INR rates while keeping the bottom bar clean with 5 tabs.",
                ),
            ),
            GuideSection(
                title = "Global Search",
                summary = "Find any expense, bill, loan, goal, or split instantly.",
                icon = Icons.Outlined.Search,
                steps = listOf(
                    "Tap the Search icon in the top bar from any tab to search across Transactions, Bills, Loans, Savings Goals & Split Expenses at once.",
                    "Tap any result to jump straight to editing that entry or opening its screen.",
                ),
            ),
            GuideSection(
                title = "Budget Alerts (80% / 100%) & 24 Strategies",
                summary = "Prevent overspending before month-end.",
                icon = Icons.Outlined.PieChart,
                steps = listOf(
                    "Open the Budget tab → tap \"Set Cap\" to assign a monthly ₹ limit to Groceries, Dining, Shopping, or custom categories.",
                    "Crossing 80% triggers a gentle amber warning banner (and optional local notification, once per month per category); crossing 100% triggers a red alert.",
                    "Pick any of the 24 proven saving & allocation strategies (like 50/30/20 or Zero-Based Budget) to guide monthly targets.",
                ),
            ),
            GuideSection(
                title = "Savings Goals, Loans & 1-Tap Prepayment",
                summary = "Grow wealth and cut years off loans with instant savings math.",
                icon = Icons.Outlined.Savings,
                steps = listOf(
                    "Use the Savings tab for family or festival sinking-fund goals and log contributions anytime.",
                    "Open More → Debt & Loan Manager to compare Smallest Loan First vs Highest Interest First, simulate 1 Extra EMI/year, edit existing loans, or tap \"Prepay\" on any active loan to preview months & interest saved and auto-log the payment.",
                ),
            ),
            GuideSection(
                title = "Bill Calendar & Subscription Price-Hike Alerts",
                summary = "Spot recurring renewals and price increases automatically.",
                icon = Icons.Outlined.CalendarMonth,
                steps = listOf(
                    "Super Finance scans your history offline to detect recurring subscriptions and flags price hikes (≥5% or ≥₹20 increase) right on Home and in Bill Calendar.",
                    "Tap \"Track Bill\" next to any detected subscription to add it to your monthly Bill Calendar with 1 tap.",
                    "Tapping \"Mark Paid\" automatically creates a Ledger entry, reduces matching loan balance/EMIs, and rolls recurring bills to next month.",
                ),
            ),
            GuideSection(
                title = "Net Worth, FY Comparison & Auto-Backups",
                summary = "Year-by-year charts, SAF auto-backup & encrypted exports.",
                icon = Icons.Outlined.Description,
                steps = listOf(
                    "Open More → Reports & Export Centre for the Household Net Worth Hero Card, 6-month growth curve, and side-by-side Year-by-Year FY grouped bar comparison.",
                    "Export a 12-sheet Excel workbook (.xlsx), printable PDF, CSV Ledger, or AES-256-GCM encrypted backup file anytime.",
                    "In Settings, pick an Auto-Backup Folder (e.g., inside Downloads or Drive-synced folder) for automatic weekly v3 backups (including portable settings) plus yearly FY archives — no receipt photos are backed up.",
                    "The Backup Health badge warns you whenever your last backup is more than 7 or 30 days old.",
                ),
            ),
            GuideSection(
                title = "5 Curated Themes, Fonts, Hindi & Security",
                summary = "Tailor the look, readability, language, and offline privacy.",
                icon = Icons.Outlined.Palette,
                steps = listOf(
                    "Choose from 5 curated themes in Settings (Crisp Neobank, Sleek Dark Fintech, Friendly Pastel, Royal Indigo & Gold, Emerald Forest) — each with Light & Dark variants and matching chart colors.",
                    "Adjust the in-app Font Size slider, toggle English / हिन्दी instantly, and show/hide the Markets tab in the bottom bar.",
                    "Protect data with a 4-digit App PIN, Fingerprint/Face unlock, per-member private PINs, and the eye privacy mask in the top bar.",
                ),
            ),
        )
    }

    var expandedIndex by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("user_guide_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SffCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Super Finance Guide",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            "Tap any topic below for quick step-by-step instructions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }
        }

        itemsIndexed(sections) { idx, sec ->
            val open = expandedIndex == idx
            SffCard(
                modifier = Modifier
                    .clickable { expandedIndex = if (open) -1 else idx }
                    .testTag("guide_section_$idx"),
                contentPadding = 16.dp,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(sec.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(sec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(sec.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(
                        if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (open) "Collapse" else "Expand",
                        tint = extras.positive.takeIf { open } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AnimatedVisibility(visible = open) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        sec.steps.forEachIndexed { sIdx, step ->
                            Row(verticalAlignment = Alignment.Top) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    contentColor = MaterialTheme.colorScheme.primary,
                                ) {
                                    Text(
                                        "${sIdx + 1}",
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(step, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(64.dp)) }
    }
}
