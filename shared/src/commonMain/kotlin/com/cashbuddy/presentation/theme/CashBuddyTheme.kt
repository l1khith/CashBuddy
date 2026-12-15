package com.cashbuddy.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.cashbuddy.platform.LocalFeedbackController
import com.cashbuddy.platform.rememberFeedbackController

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryIndigo,
    onPrimary = TextPrimaryDark,
    primaryContainer = PrimaryMuted,
    onPrimaryContainer = TextPrimaryDark,
    secondary = AccentEmerald,
    onSecondary = BackgroundDark,
    secondaryContainer = AccentMuted,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = WarningAmber,
    onTertiary = BackgroundDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceElevatedDark,
    surfaceContainerHigh = SurfaceElevatedDark,
    onSurfaceVariant = TextSecondaryDark,
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    outline = DividerDark,
    error = DangerRed,
    onError = TextPrimaryDark
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryIndigo,
    onPrimary = SurfaceLight,
    primaryContainer = PrimaryIndigo.copy(alpha = 0.12f),
    onPrimaryContainer = PrimaryMuted,
    secondary = AccentEmerald,
    onSecondary = SurfaceLight,
    secondaryContainer = AccentEmerald.copy(alpha = 0.12f),
    onSecondaryContainer = AccentMuted,
    tertiary = WarningAmber,
    onTertiary = SurfaceLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceElevatedLight,
    surfaceContainerHigh = SurfaceElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    background = BackgroundLight,
    onBackground = TextPrimaryLight,
    outline = DividerLight,
    error = DangerRed,
    onError = SurfaceLight
)

@Composable
fun CashBuddyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val currentDensity = LocalDensity.current
    val clampedDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale.coerceIn(0.85f, 1.30f)
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CashBuddyTypography,
        shapes = CashBuddyShapes
    ) {
        CompositionLocalProvider(
            LocalDensity provides clampedDensity,
            LocalSpacing provides Spacing(),
            LocalFeedbackController provides rememberFeedbackController(),
            content = content
        )
    }
}
