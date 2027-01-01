package com.cashbuddy.presentation.theme

import androidx.compose.ui.graphics.Color

// Base Dark & Light Tokens (aligned with docs/index.html)
val BackgroundDark = Color(0xFF08090A)
val SurfaceDark = Color(0xFF141516)
val SurfaceElevatedDark = Color(0xFF191B1F)
val SurfacePressedDark = Color(0xFF23262B)

val BackgroundLight = Color(0xFFFAFAFA)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceElevatedLight = Color(0xFFF5F5F5)

// Primary Palette (Linear.app-inspired dark system)
val PrimaryIndigo = Color(0xFF5E6AD2)
val PrimaryMuted = Color(0xFF4A55B8)

// Primary White Pill CTA (max 1 loud element per screen)
val PrimaryCtaBg = Color(0xFFF7F8F8)
val PrimaryCtaFg = Color(0xFF08090A)

// Subtle Active Pill
val ActivePillBg = Color(0xFF1A1D33)
val ActivePillText = Color(0xFF8C96EA)
val ActivePillBorder = Color(0x595E6AD2) // #5E6AD2 @ 35%

// Semantic Financial & Status Colors
val AccentEmerald = Color(0xFF3FB950)
val AccentMuted = Color(0xFF2EA043)
val IncomeContainerDark = Color(0xFF112217)

val DangerRed = Color(0xFFF85149)
val ExpenseContainerDark = Color(0xFF261414)
val ExpenseBorderDark = Color(0x40F85149) // #F85149 @ 25%

// Reserve AlertAmber exclusively for actionable items (e.g. Review Inbox),
// and DueAmber for passive warnings / credit-card due indicators.
val AlertAmber = Color(0xFFD29922)
val DueAmber = Color(0xFFB8861B)
val PendingContainerDark = Color(0xFF261F10)
val WarningAmber = AlertAmber

// Text Tokens
val TextPrimaryDark = Color(0xFFF7F8F8)
val TextSecondaryDark = Color(0xFF8A8F98)
val TextTertiaryDark = Color(0xFF7E848E)
val TextPlaceholderDark = Color(0xFF555A64)

val TextPrimaryLight = Color(0xFF171717)
val TextSecondaryLight = Color(0xFF525252)

// Border / Divider Tokens
val DividerDark = Color(0xFF23262B)
val BorderControlDark = Color(0xFF2C3037)
val DividerLight = Color(0xFFE5E5E5)

// Backwards-compatible aliases for existing codebase
val TrustBluePrimary = PrimaryIndigo
val TrustBlueDark = PrimaryMuted
val TealMintSecondary = AccentEmerald
val ExpenseCrimson = DangerRed
val IncomeEmerald = AccentEmerald

fun debitAmountColor(): Color = DangerRed

fun creditAmountColor(): Color = AccentEmerald

fun getCategoryColor(name: String?): Color =
    com.cashbuddy.domain.model.CategoryRegistry
        .getColor(name)
