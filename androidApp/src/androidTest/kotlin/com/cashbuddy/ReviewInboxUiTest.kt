package com.cashbuddy

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.domain.repository.CategoryRepository
import com.cashbuddy.domain.repository.TransactionRepository
import com.cashbuddy.presentation.testing.TestTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * End-to-end Review Inbox UI test: seeds two PENDING transactions, launches directly into
 * `review_inbox`, confirms one and rejects the other via [TestTags], and asserts DB state.
 */
@RunWith(AndroidJUnit4::class)
class ReviewInboxUiTest : KoinComponent {
    @get:Rule
    val detectLeaksRule = DetectLeaksAfterTestSuccess()

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private lateinit var txRepo: TransactionRepository
    private lateinit var accountRepo: AccountRepository
    private lateinit var categoryRepo: CategoryRepository
    private var confirmTxId: Long = 0L
    private var rejectTxId: Long = 0L

    @Before
    fun seedPendingTransactions(): Unit =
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
            val catId = categoryRepo
                .getAll()
                .first()
                .first()
                .id

            confirmTxId = txRepo.insert(
                Transaction(
                    id = 0L,
                    accountId = accountId,
                    categoryId = catId,
                    amount = 249.0,
                    type = TransactionType.DEBIT,
                    currency = "INR",
                    merchant = "ReviewConfirmShop",
                    sourceApp = "review_test",
                    rawText = "Paid Rs.249 to ReviewConfirmShop",
                    confidence = 0.72f,
                    status = TransactionStatus.PENDING,
                    timestamp = now,
                    createdAt = now,
                    updatedAt = now
                )
            )
            rejectTxId = txRepo.insert(
                Transaction(
                    id = 0L,
                    accountId = accountId,
                    categoryId = catId,
                    amount = 500.0,
                    type = TransactionType.CREDIT,
                    currency = "INR",
                    merchant = "ReviewRejectPromo",
                    sourceApp = "review_test",
                    rawText = "Win cashback up to Rs.500",
                    confidence = 0.42f,
                    status = TransactionStatus.PENDING,
                    timestamp = now - 1000L,
                    createdAt = now - 1000L,
                    updatedAt = now - 1000L
                )
            )
        }

    @After
    fun cleanup(): Unit =
        runBlocking {
            if (confirmTxId > 0L) txRepo.deleteById(confirmTxId)
            if (rejectTxId > 0L) txRepo.deleteById(rejectTxId)
        }

    @Test
    fun test_ReviewInbox_ConfirmAndReject_UpdateDatabase() {
        val intent = Intent(
            ApplicationProvider.getApplicationContext(),
            MainActivity::class.java
        ).putExtra("EXTRA_NAVIGATE_TO", "review_inbox")
            .putExtra("skip_permission_prompts", true)

        ActivityScenario.launch<MainActivity>(intent).use {
            composeTestRule.waitUntil(timeoutMillis = 5000) {
                composeTestRule
                    .onAllNodes(
                        androidx.compose.ui.test
                            .hasTestTag(TestTags.reviewCardConfirm(confirmTxId))
                    ).fetchSemanticsNodes()
                    .isNotEmpty()
            }

            // Confirm one pending transaction
            composeTestRule
                .onNodeWithTag(TestTags.reviewCardConfirm(confirmTxId))
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            // Reject the other pending transaction
            composeTestRule
                .onNodeWithTag(TestTags.reviewCardReject(rejectTxId))
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()

            runBlocking {
                val deadline = System.currentTimeMillis() + 5_000L
                var confirmed = txRepo.getById(confirmTxId).firstOrNull()
                var rejected = txRepo.getById(rejectTxId).firstOrNull()
                while (System.currentTimeMillis() < deadline &&
                    (confirmed?.status != TransactionStatus.CONFIRMED || rejected != null)
                ) {
                    kotlinx.coroutines.delay(100L)
                    confirmed = txRepo.getById(confirmTxId).firstOrNull()
                    rejected = txRepo.getById(rejectTxId).firstOrNull()
                }
                assertEquals(TransactionStatus.CONFIRMED, confirmed?.status)
                assertNull("Rejected transaction should be deleted", rejected)
            }
        }
    }
}
