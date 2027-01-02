package com.cashbuddy.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cashbuddy.presentation.theme.AccentEmerald
import com.cashbuddy.presentation.theme.DangerRed
import com.cashbuddy.presentation.theme.ExpenseContainerDark
import com.cashbuddy.presentation.theme.IncomeContainerDark
import com.cashbuddy.presentation.theme.SurfaceElevatedDark
import com.cashbuddy.presentation.theme.TextPrimaryDark
import com.cashbuddy.presentation.theme.TextSecondaryDark
import com.cashbuddy.presentation.theme.tabularNums

enum class CashBuddySnackbarTone {
    SUCCESS,
    NEUTRAL,
    ERROR
}

data class CashBuddySnackbarVisuals(
    override val message: String,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = true,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
    val tone: CashBuddySnackbarTone = CashBuddySnackbarTone.NEUTRAL,
    val highlightText: String? = null
) : SnackbarVisuals

/**
 * Curved, dark-theme snackbar host matching CashBuddy's Linear aesthetic and Inter typography.
 * Supports green success styling (with optional green highlighted amount), neutral dark info,
 * and subtle red error tones, with a themed close (`X`) button.
 */
@Composable
fun CashBuddySnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        CashBuddySnackbarCard(data = data)
    }
}

@Composable
private fun CashBuddySnackbarCard(data: SnackbarData) {
    val visuals = data.visuals
    val custom = visuals as? CashBuddySnackbarVisuals
    val tone = custom?.tone ?: CashBuddySnackbarTone.NEUTRAL
    val highlightText = custom?.highlightText

    val containerColor: Color
    val accentColor: Color

    when (tone) {
        CashBuddySnackbarTone.SUCCESS -> {
            containerColor = IncomeContainerDark
            accentColor = AccentEmerald
        }
        CashBuddySnackbarTone.ERROR -> {
            containerColor = ExpenseContainerDark
            accentColor = DangerRed
        }
        CashBuddySnackbarTone.NEUTRAL -> {
            containerColor = SurfaceElevatedDark
            accentColor = TextPrimaryDark
        }
    }

    val messageAnnotated = buildAnnotatedString {
        append(visuals.message)
        if (!highlightText.isNullOrEmpty()) {
            val start = visuals.message.indexOf(highlightText)
            if (start >= 0) {
                addStyle(
                    style = SpanStyle(
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold
                    ),
                    start = start,
                    end = start + highlightText.length
                )
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val snackbarMood = when (tone) {
                CashBuddySnackbarTone.SUCCESS -> OrbMood.HAPPY
                CashBuddySnackbarTone.ERROR -> OrbMood.SAD
                CashBuddySnackbarTone.NEUTRAL -> OrbMood.NEUTRAL
            }
            val snackbarOrbColor = when (tone) {
                CashBuddySnackbarTone.SUCCESS -> AccentEmerald
                CashBuddySnackbarTone.ERROR -> DangerRed
                CashBuddySnackbarTone.NEUTRAL -> TextPrimaryDark
            }
            val snackbarBehavior = when (tone) {
                CashBuddySnackbarTone.SUCCESS -> OrbBehavior.NOD
                CashBuddySnackbarTone.ERROR -> OrbBehavior.ALERT_SHAKE
                CashBuddySnackbarTone.NEUTRAL -> OrbBehavior.NOD
            }
            CashBuddyOrb(
                size = 18.dp,
                orbColor = snackbarOrbColor,
                eyeColor = containerColor,
                behavior = snackbarBehavior,
                mood = snackbarMood
            )

            Text(
                text = messageAnnotated,
                style = MaterialTheme.typography.bodySmall.tabularNums(),
                color = if (tone == CashBuddySnackbarTone.SUCCESS) AccentEmerald.copy(alpha = 0.92f) else TextPrimaryDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            val actionLabel = visuals.actionLabel
            if (!actionLabel.isNullOrBlank()) {
                TextButton(
                    onClick = { data.performAction() }
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        maxLines = 1
                    )
                }
            }

            if (visuals.withDismissAction || actionLabel.isNullOrBlank()) {
                IconButton(
                    onClick = { data.dismiss() },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = if (tone == CashBuddySnackbarTone.SUCCESS) AccentEmerald.copy(alpha = 0.75f) else TextSecondaryDark,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
