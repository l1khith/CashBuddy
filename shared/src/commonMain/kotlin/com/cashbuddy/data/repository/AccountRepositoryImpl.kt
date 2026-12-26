package com.cashbuddy.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOne
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.cashbuddy.db.AppDatabase
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType
import com.cashbuddy.domain.repository.AccountRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

class AccountRepositoryImpl(
    private val db: AppDatabase,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) : AccountRepository {
    private val queries = db.accountsQueries
    private val txQueries = db.transactionsQueries

    override fun getAll(): Flow<List<Account>> = queries.getAll(::mapAccount).asFlow().mapToList(dispatcher)

    override fun getById(id: Long): Flow<Account?> = queries.getById(id, ::mapAccount).asFlow().mapToOneOrNull(dispatcher)

    override fun getByType(type: AccountType): Flow<List<Account>> = queries.getByType(type.name, ::mapAccount).asFlow().mapToList(dispatcher)

    override fun getTotalActiveBalance(): Flow<Double> =
        queries
            .getTotalActiveBalance()
            .asFlow()
            .mapToOne(dispatcher)
            .distinctUntilChanged()

    override suspend fun getPrimaryAccount(): Account? =
        withContext(dispatcher) {
            queries.getPrimaryAccount(::mapAccount).executeAsOneOrNull()
        }

    override suspend fun insert(account: Account): Long =
        withContext(dispatcher) {
            val now = com.cashbuddy.platform.currentTimeMillis()
            db.transactionWithResult {
                if (account.isPrimary) {
                    queries.clearPrimaryFlags(now)
                }
                queries.insert(
                    name = account.name,
                    type = account.type.name,
                    number = account.number,
                    bank = account.bank,
                    balance = account.balance,
                    opening_balance = account.openingBalance,
                    currency = account.currency,
                    is_active = account.isActive,
                    is_primary = account.isPrimary,
                    include_in_total = account.includeInTotal,
                    color_hex = account.colorHex,
                    sort_order = account.sortOrder,
                    created_at = account.createdAt,
                    updated_at = account.updatedAt
                )
                queries.lastInsertRowId().executeAsOne()
            }
        }

    override suspend fun updateBalance(
        id: Long,
        balance: Double
    ): Unit =
        withContext(dispatcher) {
            queries.updateBalance(balance = balance, updated_at = com.cashbuddy.platform.currentTimeMillis(), id = id)
        }

    override suspend fun updateOpeningAndCurrentBalance(
        id: Long,
        openingBalance: Double,
        balance: Double
    ): Unit =
        withContext(dispatcher) {
            queries.updateOpeningAndCurrentBalance(
                opening_balance = openingBalance,
                balance = balance,
                updated_at = com.cashbuddy.platform.currentTimeMillis(),
                id = id
            )
        }

    override suspend fun applyBalanceDelta(
        id: Long,
        delta: Double
    ): Unit =
        withContext(dispatcher) {
            queries.applyBalanceDelta(delta = delta, updatedAt = com.cashbuddy.platform.currentTimeMillis(), id = id)
        }

    override suspend fun setPrimaryAccount(id: Long): Unit =
        withContext(dispatcher) {
            val now = com.cashbuddy.platform.currentTimeMillis()
            db.transaction {
                queries.clearPrimaryFlags(now)
                queries.setPrimaryAccount(now, id)
            }
        }

    override suspend fun recalculateBalance(id: Long): Unit =
        withContext(dispatcher) {
            queries.recalculateAccountBalance(
                updatedAt = com.cashbuddy.platform.currentTimeMillis(),
                id = id
            )
        }

    override suspend fun recalculateAllBalances(): Unit =
        withContext(dispatcher) {
            queries.recalculateAllBalances(updatedAt = com.cashbuddy.platform.currentTimeMillis())
        }

    override suspend fun mergeAccounts(
        sourceId: Long,
        targetId: Long
    ): Unit =
        withContext(dispatcher) {
            if (sourceId == targetId) return@withContext
            val now = com.cashbuddy.platform.currentTimeMillis()
            db.transaction {
                val source = queries.getById(sourceId, ::mapAccount).executeAsOneOrNull() ?: return@transaction
                val target = queries.getById(targetId, ::mapAccount).executeAsOneOrNull() ?: return@transaction

                txQueries.reassignAccount(
                    targetAccountId = targetId,
                    updatedAt = now,
                    sourceAccountId = sourceId
                )

                val mergedNumber = target.number ?: source.number
                val mergedBank = target.bank ?: source.bank
                val mergedPrimary = target.isPrimary || source.isPrimary
                val mergedOpening = target.openingBalance + source.openingBalance

                if (mergedPrimary) {
                    queries.clearPrimaryFlags(now)
                }
                queries.update(
                    name = target.name,
                    type = target.type.name,
                    number = mergedNumber,
                    bank = mergedBank,
                    balance = target.balance,
                    opening_balance = mergedOpening,
                    is_active = target.isActive,
                    is_primary = mergedPrimary,
                    include_in_total = target.includeInTotal,
                    color_hex = target.colorHex,
                    sort_order = target.sortOrder,
                    updated_at = now,
                    id = targetId
                )
                queries.deleteById(sourceId)
                queries.recalculateAccountBalance(updatedAt = now, id = targetId)
            }
        }

    override suspend fun destroyAccount(
        accountId: Long,
        fallbackPrimaryId: Long?,
        deleteTransactions: Boolean
    ): Unit =
        withContext(dispatcher) {
            val now = com.cashbuddy.platform.currentTimeMillis()
            db.transaction {
                if (deleteTransactions) {
                    txQueries.deleteByAccount(accountId)
                } else if (fallbackPrimaryId != null && fallbackPrimaryId != accountId) {
                    txQueries.reassignAccount(
                        targetAccountId = fallbackPrimaryId,
                        updatedAt = now,
                        sourceAccountId = accountId
                    )
                    queries.recalculateAccountBalance(updatedAt = now, id = fallbackPrimaryId)
                } else {
                    txQueries.clearAccountReference(updatedAt = now, sourceAccountId = accountId)
                }
                queries.deleteById(accountId)
            }
        }

    override suspend fun countTransactionsForAccount(accountId: Long): Long =
        withContext(dispatcher) {
            txQueries.countByAccount(accountId).executeAsOne()
        }

    override suspend fun update(account: Account): Unit =
        withContext(dispatcher) {
            val now = com.cashbuddy.platform.currentTimeMillis()
            db.transaction {
                if (account.isPrimary) {
                    queries.clearPrimaryFlags(now)
                }
                queries.update(
                    name = account.name,
                    type = account.type.name,
                    number = account.number,
                    bank = account.bank,
                    balance = account.balance,
                    opening_balance = account.openingBalance,
                    is_active = account.isActive,
                    is_primary = account.isPrimary,
                    include_in_total = account.includeInTotal,
                    color_hex = account.colorHex,
                    sort_order = account.sortOrder,
                    updated_at = now,
                    id = account.id
                )
            }
        }

    override suspend fun deleteById(id: Long): Unit =
        withContext(dispatcher) {
            queries.deleteById(id)
        }

    override suspend fun seedDefaults(currentTimestamp: Long): Unit =
        withContext(dispatcher) {
            val existing = queries.getAll(::mapAccount).executeAsList()
            if (existing.isEmpty()) {
                queries.insert(
                    name = "Primary Account",
                    type = "BANK",
                    number = null,
                    bank = "Primary Bank",
                    balance = 0.0,
                    opening_balance = 0.0,
                    currency = "INR",
                    is_active = true,
                    is_primary = true,
                    include_in_total = true,
                    color_hex = null,
                    sort_order = 0,
                    created_at = currentTimestamp,
                    updated_at = currentTimestamp
                )
            }
        }

    override fun getCount(): Flow<Long> =
        queries
            .getCount()
            .asFlow()
            .mapToOne(dispatcher)
            .distinctUntilChanged()

    private fun mapAccount(
        id: Long,
        name: String,
        type: String,
        number: String?,
        bank: String?,
        balance: Double,
        openingBalance: Double,
        currency: String,
        isActive: Boolean,
        isPrimary: Boolean,
        includeInTotal: Boolean,
        colorHex: String?,
        sortOrder: Long,
        createdAt: Long,
        updatedAt: Long
    ): Account {
        return Account(
            id = id,
            name = name,
            type = AccountType.valueOf(type),
            number = number,
            bank = bank,
            balance = balance,
            openingBalance = openingBalance,
            currency = currency,
            isActive = isActive,
            isPrimary = isPrimary,
            includeInTotal = includeInTotal,
            colorHex = colorHex,
            sortOrder = sortOrder,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
}
