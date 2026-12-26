// NO-NETWORK
package com.cashbuddy.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun shimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "skeletonShimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )
    val base = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val highlight = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translate - 300f, translate - 300f),
        end = Offset(translate, translate)
    )
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(shimmerBrush())
    )
}

/**
 * Returns `true` only if [isLoading] stays `true` past [delayMs] (150–200 ms),
 * preventing flash/jank on fast local SQLDelight reads.
 */
@Composable
fun rememberDebouncedLoading(
    isLoading: Boolean,
    delayMs: Long = 175L
): Boolean {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading) {
        if (isLoading) {
            delay(delayMs)
            visible = true
        } else {
            visible = false
        }
    }
    return visible
}

/**
 * Delays showing a slim top progress bar by [delayMs] (150–200 ms) so fast local
 * SQLDelight reads never flash a spinner.
 */
@Composable
fun DebouncedLinearProgress(
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    delayMs: Long = 175L
) {
    if (rememberDebouncedLoading(isLoading = isLoading, delayMs = delayMs)) {
        LinearProgressIndicator(
            modifier = modifier
                .fillMaxWidth()
                .height(2.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

/**
 * Global T6 loader wrapper:
 * - Waits [delayMs] (175 ms) before showing any loading indicator.
 * - When [hasContent] is true, keeps content interactive and overlays a slim top [LinearProgressIndicator].
 * - When [hasContent] is false, shows [skeleton] + slim top progress only after [delayMs].
 */
@Composable
fun DebouncedLoadingHost(
    isLoading: Boolean,
    hasContent: Boolean,
    modifier: Modifier = Modifier,
    delayMs: Long = 175L,
    skeleton: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val showLoader = rememberDebouncedLoading(isLoading = isLoading, delayMs = delayMs)
    Box(modifier = modifier.fillMaxSize()) {
        if (hasContent || !isLoading) {
            content()
        } else if (showLoader) {
            skeleton()
        }
        if (showLoader) {
            LinearProgressIndicator(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun SkeletonTransactionRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkeletonBox(modifier = Modifier.size(40.dp), shape = CircleShape)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SkeletonBox(modifier = Modifier.fillMaxWidth(0.55f).height(14.dp), shape = RoundedCornerShape(6.dp))
            SkeletonBox(modifier = Modifier.fillMaxWidth(0.35f).height(11.dp), shape = RoundedCornerShape(6.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        SkeletonBox(modifier = Modifier.width(64.dp).height(16.dp), shape = RoundedCornerShape(6.dp))
    }
}

@Composable
private fun DebouncedSkeletonWrapper(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val showLoader = rememberDebouncedLoading(isLoading = true, delayMs = 175L)
    Box(modifier = modifier.fillMaxSize()) {
        if (showLoader) {
            content()
            LinearProgressIndicator(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
fun HomeSkeleton(modifier: Modifier = Modifier) {
    DebouncedSkeletonWrapper(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SkeletonBox(modifier = Modifier.fillMaxWidth().height(152.dp), shape = RoundedCornerShape(20.dp))
            SkeletonBox(modifier = Modifier.fillMaxWidth().height(64.dp), shape = RoundedCornerShape(16.dp))
            SkeletonBox(modifier = Modifier.width(140.dp).height(16.dp), shape = RoundedCornerShape(6.dp))
            repeat(3) { SkeletonTransactionRow() }
        }
    }
}

@Composable
fun TransactionListSkeleton(modifier: Modifier = Modifier) {
    DebouncedSkeletonWrapper(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SkeletonBox(modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) {
                    SkeletonBox(modifier = Modifier.width(84.dp).height(34.dp), shape = RoundedCornerShape(20.dp))
                }
            }
            repeat(5) { SkeletonTransactionRow() }
        }
    }
}

@Composable
fun ReviewSkeleton(modifier: Modifier = Modifier) {
    DebouncedSkeletonWrapper(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            repeat(2) {
                SkeletonBox(modifier = Modifier.fillMaxWidth().height(184.dp), shape = RoundedCornerShape(20.dp))
            }
        }
    }
}

@Composable
fun StatsSkeleton(modifier: Modifier = Modifier) {
    DebouncedSkeletonWrapper(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SkeletonBox(modifier = Modifier.size(180.dp), shape = CircleShape)
            repeat(4) { SkeletonTransactionRow() }
        }
    }
}

@Composable
fun GenericListSkeleton(
    rows: Int = 4,
    modifier: Modifier = Modifier
) {
    DebouncedSkeletonWrapper(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(rows) {
                SkeletonBox(modifier = Modifier.fillMaxWidth().height(68.dp), shape = RoundedCornerShape(16.dp))
            }
        }
    }
}
