package com.cashbuddy.domain.repository

import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface AccountRepository {
    fun getAll(): Flow<List<Account>>

    fun getById(id: Long): Flow<Account?>

    fun getByType(type: AccountType): Flow<List<Account>>

    fun getTotalActiveBalance(): Flow<Double> = flowOf(0.0)

    suspend fun getPrimaryAccount(): Account? = null

    suspend fun insert(account: Account): Long

    suspend fun updateBalance(
        id: Long,
        balance: Double
    )

    suspend fun updateOpeningAndCurrentBalance(
        id: Long,
        openingBalance: Double,
        balance: Double
    ) {}

    suspend fun applyBalanceDelta(
        id: Long,
        delta: Double
    ) {}

    suspend fun setPrimaryAccount(id: Long) {}

    suspend fun recalculateBalance(id: Long) {}

    suspend fun recalculateAllBalances() {}

    suspend fun mergeAccounts(
        sourceId: Long,
        targetId: Long
    ) {}

    suspend fun destroyAccount(
        accountId: Long,
        fallbackPrimaryId: Long?,
        deleteTransactions: Boolean
    ) {}

    suspend fun countTransactionsForAccount(accountId: Long): Long = 0L

    suspend fun update(account: Account)

    suspend fun deleteById(id: Long)

    suspend fun seedDefaults(currentTimestamp: Long)

    fun getCount(): Flow<Long>
}
