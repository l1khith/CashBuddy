package com.cashbuddy.presentation.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_confirm
import cashbuddy.shared.generated.resources.action_discard
import cashbuddy.shared.generated.resources.action_edit
import cashbuddy.shared.generated.resources.action_save
import cashbuddy.shared.generated.resources.add_tx_loan_checkbox
import cashbuddy.shared.generated.resources.add_tx_method_card
import cashbuddy.shared.generated.resources.add_tx_method_cash
import cashbuddy.shared.generated.resources.add_tx_method_upi
import cashbuddy.shared.generated.resources.add_tx_payment_method
import cashbuddy.shared.generated.resources.cd_back
import cashbuddy.shared.generated.resources.dialog_edit_tx_review_title
import cashbuddy.shared.generated.resources.dialog_edit_tx_save_changes
import cashbuddy.shared.generated.resources.dialog_edit_tx_save_confirm
import cashbuddy.shared.generated.resources.ic_edit
import cashbuddy.shared.generated.resources.review_action_ignore_app
import cashbuddy.shared.generated.resources.review_action_keep_receiving
import cashbuddy.shared.generated.resources.review_assigned_category_label
import cashbuddy.shared.generated.resources.review_detected_via
import cashbuddy.shared.generated.resources.review_empty_subtitle
import cashbuddy.shared.generated.resources.review_empty_title
import cashbuddy.shared.generated.resources.review_filter_all
import cashbuddy.shared.generated.resources.review_filter_high
import cashbuddy.shared.generated.resources.review_filter_medium
import cashbuddy.shared.generated.resources.review_ignore_prompt_message
import cashbuddy.shared.generated.resources.review_ignore_prompt_title
import cashbuddy.shared.generated.resources.review_inbox_subtitle
import cashbuddy.shared.generated.resources.review_inbox_title
import cashbuddy.shared.generated.resources.review_pending_count
import cashbuddy.shared.generated.resources.review_quick_confirm_all
import cashbuddy.shared.generated.resources.tx_unknown_merchant
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.presentation.components.ConfidenceIndicator
import com.cashbuddy.presentation.components.EditTransactionDialog
import com.cashbuddy.presentation.components.formatCurrency
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.CashBuddyTypography
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.PrimaryIndigo
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.RadiusMedium
import com.cashbuddy.presentation.theme.getCategoryColor
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.presentation.components.EmptyStateView
import com.cashbuddy.presentation.theme.ExpenseCrimson
import com.cashbuddy.presentation.theme.IncomeEmerald
import com.cashbuddy.presentation.theme.TrustBluePrimary
import kotlinx.coroutines.flow.collectLatest

@Composable
fun ReviewScreen(
    viewModel: ReviewViewModel,
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingTransactionId by rememberSaveable { mutableStateOf<Long?>(null) }
    val editingTransaction = state.transactions.find { it.id == editingTransactionId }
    var packageToIgnorePrompt by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is ReviewEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = TrustBluePrimary)
            }
        } else {
            val filteredTransactions = androidx.compose.runtime.remember(state.transactions, state.selectedConfidenceFilter) {
                state.transactions.filter {
                    it.confidence >= state.selectedConfidenceFilter
                }
            }

            val onConfirmTx: (Long) -> Unit = androidx.compose.runtime.remember(viewModel) {
                { id -> viewModel.processIntent(ReviewIntent.ConfirmTransaction(id)) }
            }
            val onRejectTx: (com.cashbuddy.domain.model.Transaction) -> Unit = androidx.compose.runtime.remember(viewModel) {
                { tx ->
                    viewModel.processIntent(ReviewIntent.RejectTransaction(tx.id))
                    if (viewModel.onTransactionDiscarded(tx.sourceApp)) {
                        packageToIgnorePrompt = tx.sourceApp
                    }
                }
            }
            val onEditTx: (Long) -> Unit = androidx.compose.runtime.remember {
                { id -> editingTransactionId = id }
            }
            val onCategoryChangeTx: (Long, Long) -> Unit = androidx.compose.runtime.remember(viewModel) {
                { txId, newCatId -> viewModel.processIntent(ReviewIntent.ModifyCategory(txId, newCatId)) }
            }
            val onPaymentMethodChangeTx: (Long, String) -> Unit = androidx.compose.runtime.remember(viewModel) {
                { txId, method -> viewModel.updatePaymentMethod(txId, method) }
            }
            val onLoanStatusChangeTx: (Long, Boolean) -> Unit = androidx.compose.runtime.remember(viewModel) {
                { txId, isLoan -> viewModel.toggleLoanStatus(txId, isLoan) }
            }
            val onAccountChangeTx: (Long, Long) -> Unit = androidx.compose.runtime.remember(viewModel) {
                { txId, accId -> viewModel.updateTransactionAccount(txId, accId) }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                item {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = onNavigateBack,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(Res.string.cd_back),
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                Text(
                                    text = stringResource(Res.string.review_inbox_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TrustBluePrimary.copy(alpha = 0.15f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = stringResource(Res.string.review_pending_count, state.transactions.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TrustBluePrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(Res.string.review_inbox_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Confidence Filter Chips
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = state.selectedConfidenceFilter == 0.0f,
                            onClick = { viewModel.processIntent(ReviewIntent.FilterByConfidence(0.0f)) },
                            label = { Text(stringResource(Res.string.review_filter_all, state.transactions.size)) }
                        )
                        FilterChip(
                            selected = state.selectedConfidenceFilter == 0.85f,
                            onClick = { viewModel.processIntent(ReviewIntent.FilterByConfidence(0.85f)) },
                            label = { Text(stringResource(Res.string.review_filter_high, state.highConfidenceCount)) }
                        )
                        FilterChip(
                            selected = state.selectedConfidenceFilter == 0.50f,
                            onClick = { viewModel.processIntent(ReviewIntent.FilterByConfidence(0.50f)) },
                            label = { Text(stringResource(Res.string.review_filter_medium)) }
                        )
                    }
                }

                // Batch Confirm All High-Confidence Button
                if (state.highConfidenceCount > 0 && state.selectedConfidenceFilter != 0.85f) {
                    item {
                        Button(
                            onClick = { viewModel.processIntent(ReviewIntent.ConfirmAllHighConfidence) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = IncomeEmerald),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(Res.string.review_quick_confirm_all, state.highConfidenceCount),
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                // Empty State or Transactions List
                if (filteredTransactions.isEmpty()) {
                    item {
                        EmptyStateView(
                            imageVector = Icons.Default.CheckCircle,
                            title = stringResource(Res.string.review_empty_title),
                            subtitle = stringResource(Res.string.review_empty_subtitle)
                        )
                    }
                } else {
                    items(
                        items = filteredTransactions,
                        key = { it.id },
                        contentType = { "pending_review_transaction" }
                    ) { tx ->
                        PendingReviewCard(
                            transaction = tx,
                            allCategories = state.allCategories,
                            accounts = state.accounts,
                            onConfirm = { onConfirmTx(tx.id) },
                            onReject = { onRejectTx(tx) },
                            onEdit = { onEditTx(tx.id) },
                            onCategoryChange = { newCatId -> onCategoryChangeTx(tx.id, newCatId) },
                            onAccountChange = { accId -> onAccountChangeTx(tx.id, accId) },
                            onPaymentMethodChange = { method -> onPaymentMethodChangeTx(tx.id, method) },
                            onLoanStatusChange = { isLoan -> onLoanStatusChangeTx(tx.id, isLoan) }
                        )
                    }
                }
            }
        }

        if (packageToIgnorePrompt != null) {
            val pkg = packageToIgnorePrompt!!
            AlertDialog(
                onDismissRequest = { packageToIgnorePrompt = null },
                title = { Text(stringResource(Res.string.review_ignore_prompt_title)) },
                text = { Text(stringResource(Res.string.review_ignore_prompt_message, pkg)) },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.ignorePackage(pkg)
                            viewModel.clearDiscardCount(pkg)
                            packageToIgnorePrompt = null
                        }
                    ) {
                        Text(stringResource(Res.string.review_action_ignore_app))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            viewModel.clearDiscardCount(pkg)
                            packageToIgnorePrompt = null
                        }
                    ) {
                        Text(stringResource(Res.string.review_action_keep_receiving))
                    }
                }
            )
        }

        if (editingTransaction != null) {
            val txToEdit = editingTransaction
            EditTransactionDialog(
                initialAmount = txToEdit.amount,
                initialType = txToEdit.type,
                initialMerchant = txToEdit.merchant,
                initialCategoryId = txToEdit.categoryId,
                categories = state.allCategories,
                accounts = state.accounts,
                initialAccountId = txToEdit.accountId,
                title = stringResource(Res.string.dialog_edit_tx_review_title),
                confirmButtonText = stringResource(Res.string.dialog_edit_tx_save_changes),
                actionButtonText = stringResource(Res.string.dialog_edit_tx_save_confirm),
                onActionWithAccount = { amount, type, merchant, categoryId, accountId ->
                    viewModel.processIntent(
                        ReviewIntent.UpdateAndConfirmTransaction(
                            transactionId = txToEdit.id,
                            amount = amount,
                            type = type,
                            merchant = merchant,
                            categoryId = categoryId,
                            accountId = accountId
                        )
                    )
                    editingTransactionId = null
                },
                onDismiss = { editingTransactionId = null },
                onConfirmWithAccount = { amount, type, merchant, categoryId, accountId ->
                    viewModel.processIntent(
                        ReviewIntent.UpdatePendingTransaction(
                            transactionId = txToEdit.id,
                            amount = amount,
                            type = type,
                            merchant = merchant,
                            categoryId = categoryId,
                            accountId = accountId
                        )
                    )
                    editingTransactionId = null
                }
            )
        }
    }
}

@Composable
private fun PendingReviewCard(
    transaction: Transaction,
    allCategories: List<com.cashbuddy.domain.model.Category>,
    accounts: List<com.cashbuddy.domain.model.Account> = emptyList(),
    onConfirm: () -> Unit,
    onReject: () -> Unit,
    onEdit: () -> Unit,
    onCategoryChange: (Long) -> Unit,
    onAccountChange: (Long) -> Unit = {},
    onPaymentMethodChange: (String) -> Unit,
    onLoanStatusChange: (Boolean) -> Unit
) {
    val isDebit = transaction.type == TransactionType.DEBIT
    val prefix = if (isDebit) "-₹" else "+₹"
    val amountColor = if (isDebit) MaterialTheme.colorScheme.onSurface else AccentEmerald
    val categoryColor = getCategoryColor(transaction.categoryName)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RadiusLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            // Amount & Confidence Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$prefix${formatCurrency(transaction.amount)}",
                    style = CashBuddyTypography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                ConfidenceIndicator(confidence = transaction.confidence)
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Merchant & Source
            Text(
                text = transaction.merchant.ifBlank { stringResource(Res.string.tx_unknown_merchant) },
                style = CashBuddyTypography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(Res.string.review_detected_via, com.cashbuddy.platform.getApplicationLabel(transaction.sourceApp)),
                style = CashBuddyTypography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Raw notification text preview
            if (transaction.rawText.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RadiusMedium)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(10.dp)
                ) {
                    Text(
                        text = transaction.rawText,
                        style = CashBuddyTypography.bodySmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Category Quick-Chip Selector
            Text(
                text = stringResource(Res.string.review_assigned_category_label),
                style = CashBuddyTypography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allCategories.forEach { category ->
                    val isSelected = category.id == transaction.categoryId
                    val catColor = getCategoryColor(category.name)
                    Box(
                        modifier = Modifier
                            .clip(RadiusMedium)
                            .background(
                                if (isSelected) catColor.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            )
                            .clickable { onCategoryChange(category.id) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = category.name,
                            style = CashBuddyTypography.labelMedium,
                            color = if (isSelected) catColor else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Account / Bank Quick-Chip Selector (when user has multiple accounts)
            if (accounts.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Bank / Account",
                    style = CashBuddyTypography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accounts.forEach { acc ->
                        val isSelected = acc.id == transaction.accountId
                        val chipColor = MaterialTheme.colorScheme.primary
                        Box(
                            modifier = Modifier
                                .clip(RadiusMedium)
                                .background(
                                    if (isSelected) chipColor.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                )
                                .clickable { onAccountChange(acc.id) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = acc.name,
                                style = CashBuddyTypography.labelMedium,
                                color = if (isSelected) chipColor else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Payment Method Quick-Chip Selector (DEBIT only — income has no payment
            // method/loan semantics: the pipeline defaults UPI for CREDIT and the
            // loan math only applies to type = 'DEBIT').
            if (isDebit) {
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(Res.string.add_tx_payment_method),
                    style = CashBuddyTypography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "UPI" to Res.string.add_tx_method_upi,
                        "Card" to Res.string.add_tx_method_card,
                        "Cash" to Res.string.add_tx_method_cash
                    ).forEach { (methodKey, labelRes) ->
                        val isSelected = transaction.paymentMethod.equals(methodKey, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onPaymentMethodChange(methodKey) },
                            label = {
                                Text(
                                    text = stringResource(labelRes),
                                    style = CashBuddyTypography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Loan Checkbox
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onLoanStatusChange(!transaction.isLoanGiven) }
                ) {
                    Checkbox(
                        checked = transaction.isLoanGiven,
                        onCheckedChange = { onLoanStatusChange(it) }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(Res.string.add_tx_loan_checkbox),
                        style = CashBuddyTypography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Action Buttons (Discard, Edit, Confirm)
            val discardLabel = stringResource(Res.string.action_discard)
            val editLabel = stringResource(Res.string.action_edit)
            val confirmLabel = stringResource(Res.string.action_confirm)
            val fontScale = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val iconOnlySecondary = maxWidth < 260.dp || (maxWidth < 300.dp && fontScale > 1.25f)
                val isCompact = maxWidth < 330.dp || fontScale > 1.15f
                val btnPadding = PaddingValues(
                    horizontal = if (isCompact) 6.dp else 10.dp,
                    vertical = 10.dp
                )
                val iconSize = if (isCompact) 14.dp else 16.dp
                val labelStyle = if (isCompact) {
                    CashBuddyTypography.labelLarge.copy(fontSize = 12.sp)
                } else {
                    CashBuddyTypography.labelLarge
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(if (iconOnlySecondary) 0.55f else 1.05f),
                        contentPadding = btnPadding,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                        shape = RadiusMedium
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = discardLabel,
                            modifier = Modifier.size(iconSize),
                            tint = DangerRed
                        )
                        if (!iconOnlySecondary) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = discardLabel,
                                style = labelStyle,
                                color = DangerRed,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(if (iconOnlySecondary) 0.55f else 0.85f),
                        contentPadding = btnPadding,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        shape = RadiusMedium
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_edit),
                            contentDescription = editLabel,
                            modifier = Modifier.size(iconSize),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        if (!iconOnlySecondary) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = editLabel,
                                style = labelStyle,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1.25f),
                        contentPadding = btnPadding,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                        shape = RadiusMedium
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = confirmLabel,
                            modifier = Modifier.size(iconSize),
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = confirmLabel,
                            style = labelStyle,
                            color = Color.White,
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
