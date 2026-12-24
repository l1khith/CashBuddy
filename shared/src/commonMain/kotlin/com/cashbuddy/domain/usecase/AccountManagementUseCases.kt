package com.cashbuddy.domain.usecase

import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.platform.currentTimeMillis
import com.cashbuddy.platform.notifyTransactionsUpdated
import kotlinx.coroutines.flow.firstOrNull

/**
 * Creates or edits a bank/wallet/card account while preserving the mathematical invariant:
 *   balance = openingBalance + SUM(confirmed credits) - SUM(confirmed debits)
 * When the user sets a target "Current Balance", openingBalance is shifted by
 * (targetBalance - currentComputedBalance) so existing transactions stay intact.
 */
class SaveAccountUseCase(
    private val accountRepository: AccountRepository
) {
    suspend operator fun invoke(
        existingId: Long? = null,
        name: String,
        type: AccountType,
        last4: String?,
        bankName: String?,
        targetCurrentBalance: Double,
        isPrimary: Boolean,
        includeInTotal: Boolean
    ): Long {
        val cleanName = name.trim().ifBlank { "Account" }
        val cleanLast4 = last4?.filter { it.isDigit() }?.takeLast(4)?.takeIf { it.length == 4 }
        val formattedNumber = cleanLast4?.let { "XX$it" }
        val now = currentTimeMillis()

        if (existingId == null || existingId <= 0L) {
            val all = accountRepository.getAll().firstOrNull() ?: emptyList()
            val newAccount = Account(
                id = 0L,
                name = cleanName,
                type = type,
                number = formattedNumber,
                bank = bankName?.trim()?.takeIf { it.isNotBlank() } ?: cleanName,
                balance = targetCurrentBalance,
                openingBalance = targetCurrentBalance,
                currency = "INR",
                isActive = true,
                isPrimary = isPrimary || all.none { it.isPrimary },
                includeInTotal = includeInTotal,
                sortOrder = all.size.toLong(),
                createdAt = now,
                updatedAt = now
            )
            val id = accountRepository.insert(newAccount)
            notifyTransactionsUpdated()
            return id
        }

        val current = accountRepository.getById(existingId).firstOrNull()
            ?: error("Account $existingId not found")
        val delta = targetCurrentBalance - current.balance
        val newOpening = current.openingBalance + delta

        val updated = current.copy(
            name = cleanName,
            type = type,
            number = formattedNumber ?: if (last4.isNullOrBlank()) null else current.number,
            bank = bankName?.trim()?.takeIf { it.isNotBlank() } ?: current.bank,
            balance = targetCurrentBalance,
            openingBalance = newOpening,
            isPrimary = isPrimary,
            includeInTotal = includeInTotal,
            updatedAt = now
        )
        accountRepository.update(updated)
        notifyTransactionsUpdated()
        return existingId
    }
}

class SetPrimaryAccountUseCase(
    private val accountRepository: AccountRepository
) {
    suspend operator fun invoke(accountId: Long) {
        accountRepository.setPrimaryAccount(accountId)
        notifyTransactionsUpdated()
    }
}

class MergeAccountsUseCase(
    private val accountRepository: AccountRepository
) {
    suspend operator fun invoke(
        sourceId: Long,
        targetId: Long
    ) {
        accountRepository.mergeAccounts(sourceId, targetId)
        notifyTransactionsUpdated()
    }
}
