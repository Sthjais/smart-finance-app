package com.example.ui.modals

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionModal(
    members: List<FamilyMember>,
    customCategories: List<CustomCategory> = emptyList(),
    initial: TxRecord? = null,
    language: String = "en",
    onAddCustomCategory: (name: String, type: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onSave: (TxRecord) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var type by remember { mutableStateOf(initial?.type ?: TxType.EXPENSE.key) }
    var amountText by remember { mutableStateOf(initial?.let { "%.2f".format(Money.fromPaise(it.amountPaise)) } ?: "") }
    val categoriesForType = remember(type, customCategories) {
        val base = when (type) {
            TxType.INCOME.key -> INCOME_CATEGORIES
            TxType.SAVING.key -> SAVING_CATEGORIES
            TxType.DEBT_PAYMENT.key -> DEBT_CATEGORIES
            TxType.TRANSFER.key -> listOf("Internal Transfer")
            else -> EXPENSE_CATEGORIES
        }
        val extra = customCategories.filter { it.type == type }.map { it.name }
        (base + extra).distinct()
    }
    var category by remember { mutableStateOf(initial?.category ?: categoriesForType.first()) }
    var showNewCatDialog by remember { mutableStateOf(false) }
    LaunchedEffect(type) {
        if (category !in categoriesForType) category = categoriesForType.first()
    }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now().toString()) }
    var memberId by remember { mutableStateOf(initial?.memberId ?: members.firstOrNull()?.id.orEmpty()) }
    var toMemberId by remember { mutableStateOf(initial?.toMemberId ?: members.getOrNull(1)?.id ?: members.firstOrNull()?.id.orEmpty()) }
    var paymentMethod by remember { mutableStateOf(initial?.paymentMethod ?: "UPI") }
    var tagsText by remember { mutableStateOf(initial?.tags ?: "") }
    var taxSection by remember { mutableStateOf(initial?.taxSection ?: "") }
    var gstText by remember { mutableStateOf(initial?.gstPaise?.takeIf { it > 0 }?.let { "%.2f".format(Money.fromPaise(it)) } ?: "") }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            val parsed = VoiceCommandParser.parse(spoken, memberId)
            if (parsed != null) {
                type = parsed.type
                amountText = "%.2f".format(Money.fromPaise(parsed.amountPaise))
                category = parsed.category
                description = parsed.description
                paymentMethod = parsed.paymentMethod
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (initial == null || initial.amountPaise == 0L) AppStrings.tr("add_entry", language) else AppStrings.tr("edit", language),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TxType.entries) { entry ->
                    FilterChip(
                        selected = type == entry.key,
                        onClick = { type = entry.key },
                        label = { Text(AppStrings.txTypeLabel(entry.key, language)) },
                        shape = CircleShape,
                        modifier = Modifier.testTag("tx_type_${entry.key}"),
                    )
                }
            }

            if (type == TxType.TRANSFER.key) {
                Text(
                    AppStrings.tr("internal_transfer_note", language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("tx_amount_input"),
                )
                FilledTonalIconButton(
                    onClick = {
                        runCatching {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (language == "hi") "hi-IN" else "en-IN")
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                                putExtra(
                                    RecognizerIntent.EXTRA_PROMPT,
                                    if (language == "hi") "बोलें: \"चाय 20 रुपये UPI\" या \"दूध 60 कैश\""
                                    else "Say e.g. \"Chai 20 rupey UPI\" or \"Spent 350 on lunch\""
                                )
                            }
                            speechLauncher.launch(intent)
                        }
                    },
                    modifier = Modifier.size(52.dp).testTag("tx_voice_btn"),
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "Speak expense")
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description / Merchant") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_desc_input"),
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = gstText,
                    onValueChange = { gstText = it },
                    label = { Text("GST ₹ (opt)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.75f),
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (language == "hi") "श्रेणी" else "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (type != TxType.TRANSFER.key) {
                    TextButton(
                        onClick = { showNewCatDialog = true },
                        modifier = Modifier.testTag("add_custom_cat_inline_btn"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text(if (language == "hi") "नई श्रेणी" else "Custom")
                    }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categoriesForType) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(AppStrings.categoryLabel(cat, language)) },
                        shape = CircleShape,
                    )
                }
            }

            // Tags input + Quick Tag pills
            Text(AppStrings.tr("tags", language), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                placeholder = { Text(if (language == "hi") "जैसे: GoaTrip, Festival" else "e.g. GoaTrip, Festival, Reimbursable") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_tags_input"),
            )
            val activeTagSet = remember(tagsText) {
                tagsText.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }.toSet()
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(QUICK_DEFAULT_TAGS) { tag ->
                    val on = activeTagSet.any { it.equals(tag, ignoreCase = true) }
                    FilterChip(
                        selected = on,
                        onClick = {
                            val next = activeTagSet.toMutableSet()
                            val existing = next.firstOrNull { it.equals(tag, ignoreCase = true) }
                            if (existing != null) next.remove(existing) else next.add(tag)
                            tagsText = next.joinToString(", ")
                        },
                        label = { Text("#$tag") },
                        shape = CircleShape,
                    )
                }
            }

            Text(if (type == TxType.TRANSFER.key) (if (language == "hi") "किस सदस्य से" else "From Member") else (if (language == "hi") "परिवार का सदस्य" else "Family Member"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(members) { m ->
                    FilterChip(selected = memberId == m.id, onClick = { memberId = m.id }, label = { Text(m.name.substringBefore(" ")) }, shape = CircleShape)
                }
            }

            if (type == TxType.TRANSFER.key && members.size > 1) {
                Text(if (language == "hi") "किस सदस्य को" else "To Member", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(members.filter { it.id != memberId }) { m ->
                        FilterChip(selected = toMemberId == m.id, onClick = { toMemberId = m.id }, label = { Text(m.name.substringBefore(" ")) }, shape = CircleShape)
                    }
                }
            }

            Text(if (language == "hi") "भुगतान माध्यम" else "Payment Method", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PAYMENT_METHODS) { pm ->
                    FilterChip(selected = paymentMethod == pm, onClick = { paymentMethod = pm }, label = { Text(pm) }, shape = CircleShape)
                }
            }

            if (type != TxType.TRANSFER.key) {
                Text(if (language == "hi") "टैक्स सेक्शन (वैकल्पिक)" else "Tax Section (Optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("" to (if (language == "hi") "कोई नहीं" else "None"), "80C" to "80C", "80D" to "80D", "80CCD1B" to "80CCD(1B)", "HRA" to "HRA")) { (k, label) ->
                        FilterChip(selected = taxSection == k, onClick = { taxSection = k }, label = { Text(label) }, shape = CircleShape)
                    }
                }
            }

            val paise = Money.parseRupeesToPaise(amountText)
            Button(
                onClick = {
                    if (paise > 0L) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val normalizedTags = tagsText.split(",")
                            .map { it.trim().removePrefix("#") }
                            .filter { it.isNotBlank() }
                            .distinct()
                            .joinToString(", ")
                        onSave(
                            TxRecord(
                                id = initial?.id ?: UUID.randomUUID().toString(),
                                date = date.trim().ifBlank { LocalDate.now().toString() },
                                type = type,
                                amountPaise = paise,
                                category = category,
                                description = description.trim().ifBlank { category },
                                memberId = memberId.ifBlank { members.firstOrNull()?.id.orEmpty() },
                                toMemberId = if (type == TxType.TRANSFER.key) toMemberId else null,
                                paymentMethod = paymentMethod,
                                tags = normalizedTags,
                                receiptPath = initial?.receiptPath,
                                gstPaise = Money.parseRupeesToPaise(gstText),
                                taxSection = if (type == TxType.TRANSFER.key) "" else taxSection,
                                updatedAt = System.currentTimeMillis(),
                            )
                        )
                    }
                },
                enabled = paise > 0L,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("tx_save_button"),
            ) {
                Text(AppStrings.tr("save", language), fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showNewCatDialog) {
        var catName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCatDialog = false },
            title = { Text(AppStrings.tr("custom_categories", language)) },
            text = {
                OutlinedTextField(
                    value = catName,
                    onValueChange = { catName = it },
                    label = { Text(if (language == "hi") "श्रेणी का नाम (जैसे: पेट केयर)" else "Category Name (e.g. Pet Care)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_custom_cat_input"),
                )
            },
            confirmButton = {
                Button(
                    enabled = catName.trim().isNotBlank(),
                    onClick = {
                        val trimmed = catName.trim()
                        onAddCustomCategory(trimmed, type)
                        category = trimmed
                        showNewCatDialog = false
                    },
                    modifier = Modifier.testTag("save_custom_cat_btn"),
                ) { Text(AppStrings.tr("add", language)) }
            },
            dismissButton = {
                TextButton(onClick = { showNewCatDialog = false }) { Text(AppStrings.tr("cancel", language)) }
            },
        )
    }
}
