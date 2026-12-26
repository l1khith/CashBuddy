// NO-NETWORK
package com.cashbuddy.domain.usecase

import com.cashbuddy.core.CategoryEngine
import com.cashbuddy.core.prob.Calibrator
import com.cashbuddy.core.prob.Contribution
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.AccountType
import com.cashbuddy.domain.model.Category
import com.cashbuddy.domain.model.CategoryType
import com.cashbuddy.domain.model.DateRangeSummary
import com.cashbuddy.domain.model.DebugLogEntry
import com.cashbuddy.domain.model.MerchantRule
import com.cashbuddy.domain.model.RecurringPattern
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.domain.repository.CategoryBreakdown
import com.cashbuddy.domain.repository.CategoryRepository
import com.cashbuddy.domain.repository.DebugLogRepository
import com.cashbuddy.domain.repository.LearnedTokenRepository
import com.cashbuddy.domain.repository.MerchantRuleRepository
import com.cashbuddy.domain.repository.MergeLogEntry
import com.cashbuddy.domain.repository.RecurringPatternRepository
import com.cashbuddy.domain.repository.SettingsRepository
import com.cashbuddy.domain.repository.TokenStats
import com.cashbuddy.domain.repository.TrainingDataRepository
import com.cashbuddy.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UseCasesTest {
    // --- Minimal in-memory fakes ---

    private class FakeTxRepo(
        initial: List<Transaction> = emptyList()
    ) : TransactionRepository {
        val items = initial.toMutableList()
        private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1L
        val ops = mutableListOf<String>()

        override fun getAll(): Flow<List<Transaction>> = flowOf(items.toList())

        override fun getById(id: Long): Flow<Transaction?> = flowOf(items.find { it.id == id })

        override fun getPending(): Flow<List<Transaction>> = flowOf(items.filter { it.status == TransactionStatus.PENDING })

        override fun getRecent(limit: Long): Flow<List<Transaction>> = flowOf(items.take(limit.toInt()))

        override fun getByDateRange(
            start: Long,
            end: Long
        ): Flow<List<Transaction>> = flowOf(items.filter { it.timestamp in start..end })

        override fun getByDateRangeWithLimit(
            start: Long,
            end: Long,
            limit: Long
        ): Flow<List<Transaction>> = flowOf(items.filter { it.timestamp in start..end }.take(limit.toInt()))

        override fun getSummaryByDateRange(
            start: Long,
            end: Long
        ): Flow<DateRangeSummary> {
            val inRange = items.filter { it.timestamp in start..end }
            val debit = inRange.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
            val credit = inRange.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount }
            return flowOf(DateRangeSummary(debit, credit, inRange.size.toLong()))
        }

        override fun getCategoryBreakdown(
            start: Long,
            end: Long
        ): Flow<List<CategoryBreakdown>> = flowOf(emptyList())

        override suspend fun insert(transaction: Transaction): Long {
            val id = nextId++
            items.add(transaction.copy(id = id))
            ops.add("insert:$id")
            return id
        }

        override suspend fun insertAll(transactions: List<Transaction>): List<Long> = transactions.map { insert(it) }

        override suspend fun update(transaction: Transaction) {
            val idx = items.indexOfFirst { it.id == transaction.id }
            if (idx >= 0) items[idx] = transaction
            ops.add("update:${transaction.id}")
        }

        override suspend fun updateStatus(
            id: Long,
            status: TransactionStatus
        ) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx >= 0) items[idx] = items[idx].copy(status = status)
            ops.add("status:$id:$status")
        }

        override suspend fun deleteById(id: Long) {
            items.removeAll { it.id == id }
            ops.add("delete:$id")
        }

        override fun getBalance(): Flow<Double> = flowOf(4200.0)

        override fun getCount(): Flow<Long> = flowOf(items.size.toLong())

        override suspend fun findDuplicateCandidates(): List<Transaction> = items.filter { !it.isMerged }

        override suspend fun findByUtr(utr: String): Transaction? = items.find { it.utr == utr || it.rawText.contains(utr) }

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
        ): List<Transaction> {
            val sorted = items.sortedWith(compareByDescending<Transaction> { it.timestamp }.thenByDescending { it.id })
            val filtered = if (cursorTimestamp != null && cursorId != null) {
                sorted.filter { it.timestamp < cursorTimestamp || (it.timestamp == cursorTimestamp && it.id < cursorId) }
            } else {
                sorted
            }
            return filtered.take(limit.toInt())
        }
    }

    private class FakeAccountRepo(
        initial: List<Account> = emptyList()
    ) : AccountRepository {
        val items = initial.toMutableList()

        override fun getAll(): Flow<List<Account>> = flowOf(items.toList())

        override fun getById(id: Long): Flow<Account?> = flowOf(items.find { it.id == id })

        override fun getByType(type: AccountType): Flow<List<Account>> = flowOf(items.filter { it.type == type })

        override suspend fun insert(account: Account): Long = account.id.also { items.add(account) }

        override suspend fun update(account: Account) {}

        override suspend fun updateBalance(
            id: Long,
            balance: Double
        ) {}

        override suspend fun deleteById(id: Long) {
            items.removeAll { it.id == id }
        }

        override suspend fun seedDefaults(currentTimestamp: Long) {}

        override fun getCount(): Flow<Long> = flowOf(items.size.toLong())

        override fun getTotalActiveBalance(): Flow<Double> = flowOf(items.sumOf { it.balance })
    }

    private class FakeCategoryRepo(
        initial: List<Category>
    ) : CategoryRepository {
        val items = initial.toMutableList()

        override fun getAll(): Flow<List<Category>> = flowOf(items.toList())

        override fun getByType(type: CategoryType): Flow<List<Category>> = flowOf(items.filter { it.type == type })

        override fun getById(id: Long): Flow<Category?> = flowOf(items.find { it.id == id })

        override suspend fun seedDefaults(currentTimestamp: Long) {}
    }

    private class FakeMerchantRuleRepo(
        initial: List<MerchantRule> = emptyList()
    ) : MerchantRuleRepository {
        val rules = initial.toMutableList()
        val deletedIds = mutableListOf<Long>()
        val learned = mutableListOf<Triple<String, Long, Long>>()

        override fun getAll(): Flow<List<MerchantRule>> = flowOf(rules.toList())

        override suspend fun findMatch(merchant: String): MerchantRule? = rules.find { merchant.contains(it.pattern, ignoreCase = true) }

        override suspend fun learnRule(
            merchant: String,
            categoryId: Long,
            priority: Long
        ) {
            learned.add(Triple(merchant, categoryId, priority))
        }

        override suspend fun deleteById(id: Long) {
            deletedIds.add(id)
            rules.removeAll { it.id == id }
        }
    }

    private class FakeSettingsRepo(
        private val autoConfirm: Double = 10000.0,
        private val minConf: Float = 0.85f
    ) : SettingsRepository {
        override fun getSettings(): Flow<com.cashbuddy.domain.model.UserSettings> =
            flowOf(
                com.cashbuddy.domain.model
                    .UserSettings(autoConfirmThreshold = autoConfirm, minConfidenceThreshold = minConf)
            )

        override suspend fun updateSettings(settings: com.cashbuddy.domain.model.UserSettings) {}

        override fun getNotificationEnabled(): Flow<Boolean> = flowOf(true)

        override suspend fun setNotificationEnabled(enabled: Boolean) {}

        override fun getAutoConfirmThreshold(): Flow<Double> = flowOf(autoConfirm)

        override suspend fun setAutoConfirmThreshold(threshold: Double) {}

        override fun getMinConfidenceThreshold(): Flow<Float> = flowOf(minConf)

        override suspend fun setMinConfidenceThreshold(confidence: Float) {}

        override fun getBiometricEnabled(): Flow<Boolean> = flowOf(false)

        override suspend fun setBiometricEnabled(enabled: Boolean) {}

        override suspend fun setDeveloperMode(enabled: Boolean) {}

        override fun getDebugLogEnabled(): Flow<Boolean> = flowOf(false)

        override suspend fun setDebugLogEnabled(enabled: Boolean) {}

        override suspend fun setPreferredCurrency(currencyCode: String) {}

        override fun getIgnoredPackages(): Flow<List<String>> = flowOf(emptyList())

        override suspend fun isPackageIgnored(packageName: String): Boolean = false

        override suspend fun addIgnoredPackage(packageName: String) {}

        override suspend fun removeIgnoredPackage(packageName: String) {}

        override fun getSmartNotificationsEnabled(): Flow<Boolean> = flowOf(true)

        override suspend fun setSmartNotificationsEnabled(enabled: Boolean) {}

        override suspend fun setCustomAppName(name: String) {}

        override fun getCustomAppSubtitle(): Flow<String> = flowOf("")

        override suspend fun setCustomAppSubtitle(subtitle: String) {}

        override fun getShowAppLogo(): Flow<Boolean> = flowOf(true)

        override suspend fun setShowAppLogo(show: Boolean) {}

        override suspend fun setNavOrder(order: String) {}

        override suspend fun setShowHealthInTopBar(show: Boolean) {}

        override fun getLastSyncTimestamp(): Flow<Long> = flowOf(0L)

        override suspend fun setLastSyncTimestamp(timestamp: Long) {}

        override fun getDailyWrapUpTime(): Flow<Pair<Int, Int>> = flowOf(21 to 0)

        override suspend fun setDailyWrapUpTime(
            hour: Int,
            minute: Int
        ) {}
    }

    private class FakeLearnedTokenRepo(
        private val ops: MutableList<String>? = null
    ) : LearnedTokenRepository {
        val records = mutableListOf<Triple<Boolean, Set<String>, String?>>()

        override suspend fun record(
            isTransaction: Boolean,
            tokens: Set<String>,
            rawId: String?
        ) {
            records.add(Triple(isTransaction, tokens, rawId))
            ops?.add("record:$isTransaction")
        }

        override suspend fun getAllSignificant(): Map<String, TokenStats> = emptyMap()

        override fun getAllSignificantSync(): Map<String, TokenStats> = emptyMap()

        override suspend fun getTokenStats(tokens: Set<String>): Map<String, TokenStats> = emptyMap()

        override fun getTokenStatsSync(tokens: Set<String>): Map<String, TokenStats> = emptyMap()

        override suspend fun purgeExcessTokens(maxCount: Long): Int = 0

        override suspend fun clear() {
            records.clear()
        }
    }

    private class FakeDebugLogRepo(
        private val entries: Map<String, DebugLogEntry>
    ) : DebugLogRepository {
        override suspend fun insert(entry: DebugLogEntry) {}

        override suspend fun updateClassification(
            id: String,
            detectedSource: String?,
            evidenceJson: String?,
            pTransaction: Double?,
            contributionsJson: String?,
            fieldConfidencesJson: String?
        ) {}

        override suspend fun updatePolicy(
            id: String,
            policyAction: String?
        ) {}

        override suspend fun updateOutcome(
            id: String,
            policyAction: String?,
            pipelineOutcome: String?,
            resultingTxId: String?,
            mergeTargetId: String?,
            errorMessage: String?,
            rawText: String?
        ) {}

        override suspend fun getByResultingTxId(txId: String): DebugLogEntry? = entries[txId]

        override suspend fun clearAll() {}

        override suspend fun count(): Long = entries.size.toLong()
    }

    private class FakeCalibrator : Calibrator {
        val observations = mutableListOf<Triple<String, Boolean, Boolean>>()

        override suspend fun calibratedLR(
            signal: String,
            baseLR: Double
        ): Double = baseLR

        override suspend fun observe(
            signal: String,
            wasCorrect: Boolean,
            wasPositive: Boolean
        ) {
            observations.add(Triple(signal, wasCorrect, wasPositive))
        }
    }

    private class FakeTrainingDataRepo : TrainingDataRepository {
        val corrections = mutableListOf<Pair<String?, String>>()

        override suspend fun recordRawNotification(
            rawText: String,
            source: String,
            sourceApp: String?,
            extractedAmount: Double?,
            extractedType: String?,
            extractedMerchant: String?,
            timestamp: Long
        ): Long = 1L

        override suspend fun recordCorrection(
            merchant: String,
            sourceApp: String?,
            rawText: String?,
            oldCategory: String?,
            newCategory: String,
            timestamp: Long
        ): Long {
            corrections.add(oldCategory to newCategory)
            return corrections.size.toLong()
        }

        override fun getAllRaw(): Flow<List<com.cashbuddy.domain.model.RawTrainingData>> = flowOf(emptyList())

        override fun getAllCorrections(): Flow<List<com.cashbuddy.domain.model.UserCorrection>> = flowOf(emptyList())

        override fun getStats(): Flow<com.cashbuddy.domain.model.TrainingStats> =
            flowOf(
                com.cashbuddy.domain.model
                    .TrainingStats(0L, corrections.size.toLong())
            )

        override suspend fun exportTrainingDataJsonl(): String = ""

        override suspend fun clearTrainingData() {
            corrections.clear()
        }
    }

    private class FakeRecurringRepo : RecurringPatternRepository {
        val stored = mutableListOf<RecurringPattern>()

        override fun getAll(): Flow<List<RecurringPattern>> = flowOf(stored.toList())

        override suspend fun getAllList(): List<RecurringPattern> = stored.toList()

        override suspend fun findByMerchant(merchant: String): List<RecurringPattern> = stored.filter { it.merchantNormalized.equals(merchant, ignoreCase = true) }

        override suspend fun findByMerchantAndAmount(
            merchant: String,
            amountPaise: Long
        ): RecurringPattern? = stored.find { it.merchantNormalized.equals(merchant, ignoreCase = true) && it.amountPaise == amountPaise }

        override suspend fun upsertAll(patterns: List<RecurringPattern>) {
            stored.clear()
            stored.addAll(patterns)
        }

        override suspend fun deleteById(id: Long) {
            stored.removeAll { it.id == id }
        }

        override suspend fun deleteAll() {
            stored.clear()
        }
    }

    private fun sampleTx(
        id: Long = 1L,
        amount: Double = 250.0,
        type: TransactionType = TransactionType.DEBIT,
        status: TransactionStatus = TransactionStatus.PENDING,
        merchant: String = "Swiggy",
        categoryId: Long = 15L,
        categoryName: String? = "Uncategorized",
        rawText: String = "Rs.250 debited to Swiggy",
        timestamp: Long = 1_700_000_000_000L,
        utr: String? = null
    ) = Transaction(
        id = id,
        accountId = 1L,
        categoryId = categoryId,
        categoryName = categoryName,
        amount = amount,
        type = type,
        status = status,
        rawText = rawText,
        sourceApp = "com.bank",
        merchant = merchant,
        confidence = 0.8f,
        timestamp = timestamp,
        createdAt = timestamp,
        updatedAt = timestamp,
        utr = utr
    )

    // --- DashboardUseCases ---

    @Test
    fun testDashboardUseCases(): Unit =
        runBlocking {
            val txRepo = FakeTxRepo(
                listOf(
                    sampleTx(id = 1L, amount = 100.0, type = TransactionType.DEBIT, status = TransactionStatus.PENDING, timestamp = 100L),
                    sampleTx(id = 2L, amount = 500.0, type = TransactionType.CREDIT, status = TransactionStatus.CONFIRMED, timestamp = 200L)
                )
            )
            val accRepo = FakeAccountRepo(
                listOf(
                    Account(1L, "Bank", AccountType.BANK, balance = 1500.0, createdAt = 0L, updatedAt = 0L),
                    Account(2L, "Cash", AccountType.CASH, balance = 500.0, createdAt = 0L, updatedAt = 0L)
                )
            )

            assertEquals(4200.0, CalculateBalanceUseCase(txRepo)().first())
            assertEquals(2000.0, CalculateBalanceUseCase(txRepo, accRepo)().first())
            assertEquals(1, GetRecentTransactionsUseCase(txRepo)(limit = 1).first().size)
            assertEquals(1, GetTransactionsByDateRangeWithLimitUseCase(txRepo)(150L, 250L, 10L).first().size)
            val summary = GetDateRangeSummaryUseCase(txRepo)(0L, 300L).first()
            assertEquals(100.0, summary.totalDebit)
            assertEquals(500.0, summary.totalCredit)
            assertEquals(1, GetUnreviewedCountUseCase(txRepo)().first())
        }

    // --- BatchCategorizeUseCase ---

    @Test
    fun testBatchCategorizeSanitizesRulesAndAutoConfirmsBelowThreshold(): Unit =
        runBlocking {
            val food = Category(1L, "Food & Dining", CategoryType.EXPENSE, "food", "#FF0000", isDefault = true)
            val txRepo = FakeTxRepo(
                listOf(
                    sampleTx(id = 1L, amount = 250.0, merchant = "Swiggy", status = TransactionStatus.PENDING, categoryName = "Uncategorized"),
                    sampleTx(id = 2L, amount = 15000.0, merchant = "Swiggy", status = TransactionStatus.PENDING, categoryName = "Uncategorized"),
                    sampleTx(id = 3L, amount = 100.0, merchant = "Unknown Merchant", status = TransactionStatus.CONFIRMED, categoryName = "Unknown")
                )
            )
            val ruleRepo = FakeMerchantRuleRepo(
                listOf(
                    MerchantRule(id = 10L, pattern = "UPI Merchant", categoryId = 1L, categoryName = "Food & Dining", priority = 100L, createdAt = 0L),
                    MerchantRule(id = 11L, pattern = "Swiggy", categoryId = 1L, categoryName = "Food & Dining", priority = 100L, createdAt = 0L)
                )
            )
            val result = BatchCategorizeUseCase(
                transactionRepository = txRepo,
                merchantRuleRepository = ruleRepo,
                categoryRepository = FakeCategoryRepo(listOf(food)),
                settingsRepository = FakeSettingsRepo(autoConfirm = 10000.0),
                categoryEngine = CategoryEngine()
            )()

            assertEquals(listOf(10L), ruleRepo.deletedIds)
            assertEquals(3, result.reEvaluatedCount)
            assertEquals(2, result.newlyCategorizedCount)
            assertEquals(1, result.autoConfirmedCount)
            assertEquals(TransactionStatus.CONFIRMED, txRepo.items.first { it.id == 1L }.status)
            assertEquals(TransactionStatus.PENDING, txRepo.items.first { it.id == 2L }.status)
        }

    // --- DetectAndStoreRecurrencesUseCase ---

    @Test
    fun testDetectAndStoreRecurrencesEmptyAndRecurring(): Unit =
        runBlocking {
            val emptyRepo = FakeRecurringRepo()
            val emptyResult = DetectAndStoreRecurrencesUseCase(FakeTxRepo(), emptyRepo)(now = 1_700_000_000_000L)
            assertTrue(emptyResult.isEmpty())
            assertTrue(emptyRepo.stored.isEmpty())

            val day = 86_400_000L
            val now = 1_700_000_000_000L
            val txRepo = FakeTxRepo(
                listOf(
                    sampleTx(id = 1L, amount = 199.0, merchant = "Netflix", status = TransactionStatus.CONFIRMED, timestamp = now - 60 * day),
                    sampleTx(id = 2L, amount = 199.0, merchant = "Netflix", status = TransactionStatus.CONFIRMED, timestamp = now - 30 * day),
                    sampleTx(id = 3L, amount = 199.0, merchant = "Netflix", status = TransactionStatus.CONFIRMED, timestamp = now - 1 * day)
                )
            )
            val recRepo = FakeRecurringRepo()
            val detected = DetectAndStoreRecurrencesUseCase(txRepo, recRepo)(now = now)
            assertTrue(detected.isNotEmpty())
            assertEquals(detected.size, recRepo.stored.size)
        }

    // --- ExportDataUseCase & ImportDataUseCase ---

    @Test
    fun testExportAndImportCsvRoundTrip(): Unit =
        runBlocking {
            val accRepo = FakeAccountRepo(listOf(Account(1L, "HDFC", AccountType.BANK, balance = 1000.0, createdAt = 0L, updatedAt = 0L)))
            val catRepo = FakeCategoryRepo(listOf(Category(15L, "Uncategorized", CategoryType.EXPENSE, "tag", "#888888", isDefault = true)))
            val txRepo = FakeTxRepo(
                listOf(
                    sampleTx(id = 1L, amount = 320.5, merchant = "Cafe \"A\", Delhi", status = TransactionStatus.CONFIRMED, timestamp = 1_700_000_000_000L)
                        .copy(notes = "Lunch \"team\"")
                )
            )

            val csv = ExportDataUseCase(txRepo, accRepo).exportCsv()
            assertTrue(csv.startsWith("ID,Amount,Type,Currency,Merchant"))
            assertTrue(csv.contains("\"Cafe \"\"A\"\", Delhi\""))

            val importRepo = FakeTxRepo()
            val importInput = buildString {
                append(csv)
                append("45.0,DEBIT,INR,Chai,Food\n")
                append("bad,row\n")
                append("not_a_number,DEBIT,INR,Shop,Misc\n")
            }
            val result = ImportDataUseCase(importRepo, accRepo, catRepo).importCsv(importInput)
            assertEquals(4, result.totalProcessed)
            assertEquals(2, result.successCount)
            assertEquals(2, result.failedCount)
            assertEquals("Cafe \"A\", Delhi", importRepo.items[0].merchant)
            assertEquals("Chai", importRepo.items[1].merchant)
        }

    // --- TransactionActionUseCases ---

    @Test
    fun testManualAddInsertsAndDeduplicatesByUtr(): Unit =
        runBlocking {
            val txRepo = FakeTxRepo()
            val accRepo = FakeAccountRepo()
            val ruleRepo = FakeMerchantRuleRepo()
            val tokenRepo = FakeLearnedTokenRepo()
            val useCase = ManualAddTransactionUseCase(txRepo, accRepo, ruleRepo, CategoryEngine(), tokenRepo)

            val firstId = useCase(sampleTx(id = 0L, merchant = "Swiggy", categoryId = 1L, categoryName = "Food", utr = "123456789012"))
            assertEquals(1, txRepo.items.size)
            assertEquals(TransactionStatus.CONFIRMED, txRepo.items.first().status)
            assertEquals("manual", txRepo.items.first().sourceApp)
            assertTrue(tokenRepo.records.any { it.first })
            assertTrue(ruleRepo.learned.any { it.first == "Swiggy" })

            val dedupId = useCase(sampleTx(id = 0L, merchant = "Swiggy Instamart", categoryId = 2L, categoryName = "Groceries", utr = "123456789012"))
            assertEquals(firstId, dedupId)
            assertEquals(1, txRepo.items.size)
            assertEquals("Swiggy Instamart", txRepo.items.first().merchant)
        }

    @Test
    fun testConfirmIsIdempotentAndReportsCalibratorTp(): Unit =
        runBlocking {
            val txRepo = FakeTxRepo(listOf(sampleTx(id = 7L, status = TransactionStatus.PENDING, categoryName = "Food")))
            val tokenRepo = FakeLearnedTokenRepo()
            val ruleRepo = FakeMerchantRuleRepo()
            val cal = FakeCalibrator()
            val debugRepo = FakeDebugLogRepo(
                mapOf(
                    "7" to DebugLogEntry(
                        id = "d7",
                        timestamp = 0L,
                        sourceType = "SMS",
                        packageName = null,
                        senderId = null,
                        rawTitle = "",
                        rawText = "",
                        rawTextHash = "",
                        detectedSource = "BANK",
                        evidenceJson = null,
                        pTransaction = 0.8,
                        contributionsJson = Contribution.listToJson(listOf(Contribution("ngrams", 1.2, 3.3))),
                        fieldConfidencesJson = null,
                        policyAction = null,
                        pipelineOutcome = null,
                        resultingTxId = "7",
                        mergeTargetId = null,
                        errorMessage = null
                    )
                )
            )
            val confirm = ConfirmTransactionUseCase(txRepo, ruleRepo, CategoryEngine(), tokenRepo, debugRepo, cal)

            confirm(7L)
            assertEquals(TransactionStatus.CONFIRMED, txRepo.items.first().status)
            assertEquals(1, tokenRepo.records.size)
            assertEquals(true, tokenRepo.records.first().first)
            assertEquals(listOf(Triple("ngrams", true, true)), cal.observations)

            // Second confirm must not double-record tokens
            confirm(7L)
            assertEquals(1, tokenRepo.records.size)
        }

    @Test
    fun testRejectDeletesBeforeRecordingNegativeTokensAndReportsFp(): Unit =
        runBlocking {
            val txRepo = FakeTxRepo(listOf(sampleTx(id = 9L, status = TransactionStatus.PENDING, rawText = "Flat 50% off voucher")))
            val tokenRepo = FakeLearnedTokenRepo(txRepo.ops)
            val cal = FakeCalibrator()
            val debugRepo = FakeDebugLogRepo(
                mapOf(
                    "9" to DebugLogEntry(
                        id = "d9",
                        timestamp = 0L,
                        sourceType = "NOTIFICATION",
                        packageName = null,
                        senderId = null,
                        rawTitle = "",
                        rawText = "",
                        rawTextHash = "",
                        detectedSource = "UNKNOWN",
                        evidenceJson = null,
                        pTransaction = 0.4,
                        contributionsJson = Contribution.listToJson(listOf(Contribution("ngrams", 0.5, 1.6))),
                        fieldConfidencesJson = null,
                        policyAction = null,
                        pipelineOutcome = null,
                        resultingTxId = "9",
                        mergeTargetId = null,
                        errorMessage = null
                    )
                )
            )

            RejectTransactionUseCase(txRepo, tokenRepo, debugRepo, cal)(9L)
            assertTrue(txRepo.items.isEmpty())
            assertEquals("delete:9", txRepo.ops[0])
            assertEquals("record:false", txRepo.ops[1])
            assertEquals(listOf(Triple("ngrams", false, true)), cal.observations)
        }

    @Test
    fun testModifyRecordsCorrectionAndLearnsValidMerchantOnly(): Unit =
        runBlocking {
            val original = sampleTx(id = 5L, status = TransactionStatus.PENDING, merchant = "BlueTokai", categoryName = "Uncategorized")
            val txRepo = FakeTxRepo(listOf(original))
            val trainRepo = FakeTrainingDataRepo()
            val ruleRepo = FakeMerchantRuleRepo()
            val tokenRepo = FakeLearnedTokenRepo()
            val modify = ModifyTransactionUseCase(txRepo, trainRepo, ruleRepo, CategoryEngine(), tokenRepo)

            modify(original.copy(categoryId = 2L, categoryName = "Food"), oldCategoryName = "Uncategorized", newCategoryName = "Food")
            assertEquals(1, trainRepo.corrections.size)
            assertEquals("Uncategorized" to "Food", trainRepo.corrections.first())
            assertEquals(1, ruleRepo.learned.size)
            assertEquals(1, tokenRepo.records.size)

            // Generic merchant must not seed a rule
            val genTx = sampleTx(id = 6L, status = TransactionStatus.CONFIRMED, merchant = "Unknown Merchant", categoryName = "Other")
            txRepo.items.add(genTx)
            modify(genTx.copy(categoryName = "Bills"), oldCategoryName = "Other", newCategoryName = "Bills")
            assertEquals(1, ruleRepo.learned.size)
            assertNotNull(txRepo.items.find { it.id == 6L })
        }
}
