package com.cashbuddy.presentation.accounts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType

object AccountUiUtils {
    fun iconFor(type: AccountType): ImageVector =
        when (type) {
            AccountType.BANK -> Icons.Default.AccountBalance
            AccountType.CREDIT_CARD -> Icons.Default.CreditCard
            AccountType.WALLET -> Icons.Default.AccountBalanceWallet
            AccountType.CASH -> Icons.Default.Payments
            AccountType.INVESTMENT -> Icons.AutoMirrored.Filled.TrendingUp
        }

    @Composable
    fun accentColorFor(type: AccountType): Color =
        when (type) {
            AccountType.BANK -> MaterialTheme.colorScheme.primary
            AccountType.CREDIT_CARD -> MaterialTheme.colorScheme.tertiary
            AccountType.WALLET -> MaterialTheme.colorScheme.secondary
            AccountType.CASH -> MaterialTheme.colorScheme.secondary
            AccountType.INVESTMENT -> MaterialTheme.colorScheme.primary
        }

    fun typeLabel(type: AccountType): String =
        when (type) {
            AccountType.BANK -> "Bank"
            AccountType.CREDIT_CARD -> "Credit Card"
            AccountType.WALLET -> "Wallet"
            AccountType.CASH -> "Cash"
            AccountType.INVESTMENT -> "Investment"
        }

    fun last4Label(account: Account): String? =
        account.number
            ?.takeLast(4)
            ?.takeIf { it.length == 4 }
            ?.let { "••$it" }

    fun shortTag(account: Account): String {
        val last4 = last4Label(account)
        return when {
            last4 != null && account.isPrimary -> "$last4 · Primary"
            last4 != null -> last4
            account.isPrimary -> "Primary"
            else -> typeLabel(account.type)
        }
    }
}
