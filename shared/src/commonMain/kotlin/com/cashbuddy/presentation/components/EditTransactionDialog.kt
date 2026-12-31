package com.cashbuddy.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_cancel
import cashbuddy.shared.generated.resources.action_save
import cashbuddy.shared.generated.resources.dialog_edit_tx_amount_label
import cashbuddy.shared.generated.resources.dialog_edit_tx_category_label
import cashbuddy.shared.generated.resources.dialog_edit_tx_merchant_label
import cashbuddy.shared.generated.resources.dialog_edit_tx_title
import cashbuddy.shared.generated.resources.dialog_edit_tx_type
import cashbuddy.shared.generated.resources.ic_trending_down
import cashbuddy.shared.generated.resources.ic_trending_up
import cashbuddy.shared.generated.resources.tx_type_expense
import cashbuddy.shared.generated.resources.tx_type_income
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.Category
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.platform.TrackUxOverlay
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.PrimaryIndigo
import com.cashbuddy.presentation.theme.RadiusMedium
import com.cashbuddy.presentation.theme.getCategoryColor
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val AMOUNT_INPUT_REGEX = Regex("""^\d*\.?\d{0,2}$""")

@Composable
fun EditTransactionDialog(
    initialAmount: Double,
    initialType: TransactionType,
    initialMerchant: String,
    initialCategoryId: Long,
    categories: List<Category>,
    accounts: List<Account> = emptyList(),
    initialAccountId: Long? = null,
    title: String? = null,
    confirmButtonText: String? = null,
    actionButtonText: String? = null,
    onAction: ((amount: Double, type: TransactionType, merchant: String, categoryId: Long) -> Unit)? = null,
    onActionWithAccount: ((amount: Double, type: TransactionType, merchant: String, categoryId: Long, accountId: Long?) -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirmWithAccount: ((amount: Double, type: TransactionType, merchant: String, categoryId: Long, accountId: Long?) -> Unit)? = null,
    onConfirm: (amount: Double, type: TransactionType, merchant: String, categoryId: Long) -> Unit = { _, _, _, _ -> }
) {
    val displayTitle = title ?: stringResource(Res.string.dialog_edit_tx_title)
    val displayConfirm = confirmButtonText ?: stringResource(Res.string.action_save)
    var amountText by remember {
        mutableStateOf(if (initialAmount % 1.0 == 0.0) initialAmount.toLong().toString() else initialAmount.toString())
    }
    var selectedType by remember { mutableStateOf(initialType) }
    var merchantText by remember { mutableStateOf(initialMerchant) }
    var selectedCategoryId by remember { mutableStateOf(initialCategoryId) }
    var selectedAccountId by remember { mutableStateOf(initialAccountId) }

    val parsedAmount = amountText.toDoubleOrNull()
    val isAmountValid = parsedAmount != null && parsedAmount > 0.0

    TrackUxOverlay("EditTxDialog")
    AlertDialog(
        modifier = Modifier.imePadding(),
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Type Toggle (Expense vs Income)
                Text(
                    text = stringResource(Res.string.dialog_edit_tx_type),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val expenseLabel = stringResource(Res.string.tx_type_expense)
                    val incomeLabel = stringResource(Res.string.tx_type_income)

                    // Expense Chip
                    FilterChip(
                        selected = selectedType == TransactionType.DEBIT,
                        onClick = { selectedType = TransactionType.DEBIT },
                        label = { Text(expenseLabel, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(Res.drawable.ic_trending_down),
                                contentDescription = expenseLabel,
                                tint = DangerRed,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DangerRed.copy(alpha = 0.2f),
                            selectedLabelColor = DangerRed,
                            selectedLeadingIconColor = DangerRed
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    // Income Chip
                    FilterChip(
                        selected = selectedType == TransactionType.CREDIT,
                        onClick = { selectedType = TransactionType.CREDIT },
                        label = { Text(incomeLabel, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(Res.drawable.ic_trending_up),
                                contentDescription = incomeLabel,
                                tint = AccentEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentEmerald.copy(alpha = 0.2f),
                            selectedLabelColor = AccentEmerald,
                            selectedLeadingIconColor = AccentEmerald
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Amount Input
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(AMOUNT_INPUT_REGEX)) {
                            amountText = input
                        }
                    },
                    label = { Text(stringResource(Res.string.dialog_edit_tx_amount_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    isError = amountText.isNotBlank() && !isAmountValid,
                    modifier = Modifier.fillMaxWidth()
                )

                // Merchant Input
                OutlinedTextField(
                    value = merchantText,
                    onValueChange = { merchantText = it },
                    label = { Text(stringResource(Res.string.dialog_edit_tx_merchant_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )

                // Category Selector
                Text(
                    text = stringResource(Res.string.dialog_edit_tx_category_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val isSelected = cat.id == selectedCategoryId
                        val catColor = getCategoryColor(cat.name)
                        Box(
                            modifier = Modifier
                                .clip(RadiusMedium)
                                .background(
                                    if (isSelected) {
                                        catColor.copy(alpha = 0.25f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    }
                                ).clickable { selectedCategoryId = cat.id }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) catColor else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                // Account / Bank Selector (when user has multiple accounts)
                if (accounts.size > 1) {
                    Text(
                        text = "Bank / Account",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        accounts.forEach { acc ->
                            val isSelected = acc.id == selectedAccountId
                            Box(
                                modifier = Modifier
                                    .clip(RadiusMedium)
                                    .background(
                                        if (isSelected) {
                                            PrimaryIndigo.copy(alpha = 0.22f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        }
                                    ).clickable { selectedAccountId = acc.id }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = acc.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) PrimaryIndigo else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (actionButtonText != null && (onActionWithAccount != null || onAction != null)) {
                    Button(
                        onClick = {
                            val amount = parsedAmount
                            if (amount != null && amount > 0.0) {
                                if (onActionWithAccount != null) {
                                    onActionWithAccount(amount, selectedType, merchantText, selectedCategoryId, selectedAccountId)
                                } else {
                                    onAction?.invoke(amount, selectedType, merchantText, selectedCategoryId)
                                }
                                onDismiss()
                            }
                        },
                        enabled = isAmountValid,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
                    ) {
                        Text(actionButtonText, fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = {
                        val amount = parsedAmount
                        if (amount != null && amount > 0.0) {
                            if (onConfirmWithAccount != null) {
                                onConfirmWithAccount(amount, selectedType, merchantText, selectedCategoryId, selectedAccountId)
                            } else {
                                onConfirm(amount, selectedType, merchantText, selectedCategoryId)
                            }
                            onDismiss()
                        }
                    },
                    enabled = isAmountValid
                ) {
                    Text(displayConfirm, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_cancel))
            }
        }
    )
}
