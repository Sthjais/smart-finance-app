package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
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
import com.example.service.BiometricHelper
import com.example.ui.FinanceViewModel
import com.example.ui.MainTab
import com.example.ui.MoreScreen
import com.example.ui.components.AppLockScreen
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
            val quickAddCount by quickAddTrigger

            val systemDark = isSystemInDarkTheme()
            val darkTheme = if (state.settings.useSystemTheme) systemDark else state.settings.darkMode
            val bioAvailable = state.settings.biometricEnabled && BiometricHelper.canAuthenticate(this)

            SmartFamilyFinanceTheme(darkTheme = darkTheme) {
                if (isLocked) {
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
                } else {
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
                        unlockedMemberIds = unlockedMemberIds,
                    )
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
        if (intent?.getBooleanExtra(SafeSpendWidgetProvider.EXTRA_QUICK_ADD, false) == true) {
            intent.removeExtra(SafeSpendWidgetProvider.EXTRA_QUICK_ADD)
            quickAddTrigger.intValue += 1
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
    unlockedMemberIds: Set<String>,
) {
    val context = LocalContext.current
    val lang = state.settings.language
    val snackbarHostState = remember { SnackbarHostState() }

    var showTxModal by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TxRecord?>(null) }
    var showReceiptScan by remember { mutableStateOf(false) }
    var showSmsImport by remember { mutableStateOf(false) }

    LaunchedEffect(quickAddCount) {
        if (quickAddCount > 0) {
            editingTx = null
            showTxModal = true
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

    val tabs = remember {
        listOf(
            TabMeta(MainTab.HOME, "tab_home", Icons.Filled.Home, Icons.Outlined.Home),
            TabMeta(MainTab.TRANSACTIONS, "tab_transactions", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
            TabMeta(MainTab.BUDGET, "tab_budget", Icons.Filled.PieChart, Icons.Outlined.PieChart),
            TabMeta(MainTab.SAVINGS, "tab_savings", Icons.Filled.Savings, Icons.Outlined.Savings),
            TabMeta(MainTab.MARKETS, "tab_markets", Icons.Filled.ShowChart, Icons.Outlined.ShowChart),
            TabMeta(MainTab.MORE, "tab_more", Icons.Filled.Apps, Icons.Outlined.Apps),
        )
    }

    val headerTitle = if (isInsideMoreSub) {
        when (moreScreen) {
            MoreScreen.FAMILY -> AppStrings.tr("family_mgmt", lang)
            MoreScreen.DEBT -> AppStrings.tr("debt_loans", lang)
            MoreScreen.INVESTMENTS -> AppStrings.tr("investments", lang)
            MoreScreen.CALENDAR -> AppStrings.tr("bill_calendar", lang)
            MoreScreen.TAX_TRACKER -> AppStrings.tr("tax_tracker", lang)
            MoreScreen.CALCULATORS -> AppStrings.tr("calculators", lang)
            MoreScreen.FREEDOM -> AppStrings.tr("freedom_fire", lang)
            MoreScreen.INSIGHTS -> AppStrings.tr("insights", lang)
            MoreScreen.REPORTS_EXPORT -> AppStrings.tr("reports_export", lang)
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
                    FloatingActionButton(
                        onClick = { editingTx = null; showTxModal = true },
                        modifier = Modifier.testTag("fab_add_tx"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add transaction")
                    }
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
                    when (tab) {
                        MainTab.HOME -> HomeScreen(
                            state = state,
                            activeMonth = activeMonth,
                            unlockedMemberIds = unlockedMemberIds,
                            onLockMemberBack = viewModel::lockMemberBack,
                            onShiftMonth = viewModel::shiftMonth,
                            onSelectMember = viewModel::selectMemberFilter,
                            onSyncRecurring = viewModel::syncRecurringForActiveMonth,
                            onAddTx = { editingTx = null; showTxModal = true },
                            onScanReceipt = { showReceiptScan = true },
                            onImportSms = { showSmsImport = true },
                            onOpenCalendar = { viewModel.openMoreScreen(MoreScreen.CALENDAR) },
                            onOpenBudget = { viewModel.selectTab(MainTab.BUDGET) },
                            onOpenSavings = { viewModel.selectTab(MainTab.SAVINGS) },
                            onOpenLedger = { viewModel.selectTab(MainTab.TRANSACTIONS) },
                            onOpenMore = viewModel::openMoreScreen,
                            onEditTx = { editingTx = it; showTxModal = true },
                        )
                        MainTab.TRANSACTIONS -> TransactionsScreen(
                            state = state,
                            activeMonth = activeMonth,
                            onEditTx = { editingTx = it; showTxModal = true },
                            onDeleteTx = viewModel::deleteTransaction,
                            onOpenReceiptScan = { showReceiptScan = true },
                            onOpenSmsImport = { showSmsImport = true },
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
                        MainTab.MORE -> when (moreScreen) {
                            MoreScreen.HUB -> MoreHubScreen(lang, viewModel::openMoreScreen)
                            MoreScreen.FAMILY -> FamilyManagementScreen(
                                state = state,
                                onSaveMember = viewModel::saveMember,
                                onDeleteMember = viewModel::deleteMember,
                                onExportSyncBundle = { viewModel.exportAndShare(context, "sync") },
                                onImportSyncBundle = { uri -> viewModel.importSyncBundle(context, uri) },
                            )
                            MoreScreen.DEBT -> DebtManagerScreen(
                                state = state,
                                onSaveLoan = viewModel::saveLoan,
                                onDeleteLoan = viewModel::deleteLoan,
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
                            MoreScreen.SETTINGS -> SettingsScreen(
                                state = state,
                                dbSizeKb = viewModel.databaseSizeKb(),
                                onUpdateSettings = viewModel::updateSettings,
                                onLockNow = viewModel::lockNow,
                                onExportEncrypted = { pass -> viewModel.exportEncryptedBackup(context, pass) },
                                onImportEncrypted = { uri, pass -> viewModel.importEncryptedBackup(context, uri, pass) },
                                onResetSampleData = viewModel::resetSampleData,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTxModal) {
        TransactionModal(
            members = state.members,
            initial = editingTx,
            language = lang,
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
            onDismiss = { showReceiptScan = false },
            onSave = { tx ->
                viewModel.saveTransaction(tx)
                showReceiptScan = false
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
}
