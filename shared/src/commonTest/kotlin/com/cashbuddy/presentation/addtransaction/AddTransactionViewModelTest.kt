// NO-NETWORK
package com.cashbuddy.presentation.addtransaction

import app.cash.turbine.test
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType
import com.cashbuddy.domain.model.Category
import com.cashbuddy.domain.model.CategoryType
import com.cashbuddy.domain.model.DateRangeSummary
import com.cashbuddy.domain.model.MerchantRule
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.domain.repository.CategoryBreakdown
import com.cashbuddy.domain.repository.CategoryRepository
import com.cashbuddy.domain.repository.MerchantRuleRepository
import com.cashbuddy.domain.repository.MergeLogEntry
import com.cashbuddy.domain.repository.TransactionRepository
import com.cashbuddy.domain.usecase.ManualAddTransactionUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AddTransactionViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeTxRepo : TransactionRepository {
        val inserted = mutableListOf<Transaction>()

        override fun getAll(): Flow<List<Transaction>> = flowOf(inserted.toList())

        override fun getById(id: Long): Flow<Transaction?> = flowOf(inserted.find { it.id == id })

        override fun getPending(): Flow<List<Transaction>> = flowOf(emptyList())

        override fun getRecent(limit: Long): Flow<List<Transaction>> = flowOf(inserted.toList())

        override fun getByDateRange(
            start: Long,
            end: Long
        ): Flow<List<Transaction>> = flowOf(inserted.toList())

        override fun getByDateRangeWithLimit(
            start: Long,
            end: Long,
            limit: Long
        ): Flow<List<Transaction>> = flowOf(emptyList())

        override fun getSummaryByDateRange(
            start: Long,
            end: Long
        ): Flow<DateRangeSummary> = flowOf(DateRangeSummary(0.0, 0.0, 0L))

        override fun getCategoryBreakdown(
            start: Long,
            end: Long
        ): Flow<List<CategoryBreakdown>> = flowOf(emptyList())

        override suspend fun insert(transaction: Transaction): Long {
            val id = (inserted.size + 1).toLong()
            inserted.add(transaction.copy(id = id))
            return id
        }

        override suspend fun update(transaction: Transaction) {}

        override suspend fun updateStatus(
            id: Long,
            status: TransactionStatus
        ) {}

        override suspend fun deleteById(id: Long) {}

        override fun getBalance(): Flow<Double> = flowOf(0.0)

        override fun getCount(): Flow<Long> = flowOf(inserted.size.toLong())

        override suspend fun findDuplicateCandidates(): List<Transaction> = emptyList()

        override suspend fun markMerged(
            id: Long,
            survivorId: Long
        ) {}

        override suspend fun unmarkMerged(id: Long) {}

        override suspend fun getMergedTransactions(survivorId: Long): List<Transaction> = emptyList()

        override suspend fun getRecentMergeLogs(): List<MergeLogEntry> = emptyList()

        override suspend fun getMergeLogCount(): Long = 0L

        override fun getByCategoryAndPeriod(
            category: String,
            startTime: Long,
            endTime: Long
        ): Flow<List<Transaction>> = flowOf(emptyList())
    }

    private class FakeAccountRepo : AccountRepository {
        private val items = listOf(Account(1L, "HDFC", AccountType.BANK, balance = 5000.0, createdAt = 0L, updatedAt = 0L))

        override fun getAll(): Flow<List<Account>> = flowOf(items)

        override fun getById(id: Long): Flow<Account?> = flowOf(items.find { it.id == id })

        override fun getByType(type: AccountType): Flow<List<Account>> = flowOf(items)

        override suspend fun insert(account: Account): Long = 1L

        override suspend fun update(account: Account) {}

        override suspend fun updateBalance(
            id: Long,
            balance: Double
        ) {}

        override suspend fun deleteById(id: Long) {}

        override suspend fun seedDefaults(currentTimestamp: Long) {}

        override fun getCount(): Flow<Long> = flowOf(items.size.toLong())
    }

    private class FakeCategoryRepo : CategoryRepository {
        private val items = listOf(Category(1L, "Food & Dining", CategoryType.EXPENSE, "food", "#FF0000", isDefault = true))

        override fun getAll(): Flow<List<Category>> = flowOf(items)

        override fun getByType(type: CategoryType): Flow<List<Category>> = flowOf(items)

        override fun getById(id: Long): Flow<Category?> = flowOf(items.find { it.id == id })

        override suspend fun seedDefaults(currentTimestamp: Long) {}
    }

    private class FakeMerchantRuleRepo : MerchantRuleRepository {
        override fun getAll(): Flow<List<MerchantRule>> = flowOf(emptyList())

        override suspend fun findMatch(merchant: String): MerchantRule? = null

        override suspend fun learnRule(
            merchant: String,
            categoryId: Long,
            priority: Long
        ) {}

        override suspend fun deleteById(id: Long) {}
    }

    private fun createViewModel(txRepo: FakeTxRepo = FakeTxRepo()): AddTransactionViewModel {
        val accRepo = FakeAccountRepo()
        val ruleRepo = FakeMerchantRuleRepo()
        return AddTransactionViewModel(
            manualAddTransactionUseCase = ManualAddTransactionUseCase(txRepo, accRepo, ruleRepo),
            categoryRepository = FakeCategoryRepo(),
            accountRepository = accRepo,
            transactionRepository = txRepo,
            merchantRuleRepository = ruleRepo
        )
    }

    @Test
    fun uiStateEmitsLoadedCategoriesAndAccounts() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            vm.uiState.test {
                val state = awaitItem()
                assertFalse(state.isLoading)
                assertEquals(1, state.categories.size)
                assertEquals("Food & Dining", state.categories.first().name)
                assertEquals(1, state.accounts.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun prefilledUtrEmitsUpdatesViaStateFlow() =
        runTest(testDispatcher) {
            val vm = createViewModel()
            vm.prefilledUtr.test {
                assertEquals(null, awaitItem())
                vm.setPrefilledUtr("429819201928")
                assertEquals("429819201928", awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun saveTransactionInsertsConfirmedTxAndEmitsSavedEffect() =
        runTest(testDispatcher) {
            val txRepo = FakeTxRepo()
            val vm = createViewModel(txRepo)

            vm.savedEffect.test {
                vm.saveTransaction(
                    amount = 180.0,
                    type = TransactionType.DEBIT,
                    merchant = "Chai Point",
                    categoryId = 1L,
                    accountId = 1L,
                    notes = "Evening tea"
                )
                awaitItem() // Unit emitted on save
                cancelAndIgnoreRemainingEvents()
            }

            // Wait briefly for the optimistic persistScope write on Dispatchers.Default to complete
            val deadline = com.cashbuddy.platform.currentTimeMillis() + 2000L
            while (txRepo.inserted.isEmpty() && com.cashbuddy.platform.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(10)
            }
            assertTrue(txRepo.inserted.size == 1, "Expected 1 persisted transaction, got ${txRepo.inserted.size}")
            val saved = txRepo.inserted.first()
            assertEquals(180.0, saved.amount)
            assertEquals("Chai Point", saved.merchant)
            assertEquals(TransactionStatus.CONFIRMED, saved.status)
        }
}
