package com.cashbuddy.presentation.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_cancel
import cashbuddy.shared.generated.resources.action_delete
import cashbuddy.shared.generated.resources.budget_delete_confirm_msg
import cashbuddy.shared.generated.resources.budget_delete_confirm_title
import cashbuddy.shared.generated.resources.budget_edit_edit_title
import cashbuddy.shared.generated.resources.budget_edit_new_title
import cashbuddy.shared.generated.resources.budget_global_all_spending
import cashbuddy.shared.generated.resources.budget_limit_amount_hint
import cashbuddy.shared.generated.resources.budget_limit_amount_label
import cashbuddy.shared.generated.resources.budget_period_label
import cashbuddy.shared.generated.resources.budget_save_button
import cashbuddy.shared.generated.resources.budget_suggested_amount
import cashbuddy.shared.generated.resources.budget_update_button
import cashbuddy.shared.generated.resources.dialog_edit_tx_category_label
import cashbuddy.shared.generated.resources.ic_delete_forever
import com.cashbuddy.domain.model.Budget
import com.cashbuddy.domain.model.BudgetCategories
import com.cashbuddy.domain.model.BudgetPeriod
import com.cashbuddy.domain.model.BudgetStatus
import com.cashbuddy.domain.model.Category
import com.cashbuddy.platform.TrackUxOverlay
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.RadiusMedium
import com.cashbuddy.presentation.theme.TrustBluePrimary
import com.cashbuddy.presentation.theme.getCategoryColor
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetEditSheet(
    initialBudget: Budget? = null,
    categories: List<Category>,
    existingBudgets: List<BudgetStatus> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (category: String, amount: Double, period: BudgetPeriod) -> Unit,
    onDelete: ((budgetId: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedCategory by remember {
        val unbudgetedCat = categories.firstOrNull { cat ->
            existingBudgets.none { it.budget.category.equals(cat.name, ignoreCase = true) }
        }
        mutableStateOf(initialBudget?.category ?: (unbudgetedCat?.name ?: categories.firstOrNull()?.name ?: ""))
    }
    val isGlobal = selectedCategory == BudgetCategories.GLOBAL
    val categoryDisplayText = if (isGlobal) "Global (all spending)" else selectedCategory

    val suggestedDefaultAmount = 5000.0
    var amountText by remember {
        mutableStateOf(
            initialBudget?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: suggestedDefaultAmount.toLong().toString()
        )
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var selectedPeriod by remember {
        mutableStateOf(initialBudget?.period ?: BudgetPeriod.MONTHLY)
    }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var inlineError by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    TrackUxOverlay("BudgetEditSheet")
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RadiusLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .imePadding()
                .padding(bottom = 32.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (initialBudget != null) stringResource(Res.string.budget_edit_edit_title) else stringResource(Res.string.budget_edit_new_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Category Selector
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(Res.string.dialog_edit_tx_category_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = categoryDisplayText,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { categoryDropdownExpanded = true },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = stringResource(Res.string.dialog_edit_tx_category_label),
                                modifier = Modifier.clickable { categoryDropdownExpanded = true }
                            )
                        },
                        leadingIcon = {
                            if (isGlobal) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = "Global",
                                    tint = TrustBluePrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else if (selectedCategory.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(getCategoryColor(selectedCategory))
                                )
                            }
                        },
                        shape = RadiusMedium
                    )

                    DropdownMenu(
                        expanded = categoryDropdownExpanded,
                        onDismissRequest = { categoryDropdownExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.85f)
                    ) {
                        // Global (all spending) as first option
                        val globalLabel = stringResource(Res.string.budget_global_all_spending)
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Public,
                                        contentDescription = null,
                                        tint = TrustBluePrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(globalLabel, fontWeight = FontWeight.SemiBold)
                                }
                            },
                            onClick = {
                                selectedCategory = BudgetCategories.GLOBAL
                                categoryDropdownExpanded = false
                                inlineError = null
                            }
                        )

                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(getCategoryColor(cat.name))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(cat.name)
                                    }
                                },
                                onClick = {
                                    selectedCategory = cat.name
                                    categoryDropdownExpanded = false
                                    inlineError = null
                                }
                            )
                        }
                    }
                }
            }

            // Amount field
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(Res.string.budget_limit_amount_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        inlineError = null
                    },
                    prefix = { Text("₹", fontWeight = FontWeight.Bold) },
                    placeholder = { Text(stringResource(Res.string.budget_limit_amount_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    singleLine = true,
                    shape = RadiusMedium,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initialBudget == null) {
                    Text(
                        text = stringResource(
                            Res.string.budget_suggested_amount,
                            com.cashbuddy.presentation.components
                                .formatCurrency(suggestedDefaultAmount, includeSymbol = true)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Period segmented control
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(Res.string.budget_period_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BudgetPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = {
                                selectedPeriod = period
                                inlineError = null
                            },
                            label = { Text(period.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TrustBluePrimary,
                                selectedLabelColor = Color.White
                            ),
                            shape = RadiusMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Inline validation error
            inlineError?.let { err ->
                Text(
                    text = err,
                    color = DangerRed,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Primary Save Button (T52: separated from Delete by >=24 dp)
            Button(
                onClick = {
                    val error = validateBudgetInput(
                        category = selectedCategory,
                        amountText = amountText,
                        period = selectedPeriod,
                        isEditing = initialBudget != null,
                        existingBudgets = existingBudgets,
                        currentBudgetId = initialBudget?.id
                    )
                    if (error != null) {
                        inlineError = error
                    } else {
                        val amount = amountText.toDouble()
                        coroutineScope.launch {
                            sheetState.hide()
                            onSave(selectedCategory, amount, selectedPeriod)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TrustBluePrimary),
                shape = RadiusMedium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (initialBudget != null) stringResource(Res.string.budget_update_button) else stringResource(Res.string.budget_save_button))
            }

            if (initialBudget != null && onDelete != null) {
                Spacer(modifier = Modifier.height(24.dp))
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                    shape = RadiusMedium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_delete_forever),
                        contentDescription = stringResource(Res.string.action_delete),
                        tint = DangerRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(Res.string.action_delete))
                }
            }
        }
    }

    if (showDeleteConfirm && initialBudget != null && onDelete != null) {
        TrackUxOverlay("BudgetDeleteDialog")
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(Res.string.budget_delete_confirm_title)) },
            text = { Text(stringResource(Res.string.budget_delete_confirm_msg)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        coroutineScope.launch {
                            sheetState.hide()
                            onDelete(initialBudget.id)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text(stringResource(Res.string.action_delete), color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            }
        )
    }
}

fun validateBudgetInput(
    category: String,
    amountText: String,
    period: BudgetPeriod,
    isEditing: Boolean,
    existingBudgets: List<BudgetStatus>,
    currentBudgetId: String? = null
): String? {
    val amount = amountText.toDoubleOrNull()
    val isGlobal = category == BudgetCategories.GLOBAL
    val hasDuplicate = if (!isEditing) {
        if (isGlobal) {
            existingBudgets.any {
                it.budget.category == BudgetCategories.GLOBAL && it.budget.period == period
            }
        } else {
            existingBudgets.any {
                it.budget.category.equals(category, ignoreCase = true) && it.budget.period == period
            }
        }
    } else {
        existingBudgets.any {
            it.budget.id != currentBudgetId &&
                it.budget.category.equals(category, ignoreCase = true) &&
                it.budget.period == period
        }
    }

    return when {
        category.isBlank() -> "Please select a category"
        amount == null || amount <= 0.0 -> "Please enter an amount greater than ₹0"
        hasDuplicate -> {
            if (isGlobal) {
                "A global budget for this period already exists"
            } else {
                "A ${period.name.lowercase()} budget for $category already exists"
            }
        }
        else -> null
    }
}
