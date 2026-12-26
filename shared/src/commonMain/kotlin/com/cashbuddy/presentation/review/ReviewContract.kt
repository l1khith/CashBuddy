package com.cashbuddy.presentation.review

import androidx.compose.runtime.Immutable
import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.Category
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionType

sealed interface ReviewIntent {
    data object LoadPending : ReviewIntent

    data class ConfirmTransaction(
        val transactionId: Long
    ) : ReviewIntent

    data class RejectTransaction(
        val transactionId: Long
    ) : ReviewIntent

    data class UndoDiscard(
        val transactionId: Long
    ) : ReviewIntent

    data class ModifyCategory(
        val transactionId: Long,
        val newCategoryId: Long
    ) : ReviewIntent

    data class FilterByConfidence(
        val minConfidence: Float
    ) : ReviewIntent

    data object ConfirmAllHighConfidence : ReviewIntent

    data class UpdatePendingTransaction(
        val transactionId: Long,
        val amount: Double,
        val type: TransactionType,
        val merchant: String,
        val categoryId: Long,
        val accountId: Long? = null
    ) : ReviewIntent

    data class UpdateAndConfirmTransaction(
        val transactionId: Long,
        val amount: Double,
        val type: TransactionType,
        val merchant: String,
        val categoryId: Long,
        val accountId: Long? = null
    ) : ReviewIntent
}

@Immutable
data class ReviewState(
    val transactions: List<Transaction> = emptyList(),
    val allCategories: List<Category> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val isLoading: Boolean = true,
    val selectedConfidenceFilter: Float = 0.0f,
    val sessionConfirmedCount: Int = 0,
    val sessionConfirmedAmount: Double = 0.0,
    val sessionDiscardedCount: Int = 0,
    val sessionTotalInitial: Int = 0,
    val error: String? = null
) {
    val highConfidenceCount: Int
        get() = transactions.count { it.confidence >= 0.85f }
    val sessionReviewedCount: Int
        get() = sessionConfirmedCount + sessionDiscardedCount
}

sealed interface ReviewEffect {
    data class ShowSnackbar(
        val message: String
    ) : ReviewEffect

    data class ShowUndoDiscardSnackbar(
        val transactionId: Long,
        val merchant: String
    ) : ReviewEffect
}
