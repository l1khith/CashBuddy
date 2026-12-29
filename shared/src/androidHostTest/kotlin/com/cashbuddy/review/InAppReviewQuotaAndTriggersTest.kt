// NO-NETWORK
package com.cashbuddy.review

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.cashbuddy.data.repository.SettingsRepositoryImpl
import com.cashbuddy.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InAppReviewQuotaAndTriggersTest {
    private lateinit var database: AppDatabase
    private lateinit var settingsRepo: SettingsRepositoryImpl

    @BeforeTest
    fun setup() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AppDatabase.Schema.create(driver)
        database = AppDatabase(driver)
        settingsRepo = SettingsRepositoryImpl(database, Dispatchers.Unconfined)
    }

    @Test
    fun quotaGuard_defaultsToFalse_andPersistsTrueOnceMarked() =
        runBlocking {
            assertFalse(settingsRepo.hasRequestedReview())
            settingsRepo.markReviewRequested()
            assertTrue(settingsRepo.hasRequestedReview())
        }

    @Test
    fun confirmedTxnCounter_incrementsAtomically_andRespectsDelta() =
        runBlocking {
            assertEquals(0, settingsRepo.incrementConfirmedTxnCount(0))
            assertEquals(1, settingsRepo.incrementConfirmedTxnCount(1))
            assertEquals(2, settingsRepo.incrementConfirmedTxnCount(1))
            assertEquals(5, settingsRepo.incrementConfirmedTxnCount(3))
            assertEquals(5, settingsRepo.incrementConfirmedTxnCount(0))
        }
}
