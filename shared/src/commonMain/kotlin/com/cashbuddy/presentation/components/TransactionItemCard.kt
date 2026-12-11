package com.cashbuddy.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_edit
import cashbuddy.shared.generated.resources.tx_actions_cd
import cashbuddy.shared.generated.resources.time_days_ago
import cashbuddy.shared.generated.resources.time_hours_ago
import cashbuddy.shared.generated.resources.time_just_now
import cashbuddy.shared.generated.resources.time_minutes_ago
import cashbuddy.shared.generated.resources.time_yesterday
import cashbuddy.shared.generated.resources.tx_general_category
import cashbuddy.shared.generated.resources.tx_tag_loan
import cashbuddy.shared.generated.resources.tx_unknown_merchant
import org.jetbrains.compose.resources.stringResource
import cashbuddy.shared.generated.resources.ic_account_balance_wallet
import cashbuddy.shared.generated.resources.ic_attach_money
import cashbuddy.shared.generated.resources.ic_category
import cashbuddy.shared.generated.resources.ic_directions_bus
import cashbuddy.shared.generated.resources.ic_home
import cashbuddy.shared.generated.resources.ic_payments
import cashbuddy.shared.generated.resources.ic_receipt_long
import cashbuddy.shared.generated.resources.ic_refresh
import cashbuddy.shared.generated.resources.ic_restaurant
import cashbuddy.shared.generated.resources.ic_shield
import cashbuddy.shared.generated.resources.ic_shopping_bag
import cashbuddy.shared.generated.resources.ic_trending_down
import cashbuddy.shared.generated.resources.ic_trending_up
import cashbuddy.shared.generated.resources.ic_two_wheeler
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.presentation.theme.ExpenseCrimson
import com.cashbuddy.presentation.theme.IncomeEmerald

import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextOverflow
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.CashBuddyTypography
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.TextPrimaryDark
import com.cashbuddy.presentation.theme.WarningAmber
import com.cashbuddy.presentation.theme.getCategoryColor

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TransactionCard(
    transaction: Transaction,
    categoryName: String = transaction.categoryName ?: "General",
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onEditClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val categoryColor = getCategoryColor(categoryName)
    val isDebit = transaction.type == TransactionType.DEBIT
    val isPending = transaction.status == TransactionStatus.PENDING

    val borderModifier = if (isPending) {
        Modifier.border(
            width = 1.5.dp,
            color = WarningAmber.copy(alpha = 0.6f),
            shape = RadiusLarge
        )
    } else {
        Modifier
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .then(borderModifier)
            .clip(RadiusLarge)
            .let {
                if (onLongClick != null) {
                    it.combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                } else {
                    it.clickable(onClick = onClick)
                }
            },
        shape = RadiusLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 72.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category Icon Circle
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(categoryColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(getCategoryDrawable(categoryName, isDebit)),
                    contentDescription = categoryName,
                    tint = categoryColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Text Column
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = transaction.merchant.ifBlank { stringResource(Res.string.tx_unknown_merchant) },
                    style = CashBuddyTypography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val loanTag = stringResource(Res.string.tx_tag_loan)
                val extraTag = buildString {
                    val accName = transaction.accountName
                    if (!accName.isNullOrBlank() && !accName.equals("Primary Account", ignoreCase = true)) {
                        append(" • $accName")
                    }
                    if (transaction.paymentMethod.isNotBlank() && !transaction.paymentMethod.equals("UPI", ignoreCase = true)) {
                        append(" • ${transaction.paymentMethod}")
                    }
                    if (transaction.isLoanGiven) {
                        append(" • $loanTag")
                    }
                }
                val timeAgo = formatTimestampResource(transaction.timestamp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$categoryName • $timeAgo$extraTag",
                        style = CashBuddyTypography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Amount & Status Badge
            val amountColor = if (isDebit) MaterialTheme.colorScheme.onSurface else AccentEmerald
            val sign = if (isDebit) "-" else "+"
            val formattedAmount = formatCurrency(transaction.amount, transaction.currency, includeSymbol = true)

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "$sign$formattedAmount",
                    style = CashBuddyTypography.titleLarge,
                    color = amountColor,
                    fontWeight = FontWeight.SemiBold
                )
                if (isPending) {
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusBadge(status = transaction.status)
                }
            }
            if (onEditClick != null) {
                var menuExpanded by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(Res.string.tx_actions_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.action_edit)) },
                            onClick = {
                                menuExpanded = false
                                onEditClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionItemCard(
    transaction: Transaction,
    categoryName: String = transaction.categoryName ?: "General",
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    TransactionCard(
        transaction = transaction,
        categoryName = categoryName,
        onClick = onClick,
        modifier = modifier
    )
}

fun getCategoryDrawable(categoryName: String, isDebit: Boolean = true): DrawableResource =
    com.cashbuddy.presentation.theme.CategoryVisuals.getDrawable(categoryName, isDebit)

fun formatCurrency(
    amount: Double,
    currencyCode: String? = null,
    includeSymbol: Boolean = false
): String {
    return com.cashbuddy.domain.model.CurrencyRegistry.format(amount, currencyCode, includeSymbol)
}

@Composable
fun formatTimestampResource(timestamp: Long): String {
    val now = com.cashbuddy.platform.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000 -> stringResource(Res.string.time_just_now)
        diff < 3600_000 -> stringResource(Res.string.time_minutes_ago, (diff / 60_000).toInt())
        diff < 86400_000 -> stringResource(Res.string.time_hours_ago, (diff / 3600_000).toInt())
        diff < 172800_000 -> stringResource(Res.string.time_yesterday)
        else -> stringResource(Res.string.time_days_ago, (diff / 86400_000).toInt())
    }
}
