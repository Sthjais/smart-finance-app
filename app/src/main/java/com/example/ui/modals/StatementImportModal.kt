package com.example.ui.modals

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CsvProfilePrefs
import com.example.domain.DateDisplayFormat
import com.example.domain.FamilyMember
import com.example.domain.SavedCsvProfile
import com.example.domain.TxRecord
import com.example.service.ParsedImportRow
import com.example.service.StatementParser
import com.example.ui.components.MoneyText
import com.example.ui.components.txTypeColor

/**
 * Offline Bank CSV (with interactive Column Mapper) & UPI/SMS Alert Importer with
 * Verified-Before-Save review and duplicate flags.
 * Uses Android SAF picker and pasted text — NO READ_SMS permission requested.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var rawCsvText by remember { mutableStateOf("") }
    var csvPreview by remember { mutableStateOf<StatementParser.CsvPreviewData?>(null) }
    var csvMapping by remember { mutableStateOf<StatementParser.CsvColumnMapping?>(null) }
    var showColumnMapper by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<ParsedImportRow>>(emptyList()) }
    var sourceLabel by remember { mutableStateOf("SMS") }
    var memberId by remember { mutableStateOf(members.firstOrNull()?.id.orEmpty()) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var savedProfiles by remember(context) { mutableStateOf(CsvProfilePrefs.loadAll(context)) }
    var profileNameInput by remember { mutableStateOf("") }

    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            sourceLabel = "CSV"
            rawCsvText = text
            val preview = StatementParser.inspectCsv(text)
            if (preview != null) {
                csvPreview = preview
                csvMapping = preview.suggestedMapping
                showColumnMapper = true
                rows = emptyList()
                statusNotice = null
            } else {
                csvPreview = null
                csvMapping = null
                showColumnMapper = false
                rows = emptyList()
                statusNotice = "Could not detect CSV rows. Check that the file is a valid comma-separated statement."
            }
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
                        showColumnMapper = false
                        statusNotice = null
                        rows = StatementParser.parseSmsBlock(smsText, existingTransactions)
                        if (rows.isEmpty()) statusNotice = "No valid ₹ amounts detected in the pasted text."
                    },
                    enabled = smsText.isNotBlank(),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("parse_sms_btn"),
                ) {
                    Text("Parse SMS")
                }
                OutlinedButton(
                    onClick = { csvPicker.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "*/*")) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("pick_csv_btn"),
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick CSV")
                }
            }

            if (statusNotice != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        statusNotice.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // CSV Column Mapper Card
            if (csvPreview != null && csvMapping != null) {
                val preview = csvPreview!!
                val mapping = csvMapping!!
                val colOptions = preview.headers.mapIndexed { idx, h -> idx to "${idx + 1}: $h" }
                val optionalColOptions = listOf(-1 to "None") + colOptions

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth().testTag("csv_column_mapper_card"),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    "CSV Column Mapper (${preview.totalDataRows} rows)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            TextButton(onClick = { showColumnMapper = !showColumnMapper }) {
                                Text(if (showColumnMapper) "Hide" else "Edit")
                            }
                        }

                        AnimatedVisibility(visible = showColumnMapper) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Saved Bank CSV Profiles (one-tap reuse)
                                if (savedProfiles.isNotEmpty()) {
                                    Text(
                                        "Saved Bank Profiles (tap to apply):",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        savedProfiles.forEach { profile ->
                                            val pm = profile.mapping
                                            val safeMapping = pm.copy(
                                                headerRowIndex = preview.headerRowIndex,
                                                dateCol = pm.dateCol.coerceIn(0, preview.headers.lastIndex),
                                                descCol = pm.descCol.coerceIn(0, preview.headers.lastIndex),
                                                debitCol = pm.debitCol.coerceIn(0, preview.headers.lastIndex),
                                                creditCol = pm.creditCol.coerceIn(0, preview.headers.lastIndex),
                                                amountCol = pm.amountCol.coerceIn(0, preview.headers.lastIndex),
                                                drCrCol = if (pm.drCrCol >= 0) pm.drCrCol.coerceIn(0, preview.headers.lastIndex) else -1,
                                            )
                                            InputChip(
                                                selected = mapping.dateCol == safeMapping.dateCol &&
                                                    mapping.descCol == safeMapping.descCol &&
                                                    mapping.useSingleAmountColumn == safeMapping.useSingleAmountColumn &&
                                                    mapping.dateFormat == safeMapping.dateFormat,
                                                onClick = { csvMapping = safeMapping },
                                                label = { Text(profile.name) },
                                                trailingIcon = {
                                                    IconButton(
                                                        onClick = { savedProfiles = CsvProfilePrefs.delete(context, profile.name) },
                                                        modifier = Modifier.testTag("csv_delete_profile_${profile.name}"),
                                                    ) {
                                                        Icon(Icons.Default.Close, contentDescription = "Remove ${profile.name}", modifier = Modifier.size(14.dp))
                                                    }
                                                },
                                                shape = CircleShape,
                                                modifier = Modifier.testTag("csv_profile_chip_${profile.name}"),
                                            )
                                        }
                                    }
                                }

                                Text(
                                    "Header detected on line ${preview.headerRowIndex + 1}. Match each column to your bank statement:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                // Mode switch: Separate Debit/Credit vs Single Amount + Dr/Cr
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = !mapping.useSingleAmountColumn,
                                        onClick = { csvMapping = mapping.copy(useSingleAmountColumn = false) },
                                        label = { Text("Debit & Credit Columns") },
                                        shape = CircleShape,
                                        modifier = Modifier.testTag("csv_mode_split"),
                                    )
                                    FilterChip(
                                        selected = mapping.useSingleAmountColumn,
                                        onClick = { csvMapping = mapping.copy(useSingleAmountColumn = true) },
                                        label = { Text("Single Amount + Dr/Cr") },
                                        shape = CircleShape,
                                        modifier = Modifier.testTag("csv_mode_single"),
                                    )
                                }

                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CsvColDropdown(
                                        label = "Date",
                                        selectedIndex = mapping.dateCol,
                                        options = colOptions,
                                        onSelect = { csvMapping = mapping.copy(dateCol = it) },
                                        modifier = Modifier.weight(1f).testTag("csv_map_date"),
                                    )
                                    CsvColDropdown(
                                        label = "Description",
                                        selectedIndex = mapping.descCol,
                                        options = colOptions,
                                        onSelect = { csvMapping = mapping.copy(descCol = it) },
                                        modifier = Modifier.weight(1f).testTag("csv_map_desc"),
                                    )
                                }

                                if (mapping.useSingleAmountColumn) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CsvColDropdown(
                                            label = "Amount",
                                            selectedIndex = mapping.amountCol,
                                            options = colOptions,
                                            onSelect = { csvMapping = mapping.copy(amountCol = it) },
                                            modifier = Modifier.weight(1f).testTag("csv_map_amount"),
                                        )
                                        CsvColDropdown(
                                            label = "Dr / Cr Col",
                                            selectedIndex = mapping.drCrCol,
                                            options = optionalColOptions,
                                            onSelect = { csvMapping = mapping.copy(drCrCol = it) },
                                            modifier = Modifier.weight(1f).testTag("csv_map_drcr"),
                                        )
                                    }
                                } else {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CsvColDropdown(
                                            label = "Debit (Out)",
                                            selectedIndex = mapping.debitCol,
                                            options = colOptions,
                                            onSelect = { csvMapping = mapping.copy(debitCol = it) },
                                            modifier = Modifier.weight(1f).testTag("csv_map_debit"),
                                        )
                                        CsvColDropdown(
                                            label = "Credit (In)",
                                            selectedIndex = mapping.creditCol,
                                            options = colOptions,
                                            onSelect = { csvMapping = mapping.copy(creditCol = it) },
                                            modifier = Modifier.weight(1f).testTag("csv_map_credit"),
                                        )
                                    }
                                }

                                Text("Date Format", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatementParser.CsvDateFormat.entries.forEach { fmt ->
                                        FilterChip(
                                            selected = mapping.dateFormat == fmt,
                                            onClick = { csvMapping = mapping.copy(dateFormat = fmt) },
                                            label = { Text(fmt.label) },
                                            shape = CircleShape,
                                        )
                                    }
                                }

                                // Live sample preview (first 3 rows mapped)
                                val sampleText = buildString {
                                    appendLine(preview.headers.joinToString(","))
                                    preview.sampleRows.take(3).forEach { row ->
                                        appendLine(row.joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" })
                                    }
                                }
                                val sampleParsed = remember(sampleText, mapping) {
                                    StatementParser.parseCsvWithMapping(sampleText, mapping.copy(headerRowIndex = 0), emptyList())
                                }
                                if (sampleParsed.isNotEmpty()) {
                                    Text("Preview (first ${sampleParsed.size} mapped):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                    sampleParsed.forEach { r ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(r.description, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${DateDisplayFormat.toDisplay(r.date)} • ${r.type.replaceFirstChar { it.uppercase() }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                MoneyText(r.amountPaise, hideAmounts, color = txTypeColor(r.type), fontSizeSp = 12.5f)
                                            }
                                        }
                                    }
                                }

                                // Save current mapping as a reusable bank profile
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = profileNameInput,
                                        onValueChange = { profileNameInput = it },
                                        label = { Text("Save as Bank Profile (e.g. HDFC)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("csv_profile_name_input"),
                                    )
                                    FilledTonalButton(
                                        enabled = profileNameInput.trim().isNotBlank(),
                                        onClick = {
                                            savedProfiles = CsvProfilePrefs.save(
                                                context,
                                                SavedCsvProfile(profileNameInput.trim(), mapping),
                                            )
                                            profileNameInput = ""
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("csv_save_profile_btn"),
                                    ) {
                                        Text("Save")
                                    }
                                }

                                Button(
                                    onClick = {
                                        val parsed = StatementParser.parseCsvWithMapping(rawCsvText, mapping, existingTransactions)
                                        rows = parsed
                                        if (parsed.isEmpty()) {
                                            statusNotice = "No valid rows matched this column mapping. Try switching Date Format or Debit/Credit columns."
                                        } else {
                                            statusNotice = null
                                            showColumnMapper = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("csv_apply_mapping_btn"),
                                ) {
                                    Text("Apply Mapping & Review All Rows")
                                }
                            }
                        }
                    }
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
                                    Text(row.description, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CsvColDropdown(
    label: String,
    selectedIndex: Int,
    options: List<Pair<Int, String>>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedIndex }?.second ?: options.firstOrNull()?.second.orEmpty()
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodySmall,
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (idx, text) ->
                DropdownMenuItem(
                    text = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = {
                        onSelect(idx)
                        expanded = false
                    },
                )
            }
        }
    }
}
