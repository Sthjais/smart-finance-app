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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.SffDatePickerField
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionModal(
    members: List<FamilyMember>,
    customCategories: List<CustomCategory> = emptyList(),
    existingTransactions: List<TxRecord> = emptyList(),
    autoTagRules: List<AutoTagRule> = emptyList(),
    initial: TxRecord? = null,
    initialPaymentMethodOverride: String? = null,
    language: String = "en",
    onAddCustomCategory: (name: String, type: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onSave: (TxRecord) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isBrandNew = initial == null
    val isEditingExisting = initial != null && initial.amountPaise > 0L && existingTransactions.any { it.id == initial.id }

    var type by remember { mutableStateOf(initial?.type ?: TxType.EXPENSE.key) }
    var amountText by remember {
        mutableStateOf(
            initial?.takeIf { it.amountPaise > 0L }?.let { AmountCalculator.formatEditableRupees(it.amountPaise) } ?: ""
        )
    }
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

    val smartInitialDefaults = remember {
        if (isBrandNew) SmartDefaultsPrefs.getDefaults(context, category) else (null to null)
    }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now().toString()) }
    var memberId by remember {
        val fallback = members.firstOrNull()?.id.orEmpty()
        val remembered = smartInitialDefaults.second?.takeIf { rid -> members.any { it.id == rid } }
        mutableStateOf(initial?.memberId?.takeIf { it.isNotBlank() } ?: remembered ?: fallback)
    }
    var toMemberId by remember { mutableStateOf(initial?.toMemberId ?: members.getOrNull(1)?.id ?: members.firstOrNull()?.id.orEmpty()) }
    var paymentMethod by remember {
        mutableStateOf(
            initialPaymentMethodOverride?.takeIf { it.isNotBlank() }
                ?: initial?.paymentMethod?.takeIf { it.isNotBlank() }
                ?: smartInitialDefaults.first?.takeIf { it in PAYMENT_METHODS }
                ?: "UPI"
        )
    }
    var tagsText by remember { mutableStateOf(initial?.tags ?: "") }
    var taxSection by remember { mutableStateOf(initial?.taxSection ?: "") }
    var gstText by remember { mutableStateOf(initial?.gstPaise?.takeIf { it > 0 }?.let { AmountCalculator.formatEditableRupees(it) } ?: "") }

    // Track manual edits so Smart Defaults & Auto-Tag Rules never clobber user intent
    var manualCategory by remember { mutableStateOf(isEditingExisting) }
    var manualMethod by remember { mutableStateOf(!initialPaymentMethodOverride.isNullOrBlank() || isEditingExisting) }
    var manualMember by remember { mutableStateOf(isEditingExisting) }
    var matchedRule by remember { mutableStateOf<AutoTagRule?>(null) }
    var showDuplicateConfirm by remember { mutableStateOf(false) }
    var pendingSaveTx by remember { mutableStateOf<TxRecord?>(null) }

    val activeRules = remember(autoTagRules, context) {
        if (autoTagRules.isNotEmpty()) autoTagRules else AutoTagRulePrefs.loadRules(context)
    }

    // Apply Auto-Tag rule live as description changes
    LaunchedEffect(description, type) {
        if (isEditingExisting || type != TxType.EXPENSE.key) {
            matchedRule = null
            return@LaunchedEffect
        }
        val rule = AutoTagRules.matchRule(description, activeRules)
        matchedRule = rule
        if (rule != null) {
            if (!manualCategory && rule.category.isNotBlank()) {
                val matchedCat = categoriesForType.firstOrNull { it.equals(rule.category, ignoreCase = true) }
                    ?: categoriesForType.firstOrNull { it.contains(rule.category, ignoreCase = true) }
                    ?: rule.category
                if (matchedCat in categoriesForType) {
                    category = matchedCat
                }
            }
            if (!manualMethod && !rule.paymentMethod.isNullOrBlank() && rule.paymentMethod in PAYMENT_METHODS) {
                paymentMethod = rule.paymentMethod
            }
            if (!rule.tag.isNullOrBlank()) {
                val existingTags = tagsText.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }
                if (existingTags.none { it.equals(rule.tag, ignoreCase = true) }) {
                    tagsText = (existingTags + rule.tag.removePrefix("#")).joinToString(", ")
                }
            }
        }
    }

    val liveExprPreview = remember(amountText) { AmountCalculator.formatPreview(amountText) }
    val paise = remember(amountText) {
        if (AmountCalculator.isExpression(amountText)) {
            AmountCalculator.evaluateToPaise(amountText) ?: 0L
        } else {
            Money.parseRupeesToPaise(amountText)
        }
    }

    val potentialDuplicates = remember(existingTransactions, paise, date, type, description, initial?.id) {
        if (isEditingExisting || paise <= 0L) emptyList()
        else DuplicateGuard.findPotentialDuplicates(
            transactions = existingTransactions,
            amountPaise = paise,
            dateIso = date,
            type = type,
            description = description,
            excludeId = initial?.id,
        )
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            val parsed = VoiceCommandParser.parse(spoken, memberId)
            if (parsed != null) {
                type = parsed.type
                amountText = AmountCalculator.formatEditableRupees(parsed.amountPaise)
                category = parsed.category
                description = parsed.description
                paymentMethod = parsed.paymentMethod
                manualCategory = true
                manualMethod = true
            }
        }
    }

    fun buildTxToSave(): TxRecord {
        val normalizedTags = tagsText.split(",")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
        return TxRecord(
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
    }

    fun finalizeSave(tx: TxRecord) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        SmartDefaultsPrefs.recordChoice(context, tx.category, tx.paymentMethod, tx.memberId)
        onSave(tx)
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
                    label = { Text(if (language == "hi") "राशि (₹) या गणना (120+85)" else "Amount (₹) or e.g. 120+85") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    singleLine = true,
                    supportingText = if (liveExprPreview != null) {
                        {
                            Text(
                                liveExprPreview,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("tx_calc_preview"),
                            )
                        }
                    } else null,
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

            // Quick Calculator Operator Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("+", "-", "×", "÷").forEach { op ->
                    FilledTonalButton(
                        onClick = {
                            if (amountText.isNotBlank()) {
                                val trimmed = amountText.trimEnd()
                                amountText = if (trimmed.lastOrNull() in setOf('+', '-', '*', '/', '×', '÷')) {
                                    trimmed.dropLast(1) + op
                                } else {
                                    trimmed + op
                                }
                            }
                        },
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("tx_calc_op_$op"),
                    ) {
                        Text(op, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = {
                        val evaluated = AmountCalculator.evaluateToPaise(amountText)
                        if (evaluated != null) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            amountText = AmountCalculator.formatEditableRupees(evaluated)
                        }
                    },
                    enabled = AmountCalculator.isExpression(amountText) && AmountCalculator.evaluateToPaise(amountText) != null,
                    contentPadding = PaddingValues(0.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("tx_calc_equals"),
                ) {
                    Text("=", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            if (potentialDuplicates.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth().testTag("tx_duplicate_warning"),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Default.WarningAmber,
                            contentDescription = "Duplicate warning",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            val match = potentialDuplicates.first()
                            Text(
                                if (language == "hi") "संभावित डुप्लिकेट एंट्री मिली" else "Possible Duplicate Found",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                "${match.description.ifBlank { match.category }} • ${Money.formatINR(match.amountPaise, false)} • ${DateDisplayFormat.toDisplay(match.date)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(if (language == "hi") "विवरण / दुकान" else "Description / Merchant") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_desc_input"),
            )

            matchedRule?.let { rule ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.testTag("tx_rule_matched_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(
                            if (language == "hi") "नियम लागू: '${rule.keyword}' → ${rule.category}"
                            else "Rule matched: '${rule.keyword}' → ${rule.category}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SffDatePickerField(
                    isoDate = date,
                    onIsoDateSelected = { date = it },
                    label = if (language == "hi") "तिथि (DD-MM-YYYY)" else "Date (DD-MM-YYYY)",
                    confirmLabel = AppStrings.tr("save", language),
                    cancelLabel = AppStrings.tr("cancel", language),
                    testTag = "tx_date_picker",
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
                        onClick = {
                            category = cat
                            manualCategory = true
                            if (isBrandNew && !manualMethod && !manualMember) {
                                val (defMethod, defMember) = SmartDefaultsPrefs.getDefaults(context, cat)
                                if (defMethod != null && defMethod in PAYMENT_METHODS) paymentMethod = defMethod
                                if (defMember != null && members.any { it.id == defMember }) memberId = defMember
                            }
                        },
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
                    FilterChip(
                        selected = memberId == m.id,
                        onClick = {
                            memberId = m.id
                            manualMember = true
                        },
                        label = { Text(m.name.substringBefore(" ")) },
                        shape = CircleShape,
                    )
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
                    FilterChip(
                        selected = paymentMethod == pm,
                        onClick = {
                            paymentMethod = pm
                            manualMethod = true
                        },
                        label = { Text(pm) },
                        shape = CircleShape,
                    )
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

            Button(
                onClick = {
                    if (paise > 0L) {
                        val candidate = buildTxToSave()
                        if (potentialDuplicates.isNotEmpty()) {
                            pendingSaveTx = candidate
                            showDuplicateConfirm = true
                        } else {
                            finalizeSave(candidate)
                        }
                    }
                },
                enabled = paise > 0L,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("tx_save_button"),
            ) {
                Text(
                    if (potentialDuplicates.isNotEmpty()) {
                        if (language == "hi") "फिर भी सहेजें" else "Save Anyway"
                    } else {
                        AppStrings.tr("save", language)
                    },
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (showDuplicateConfirm && pendingSaveTx != null) {
        val dup = potentialDuplicates.firstOrNull()
        AlertDialog(
            onDismissRequest = { showDuplicateConfirm = false },
            icon = { Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(if (language == "hi") "डुप्लिकेट एंट्री हो सकती है" else "Duplicate Entry Warning") },
            text = {
                Text(
                    if (dup != null) {
                        if (language == "hi") {
                            "इसी राशि और तिथि की एंट्री पहले से मौजूद है:\n${dup.description.ifBlank { dup.category }} • ${Money.formatINR(dup.amountPaise, false)} • ${DateDisplayFormat.toDisplay(dup.date)}\n\nक्या आप फिर भी इसे सहेजना चाहते हैं?"
                        } else {
                            "A matching transaction already exists:\n${dup.description.ifBlank { dup.category }} • ${Money.formatINR(dup.amountPaise, false)} • ${DateDisplayFormat.toDisplay(dup.date)}\n\nSave this entry anyway?"
                        }
                    } else {
                        "Save this entry anyway?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDuplicateConfirm = false
                        pendingSaveTx?.let { finalizeSave(it) }
                    },
                    modifier = Modifier.testTag("tx_duplicate_save_anyway_btn"),
                ) {
                    Text(if (language == "hi") "फिर भी सहेजें" else "Save Anyway")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDuplicateConfirm = false }) {
                    Text(AppStrings.tr("cancel", language))
                }
            },
        )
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
                        manualCategory = true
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
