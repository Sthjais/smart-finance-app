package com.example.ui.screens.more

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.EmptyHint
import com.example.ui.components.MoneyText
import com.example.ui.components.SffCard
import com.example.ui.components.SffFormDialog
import com.example.ui.components.UpiQrDialog
import com.example.ui.components.launchUpiPayIntent
import com.example.ui.theme.LocalSffTokens
import java.time.LocalDate
import java.util.UUID
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BillSplitScreen(
    state: HouseholdState,
    onSaveGroup: (SplitGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onSaveExpense: (SplitExpense) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onPostShareToLedger: (TxRecord) -> Unit,
) {
    val lang = state.settings.language
    val hide = state.settings.hideAmounts
    val extras = LocalSffTokens.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var selectedGroupId by remember(state.splitGroups) {
        mutableStateOf(state.splitGroups.firstOrNull()?.id)
    }
    var showNewGroup by remember { mutableStateOf(false) }
    var showAddExpense by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<SplitExpense?>(null) }
    var showShareLangDialog by remember { mutableStateOf(false) }
    var showEditUpiDialog by remember { mutableStateOf(false) }
    var qrTarget by remember { mutableStateOf<Triple<String, String, Long>?>(null) } // payee, upiId, amountPaise
    var upiRefreshKey by remember { mutableIntStateOf(0) }

    val activeGroup = remember(state.splitGroups, selectedGroupId) {
        state.splitGroups.firstOrNull { it.id == selectedGroupId } ?: state.splitGroups.firstOrNull()
    }
    val groupExpenses = remember(state.splitExpenses, activeGroup) {
        if (activeGroup == null) emptyList()
        else state.splitExpenses.filter { it.groupId == activeGroup.id }.sortedByDescending { it.date }
    }
    val summary = remember(activeGroup, groupExpenses) {
        activeGroup?.let { SplitEngine.summarizeGroup(it, groupExpenses) }
    }
    val upiByPerson = remember(activeGroup, upiRefreshKey) {
        if (activeGroup == null) emptyMap()
        else SplitUpiPrefs.getUpiMap(context, activeGroup.id, activeGroup.participants)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header actions & group switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    AppStrings.tr("bill_split", lang),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                FilledTonalButton(
                    onClick = { showNewGroup = true },
                    shape = CircleShape,
                    modifier = Modifier.testTag("split_new_group_btn"),
                ) {
                    Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(AppStrings.tr("add_group", lang))
                }
            }
        }

        if (state.splitGroups.isEmpty()) {
            item {
                SffCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            if (lang == "hi") "कोई स्प्लिट ग्रुप या टूर नहीं है" else "Split Family Bills or Group Tours",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (lang == "hi") "गोवा टूर, दोस्तों का डिनर, या परिवार के साझा खर्च जोड़ें — ऐप अपने-आप बताएगा कि किसे किसे कितना देना है।"
                            else "Create a Family Split or a Trip/Tour group (e.g. Goa Trip). Track who paid and automatically calculate the fewest settlements.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { showNewGroup = true },
                            shape = CircleShape,
                            modifier = Modifier.testTag("split_create_first_group_btn"),
                        ) {
                            Text(if (lang == "hi") "पहला ग्रुप बनाएं" else "Create First Group")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
            return@LazyColumn
        }

        // Group selector chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.splitGroups, key = { it.id }) { g ->
                    val isSel = activeGroup?.id == g.id
                    val icon = when (g.kind) {
                        "tour" -> Icons.Default.Flight
                        "family" -> Icons.Default.Home
                        "roommates" -> Icons.Default.Apartment
                        else -> Icons.Default.Celebration
                    }
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedGroupId = g.id },
                        shape = CircleShape,
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(g.name, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("split_group_chip_${g.id}"),
                    )
                }
            }
        }

        if (activeGroup != null && summary != null) {
            // Hero Summary Card
            item {
                val heroBrush = Brush.linearGradient(listOf(extras.heroStart, extras.heroMid, extras.heroEnd))
                Surface(
                    shape = RoundedCornerShape(extras.cardCornerRadius),
                    modifier = Modifier.fillMaxWidth().testTag("split_hero_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(heroBrush)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    activeGroup.name.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.heroSubText,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "${activeGroup.participants.size} ${if (lang == "hi") "सदस्य" else "members"} • ${activeGroup.kind.replaceFirstChar { it.uppercase() }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.heroSubText,
                                )
                            }
                            IconButton(
                                onClick = { showShareLangDialog = true },
                                modifier = Modifier.testTag("split_share_btn"),
                            ) {
                                Icon(Icons.Default.Share, contentDescription = AppStrings.tr("share_summary", lang), tint = extras.heroText)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column {
                                Text(if (lang == "hi") "कुल ग्रुप खर्च" else "Total Group Spend", style = MaterialTheme.typography.labelSmall, color = extras.heroSubText)
                                MoneyText(summary.totalSpendPaise, hide, color = extras.heroText, fontSizeSp = 28f, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(if (lang == "hi") "प्रति व्यक्ति औसत" else "Avg / Person", style = MaterialTheme.typography.labelSmall, color = extras.heroSubText)
                                MoneyText(summary.perPersonAvgPaise, hide, color = extras.heroText, fontSizeSp = 17f, fontWeight = FontWeight.SemiBold, compact = true)
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { editingExpense = null; showAddExpense = true },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = extras.heroText, contentColor = extras.heroStart),
                                modifier = Modifier.weight(1f).testTag("split_add_expense_btn"),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (lang == "hi") "बिल जोड़ें" else "Add Bill", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val firstP = activeGroup.participants.firstOrNull().orEmpty()
                                    val share = summary.shareByPerson[firstP] ?: summary.perPersonAvgPaise
                                    if (share > 0L) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPostShareToLedger(
                                            TxRecord(
                                                id = "split_tx_${UUID.randomUUID().toString().take(8)}",
                                                date = LocalDate.now().toString(),
                                                type = TxType.EXPENSE.key,
                                                amountPaise = share,
                                                category = if (activeGroup.kind == "tour") "Travel" else "Dining & Food",
                                                description = "${activeGroup.name} (My Share)",
                                                memberId = state.members.firstOrNull()?.id.orEmpty(),
                                                paymentMethod = "UPI",
                                                tags = activeGroup.name.replace(" ", ""),
                                            )
                                        )
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = extras.heroText),
                                modifier = Modifier.weight(1f).testTag("split_post_ledger_btn"),
                            ) {
                                Text(if (lang == "hi") "खाते में जोड़ें" else "Log My Share", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Minimal Settlements Card ("Who Pays Whom")
            item {
                SffCard(modifier = Modifier.testTag("split_settlements_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (lang == "hi") "सबसे आसान हिसाब चुकौती" else "Who Pays Whom",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        AssistChip(
                            onClick = { showEditUpiDialog = true },
                            label = {
                                Text(
                                    if (upiByPerson.isEmpty()) "UPI IDs"
                                    else "UPI (${upiByPerson.size})",
                                    maxLines = 1,
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            shape = CircleShape,
                            modifier = Modifier.testTag("split_edit_upi_btn"),
                        )
                        TextButton(onClick = { onDeleteGroup(activeGroup.id) }) {
                            Text(if (lang == "hi") "हटाएं" else "Delete", color = extras.alert)
                        }
                    }

                    if (summary.settlements.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = extras.positive)
                            Text(
                                if (lang == "hi") "सबका हिसाब बराबर है!" else "Everyone is all settled up!",
                                color = extras.positive,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } else {
                        summary.settlements.forEachIndexed { idx, s ->
                            val payeeUpi = upiByPerson[s.to].orEmpty()
                            val hasValidUpi = SplitUpiPrefs.isValidUpiId(payeeUpi)
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "${s.from}  →  ${s.to}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            if (hasValidUpi) payeeUpi
                                            else if (lang == "hi") "${s.from} को ${s.to} को देना है"
                                            else "${s.from} pays ${s.to}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    MoneyText(s.amountPaise, hide, color = extras.alert, fontSizeSp = 15f, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (hasValidUpi) {
                                        OutlinedButton(
                                            onClick = {
                                                val uri = SplitUpiPrefs.buildUpiPayUri(payeeUpi, s.to, s.amountPaise, "${activeGroup.name} split")
                                                launchUpiPayIntent(context, uri, lang == "hi")
                                            },
                                            shape = CircleShape,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("split_pay_upi_btn_$idx"),
                                        ) {
                                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (lang == "hi") "UPI पे" else "Pay UPI", maxLines = 1)
                                        }
                                        IconButton(
                                            onClick = { qrTarget = Triple(s.to, payeeUpi, s.amountPaise) },
                                            modifier = Modifier.testTag("split_qr_btn_$idx"),
                                        ) {
                                            Icon(Icons.Default.QrCode2, contentDescription = "Show UPI QR code", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    } else {
                                        TextButton(
                                            onClick = { showEditUpiDialog = true },
                                            modifier = Modifier.testTag("split_add_upi_inline_$idx"),
                                        ) {
                                            Text(if (lang == "hi") "+ UPI" else "+ UPI", maxLines = 1)
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onSaveExpense(
                                                SplitExpense(
                                                    id = "set_${UUID.randomUUID().toString().take(8)}",
                                                    groupId = activeGroup.id,
                                                    title = "Settled: ${s.from} → ${s.to}",
                                                    amountPaise = s.amountPaise,
                                                    paidBy = s.from,
                                                    splitMode = "equal",
                                                    participantsCsv = s.to,
                                                    category = "Internal Transfer",
                                                    date = LocalDate.now().toString(),
                                                    isSettlement = true,
                                                )
                                            )
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("settle_btn_$idx"),
                                    ) {
                                        Text(AppStrings.tr("settle_up", lang), maxLines = 1)
                                    }
                                }
                            }
                            if (idx < summary.settlements.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }

                    // Per-person Net Balances
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (lang == "hi") "सदस्य वार बैलेंस" else "Member Balances",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    summary.netBalanceByPerson.forEach { (person, net) ->
                        val color = when {
                            net > 1L -> extras.positive
                            net < -1L -> extras.alert
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(person, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Paid ${Money.formatINRCompact(summary.paidByPerson[person] ?: 0L, hide)} • Share ${Money.formatINRCompact(summary.shareByPerson[person] ?: 0L, hide)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                when {
                                    hide -> Money.MASKED
                                    net > 1L -> "+${Money.formatINRCompact(net, false)}"
                                    net < -1L -> "-${Money.formatINRCompact(abs(net), false)}"
                                    else -> "₹0"
                                },
                                color = color,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            // Group Expenses List
            item {
                Text(
                    if (lang == "hi") "ग्रुप खर्च (${groupExpenses.size})" else "Group Expenses (${groupExpenses.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (groupExpenses.isEmpty()) {
                item {
                    EmptyHint(
                        message = if (lang == "hi") "पहला खर्च जोड़ने के लिए 'बिल जोड़ें' दबाएं।" else "Tap 'Add Bill' to record the first shared expense.",
                        iconRes = com.example.R.drawable.ic_empty_splits,
                    )
                }
            } else {
                items(groupExpenses, key = { it.id }) { exp ->
                    SffCard(contentPadding = 14.dp) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            CategoryIconBadge(if (exp.isSettlement) "Internal Transfer" else exp.category, size = 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (exp.isSettlement) "${DateDisplayFormat.toDisplay(exp.date)} • Settlement"
                                    else "${DateDisplayFormat.toDisplay(exp.date)} • Paid by ${exp.paidBy} • ${exp.splitMode.replaceFirstChar { it.uppercase() }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            MoneyText(
                                exp.amountPaise,
                                hide,
                                color = if (exp.isSettlement) extras.positive else MaterialTheme.colorScheme.onSurface,
                                fontSizeSp = 15f,
                                fontWeight = FontWeight.Bold,
                            )
                            if (!exp.isSettlement) {
                                IconButton(
                                    onClick = { editingExpense = exp; showAddExpense = true },
                                    modifier = Modifier.testTag("edit_split_exp_btn_${exp.id}"),
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit expense", modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { onDeleteExpense(exp.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }

    // Create New Group Dialog
    if (showNewGroup) {
        var name by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf("tour") }
        var participantsText by remember {
            mutableStateOf(state.members.joinToString(", ") { it.name.substringBefore(" ") })
        }
        SffFormDialog(
            onDismissRequest = { showNewGroup = false },
            title = { Text(if (lang == "hi") "नया बिल स्प्लिट ग्रुप / टूर" else "New Split Group / Tour") },
            confirmButton = {
                Button(
                    enabled = name.trim().isNotBlank() && participantsText.split(",").count { it.trim().isNotBlank() } >= 2,
                    onClick = {
                        val g = SplitGroup(
                            id = "sg_${UUID.randomUUID().toString().take(8)}",
                            name = name.trim(),
                            kind = kind,
                            participantsCsv = participantsText.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString(", "),
                        )
                        onSaveGroup(g)
                        selectedGroupId = g.id
                        showNewGroup = false
                    },
                    modifier = Modifier.testTag("split_save_group_btn"),
                ) { Text(AppStrings.tr("save", lang)) }
            },
            dismissButton = { TextButton(onClick = { showNewGroup = false }) { Text(AppStrings.tr("cancel", lang)) } },
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(if (lang == "hi") "नाम (जैसे: गोवा टूर 2026)" else "Name (e.g. Goa Trip 2026)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("split_group_name_input"),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("tour" to "Tour/Trip", "family" to "Family", "roommates" to "Flat", "event" to "Event").forEach { (k, lbl) ->
                    FilterChip(
                        selected = kind == k,
                        onClick = {
                            kind = k
                            if (k == "family") {
                                participantsText = state.members.joinToString(", ") { it.name.substringBefore(" ") }
                            }
                        },
                        label = { Text(lbl) },
                        shape = CircleShape,
                    )
                }
            }
            OutlinedTextField(
                value = participantsText,
                onValueChange = { participantsText = it },
                label = { Text(if (lang == "hi") "सदस्य (कॉमा से अलग लिखें)" else "Members (comma separated)") },
                placeholder = { Text("Rahul, Priya, Aman, Neha") },
                modifier = Modifier.fillMaxWidth().testTag("split_group_members_input"),
            )
        }
    }

    // Add / Edit Split Expense Dialog (keyboard-safe with pinned actions & wrapped member chips)
    if (showAddExpense && activeGroup != null) {
        val editing = editingExpense
        val allParticipants = activeGroup.participants
        var title by remember(editing?.id) { mutableStateOf(editing?.title.orEmpty()) }
        var amountText by remember(editing?.id) {
            mutableStateOf(
                editing?.amountPaise?.takeIf { it > 0L }?.let { AmountCalculator.formatEditableRupees(it) }.orEmpty()
            )
        }
        var paidBy by remember(editing?.id) {
            mutableStateOf(editing?.paidBy?.takeIf { it in allParticipants } ?: allParticipants.firstOrNull().orEmpty())
        }
        var splitMode by remember(editing?.id) { mutableStateOf(editing?.splitMode ?: "equal") } // equal | custom | percent
        var category by remember(editing?.id) {
            mutableStateOf(editing?.category ?: if (activeGroup.kind == "tour") "Travel" else "Dining & Food")
        }
        var includedSet by remember(editing?.id) {
            val fromExp = editing?.participantsCsv?.split(",")?.map { it.trim() }?.filter { it in allParticipants }?.toSet()
            mutableStateOf(if (!fromExp.isNullOrEmpty()) fromExp else allParticipants.toSet())
        }
        val customValues = remember(editing?.id) {
            mutableStateMapOf<String, String>().apply {
                if (editing != null && editing.splitsSpec.isNotBlank()) {
                    SplitEngine.parseSplitsSpec(editing.splitsSpec).forEach { (k, v) ->
                        put(k, if (v % 1.0 == 0.0) "%.0f".format(v) else "%.2f".format(v))
                    }
                }
            }
        }
        val paise = Money.parseRupeesToPaise(amountText)
        val assignedCustom = includedSet.sumOf { p ->
            if (splitMode == "percent") (customValues[p]?.toDoubleOrNull() ?: 0.0)
            else (Money.parseRupeesToPaise(customValues[p].orEmpty()) / 100.0)
        }
        val targetCustom = if (splitMode == "percent") 100.0 else (paise / 100.0)
        val diffCustom = targetCustom - assignedCustom

        SffFormDialog(
            onDismissRequest = { showAddExpense = false; editingExpense = null },
            title = {
                Text(
                    if (editing == null) {
                        if (lang == "hi") "साझा बिल जोड़ें" else "Add Shared Expense"
                    } else {
                        if (lang == "hi") "साझा बिल बदलें" else "Edit Shared Expense"
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = title.trim().isNotBlank() && paise > 0L && includedSet.isNotEmpty(),
                    onClick = {
                        val spec = if (splitMode == "equal") "" else {
                            SplitEngine.formatSplitsSpec(
                                includedSet.associateWith { p -> customValues[p]?.toDoubleOrNull() ?: 0.0 }
                            )
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSaveExpense(
                            SplitExpense(
                                id = editing?.id ?: "se_${UUID.randomUUID().toString().take(8)}",
                                groupId = activeGroup.id,
                                title = title.trim(),
                                amountPaise = paise,
                                paidBy = paidBy.ifBlank { allParticipants.first() },
                                splitMode = splitMode,
                                splitsSpec = spec,
                                participantsCsv = includedSet.joinToString(", "),
                                category = category,
                                date = editing?.date ?: LocalDate.now().toString(),
                            )
                        )
                        showAddExpense = false
                        editingExpense = null
                    },
                    modifier = Modifier.testTag("split_save_expense_btn"),
                ) { Text(AppStrings.tr("save", lang)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddExpense = false; editingExpense = null }) {
                    Text(AppStrings.tr("cancel", lang))
                }
            },
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(if (lang == "hi") "विवरण (जैसे: होटल बुकिंग)" else "Title (e.g. Hotel Booking)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("split_exp_title_input"),
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("split_exp_amount_input"),
            )

            Text(if (lang == "hi") "किसने भुगतान किया?" else "Paid By", style = MaterialTheme.typography.labelSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                allParticipants.forEach { p ->
                    FilterChip(
                        selected = paidBy == p,
                        onClick = { paidBy = p },
                        label = { Text(p) },
                        shape = CircleShape,
                    )
                }
            }

            Text(if (lang == "hi") "विभाजन प्रकार" else "Split Mode", style = MaterialTheme.typography.labelSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                listOf("equal" to "Equal", "custom" to "Custom ₹", "percent" to "Percent %").forEach { (k, lbl) ->
                    FilterChip(
                        selected = splitMode == k,
                        onClick = { splitMode = k },
                        label = { Text(lbl) },
                        shape = CircleShape,
                    )
                }
            }

            Text(if (lang == "hi") "कौन शामिल है?" else "Split Between", style = MaterialTheme.typography.labelSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                allParticipants.forEach { p ->
                    val on = p in includedSet
                    FilterChip(
                        selected = on,
                        onClick = {
                            includedSet = if (on && includedSet.size > 1) includedSet - p else includedSet + p
                        },
                        label = { Text(p) },
                        shape = CircleShape,
                    )
                }
            }

            AnimatedVisibility(visible = splitMode != "equal") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isBalanced = abs(diffCustom) < 0.05 && (splitMode == "percent" || paise > 0L)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isBalanced) extras.positive.copy(alpha = 0.14f) else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (isBalanced) extras.positive else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth().testTag("split_balance_status"),
                    ) {
                        val statusText = if (splitMode == "percent") {
                            if (isBalanced) "Total assigned: 100% ✓"
                            else "Assigned: ${"%.1f".format(assignedCustom)}% • Left: ${"%.1f".format(diffCustom)}%"
                        } else {
                            if (isBalanced) "Assigned: ${Money.formatINR(paise, false)} ✓"
                            else "Assigned: ₹${"%.0f".format(assignedCustom)} / ₹${"%.0f".format(targetCustom)} (Left: ₹${"%.0f".format(diffCustom)})"
                        }
                        Text(
                            statusText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    allParticipants.filter { it in includedSet }.forEach { p ->
                        OutlinedTextField(
                            value = customValues[p] ?: "",
                            onValueChange = { customValues[p] = it },
                            label = { Text("$p (${if (splitMode == "percent") "%" else "₹"})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("split_custom_input_$p"),
                        )
                    }
                }
            }

            Text(if (lang == "hi") "श्रेणी" else "Category", style = MaterialTheme.typography.labelSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                listOf("Travel", "Dining & Food", "Groceries", "Transport & Fuel", "Entertainment", "Other").forEach { c ->
                    FilterChip(
                        selected = category == c,
                        onClick = { category = c },
                        label = { Text(AppStrings.categoryLabel(c, lang)) },
                        shape = CircleShape,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (showShareLangDialog && activeGroup != null && summary != null) {
        fun launchShare(shareLang: String) {
            val text = SplitEngine.buildShareSummaryText(activeGroup, summary, hide, shareLang, upiByPerson)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TEXT, text)
                type = "text/plain"
            }
            val chooserTitle = if (shareLang == "hi") "बिल स्प्लिट सारांश साझा करें" else "Share Split Summary"
            context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
            showShareLangDialog = false
        }
        AlertDialog(
            onDismissRequest = { showShareLangDialog = false },
            title = { Text(if (lang == "hi") "शेयर भाषा चुनें" else "Choose Share Language") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (lang == "hi") "ग्रुप टूर / बिल स्प्लिट सारांश किस भाषा में भेजना है?"
                        else "Send this Trip / Bill Split summary in English or Hindi:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { launchShare("en") },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("split_share_en_btn"),
                    ) {
                        Text("Share in English")
                    }
                    OutlinedButton(
                        onClick = { launchShare("hi") },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("split_share_hi_btn"),
                    ) {
                        Text("हिन्दी में साझा करें (Hindi)")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showShareLangDialog = false }) { Text(AppStrings.tr("cancel", lang)) }
            },
        )
    }

    if (showEditUpiDialog && activeGroup != null) {
        val draftMap = remember(activeGroup.id, upiRefreshKey) {
            mutableStateMapOf<String, String>().apply {
                activeGroup.participants.forEach { p -> put(p, upiByPerson[p].orEmpty()) }
            }
        }
        SffFormDialog(
            onDismissRequest = { showEditUpiDialog = false },
            title = { Text(if (lang == "hi") "सदस्य UPI IDs" else "Member UPI IDs", fontWeight = FontWeight.Bold) },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = draftMap.toMap().filterValues { it.isBlank() || SplitUpiPrefs.isValidUpiId(it) }
                        SplitUpiPrefs.saveUpiMap(context, activeGroup.id, cleaned)
                        upiRefreshKey += 1
                        showEditUpiDialog = false
                    },
                    modifier = Modifier.testTag("split_upi_save_btn"),
                ) {
                    Text(AppStrings.tr("save", lang))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditUpiDialog = false }) { Text(AppStrings.tr("cancel", lang)) }
            },
        ) {
            Text(
                if (lang == "hi") "वैकल्पिक — शेयर और QR में सीधा UPI लिंक जुड़ जाएगा।"
                else "Optional — adds direct Pay UPI links & QR codes to settlements.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            activeGroup.participants.forEach { person ->
                val valStr = draftMap[person].orEmpty()
                val isBad = valStr.isNotBlank() && !SplitUpiPrefs.isValidUpiId(valStr)
                OutlinedTextField(
                    value = valStr,
                    onValueChange = { draftMap[person] = it },
                    label = { Text(person) },
                    placeholder = { Text("name@upi") },
                    isError = isBad,
                    supportingText = if (isBad) {
                        { Text(if (lang == "hi") "मान्य UPI ID लिखें (जैसे abc@okaxis)" else "Enter valid UPI ID (e.g. name@okaxis)") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("split_upi_input_$person"),
                )
            }
        }
    }

    qrTarget?.let { (payee, upiId, amtPaise) ->
        UpiQrDialog(
            payeeName = payee,
            upiId = upiId,
            amountPaise = amtPaise,
            note = "${activeGroup?.name ?: "Trip"} split",
            hideAmounts = hide,
            language = lang,
            onDismiss = { qrTarget = null },
        )
    }
}
