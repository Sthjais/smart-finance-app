package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.*
import com.example.ui.components.*
import com.example.ui.theme.LocalSffTokens
import java.io.File
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TransactionsScreen(
    state: HouseholdState,
    activeMonth: String,
    onEditTx: (TxRecord) -> Unit,
    onDeleteTxWithUndo: (TxRecord) -> Unit,
    onDeleteBulkWithUndo: (List<TxRecord>) -> Unit = {},
    onBulkChangeCategory: (Set<String>, String) -> Unit = { _, _ -> },
    onBulkAddTag: (Set<String>, String) -> Unit = { _, _ -> },
    onDuplicateTx: (TxRecord) -> Unit = {},
    onOpenReceiptScan: () -> Unit,
    onOpenSmsImport: () -> Unit,
    initialCategoryFilter: String? = null,
    onConsumeInitialCategoryFilter: () -> Unit = {},
) {
    val lang = state.settings.language
    val hide = state.settings.hideAmounts
    val extras = LocalSffTokens.current
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val showStaticGestureTip = remember(context, state.transactions.size) {
        !CoachMarkPrefs.isScreenDismissed(context, "ledger")
    }
    val membersById = remember(state.members) { state.members.associateBy { it.id } }

    var search by remember { mutableStateOf("") }
    var period by remember { mutableStateOf("month") } // day | week | month | year | all
    var typeFilter by remember { mutableStateOf("all") }
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var tagFilter by remember { mutableStateOf<String?>(null) }
    var quickNlFilter by remember { mutableStateOf<String?>(null) } // over1k | cash | upi | no_receipt | untagged | dupes
    var previewReceiptTx by remember { mutableStateOf<TxRecord?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }
    val inMultiSelect = selectedIds.isNotEmpty()
    var showBulkCategoryDialog by remember { mutableStateOf(false) }
    var showBulkTagDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = inMultiSelect) {
        selectedIds.clear()
    }

    LaunchedEffect(initialCategoryFilter) {
        if (!initialCategoryFilter.isNullOrBlank()) {
            categoryFilter = initialCategoryFilter
            typeFilter = "expense"
            period = "month"
            onConsumeInitialCategoryFilter()
        }
    }

    val dupeIds = remember(state.transactions) { AccountingEngine.detectDuplicateIds(state.transactions) }

    // Smart Category Chips ordered by frequency in active ledger
    val smartCategories = remember(state.transactions, state.customCategories) {
        val freq = state.transactions.groupingBy { it.category }.eachCount()
        val topFromTx = freq.entries.sortedByDescending { it.value }.map { it.key }.take(7)
        val custom = state.customCategories.map { it.name }
        (topFromTx + custom).distinct().take(9)
    }

    val availableTags = remember(state.transactions) {
        state.transactions
            .flatMap { it.tags.split(",") }
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)
    }

    val filtered = remember(state.transactions, search, period, typeFilter, categoryFilter, tagFilter, quickNlFilter, dupeIds, activeMonth, state.settings.selectedMemberId) {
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
                val catOk = categoryFilter == null || tx.category.equals(categoryFilter, ignoreCase = true)
                val tagOk = tagFilter == null || tx.tags.split(",").any { it.trim().removePrefix("#").equals(tagFilter, ignoreCase = true) }
                val nlOk = when (quickNlFilter) {
                    "over1k" -> tx.amountPaise >= 100_000L
                    "cash" -> tx.paymentMethod.equals("Cash", ignoreCase = true)
                    "upi" -> tx.paymentMethod.equals("UPI", ignoreCase = true)
                    "no_receipt" -> tx.receiptPath.isNullOrBlank()
                    "untagged" -> tx.tags.isBlank()
                    "dupes" -> tx.id in dupeIds
                    else -> true
                }
                val searchOk = search.isBlank() ||
                    tx.description.contains(search, true) ||
                    tx.category.contains(search, true) ||
                    tx.paymentMethod.contains(search, true) ||
                    tx.tags.contains(search, true)
                periodOk && typeOk && catOk && tagOk && nlOk && searchOk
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
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("open_receipt_scan_btn"),
                ) {
                    Icon(Icons.Default.DocumentScanner, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(AppStrings.tr("scan_receipt", lang), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenSmsImport,
                    shape = CircleShape,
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
                trailingIcon = if (search.isNotBlank()) {
                    { IconButton(onClick = { search = "" }) { Icon(Icons.Default.Close, contentDescription = "Clear") } }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("ledger_search_input"),
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(
                    listOf(
                        "day" to AppStrings.tr("day", lang),
                        "week" to AppStrings.tr("week", lang),
                        "month" to AppStrings.tr("month", lang),
                        "year" to AppStrings.tr("year", lang),
                        "all" to AppStrings.tr("all", lang),
                    )
                ) { (k, lbl) ->
                    FilterChip(selected = period == k, onClick = { period = k }, label = { Text(lbl) }, shape = CircleShape)
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(selected = typeFilter == "all", onClick = { typeFilter = "all" }, label = { Text(AppStrings.tr("all_types", lang)) }, shape = CircleShape)
                }
                items(TxType.entries) { entry ->
                    FilterChip(
                        selected = typeFilter == entry.key,
                        onClick = { typeFilter = entry.key },
                        label = { Text(AppStrings.txTypeLabel(entry.key, lang)) },
                        shape = CircleShape,
                    )
                }
            }
        }

        // Smart Category Chips
        if (smartCategories.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = categoryFilter == null,
                            onClick = { categoryFilter = null },
                            label = { Text(if (lang == "hi") "सभी श्रेणियाँ" else "All Categories") },
                            shape = CircleShape,
                        )
                    }
                    items(smartCategories) { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                            label = { Text(AppStrings.categoryLabel(cat, lang)) },
                            shape = CircleShape,
                        )
                    }
                }
            }
        }

        // Tag Filter Chips
        if (availableTags.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableTags) { tag ->
                        FilterChip(
                            selected = tagFilter == tag,
                            onClick = { tagFilter = if (tagFilter == tag) null else tag },
                            label = { Text("#$tag") },
                            shape = CircleShape,
                            leadingIcon = { Icon(Icons.Default.Tag, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        )
                    }
                }
            }
        }

        // Natural-language Hindi/English quick search chips
        item {
            val nlChips = listOf(
                "over1k" to if (lang == "hi") "₹1,000+" else "Over ₹1,000",
                "cash" to if (lang == "hi") "केवल कैश" else "Cash Only",
                "upi" to if (lang == "hi") "केवल UPI" else "UPI Only",
                "no_receipt" to if (lang == "hi") "बिना रसीद" else "No Receipt",
                "untagged" to if (lang == "hi") "बिना टैग" else "Untagged",
                "dupes" to if (lang == "hi") "डुप्लिकेट" else "Duplicates",
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(nlChips) { (key, label) ->
                    FilterChip(
                        selected = quickNlFilter == key,
                        onClick = { quickNlFilter = if (quickNlFilter == key) null else key },
                        label = { Text(label) },
                        shape = CircleShape,
                        leadingIcon = if (key == "dupes" && dupeIds.isNotEmpty()) {
                            { Icon(Icons.Default.WarningAmber, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error) }
                        } else null,
                        modifier = Modifier.testTag("ledger_nl_chip_$key"),
                    )
                }
            }
        }

        if (inMultiSelect) {
            item {
                SffCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentPadding = 10.dp,
                    modifier = Modifier.testTag("ledger_bulk_bar"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selectedIds.clear() }) {
                                Icon(Icons.Default.Close, contentDescription = "Exit selection")
                            }
                            Text(
                                if (lang == "hi") "${selectedIds.size} चुने गए" else "${selectedIds.size} selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    if (selectedIds.size == filtered.size && filtered.isNotEmpty()) {
                                        selectedIds.clear()
                                    } else {
                                        selectedIds.clear()
                                        selectedIds.addAll(filtered.map { it.id })
                                    }
                                },
                                modifier = Modifier.testTag("bulk_select_all_btn"),
                            ) {
                                Text(if (selectedIds.size == filtered.size && filtered.isNotEmpty()) (if (lang == "hi") "हटाएं" else "None") else (if (lang == "hi") "सभी" else "All"))
                            }
                            IconButton(onClick = { showBulkCategoryDialog = true }, modifier = Modifier.testTag("bulk_category_btn")) {
                                Icon(Icons.Default.Category, contentDescription = "Change category")
                            }
                            IconButton(onClick = { showBulkTagDialog = true }, modifier = Modifier.testTag("bulk_tag_btn")) {
                                Icon(Icons.Default.Tag, contentDescription = "Add tag")
                            }
                            IconButton(
                                onClick = {
                                    val toDelete = state.transactions.filter { it.id in selectedIds }
                                    selectedIds.clear()
                                    if (toDelete.isNotEmpty()) onDeleteBulkWithUndo(toDelete)
                                },
                                modifier = Modifier.testTag("bulk_delete_btn"),
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isNotEmpty() && !inMultiSelect && showStaticGestureTip) {
            item {
                Text(
                    if (lang == "hi") "टिप: बदलने को दाएं • हटाने को बाएं स्वाइप करें • बहु-चयन के लिए दबाकर रखें"
                    else "Tip: Swipe right to edit • left to delete • long-press for multi-select",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyHint(
                    message = AppStrings.tr("no_data", lang),
                    iconRes = com.example.R.drawable.ic_empty_ledger,
                )
            }
        } else {
            items(filtered, key = { it.id }) { tx ->
                val isDupe = tx.id in dupeIds
                val isSelected = tx.id in selectedIds
                val toMember = tx.toMemberId?.let { membersById[it]?.name?.substringBefore(" ") }
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (inMultiSelect) return@rememberSwipeToDismissBoxState false
                        when (value) {
                            SwipeToDismissBoxValue.StartToEnd -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEditTx(tx)
                                false // snap back cleanly after opening edit modal
                            }
                            SwipeToDismissBoxValue.EndToStart -> {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDeleteTxWithUndo(tx)
                                false // snap back so Undo re-inserting same tx.id never stays stuck on red chip
                            }
                            SwipeToDismissBoxValue.Settled -> false
                        }
                    },
                )

                fun toggleSelect() {
                    if (isSelected) selectedIds.remove(tx.id) else selectedIds.add(tx.id)
                }

                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = !inMultiSelect,
                    enableDismissFromEndToStart = !inMultiSelect,
                    modifier = Modifier.animateItem().testTag("swipe_tx_${tx.id}"),
                    backgroundContent = {
                        val direction = dismissState.dismissDirection
                        val bgColor by animateColorAsState(
                            when (direction) {
                                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primary
                                SwipeToDismissBoxValue.EndToStart -> extras.alert
                                SwipeToDismissBoxValue.Settled -> Color.Transparent
                            },
                            label = "swipe_bg",
                        )
                        val icon = if (direction == SwipeToDismissBoxValue.StartToEnd) Icons.Default.Edit else Icons.Default.DeleteForever
                        val alignment = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
                        val label = if (direction == SwipeToDismissBoxValue.StartToEnd) AppStrings.tr("edit", lang) else AppStrings.tr("delete", lang)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(extras.cardCornerRadius))
                                .background(bgColor)
                                .padding(horizontal = 20.dp),
                            contentAlignment = alignment,
                        ) {
                            if (direction != SwipeToDismissBoxValue.Settled) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(icon, contentDescription = label, tint = Color.White)
                                    Text(label, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    },
                ) {
                    SffCard(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .then(
                                if (isSelected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(extras.cardCornerRadius))
                                else Modifier
                            )
                            .combinedClickable(
                                onClick = {
                                    if (inMultiSelect) toggleSelect() else onEditTx(tx)
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggleSelect()
                                },
                            ),
                        contentPadding = 12.dp,
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (inMultiSelect) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { toggleSelect() },
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            CategoryIconBadge(tx.category, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tx.description.ifBlank { AppStrings.categoryLabel(tx.category, lang) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    buildString {
                                        append("${DateDisplayFormat.toDisplay(tx.date)} • ${AppStrings.categoryLabel(tx.category, lang)} • ${tx.paymentMethod}")
                                        if (toMember != null) append(" → $toMember")
                                        if (tx.taxSection.isNotBlank()) append(" • ${tx.taxSection}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (tx.tags.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        items(tx.tags.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }.take(3)) { tag ->
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            ) {
                                                Text(
                                                    "#$tag",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (isDupe) {
                                    Text(
                                        AppStrings.tr("duplicate_flag", lang),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                MoneyText(tx.amountPaise, hide, color = txTypeColor(tx.type), fontSizeSp = 14.5f, fontWeight = FontWeight.Bold)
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
                                    IconButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onDuplicateTx(tx)
                                        },
                                        modifier = Modifier.testTag("dup_tx_btn_${tx.id}"),
                                    ) {
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = AppStrings.tr("duplicate", lang),
                                            modifier = Modifier.size(17.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(78.dp)) }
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
                                "${DateDisplayFormat.toDisplay(tx.date)} • ${Money.formatINR(tx.amountPaise, hide)}",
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

    if (showBulkCategoryDialog && selectedIds.isNotEmpty()) {
        val allCats = remember(state.customCategories) {
            (EXPENSE_CATEGORIES + INCOME_CATEGORIES + SAVING_CATEGORIES + DEBT_CATEGORIES + state.customCategories.map { it.name }).distinct()
        }
        var chosenCat by remember { mutableStateOf(allCats.firstOrNull() ?: "Other") }
        AlertDialog(
            onDismissRequest = { showBulkCategoryDialog = false },
            title = { Text(if (lang == "hi") "${selectedIds.size} की श्रेणी बदलें" else "Change Category (${selectedIds.size})") },
            text = {
                LazyColumn(Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(allCats) { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { chosenCat = cat }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = chosenCat == cat, onClick = { chosenCat = cat })
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.categoryLabel(cat, lang))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBulkChangeCategory(selectedIds.toSet(), chosenCat)
                        selectedIds.clear()
                        showBulkCategoryDialog = false
                    },
                    modifier = Modifier.testTag("bulk_category_confirm_btn"),
                ) { Text(AppStrings.tr("save", lang)) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkCategoryDialog = false }) { Text(AppStrings.tr("cancel", lang)) }
            },
        )
    }

    if (showBulkTagDialog && selectedIds.isNotEmpty()) {
        var newTag by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBulkTagDialog = false },
            title = { Text(if (lang == "hi") "${selectedIds.size} में #टैग जोड़ें" else "Add #Tag (${selectedIds.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTag,
                        onValueChange = { newTag = it },
                        label = { Text(if (lang == "hi") "टैग नाम (जैसे: GoaTrip)" else "Tag name (e.g. GoaTrip)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("bulk_tag_input"),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(QUICK_DEFAULT_TAGS) { t ->
                            FilterChip(
                                selected = newTag.equals(t, ignoreCase = true),
                                onClick = { newTag = t },
                                label = { Text("#$t") },
                                shape = CircleShape,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = newTag.trim().removePrefix("#").isNotBlank(),
                    onClick = {
                        onBulkAddTag(selectedIds.toSet(), newTag)
                        selectedIds.clear()
                        showBulkTagDialog = false
                    },
                    modifier = Modifier.testTag("bulk_tag_confirm_btn"),
                ) { Text(AppStrings.tr("add", lang)) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkTagDialog = false }) { Text(AppStrings.tr("cancel", lang)) }
            },
        )
    }
}
