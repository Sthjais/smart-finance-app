package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.*
import com.example.ui.components.*
import java.io.File
import java.time.LocalDate

@Composable
fun TransactionsScreen(
    state: HouseholdState,
    activeMonth: String,
    onEditTx: (TxRecord) -> Unit,
    onDeleteTx: (String) -> Unit,
    onOpenReceiptScan: () -> Unit,
    onOpenSmsImport: () -> Unit,
) {
    val lang = state.settings.language
    val hide = state.settings.hideAmounts
    val membersById = remember(state.members) { state.members.associateBy { it.id } }

    var search by remember { mutableStateOf("") }
    var period by remember { mutableStateOf("month") } // day | week | month | year | all
    var typeFilter by remember { mutableStateOf("all") }
    var previewReceiptTx by remember { mutableStateOf<TxRecord?>(null) }

    val dupeIds = remember(state.transactions) { AccountingEngine.detectDuplicateIds(state.transactions) }

    val filtered = remember(state.transactions, search, period, typeFilter, activeMonth, state.settings.selectedMemberId) {
        val today = LocalDate.now()
        val yearPrefix = activeMonth.take(4)
        AccountingEngine.filterByMember(state.transactions, state.settings.selectedMemberId)
            .filter { tx ->
                val periodOk = when (period) {
                    "day" -> tx.date == today.toString()
                    "week" -> {
                        val d = runCatching { LocalDate.parse(tx.date) }.getOrNull()
                        d != null && !d.isBefore(today.minusDays(7))
                    }
                    "month" -> tx.date.startsWith(activeMonth)
                    "year" -> tx.date.startsWith(yearPrefix)
                    else -> true
                }
                val typeOk = typeFilter == "all" || tx.type == typeFilter
                val searchOk = search.isBlank() ||
                    tx.description.contains(search, true) ||
                    tx.category.contains(search, true) ||
                    tx.paymentMethod.contains(search, true)
                periodOk && typeOk && searchOk
            }
            .sortedByDescending { it.date }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenReceiptScan,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("open_receipt_scan_btn"),
                ) {
                    Icon(Icons.Default.DocumentScanner, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(AppStrings.tr("scan_receipt", lang), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenSmsImport,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("open_sms_import_btn"),
                ) {
                    Icon(Icons.Default.Sms, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SMS / CSV", maxLines = 1)
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(AppStrings.tr("search", lang)) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ledger_search_input"),
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("day" to "Day", "week" to "Week", "month" to "Month", "year" to "Year", "all" to "All")) { (k, lbl) ->
                    FilterChip(selected = period == k, onClick = { period = k }, label = { Text(lbl) })
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(selected = typeFilter == "all", onClick = { typeFilter = "all" }, label = { Text("All Types") })
                }
                items(TxType.entries) { entry ->
                    FilterChip(selected = typeFilter == entry.key, onClick = { typeFilter = entry.key }, label = { Text(entry.label) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item { EmptyHint(AppStrings.tr("no_data", lang)) }
        } else {
            items(filtered, key = { it.id }) { tx ->
                val isDupe = tx.id in dupeIds
                val member = membersById[tx.memberId]
                val toMember = tx.toMemberId?.let { membersById[it]?.name?.substringBefore(" ") }
                SffCard(
                    modifier = Modifier.clickable { onEditTx(tx) },
                    contentPadding = 12.dp,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        MemberAvatar(member, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                tx.description.ifBlank { tx.category },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                buildString {
                                    append("${tx.date} • ${tx.category} • ${tx.paymentMethod}")
                                    if (toMember != null) append(" → $toMember")
                                    if (tx.taxSection.isNotBlank()) append(" • ${tx.taxSection}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isDupe) {
                                Text(
                                    AppStrings.tr("duplicate_flag", lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            MoneyText(tx.amountPaise, hide, color = txTypeColor(tx.type), fontSizeSp = 14f, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!tx.receiptPath.isNullOrBlank()) {
                                    IconButton(
                                        onClick = { previewReceiptTx = tx },
                                        modifier = Modifier.testTag("view_receipt_btn_${tx.id}"),
                                    ) {
                                        Icon(
                                            Icons.Default.Receipt,
                                            contentDescription = "View receipt photo",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteTx(tx.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    previewReceiptTx?.let { tx ->
        val path = tx.receiptPath.orEmpty()
        val bitmap = remember(path) {
            runCatching {
                val f = File(path)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            }.getOrNull()
        }
        Dialog(
            onDismissRequest = { previewReceiptTx = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .safeDrawingPadding(),
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Receipt photo for ${tx.description}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 64.dp, bottom = 24.dp, start = 12.dp, end = 12.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Default.BrokenImage, contentDescription = "Missing receipt", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Receipt image file not found on device.", color = Color.White)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = RoundedCornerShape(12.dp), color = Color.Black.copy(alpha = 0.55f)) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(
                                tx.description.ifBlank { tx.category },
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${tx.date} • ${Money.formatINR(tx.amountPaise, hide)}",
                                color = Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    IconButton(
                        onClick = { previewReceiptTx = null },
                        modifier = Modifier.testTag("close_receipt_viewer_btn"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close viewer", tint = Color.White)
                    }
                }
            }
        }
    }
}
