package com.cashbuddy.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_log_it
import cashbuddy.shared.generated.resources.upi_ref_detected
import com.cashbuddy.domain.model.UserSettings
import com.cashbuddy.domain.repository.SettingsRepository
import com.cashbuddy.platform.LocalUxFrictionRecorder
import com.cashbuddy.platform.UxFrictionRecorder
import com.cashbuddy.platform.uxTouchObserver
import com.cashbuddy.presentation.accounts.AccountsScreen
import com.cashbuddy.presentation.accounts.AccountsViewModel
import com.cashbuddy.presentation.addtransaction.AddTransactionScreen
import com.cashbuddy.presentation.addtransaction.AddTransactionViewModel
import com.cashbuddy.presentation.budget.BudgetDrilldownScreen
import com.cashbuddy.presentation.budget.BudgetDrilldownViewModel
import com.cashbuddy.presentation.budget.BudgetListScreen
import com.cashbuddy.presentation.budget.BudgetViewModel
import com.cashbuddy.presentation.categories.ManageCategoriesScreen
import com.cashbuddy.presentation.categories.ManageCategoriesViewModel
import com.cashbuddy.presentation.components.CashBuddyBottomBar
import com.cashbuddy.presentation.components.CashBuddySnackbarHost
import com.cashbuddy.presentation.components.CashBuddyTopBar
import com.cashbuddy.presentation.components.LocalOrbMotionAllowed
import com.cashbuddy.presentation.components.OrbState
import com.cashbuddy.presentation.components.OrbStatusStore
import com.cashbuddy.presentation.home.HomeScreen
import com.cashbuddy.presentation.home.HomeViewModel
import com.cashbuddy.presentation.navigation.ScreenRoute
import com.cashbuddy.presentation.personalization.DataViewScreen
import com.cashbuddy.presentation.personalization.PersonalizationDashboardScreen
import com.cashbuddy.presentation.personalization.PersonalizationViewModel
import com.cashbuddy.presentation.review.OcrImportStatus
import com.cashbuddy.presentation.review.OcrProgressStore
import com.cashbuddy.presentation.review.ReviewScreen
import com.cashbuddy.presentation.review.ReviewViewModel
import com.cashbuddy.presentation.settings.SettingsScreen
import com.cashbuddy.presentation.settings.SettingsViewModel
import com.cashbuddy.presentation.stats.StatsScreen
import com.cashbuddy.presentation.stats.StatsViewModel
import com.cashbuddy.presentation.transactions.TransactionDetailScreen
import com.cashbuddy.presentation.transactions.TransactionDetailViewModel
import com.cashbuddy.presentation.transactions.TransactionListScreen
import com.cashbuddy.presentation.transactions.TransactionListViewModel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("SpellCheckingInspection")
@Composable
fun CashBuddyApp(
    modifier: Modifier = Modifier,
    initialRoute: String? = null,
    onRouteConsumed: () -> Unit = {},
    clipboardUtr: String? = null,
    onConsumeClipboardUtr: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val settingsRepository: SettingsRepository = koinInject()
    val transactionRepository: com.cashbuddy.domain.repository.TransactionRepository = koinInject()
    val userSettings by settingsRepository.getSettings().collectAsStateWithLifecycle(initialValue = UserSettings())
    val pendingReviewCount by remember(transactionRepository) {
        transactionRepository.getPending().map { it.size }
    }.collectAsStateWithLifecycle(initialValue = 0)
    val ocrStatus by OcrProgressStore.status.collectAsStateWithLifecycle()
    val isParsingActive by OrbStatusStore.isParsingActive.collectAsStateWithLifecycle()
    val isVaultBusy by OrbStatusStore.isVaultBusy.collectAsStateWithLifecycle()
    val oneShotOrbEvent by OrbStatusStore.oneShotEvent.collectAsStateWithLifecycle()
    val diagnosticsProvider: com.cashbuddy.platform.PlatformDiagnosticsProvider = koinInject()
    var showDiagnosticSheet by remember { mutableStateOf(false) }
    val diagnosticSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentDiagnostics = remember(userSettings.lastSyncTimestamp, showDiagnosticSheet) {
        diagnosticsProvider.checkDiagnostics(userSettings.lastSyncTimestamp)
    }
    val motionAllowed = LocalOrbMotionAllowed.current
    val orbState = remember(
        currentDiagnostics.isNotificationAccessGranted,
        ocrStatus,
        isParsingActive,
        isVaultBusy,
        pendingReviewCount,
        oneShotOrbEvent
    ) {
        OrbState(
            isListenerDisconnected = !currentDiagnostics.isNotificationAccessGranted,
            isParsingOrOcrActive = isParsingActive || ocrStatus is OcrImportStatus.Reading,
            isVaultOrDbBusy = isVaultBusy,
            pendingReviewCount = pendingReviewCount,
            oneShotEvent = oneShotOrbEvent
        )
    }
    val topBarOrbBehavior = orbState.resolveBehavior(allowMotion = motionAllowed)
    val topBarOrbMood = orbState.resolveMood(allowMotion = motionAllowed)

    LaunchedEffect(oneShotOrbEvent?.id) {
        val eventId = oneShotOrbEvent?.id ?: return@LaunchedEffect
        kotlinx.coroutines.delay(1_200L)
        OrbStatusStore.consumeOneShot(eventId)
    }

    val isTopLevelDestination = currentDestination != null &&
        (
            currentDestination.hasRoute(ScreenRoute.Home::class) ||
                currentDestination.hasRoute(ScreenRoute.Transactions::class) ||
                currentDestination.hasRoute(ScreenRoute.Stats::class)
        )

    val currentRouteStr = when {
        currentDestination?.hasRoute(ScreenRoute.Home::class) == true -> "Home"
        currentDestination?.hasRoute(ScreenRoute.Transactions::class) == true -> "Transactions"
        currentDestination?.hasRoute(ScreenRoute.Stats::class) == true -> "Stats"
        else -> ""
    }

    val uxRecorder = remember { UxFrictionRecorder.shared }
    val uxRouteLabel = when {
        currentDestination?.hasRoute(ScreenRoute.Home::class) == true -> "Home"
        currentDestination?.hasRoute(ScreenRoute.Transactions::class) == true -> "History"
        currentDestination?.hasRoute(ScreenRoute.Stats::class) == true -> "Analytics"
        currentDestination?.hasRoute(ScreenRoute.AddTransaction::class) == true -> "AddTx"
        currentDestination?.hasRoute(ScreenRoute.ReviewInbox::class) == true -> "Review"
        currentDestination?.hasRoute(ScreenRoute.TransactionDetail::class) == true -> "TxDetail"
        currentDestination?.hasRoute(ScreenRoute.Budgets::class) == true -> "Budgets"
        currentDestination?.hasRoute(ScreenRoute.BudgetDrilldown::class) == true -> "BudgetDetail"
        currentDestination?.hasRoute(ScreenRoute.Settings::class) == true -> "Settings"
        currentDestination?.hasRoute(ScreenRoute.Accounts::class) == true -> "Accounts"
        currentDestination?.hasRoute(ScreenRoute.ManageCategories::class) == true -> "Categories"
        currentDestination?.hasRoute(ScreenRoute.PersonalizationDashboard::class) == true -> "Personalization"
        currentDestination?.hasRoute(ScreenRoute.DataView::class) == true -> "DataView"
        currentDestination?.hasRoute(ScreenRoute.DebugLog::class) == true -> "DebugLog"
        currentDestination?.hasRoute(ScreenRoute.Onboarding::class) == true -> "Onboarding"
        else -> ""
    }

    LaunchedEffect(uxRecorder) {
        uxRecorder.onAppStart()
    }

    LaunchedEffect(uxRouteLabel) {
        if (uxRouteLabel.isNotEmpty()) {
            uxRecorder.onScreenChanged(uxRouteLabel)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, uxRecorder) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                uxRecorder.onAppBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(initialRoute, currentDestination) {
        if (!initialRoute.isNullOrBlank() && currentDestination != null) {
            val target = when (initialRoute.trim().lowercase()) {
                "add", "add_transaction" -> ScreenRoute.AddTransaction()
                "review", "review_inbox", "screenshot", "processing_screenshot" -> ScreenRoute.ReviewInbox
                "transact", "transactions" -> ScreenRoute.Transactions()
                "stat", "stats" -> ScreenRoute.Stats
                "setting", "settings" -> ScreenRoute.Settings
                "budget", "budgets" -> ScreenRoute.Budgets
                else -> null
            }
            if (target != null && runCatching { navController.graph }.isSuccess) {
                onRouteConsumed()
                navController.navigate(target) {
                    launchSingleTop = true
                }
            } else if (target == null) {
                onRouteConsumed()
            }
        }
    }

    LaunchedEffect(clipboardUtr) {
        if (!clipboardUtr.isNullOrBlank()) {
            onConsumeClipboardUtr()
            val msg = getString(Res.string.upi_ref_detected, clipboardUtr)
            val action = getString(Res.string.action_log_it)
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = action,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                navController.navigate(ScreenRoute.AddTransaction(prefilledUtr = clipboardUtr)) {
                    launchSingleTop = true
                }
            }
        }
    }

    val topBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    CompositionLocalProvider(LocalUxFrictionRecorder provides uxRecorder) {
        Box(modifier = modifier.fillMaxSize().uxTouchObserver(uxRecorder)) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .let { if (isTopLevelDestination) it.nestedScroll(topBarScrollBehavior.nestedScrollConnection) else it },
                contentWindowInsets = if (isTopLevelDestination) {
                    WindowInsets.statusBars
                } else {
                    ScaffoldDefaults.contentWindowInsets
                },
                snackbarHost = {
                    CashBuddySnackbarHost(
                        hostState = snackbarHostState,
                        modifier = if (isTopLevelDestination) {
                            Modifier
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(bottom = 92.dp)
                        } else {
                            Modifier
                        }
                    )
                },
                topBar = {
                    AnimatedVisibility(
                        visible = isTopLevelDestination,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it }
                    ) {
                        CashBuddyTopBar(
                            appName = userSettings.customAppName,
                            appSubtitle = userSettings.customAppSubtitle,
                            showLogo = userSettings.showAppLogo,
                            showHealthShield = false,
                            isHealthShieldHealthy = currentDiagnostics.isFullyHealthy,
                            orbBehavior = topBarOrbBehavior,
                            orbMood = topBarOrbMood,
                            orbTriggerId = oneShotOrbEvent?.id?.toInt() ?: 0,
                            onHealthShieldClick = { showDiagnosticSheet = true },
                            onSettingsClick = {
                                navController.navigate(ScreenRoute.Settings) {
                                    launchSingleTop = true
                                }
                            },
                            scrollBehavior = topBarScrollBehavior
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ScreenRoute.Home,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    composable<ScreenRoute.Home> {
                        val homeViewModel: HomeViewModel = koinViewModel()
                        HomeScreen(
                            viewModel = homeViewModel,
                            onNavigateToReview = {
                                navController.navigate(ScreenRoute.ReviewInbox) { launchSingleTop = true }
                            },
                            onNavigateToDetail = { id ->
                                navController.navigate(ScreenRoute.TransactionDetail(id)) { launchSingleTop = true }
                            },
                            onNavigateToAddTransaction = {
                                navController.navigate(ScreenRoute.AddTransaction()) { launchSingleTop = true }
                            },
                            onNavigateToAllTransactions = {
                                navController.navigate(ScreenRoute.Transactions()) {
                                    popUpTo(ScreenRoute.Home) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onNavigateToBudgets = {
                                navController.navigate(ScreenRoute.Budgets) { launchSingleTop = true }
                            },
                            onNavigateToAccounts = {
                                navController.navigate(ScreenRoute.Accounts) { launchSingleTop = true }
                            },
                            onNavigateToAccountTransactions = { accountId ->
                                navController.navigate(ScreenRoute.Transactions(initialAccountId = accountId)) {
                                    launchSingleTop = true
                                }
                            },
                            onNavigateToSettings = {
                                navController.navigate(ScreenRoute.Settings) { launchSingleTop = true }
                            }
                        )
                    }

                    composable<ScreenRoute.Accounts> {
                        val accountsViewModel: AccountsViewModel = koinViewModel()
                        AccountsScreen(
                            viewModel = accountsViewModel,
                            onNavigateBack = { navController.popBackStack() },
                            onNavigateToAccountTransactions = { accountId ->
                                navController.navigate(ScreenRoute.Transactions(initialAccountId = accountId)) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable<ScreenRoute.ReviewInbox> {
                        val reviewViewModel: ReviewViewModel = koinViewModel()
                        ReviewScreen(
                            viewModel = reviewViewModel,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable<ScreenRoute.Transactions> { backStackEntry ->
                        val route: ScreenRoute.Transactions = backStackEntry.toRoute()
                        val listViewModel: TransactionListViewModel = koinViewModel()
                        LaunchedEffect(route) {
                            if (route.initialCategoryId != null ||
                                route.initialType != null ||
                                route.initialPeriod != null ||
                                route.initialStartMillis != null ||
                                route.initialEndMillis != null ||
                                route.initialAccountId != null
                            ) {
                                listViewModel.applyInitialFilters(
                                    categoryId = route.initialCategoryId,
                                    typeName = route.initialType,
                                    periodName = route.initialPeriod,
                                    startMillis = route.initialStartMillis,
                                    endMillis = route.initialEndMillis,
                                    accountId = route.initialAccountId
                                )
                            }
                        }
                        TransactionListScreen(
                            viewModel = listViewModel,
                            onNavigateToDetail = { id ->
                                navController.navigate(ScreenRoute.TransactionDetail(id)) { launchSingleTop = true }
                            }
                        )
                    }

                    composable<ScreenRoute.TransactionDetail> { backStackEntry ->
                        val detailRoute: ScreenRoute.TransactionDetail = backStackEntry.toRoute()
                        val detailViewModel: TransactionDetailViewModel = koinViewModel(
                            key = "tx_${detailRoute.transactionId}",
                            parameters = { parametersOf(detailRoute.transactionId) }
                        )
                        TransactionDetailScreen(
                            viewModel = detailViewModel,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable<ScreenRoute.Stats> {
                        val statsViewModel: StatsViewModel = koinViewModel()
                        StatsScreen(
                            viewModel = statsViewModel,
                            onNavigateToHistory = { categoryId, type, period, startMillis, endMillis ->
                                navController.navigate(
                                    ScreenRoute.Transactions(
                                        initialCategoryId = categoryId,
                                        initialType = type,
                                        initialPeriod = period,
                                        initialStartMillis = startMillis,
                                        initialEndMillis = endMillis
                                    )
                                ) {
                                    launchSingleTop = true
                                }
                            },
                            onNavigateToBudgets = {
                                navController.navigate(ScreenRoute.Budgets) { launchSingleTop = true }
                            },
                            onNavigateToAccounts = {
                                navController.navigate(ScreenRoute.Accounts) { launchSingleTop = true }
                            },
                            onNavigateToAccountHistory = { accountId ->
                                navController.navigate(ScreenRoute.Transactions(initialAccountId = accountId)) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable<ScreenRoute.Budgets> {
                        val budgetViewModel: BudgetViewModel = koinViewModel()
                        BudgetListScreen(
                            viewModel = budgetViewModel,
                            onBudgetClick = { status ->
                                navController.navigate(
                                    ScreenRoute.BudgetDrilldown(
                                        category = status.budget.category,
                                        period = status.budget.period.name
                                    )
                                ) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable<ScreenRoute.BudgetDrilldown> { backStackEntry ->
                        val route: ScreenRoute.BudgetDrilldown = backStackEntry.toRoute()
                        val drilldownViewModel: BudgetDrilldownViewModel = koinViewModel(
                            key = "budget_${route.category}_${route.period}",
                            parameters = { parametersOf(route.category, route.period) }
                        )
                        BudgetDrilldownScreen(
                            viewModel = drilldownViewModel,
                            onNavigateBack = { navController.popBackStack() },
                            onTransactionClick = { txId ->
                                navController.navigate(ScreenRoute.TransactionDetail(txId)) { launchSingleTop = true }
                            }
                        )
                    }

                    composable<ScreenRoute.Settings> {
                        val settingsViewModel: SettingsViewModel = koinViewModel()
                        SettingsScreen(
                            viewModel = settingsViewModel,
                            onNavigateBack = { navController.popBackStack() },
                            onNavigateToPersonalization = {
                                navController.navigate(ScreenRoute.PersonalizationDashboard) { launchSingleTop = true }
                            },
                            onNavigateToManageCategories = {
                                navController.navigate(ScreenRoute.ManageCategories) { launchSingleTop = true }
                            },
                            onNavigateToAccounts = {
                                navController.navigate(ScreenRoute.Accounts) { launchSingleTop = true }
                            },
                            onNavigateToDebugLog = {
                                navController.navigate(ScreenRoute.DebugLog) { launchSingleTop = true }
                            },
                            onReplayOnboarding = {
                                navController.navigate(ScreenRoute.Onboarding) { launchSingleTop = true }
                            },
                            onOpenNotificationSettings = onOpenNotificationSettings
                        )
                    }

                    composable<ScreenRoute.Onboarding> {
                        val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
                        com.cashbuddy.presentation.onboarding.OnboardingTourScreen(
                            initialWorkspaceName = userSettings.customAppName,
                            onWorkspaceNameSave = { newName ->
                                coroutineScope.launch {
                                    settingsRepository.setCustomAppName(newName)
                                }
                            },
                            onEnableNotifications = onOpenNotificationSettings,
                            onFinishToHome = {
                                navController.popBackStack(ScreenRoute.Home, inclusive = false)
                            }
                        )
                    }

                    composable<ScreenRoute.ManageCategories> {
                        val manageCategoriesViewModel: ManageCategoriesViewModel = koinViewModel()
                        ManageCategoriesScreen(
                            viewModel = manageCategoriesViewModel,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable<ScreenRoute.AddTransaction> { backStackEntry ->
                        val route: ScreenRoute.AddTransaction = backStackEntry.toRoute()
                        val addViewModel: AddTransactionViewModel = koinViewModel()
                        AddTransactionScreen(
                            viewModel = addViewModel,
                            prefilledId = route.prefilledId,
                            prefilledUtr = route.prefilledUtr,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable<ScreenRoute.PersonalizationDashboard> { backStackEntry ->
                        val personalizationViewModel: PersonalizationViewModel = koinViewModel(
                            viewModelStoreOwner = backStackEntry
                        )
                        PersonalizationDashboardScreen(
                            viewModel = personalizationViewModel,
                            onNavigateBack = { navController.popBackStack() },
                            onNavigateToDataView = {
                                navController.navigate(ScreenRoute.DataView) { launchSingleTop = true }
                            }
                        )
                    }

                    composable<ScreenRoute.DataView> { backStackEntry ->
                        val parentEntry = remember(backStackEntry) {
                            navController.getBackStackEntry<ScreenRoute.PersonalizationDashboard>()
                        }
                        val personalizationViewModel: PersonalizationViewModel = koinViewModel(
                            viewModelStoreOwner = parentEntry
                        )
                        DataViewScreen(
                            viewModel = personalizationViewModel,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable<ScreenRoute.DebugLog> {
                        val debugLogViewModel: com.cashbuddy.presentation.debug.DebugLogViewModel = koinViewModel()
                        com.cashbuddy.presentation.debug.DebugLogScreen(
                            viewModel = debugLogViewModel,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                }
            }

            // True floating bottom bar layered directly over edge-to-edge screen content
            AnimatedVisibility(
                visible = isTopLevelDestination,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it }
            ) {
                val navigateTopLevel: (ScreenRoute) -> Unit = { route ->
                    navController.navigate(route) {
                        popUpTo(ScreenRoute.Home) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
                CashBuddyBottomBar(
                    currentRoute = currentRouteStr,
                    navOrder = userSettings.navOrder,
                    pendingReviewCount = pendingReviewCount,
                    onNavigateToHome = { navigateTopLevel(ScreenRoute.Home) },
                    onNavigateToStats = { navigateTopLevel(ScreenRoute.Stats) },
                    onNavigateToTransactions = { navigateTopLevel(ScreenRoute.Transactions()) },
                    onAddClick = {
                        navController.navigate(ScreenRoute.AddTransaction()) {
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    }

    if (showDiagnosticSheet) {
        com.cashbuddy.presentation.components.DiagnosticBottomSheet(
            sheetState = diagnosticSheetState,
            diagnostics = diagnosticsProvider.checkDiagnostics(userSettings.lastSyncTimestamp),
            onDismissRequest = { showDiagnosticSheet = false },
            onFixNotificationAccess = {
                diagnosticsProvider.openNotificationListenerSettings()
            },
            onOpenSettings = {
                navController.navigate(ScreenRoute.Settings) {
                    popUpTo(ScreenRoute.Home) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        )
    }
}
