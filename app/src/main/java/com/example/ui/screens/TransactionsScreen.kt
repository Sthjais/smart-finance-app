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
import com.example.ui.modals.LedgerFilterSheet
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
    var period by remember { mutableStateOf("month") } // day | week | month | last_month | year | all | custom
    var customFromIso by remember { mutableStateOf("") }
    var customToIso by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") }
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var tagFilter by remember { mutableStateOf<String?>(null) }
    var paymentMethodFilter by remember { mutableStateOf<String?>(null) }
    var minAmountPaise by remember { mutableStateOf<Long?>(null) }
    var maxAmountPaise by remember { mutableStateOf<Long?>(null) }
    var sortOrder by remember { mutableStateOf(LedgerSortOrder.NEWEST_FIRST) }
    var quickNlFilter by remember { mutableStateOf<String?>(null) } // over1k | cash | upi | no_receipt | untagged | dupes
    var showFilterSheet by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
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

    val availablePaymentModes = remember(state.transactions) {
        val defaults = listOf("UPI", "Card", "Cash", "NetBanking", "Auto-Debit")
        (defaults + state.transactions.map { it.paymentMethod }.filter { it.isNotBlank() }).distinct()
    }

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

    val filterQuery = remember(
        search, period, customFromIso, customToIso, typeFilter, categoryFilter,
        tagFilter, paymentMethodFilter, minAmountPaise, maxAmountPaise, quickNlFilter, sortOrder,
    ) {
        LedgerFilterQuery(
            search = search,
            period = period,
            customFromIso = customFromIso,
            customToIso = customToIso,
            typeFilter = typeFilter,
            categoryFilter = categoryFilter,
            tagFilter = tagFilter,
            paymentMethodFilter = paymentMethodFilter,
            minAmountPaise = minAmountPaise,
            maxAmountPaise = maxAmountPaise,
            quickNlFilter = quickNlFilter,
            sortOrder = sortOrder,
        )
    }

    fun resetAllFilters() {
        search = ""
        period = "month"
        customFromIso = ""
        customToIso = ""
        typeFilter = "all"
        categoryFilter = null
        tagFilter = null
        paymentMethodFilter = null
        minAmountPaise = null
        maxAmountPaise = null
        quickNlFilter = null
        sortOrder = LedgerSortOrder.NEWEST_FIRST
    }

    val filtered = remember(state.transactions, filterQuery, dupeIds, activeMonth, state.settings.selectedMemberId) {
        LedgerFilterEngine.filterAndSort(
            transactions = state.transactions,
            selectedMemberId = state.settings.selectedMemberId,
            activeMonth = activeMonth,
            dupeIds = dupeIds,
            query = filterQuery,
        )
    }
    val filteredNetPaise = remember(filtered) { LedgerFilterEngine.computeNetPaise(filtered) }
    val showDateHeaders = sortOrder == LedgerSortOrder.NEWEST_FIRST || sortOrder == LedgerSortOrder.OLDEST_FIRST
    val dateSections = remember(filtered, lang, showDateHeaders) {
        if (showDateHeaders) LedgerFilterEngine.groupByDate(filtered, language = lang) else emptyList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                placeholder = {
                    Text(
                        if (lang == "hi") "नाम, श्रेणी, ₹ या तिथि (DD-MM-YYYY) खोजें"
                        else "Search title, category, ₹ or date (DD-MM-YYYY)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = if (search.isNotBlank()) {
                    { IconButton(onClick = { search = "" }) { Icon(Icons.Default.Close, contentDescription = "Clear") } }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("ledger_search_input"),
            )
        }

        // Compact 2-row header: Row 1 = Sort, Filters, Period + extra active chips;
        // Row 2 = Quick Filters | Payment Modes right below Search for one-tap access.
        item {
            val sortLabel = when (sortOrder) {
                LedgerSortOrder.NEWEST_FIRST -> if (lang == "hi") "नए → पुराने" else "Newest"
                LedgerSortOrder.OLDEST_FIRST -> if (lang == "hi") "पुराने → नए" else "Oldest"
                LedgerSortOrder.AMOUNT_HIGH_LOW -> if (lang == "hi") "₹ अधिक→कम" else "₹ High→Low"
                LedgerSortOrder.AMOUNT_LOW_HIGH -> if (lang == "hi") "₹ कम→अधिक" else "₹ Low→High"
                LedgerSortOrder.TITLE_AZ -> if (lang == "hi") "A → Z" else "A → Z"
            }
            val periodLabel = when (period) {
                "day" -> AppStrings.tr("day", lang)
                "week" -> AppStrings.tr("week", lang)
                "month" -> AppStrings.tr("month", lang)
                "last_month" -> if (lang == "hi") "पिछला माह" else "Last Mo"
                "year" -> AppStrings.tr("year", lang)
                "all" -> AppStrings.tr("all", lang)
                "custom" -> if (customFromIso.isNotBlank()) "${DateDisplayFormat.toDisplay(customFromIso)}…" else if (lang == "hi") "तिथि" else "Date"
                else -> period
            }
            val extraCount = filterQuery.activeExtraFilterCount
            val isHi = lang == "hi"
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().testTag("ledger_compact_filter_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item {
                        Box {
                            FilterChip(
                                selected = sortOrder != LedgerSortOrder.NEWEST_FIRST,
                                onClick = { showSortMenu = true },
                                label = { Text(sortLabel, maxLines = 1) },
                                leadingIcon = { Icon(Icons.Default.SwapVert, contentDescription = "Sort", modifier = Modifier.size(16.dp)) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("ledger_sort_btn"),
                            )
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                            ) {
                                val menuOptions = listOf(
                                    LedgerSortOrder.NEWEST_FIRST to if (isHi) "नए → पुराने (Newest first)" else "Newest → Oldest",
                                    LedgerSortOrder.OLDEST_FIRST to if (isHi) "पुराने → नए (Oldest first)" else "Oldest → Newest",
                                    LedgerSortOrder.AMOUNT_HIGH_LOW to if (isHi) "राशि: अधिक → कम" else "Amount: High → Low",
                                    LedgerSortOrder.AMOUNT_LOW_HIGH to if (isHi) "राशि: कम → अधिक" else "Amount: Low → High",
                                    LedgerSortOrder.TITLE_AZ to if (isHi) "नाम: A → Z" else "Title: A → Z",
                                )
                                menuOptions.forEach { (ord, lbl) ->
                                    DropdownMenuItem(
                                        text = { Text(lbl, fontWeight = if (sortOrder == ord) FontWeight.Bold else FontWeight.Normal) },
                                        leadingIcon = if (sortOrder == ord) {
                                            { Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) }
                                        } else null,
                                        onClick = {
                                            sortOrder = ord
                                            showSortMenu = false
                                        },
                                        modifier = Modifier.testTag("ledger_sort_opt_${ord.key}"),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        FilterChip(
                            selected = extraCount > 0,
                            onClick = { showFilterSheet = true },
                            label = {
                                Text(
                                    if (extraCount > 0) {
                                        if (isHi) "फ़िल्टर ($extraCount)" else "Filters ($extraCount)"
                                    } else {
                                        if (isHi) "फ़िल्टर" else "Filters"
                                    },
                                    maxLines = 1,
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = "Filters", modifier = Modifier.size(16.dp)) },
                            shape = CircleShape,
                            modifier = Modifier.testTag("ledger_open_filters_btn"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = period != "month",
                            onClick = { showFilterSheet = true },
                            label = { Text(periodLabel, maxLines = 1) },
                            leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = "Period", modifier = Modifier.size(15.dp)) },
                            shape = CircleShape,
                            modifier = Modifier.testTag("ledger_period_summary_chip"),
                        )
                    }
                    // Removable inline chips for sheet-only active filters
                    if (typeFilter != "all") {
                        item {
                            InputChip(
                                selected = true,
                                onClick = { typeFilter = "all" },
                                label = { Text(AppStrings.txTypeLabel(typeFilter, lang), maxLines = 1) },
                                trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Clear type", modifier = Modifier.size(14.dp)) },
                                shape = CircleShape,
                            )
                        }
                    }
                    categoryFilter?.let { cat ->
                        item {
                            InputChip(
                                selected = true,
                                onClick = { categoryFilter = null },
                                label = { Text(AppStrings.categoryLabel(cat, lang), maxLines = 1) },
                                trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Clear category", modifier = Modifier.size(14.dp)) },
                                shape = CircleShape,
                            )
                        }
                    }
                    tagFilter?.let { t ->
                        item {
                            InputChip(
                                selected = true,
                                onClick = { tagFilter = null },
                                label = { Text("#$t", maxLines = 1) },
                                trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Clear tag", modifier = Modifier.size(14.dp)) },
                                shape = CircleShape,
                            )
                        }
                    }
                    if (minAmountPaise != null || maxAmountPaise != null) {
                        val amtLbl = when {
                            minAmountPaise != null && maxAmountPaise != null -> "₹${minAmountPaise!! / 100}–₹${maxAmountPaise!! / 100}"
                            minAmountPaise != null -> "₹${minAmountPaise!! / 100}+"
                            else -> "≤ ₹${maxAmountPaise!! / 100}"
                        }
                        item {
                            InputChip(
                                selected = true,
                                onClick = { minAmountPaise = null; maxAmountPaise = null },
                                label = { Text(amtLbl, maxLines = 1) },
                                trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Clear amount", modifier = Modifier.size(14.dp)) },
                                shape = CircleShape,
                            )
                        }
                    }
                    if (quickNlFilter == "cash" || quickNlFilter == "upi") {
                        val nlLabel = if (quickNlFilter == "cash") (if (isHi) "केवल कैश" else "Cash Only") else (if (isHi) "केवल UPI" else "UPI Only")
                        item {
                            InputChip(
                                selected = true,
                                onClick = { quickNlFilter = null },
                                label = { Text(nlLabel, maxLines = 1) },
                                trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Clear quick filter", modifier = Modifier.size(14.dp)) },
                                shape = CircleShape,
                            )
                        }
                    }
                    if (filterQuery.hasAnyActiveFilter) {
                        item {
                            TextButton(
                                onClick = { resetAllFilters() },
                                modifier = Modifier.testTag("ledger_clear_filters_btn"),
                            ) {
                                Text(if (isHi) "सभी हटाएं" else "Clear All", maxLines = 1)
                            }
                        }
                    }
                }

                // Always-visible Quick Filters + Payment Mode chips row
                LazyRow(
                    modifier = Modifier.fillMaxWidth().testTag("ledger_quick_and_payment_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val quickChips = listOf(
                        "over1k" to if (isHi) "₹1,000+" else "Over ₹1,000",
                        "no_receipt" to if (isHi) "बिना रसीद" else "No Receipt",
                        "untagged" to if (isHi) "बिना टैग" else "Untagged",
                        "dupes" to if (isHi) "डुप्लिकेट" else "Duplicates",
                    )
                    items(quickChips, key = { "q_${it.first}" }) { (key, label) ->
                        FilterChip(
                            selected = quickNlFilter == key,
                            onClick = { quickNlFilter = if (quickNlFilter == key) null else key },
                            label = { Text(label, maxLines = 1) },
                            leadingIcon = if (key == "dupes" && dupeIds.isNotEmpty()) {
                                {
                                    Icon(
                                        Icons.Default.WarningAmber,
                                        contentDescription = "Duplicates found",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            } else null,
                            shape = CircleShape,
                            modifier = Modifier.testTag("ledger_quick_chip_$key"),
                        )
                    }
                    item(key = "quick_payment_divider") {
                        VerticalDivider(
                            modifier = Modifier.height(22.dp).padding(horizontal = 2.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                    items(availablePaymentModes, key = { "pm_$it" }) { mode ->
                        FilterChip(
                            selected = paymentMethodFilter == mode,
                            onClick = {
                                paymentMethodFilter = if (paymentMethodFilter == mode) null else mode
                                if ((mode.equals("Cash", ignoreCase = true) && quickNlFilter == "cash") ||
                                    (mode.equals("UPI", ignoreCase = true) && quickNlFilter == "upi")
                                ) {
                                    quickNlFilter = null
                                }
                            },
                            label = { Text(mode, maxLines = 1) },
                            shape = CircleShape,
                            modifier = Modifier.testTag("ledger_payment_inline_chip_$mode"),
                        )
                    }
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

        // Filtered Summary Strip
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().testTag("ledger_summary_strip"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (lang == "hi") "${filtered.size} प्रविष्टियाँ" else "${filtered.size} ${if (filtered.size == 1) "entry" else "entries"}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (lang == "hi") "नेट:" else "Net:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        MoneyText(
                            paise = filteredNetPaise,
                            hideAmounts = hide,
                            color = if (filteredNetPaise >= 0L) extras.positive else MaterialTheme.colorScheme.onSurface,
                            fontSizeSp = 13f,
                            fontWeight = FontWeight.Bold,
                        )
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
            val renderListItems: (List<TxRecord>) -> Unit = { listRows ->
                items(listRows, key = { it.id }) { tx ->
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

            if (showDateHeaders) {
                dateSections.forEach { section ->
                    item(key = "hdr_${section.isoDate}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("ledger_date_header_${section.isoDate}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${section.label} (${section.entries.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            MoneyText(
                                paise = section.netPaise,
                                hideAmounts = hide,
                                color = if (section.netPaise >= 0L) extras.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSizeSp = 12f,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    renderListItems(section.entries)
                }
            } else {
                renderListItems(filtered)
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
        SffFormDialog(
            onDismissRequest = { showBulkTagDialog = false },
            title = { Text(if (lang == "hi") "${selectedIds.size} में #टैग जोड़ें" else "Add #Tag (${selectedIds.size})") },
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
        ) {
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
    }

    if (showFilterSheet) {
        LedgerFilterSheet(
            query = filterQuery,
            availableCategories = smartCategories,
            availableTags = availableTags,
            availablePaymentModes = availablePaymentModes,
            hasDuplicates = dupeIds.isNotEmpty(),
            language = lang,
            onApply = { updated ->
                period = updated.period
                customFromIso = updated.customFromIso
                customToIso = updated.customToIso
                typeFilter = updated.typeFilter
                categoryFilter = updated.categoryFilter
                tagFilter = updated.tagFilter
                quickNlFilter = updated.quickNlFilter
                paymentMethodFilter = updated.paymentMethodFilter
                minAmountPaise = updated.minAmountPaise
                maxAmountPaise = updated.maxAmountPaise
                sortOrder = updated.sortOrder
            },
            onResetAll = { resetAllFilters() },
            onDismiss = { showFilterSheet = false },
        )
    }
}
