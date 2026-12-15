package com.cashbuddy.presentation.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType
import com.cashbuddy.presentation.accounts.AccountUiUtils
import com.cashbuddy.presentation.components.formatCurrency
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.CashBuddyTypography
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.RadiusLarge
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_see_all
import cashbuddy.shared.generated.resources.home_action_review
import cashbuddy.shared.generated.resources.add_tx_save_failed
import cashbuddy.shared.generated.resources.home_add_first_tx
import cashbuddy.shared.generated.resources.home_budgets_desc
import cashbuddy.shared.generated.resources.home_budgets_title
import cashbuddy.shared.generated.resources.home_empty_subtitle
import cashbuddy.shared.generated.resources.home_empty_title
import cashbuddy.shared.generated.resources.home_pending_review_desc
import cashbuddy.shared.generated.resources.home_pending_review_title
import cashbuddy.shared.generated.resources.home_recent_transactions
import cashbuddy.shared.generated.resources.ic_cashbuddy_logo
import cashbuddy.shared.generated.resources.ic_pie_chart
import cashbuddy.shared.generated.resources.ic_receipt_long
import cashbuddy.shared.generated.resources.ic_warning
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cashbuddy.presentation.components.BalanceHeaderCard
import com.cashbuddy.presentation.components.EmptyStateView
import com.cashbuddy.presentation.components.HomeSkeleton
import com.cashbuddy.presentation.components.PaisaPalSectionHeader
import com.cashbuddy.presentation.components.TransactionItemCard
import com.cashbuddy.presentation.theme.AlertAmber
import com.cashbuddy.presentation.theme.DueAmber
import com.cashbuddy.presentation.theme.MaterialSpacing
import com.cashbuddy.presentation.theme.TealMintSecondary
import com.cashbuddy.presentation.theme.TrustBluePrimary
import kotlinx.coroutines.flow.collectLatest

import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PieChart
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.platform.LocalFeedbackController
import com.cashbuddy.presentation.components.formatCurrency
import com.cashbuddy.presentation.theme.AccentEmerald
import cashbuddy.shared.generated.resources.home_autocapture_logged
import cashbuddy.shared.generated.resources.home_autocapture_wrong_fix
import cashbuddy.shared.generated.resources.home_nav_reorder_action
import cashbuddy.shared.generated.resources.home_nav_reorder_tip
import com.cashbuddy.presentation.theme.PrimaryIndigo

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToReview: (Long?) -> Unit,
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToAddTransaction: () -> Unit,
    onNavigateToAllTransactions: () -> Unit,
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToAccounts: () -> Unit = {},
    onNavigateToAccountTransactions: (Long) -> Unit = { onNavigateToAllTransactions() },
    onNavigateToSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showNavReorderTip by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is HomeUiEffect.NavigateToReview -> onNavigateToReview(effect.initialTransactionId)
                is HomeUiEffect.NavigateToTransactionDetail -> onNavigateToDetail(effect.transactionId)
                is HomeUiEffect.NavigateToAddTransaction -> onNavigateToAddTransaction()
            }
        }
    }

    HomeContent(
        state = state,
        onReviewClick = { viewModel.onReviewBannerClicked() },
        onTransactionClick = { viewModel.onTransactionClicked(it) },
        onAddTransactionClick = { viewModel.onAddTransactionClicked() },
        onNavigateToBudgets = onNavigateToBudgets,
        onNavigateToAllTransactions = onNavigateToAllTransactions,
        onNavigateToAccounts = onNavigateToAccounts,
        onNavigateToAccountTransactions = onNavigateToAccountTransactions,
        onNavigateToSettings = onNavigateToSettings,
        modifier = modifier
    )
}

@Composable
fun HomeContent(
    state: HomeUiState,
    onReviewClick: () -> Unit,
    onTransactionClick: (Long) -> Unit,
    onAddTransactionClick: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToAllTransactions: () -> Unit,
    onNavigateToAccounts: () -> Unit = {},
    onNavigateToAccountTransactions: (Long) -> Unit = { onNavigateToAllTransactions() },
    onNavigateToSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val spacing = MaterialSpacing
    var isBalanceVisible by remember { mutableStateOf(true) }

    val bottomClearance = com.cashbuddy.presentation.components.floatingBottomBarBottomPadding()
    val snackbarHostState = remember { SnackbarHostState() }
    val saveFailedMsg = stringResource(Res.string.add_tx_save_failed)
    val feedback = LocalFeedbackController.current
    var dismissedAutoCaptureId by remember { mutableStateOf<Long?>(null) }
    var lastHapticedAutoCaptureId by remember { mutableStateOf<Long?>(null) }
    val latestAutoCapture = remember(state.recentTransactions, dismissedAutoCaptureId) {
        state.recentTransactions.firstOrNull { tx ->
            tx.id > 0L &&
                tx.sourceApp != "manual" &&
                tx.status == TransactionStatus.CONFIRMED &&
                tx.id != dismissedAutoCaptureId
        }
    }

    LaunchedEffect(latestAutoCapture?.id) {
        val txId = latestAutoCapture?.id
        if (txId != null && txId != lastHapticedAutoCaptureId) {
            lastHapticedAutoCaptureId = txId
            feedback.confirm()
        }
    }

    var showNavReorderTip by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        OptimisticTransactionStore.rollbackErrors.collect {
            snackbarHostState.showSnackbar(saveFailedMsg)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        if (state.isLoading) {
            HomeSkeleton(modifier = Modifier.padding(innerPadding))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    start = spacing.lg,
                    top = spacing.md,
                    end = spacing.lg,
                    bottom = bottomClearance
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.lg)
            ) {
                // Balance Header Card
                item {
                    val primaryAcc = state.accounts.firstOrNull { it.isPrimary } ?: state.accounts.firstOrNull()
                    val summaryLabel = when {
                        state.accounts.size > 1 -> "${state.accounts.size} Accounts · Manage ›"
                        primaryAcc != null -> "${primaryAcc.name} · Manage ›"
                        else -> "Manage Banks ›"
                    }
                    BalanceHeaderCard(
                        totalBalance = state.balance,
                        monthlyDebit = state.periodDebit,
                        monthlyCredit = state.periodCredit,
                        selectedPeriod = state.selectedPeriod,
                        accountsSummaryLabel = summaryLabel,
                        onManageAccountsClick = onNavigateToAccounts,
                        isBalanceVisible = isBalanceVisible,
                        onToggleBalanceVisibility = { isBalanceVisible = !isBalanceVisible }
                    )
                }

                // T75: First-week dismissible nav-reorder tip
                if (showNavReorderTip && state.recentTransactions.size <= 5) {
                    item(key = "nav_reorder_tip") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = TrustBluePrimary.copy(alpha = 0.10f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(Res.string.home_nav_reorder_tip),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = stringResource(Res.string.home_nav_reorder_action),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TrustBluePrimary,
                                    modifier = Modifier
                                        .clickable {
                                            showNavReorderTip = false
                                            onNavigateToSettings()
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { showNavReorderTip = false }
                                )
                            }
                        }
                    }
                }

                // T32: One-line non-blocking auto-capture confirmation banner
                if (latestAutoCapture != null) {
                    item(key = "autocapture_banner_${latestAutoCapture.id}") {
                        val formattedAmt = formatCurrency(
                            latestAutoCapture.amount,
                            latestAutoCapture.currency,
                            includeSymbol = true
                        )
                        val catName = latestAutoCapture.categoryName ?: "Uncategorized"
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = AccentEmerald.copy(alpha = 0.12f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(
                                        Res.string.home_autocapture_logged,
                                        latestAutoCapture.merchant,
                                        formattedAmt,
                                        catName
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = stringResource(Res.string.home_autocapture_wrong_fix),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TrustBluePrimary,
                                    modifier = Modifier
                                        .clickable {
                                            dismissedAutoCaptureId = latestAutoCapture.id
                                            onTransactionClick(latestAutoCapture.id)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { dismissedAutoCaptureId = latestAutoCapture.id }
                                )
                            }
                        }
                    }
                }

                // Your Banks Horizontal Strip (shown only when user has multiple accounts)
                if (state.accounts.size > 1) {
                    item {
                        HomeBankStrip(
                            accounts = state.accounts,
                            isBalanceVisible = isBalanceVisible,
                            onAccountClick = onNavigateToAccountTransactions,
                            onManageClick = onNavigateToAccounts
                        )
                    }
                }

                // Review Banner first when pending transactions exist (primacy slot)
                if (state.unreviewedCount > 0) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onReviewClick() },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = AlertAmber.copy(alpha = 0.12f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        painter = painterResource(Res.drawable.ic_warning),
                                        contentDescription = "Warning",
                                        tint = AlertAmber,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(Res.string.home_pending_review_title, state.unreviewedCount),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(Res.string.home_pending_review_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(Res.string.home_action_review),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = AlertAmber
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = AlertAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Budgets Quick Entry Card (prominent when no pending review items compete)
                if (state.unreviewedCount == 0) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToBudgets() },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(PrimaryIndigo.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(Res.drawable.ic_pie_chart),
                                            contentDescription = "Budgets",
                                            tint = PrimaryIndigo,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = stringResource(Res.string.home_budgets_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(Res.string.home_budgets_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Recent Activity Header
                item {
                    PaisaPalSectionHeader(
                        title = stringResource(Res.string.home_recent_transactions),
                        actionText = stringResource(Res.string.action_see_all),
                        onActionClick = onNavigateToAllTransactions
                    )
                }

                // Recent Transactions
                if (state.recentTransactions.isEmpty()) {
                    item {
                        EmptyStateView(
                            painter = painterResource(Res.drawable.ic_receipt_long),
                            title = stringResource(Res.string.home_empty_title, state.selectedPeriod.displayName.lowercase()),
                            subtitle = stringResource(Res.string.home_empty_subtitle),
                            actionButtonText = stringResource(Res.string.home_add_first_tx),
                            onActionClick = onAddTransactionClick
                        )
                    }
                } else {
                    items(
                        items = state.recentTransactions,
                        key = { it.id },
                        contentType = { "transaction" }
                    ) { tx ->
                        TransactionItemCard(
                            transaction = tx,
                            onClick = { if (tx.id > 0L) onTransactionClick(tx.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBankStrip(
    accounts: List<Account>,
    isBalanceVisible: Boolean,
    onAccountClick: (Long) -> Unit,
    onManageClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PaisaPalSectionHeader(
            title = "Your Banks & Accounts"
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                items = accounts,
                key = { it.id }
            ) { acc ->
                val accent = AccountUiUtils.accentColorFor(acc.type)
                val isCreditDue = acc.type == AccountType.CREDIT_CARD && acc.balance < 0.0
                Card(
                    modifier = Modifier
                        .width(156.dp)
                        .height(100.dp)
                        .clip(RadiusLarge)
                        .clickable { onAccountClick(acc.id) },
                    shape = RadiusLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AccountUiUtils.iconFor(acc.type),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = AccountUiUtils.shortTag(acc),
                                style = CashBuddyTypography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (acc.isPrimary) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Primary",
                                    tint = PrimaryIndigo,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = acc.name,
                                style = CashBuddyTypography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val balText = if (!isBalanceVisible) {
                                "₹ ••••"
                            } else if (isCreditDue) {
                                "Due ${formatCurrency(-acc.balance, acc.currency, includeSymbol = true)}"
                            } else {
                                formatCurrency(acc.balance, acc.currency, includeSymbol = true)
                            }
                            Text(
                                text = balText,
                                style = CashBuddyTypography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    !isBalanceVisible -> MaterialTheme.colorScheme.onSurface
                                    isCreditDue -> DueAmber
                                    acc.balance < 0.0 -> DangerRed
                                    else -> AccentEmerald
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
