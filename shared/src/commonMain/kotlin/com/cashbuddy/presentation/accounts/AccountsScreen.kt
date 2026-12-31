package com.cashbuddy.presentation.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType
import com.cashbuddy.platform.TrackUxOverlay
import com.cashbuddy.presentation.components.GenericListSkeleton
import com.cashbuddy.presentation.components.formatCurrency
import com.cashbuddy.presentation.testing.TestTags
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.RadiusMedium
import com.cashbuddy.presentation.theme.cashBuddySwitchColors
import kotlinx.coroutines.flow.collectLatest

private val BALANCE_INPUT_REGEX = Regex("""^-?\d*\.?\d{0,2}$""")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAccountTransactions: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var isCreatingNew by rememberSaveable { mutableStateOf(false) }
    var mergeSourceAccount by remember { mutableStateOf<Account?>(null) }
    var destroyTargetAccount by remember { mutableStateOf<Account?>(null) }

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Banks & Accounts",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(
                        onClick = {
                            editingAccount = null
                            isCreatingNew = true
                        },
                        modifier = Modifier.testTag(TestTags.ACCOUNTS_ADD_BUTTON)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Bank or Account"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (state.isLoading) {
            GenericListSkeleton(rows = 4, modifier = Modifier.padding(innerPadding))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Summary Card
                item(key = "summary") {
                    AccountsSummaryCard(
                        totalLiquid = state.totalLiquidBalance,
                        creditCardDue = state.totalCreditCardDue,
                        accountCount = state.accounts.size
                    )
                }

                // Account Rows
                items(
                    items = state.accounts,
                    key = { it.id }
                ) { account ->
                    AccountRowCard(
                        account = account,
                        onClick = { onNavigateToAccountTransactions(account.id) },
                        onEditClick = {
                            editingAccount = account
                            isCreatingNew = false
                        }
                    )
                }
            }
        }
    }

    // Single ModalBottomSheet at a time (Apple HIG Sheets guideline)
    if (isCreatingNew || editingAccount != null) {
        val target = editingAccount
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        TrackUxOverlay("AccountEditSheet")
        ModalBottomSheet(
            onDismissRequest = {
                isCreatingNew = false
                editingAccount = null
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            AccountEditorSheetContent(
                existing = target,
                canMerge = target != null && state.accounts.any { it.id != target.id },
                onCancel = {
                    isCreatingNew = false
                    editingAccount = null
                },
                onSave = { name, type, last4, targetBalance, isPrimary, includeInTotal ->
                    viewModel.saveAccount(
                        existingId = target?.id,
                        name = name,
                        type = type,
                        last4 = last4,
                        targetBalance = targetBalance,
                        isPrimary = isPrimary,
                        includeInTotal = includeInTotal
                    )
                    isCreatingNew = false
                    editingAccount = null
                },
                onMergeClick = {
                    if (target != null) {
                        isCreatingNew = false
                        editingAccount = null
                        mergeSourceAccount = target
                    }
                },
                onDeleteClick = {
                    if (target != null) {
                        isCreatingNew = false
                        editingAccount = null
                        destroyTargetAccount = target
                    }
                }
            )
        }
    }

    // Non-stacked AlertDialog for destroying an account
    val destroyTarget = destroyTargetAccount
    if (destroyTarget != null) {
        TrackUxOverlay("DeleteAccountDialog")
        AlertDialog(
            onDismissRequest = { destroyTargetAccount = null },
            title = {
                Text(
                    text = "Destroy \"${destroyTarget.name}\"?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Choose what to do with transactions linked to ${destroyTarget.name}:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            viewModel.destroyAccount(destroyTarget, deleteTransactions = false)
                            destroyTargetAccount = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Move Transactions to Primary & Destroy", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.destroyAccount(destroyTarget, deleteTransactions = true)
                            destroyTargetAccount = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Destroy Account & All Transactions", color = MaterialTheme.colorScheme.error, maxLines = 1)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { destroyTargetAccount = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Non-stacked AlertDialog for merging accounts
    val mergeSource = mergeSourceAccount
    if (mergeSource != null) {
        val mergeTargets = state.accounts.filter { it.id != mergeSource.id }
        TrackUxOverlay("MergeAccountDialog")
        AlertDialog(
            onDismissRequest = { mergeSourceAccount = null },
            title = {
                Text(
                    text = "Merge \"${mergeSource.name}\" into",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "All transactions and balance adjustments from ${mergeSource.name} will move into the selected bank.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    mergeTargets.forEach { dest ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RadiusMedium)
                                .clickable {
                                    viewModel.mergeAccount(mergeSource.id, dest.id)
                                    mergeSourceAccount = null
                                },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RadiusMedium
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = dest.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatCurrency(dest.balance, dest.currency, includeSymbol = true),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mergeSourceAccount = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AccountsSummaryCard(
    totalLiquid: Double,
    creditCardDue: Double,
    accountCount: Int
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                shape = RadiusLarge
            ),
        shape = RadiusLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total Active Balance",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$accountCount active",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = formatCurrency(totalLiquid, "INR", includeSymbol = true),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (totalLiquid < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            if (creditCardDue > 0.0) {
                Text(
                    text = "Credit Card Due: ${formatCurrency(creditCardDue, "INR", includeSymbol = true)} (tracked separately)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
private fun AccountRowCard(
    account: Account,
    onClick: () -> Unit,
    onEditClick: () -> Unit
) {
    val accent = AccountUiUtils.accentColorFor(account.type)
    val isCreditDue = account.type == AccountType.CREDIT_CARD && account.balance < 0.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                shape = RadiusLarge
            ).clip(RadiusLarge)
            .clickable(onClick = onClick),
        shape = RadiusLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AccountUiUtils.iconFor(account.type),
                    contentDescription = AccountUiUtils.typeLabel(account.type),
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (account.isPrimary) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Primary Account",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                val metaParts = buildList {
                    add(AccountUiUtils.shortTag(account))
                    if (!account.includeInTotal) add("Excluded from total")
                }
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                val formatted = if (isCreditDue) {
                    "Due ${formatCurrency(-account.balance, account.currency, includeSymbol = true)}"
                } else {
                    formatCurrency(account.balance, account.currency, includeSymbol = true)
                }
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isCreditDue -> MaterialTheme.colorScheme.tertiary
                        account.balance < 0.0 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.secondary
                    },
                    maxLines = 1
                )
            }

            IconButton(
                onClick = onEditClick,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit ${account.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AccountEditorSheetContent(
    existing: Account?,
    canMerge: Boolean,
    onCancel: () -> Unit,
    onSave: (name: String, type: AccountType, last4: String?, targetBalance: Double, isPrimary: Boolean, includeInTotal: Boolean) -> Unit,
    onMergeClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var type by rememberSaveable(existing?.id) { mutableStateOf(existing?.type ?: AccountType.BANK) }
    var last4 by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.number?.takeLast(4)?.filter { it.isDigit() } ?: "")
    }
    var balanceText by rememberSaveable(existing?.id) {
        val bal = existing?.balance ?: 0.0
        mutableStateOf(if (bal % 1.0 == 0.0) bal.toLong().toString() else bal.toString())
    }
    var isPrimary by rememberSaveable(existing?.id) { mutableStateOf(existing?.isPrimary ?: false) }
    var includeInTotal by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.includeInTotal ?: (type != AccountType.CREDIT_CARD))
    }

    val parsedBalance = balanceText.toDoubleOrNull()
    val isSaveEnabled = name.trim().isNotEmpty() && parsedBalance != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag(TestTags.ACCOUNTS_ADD_DIALOG_CANCEL)
            ) {
                Text("Cancel")
            }
            Text(
                text = if (existing == null) "Add Bank / Account" else "Edit Account",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                enabled = isSaveEnabled,
                onClick = {
                    onSave(
                        name.trim(),
                        type,
                        last4.takeIf { it.length == 4 },
                        parsedBalance ?: 0.0,
                        isPrimary,
                        includeInTotal
                    )
                }
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Bank or Account Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "Account Type",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AccountType.entries.forEach { accType ->
                FilterChip(
                    selected = type == accType,
                    onClick = {
                        type = accType
                        if (existing == null) {
                            includeInTotal = accType != AccountType.CREDIT_CARD
                        }
                    },
                    label = { Text(AccountUiUtils.typeLabel(accType), maxLines = 1, softWrap = false) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = balanceText,
                onValueChange = { input ->
                    if (input.isEmpty() || input == "-" || BALANCE_INPUT_REGEX.matches(input)) {
                        balanceText = input
                    }
                },
                label = { Text(if (type == AccountType.CREDIT_CARD) "Balance (-ve = Due)" else "Current Balance (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1.3f)
            )
            OutlinedTextField(
                value = last4,
                onValueChange = { input ->
                    last4 = input.filter { it.isDigit() }.take(4)
                },
                label = { Text("Last 4 Digits") },
                placeholder = { Text("4321") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.9f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Primary Account", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(
                    "Default bank for manual entry and primary routing",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = isPrimary,
                onCheckedChange = { isPrimary = it },
                colors = cashBuddySwitchColors()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Include in Total Balance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(
                    "Show inside Home's Total Active Balance",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = includeInTotal,
                onCheckedChange = { includeInTotal = it },
                colors = cashBuddySwitchColors()
            )
        }

        if (existing != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (canMerge) {
                    OutlinedButton(
                        onClick = onMergeClick,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Merge Into...", maxLines = 1, softWrap = false)
                    }
                }
                if (canMerge) {
                    OutlinedButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Destroy", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        Button(
            onClick = {
                onSave(
                    name.trim(),
                    type,
                    last4.takeIf { it.length == 4 },
                    parsedBalance ?: 0.0,
                    isPrimary,
                    includeInTotal
                )
            },
            enabled = isSaveEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
        ) {
            Text(if (existing == null) "Create Account" else "Save Changes", fontWeight = FontWeight.Bold)
        }
    }
}
