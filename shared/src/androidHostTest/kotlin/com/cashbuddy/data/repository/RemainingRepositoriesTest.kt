// NO-NETWORK
package com.cashbuddy.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.cashbuddy.core.CategoryEngine
import com.cashbuddy.core.prob.RawMessage
import com.cashbuddy.core.prob.SourceType
import com.cashbuddy.db.AppDatabase
import com.cashbuddy.domain.model.DebugLogEntry
import com.cashbuddy.domain.model.RecurringPattern
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RemainingRepositoriesTest {
    private lateinit var db: AppDatabase

    @BeforeTest
    fun setup() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        db = AppDatabase(driver)
        runBlocking {
            CategoryRepositoryImpl(db = db, categoryEngine = CategoryEngine()).seedDefaults(1000L)
        }
    }

    @Test
    fun testRawMessageRepositoryCrud() =
        runBlocking {
            val repo = RawMessageRepositoryImpl(db)
            val raw = RawMessage(
                id = "raw_1",
                sourceType = SourceType.SMS,
                packageName = "com.google.android.apps.messaging",
                senderId = "AD-HDFCBK",
                title = "HDFC",
                text = "Rs.500 debited from A/c XX1234",
                timestamp = 1000L
            )
            repo.insert(raw)
            val fetched = repo.getById("raw_1")
            assertNotNull(fetched)
            assertEquals(raw.text, fetched.text)
            assertEquals(1, repo.getRecent(10).size)

            repo.updateResultingTx("raw_1", "42")
            val row = db.raw_messagesQueries.getById("raw_1").executeAsOne()
            assertEquals("42", row.resulting_tx_id)
        }

    @Test
    fun testTransactionIngestStoreAtomicInsertAndLink() =
        runBlocking {
            val rawRepo = RawMessageRepositoryImpl(db)
            val store = TransactionIngestStore(db)
            val raw = RawMessage("raw_atomic", SourceType.NOTIFICATION, "com.bank", null, "Bank", "Paid Rs.250", 2000L)
            rawRepo.insert(raw)

            val txId = store.insertAndLink(
                rawMessageId = raw.id,
                transaction = Transaction(
                    amount = 250.0,
                    type = TransactionType.DEBIT,
                    merchant = "Swiggy",
                    categoryId = 1L,
                    sourceApp = "com.bank",
                    rawText = raw.text,
                    confidence = 0.95f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = 2000L
                )
            )
            assertTrue(txId > 0L)
            val rawRow = db.raw_messagesQueries.getById(raw.id).executeAsOne()
            assertEquals(txId.toString(), rawRow.resulting_tx_id)
        }

    @Test
    fun testLearnedTokenRepositoryThresholdsAndDedup() =
        runBlocking {
            val repo = LearnedTokenRepositoryImpl(db)
            val tokens = setOf("swiggy", "debited")

            // Same rawId recorded twice should not double-count
            repeat(5) { i ->
                repo.record(isTransaction = true, tokens = tokens, rawId = "r_$i")
            }
            repo.record(isTransaction = true, tokens = tokens, rawId = "r_0")

            val stats = repo.getTokenStats(tokens)
            assertTrue(stats.containsKey("swiggy"))
            assertEquals(5, stats.getValue("swiggy").transactionCount)
            assertTrue(repo.getAllSignificant().containsKey("swiggy"))

            repo.clear()
            assertTrue(repo.getAllSignificant().isEmpty())
        }

    @Test
    fun testDebugLogRepositoryRingBufferAndLifecycle() =
        runBlocking {
            val repo = DebugLogRepositoryImpl(db, maxRows = 3L)
            repeat(5) { i ->
                repo.insert(
                    DebugLogEntry(
                        id = "dbg_$i",
                        timestamp = 1000L + i,
                        sourceType = "NOTIFICATION",
                        packageName = "com.test",
                        senderId = null,
                        rawTitle = "T$i",
                        rawText = "Body $i",
                        rawTextHash = "h$i",
                        detectedSource = null,
                        evidenceJson = null,
                        pTransaction = null,
                        contributionsJson = null,
                        fieldConfidencesJson = null,
                        policyAction = null,
                        pipelineOutcome = null,
                        resultingTxId = null,
                        mergeTargetId = null,
                        errorMessage = null
                    )
                )
            }
            assertEquals(3L, repo.count())

            repo.updateClassification("dbg_4", "BANK", "{}", 0.91, "[]", "{}")
            repo.updatePolicy("dbg_4", "AUTO_LOG")
            repo.updateOutcome("dbg_4", "AUTO_LOG", "LOGGED", "tx_99", null, null, "Full body 4")

            val found = repo.getByResultingTxId("tx_99")
            assertNotNull(found)
            assertEquals("LOGGED", found.pipelineOutcome)
            assertEquals("Full body 4", found.rawText)

            repo.clearAll()
            assertEquals(0L, repo.count())
        }

    @Test
    fun testRecurringPatternRepositoryUpsertAndLookup() =
        runBlocking {
            val repo = RecurringPatternRepositoryImpl(db)
            val pattern = RecurringPattern(
                id = 0L,
                merchantNormalized = "Netflix",
                amountPaise = 19900L,
                occurrenceCount = 3,
                medianIntervalHours = 720.0,
                cv = 0.01,
                periodHours = 720,
                autocorrelationPeak = 0.95,
                firstSeen = 1000L,
                lastSeen = 5000L,
                lastUpdated = 6000L
            )
            repo.upsertAll(listOf(pattern))
            val found = repo.findByMerchant("netflix")
            assertEquals(1, found.size)
            assertEquals(19900L, found.first().amountPaise)

            repo.deleteById(found.first().id)
            assertTrue(repo.getAll().first().isEmpty())
        }

    @Test
    fun testMerchantRuleRepositoryLearnMatchAndDelete() =
        runBlocking {
            val repo = MerchantRuleRepositoryImpl(db)
            assertEquals(0L, repo.getCount())
            assertNull(repo.findMatch("   "))

            repo.learnRule("Swiggy", categoryId = 1L, priority = 100L)
            assertEquals(1L, repo.getCount())

            val matched = repo.findMatch("Swiggy Instamart")
            assertNotNull(matched)
            assertEquals(1L, matched.categoryId)

            // Update existing rule
            repo.learnRule("Swiggy", categoryId = 2L, priority = 150L)
            assertEquals(1L, repo.getCount())
            val updated = repo.findMatch("Swiggy")
            assertNotNull(updated)
            assertEquals(2L, updated.categoryId)

            repo.deleteById(updated.id)
            assertEquals(0L, repo.getCount())
        }

    @Test
    fun testSignalObservationRepositoryQuadrants() =
        runBlocking {
            val repo = SignalObservationRepositoryImpl(db)
            repo.updateObservation("ngrams", wasCorrect = true, wasPositive = true)
            repo.updateObservation("ngrams", wasCorrect = false, wasPositive = true)
            repo.updateObservation("ngrams", wasCorrect = true, wasPositive = false)
            repo.updateObservation("ngrams", wasCorrect = false, wasPositive = false)

            val obs = repo.get("ngrams")
            assertNotNull(obs)
            assertEquals(1L, obs.truePositives)
            assertEquals(1L, obs.falsePositives)
            assertEquals(1L, obs.trueNegatives)
            assertEquals(1L, obs.falseNegatives)
            assertEquals(1, repo.getAll().size)
        }

    @Test
    fun testDataResetStoreClearsTablesAndZeroesBalances() =
        runBlocking {
            db.accountsQueries.insert(
                name = "HDFC",
                type = "BANK",
                number = "1234",
                bank = "HDFC Bank",
                balance = 5000.0,
                opening_balance = 5000.0,
                currency = "INR",
                is_active = true,
                is_primary = true,
                include_in_total = true,
                color_hex = null,
                sort_order = 0L,
                created_at = 1000L,
                updated_at = 1000L
            )
            TransactionRepositoryImpl(db).insert(
                Transaction(
                    amount = 100.0,
                    type = TransactionType.DEBIT,
                    merchant = "Chai",
                    categoryId = 1L,
                    sourceApp = "sms",
                    rawText = "Rs 100",
                    confidence = 0.9f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = 1000L
                )
            )
            LearnedTokenRepositoryImpl(db).record(true, setOf("chai"), "r1")
            TrainingDataRepositoryImpl(db).recordCorrection("Chai", "sms", "Rs 100", "Other", "Food", 1000L)

            val resetCount = SqlDelightDataResetStore(db).clearAllData()
            assertEquals(1, resetCount)
            assertEquals(0L, TransactionRepositoryImpl(db).getCount().first())
            assertEquals(0L, TrainingDataRepositoryImpl(db).getCorrectionCount())
            assertTrue(LearnedTokenRepositoryImpl(db).getAllSignificant().isEmpty())
            val acc = db.accountsQueries
                .getAll()
                .executeAsList()
                .first()
            assertEquals(0.0, acc.balance)
        }

    @Test
    fun testSettingsAndTrainingDataRepositories() =
        runBlocking {
            val settings = SettingsRepositoryImpl(db)
            assertEquals("INR", settings.getSettings().first().preferredCurrency)
            settings.setPreferredCurrency("USD")
            assertEquals("USD", settings.getSettings().first().preferredCurrency)
            settings.setAutoConfirmThreshold(5000.0)
            assertEquals(5000.0, settings.getAutoConfirmThreshold().first())
            settings.setDebugLogEnabled(true)
            assertEquals(true, settings.getDebugLogEnabled().first())

            val training = TrainingDataRepositoryImpl(db)
            training.recordCorrection("Zomato", "com.zomato", "Paid 250", "Unknown", "Food", 2000L)
            assertEquals(1L, training.getCorrectionCount())
            assertTrue(training.exportTrainingDataJsonl().contains("Zomato"))
            training.clearTrainingData()
            assertEquals(0L, training.getCorrectionCount())
        }
}
