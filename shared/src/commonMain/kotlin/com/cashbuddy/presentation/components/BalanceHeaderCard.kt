package com.cashbuddy.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.balance_action_hide
import cashbuddy.shared.generated.resources.balance_action_show
import cashbuddy.shared.generated.resources.balance_period_in
import cashbuddy.shared.generated.resources.balance_period_out
import cashbuddy.shared.generated.resources.balance_total_active
import cashbuddy.shared.generated.resources.ic_trending_down
import cashbuddy.shared.generated.resources.ic_trending_up
import cashbuddy.shared.generated.resources.ic_visibility
import cashbuddy.shared.generated.resources.ic_visibility_off
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cashbuddy.presentation.theme.ExpenseCrimson
import com.cashbuddy.presentation.theme.IncomeEmerald
import com.cashbuddy.presentation.theme.TrustBlueDark
import com.cashbuddy.presentation.theme.TrustBluePrimary

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.CashBuddyEasing
import com.cashbuddy.domain.model.TimePeriod
import com.cashbuddy.presentation.theme.CashBuddyTypography
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.RadiusXLarge

@Composable
fun BalanceHeader(
    balance: Double,
    monthlyIncome: Double,
    monthlyExpense: Double,
    selectedPeriod: TimePeriod = TimePeriod.TODAY,
    onPeriodSelected: ((TimePeriod) -> Unit)? = null,
    accountsSummaryLabel: String? = null,
    onManageAccountsClick: (() -> Unit)? = null,
    isBalanceVisible: Boolean = true,
    onToggleBalanceVisibility: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var internalVisible by remember { mutableStateOf(true) }
    val effectiveVisible = if (onToggleBalanceVisibility != null) isBalanceVisible else internalVisible

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                shape = RadiusXLarge
            ),
        shape = RadiusXLarge,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                )
                .padding(horizontal = 22.dp, vertical = 24.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.balance_total_active),
                            style = CashBuddyTypography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!accountsSummaryLabel.isNullOrBlank() && onManageAccountsClick != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = accountsSummaryLabel,
                                style = CashBuddyTypography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onManageAccountsClick)
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (onToggleBalanceVisibility != null) {
                                    onToggleBalanceVisibility()
                                } else {
                                    internalVisible = !internalVisible
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        val visibilityDesc = stringResource(if (effectiveVisible) Res.string.balance_action_hide else Res.string.balance_action_show)
                        Icon(
                            painter = painterResource(if (effectiveVisible) Res.drawable.ic_visibility_off else Res.drawable.ic_visibility),
                            contentDescription = visibilityDesc,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = visibilityDesc,
                            style = CashBuddyTypography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                AnimatedBalanceText(
                    balance = balance,
                    isVisible = effectiveVisible
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Income / Expense metrics row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Income Metric Card
                    BalanceMetricCard(
                        label = stringResource(Res.string.balance_period_in, selectedPeriod.displayName),
                        amount = monthlyIncome,
                        icon = Res.drawable.ic_trending_up,
                        accentColor = AccentEmerald,
                        modifier = Modifier.weight(1f)
                    )

                    // Expense Metric Card
                    BalanceMetricCard(
                        label = stringResource(Res.string.balance_period_out, selectedPeriod.displayName),
                        amount = monthlyExpense,
                        icon = Res.drawable.ic_trending_down,
                        accentColor = DangerRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BalanceMetricCard(
    label: String,
    amount: Double,
    icon: DrawableResource,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                shape = RadiusLarge
            )
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                shape = RadiusLarge
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(accentColor.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column {
                Text(
                    text = label,
                    style = CashBuddyTypography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "₹${formatCurrency(amount)}",
                    style = CashBuddyTypography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun BalanceHeaderCard(
    totalBalance: Double,
    monthlyDebit: Double,
    monthlyCredit: Double,
    selectedPeriod: TimePeriod = TimePeriod.TODAY,
    onPeriodSelected: ((TimePeriod) -> Unit)? = null,
    accountsSummaryLabel: String? = null,
    onManageAccountsClick: (() -> Unit)? = null,
    isBalanceVisible: Boolean = true,
    onToggleBalanceVisibility: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BalanceHeader(
        balance = totalBalance,
        monthlyIncome = monthlyCredit,
        monthlyExpense = monthlyDebit,
        selectedPeriod = selectedPeriod,
        onPeriodSelected = onPeriodSelected,
        accountsSummaryLabel = accountsSummaryLabel,
        onManageAccountsClick = onManageAccountsClick,
        isBalanceVisible = isBalanceVisible,
        onToggleBalanceVisibility = onToggleBalanceVisibility,
        modifier = modifier
    )
}

@Composable
private fun AnimatedBalanceText(
    balance: Double,
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedBalance by animateFloatAsState(
        targetValue = balance.toFloat(),
        animationSpec = tween(600, easing = CashBuddyEasing.EaseOutQuart),
        label = "balance"
    )

    val isNegative = balance < 0.0 || animatedBalance < -0.01f

    val formattedBalance = remember(animatedBalance, isVisible, isNegative) {
        if (isVisible) {
            val absFormatted = formatCurrency(kotlin.math.abs(animatedBalance.toDouble()))
            if (isNegative) "-₹$absFormatted" else "₹$absFormatted"
        } else {
            "₹ ••••••"
        }
    }

    Text(
        text = formattedBalance,
        style = CashBuddyTypography.displayLarge.copy(fontSize = 38.sp),
        fontWeight = FontWeight.Bold,
        color = if (isNegative) DangerRed else MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    )
}
