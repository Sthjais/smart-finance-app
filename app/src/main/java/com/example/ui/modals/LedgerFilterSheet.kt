package com.example.ui.modals

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AppStrings
import com.example.domain.LedgerFilterQuery
import com.example.domain.LedgerSortOrder
import com.example.domain.Money
import com.example.domain.TxType
import com.example.ui.components.SffDatePickerField
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LedgerFilterSheet(
    query: LedgerFilterQuery,
    availableCategories: List<String>,
    availableTags: List<String>,
    availablePaymentModes: List<String>,
    hasDuplicates: Boolean,
    language: String,
    onApply: (LedgerFilterQuery) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isHi = language == "hi"
    var draftPeriod by remember(query) { mutableStateOf(query.period) }
    var draftFrom by remember(query) {
        mutableStateOf(query.customFromIso.ifBlank { LocalDate.now().withDayOfMonth(1).toString() })
    }
    var draftTo by remember(query) {
        mutableStateOf(query.customToIso.ifBlank { LocalDate.now().toString() })
    }
    var draftType by remember(query) { mutableStateOf(query.typeFilter) }
    var draftCategory by remember(query) { mutableStateOf(query.categoryFilter) }
    var draftTag by remember(query) { mutableStateOf(query.tagFilter) }
    var draftQuickNl by remember(query) { mutableStateOf(query.quickNlFilter) }
    var draftPayment by remember(query) { mutableStateOf(query.paymentMethodFilter) }
    var draftMinText by remember(query) {
        mutableStateOf(query.minAmountPaise?.let { "%.0f".format(it / 100.0) }.orEmpty())
    }
    var draftMaxText by remember(query) {
        mutableStateOf(query.maxAmountPaise?.let { "%.0f".format(it / 100.0) }.orEmpty())
    }
    var draftSort by remember(query) { mutableStateOf(query.sortOrder) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (isHi) "फ़िल्टर, तिथि और क्रम" else "Date, Sort & Filters",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Sort Order
            Text(if (isHi) "क्रम (Sort By)" else "Sort By", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val sortItems = listOf(
                    LedgerSortOrder.NEWEST_FIRST to if (isHi) "नए → पुराने" else "Newest → Oldest",
                    LedgerSortOrder.OLDEST_FIRST to if (isHi) "पुराने → नए" else "Oldest → Newest",
                    LedgerSortOrder.AMOUNT_HIGH_LOW to if (isHi) "राशि: अधिक → कम" else "Amount: High → Low",
                    LedgerSortOrder.AMOUNT_LOW_HIGH to if (isHi) "राशि: कम → अधिक" else "Amount: Low → High",
                    LedgerSortOrder.TITLE_AZ to if (isHi) "नाम: A → Z" else "Title: A → Z",
                )
                sortItems.forEach { (order, label) ->
                    FilterChip(
                        selected = draftSort == order,
                        onClick = { draftSort = order },
                        label = { Text(label) },
                        shape = CircleShape,
                        modifier = Modifier.testTag("ledger_sort_chip_${order.key}"),
                    )
                }
            }

            // Date Period & Custom Date Range
            Text(if (isHi) "तिथि सीमा" else "Date Range", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val periods = listOf(
                    "day" to if (isHi) "आज" else "Today",
                    "week" to if (isHi) "पिछले 7 दिन" else "Last 7 Days",
                    "month" to if (isHi) "यह माह" else "This Month",
                    "last_month" to if (isHi) "पिछला माह" else "Last Month",
                    "year" to if (isHi) "यह वर्ष" else "This Year",
                    "all" to if (isHi) "सभी" else "All Dates",
                    "custom" to if (isHi) "कस्टम तिथि" else "Custom Date",
                )
                periods.forEach { (k, lbl) ->
                    FilterChip(
                        selected = draftPeriod == k,
                        onClick = { draftPeriod = k },
                        label = { Text(lbl) },
                        shape = CircleShape,
                        modifier = Modifier.testTag("ledger_period_chip_$k"),
                    )
                }
            }

            if (draftPeriod == "custom") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isHi) "एक ही दिन खोजने के लिए दोनों में वही तिथि चुनें" else "Pick the same date in both fields to search a single day",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SffDatePickerField(
                                isoDate = draftFrom,
                                onIsoDateSelected = { draftFrom = it },
                                label = if (isHi) "से (From)" else "From",
                                testTag = "ledger_from_date_picker",
                                modifier = Modifier.weight(1f),
                            )
                            SffDatePickerField(
                                isoDate = draftTo,
                                onIsoDateSelected = { draftTo = it },
                                label = if (isHi) "तक (To)" else "To",
                                testTag = "ledger_to_date_picker",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Transaction Type
            Text(if (isHi) "प्रकार" else "Entry Type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = draftType == "all",
                    onClick = { draftType = "all" },
                    label = { Text(AppStrings.tr("all_types", language)) },
                    shape = CircleShape,
                )
                TxType.entries.forEach { entry ->
                    FilterChip(
                        selected = draftType == entry.key,
                        onClick = { draftType = if (draftType == entry.key) "all" else entry.key },
                        label = { Text(AppStrings.txTypeLabel(entry.key, language)) },
                        shape = CircleShape,
                    )
                }
            }

            // Category Filter
            if (availableCategories.isNotEmpty()) {
                Text(if (isHi) "श्रेणी" else "Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = draftCategory == null,
                        onClick = { draftCategory = null },
                        label = { Text(if (isHi) "सभी श्रेणियाँ" else "All Categories") },
                        shape = CircleShape,
                    )
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = draftCategory == cat,
                            onClick = { draftCategory = if (draftCategory == cat) null else cat },
                            label = { Text(AppStrings.categoryLabel(cat, language)) },
                            shape = CircleShape,
                        )
                    }
                }
            }

            // Quick Smart Filters
            Text(if (isHi) "त्वरित फ़िल्टर" else "Quick Filters", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val nlChips = listOf(
                    "over1k" to if (isHi) "₹1,000+" else "Over ₹1,000",
                    "cash" to if (isHi) "केवल कैश" else "Cash Only",
                    "upi" to if (isHi) "केवल UPI" else "UPI Only",
                    "no_receipt" to if (isHi) "बिना रसीद" else "No Receipt",
                    "untagged" to if (isHi) "बिना टैग" else "Untagged",
                    "dupes" to if (isHi) "डुप्लिकेट" else "Duplicates",
                )
                nlChips.forEach { (key, label) ->
                    FilterChip(
                        selected = draftQuickNl == key,
                        onClick = { draftQuickNl = if (draftQuickNl == key) null else key },
                        label = { Text(label) },
                        shape = CircleShape,
                        leadingIcon = if (key == "dupes" && hasDuplicates) {
                            { Icon(Icons.Default.WarningAmber, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error) }
                        } else null,
                        modifier = Modifier.testTag("ledger_nl_chip_$key"),
                    )
                }
            }

            // Tags
            if (availableTags.isNotEmpty()) {
                Text(if (isHi) "#टैग" else "Tags", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    availableTags.forEach { tag ->
                        FilterChip(
                            selected = draftTag == tag,
                            onClick = { draftTag = if (draftTag == tag) null else tag },
                            label = { Text("#$tag") },
                            shape = CircleShape,
                            leadingIcon = { Icon(Icons.Default.Tag, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        )
                    }
                }
            }

            // Payment Mode Filter
            Text(if (isHi) "भुगतान माध्यम" else "Payment Mode", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = draftPayment == null,
                    onClick = { draftPayment = null },
                    label = { Text(if (isHi) "सभी" else "All Modes") },
                    shape = CircleShape,
                )
                availablePaymentModes.forEach { mode ->
                    FilterChip(
                        selected = draftPayment == mode,
                        onClick = { draftPayment = if (draftPayment == mode) null else mode },
                        label = { Text(mode) },
                        shape = CircleShape,
                        modifier = Modifier.testTag("ledger_payment_chip_$mode"),
                    )
                }
            }

            // Amount Range Presets + Custom Min/Max
            Text(if (isHi) "राशि सीमा (₹)" else "Amount Range (₹)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val amtPresets = listOf(
                    Triple("", "", if (isHi) "कोई भी" else "Any"),
                    Triple("", "500", "< ₹500"),
                    Triple("500", "2000", "₹500–2k"),
                    Triple("2000", "10000", "₹2k–10k"),
                    Triple("10000", "", "₹10k+"),
                )
                amtPresets.forEach { (minP, maxP, lbl) ->
                    val selected = draftMinText == minP && draftMaxText == maxP
                    FilterChip(
                        selected = selected,
                        onClick = {
                            draftMinText = minP
                            draftMaxText = maxP
                        },
                        label = { Text(lbl) },
                        shape = CircleShape,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draftMinText,
                    onValueChange = { draftMinText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(if (isHi) "न्यूनतम ₹" else "Min ₹") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("ledger_min_amount_input"),
                )
                OutlinedTextField(
                    value = draftMaxText,
                    onValueChange = { draftMaxText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(if (isHi) "अधिकतम ₹" else "Max ₹") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("ledger_max_amount_input"),
                )
            }

            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        onResetAll()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("ledger_reset_filters_btn"),
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isHi) "रीसेट करें" else "Reset All")
                }
                Button(
                    onClick = {
                        val minPaise = draftMinText.trim().takeIf { it.isNotBlank() }?.let { Money.parseRupeesToPaise(it) }
                        val maxPaise = draftMaxText.trim().takeIf { it.isNotBlank() }?.let { Money.parseRupeesToPaise(it) }
                        onApply(
                            query.copy(
                                period = draftPeriod,
                                customFromIso = if (draftPeriod == "custom") draftFrom else "",
                                customToIso = if (draftPeriod == "custom") draftTo else "",
                                typeFilter = draftType,
                                categoryFilter = draftCategory,
                                tagFilter = draftTag,
                                quickNlFilter = draftQuickNl,
                                paymentMethodFilter = draftPayment,
                                minAmountPaise = minPaise?.takeIf { it > 0L },
                                maxAmountPaise = maxPaise?.takeIf { it > 0L },
                                sortOrder = draftSort,
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.3f).height(48.dp).testTag("ledger_apply_filters_btn"),
                ) {
                    Text(if (isHi) "लागू करें" else "Apply Filters")
                }
            }
        }
    }
}
