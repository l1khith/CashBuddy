package com.cashbuddy

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.domain.repository.CategoryRepository
import com.cashbuddy.domain.repository.TransactionRepository
import com.cashbuddy.domain.usecase.ExportDataUseCase
import com.cashbuddy.presentation.testing.TestTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * High-volume instrumented test that seeds 500 transactions directly into the real
 * encrypted SQLCipher database (fast, <1s) and verifies pagination, CSV export,
 * and tab rendering without UI-tapping 500 times.
 */
@RunWith(AndroidJUnit4::class)
class ScaleAndPaginationTest : KoinComponent {
    private val activityRule = ActivityScenarioRule<MainActivity>(
        Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
            .putExtra("skip_permission_prompts", true)
    )

    val composeTestRule = AndroidComposeTestRule(
        activityRule = activityRule,
        activityProvider = { rule ->
            var activity: MainActivity? = null
            rule.scenario.onActivity { activity = it }
            activity ?: error("MainActivity was not available")
        }
    )

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(DetectLeaksAfterTestSuccess())
        .around(composeTestRule)

    private lateinit var txRepo: TransactionRepository
    private lateinit var accountRepo: AccountRepository
    private lateinit var categoryRepo: CategoryRepository
    private val seededIds = mutableListOf<Long>()

    @Before
    fun seed500Transactions(): Unit =
        runBlocking {
            txRepo = get()
            accountRepo = get()
            categoryRepo = get()

            val now = System.currentTimeMillis()
            categoryRepo.seedDefaults(now)
            accountRepo.seedDefaults(now)

            val accountId = accountRepo
                .getAll()
                .first()
                .firstOrNull()
                ?.id
            val categories = categoryRepo.getAll().first()
            val merchants = listOf("Swiggy", "Zomato", "Uber", "Amazon", "BigBasket", "DMart", "Airtel", "Netflix")

            val batch = (1..TOTAL_SEEDED).map { i ->
                val ts = now - (i * 60_000L)
                Transaction(
                    id = 0L,
                    accountId = accountId,
                    categoryId = categories[i % categories.size].id,
                    amount = 10.0 + (i % 500),
                    type = if (i % 10 == 0) TransactionType.CREDIT else TransactionType.DEBIT,
                    currency = "INR",
                    merchant = "${merchants[i % merchants.size]} #$i",
                    sourceApp = "scale_test",
                    rawText = "Scale test transaction #$i",
                    confidence = 0.95f,
                    status = if (i % 20 == 0) TransactionStatus.PENDING else TransactionStatus.CONFIRMED,
                    timestamp = ts,
                    createdAt = ts,
                    updatedAt = ts
                )
            }
            seededIds.addAll(txRepo.insertAll(batch))
            assertEquals(TOTAL_SEEDED, seededIds.size)
        }

    @After
    fun cleanup(): Unit =
        runBlocking {
            for (id in seededIds) {
                txRepo.deleteById(id)
            }
            seededIds.clear()
        }

    @Test
    fun test_500Entries_PaginationHasNoDuplicatesOrGaps(): Unit =
        runBlocking {
            val seenIds = mutableSetOf<Long>()
            var cursorTs: Long? = null
            var cursorId: Long? = null
            val pageSize = 50L

            while (true) {
                val page = txRepo.getHistoryPage(
                    cursorTimestamp = cursorTs,
                    cursorId = cursorId,
                    limit = pageSize
                )
                if (page.isEmpty()) break
                for (tx in page) {
                    assertTrue("Duplicate id ${tx.id} returned by pagination", seenIds.add(tx.id))
                }
                val last = page.last()
                cursorTs = last.timestamp
                cursorId = last.id
                if (page.size < pageSize) break
            }

            val missing = seededIds.filter { it !in seenIds }
            assertTrue("Missing seeded IDs in pagination: ${missing.take(10)}", missing.isEmpty())
        }

    @Test
    fun test_500Entries_CsvExportContainsAllRows(): Unit =
        runBlocking {
            val csv = ExportDataUseCase(txRepo, accountRepo).exportCsv()
            val lines = csv.lineSequence().filter { it.isNotBlank() }.toList()
            // Header + at least 500 data rows
            assertTrue("Expected >= ${TOTAL_SEEDED + 1} CSV lines, got ${lines.size}", lines.size >= TOTAL_SEEDED + 1)
            assertTrue(csv.contains("Swiggy #1") || csv.contains("Zomato #1"))
            assertTrue(csv.contains("#$TOTAL_SEEDED"))
        }

    @Test
    fun test_500Entries_HistoryStatsHomeTabsRenderWithoutCrash() {
        composeTestRule.onNodeWithTag(TestTags.NAV_HISTORY).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasText("Transactions", substring = true)).assertIsDisplayed()

        composeTestRule.onNodeWithTag(TestTags.NAV_STATS).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasText("Analytics & Insights", substring = true)).assertIsDisplayed()

        composeTestRule.onNodeWithTag(TestTags.NAV_HOME).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasText("Recent Transactions", substring = true)).assertIsDisplayed()
    }

    companion object {
        private const val TOTAL_SEEDED = 500
    }
}
