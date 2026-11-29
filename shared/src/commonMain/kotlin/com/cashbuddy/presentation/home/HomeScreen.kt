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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_see_all
import cashbuddy.shared.generated.resources.home_action_review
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
import com.cashbuddy.presentation.components.PaisaPalSectionHeader
import com.cashbuddy.presentation.components.TransactionItemCard
import com.cashbuddy.presentation.theme.MaterialSpacing
import com.cashbuddy.presentation.theme.WarningAmber
import com.cashbuddy.presentation.theme.TealMintSecondary
import com.cashbuddy.presentation.theme.TrustBluePrimary
import kotlinx.coroutines.flow.collectLatest

import androidx.compose.material.icons.filled.PieChart
import com.cashbuddy.presentation.theme.PrimaryIndigo

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToReview: (Long?) -> Unit,
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToAddTransaction: () -> Unit,
    onNavigateToAllTransactions: () -> Unit,
    onNavigateToBudgets: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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
    modifier: Modifier = Modifier
) {
    val spacing = MaterialSpacing

    val bottomClearance = com.cashbuddy.presentation.components.floatingBottomBarBottomPadding()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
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
                    BalanceHeaderCard(
                        totalBalance = state.balance,
                        monthlyDebit = state.periodDebit,
                        monthlyCredit = state.periodCredit,
                        selectedPeriod = state.selectedPeriod
                    )
                }

                // Budgets Quick Entry Card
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

                // Review Banner if pending transactions exist
                if (state.unreviewedCount > 0) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onReviewClick() },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = WarningAmber.copy(alpha = 0.12f)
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
                                        tint = WarningAmber,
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
                                        color = WarningAmber
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = WarningAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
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
                            onClick = { onTransactionClick(tx.id) }
                        )
                    }
                }
            }
        }
    }
}
