package com.cashbuddy.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_see_all
import cashbuddy.shared.generated.resources.add_tx_save_failed
import cashbuddy.shared.generated.resources.home_action_review
import cashbuddy.shared.generated.resources.home_add_first_tx
import cashbuddy.shared.generated.resources.home_budgets_desc
import cashbuddy.shared.generated.resources.home_budgets_title
import cashbuddy.shared.generated.resources.home_empty_subtitle
import cashbuddy.shared.generated.resources.home_empty_title
import cashbuddy.shared.generated.resources.home_nav_reorder_action
import cashbuddy.shared.generated.resources.home_nav_reorder_tip
import cashbuddy.shared.generated.resources.home_pending_review_desc
import cashbuddy.shared.generated.resources.home_pending_review_title
import cashbuddy.shared.generated.resources.home_recent_transactions
import cashbuddy.shared.generated.resources.ic_pie_chart
import cashbuddy.shared.generated.resources.ic_warning
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType
import com.cashbuddy.presentation.accounts.AccountUiUtils
import com.cashbuddy.presentation.components.BalanceHeaderCard
import com.cashbuddy.presentation.components.CashBuddySnackbarHost
import com.cashbuddy.presentation.components.CashBuddySnackbarTone
import com.cashbuddy.presentation.components.CashBuddySnackbarVisuals
import com.cashbuddy.presentation.components.EmptyStateView
import com.cashbuddy.presentation.components.HomeSkeleton
import com.cashbuddy.presentation.components.PaisaPalSectionHeader
import com.cashbuddy.presentation.components.TransactionItemCard
import com.cashbuddy.presentation.components.formatCurrency
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.ActivePillBg
import com.cashbuddy.presentation.theme.ActivePillText
import com.cashbuddy.presentation.theme.AlertAmber
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.DueAmber
import com.cashbuddy.presentation.theme.MaterialSpacing
import com.cashbuddy.presentation.theme.PrimaryIndigo
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.tabularNums
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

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

    val bottomClearance = com.cashbuddy.presentation.components
        .floatingBottomBarBottomPadding()
    val snackbarHostState = remember { SnackbarHostState() }
    val saveFailedMsg = stringResource(Res.string.add_tx_save_failed)

    var showNavReorderTip by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        OptimisticTransactionStore.rollbackErrors.collect {
            snackbarHostState.showSnackbar(
                CashBuddySnackbarVisuals(
                    message = saveFailedMsg,
                    tone = CashBuddySnackbarTone.ERROR,
                    withDismissAction = true
                )
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = {
            CashBuddySnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = (bottomClearance - 8.dp).coerceAtLeast(0.dp))
            )
        },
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
                    top = spacing.sm,
                    end = spacing.lg,
                    bottom = bottomClearance
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.md)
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
                                containerColor = ActivePillBg
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                                    fontWeight = FontWeight.SemiBold,
                                    color = ActivePillText,
                                    modifier = Modifier
                                        .clickable {
                                            showNavReorderTip = false
                                            onNavigateToSettings()
                                        }.padding(horizontal = 4.dp, vertical = 2.dp)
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
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
                            useOrb = true,
                            orbSize = 44.dp,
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
    val listState = rememberLazyListState()
    val snapFling = rememberSnapFlingBehavior(lazyListState = listState)
    val itemGap = 10.dp

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PaisaPalSectionHeader(
            title = "Your Banks & Accounts"
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cardWidth = ((maxWidth - itemGap) / 2f).coerceAtLeast(136.dp)
            LazyRow(
                state = listState,
                flingBehavior = snapFling,
                horizontalArrangement = Arrangement.spacedBy(itemGap)
            ) {
                items(
                    items = accounts,
                    key = { it.id }
                ) { acc ->
                    val accent = AccountUiUtils.accentColorFor(acc.type)
                    val isCreditDue = acc.type == AccountType.CREDIT_CARD && acc.balance < 0.0
                    Card(
                        modifier = Modifier
                            .width(cardWidth)
                            .heightIn(min = 84.dp)
                            .clip(RadiusLarge)
                            .clickable { onAccountClick(acc.id) },
                        shape = RadiusLarge,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    style = MaterialTheme.typography.labelSmall,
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
                                    style = MaterialTheme.typography.titleSmall,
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
                                    style = MaterialTheme.typography.titleMedium.tabularNums(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        !isBalanceVisible -> MaterialTheme.colorScheme.onSurface
                                        isCreditDue -> DueAmber
                                        acc.balance < 0.0 -> DangerRed
                                        else -> AccentEmerald
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
