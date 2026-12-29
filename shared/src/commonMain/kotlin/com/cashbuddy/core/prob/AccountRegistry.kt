// NO-NETWORK
package com.cashbuddy.core.prob

import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType
import com.cashbuddy.domain.repository.AccountRepository
import kotlinx.coroutines.flow.firstOrNull

class AccountRegistry(
    private val accountRepository: AccountRepository
) {
    /**
     * Resolves an active user-configured account matching [last4] without ever
     * auto-creating "Account ••XXXX" rows. Unmatched notifications fall back to
     * the user's Primary Account.
     */
    suspend fun findOrCreate(
        last4: String,
        bankHint: String?
    ): Long {
        val accounts = accountRepository.getAll().firstOrNull() ?: emptyList()
        val existing = accounts.find { it.isActive && it.number?.takeLast(4) == last4 }
        if (existing != null) return existing.id

        return resolvePrimaryAccountId(accounts)
    }

    /**
     * Resolves notifications without extractable last-4 digits to the Primary Account
     * without auto-creating extra "Unlinked" accounts.
     */
    suspend fun findOrCreateUnlinked(routeToPrimary: Boolean = false): Long {
        val accounts = accountRepository.getAll().firstOrNull() ?: emptyList()
        return resolvePrimaryAccountId(accounts)
    }

    suspend fun getActiveAccounts(): List<Account> = (accountRepository.getAll().firstOrNull() ?: emptyList()).filter { it.isActive }

    suspend fun resolvePrimaryAccountId(cachedAccounts: List<Account>? = null): Long {
        val accounts = cachedAccounts ?: (accountRepository.getAll().firstOrNull() ?: emptyList())
        val primary = accountRepository.getPrimaryAccount()
            ?: accounts.firstOrNull { it.isActive && it.isPrimary }
            ?: accounts.firstOrNull { it.isActive }
        if (primary != null) return primary.id

        val now = com.cashbuddy.platform.currentTimeMillis()
        return accountRepository.insert(
            Account(
                id = 0L,
                name = "Primary Account",
                type = AccountType.BANK,
                number = null,
                bank = "Primary Bank",
                balance = 0.0,
                openingBalance = 0.0,
                currency = "INR",
                isActive = true,
                isPrimary = true,
                includeInTotal = true,
                sortOrder = 0L,
                createdAt = now,
                updatedAt = now
            )
        )
    }
}
