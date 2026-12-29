package com.cashbuddy.presentation.transactions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.dialog_edit_tx_save_changes
import cashbuddy.shared.generated.resources.dialog_edit_tx_title
import cashbuddy.shared.generated.resources.ic_search
import cashbuddy.shared.generated.resources.tx_general_category
import cashbuddy.shared.generated.resources.tx_list_empty_subtitle
import cashbuddy.shared.generated.resources.tx_list_empty_title
import cashbuddy.shared.generated.resources.tx_list_filter_all_types
import cashbuddy.shared.generated.resources.tx_list_filter_expenses
import cashbuddy.shared.generated.resources.tx_list_filter_income
import cashbuddy.shared.generated.resources.tx_list_filters_chip
import cashbuddy.shared.generated.resources.tx_list_title
import cashbuddy.shared.generated.resources.tx_list_total_count
import com.cashbuddy.domain.model.TimePeriod
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.presentation.components.EditTransactionDialog
import com.cashbuddy.presentation.components.EmptyStateView
import com.cashbuddy.presentation.components.PaisaPalFilterChip
import com.cashbuddy.presentation.components.TransactionCard
import com.cashbuddy.presentation.components.TransactionListSkeleton
import com.cashbuddy.presentation.components.formatCurrency
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.CashBuddyTypography
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.transactions.components.CustomDateRangeDialog
import com.cashbuddy.presentation.transactions.components.TransactionAdvancedFilterSheet
import com.cashbuddy.presentation.transactions.components.TransactionSearchBar
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionListScreen(
    viewModel: TransactionListViewModel,
    onNavigateToDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCustomRangeDialog by rememberSaveable { mutableStateOf(false) }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisibleItemIndex = listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: 0
            val totalItems = listState.layoutInfo.totalItemsCount
            totalItems > 0 && lastVisibleItemIndex >= totalItems - 5
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && !state.isLoadingMore && !state.isEndReached) {
            viewModel.loadNextPage()
        }
    }

    val onTxClick: (Long) -> Unit = remember(onNavigateToDetail) {
        { id -> onNavigateToDetail(id) }
    }
    val onTxLongClick: (Transaction) -> Unit = remember(viewModel) {
        { tx -> viewModel.onStartEditTransaction(tx) }
    }

    val bottomClearance = com.cashbuddy.presentation.components
        .floatingBottomBarBottomPadding()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        if (state.isLoading) {
            TransactionListSkeleton(modifier = Modifier.padding(innerPadding))
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Header & Search & Filters Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.tx_list_title),
                        style = CashBuddyTypography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    val hasActiveFilters = state.minAmount != null || state.maxAmount != null || state.selectedCategoryId != null || state.selectedAccountId != null
                    TransactionSearchBar(
                        query = state.searchQuery,
                        onQueryChange = viewModel::onSearchQueryChanged,
                        hasActiveFilters = hasActiveFilters,
                        onFilterClick = { showFilterSheet = true }
                    )

                    val typeLabel = when (state.selectedType) {
                        TransactionType.DEBIT -> stringResource(Res.string.tx_list_filter_expenses)
                        TransactionType.CREDIT -> stringResource(Res.string.tx_list_filter_income)
                        null -> stringResource(Res.string.tx_list_filter_all_types)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PaisaPalFilterChip(
                            selected = hasActiveFilters || state.selectedType != null,
                            onClick = { showFilterSheet = true },
                            label = stringResource(Res.string.tx_list_filters_chip, state.selectedPeriod.displayName, typeLabel)
                        )
                        state.selectedCategoryId?.let { catId ->
                            val catName = state.categories.find { it.id == catId }?.name
                            if (catName != null) {
                                PaisaPalFilterChip(
                                    selected = true,
                                    onClick = { viewModel.onCategorySelected(null) },
                                    label = "$catName ×"
                                )
                            }
                        }
                        state.selectedAccountId?.let { accId ->
                            val accName = state.accounts.find { it.id == accId }?.name
                            if (accName != null) {
                                PaisaPalFilterChip(
                                    selected = true,
                                    onClick = { viewModel.onAccountSelected(null) },
                                    label = "$accName ×"
                                )
                            }
                        }
                        if (state.minAmount != null || state.maxAmount != null) {
                            val minLabel = state.minAmount?.toInt()?.toString() ?: "0"
                            val maxLabel = state.maxAmount?.toInt()?.toString() ?: "∞"
                            PaisaPalFilterChip(
                                selected = true,
                                onClick = { viewModel.onAmountRangeSelected(null, null) },
                                label = "₹$minLabel–₹$maxLabel ×"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(Res.string.tx_list_total_count, state.totalCount),
                            style = CashBuddyTypography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (state.totalDebit > 0) {
                                Text(
                                    text = "-${formatCurrency(state.totalDebit, includeSymbol = true)}",
                                    style = CashBuddyTypography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DangerRed
                                )
                            }
                            if (state.totalCredit > 0) {
                                Text(
                                    text = "+${formatCurrency(state.totalCredit, includeSymbol = true)}",
                                    style = CashBuddyTypography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AccentEmerald
                                )
                            }
                        }
                    }
                }

                // High-performance LazyColumn for Transactions
                if (state.filteredTransactions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateView(
                            painter = painterResource(Res.drawable.ic_search),
                            title = stringResource(Res.string.tx_list_empty_title),
                            subtitle = stringResource(Res.string.tx_list_empty_subtitle)
                        )
                    }
                } else {
                    val generalCat = stringResource(Res.string.tx_general_category)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 8.dp,
                            end = 16.dp,
                            bottom = bottomClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = state.filteredTransactions,
                            key = { it.id },
                            contentType = { it.type }
                        ) { tx ->
                            TransactionCard(
                                transaction = tx,
                                categoryName = tx.categoryName ?: generalCat,
                                onClick = { onTxClick(tx.id) },
                                onLongClick = { onTxLongClick(tx) },
                                onEditClick = { onTxLongClick(tx) }
                            )
                        }

                        if (state.isLoadingMore) {
                            item(key = "loading_more_indicator") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Transaction Dialog Overlay
    state.editingTransaction?.let { txToEdit ->
        EditTransactionDialog(
            initialAmount = txToEdit.amount,
            initialType = txToEdit.type,
            initialMerchant = txToEdit.merchant,
            initialCategoryId = txToEdit.categoryId,
            categories = state.categories,
            accounts = state.accounts,
            initialAccountId = txToEdit.accountId,
            title = stringResource(Res.string.dialog_edit_tx_title),
            confirmButtonText = stringResource(Res.string.dialog_edit_tx_save_changes),
            onDismiss = viewModel::onDismissEditTransaction,
            onConfirmWithAccount = { amount, type, merchant, categoryId, accountId ->
                viewModel.updateTransaction(
                    id = txToEdit.id,
                    amount = amount,
                    type = type,
                    merchant = merchant,
                    categoryId = categoryId,
                    accountId = accountId
                )
            }
        )
    }

    // Advanced Filter ModalBottomSheet
    if (showFilterSheet) {
        TransactionAdvancedFilterSheet(
            sheetState = sheetState,
            initialMinAmount = state.minAmount,
            initialMaxAmount = state.maxAmount,
            selectedCategoryId = state.selectedCategoryId,
            categories = state.categories,
            selectedAccountId = state.selectedAccountId,
            accounts = state.accounts,
            selectedPeriod = state.selectedPeriod,
            selectedType = state.selectedType,
            onPeriodSelect = { period ->
                if (period == TimePeriod.CUSTOM) {
                    showFilterSheet = false
                    showCustomRangeDialog = true
                } else {
                    viewModel.onPeriodSelected(period)
                }
            },
            onTypeSelect = viewModel::onTypeSelected,
            onDismissRequest = { showFilterSheet = false },
            onApply = { min, max ->
                viewModel.onAmountRangeSelected(min, max)
                showFilterSheet = false
            },
            onCategorySelect = viewModel::onCategorySelected,
            onAccountSelect = viewModel::onAccountSelected,
            onResetAll = {
                viewModel.onPeriodSelected(TimePeriod.THIS_MONTH)
                viewModel.onTypeSelected(null)
                viewModel.onAmountRangeSelected(null, null)
                viewModel.onCategorySelected(null)
                viewModel.onAccountSelected(null)
            }
        )
    }

    // Custom Date Range Dialog
    if (showCustomRangeDialog) {
        CustomDateRangeDialog(
            onDismiss = { showCustomRangeDialog = false },
            onRangeSelected = { start, end ->
                viewModel.onCustomDateRangeSelected(start, end)
                showCustomRangeDialog = false
            }
        )
    }
}
