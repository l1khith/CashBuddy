package com.cashbuddy.presentation.budget

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.budget_edit_action
import cashbuddy.shared.generated.resources.budget_goal_left_days
import cashbuddy.shared.generated.resources.budget_goal_over_by
import cashbuddy.shared.generated.resources.budget_goal_steady
import cashbuddy.shared.generated.resources.budget_pace_ahead
import cashbuddy.shared.generated.resources.budget_pace_on_pace
import cashbuddy.shared.generated.resources.budget_pace_over
import cashbuddy.shared.generated.resources.ic_warning
import com.cashbuddy.domain.model.AlertState
import com.cashbuddy.domain.model.BudgetPeriod
import com.cashbuddy.domain.model.BudgetStatus
import com.cashbuddy.presentation.components.formatCurrency
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.CashBuddyTypography
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.RadiusLarge
import com.cashbuddy.presentation.theme.RadiusSmall
import com.cashbuddy.presentation.theme.WarningAmber
import com.cashbuddy.presentation.theme.getCategoryColor
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BudgetCard(
    status: BudgetStatus,
    isGlobal: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val budget = status.budget
    val percentInt = status.percentUsed.toInt()
    val progress = (status.percentUsed / 100f).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 500),
        label = "budget_progress"
    )

    val isProjectedOver = status.projected > budget.amount && status.percentUsed < 100f

    val (barColor, statusPainter, statusText) = when {
        status.percentUsed >= 100f || status.state == AlertState.EXCEEDED ->
            Triple(DangerRed, painterResource(Res.drawable.ic_warning), "Exceeded by ${formatCurrency(abs(status.remaining), includeSymbol = true)}")
        status.percentUsed >= 80f || status.state == AlertState.WARNING ->
            Triple(WarningAmber, painterResource(Res.drawable.ic_warning), "Approaching limit ($percentInt% used)")
        isProjectedOver ->
            Triple(WarningAmber, painterResource(Res.drawable.ic_warning), "Projected over by ${formatCurrency(status.projected - budget.amount, includeSymbol = true)}")
        else ->
            Triple(AccentEmerald, rememberVectorPainter(Icons.Default.CheckCircle), "${formatCurrency(status.remaining, includeSymbol = true)} remaining ($percentInt% used)")
    }

    val categoryColor = getCategoryColor(budget.category)
    val title = if (isGlobal) {
        when (budget.period) {
            BudgetPeriod.MONTHLY -> "Monthly Budget"
            BudgetPeriod.WEEKLY -> "Weekly Budget"
            BudgetPeriod.YEARLY -> "Yearly Budget"
        }
    } else {
        budget.category
    }

    val (daysRemaining, totalPeriodDays) = androidx.compose.runtime.remember(budget.period) {
        val now = com.cashbuddy.platform.currentTimeMillis()
        val instant = Instant.fromEpochMilliseconds(now)
        val timeZone = TimeZone.currentSystemDefault()
        val localDate = instant.toLocalDateTime(timeZone).date
        when (budget.period) {
            BudgetPeriod.MONTHLY -> {
                val startOfMonth = LocalDate(localDate.year, localDate.monthNumber, 1)
                val nextMonth = if (localDate.monthNumber == 12) {
                    LocalDate(localDate.year + 1, 1, 1)
                } else {
                    LocalDate(localDate.year, localDate.monthNumber + 1, 1)
                }
                val rem = (nextMonth.toEpochDays() - localDate.toEpochDays()).toInt().coerceAtLeast(0)
                val total = (nextMonth.toEpochDays() - startOfMonth.toEpochDays()).toInt().coerceAtLeast(1)
                rem to total
            }
            BudgetPeriod.WEEKLY -> {
                val rem = (7 - localDate.dayOfWeek.isoDayNumber).coerceAtLeast(0)
                rem to 7
            }
            BudgetPeriod.YEARLY -> {
                val startOfYear = LocalDate(localDate.year, 1, 1)
                val endOfYear = LocalDate(localDate.year, 12, 31)
                val rem = (endOfYear.toEpochDays() - localDate.toEpochDays()).toInt().coerceAtLeast(0)
                val total = (endOfYear.toEpochDays() - startOfYear.toEpochDays() + 1).toInt().coerceAtLeast(1)
                rem to total
            }
        }
    }

    // T43: Pace calculation
    val elapsedDays = (totalPeriodDays - daysRemaining).coerceAtLeast(1)
    val expectedSpend = budget.amount * (elapsedDays.toDouble() / totalPeriodDays.toDouble())
    val paceDelta = status.spent - expectedSpend
    val paceTolerance = budget.amount * 0.05
    val (paceText, paceColor) = when {
        paceDelta > paceTolerance -> stringResource(
            Res.string.budget_pace_over,
            formatCurrency(paceDelta, includeSymbol = true),
            daysRemaining
        ) to DangerRed
        paceDelta < -paceTolerance -> stringResource(
            Res.string.budget_pace_ahead,
            formatCurrency(-paceDelta, includeSymbol = true),
            daysRemaining
        ) to AccentEmerald
        else -> stringResource(Res.string.budget_pace_on_pace, daysRemaining) to AccentEmerald
    }

    // T44: Goal-gradient caption
    val gradientCaption = when {
        status.percentUsed >= 100f -> stringResource(
            Res.string.budget_goal_over_by,
            formatCurrency(abs(status.remaining), includeSymbol = true)
        )
        status.percentUsed >= 80f -> stringResource(
            Res.string.budget_goal_left_days,
            formatCurrency(status.remaining, includeSymbol = true),
            daysRemaining
        )
        status.percentUsed >= 50f -> "${formatCurrency(status.remaining, includeSymbol = true)} left"
        else -> stringResource(Res.string.budget_goal_steady)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RadiusLarge)
            .combinedClickable(
                onClick = { if (!isGlobal) onClick() },
                onLongClick = onLongClick
            ).semantics {
                contentDescription = "$title: ${formatCurrency(status.spent, includeSymbol = true)} of ${formatCurrency(budget.amount, includeSymbol = true)} spent. $statusText"
            },
        shape = RadiusLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isGlobal) 3.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isGlobal) 20.dp else 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isGlobal) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(categoryColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = title,
                        style = if (isGlobal) CashBuddyTypography.titleLarge else CashBuddyTypography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${formatCurrency(status.spent, includeSymbol = true)} / ${formatCurrency(budget.amount, includeSymbol = true)}",
                        style = if (isGlobal) CashBuddyTypography.titleLarge else CashBuddyTypography.titleMedium,
                        fontWeight = if (isGlobal) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onLongClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(Res.string.budget_edit_action),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isGlobal) 10.dp else 8.dp)
                    .clip(RadiusSmall),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = statusPainter,
                        contentDescription = null,
                        tint = barColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = statusText,
                        style = CashBuddyTypography.bodySmall,
                        color = barColor,
                        fontWeight = FontWeight.Medium
                    )
                }

                Text(
                    text = paceText,
                    style = CashBuddyTypography.bodySmall,
                    color = paceColor,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$gradientCaption · $daysRemaining days left",
                style = CashBuddyTypography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
