package com.cashbuddy.presentation.addtransaction

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_discard
import cashbuddy.shared.generated.resources.action_keep_editing
import cashbuddy.shared.generated.resources.add_tx_account
import cashbuddy.shared.generated.resources.add_tx_amount_header
import cashbuddy.shared.generated.resources.add_tx_choose_account
import cashbuddy.shared.generated.resources.add_tx_choose_category
import cashbuddy.shared.generated.resources.add_tx_helper_add_account
import cashbuddy.shared.generated.resources.add_tx_helper_enter_amount
import cashbuddy.shared.generated.resources.add_tx_loan_checkbox
import cashbuddy.shared.generated.resources.add_tx_manual_entry
import cashbuddy.shared.generated.resources.add_tx_merchant_hint
import cashbuddy.shared.generated.resources.add_tx_method_card
import cashbuddy.shared.generated.resources.add_tx_method_cash
import cashbuddy.shared.generated.resources.add_tx_method_upi
import cashbuddy.shared.generated.resources.add_tx_notes_hint
import cashbuddy.shared.generated.resources.add_tx_payment_method
import cashbuddy.shared.generated.resources.add_tx_save_button
import cashbuddy.shared.generated.resources.add_tx_saved
import cashbuddy.shared.generated.resources.add_tx_success_banner
import cashbuddy.shared.generated.resources.add_tx_title
import cashbuddy.shared.generated.resources.cd_back
import cashbuddy.shared.generated.resources.dialog_discard_message
import cashbuddy.shared.generated.resources.dialog_discard_title
import cashbuddy.shared.generated.resources.dialog_edit_tx_category_label
import cashbuddy.shared.generated.resources.tx_type_expense
import cashbuddy.shared.generated.resources.tx_type_income
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.platform.BackHandler
import com.cashbuddy.platform.LocalFeedbackController
import com.cashbuddy.platform.LocalUxFrictionRecorder
import com.cashbuddy.platform.TrackUxOverlay
import com.cashbuddy.platform.trackUxBounds
import com.cashbuddy.presentation.components.CustomNumpad
import com.cashbuddy.presentation.components.GenericListSkeleton
import com.cashbuddy.presentation.components.formatCurrency
import com.cashbuddy.presentation.testing.TestTags
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.ExpenseContainerDark
import com.cashbuddy.presentation.theme.IncomeContainerDark
import com.cashbuddy.presentation.theme.PrimaryCtaFg
import com.cashbuddy.presentation.theme.PrimaryIndigo
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.RadiusMedium
import com.cashbuddy.presentation.theme.getCategoryColor
import com.cashbuddy.presentation.theme.tabularNums
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(
    viewModel: AddTransactionViewModel,
    prefilledId: Long? = null,
    prefilledUtr: String? = null,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var amountString by rememberSaveable { mutableStateOf("") }
    var selectedType by rememberSaveable { mutableStateOf(TransactionType.DEBIT) }
    var merchant by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    var paymentMethod by rememberSaveable { mutableStateOf("UPI") }
    var isLoanGiven by rememberSaveable { mutableStateOf(false) }
    var hasInitializedPrefill by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }

    val defaultCreditMerchant = stringResource(Res.string.tx_type_income)
    val defaultDebitMerchant = stringResource(Res.string.add_tx_manual_entry)

    val hasUnsavedChanges = (amountString.isNotBlank() && amountString != "0") || merchant.isNotBlank()

    BackHandler(enabled = hasUnsavedChanges) {
        showDiscardDialog = true
    }

    LaunchedEffect(prefilledUtr) {
        if (!prefilledUtr.isNullOrBlank()) {
            viewModel.setPrefilledUtr(prefilledUtr)
            if (notes.isBlank()) {
                notes = "UPI Ref: $prefilledUtr"
            }
        }
    }

    LaunchedEffect(prefilledId) {
        if (!hasInitializedPrefill && prefilledId != null && prefilledId > 0L) {
            hasInitializedPrefill = true
            viewModel.prefillTransaction(prefilledId) { amt, type, merch, catId, accId, nts ->
                amountString = if (amt == amt.toLong().toDouble()) amt.toLong().toString() else amt.toString()
                selectedType = type
                merchant = merch
                selectedCategoryId = catId
                selectedAccountId = accId
                notes = nts ?: ""
            }
        }
    }

    LaunchedEffect(state.categories, state.accounts) {
        if (selectedCategoryId == null && state.categories.isNotEmpty()) {
            selectedCategoryId = state.suggestedCategoryId ?: state.categories.first().id
        }
        if (selectedAccountId == null && state.accounts.isNotEmpty()) {
            selectedAccountId = state.accounts.firstOrNull { it.isPrimary }?.id ?: state.accounts.first().id
        }
    }

    LaunchedEffect(state.suggestedCategoryId) {
        if (selectedCategoryId == null && state.suggestedCategoryId != null) {
            selectedCategoryId = state.suggestedCategoryId
        }
    }

    LaunchedEffect(state.defaultMerchant) {
        if (merchant.isBlank() && state.defaultMerchant.isNotBlank()) {
            merchant = state.defaultMerchant
        }
    }

    val feedback = LocalFeedbackController.current
    var showSavedCheck by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.savedEffect.collectLatest {
            feedback.confirm()
            showSavedCheck = true
            delay(420)
            onNavigateBack()
        }
    }

    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        if (state.isLoading) {
            GenericListSkeleton(rows = 4, modifier = Modifier.padding(innerPadding))
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { if (hasUnsavedChanges) showDiscardDialog = true else onNavigateBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.cd_back),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = stringResource(Res.string.add_tx_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(48.dp))
                }

                // Type Toggle (Expense / Income — borderless tonal pills)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RadiusMedium)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isExpense = selectedType == TransactionType.DEBIT
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RadiusMedium)
                            .background(if (isExpense) ExpenseContainerDark else Color.Transparent)
                            .clickable { selectedType = TransactionType.DEBIT }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(Res.string.tx_type_expense),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isExpense) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isExpense) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }

                    val isIncome = selectedType == TransactionType.CREDIT
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RadiusMedium)
                            .background(if (isIncome) IncomeContainerDark else Color.Transparent)
                            .clickable { selectedType = TransactionType.CREDIT }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(Res.string.tx_type_income),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isIncome) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isIncome) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }

                // Big Hero Amount Display Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RadiusLarge,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(Res.string.add_tx_amount_header),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val displayAmount = if (amountString.isBlank()) "0.00" else amountString
                        val prefix = if (selectedType == TransactionType.DEBIT) "-₹" else "+₹"
                        val amountColor = if (selectedType == TransactionType.DEBIT) MaterialTheme.colorScheme.onSurface else AccentEmerald

                        Text(
                            text = "$prefix$displayAmount",
                            style = MaterialTheme.typography.displayLarge
                                .copy(fontSize = 42.sp)
                                .tabularNums(),
                            fontWeight = FontWeight.SemiBold,
                            color = amountColor,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 20.sp,
                                maxFontSize = 42.sp,
                                stepSize = 1.sp
                            )
                        )
                    }
                }

                // Frequent Amount Quick-Select Chips
                if (state.frequentAmounts.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.frequentAmounts.take(3).forEach { amt ->
                            val amtStr = if (amt % 1.0 == 0.0) amt.toLong().toString() else amt.toString()
                            Box(
                                modifier = Modifier
                                    .clip(RadiusMedium)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                    .clickable { amountString = amtStr }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "₹$amtStr",
                                    style = MaterialTheme.typography.labelMedium.tabularNums(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Tactile Custom Numpad
                CustomNumpad(
                    onDigitClick = { digit ->
                        if (amountString.length < 9) {
                            if (amountString == "0") {
                                amountString = digit
                            } else {
                                amountString += digit
                            }
                        }
                    },
                    onDecimalClick = {
                        if (!amountString.contains(".") && amountString.length < 8) {
                            amountString = if (amountString.isEmpty()) "0." else "$amountString."
                        }
                    },
                    onBackspaceClick = {
                        if (amountString.isNotEmpty()) {
                            amountString = amountString.dropLast(1)
                        }
                    }
                )

                // Merchant / Description
                OutlinedTextField(
                    value = merchant,
                    onValueChange = {
                        merchant = it
                        val suggestedId = viewModel.onMerchantChanged(it)
                        if (suggestedId != null) {
                            selectedCategoryId = suggestedId
                        }
                    },
                    label = { Text(stringResource(Res.string.add_tx_merchant_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.ADD_TX_MERCHANT_INPUT),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = RadiusMedium
                )

                // Recent Merchants Quick-Select Chips
                if (state.recentMerchants.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.recentMerchants.take(3).forEach { m ->
                            Box(
                                modifier = Modifier
                                    .clip(RadiusMedium)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .clickable {
                                        merchant = m
                                        val suggestedId = viewModel.onMerchantChanged(m)
                                        if (suggestedId != null) {
                                            selectedCategoryId = suggestedId
                                        }
                                    }.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = m,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Conditional Expense Fields: Category, Payment Method, Loan Checkbox
                if (selectedType == TransactionType.DEBIT) {
                    val selectedCat = state.categories.find { it.id == selectedCategoryId } ?: state.categories.firstOrNull()
                    val catColor = getCategoryColor(selectedCat?.name ?: "")
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RadiusMedium)
                            .clickable { showCategorySheet = true },
                        shape = RadiusMedium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                                Column {
                                    Text(
                                        text = stringResource(Res.string.dialog_edit_tx_category_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = selectedCat?.name ?: stringResource(Res.string.add_tx_choose_category),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Payment Method FilterChips
                    Text(
                        text = stringResource(Res.string.add_tx_payment_method),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "UPI" to Res.string.add_tx_method_upi,
                            "Card" to Res.string.add_tx_method_card,
                            "Cash" to Res.string.add_tx_method_cash
                        ).forEach { (methodKey, labelRes) ->
                            val isSelected = paymentMethod.equals(methodKey, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { paymentMethod = methodKey },
                                label = {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Loan Checkbox
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isLoanGiven = !isLoanGiven }
                    ) {
                        Checkbox(
                            checked = isLoanGiven,
                            onCheckedChange = { isLoanGiven = it }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(Res.string.add_tx_loan_checkbox),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Account Selection (T19 compact summary row -> ModalBottomSheet)
                if (state.accounts.isNotEmpty()) {
                    val selectedAcc = state.accounts.find { it.id == (selectedAccountId ?: state.accounts.firstOrNull()?.id) }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RadiusMedium)
                            .clickable { showAccountSheet = true },
                        shape = RadiusMedium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = stringResource(Res.string.add_tx_account),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = selectedAcc?.name ?: stringResource(Res.string.add_tx_choose_account),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (selectedAcc != null) {
                                    Text(
                                        text = formatCurrency(selectedAcc.balance, selectedAcc.currency, includeSymbol = true),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Notes Field
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(Res.string.add_tx_notes_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    shape = RadiusMedium
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Save Button
                val parsedAmount = amountString.toDoubleOrNull() ?: 0.0
                // accounts.id is FK-enforced (PRAGMA foreign_keys = ON); never save with a
                // nonexistent id. When nothing is selected, auto-resolve the first account;
                // save stays disabled until a real account can be resolved.
                val effectiveAccountId = selectedAccountId ?: state.accounts.firstOrNull()?.id
                val isSaveEnabled = parsedAmount > 0.0 && effectiveAccountId != null

                Button(
                    onClick = {
                        // Income must never inherit a stale EXPENSE selection: selectedCategoryId
                        // is only set from the Expense-mode category chips, so for CREDIT it is
                        // dead weight that can miscategorize income. The '?: 1L' tail only exists
                        // to satisfy the NOT NULL column when the category list is empty (seed
                        // guarantees an INCOME category, so the first two lookups normally win).
                        val effectiveCatId = if (selectedType == TransactionType.CREDIT) {
                            state.categories.find { it.type == com.cashbuddy.domain.model.CategoryType.INCOME }?.id
                                ?: state.categories.find { it.name.contains("Income", ignoreCase = true) }?.id
                                ?: 1L
                        } else {
                            selectedCategoryId ?: 1L
                        }
                        val accId = effectiveAccountId
                        if (parsedAmount > 0.0 && accId != null) {
                            viewModel.saveTransaction(
                                amount = parsedAmount,
                                type = selectedType,
                                merchant = merchant.ifBlank { if (selectedType == TransactionType.CREDIT) defaultCreditMerchant else defaultDebitMerchant },
                                categoryId = effectiveCatId,
                                accountId = accId,
                                notes = notes.ifBlank { null },
                                paymentMethod = if (selectedType == TransactionType.DEBIT) paymentMethod else "UPI",
                                isLoanGiven = if (selectedType == TransactionType.DEBIT) isLoanGiven else false
                            )
                        }
                    },
                    enabled = isSaveEnabled && !state.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag(TestTags.ADD_TX_SAVE_BUTTON)
                        .trackUxBounds(LocalUxFrictionRecorder.current, "add_save_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showSavedCheck) IncomeContainerDark else Color.White,
                        contentColor = if (showSavedCheck) AccentEmerald else PrimaryCtaFg,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = CircleShape
                ) {
                    if (showSavedCheck) {
                        val catLabel = if (selectedType == TransactionType.CREDIT) {
                            stringResource(Res.string.tx_type_income)
                        } else {
                            state.categories.find { it.id == selectedCategoryId }?.name
                                ?: stringResource(Res.string.add_tx_saved)
                        }
                        val successText = stringResource(
                            Res.string.add_tx_success_banner,
                            formatCurrency(parsedAmount, includeSymbol = true),
                            catLabel
                        )
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = successText,
                            tint = AccentEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = successText,
                            style = MaterialTheme.typography.labelLarge.tabularNums(),
                            fontWeight = FontWeight.SemiBold,
                            color = AccentEmerald
                        )
                    } else if (state.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = PrimaryCtaFg,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = stringResource(Res.string.add_tx_save_button),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSaveEnabled) PrimaryCtaFg else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!isSaveEnabled && !state.isSaving && !showSavedCheck) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            if (parsedAmount <= 0.0) Res.string.add_tx_helper_enter_amount else Res.string.add_tx_helper_add_account
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        if (showDiscardDialog) {
            TrackUxOverlay("DiscardTxDialog")
            AlertDialog(
                onDismissRequest = { showDiscardDialog = false },
                title = { Text(stringResource(Res.string.dialog_discard_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
                text = { Text(stringResource(Res.string.dialog_discard_message), style = MaterialTheme.typography.bodyMedium) },
                confirmButton = {
                    Button(
                        onClick = {
                            showDiscardDialog = false
                            onNavigateBack()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                    ) {
                        Text(stringResource(Res.string.action_discard), color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDiscardDialog = false }) {
                        Text(stringResource(Res.string.action_keep_editing))
                    }
                }
            )
        }
        if (showCategorySheet) {
            TrackUxOverlay("CategoryPickerSheet")
            ModalBottomSheet(
                onDismissRequest = { showCategorySheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.add_tx_choose_category),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    state.categories.forEach { cat ->
                        val isSelected = cat.id == selectedCategoryId
                        val catColor = getCategoryColor(cat.name)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RadiusMedium)
                                .background(
                                    if (isSelected) {
                                        catColor.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    }
                                ).clickable {
                                    selectedCategoryId = cat.id
                                    showCategorySheet = false
                                }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) catColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        if (showAccountSheet) {
            TrackUxOverlay("AccountPickerSheet")
            ModalBottomSheet(
                onDismissRequest = { showAccountSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.add_tx_choose_account),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    state.accounts.forEach { acc ->
                        val isSelected = acc.id == (selectedAccountId ?: state.accounts.firstOrNull()?.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RadiusMedium)
                                .background(
                                    if (isSelected) {
                                        PrimaryIndigo.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    }
                                ).clickable {
                                    selectedAccountId = acc.id
                                    showAccountSheet = false
                                }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = acc.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) PrimaryIndigo else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = formatCurrency(acc.balance, acc.currency, includeSymbol = true),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = PrimaryIndigo,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
