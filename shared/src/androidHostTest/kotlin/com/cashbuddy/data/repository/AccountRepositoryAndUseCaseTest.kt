// NO-NETWORK
package com.cashbuddy.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.cashbuddy.core.prob.AccountRegistry
import com.cashbuddy.db.AppDatabase
import com.cashbuddy.domain.model.AccountType
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.domain.usecase.CalculateBalanceUseCase
import com.cashbuddy.domain.usecase.MergeAccountsUseCase
import com.cashbuddy.domain.usecase.SaveAccountUseCase
import com.cashbuddy.domain.usecase.SetPrimaryAccountUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountRepositoryAndUseCaseTest {
    private lateinit var database: AppDatabase
    private lateinit var accountRepo: AccountRepositoryImpl
    private lateinit var txRepo: TransactionRepositoryImpl
    private lateinit var saveAccountUseCase: SaveAccountUseCase
    private lateinit var setPrimaryAccountUseCase: SetPrimaryAccountUseCase
    private lateinit var mergeAccountsUseCase: MergeAccountsUseCase

    @BeforeTest
    fun setup() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        database = AppDatabase(driver)
        database.categoriesQueries.insert("Food", "EXPENSE", "restaurant", "#FF0000", true, 1L, null, 1000L)
        database.categoriesQueries.insert("Salary", "INCOME", "salary", "#00FF00", true, 2L, null, 1000L)
        accountRepo = AccountRepositoryImpl(database)
        txRepo = TransactionRepositoryImpl(database)
        saveAccountUseCase = SaveAccountUseCase(accountRepo)
        setPrimaryAccountUseCase = SetPrimaryAccountUseCase(accountRepo)
        mergeAccountsUseCase = MergeAccountsUseCase(accountRepo)
    }

    @Test
    fun saveAccount_setsOpeningBalanceRelativeToExistingTransactions() =
        runBlocking {
            val accId = saveAccountUseCase(
                name = "Bank 1",
                type = AccountType.BANK,
                last4 = "4321",
                bankName = "Bank 1",
                targetCurrentBalance = 0.0,
                isPrimary = true,
                includeInTotal = true
            )

            // Spend ₹3,000 -> live balance drops to -3,000
            txRepo.insert(
                Transaction(
                    amount = 3000.0,
                    type = TransactionType.DEBIT,
                    merchant = "Groceries",
                    categoryId = 1L,
                    accountId = accId,
                    sourceApp = "manual",
                    rawText = "Paid 3000",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = 10_000L
                )
            )
            assertEquals(-3000.0, accountRepo.getById(accId).first()!!.balance, 0.01)

            // User reconciles current balance to ₹50,000 -> openingBalance must become ₹53,000
            saveAccountUseCase(
                existingId = accId,
                name = "Bank 1",
                type = AccountType.BANK,
                last4 = "4321",
                bankName = "Bank 1",
                targetCurrentBalance = 50_000.0,
                isPrimary = true,
                includeInTotal = true
            )

            val updated = accountRepo.getById(accId).first()!!
            assertEquals(50_000.0, updated.balance, 0.01)
            assertEquals(53_000.0, updated.openingBalance, 0.01)

            // Another ₹500 debit -> balance ₹49,500; full recalculate agrees
            txRepo.insert(
                Transaction(
                    amount = 500.0,
                    type = TransactionType.DEBIT,
                    merchant = "Coffee",
                    categoryId = 1L,
                    accountId = accId,
                    sourceApp = "manual",
                    rawText = "Paid 500",
                    confidence = 1.0f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = 11_000L
                )
            )
            assertEquals(49_500.0, accountRepo.getById(accId).first()!!.balance, 0.01)

            accountRepo.recalculateAllBalances()
            assertEquals(49_500.0, accountRepo.getById(accId).first()!!.balance, 0.01)
        }

    @Test
    fun calculateBalance_sumsOnlyIncludedAccountsAndExcludesCreditCardsByDefault() =
        runBlocking {
            saveAccountUseCase(
                name = "Bank 1",
                type = AccountType.BANK,
                last4 = "1111",
                bankName = "Bank 1",
                targetCurrentBalance = 40_000.0,
                isPrimary = true,
                includeInTotal = true
            )
            saveAccountUseCase(
                name = "Cash",
                type = AccountType.CASH,
                last4 = null,
                bankName = "Cash",
                targetCurrentBalance = 5_000.0,
                isPrimary = false,
                includeInTotal = true
            )
            saveAccountUseCase(
                name = "Credit Card",
                type = AccountType.CREDIT_CARD,
                last4 = "9999",
                bankName = "Credit Card",
                targetCurrentBalance = -12_000.0,
                isPrimary = false,
                includeInTotal = false
            )

            val calc = CalculateBalanceUseCase(txRepo, accountRepo)
            assertEquals(45_000.0, calc().first(), 0.01)
        }

    @Test
    fun accountRegistry_preservesCustomUserNameOnLast4Match() =
        runBlocking {
            val customId = saveAccountUseCase(
                name = "Salary Bank 1",
                type = AccountType.BANK,
                last4 = "4321",
                bankName = "Salary Bank 1",
                targetCurrentBalance = 20_000.0,
                isPrimary = true,
                includeInTotal = true
            )

            val registry = AccountRegistry(accountRepo)
            val matchedId = registry.findOrCreate("4321", "Bank")
            assertEquals(customId, matchedId)

            val stored = accountRepo.getById(customId).first()!!
            assertEquals("Salary Bank 1", stored.name)
        }

    @Test
    fun accountRegistry_routesUnmatchedLast4AndUnlinkedToPrimaryWithoutAutoCreating() =
        runBlocking {
            val primaryId = saveAccountUseCase(
                name = "Bank 1",
                type = AccountType.BANK,
                last4 = "4321",
                bankName = "Bank 1",
                targetCurrentBalance = 10_000.0,
                isPrimary = true,
                includeInTotal = true
            )

            val registry = AccountRegistry(accountRepo)
            val unmatchedId = registry.findOrCreate("9999", "Bank")
            assertEquals(primaryId, unmatchedId)

            val unlinkedId = registry.findOrCreateUnlinked(routeToPrimary = false)
            assertEquals(primaryId, unlinkedId)

            // Only the user's single Primary Account exists — zero auto-created accounts
            assertEquals(1, accountRepo.getAll().first().size)
        }

    @Test
    fun mergeAccounts_movesTransactionsDeletesSourceAndRecalculatesBalance() =
        runBlocking {
            val bank1Id = saveAccountUseCase(
                name = "Bank 1",
                type = AccountType.BANK,
                last4 = null,
                bankName = "Bank 1",
                targetCurrentBalance = 25_000.0,
                isPrimary = true,
                includeInTotal = true
            )
            val autoDetectedId = saveAccountUseCase(
                name = "Account ••7788",
                type = AccountType.BANK,
                last4 = "7788",
                bankName = "Bank",
                targetCurrentBalance = 0.0,
                isPrimary = false,
                includeInTotal = true
            )

            val txId = txRepo.insert(
                Transaction(
                    amount = 1_500.0,
                    type = TransactionType.DEBIT,
                    merchant = "Store",
                    categoryId = 1L,
                    accountId = autoDetectedId,
                    sourceApp = "sms",
                    rawText = "Debited 1500 from XX7788",
                    confidence = 0.95f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = 20_000L
                )
            )

            mergeAccountsUseCase(sourceId = autoDetectedId, targetId = bank1Id)

            assertNull(accountRepo.getById(autoDetectedId).first())
            val movedTx = txRepo.getById(txId).first()!!
            assertEquals(bank1Id, movedTx.accountId)

            val mergedBank1 = accountRepo.getById(bank1Id).first()!!
            assertEquals("XX7788", mergedBank1.number)
            assertEquals(23_500.0, mergedBank1.balance, 0.01)
        }

    @Test
    fun setPrimaryAccount_atomicallySwitchesPrimaryFlag() =
        runBlocking {
            val id1 = saveAccountUseCase(
                name = "Bank 1",
                type = AccountType.BANK,
                last4 = "1111",
                bankName = "Bank 1",
                targetCurrentBalance = 1_000.0,
                isPrimary = true,
                includeInTotal = true
            )
            val id2 = saveAccountUseCase(
                name = "Bank 2",
                type = AccountType.BANK,
                last4 = "2222",
                bankName = "Bank 2",
                targetCurrentBalance = 2_000.0,
                isPrimary = false,
                includeInTotal = true
            )

            setPrimaryAccountUseCase(id2)
            assertFalse(accountRepo.getById(id1).first()!!.isPrimary)
            assertTrue(accountRepo.getById(id2).first()!!.isPrimary)
        }

    @Test
    fun historyPageAndCashflowSummary_filterByAccountId() =
        runBlocking {
            val id1 = saveAccountUseCase(
                name = "Bank 1",
                type = AccountType.BANK,
                last4 = "1111",
                bankName = "Bank 1",
                targetCurrentBalance = 10_000.0,
                isPrimary = true,
                includeInTotal = true
            )
            val id2 = saveAccountUseCase(
                name = "Bank 2",
                type = AccountType.BANK,
                last4 = "2222",
                bankName = "Bank 2",
                targetCurrentBalance = 20_000.0,
                isPrimary = false,
                includeInTotal = true
            )

            txRepo.insert(
                Transaction(
                    amount = 400.0,
                    type = TransactionType.DEBIT,
                    merchant = "Cafe 1",
                    categoryId = 1L,
                    accountId = id1,
                    sourceApp = "manual",
                    rawText = "400",
                    confidence = 1f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = 5_000L
                )
            )
            txRepo.insert(
                Transaction(
                    amount = 900.0,
                    type = TransactionType.DEBIT,
                    merchant = "Cafe 2",
                    categoryId = 1L,
                    accountId = id2,
                    sourceApp = "manual",
                    rawText = "900",
                    confidence = 1f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = 6_000L
                )
            )

            val page1 = txRepo.getHistoryPage(accountId = id1)
            assertEquals(1, page1.size)
            assertEquals("Cafe 1", page1.first().merchant)

            val cashflows = txRepo.getAccountCashflowSummary(0L, 10_000L)
            val cf1 = cashflows.firstOrNull { it.accountId == id1 }
            val cf2 = cashflows.firstOrNull { it.accountId == id2 }
            assertNotNull(cf1)
            assertNotNull(cf2)
            assertEquals(400.0, cf1.periodDebit, 0.01)
            assertEquals(900.0, cf2.periodDebit, 0.01)
        }

    @Test
    fun schemaMigrationV4ToV5_upgradesExistingAccountsSafely() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        driver.execute(
            null,
            """
            CREATE TABLE accounts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                type TEXT NOT NULL CHECK(type IN ('BANK', 'WALLET', 'CASH', 'CREDIT_CARD', 'INVESTMENT')),
                number TEXT,
                bank TEXT,
                balance REAL NOT NULL DEFAULT 0.0,
                currency TEXT NOT NULL DEFAULT 'INR',
                is_active INTEGER NOT NULL DEFAULT 1,
                sort_order INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            );
            """.trimIndent(),
            0
        )
        driver.execute(null, "INSERT INTO accounts (name, type, number, bank, balance, sort_order, created_at, updated_at) VALUES ('Primary Account', 'BANK', NULL, 'Primary Bank', 1000.0, 0, 1, 1);", 0)
        driver.execute(null, "INSERT INTO accounts (name, type, number, bank, balance, sort_order, created_at, updated_at) VALUES ('My Card', 'CREDIT_CARD', 'XX9999', 'Bank', -500.0, 1, 2, 2);", 0)

        // Execute 5.sqm statements
        val statements = listOf(
            "ALTER TABLE accounts ADD COLUMN opening_balance REAL NOT NULL DEFAULT 0.0;",
            "ALTER TABLE accounts ADD COLUMN is_primary INTEGER NOT NULL DEFAULT 0;",
            "ALTER TABLE accounts ADD COLUMN include_in_total INTEGER NOT NULL DEFAULT 1;",
            "ALTER TABLE accounts ADD COLUMN color_hex TEXT;",
            """
            UPDATE accounts SET is_primary = 1
            WHERE id = (SELECT id FROM accounts WHERE is_active = 1 AND LOWER(name) != 'unlinked' ORDER BY sort_order ASC, id ASC LIMIT 1);
            """.trimIndent(),
            "UPDATE accounts SET include_in_total = 0 WHERE type = 'CREDIT_CARD';"
        )
        statements.forEach { driver.execute(null, it, 0) }

        val rows = driver
            .executeQuery(null, "SELECT name, is_primary, include_in_total FROM accounts ORDER BY id ASC;", { cursor ->
                val list = mutableListOf<Triple<String, Long?, Long?>>()
                while (cursor.next().value) {
                    list.add(Triple(cursor.getString(0)!!, cursor.getLong(1), cursor.getLong(2)))
                }
                app.cash.sqldelight.db.QueryResult
                    .Value(list)
            }, 0)
            .value

        assertEquals(2, rows.size)
        assertEquals(1L, rows[0].second) // Primary Account -> is_primary = 1
        assertEquals(1L, rows[0].third) // BANK -> include_in_total = 1
        assertEquals(0L, rows[1].second) // CREDIT_CARD -> is_primary = 0
        assertEquals(0L, rows[1].third) // CREDIT_CARD -> include_in_total = 0
    }

    @Test
    fun messagePipeline_routesAlertWithoutLast4ToReviewInboxByDefault() =
        runBlocking {
            val settingsRepo = SettingsRepositoryImpl(database)
            val catRepo = CategoryRepositoryImpl(database)
            val rawRepo = RawMessageRepositoryImpl(database)
            val pipeline = com.cashbuddy.core.prob.MessagePipeline(
                sourceDetector = com.cashbuddy.core.prob
                    .SourceDetector(),
                evidenceExtractor = com.cashbuddy.core.prob
                    .EvidenceExtractor(),
                classifier = com.cashbuddy.core.prob
                    .ProbabilisticClassifier(calibrator = com.cashbuddy.core.prob.NoOpCalibrator),
                policy = com.cashbuddy.core.prob
                    .PolicyEngine(),
                dedup = com.cashbuddy.core.prob.DedupEngine,
                accountRegistry = AccountRegistry(accountRepo),
                categoryEngine = com.cashbuddy.core.CategoryEngine(),
                transactionRepo = txRepo,
                rawMessageRepo = rawRepo,
                categoryRepo = catRepo,
                settingsRepo = settingsRepo
            )

            val primaryId = saveAccountUseCase(
                name = "Bank 1",
                type = AccountType.BANK,
                last4 = "4321",
                bankName = "Bank 1",
                targetCurrentBalance = 10_000.0,
                isPrimary = true,
                includeInTotal = true
            )

            // Alert without last-4 routes directly to Primary Account without auto-creating accounts or holding
            val raw1 = com.cashbuddy.core.prob.RawMessage(
                id = "raw-unlinked-1",
                sourceType = com.cashbuddy.core.prob.SourceType.NOTIFICATION,
                packageName = "com.google.android.apps.nbu.paisa.user",
                senderId = null,
                title = "Paid ₹250",
                text = "Paid ₹250 to Chai Point",
                timestamp = 1_727_000_000_000L
            )
            pipeline.ingest(raw1)
            val inserted1 = txRepo.getAll().first().first { it.rawText.contains("Chai Point") }
            assertEquals(primaryId, inserted1.accountId)
            assertEquals(1, accountRepo.getAll().first().size)

            // With routeUnlinkedToPrimary = true -> routes directly to Primary Account without forcing extra account creation
            settingsRepo.setRouteUnlinkedToPrimary(true)
            val raw2 = com.cashbuddy.core.prob.RawMessage(
                id = "raw-primary-2",
                sourceType = com.cashbuddy.core.prob.SourceType.NOTIFICATION,
                packageName = "com.google.android.apps.nbu.paisa.user",
                senderId = null,
                title = "Paid ₹180",
                text = "Paid ₹180 to Tea Stall",
                timestamp = 1_727_000_060_000L
            )
            pipeline.ingest(raw2)
            val inserted2 = txRepo.getAll().first().first { it.rawText.contains("Tea Stall") }
            assertEquals(primaryId, inserted2.accountId)
            assertEquals(1, accountRepo.getAll().first().size)
        }

    @Test
    fun destroyAccount_movesOrDeletesTransactionsCleanly() =
        runBlocking {
            val primaryId = saveAccountUseCase(
                name = "Bank 1",
                type = AccountType.BANK,
                last4 = "4321",
                bankName = "Bank 1",
                targetCurrentBalance = 10_000.0,
                isPrimary = true,
                includeInTotal = true
            )
            val junkId1 = saveAccountUseCase(
                name = "Account ••250",
                type = AccountType.BANK,
                last4 = null,
                bankName = "Bank",
                targetCurrentBalance = 0.0,
                isPrimary = false,
                includeInTotal = true
            )
            val junkId2 = saveAccountUseCase(
                name = "Account ••0383",
                type = AccountType.BANK,
                last4 = "0383",
                bankName = "Bank",
                targetCurrentBalance = 0.0,
                isPrimary = false,
                includeInTotal = true
            )

            val keptTxId = txRepo.insert(
                Transaction(
                    amount = 500.0,
                    type = TransactionType.DEBIT,
                    merchant = "Kept Tx",
                    categoryId = 1L,
                    accountId = junkId1,
                    sourceApp = "sms",
                    rawText = "500",
                    confidence = 0.9f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = 1_000L
                )
            )
            val deletedTxId = txRepo.insert(
                Transaction(
                    amount = 999.0,
                    type = TransactionType.DEBIT,
                    merchant = "False Tx",
                    categoryId = 1L,
                    accountId = junkId2,
                    sourceApp = "sms",
                    rawText = "999",
                    confidence = 0.9f,
                    status = TransactionStatus.CONFIRMED,
                    timestamp = 2_000L
                )
            )

            // 1. Destroy junkId1 while moving transactions to primaryId
            accountRepo.destroyAccount(junkId1, fallbackPrimaryId = primaryId, deleteTransactions = false)
            assertNull(accountRepo.getById(junkId1).first())
            assertEquals(primaryId, txRepo.getById(keptTxId).first()!!.accountId)
            assertEquals(9_500.0, accountRepo.getById(primaryId).first()!!.balance, 0.01)

            // 2. Destroy junkId2 along with its false transactions
            accountRepo.destroyAccount(junkId2, fallbackPrimaryId = null, deleteTransactions = true)
            assertNull(accountRepo.getById(junkId2).first())
            assertNull(txRepo.getById(deletedTxId).first())
        }
}
