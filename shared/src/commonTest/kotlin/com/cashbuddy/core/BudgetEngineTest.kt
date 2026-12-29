// NO-NETWORK
package com.cashbuddy.core

import com.cashbuddy.core.budget.BudgetEngine
import com.cashbuddy.domain.model.AlertState
import com.cashbuddy.domain.model.Budget
import com.cashbuddy.domain.model.BudgetCategories
import com.cashbuddy.domain.model.BudgetPeriod
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.domain.repository.CategoryBreakdown
import com.cashbuddy.domain.repository.MergeLogEntry
import com.cashbuddy.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class BudgetEngineTest {
    private class FakeTransactionRepo : TransactionRepository {
        val txs = mutableListOf<Transaction>()

        override fun getByCategoryAndPeriod(
            category: String,
            startTime: Long,
            endTime: Long
        ): Flow<List<Transaction>> =
            flowOf(
                txs.filter {
                    (it.categoryName == category || it.categoryId.toString() == category) &&
                        it.type == TransactionType.DEBIT &&
                        it.timestamp in startTime..endTime &&
                        !it.isMerged
                }
            )

        override fun getAll(): Flow<List<Transaction>> = flowOf(txs.filter { !it.isMerged })

        override fun getById(id: Long): Flow<Transaction?> = flowOf(txs.find { it.id == id })

        override fun getPending(): Flow<List<Transaction>> = flowOf(emptyList())

        override fun getRecent(limit: Long): Flow<List<Transaction>> = flowOf(emptyList())

        override fun getByDateRange(
            start: Long,
            end: Long
        ): Flow<List<Transaction>> =
            // Mirror the production SQL (transactions.sq getByDateRange):
            // timestamp BETWEEN ? AND ? AND is_merged = 0. Status/type filters are
            // applied by BudgetEngine.computeStatus, exactly like the real queries.
            flowOf(txs.filter { it.timestamp in start..end && !it.isMerged })

        override fun getByDateRangeWithLimit(
            start: Long,
            end: Long,
            limit: Long
        ): Flow<List<Transaction>> = flowOf(emptyList())

        override fun getSummaryByDateRange(
            start: Long,
            end: Long
        ): Flow<com.cashbuddy.domain.model.DateRangeSummary> =
            flowOf(
                com.cashbuddy.domain.model
                    .DateRangeSummary(0.0, 0.0, 0L)
            )

        override fun getCategoryBreakdown(
            start: Long,
            end: Long
        ): Flow<List<CategoryBreakdown>> = flowOf(emptyList())

        override suspend fun insert(transaction: Transaction): Long {
            val id = (txs.size + 1).toLong()
            txs.add(transaction.copy(id = id))
            return id
        }

        override suspend fun update(transaction: Transaction) {}

        override suspend fun updateStatus(
            id: Long,
            status: TransactionStatus
        ) {}

        override suspend fun deleteById(id: Long) {}

        override fun getBalance(): Flow<Double> = flowOf(0.0)

        override fun getCount(): Flow<Long> = flowOf(0L)

        override suspend fun findDuplicateCandidates(): List<Transaction> = emptyList()

        override suspend fun markMerged(
            id: Long,
            survivorId: Long
        ) {}

        override suspend fun unmarkMerged(id: Long) {}

        override suspend fun getMergedTransactions(survivorId: Long): List<Transaction> = emptyList()

        override suspend fun getRecentMergeLogs(): List<MergeLogEntry> = emptyList()

        override suspend fun getMergeLogCount(): Long = 0L
    }

    private val fixedUtc = TimeZone.UTC

    // October 15, 2026, 12:00:00 UTC = 1792065600000L
    private val oct15_2026 = 1792065600000L

    @Test
    fun testBudgetWithZeroTransactions() =
        runBlocking {
            val repo = FakeTransactionRepo()
            val engine = BudgetEngine(repo, fixedUtc)

            val budget = Budget(
                id = "b1",
                category = "Food",
                amount = 10000.0,
                period = BudgetPeriod.MONTHLY,
                startDate = 1000L,
                isActive = true,
                createdAt = 1000L,
                updatedAt = 1000L
            )

            val status = engine.statusFor(budget, oct15_2026)
            assertEquals(0.0, status.spent)
            assertEquals(10000.0, status.remaining)
            assertEquals(0.0f, status.percentUsed)
            assertEquals(AlertState.ON_TRACK, status.state)
        }

    @Test
    fun testBudgetAtExactly100Percent() =
        runBlocking {
            val repo = FakeTransactionRepo()
            val engine = BudgetEngine(repo, fixedUtc)

            val budget = Budget(
                id = "b2",
                category = "Groceries",
                amount = 5000.0,
                period = BudgetPeriod.MONTHLY,
                startDate = 1000L,
                isActive = true,
                createdAt = 1000L,
                updatedAt = 1000L
            )

            repo.insert(
                Transaction(
                    id = 1L,
                    amount = 5000.0,
                    type = TransactionType.DEBIT,
                    currency = "INR",
                    merchant = "Supermarket",
                    categoryId = 1L,
                    categoryName = "Groceries",
                    sourceApp = "GPAY",
                    rawText = "Paid 5000",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026,
                    createdAt = oct15_2026,
                    updatedAt = oct15_2026
                )
            )

            val status = engine.statusFor(budget, oct15_2026)
            assertEquals(5000.0, status.spent)
            assertEquals(0.0, status.remaining)
            assertEquals(100.0f, status.percentUsed)
            assertEquals(AlertState.EXCEEDED, status.state)
        }

    @Test
    fun testBudgetCrossingPeriodBoundary() =
        runBlocking {
            val repo = FakeTransactionRepo()
            val engine = BudgetEngine(repo, fixedUtc)

            val budget = Budget(
                id = "b3",
                category = "Transport",
                amount = 3000.0,
                period = BudgetPeriod.MONTHLY,
                startDate = 1000L,
                isActive = true,
                createdAt = 1000L,
                updatedAt = 1000L
            )

            val octRange = engine.periodRange(BudgetPeriod.MONTHLY, oct15_2026)
            val octStartInstant = Instant.fromEpochMilliseconds(octRange.first).toLocalDateTime(fixedUtc)
            val octEndInstant = Instant.fromEpochMilliseconds(octRange.last).toLocalDateTime(fixedUtc)

            assertEquals(2026, octStartInstant.year)
            assertEquals(10, octStartInstant.monthNumber)
            assertEquals(1, octStartInstant.dayOfMonth)

            assertEquals(2026, octEndInstant.year)
            assertEquals(10, octEndInstant.monthNumber)
            assertEquals(31, octEndInstant.dayOfMonth)

            // Add transaction in September (previous period)
            val sepTimestamp = octRange.first - 1000L
            repo.insert(
                Transaction(
                    id = 1L,
                    amount = 2500.0,
                    type = TransactionType.DEBIT,
                    currency = "INR",
                    merchant = "Metro",
                    categoryId = 2L,
                    categoryName = "Transport",
                    sourceApp = "GPAY",
                    rawText = "Paid 2500",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = sepTimestamp,
                    createdAt = sepTimestamp,
                    updatedAt = sepTimestamp
                )
            )

            // In October, previous month spending is not counted
            val statusOct = engine.statusFor(budget, oct15_2026)
            assertEquals(0.0, statusOct.spent)
            assertEquals(AlertState.ON_TRACK, statusOct.state)

            // Add transaction in October
            repo.insert(
                Transaction(
                    id = 2L,
                    amount = 2500.0,
                    type = TransactionType.DEBIT,
                    currency = "INR",
                    merchant = "Uber",
                    categoryId = 2L,
                    categoryName = "Transport",
                    sourceApp = "GPAY",
                    rawText = "Paid 2500",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026,
                    createdAt = oct15_2026,
                    updatedAt = oct15_2026
                )
            )

            val statusOctAfter = engine.statusFor(budget, oct15_2026)
            assertEquals(2500.0, statusOctAfter.spent)
            // 2500 / 3000 = 83.33% -> WARNING
            assertEquals(AlertState.WARNING, statusOctAfter.state)

            // Check November timestamp: October spending rolls over (reset to zero for new month)
            val novTimestamp = octRange.last + 1000L
            val statusNov = engine.statusFor(budget, novTimestamp)
            assertEquals(0.0, statusNov.spent)
            assertEquals(AlertState.ON_TRACK, statusNov.state)
        }

    @Test
    fun testBudgetWithMergedTransactionsExcluded() =
        runBlocking {
            val repo = FakeTransactionRepo()
            val engine = BudgetEngine(repo, fixedUtc)

            val budget = Budget(
                id = "b4",
                category = "Dining",
                amount = 4000.0,
                period = BudgetPeriod.MONTHLY,
                startDate = 1000L,
                isActive = true,
                createdAt = 1000L,
                updatedAt = 1000L
            )

            // Active valid transaction: ₹1,500
            repo.insert(
                Transaction(
                    id = 1L,
                    amount = 1500.0,
                    type = TransactionType.DEBIT,
                    currency = "INR",
                    merchant = "Cafe",
                    categoryId = 3L,
                    categoryName = "Dining",
                    sourceApp = "GPAY",
                    rawText = "Paid 1500",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026,
                    createdAt = oct15_2026,
                    updatedAt = oct15_2026,
                    isMerged = false
                )
            )

            // Duplicate/merged transaction: ₹3,000 (should be excluded)
            repo.insert(
                Transaction(
                    id = 2L,
                    amount = 3000.0,
                    type = TransactionType.DEBIT,
                    currency = "INR",
                    merchant = "Cafe Duplicate",
                    categoryId = 3L,
                    categoryName = "Dining",
                    sourceApp = "GPAY",
                    rawText = "Paid 3000",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026,
                    createdAt = oct15_2026,
                    updatedAt = oct15_2026,
                    isMerged = true,
                    mergedIntoId = 1L
                )
            )

            val status = engine.statusFor(budget, oct15_2026)
            // Only 1500 should be counted, not 4500
            assertEquals(1500.0, status.spent)
            assertEquals(2500.0, status.remaining)
            assertEquals(AlertState.ON_TRACK, status.state)
        }

    @Test
    fun testGlobalBudgetSumsAllDebitTransactions() =
        runBlocking {
            val repo = FakeTransactionRepo()
            val engine = BudgetEngine(repo, fixedUtc)

            // Global Budget: ₹5,000 limit
            val globalBudget = Budget(
                id = "global_1",
                category = BudgetCategories.GLOBAL,
                amount = 5000.0,
                period = BudgetPeriod.MONTHLY,
                startDate = oct15_2026 - 100_000L,
                isActive = true,
                createdAt = oct15_2026,
                updatedAt = oct15_2026
            )

            // 1. Dining expense: ₹1,500
            repo.insert(
                Transaction(
                    amount = 1500.0,
                    type = TransactionType.DEBIT,
                    merchant = "Restaurant",
                    categoryId = 1L,
                    categoryName = "Dining",
                    sourceApp = "GPAY",
                    rawText = "Paid 1500",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026
                )
            )

            // 2. Transport expense: ₹1,000
            repo.insert(
                Transaction(
                    amount = 1000.0,
                    type = TransactionType.DEBIT,
                    merchant = "Metro",
                    categoryId = 2L,
                    categoryName = "Transport",
                    sourceApp = "GPAY",
                    rawText = "Paid 1000",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026
                )
            )

            // 3. Salary income: ₹20,000 (CREDIT - should be ignored)
            repo.insert(
                Transaction(
                    amount = 20000.0,
                    type = TransactionType.CREDIT,
                    merchant = "Salary",
                    categoryId = 3L,
                    categoryName = "Salary",
                    sourceApp = "SMS",
                    rawText = "Credited 20000",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026
                )
            )

            // 4. Merged transaction: ₹500 (isMerged = true - should be ignored)
            val mergedId = repo.insert(
                Transaction(
                    amount = 500.0,
                    type = TransactionType.DEBIT,
                    merchant = "Metro Duplicate",
                    categoryId = 2L,
                    categoryName = "Transport",
                    sourceApp = "GPAY",
                    rawText = "Paid 500",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026,
                    isMerged = true,
                    mergedIntoId = 2L
                )
            )

            val status = engine.statusFor(globalBudget, oct15_2026)
            // Total spent = 1500 + 1000 = 2500.0 (50% used)
            assertEquals(2500.0, status.spent)
            assertEquals(2500.0, status.remaining)
            assertEquals(50.0f, status.percentUsed)
            assertEquals(AlertState.ON_TRACK, status.state)
        }

    @Test
    fun testCategoryBudgetStillComputesOnlyItsCategory() =
        runBlocking {
            val repo = FakeTransactionRepo()
            val engine = BudgetEngine(repo, fixedUtc)

            val diningBudget = Budget(
                id = "cat_1",
                category = "Dining",
                amount = 2000.0,
                period = BudgetPeriod.MONTHLY,
                startDate = oct15_2026 - 100_000L,
                isActive = true,
                createdAt = oct15_2026,
                updatedAt = oct15_2026
            )

            // Dining expense: ₹1,500
            repo.insert(
                Transaction(
                    amount = 1500.0,
                    type = TransactionType.DEBIT,
                    merchant = "Restaurant",
                    categoryId = 1L,
                    categoryName = "Dining",
                    sourceApp = "GPAY",
                    rawText = "Paid 1500",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026
                )
            )

            // Transport expense: ₹1,000 (different category)
            repo.insert(
                Transaction(
                    amount = 1000.0,
                    type = TransactionType.DEBIT,
                    merchant = "Metro",
                    categoryId = 2L,
                    categoryName = "Transport",
                    sourceApp = "GPAY",
                    rawText = "Paid 1000",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026
                )
            )

            val status = engine.statusFor(diningBudget, oct15_2026)
            // Should only count Dining = 1500.0 (75% used)
            assertEquals(1500.0, status.spent)
            assertEquals(500.0, status.remaining)
            assertEquals(75.0f, status.percentUsed)
            assertEquals(AlertState.ON_TRACK, status.state)
        }

    @Test
    fun testCommittedAndDiscretionarySpend() =
        runBlocking {
            val repo = FakeTransactionRepo()
            val oct15_2026 = 1792051200000L

            // 10 BMTC rides of ₹18 in Transport category
            for (i in 0 until 10) {
                repo.insert(
                    Transaction(
                        id = (i + 1).toLong(),
                        amount = 18.0,
                        type = TransactionType.DEBIT,
                        merchant = "BMTC",
                        categoryId = 2L,
                        categoryName = "Transport",
                        sourceApp = "GPAY",
                        rawText = "BMTC ₹18",
                        confidence = 1.0f,
                        status = TransactionStatus.CONFIRMED,
                        timestamp = oct15_2026 - (i * 24L * 3600_000L)
                    )
                )
            }

            // 1 Uber ride of ₹200 (discretionary)
            repo.insert(
                Transaction(
                    id = 100L,
                    amount = 200.0,
                    type = TransactionType.DEBIT,
                    merchant = "Uber",
                    categoryId = 2L,
                    categoryName = "Transport",
                    sourceApp = "UBER",
                    rawText = "Uber ₹200",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = oct15_2026
                )
            )

            val pattern = com.cashbuddy.domain.model.RecurringPattern(
                id = 1L,
                merchantNormalized = "bmtc",
                amountPaise = 1800L,
                occurrenceCount = 10,
                medianIntervalHours = 24.0,
                cv = 0.01,
                periodHours = 24,
                autocorrelationPeak = 0.9,
                firstSeen = oct15_2026 - (10 * 24L * 3600_000L),
                lastSeen = oct15_2026,
                lastUpdated = oct15_2026
            )

            val fakePatternRepo = object : com.cashbuddy.domain.repository.RecurringPatternRepository {
                override suspend fun upsertAll(patterns: List<com.cashbuddy.domain.model.RecurringPattern>) {}

                override fun getAll(): kotlinx.coroutines.flow.Flow<List<com.cashbuddy.domain.model.RecurringPattern>> = kotlinx.coroutines.flow.flowOf(listOf(pattern))

                override suspend fun getAllList(): List<com.cashbuddy.domain.model.RecurringPattern> = listOf(pattern)

                override suspend fun findByMerchant(merchant: String): List<com.cashbuddy.domain.model.RecurringPattern> = listOf(pattern).filter { it.merchantNormalized == merchant.trim().lowercase() }

                override suspend fun findByMerchantAndAmount(
                    merchant: String,
                    amountPaise: Long
                ): com.cashbuddy.domain.model.RecurringPattern? = null

                override suspend fun deleteById(id: Long) {}

                override suspend fun deleteAll() {}
            }

            val engine = BudgetEngine(
                transactionRepository = repo,
                recurringPatternRepository = fakePatternRepo,
                timeZone = TimeZone.of("Asia/Kolkata")
            )

            val budget = Budget(
                id = "b1",
                category = "Transport",
                amount = 1000.0,
                period = BudgetPeriod.MONTHLY,
                startDate = oct15_2026 - (15L * 24 * 3600_000L)
            )

            val status = engine.statusFor(budget, oct15_2026)
            // Total spent: 10 * 18 + 200 = 380.0
            assertEquals(380.0, status.spent)
            // Committed: 10 * 18 = 180.0
            assertEquals(180.0, status.committed)
            // Discretionary: 380 - 180 = 200.0
            assertEquals(200.0, status.discretionary)
            assertEquals(1, status.recurringPatternCount)
        }
}
