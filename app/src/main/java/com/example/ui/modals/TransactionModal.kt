package com.example.ui.modals

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    initial: TxRecord? = null,
    language: String = "en",
    onDismiss: () -> Unit,
    onSave: (TxRecord) -> Unit,
) {
    var type by remember { mutableStateOf(initial?.type ?: TxType.EXPENSE.key) }
    var amountText by remember { mutableStateOf(initial?.let { "%.2f".format(Money.fromPaise(it.amountPaise)) } ?: "") }
    val categoriesForType = remember(type) {
        when (type) {
            TxType.INCOME.key -> INCOME_CATEGORIES
            TxType.SAVING.key -> SAVING_CATEGORIES
            TxType.DEBT_PAYMENT.key -> DEBT_CATEGORIES
            TxType.TRANSFER.key -> listOf("Internal Transfer")
            else -> EXPENSE_CATEGORIES
        }
    }
    var category by remember { mutableStateOf(initial?.category ?: categoriesForType.first()) }
    LaunchedEffect(type) {
        if (category !in categoriesForType) category = categoriesForType.first()
    }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now().toString()) }
    var memberId by remember { mutableStateOf(initial?.memberId ?: members.firstOrNull()?.id.orEmpty()) }
    var toMemberId by remember { mutableStateOf(initial?.toMemberId ?: members.getOrNull(1)?.id ?: members.firstOrNull()?.id.orEmpty()) }
    var paymentMethod by remember { mutableStateOf(initial?.paymentMethod ?: "UPI") }
    var taxSection by remember { mutableStateOf(initial?.taxSection ?: "") }
    var gstText by remember { mutableStateOf(initial?.gstPaise?.takeIf { it > 0 }?.let { "%.2f".format(Money.fromPaise(it)) } ?: "") }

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
                    if (initial == null) AppStrings.tr("add_entry", language) else AppStrings.tr("edit", language),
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
                        label = { Text(entry.label) },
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

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_amount_input"),
            )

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

            Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categoriesForType) { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                }
            }

            Text(if (type == TxType.TRANSFER.key) "From Member" else "Family Member", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(members) { m ->
                    FilterChip(selected = memberId == m.id, onClick = { memberId = m.id }, label = { Text(m.name.substringBefore(" ")) })
                }
            }

            if (type == TxType.TRANSFER.key && members.size > 1) {
                Text("To Member", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(members.filter { it.id != memberId }) { m ->
                        FilterChip(selected = toMemberId == m.id, onClick = { toMemberId = m.id }, label = { Text(m.name.substringBefore(" ")) })
                    }
                }
            }

            Text("Payment Method", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PAYMENT_METHODS) { pm ->
                    FilterChip(selected = paymentMethod == pm, onClick = { paymentMethod = pm }, label = { Text(pm) })
                }
            }

            if (type != TxType.TRANSFER.key) {
                Text("Tax Section (Optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("" to "None", "80C" to "80C", "80D" to "80D", "80CCD1B" to "80CCD(1B)", "HRA" to "HRA")) { (k, label) ->
                        FilterChip(selected = taxSection == k, onClick = { taxSection = k }, label = { Text(label) })
                    }
                }
            }

            val paise = Money.parseRupeesToPaise(amountText)
            Button(
                onClick = {
                    if (paise > 0L) {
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
                                receiptPath = initial?.receiptPath,
                                gstPaise = Money.parseRupeesToPaise(gstText),
                                taxSection = if (type == TxType.TRANSFER.key) "" else taxSection,
                                updatedAt = System.currentTimeMillis(),
                            )
                        )
                    }
                },
                enabled = paise > 0L,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("tx_save_button"),
            ) {
                Text(AppStrings.tr("save", language))
            }
        }
    }
}
