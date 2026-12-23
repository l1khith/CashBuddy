package com.cashbuddy.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.cashbuddy.presentation.testing.TestTags
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cashbuddy.shared.generated.resources.Res
import cashbuddy.shared.generated.resources.action_add_transaction
import cashbuddy.shared.generated.resources.ic_home
import cashbuddy.shared.generated.resources.ic_monitoring
import cashbuddy.shared.generated.resources.ic_receipt_long
import cashbuddy.shared.generated.resources.nav_history
import cashbuddy.shared.generated.resources.nav_home
import cashbuddy.shared.generated.resources.nav_stats
import com.cashbuddy.domain.model.UserSettings
import com.cashbuddy.platform.LocalFeedbackController
import com.cashbuddy.presentation.theme.AlertAmber
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val DEFAULT_NAV_KEYS = listOf("home", "stats", "history")

/**
 * Computes the bottom content padding required for scrollable lists so content
 * glides underneath the floating navigation bar and remains fully reachable.
 */
@Composable
fun floatingBottomBarBottomPadding(extraPadding: Dp = 16.dp): Dp {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return 92.dp + navBarBottom + extraPadding
}

@Composable
fun CashBuddyBottomBar(
    currentRoute: String,
    navOrder: String = UserSettings.DEFAULT_NAV_ORDER,
    pendingReviewCount: Int = 0,
    onNavigateToHome: () -> Unit,
    onNavigateToStats: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val orderedKeys = remember(navOrder) {
        val parsed = navOrder.split(",")
            .map { it.trim().lowercase() }
            .filter { it in DEFAULT_NAV_KEYS }
            .distinct()
        (parsed + DEFAULT_NAV_KEYS).distinct()
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Side: Floating Nav Pill rendered dynamically from navOrder
        Surface(
            modifier = Modifier
                .weight(1f, fill = false)
                .height(64.dp),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 12.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                orderedKeys.forEach { key ->
                    when (key) {
                        "home" -> FloatingNavPillItem(
                            icon = Res.drawable.ic_home,
                            label = stringResource(Res.string.nav_home),
                            selected = currentRoute.equals("Home", ignoreCase = true),
                            badgeCount = pendingReviewCount,
                            testTag = TestTags.NAV_HOME,
                            onClick = onNavigateToHome
                        )
                        "stats" -> FloatingNavPillItem(
                            icon = Res.drawable.ic_monitoring,
                            label = stringResource(Res.string.nav_stats),
                            selected = currentRoute.equals("Stats", ignoreCase = true),
                            testTag = TestTags.NAV_STATS,
                            onClick = onNavigateToStats
                        )
                        "history" -> FloatingNavPillItem(
                            icon = Res.drawable.ic_receipt_long,
                            label = stringResource(Res.string.nav_history),
                            selected = currentRoute.equals("Transactions", ignoreCase = true),
                            testTag = TestTags.NAV_HISTORY,
                            onClick = onNavigateToTransactions
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Right Side: Detached Circular FAB
        FloatingActionButton(
            onClick = onAddClick,
            modifier = Modifier.size(64.dp).testTag(TestTags.FAB_ADD_TX),
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 6.dp,
                pressedElevation = 10.dp
            )
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(Res.string.action_add_transaction)
            )
        }
    }
}

@Composable
private fun FloatingNavPillItem(
    icon: DrawableResource,
    label: String,
    selected: Boolean,
    badgeCount: Int = 0,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val feedback = LocalFeedbackController.current
    val backgroundColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 200),
        label = "navItemBg"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 200),
        label = "navItemTint"
    )

    Row(
        modifier = Modifier
            .let { if (testTag != null) it.testTag(testTag) else it }
            .height(48.dp)
            .animateContentSize(animationSpec = tween(durationMillis = 200))
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .clickable {
                feedback.tap()
                onClick()
            }
            .padding(horizontal = if (selected) 16.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        BadgedBox(
            badge = {
                if (badgeCount > 0) {
                    Badge(
                        containerColor = AlertAmber,
                        contentColor = Color.Black
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(150)) + expandHorizontally(tween(200)),
            exit = fadeOut(tween(120)) + shrinkHorizontally(tween(180))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                    maxLines = 1
                )
            }
        }
    }
}
