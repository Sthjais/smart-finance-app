package com.example.ui.modals

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.MoneyText
import com.example.ui.theme.LocalSffTokens

/**
 * Smart Month-End Closing dialog asking what to do with leftover cash.
 * Strictly honors: bank cash ALWAYS remains in the user's bank account —
 * choosing a goal or emergency buffer earmarks it cleanly without losing or double-counting money.
 */
@Composable
fun MonthlyClosingDialog(
    monthLabel: String,
    yearMonth: String,
    leftoverPaise: Long,
    goals: List<SavingsGoal>,
    hasLoans: Boolean,
    hideAmounts: Boolean,
    language: String,
    onDismiss: () -> Unit,
    onKeepInBank: () -> Unit,
    onEarmarkToGoal: (goal: SavingsGoal, amountPaise: Long) -> Unit,
    onSweepToEmergency: (amountPaise: Long) -> Unit,
    onOpenLoanPrepay: () -> Unit,
    onShareWhatsAppEn: () -> Unit = {},
    onShareWhatsAppHi: () -> Unit = {},
    onSharePngCard: () -> Unit = {},
) {
    val extras = LocalSffTokens.current
    var choice by remember { mutableStateOf("bank") } // bank | goal | emergency | debt
    var selectedGoalId by remember(goals) { mutableStateOf(goals.firstOrNull()?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = extras.positive) },
        title = {
            Text(
                if (language == "hi") "$monthLabel की बची नकदी" else "Leftover Cash • $monthLabel",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extras.positive.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            if (language == "hi") "इस महीने बची राशि (बैंक में उपलब्ध)" else "Unallocated Surplus (still in your bank)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        MoneyText(leftoverPaise, hideAmounts, color = extras.positive, fontSizeSp = 22f, fontWeight = FontWeight.Bold)
                        Text(
                            if (language == "hi") "पैसा आपके बैंक खाते में ही सुरक्षित रहेगा — केवल उसका उपयोग तय करें।"
                            else "Your money remains safely in your bank account — pick how you want to earmark it.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                ClosingOptionRow(
                    selected = choice == "bank",
                    title = if (language == "hi") "बैंक में ही रहने दें (रोलओवर)" else "Keep in Bank Balance (Roll Over)",
                    subtitle = if (language == "hi") "कोई अतिरिक्त एंट्री नहीं — अगले महीने की शेष राशि में शामिल रहेगा।" else "No extra entry — stays as part of your unallocated bank balance.",
                    onClick = { choice = "bank" },
                )

                if (goals.isNotEmpty()) {
                    ClosingOptionRow(
                        selected = choice == "goal",
                        title = if (language == "hi") "बचत लक्ष्य के लिए अलग रखें" else "Earmark for a Savings Goal",
                        subtitle = if (language == "hi") "चयनित लक्ष्य की प्रगति में जुड़ जाएगा।" else "Counts toward your chosen goal (e.g. Diwali or Travel fund).",
                        onClick = { choice = "goal" },
                    )
                    if (choice == "goal") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(goals) { g ->
                                FilterChip(
                                    selected = selectedGoalId == g.id,
                                    onClick = { selectedGoalId = g.id },
                                    label = { Text(g.name) },
                                    shape = CircleShape,
                                )
                            }
                        }
                    }
                }

                ClosingOptionRow(
                    selected = choice == "emergency",
                    title = if (language == "hi") "इमरजेंसी फंड में टैग करें" else "Tag as Emergency Buffer",
                    subtitle = if (language == "hi") "पैसा बैंक में सुरक्षित रहेगा, पर सुरक्षित खर्च से अलग।" else "Logs a saving earmark so daily Safe-to-Spend stays disciplined.",
                    onClick = { choice = "emergency" },
                )

                if (hasLoans) {
                    ClosingOptionRow(
                        selected = choice == "debt",
                        title = if (language == "hi") "लोन प्रीपेमेंट करें" else "Use for Extra Loan Prepayment",
                        subtitle = if (language == "hi") "ब्याज और EMI महीने कम करने के लिए लोन स्क्रीन खोलें।" else "Opens Debt Manager to log a lump-sum prepayment.",
                        onClick = { choice = "debt" },
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    if (language == "hi") "मासिक सारांश साझा करें" else "Share Closing Summary",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        AssistChip(
                            onClick = onShareWhatsAppEn,
                            label = { Text("WhatsApp EN") },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("closing_share_wa_en"),
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onShareWhatsAppHi,
                            label = { Text("WhatsApp हिं") },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("closing_share_wa_hi"),
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onSharePngCard,
                            label = { Text("PNG Card") },
                            leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("closing_share_png"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                shape = CircleShape,
                onClick = {
                    when (choice) {
                        "goal" -> {
                            val g = goals.firstOrNull { it.id == selectedGoalId } ?: goals.firstOrNull()
                            if (g != null) onEarmarkToGoal(g, leftoverPaise) else onKeepInBank()
                        }
                        "emergency" -> onSweepToEmergency(leftoverPaise)
                        "debt" -> onOpenLoanPrepay()
                        else -> onKeepInBank()
                    }
                },
                modifier = Modifier.testTag("confirm_monthly_closing_btn"),
            ) {
                Text(
                    when (choice) {
                        "goal" -> if (language == "hi") "लक्ष्य में जोड़ें" else "Earmark to Goal"
                        "emergency" -> if (language == "hi") "बफर में रखें" else "Sweep to Buffer"
                        "debt" -> if (language == "hi") "लोन खोलें" else "Go to Prepay"
                        else -> if (language == "hi") "बैंक में रखें" else "Keep in Bank"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (language == "hi") "बाद में" else "Later")
            }
        },
    )
}

@Composable
private fun ClosingOptionRow(selected: Boolean, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
