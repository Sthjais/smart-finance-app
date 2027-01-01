package com.example.ui.modals

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.DateDisplayFormat
import com.example.domain.FamilyMember
import com.example.domain.Money
import com.example.domain.TxRecord
import com.example.service.ParsedImportRow
import com.example.service.StatementParser
import com.example.ui.components.MoneyText
import com.example.ui.components.txTypeColor

/**
 * Offline Bank CSV & UPI/SMS Alert Importer with Verified-Before-Save review and duplicate flags.
 * Uses Android SAF picker and pasted text — NO READ_SMS permission requested.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatementImportModal(
    members: List<FamilyMember>,
    existingTransactions: List<TxRecord>,
    hideAmounts: Boolean,
    onDismiss: () -> Unit,
    onImport: (rows: List<ParsedImportRow>, memberId: String, source: String) -> Unit,
) {
    val context = LocalContext.current
    var smsText by remember { mutableStateOf("") }
    var rows by remember { mutableStateOf<List<ParsedImportRow>>(emptyList()) }
    var sourceLabel by remember { mutableStateOf("SMS") }
    var memberId by remember { mutableStateOf(members.firstOrNull()?.id.orEmpty()) }

    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            sourceLabel = "CSV"
            rows = StatementParser.parseCsv(text, existingTransactions)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Offline SMS / CSV Import", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }

            OutlinedTextField(
                value = smsText,
                onValueChange = { smsText = it },
                label = { Text("Paste HDFC/ICICI/UPI SMS alerts (blank line between)") },
                placeholder = { Text("Dear Customer, Rs.1,450.00 debited via UPI to DMart Retail on 12-12-2026.") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth().testTag("sms_paste_input"),
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        sourceLabel = "SMS"
                        rows = StatementParser.parseSmsBlock(smsText, existingTransactions)
                    },
                    enabled = smsText.isNotBlank(),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("parse_sms_btn"),
                ) {
                    Text("Parse SMS")
                }
                OutlinedButton(
                    onClick = { csvPicker.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel")) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("pick_csv_btn"),
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick CSV")
                }
            }

            if (rows.isNotEmpty()) {
                Text("Assign to Member", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(members) { m ->
                        FilterChip(selected = memberId == m.id, onClick = { memberId = m.id }, label = { Text(m.name.substringBefore(" ")) })
                    }
                }
                val selectedCount = rows.count { it.selected }
                Text("Review ${rows.size} parsed rows ($selectedCount selected)", style = MaterialTheme.typography.labelMedium)

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(rows, key = { it.id }) { row ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = row.selected,
                                    onCheckedChange = { checked ->
                                        rows = rows.map { if (it.id == row.id) it.copy(selected = checked) else it }
                                    },
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(row.description, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1)
                                    Text(
                                        "${DateDisplayFormat.toDisplay(row.date)} • ${row.category} • ${row.paymentMethod}" + if (row.isDuplicate) " • DUPLICATE" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (row.isDuplicate) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                MoneyText(
                                    paise = row.amountPaise,
                                    hideAmounts = hideAmounts,
                                    color = txTypeColor(row.type),
                                    fontSizeSp = 13f,
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { onImport(rows, memberId, sourceLabel) },
                    enabled = selectedCount > 0,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("import_confirm_btn"),
                ) {
                    Text("Import $selectedCount Selected Entries")
                }
            }
        }
    }
}
