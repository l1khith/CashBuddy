// NO-NETWORK
package com.cashbuddy.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOne
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.cashbuddy.db.AppDatabase
import com.cashbuddy.domain.model.DateRangeSummary
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.domain.repository.CategoryBreakdown
import com.cashbuddy.domain.repository.TransactionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext

class TransactionRepositoryImpl(
    private val db: AppDatabase,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) : TransactionRepository {
    private val queries = db.transactionsQueries
    private val _mutationEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 64)

    /**
     * Combines explicit repository mutation events with SQLDelight's reactive table-level
     * query notification (which also catches out-of-band writes such as TransactionIngestStore).
     * Drops the initial synchronous getCount emission per collector so subscribers only wake
     * on real DB changes.
     */
    override val transactionUpdates: Flow<Unit> = merge(
        _mutationEvents,
        queries
            .getCount()
            .asFlow()
            .drop(1)
            .map { }
    )

    override fun getAll(): Flow<List<Transaction>> =
        queries
            .getAll(::mapTransaction)
            .asFlow()
            .mapToList(dispatcher)
            .distinctUntilChanged()

    override fun getById(id: Long): Flow<Transaction?> =
        queries
            .getById(id, ::mapTransaction)
            .asFlow()
            .mapToOneOrNull(dispatcher)
            .distinctUntilChanged()

    override fun getPending(): Flow<List<Transaction>> =
        queries
            .getPending(::mapTransaction)
            .asFlow()
            .mapToList(dispatcher)
            .distinctUntilChanged()

    override fun getRecent(limit: Long): Flow<List<Transaction>> =
        queries
            .getRecent(limit, ::mapTransaction)
            .asFlow()
            .mapToList(dispatcher)
            .distinctUntilChanged()

    override fun getByDateRange(
        start: Long,
        end: Long
    ): Flow<List<Transaction>> =
        queries
            .getByDateRange(start, end, ::mapTransaction)
            .asFlow()
            .mapToList(dispatcher)
            .distinctUntilChanged()

    override fun getByDateRangeWithLimit(
        start: Long,
        end: Long,
        limit: Long
    ): Flow<List<Transaction>> =
        queries
            .getByDateRangeWithLimit(start, end, limit, ::mapTransaction)
            .asFlow()
            .mapToList(dispatcher)
            .distinctUntilChanged()

    override fun getSummaryByDateRange(
        start: Long,
        end: Long
    ): Flow<DateRangeSummary> =
        queries
            .getSummaryByDateRange(start, end) { totalDebit, totalCredit, count ->
                DateRangeSummary(
                    totalDebit = totalDebit,
                    totalCredit = totalCredit,
                    transactionCount = count
                )
            }.asFlow()
            .mapToOne(dispatcher)
            .distinctUntilChanged()

    override fun getCategoryBreakdown(
        start: Long,
        end: Long
    ): Flow<List<CategoryBreakdown>> =
        queries
            .getCategoryBreakdown(startTime = start, endTime = end) { categoryName, categoryColor, categoryIcon, totalAmount, transactionCount, averageAmount ->
                CategoryBreakdown(
                    categoryName = categoryName,
                    categoryColor = categoryColor,
                    categoryIcon = categoryIcon,
                    totalAmount = totalAmount ?: 0.0,
                    transactionCount = transactionCount,
                    averageAmount = averageAmount ?: 0.0
                )
            }.asFlow()
            .mapToList(dispatcher)

    override suspend fun insert(transaction: Transaction): Long =
        withContext(dispatcher) {
            val id = db.transactionWithResult {
                queries.insert(
                    amount = transaction.amount,
                    type = transaction.type.name,
                    currency = transaction.currency,
                    merchant = transaction.merchant,
                    category_id = transaction.categoryId,
                    account_id = transaction.accountId,
                    source_app = transaction.sourceApp,
                    raw_text = transaction.rawText,
                    confidence = transaction.confidence.toDouble(),
                    status = transaction.status.name,
                    notes = transaction.notes,
                    timestamp = transaction.timestamp,
                    created_at = transaction.createdAt,
                    updated_at = transaction.updatedAt,
                    is_merged = if (transaction.isMerged) 1L else 0L,
                    merged_into_id = transaction.mergedIntoId,
                    payment_method = transaction.paymentMethod,
                    is_loan_given = if (transaction.isLoanGiven) 1L else 0L
                )
                queries.lastInsertRowId().executeAsOne()
            }
            _mutationEvents.tryEmit(Unit)
            id
        }

    override suspend fun insertAll(transactions: List<Transaction>): List<Long> =
        withContext(dispatcher) {
            if (transactions.isEmpty()) return@withContext emptyList()
            val ids = db.transactionWithResult {
                transactions.map { transaction ->
                    queries.insert(
                        amount = transaction.amount,
                        type = transaction.type.name,
                        currency = transaction.currency,
                        merchant = transaction.merchant,
                        category_id = transaction.categoryId,
                        account_id = transaction.accountId,
                        source_app = transaction.sourceApp,
                        raw_text = transaction.rawText,
                        confidence = transaction.confidence.toDouble(),
                        status = transaction.status.name,
                        notes = transaction.notes,
                        timestamp = transaction.timestamp,
                        created_at = transaction.createdAt,
                        updated_at = transaction.updatedAt,
                        is_merged = if (transaction.isMerged) 1L else 0L,
                        merged_into_id = transaction.mergedIntoId,
                        payment_method = transaction.paymentMethod,
                        is_loan_given = if (transaction.isLoanGiven) 1L else 0L
                    )
                    queries.lastInsertRowId().executeAsOne()
                }
            }
            _mutationEvents.tryEmit(Unit)
            ids
        }

    override suspend fun updateStatus(
        id: Long,
        status: TransactionStatus
    ): Unit =
        withContext(dispatcher) {
            queries.updateStatus(status = status.name, updated_at = com.cashbuddy.platform.currentTimeMillis(), id = id)
            _mutationEvents.tryEmit(Unit)
        }

    override suspend fun update(transaction: Transaction): Unit =
        withContext(dispatcher) {
            db.transaction {
                val oldTx = queries.getById(transaction.id, ::mapTransaction).executeAsOneOrNull()
                queries.updateTransaction(
                    amount = transaction.amount,
                    type = transaction.type.name,
                    merchant = transaction.merchant,
                    category_id = transaction.categoryId,
                    account_id = transaction.accountId,
                    notes = transaction.notes,
                    raw_text = transaction.rawText,
                    confidence = transaction.confidence.toDouble(),
                    status = transaction.status.name,
                    payment_method = transaction.paymentMethod,
                    is_loan_given = if (transaction.isLoanGiven) 1L else 0L,
                    updated_at = com.cashbuddy.platform.currentTimeMillis(),
                    id = transaction.id
                )
                if (oldTx != null &&
                    (oldTx.status == TransactionStatus.CONFIRMED || oldTx.status == TransactionStatus.MODIFIED) &&
                    (transaction.status == TransactionStatus.CONFIRMED || transaction.status == TransactionStatus.MODIFIED)
                ) {
                    val oldEffect = if (oldTx.type == TransactionType.CREDIT) oldTx.amount else -oldTx.amount
                    val newEffect = if (transaction.type == TransactionType.CREDIT) transaction.amount else -transaction.amount
                    val now = com.cashbuddy.platform.currentTimeMillis()
                    if (oldTx.accountId != null && oldTx.accountId == transaction.accountId) {
                        val delta = newEffect - oldEffect
                        if (delta != 0.0) {
                            db.accountsQueries.applyBalanceDelta(delta = delta, updatedAt = now, id = oldTx.accountId)
                        }
                    } else {
                        if (oldTx.accountId != null) {
                            db.accountsQueries.applyBalanceDelta(delta = -oldEffect, updatedAt = now, id = oldTx.accountId)
                        }
                        if (transaction.accountId != null) {
                            db.accountsQueries.applyBalanceDelta(delta = newEffect, updatedAt = now, id = transaction.accountId)
                        }
                    }
                }
            }
            _mutationEvents.tryEmit(Unit)
        }

    override suspend fun deleteById(id: Long): Unit =
        withContext(dispatcher) {
            db.transaction {
                // Audit fix 1.5: if the deleted row was a merge SURVIVOR, its merged duplicates
                // would otherwise be orphaned forever (is_merged = 1 pointing at a dead id —
                // invisible and unrecoverable). Restore them to visible standalone transactions
                // and re-apply the balance impact that the merge reverted, keeping sums and
                // account balances consistent. Whole flow commits in ONE transaction.
                val now = com.cashbuddy.platform.currentTimeMillis()
                val orphans = queries
                    .getMergedRecordsForSurvivor(id, ::mapTransaction)
                    .executeAsList()
                    .filter { it.isMerged }
                for (dup in orphans) {
                    if (dup.accountId != null &&
                        (dup.status == TransactionStatus.CONFIRMED || dup.status == TransactionStatus.MODIFIED)
                    ) {
                        // Merge-time revert was: debit dup → +amount, credit dup → -amount.
                        // Re-applying the duplicate's own impact: debit → -amount, credit → +amount.
                        val delta = if (dup.type == TransactionType.DEBIT) -dup.amount else dup.amount
                        db.accountsQueries.applyBalanceDelta(delta = delta, updatedAt = now, id = dup.accountId)
                    }
                    queries.unmarkMerged(updated_at = now, id = dup.id)
                }
                // Explicit audit-log cleanup: the merge_log ON DELETE CASCADE only fires when
                // the foreign_keys pragma is actually on — don't depend on it.
                queries.deleteMergeLogForSurvivor(id)
                queries.deleteById(id)
            }
            _mutationEvents.tryEmit(Unit)
        }

    override suspend fun deleteAll(): Unit =
        withContext(dispatcher) {
            db.transaction {
                queries.deleteAll()
            }
            _mutationEvents.tryEmit(Unit)
        }

    override fun getBalance(): Flow<Double> = queries.getBalance().asFlow().mapToOne(dispatcher)

    override fun getCount(): Flow<Long> =
        queries
            .getCount()
            .asFlow()
            .mapToOne(dispatcher)
            .distinctUntilChanged()

    override suspend fun findDuplicateCandidates(): List<Transaction> =
        withContext(dispatcher) {
            queries.findDuplicateCandidates(::mapTransaction).executeAsList()
        }

    override suspend fun markMerged(
        id: Long,
        survivorId: Long
    ): Unit =
        withContext(dispatcher) {
            queries.markMerged(merged_into_id = survivorId, updated_at = com.cashbuddy.platform.currentTimeMillis(), id = id)
            _mutationEvents.tryEmit(Unit)
        }

    override suspend fun unmarkMerged(id: Long): Unit =
        withContext(dispatcher) {
            queries.unmarkMerged(updated_at = com.cashbuddy.platform.currentTimeMillis(), id = id)
            _mutationEvents.tryEmit(Unit)
        }

    override suspend fun getMergedTransactions(survivorId: Long): List<Transaction> =
        withContext(dispatcher) {
            queries.getMergedRecordsForSurvivor(survivorId, ::mapTransaction).executeAsList()
        }

    override suspend fun getRecentMergeLogs(): List<com.cashbuddy.domain.repository.MergeLogEntry> =
        withContext(dispatcher) {
            queries.getRecentMergeLogs().executeAsList().map {
                com.cashbuddy.domain.repository.MergeLogEntry(
                    id = it.id,
                    survivorId = it.survivor_id,
                    mergedId = it.merged_id,
                    mergedAt = it.merged_at
                )
            }
        }

    override suspend fun getMergeLogCount(): Long =
        withContext(dispatcher) {
            queries.getMergeLogCount().executeAsOne()
        }

    override suspend fun sumActualSpent(
        startTime: Long,
        endTime: Long
    ): Double =
        withContext(dispatcher) {
            queries.sumActualSpent(startTime = startTime, endTime = endTime).executeAsOne()
        }

    override suspend fun sumCardOutstanding(
        startTime: Long,
        endTime: Long
    ): Double =
        withContext(dispatcher) {
            queries.sumCardOutstanding(startTime = startTime, endTime = endTime).executeAsOne()
        }

    override suspend fun sumLentOut(
        startTime: Long,
        endTime: Long
    ): Double =
        withContext(dispatcher) {
            queries.sumLentOut(startTime = startTime, endTime = endTime).executeAsOne()
        }

    override suspend fun updatePaymentMethod(
        id: Long,
        paymentMethod: String
    ): Unit =
        withContext(dispatcher) {
            val now = com.cashbuddy.platform.currentTimeMillis()
            queries.updatePaymentMethod(payment_method = paymentMethod, updated_at = now, id = id)
            _mutationEvents.tryEmit(Unit)
        }

    override suspend fun updateLoanStatus(
        id: Long,
        isLoanGiven: Boolean
    ): Unit =
        withContext(dispatcher) {
            val now = com.cashbuddy.platform.currentTimeMillis()
            queries.updateLoanStatus(is_loan_given = if (isLoanGiven) 1L else 0L, updated_at = now, id = id)
            _mutationEvents.tryEmit(Unit)
        }

    override fun getByCategoryAndPeriod(
        category: String,
        startTime: Long,
        endTime: Long
    ): Flow<List<Transaction>> =
        queries
            .getByCategoryAndPeriod(
                category = category,
                startTime = startTime,
                endTime = endTime,
                mapper = ::mapTransaction
            ).asFlow()
            .mapToList(dispatcher)
            .distinctUntilChanged()

    override suspend fun getAmountsAtMerchant(
        merchant: String,
        fromTimestamp: Long,
        toTimestamp: Long
    ): List<Double> =
        withContext(dispatcher) {
            queries
                .getAmountsAtMerchant(
                    merchant = merchant,
                    fromTimestamp = fromTimestamp,
                    toTimestamp = toTimestamp
                ).executeAsList()
        }

    override suspend fun getHistoryPage(
        searchQuery: String?,
        type: String?,
        categoryId: Long?,
        startTime: Long?,
        endTime: Long?,
        minAmount: Double?,
        maxAmount: Double?,
        cursorTimestamp: Long?,
        cursorId: Long?,
        limit: Long,
        accountId: Long?
    ): List<Transaction> =
        withContext(dispatcher) {
            queries
                .getHistoryPage(
                    searchQuery = searchQuery,
                    type = type,
                    categoryId = categoryId,
                    accountId = accountId,
                    startTime = startTime,
                    endTime = endTime,
                    minAmount = minAmount,
                    maxAmount = maxAmount,
                    cursorTimestamp = cursorTimestamp,
                    cursorId = cursorId,
                    limit = limit,
                    mapper = ::mapTransaction
                ).executeAsList()
        }

    override suspend fun getHistorySummary(
        searchQuery: String?,
        type: String?,
        categoryId: Long?,
        startTime: Long?,
        endTime: Long?,
        minAmount: Double?,
        maxAmount: Double?,
        accountId: Long?
    ): com.cashbuddy.domain.repository.HistorySummary =
        withContext(dispatcher) {
            val row = queries
                .getHistorySummary(
                    searchQuery = searchQuery,
                    type = type,
                    categoryId = categoryId,
                    accountId = accountId,
                    startTime = startTime,
                    endTime = endTime,
                    minAmount = minAmount,
                    maxAmount = maxAmount
                ).executeAsOne()
            com.cashbuddy.domain.repository.HistorySummary(
                totalDebit = row.total_debit,
                totalCredit = row.total_credit,
                totalCount = row.total_count
            )
        }

    override fun getHistorySummaryFlow(
        searchQuery: String?,
        type: String?,
        categoryId: Long?,
        startTime: Long?,
        endTime: Long?,
        minAmount: Double?,
        maxAmount: Double?,
        accountId: Long?
    ): Flow<com.cashbuddy.domain.repository.HistorySummary> =
        queries
            .getHistorySummary(
                searchQuery = searchQuery,
                type = type,
                categoryId = categoryId,
                accountId = accountId,
                startTime = startTime,
                endTime = endTime,
                minAmount = minAmount,
                maxAmount = maxAmount
            ) { totalDebit, totalCredit, totalCount ->
                com.cashbuddy.domain.repository.HistorySummary(
                    totalDebit = totalDebit,
                    totalCredit = totalCredit,
                    totalCount = totalCount
                )
            }.asFlow()
            .mapToOne(dispatcher)
            .distinctUntilChanged()

    override fun getHistoryPageFlow(
        searchQuery: String?,
        type: String?,
        categoryId: Long?,
        startTime: Long?,
        endTime: Long?,
        minAmount: Double?,
        maxAmount: Double?,
        cursorTimestamp: Long?,
        cursorId: Long?,
        limit: Long,
        accountId: Long?
    ): Flow<List<Transaction>> =
        queries
            .getHistoryPage(
                searchQuery = searchQuery,
                type = type,
                categoryId = categoryId,
                accountId = accountId,
                startTime = startTime,
                endTime = endTime,
                minAmount = minAmount,
                maxAmount = maxAmount,
                cursorTimestamp = cursorTimestamp,
                cursorId = cursorId,
                limit = limit,
                mapper = ::mapTransaction
            ).asFlow()
            .mapToList(dispatcher)
            .distinctUntilChanged()

    override suspend fun getAccountCashflowSummary(
        startTime: Long,
        endTime: Long
    ): List<com.cashbuddy.domain.repository.AccountCashflowSummary> =
        withContext(dispatcher) {
            queries
                .getAccountCashflowSummary(startTime = startTime, endTime = endTime) { accountId, accountName, accountType, accountNumber, currentBalance, isPrimary, includeInTotal, periodDebit, periodCredit, txCount ->
                    com.cashbuddy.domain.repository.AccountCashflowSummary(
                        accountId = accountId,
                        accountName = accountName,
                        accountType = accountType,
                        accountNumber = accountNumber,
                        currentBalance = currentBalance,
                        isPrimary = isPrimary,
                        includeInTotal = includeInTotal,
                        periodDebit = periodDebit,
                        periodCredit = periodCredit,
                        txCount = txCount
                    )
                }.executeAsList()
        }

    override suspend fun findByUtr(utr: String): Transaction? =
        withContext(dispatcher) {
            val cleanUtr = utr.trim()
            if (cleanUtr.isBlank()) return@withContext null
            val now = com.cashbuddy.platform.currentTimeMillis()
            val thirtyDaysMs = 30L * 24 * 60 * 60 * 1000L
            val recent = queries.getByDateRange(now - thirtyDaysMs, now + thirtyDaysMs, ::mapTransaction).executeAsList()
            recent.firstOrNull { tx ->
                val txUtr = com.cashbuddy.core.prob.Regexes.UTR
                    .find(tx.rawText)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.trim()
                    ?: com.cashbuddy.core.prob.Regexes.UTR
                        .find(tx.notes ?: "")
                        ?.groupValues
                        ?.getOrNull(1)
                        ?.trim()
                    ?: if (tx.rawText.contains(cleanUtr) || tx.notes?.contains(cleanUtr) == true) cleanUtr else null
                txUtr != null && txUtr.equals(cleanUtr, ignoreCase = true)
            }
        }

    private fun mapTransaction(
        id: Long,
        amount: Double,
        type: String,
        currency: String,
        merchant: String,
        categoryId: Long,
        accountId: Long?,
        sourceApp: String,
        rawText: String,
        confidence: Double,
        status: String,
        notes: String?,
        timestamp: Long,
        createdAt: Long,
        updatedAt: Long,
        isMerged: Long,
        mergedIntoId: Long?,
        paymentMethod: String,
        isLoanGiven: Long,
        categoryName: String?,
        categoryColor: String?,
        categoryIcon: String?,
        accountName: String?,
        accountType: String?
    ): Transaction {
        return Transaction(
            id = id,
            amount = amount,
            type = TransactionType.valueOf(type),
            currency = currency,
            merchant = merchant,
            categoryId = categoryId,
            accountId = accountId,
            sourceApp = sourceApp,
            rawText = rawText,
            confidence = confidence.toFloat(),
            status = TransactionStatus.valueOf(status),
            notes = notes,
            timestamp = timestamp,
            createdAt = createdAt,
            updatedAt = updatedAt,
            isMerged = isMerged == 1L,
            mergedIntoId = mergedIntoId,
            paymentMethod = paymentMethod,
            isLoanGiven = isLoanGiven == 1L,
            categoryName = categoryName,
            categoryColor = categoryColor,
            categoryIcon = categoryIcon,
            accountName = accountName,
            accountType = accountType,
            utr = com.cashbuddy.core.prob.Regexes.UTR
                .find(rawText)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                ?: com.cashbuddy.core.prob.Regexes.UTR
                    .find(notes ?: "")
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.trim()
        )
    }
}
