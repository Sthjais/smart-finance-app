package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.BackupRestorePreview
import com.example.ui.theme.LocalSffTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupRestorePreviewDialog(
    preview: BackupRestorePreview,
    language: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isHi = language == "hi"
    val extras = LocalSffTokens.current

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("restore_preview_dialog"),
        title = {
            Text(
                if (preview.isFullReplace) {
                    if (isHi) "बैकअप रीस्टोर पूर्वावलोकन" else "Restore Backup Preview"
                } else {
                    if (isHi) "सिंक मर्ज पूर्वावलोकन" else "Merge Backup Preview"
                },
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (preview.isFullReplace) {
                        if (isHi) "यह बैकअप वर्तमान डेटा को नीचे दिए गए रिकॉर्ड से बदल देगा।"
                        else "This encrypted backup will restore the following records on this device."
                    } else {
                        if (isHi) "पुराने डेटा सुरक्षित रहेंगे — केवल नई एंट्री जोड़ी जाएंगी।"
                        else "Your existing data stays intact — only new items will be merged in."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = extras.positive.copy(alpha = 0.14f),
                        contentColor = extras.positive,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = extras.positive)
                            Text(
                                if (isHi) "+${preview.addedTransactions} नई" else "+${preview.addedTransactions} New",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (!preview.isFullReplace) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    if (isHi) "${preview.skippedDuplicates} छोड़ी" else "${preview.skippedDuplicates} Skipped",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                val detailParts = buildList {
                    if (preview.addedGoals > 0) add(if (isHi) "${preview.addedGoals} लक्ष्य" else "${preview.addedGoals} goals")
                    if (preview.addedBills > 0) add(if (isHi) "${preview.addedBills} बिल" else "${preview.addedBills} bills")
                    if (preview.addedLoans > 0) add(if (isHi) "${preview.addedLoans} लोन" else "${preview.addedLoans} loans")
                    if (preview.addedInvestments > 0) add(if (isHi) "${preview.addedInvestments} निवेश" else "${preview.addedInvestments} investments")
                    if (preview.addedBudgets > 0) add(if (isHi) "${preview.addedBudgets} बजट" else "${preview.addedBudgets} budgets")
                    if (preview.addedSplitItems > 0) add(if (isHi) "${preview.addedSplitItems} स्प्लिट" else "${preview.addedSplitItems} split")
                }
                if (detailParts.isNotEmpty()) {
                    Text(
                        detailParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                }

                if (preview.hasAutoTagRules || preview.hasSmartDefaults || preview.hasRolloverPrefs || preview.hasSplitUpiPrefs || preview.hasAlertSchedule) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (preview.hasRolloverPrefs) {
                            RestorePrefChip(
                                if (isHi) "रोलओवर (${preview.rolloverCategoryCount})" else "Rollover (${preview.rolloverCategoryCount})",
                            )
                        }
                        if (preview.hasAutoTagRules) {
                            RestorePrefChip(
                                if (isHi) "ऑटो-टैग (${preview.autoTagRuleCount})" else "Auto-Tag (${preview.autoTagRuleCount})",
                            )
                        }
                        if (preview.hasSmartDefaults) {
                            RestorePrefChip(if (isHi) "स्मार्ट डिफ़ॉल्ट" else "Smart Defaults")
                        }
                        if (preview.hasSplitUpiPrefs) {
                            RestorePrefChip(
                                if (isHi) "UPI आईडी (${preview.splitUpiCount})" else "UPI IDs (${preview.splitUpiCount})",
                            )
                        }
                        if (preview.hasAlertSchedule) {
                            RestorePrefChip(if (isHi) "सुबह अलर्ट" else "Alert Schedule")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                modifier = Modifier.testTag("restore_preview_confirm_btn"),
            ) {
                Text(
                    if (preview.isFullReplace) {
                        if (isHi) "रीस्टोर करें" else "Replace & Restore"
                    } else {
                        if (isHi) "मर्ज करें" else "Merge & Restore"
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("restore_preview_cancel_btn")) {
                Text(if (isHi) "रद्द करें" else "Cancel")
            }
        },
    )
}

@Composable
private fun RestorePrefChip(label: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(13.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}
