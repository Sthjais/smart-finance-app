package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AppStrings
import com.example.domain.TxRecord
import com.example.domain.VoiceCommandParser
import com.example.service.BiometricHelper
import com.example.ui.FinanceViewModel
import com.example.ui.MainTab
import com.example.ui.MoreScreen
import com.example.ui.components.AppLockScreen
import com.example.ui.modals.GlobalSearchDialog
import com.example.ui.modals.MonthlyClosingDialog
import com.example.ui.modals.ReceiptScanModal
import com.example.ui.modals.StatementImportModal
import com.example.ui.modals.TransactionModal
import com.example.ui.screens.*
import com.example.ui.screens.more.*
import com.example.ui.theme.SmartFamilyFinanceTheme
import com.example.widget.SafeSpendWidgetProvider

class MainActivity : FragmentActivity() {
    private val viewModel: FinanceViewModel by viewModels()
    private val quickAddTrigger = mutableIntStateOf(0)
    private val voiceAddTrigger = mutableIntStateOf(0)
    private val scanReceiptTrigger = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleWidgetIntent(intent)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val tab by viewModel.selectedTab.collectAsStateWithLifecycle()
            val moreScreen by viewModel.moreScreen.collectAsStateWithLifecycle()
            val activeMonth by viewModel.activeMonth.collectAsStateWithLifecycle()
            val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
            val isSyncing by viewModel.isSyncingMarkets.collectAsStateWithLifecycle()
            val banner by viewModel.banner.collectAsStateWithLifecycle()
            val pendingMember by viewModel.pendingMemberUnlock.collectAsStateWithLifecycle()
            val unlockedMemberIds by viewModel.unlockedMemberIds.collectAsStateWithLifecycle()
            val pendingCategoryFilter by viewModel.pendingCategoryFilter.collectAsStateWithLifecycle()
            val needsOnboarding by viewModel.needsOnboarding.collectAsStateWithLifecycle()
            val quickAddCount by quickAddTrigger
            val voiceAddCount by voiceAddTrigger
            val scanReceiptCount by scanReceiptTrigger

            var previewPalette by remember { mutableStateOf<String?>(null) }
            var previewDark by remember { mutableStateOf<Boolean?>(null) }

            val systemDark = isSystemInDarkTheme()
            val effectivePalette = if (needsOnboarding == true) (previewPalette ?: state.settings.themePalette) else state.settings.themePalette
            val darkTheme = if (needsOnboarding == true && previewDark != null) {
                previewDark!!
            } else if (state.settings.useSystemTheme) systemDark else state.settings.darkMode
            val bioAvailable = state.settings.biometricEnabled && BiometricHelper.canAuthenticate(this)

            SmartFamilyFinanceTheme(
                darkTheme = darkTheme,
                paletteId = effectivePalette,
                fontScale = state.settings.fontScale,
            ) {
                when {
                    needsOnboarding == null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    needsOnboarding == true -> {
                        val onboardSnack = remember { SnackbarHostState() }
                        LaunchedEffect(banner?.message) {
                            val msg = banner?.message
                            if (!msg.isNullOrBlank()) {
                                onboardSnack.showSnackbar(msg)
                                viewModel.clearBanner()
                            }
                        }
                        Scaffold(snackbarHost = { SnackbarHost(onboardSnack) }) { pad ->
                            Box(Modifier.fillMaxSize().padding(pad)) {
                                OnboardingScreen(
                                    onStartBlank = { name, inc, open, lang, pal, dk ->
                                        previewPalette = null
                                        previewDark = null
                                        viewModel.completeBlankOnboarding(name, inc, open, lang, pal, dk)
                                    },
                                    onLoadSampleData = {
                                        previewPalette = null
                                        previewDark = null
                                        viewModel.completeSampleOnboarding()
                                    },
                                    onRestorePlainOrEncrypted = { uri, pass ->
                                        previewPalette = null
                                        previewDark = null
                                        viewModel.restoreFromOnboarding(this@MainActivity, uri, pass)
                                    },
                                    onPreviewTheme = { pal, dk ->
                                        previewPalette = pal
                                        previewDark = dk
                                    },
                                )
                            }
                        }
                    }
                    isLocked -> {
                        AppLockScreen(
                            language = state.settings.language,
                            biometricAvailable = bioAvailable,
                            onRequestBiometric = {
                                BiometricHelper.promptUnlock(
                                    activity = this,
                                    onSuccess = viewModel::unlockWithBiometric,
                                    onError = {},
                                )
                            },
                            onSubmitPin = { viewModel.unlockWithPin(it) },
                        )
                    }
                    else -> {
                        SmartFamilyFinanceShell(
                            viewModel = viewModel,
                            state = state,
                            tab = tab,
                            moreScreen = moreScreen,
                            activeMonth = activeMonth,
                            isSyncing = isSyncing,
                            darkTheme = darkTheme,
                            bannerMessage = banner?.message,
                            quickAddCount = quickAddCount,
                            voiceAddCount = voiceAddCount,
                            scanReceiptCount = scanReceiptCount,
                            unlockedMemberIds = unlockedMemberIds,
                            pendingCategoryFilter = pendingCategoryFilter,
                        )
                    }
                }

                pendingMember?.let { member ->
                    var memberPin by remember(member.id) { mutableStateOf("") }
                    var pinErr by remember(member.id) { mutableStateOf(false) }
                    AlertDialog(
                        onDismissRequest = viewModel::dismissMemberPinDialog,
                        title = { Text("Unlock ${member.name.substringBefore(" ")}") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Enter this member's 4-digit private PIN to view their profile.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = memberPin,
                                    onValueChange = {
                                        if (it.length <= 4) {
                                            memberPin = it.filter(Char::isDigit)
                                            pinErr = false
                                        }
                                    },
                                    label = { Text("4-digit Member PIN") },
                                    isError = pinErr,
                                    supportingText = if (pinErr) {
                                        { Text("Incorrect PIN, please try again.") }
                                    } else null,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("member_pin_input"),
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                enabled = memberPin.length == 4,
                                onClick = {
                                    if (!viewModel.confirmMemberPin(memberPin)) {
                                        pinErr = true
                                        memberPin = ""
                                    }
                                },
                                modifier = Modifier.testTag("member_pin_confirm_btn"),
                            ) {
                                Text("Unlock")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = viewModel::dismissMemberPinDialog) { Text("Cancel") }
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(SafeSpendWidgetProvider.EXTRA_QUICK_ADD, false)) {
            intent.removeExtra(SafeSpendWidgetProvider.EXTRA_QUICK_ADD)
            quickAddTrigger.intValue += 1
        }
        when (intent.action) {
            "com.aistudio.smartfamilyfinance.ACTION_QUICK_ADD" -> {
                intent.action = null
                quickAddTrigger.intValue += 1
            }
            "com.aistudio.smartfamilyfinance.ACTION_VOICE_ADD" -> {
                intent.action = null
                voiceAddTrigger.intValue += 1
            }
            "com.aistudio.smartfamilyfinance.ACTION_SCAN_RECEIPT" -> {
                intent.action = null
                scanReceiptTrigger.intValue += 1
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onAppBackgrounded()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}

private data class TabMeta(val tab: MainTab, val labelKey: String, val iconSelected: ImageVector, val iconUnselected: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartFamilyFinanceShell(
    viewModel: FinanceViewModel,
    state: com.example.domain.HouseholdState,
    tab: MainTab,
    moreScreen: MoreScreen,
    activeMonth: String,
    isSyncing: Boolean,
    darkTheme: Boolean,
    bannerMessage: String?,
    quickAddCount: Int,
    voiceAddCount: Int,
    scanReceiptCount: Int,
    unlockedMemberIds: Set<String>,
    pendingCategoryFilter: String?,
) {
    val context = LocalContext.current
    val lang = state.settings.language
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoQueue = remember { mutableStateListOf<TxRecord>() }
    var undoJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    var showTxModal by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TxRecord?>(null) }
    var showReceiptScan by remember { mutableStateOf(false) }
    var showSmsImport by remember { mutableStateOf(false) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var closingLeftoverPaise by remember { mutableStateOf<Long?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            val memberId = state.settings.selectedMemberId ?: state.members.firstOrNull()?.id.orEmpty()
            val parsed = VoiceCommandParser.parse(spoken, memberId)
            if (parsed != null) {
                editingTx = parsed
                showTxModal = true
            } else if (spoken.isNotBlank()) {
                editingTx = null
                showTxModal = true
            }
        }
    }

    fun launchVoiceExpense() {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (lang == "hi") "hi-IN" else "en-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    if (lang == "hi") "बोलें: \"चाय 20 रुपये UPI\" या \"सब्जी 180\""
                    else "Say e.g. \"Chai 20 rupey UPI\" or \"Spent 450 on groceries\""
                )
            }
            voiceLauncher.launch(intent)
        }.onFailure {
            editingTx = null
            showTxModal = true
        }
    }

    LaunchedEffect(quickAddCount) {
        if (quickAddCount > 0) {
            editingTx = null
            showTxModal = true
        }
    }

    LaunchedEffect(voiceAddCount) {
        if (voiceAddCount > 0) {
            launchVoiceExpense()
        }
    }

    LaunchedEffect(scanReceiptCount) {
        if (scanReceiptCount > 0) {
            showReceiptScan = true
        }
    }

    LaunchedEffect(bannerMessage) {
        if (!bannerMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(bannerMessage)
            viewModel.clearBanner()
        }
    }

    val isInsideMoreSub = tab == MainTab.MORE && moreScreen != MoreScreen.HUB
    BackHandler(enabled = isInsideMoreSub) { viewModel.backFromMoreScreen() }
    BackHandler(enabled = !isInsideMoreSub && tab != MainTab.HOME) { viewModel.selectTab(MainTab.HOME) }

    val showMarketsTab = state.settings.showMarketsTab
    LaunchedEffect(showMarketsTab, tab) {
        if (!showMarketsTab && tab == MainTab.MARKETS) {
            viewModel.openMoreScreen(MoreScreen.MARKETS)
        }
    }

    val tabs = remember(showMarketsTab) {
        buildList {
            add(TabMeta(MainTab.HOME, "tab_home", Icons.Filled.Home, Icons.Outlined.Home))
            add(TabMeta(MainTab.TRANSACTIONS, "tab_transactions", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong))
            add(TabMeta(MainTab.BUDGET, "tab_budget", Icons.Filled.PieChart, Icons.Outlined.PieChart))
            add(TabMeta(MainTab.SAVINGS, "tab_savings", Icons.Filled.Savings, Icons.Outlined.Savings))
            if (showMarketsTab) {
                add(TabMeta(MainTab.MARKETS, "tab_markets", Icons.Filled.ShowChart, Icons.Outlined.ShowChart))
            }
            add(TabMeta(MainTab.MORE, "tab_more", Icons.Filled.Apps, Icons.Outlined.Apps))
        }
    }

    val headerTitle = if (isInsideMoreSub) {
        when (moreScreen) {
            MoreScreen.FAMILY -> AppStrings.tr("family_mgmt", lang)
            MoreScreen.BILL_SPLIT -> AppStrings.tr("bill_split", lang)
            MoreScreen.DEBT -> AppStrings.tr("debt_loans", lang)
            MoreScreen.INVESTMENTS -> AppStrings.tr("investments", lang)
            MoreScreen.MARKETS -> AppStrings.tr("tab_markets", lang)
            MoreScreen.CALENDAR -> AppStrings.tr("bill_calendar", lang)
            MoreScreen.TAX_TRACKER -> AppStrings.tr("tax_tracker", lang)
            MoreScreen.CALCULATORS -> AppStrings.tr("calculators", lang)
            MoreScreen.FREEDOM -> AppStrings.tr("freedom_fire", lang)
            MoreScreen.INSIGHTS -> AppStrings.tr("insights", lang)
            MoreScreen.REPORTS_EXPORT -> AppStrings.tr("reports_export", lang)
            MoreScreen.USER_GUIDE -> AppStrings.tr("user_guide", lang)
            MoreScreen.SETTINGS -> AppStrings.tr("settings_privacy", lang)
            MoreScreen.HUB -> AppStrings.tr("more_hub", lang)
        }
    } else AppStrings.tr("app_title", lang)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            headerTitle,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        if (isInsideMoreSub) {
                            IconButton(onClick = { viewModel.backFromMoreScreen() }, modifier = Modifier.testTag("back_btn")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showGlobalSearch = true },
                            modifier = Modifier.testTag("global_search_btn"),
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "Global search",
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleHideAmounts() },
                            modifier = Modifier.testTag("privacy_toggle_btn"),
                        ) {
                            Icon(
                                if (state.settings.hideAmounts) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle amount privacy mask",
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleDarkMode(!darkTheme) },
                            modifier = Modifier.testTag("theme_toggle_btn"),
                        ) {
                            Icon(
                                if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle dark mode",
                            )
                        }
                    },
                )
            },
            floatingActionButton = {
                if (tab == MainTab.HOME || tab == MainTab.TRANSACTIONS) {
                    ExtendedFloatingActionButton(
                        onClick = { editingTx = null; showTxModal = true },
                        icon = { Icon(Icons.Default.Add, contentDescription = "Add expense") },
                        text = { Text(AppStrings.tr("add_expense_short", lang), fontWeight = FontWeight.Bold) },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_tx"),
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        tabs.forEach { meta ->
                            val selected = tab == meta.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(meta.tab) },
                                icon = {
                                    Icon(
                                        if (selected) meta.iconSelected else meta.iconUnselected,
                                        contentDescription = AppStrings.tr(meta.labelKey, lang),
                                    )
                                },
                                label = {
                                    Text(
                                        AppStrings.tr(meta.labelKey, lang),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                alwaysShowLabel = true,
                                modifier = Modifier.testTag("nav_tab_${meta.tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        tabs.forEach { meta ->
                            val selected = tab == meta.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(meta.tab) },
                                icon = { Icon(if (selected) meta.iconSelected else meta.iconUnselected, null) },
                                label = { Text(AppStrings.tr(meta.labelKey, lang)) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AnimatedContent(
                        targetState = tab to moreScreen,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 16 })
                                .togetherWith(fadeOut(tween(140)))
                        },
                        label = "screen_transition",
                    ) { (currentTab, currentMore) ->
                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                state = state,
                                activeMonth = activeMonth,
                                unlockedMemberIds = unlockedMemberIds,
                                onLockMemberBack = viewModel::lockMemberBack,
                                onShiftMonth = viewModel::shiftMonth,
                                onSelectMember = viewModel::selectMemberFilter,
                                onSyncRecurring = viewModel::syncRecurringForActiveMonth,
                                onAddTx = { editingTx = null; showTxModal = true },
                                onVoiceAdd = { launchVoiceExpense() },
                                onScanReceipt = { showReceiptScan = true },
                                onImportSms = { showSmsImport = true },
                                onOpenCalendar = { viewModel.openMoreScreen(MoreScreen.CALENDAR) },
                                onOpenBudget = { viewModel.selectTab(MainTab.BUDGET) },
                                onOpenSavings = { viewModel.selectTab(MainTab.SAVINGS) },
                                onOpenLedger = { viewModel.selectTab(MainTab.TRANSACTIONS) },
                                onOpenLedgerCategory = viewModel::openLedgerWithCategory,
                                onOpenMore = viewModel::openMoreScreen,
                                onEditTx = { editingTx = it; showTxModal = true },
                                onQuickRepeatTx = viewModel::repeatTransactionToday,
                                onOpenMonthlyClosing = { surplus -> closingLeftoverPaise = surplus },
                                onLogClipboardTx = { prefill ->
                                    editingTx = prefill
                                    showTxModal = true
                                },
                            )
                            MainTab.TRANSACTIONS -> TransactionsScreen(
                                state = state,
                                activeMonth = activeMonth,
                                onEditTx = { editingTx = it; showTxModal = true },
                                onDeleteTxWithUndo = { tx ->
                                    viewModel.deleteTransaction(tx.id)
                                    undoQueue.add(tx)
                                    undoJob?.cancel()
                                    undoJob = scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        while (undoQueue.isNotEmpty()) {
                                            val msg = if (undoQueue.size == 1) {
                                                AppStrings.tr("deleted_tx", lang)
                                            } else {
                                                if (lang == "hi") "${undoQueue.size} लेनदेन हटाए गए" else "${undoQueue.size} deleted"
                                            }
                                            val res = snackbarHostState.showSnackbar(
                                                message = msg,
                                                actionLabel = AppStrings.tr("undo", lang),
                                                duration = SnackbarDuration.Short,
                                            )
                                            if (res == SnackbarResult.ActionPerformed && undoQueue.isNotEmpty()) {
                                                val last = undoQueue.removeAt(undoQueue.lastIndex)
                                                viewModel.restoreTransaction(last)
                                            } else {
                                                undoQueue.clear()
                                            }
                                        }
                                    }
                                },
                                onDuplicateTx = viewModel::repeatTransactionToday,
                                onOpenReceiptScan = { showReceiptScan = true },
                                onOpenSmsImport = { showSmsImport = true },
                                initialCategoryFilter = pendingCategoryFilter,
                                onConsumeInitialCategoryFilter = viewModel::consumePendingCategoryFilter,
                            )
                            MainTab.BUDGET -> BudgetScreen(
                                state = state,
                                activeMonth = activeMonth,
                                onSelectStrategy = { id -> viewModel.updateSettings { it.copy(activeStrategyId = id) } },
                                onSavePlanningIncome = { p -> viewModel.updateSettings { it.copy(planningIncomeOverridePaise = p) } },
                                onSaveCategoryBudget = viewModel::saveCategoryBudget,
                            )
                            MainTab.SAVINGS -> SavingsScreen(
                                state = state,
                                onSaveGoal = viewModel::saveGoal,
                                onDeleteGoal = viewModel::deleteGoal,
                                onAddContribution = viewModel::addGoalContribution,
                            )
                            MainTab.MARKETS -> MarketsScreen(
                                state = state,
                                isSyncing = isSyncing,
                                onRefreshNow = { viewModel.refreshMarketsNow(silentOffline = false) },
                            )
                            MainTab.MORE -> when (currentMore) {
                                MoreScreen.HUB -> MoreHubScreen(
                                    language = lang,
                                    showMarketsTab = showMarketsTab,
                                    onOpen = viewModel::openMoreScreen,
                                )
                                MoreScreen.MARKETS -> MarketsScreen(
                                    state = state,
                                    isSyncing = isSyncing,
                                    onRefreshNow = { viewModel.refreshMarketsNow(silentOffline = false) },
                                )
                                MoreScreen.FAMILY -> FamilyManagementScreen(
                                    state = state,
                                    onSaveMember = viewModel::saveMember,
                                    onDeleteMember = viewModel::deleteMember,
                                    onExportSyncBundle = { viewModel.exportAndShare(context, "sync") },
                                    onImportSyncBundle = { uri -> viewModel.importSyncBundle(context, uri) },
                                )
                                MoreScreen.BILL_SPLIT -> BillSplitScreen(
                                    state = state,
                                    onSaveGroup = viewModel::saveSplitGroup,
                                    onDeleteGroup = viewModel::deleteSplitGroup,
                                    onSaveExpense = viewModel::saveSplitExpense,
                                    onDeleteExpense = viewModel::deleteSplitExpense,
                                    onPostShareToLedger = viewModel::saveTransaction,
                                )
                                MoreScreen.DEBT -> DebtManagerScreen(
                                    state = state,
                                    onSaveLoan = viewModel::saveLoan,
                                    onDeleteLoan = viewModel::deleteLoan,
                                    onPrepayLoan = viewModel::prepayLoan,
                                )
                                MoreScreen.INVESTMENTS -> InvestmentsScreen(
                                    state = state,
                                    onSaveInvestment = viewModel::saveInvestment,
                                    onDeleteInvestment = viewModel::deleteInvestment,
                                )
                                MoreScreen.CALENDAR -> CalendarScreen(
                                    state = state,
                                    onSaveBill = viewModel::saveBillDeadline,
                                    onMarkPaid = viewModel::markBillPaid,
                                    onDeleteBill = viewModel::deleteBillDeadline,
                                    onAddSubscriptionBill = viewModel::addSubscriptionToBillCalendar,
                                )
                                MoreScreen.TAX_TRACKER -> TaxTrackerScreen(state)
                                MoreScreen.CALCULATORS -> CalculatorsScreen(
                                    state = state,
                                    onSaveCalculation = viewModel::saveCalculation,
                                    onDeleteCalculation = viewModel::deleteCalculation,
                                )
                                MoreScreen.FREEDOM -> FreedomFireScreen(state)
                                MoreScreen.INSIGHTS -> InsightsScreen(state, activeMonth, viewModel::setInsightStatus)
                                MoreScreen.REPORTS_EXPORT -> ReportsExportScreen(state) { kind ->
                                    viewModel.exportAndShare(context, kind)
                                }
                                MoreScreen.USER_GUIDE -> UserGuideScreen()
                                MoreScreen.SETTINGS -> SettingsScreen(
                                    state = state,
                                    dbSizeKb = viewModel.databaseSizeKb(),
                                    onUpdateSettings = viewModel::updateSettings,
                                    onSelectThemePalette = viewModel::setThemePalette,
                                    onSetFontScale = viewModel::setFontScale,
                                    onAddCustomCategory = viewModel::saveCustomCategory,
                                    onDeleteCustomCategory = viewModel::deleteCustomCategory,
                                    onLockNow = viewModel::lockNow,
                                    onExportEncrypted = { pass -> viewModel.exportEncryptedBackup(context, pass) },
                                    onImportEncrypted = { uri, pass -> viewModel.importEncryptedBackup(context, uri, pass) },
                                    onPickBackupFolder = { uri -> viewModel.setBackupFolder(context, uri) },
                                    onRunAutoBackupNow = { viewModel.runAutoBackupNow(context) },
                                    onResetSampleData = viewModel::resetSampleData,
                                    onFreshStartWipe = viewModel::wipeAllDataFreshStart,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTxModal) {
        TransactionModal(
            members = state.members,
            customCategories = state.customCategories,
            initial = editingTx,
            language = lang,
            onAddCustomCategory = viewModel::saveCustomCategory,
            onDismiss = { showTxModal = false },
            onSave = { tx ->
                viewModel.saveTransaction(tx)
                showTxModal = false
            },
        )
    }

    if (showReceiptScan) {
        ReceiptScanModal(
            members = state.members,
            splitGroups = state.splitGroups,
            onDismiss = { showReceiptScan = false },
            onSave = { tx ->
                viewModel.saveTransaction(tx)
                showReceiptScan = false
            },
            onSendToSplitGroup = { exp ->
                viewModel.saveSplitExpense(exp)
                showReceiptScan = false
                viewModel.openMoreScreen(MoreScreen.BILL_SPLIT)
            },
        )
    }

    if (showSmsImport) {
        StatementImportModal(
            members = state.members,
            existingTransactions = state.transactions,
            hideAmounts = state.settings.hideAmounts,
            onDismiss = { showSmsImport = false },
            onImport = { rows, memId, src ->
                viewModel.saveImportedTransactions(rows, memId, src)
                showSmsImport = false
            },
        )
    }

    closingLeftoverPaise?.let { surplus ->
        val monthLabel = remember(activeMonth) {
            runCatching {
                val ym = java.time.YearMonth.parse(activeMonth)
                "${ym.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${ym.year}"
            }.getOrDefault(activeMonth)
        }
        MonthlyClosingDialog(
            monthLabel = monthLabel,
            yearMonth = activeMonth,
            leftoverPaise = surplus,
            goals = state.goals,
            hasLoans = state.loans.any { it.remainingPaise > 0L },
            hideAmounts = state.settings.hideAmounts,
            language = lang,
            onDismiss = { closingLeftoverPaise = null },
            onKeepInBank = {
                viewModel.markMonthClosed(activeMonth)
                closingLeftoverPaise = null
            },
            onEarmarkToGoal = { goal, amt ->
                viewModel.earmarkLeftoverToGoal(goal, amt, activeMonth)
                closingLeftoverPaise = null
            },
            onSweepToEmergency = { amt ->
                viewModel.sweepLeftoverToEmergency(amt, activeMonth)
                closingLeftoverPaise = null
            },
            onOpenLoanPrepay = {
                closingLeftoverPaise = null
                viewModel.openMoreScreen(MoreScreen.DEBT)
            },
        )
    }

    if (showGlobalSearch) {
        GlobalSearchDialog(
            state = state,
            onDismiss = { showGlobalSearch = false },
            onSelectHit = { hit ->
                showGlobalSearch = false
                when (hit.kind) {
                    com.example.domain.GlobalSearchKind.TRANSACTION -> {
                        editingTx = hit.txRef
                        showTxModal = true
                    }
                    com.example.domain.GlobalSearchKind.BILL -> viewModel.openMoreScreen(MoreScreen.CALENDAR)
                    com.example.domain.GlobalSearchKind.LOAN -> viewModel.openMoreScreen(MoreScreen.DEBT)
                    com.example.domain.GlobalSearchKind.GOAL -> viewModel.selectTab(MainTab.SAVINGS)
                    com.example.domain.GlobalSearchKind.SPLIT_EXPENSE -> viewModel.openMoreScreen(MoreScreen.BILL_SPLIT)
                }
            },
        )
    }
}
