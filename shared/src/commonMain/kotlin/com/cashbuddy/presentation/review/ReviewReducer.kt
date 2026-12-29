package com.cashbuddy.presentation.review

import com.cashbuddy.domain.model.Account
import com.cashbuddy.domain.model.Category
import com.cashbuddy.domain.model.Transaction

sealed interface ReviewResult {
    data class Loaded(
        val transactions: List<Transaction>,
        val categories: List<Category>,
        val accounts: List<Account> = emptyList()
    ) : ReviewResult

    data class TransactionConfirmed(
        val transactionId: Long
    ) : ReviewResult

    data class TransactionRejected(
        val transactionId: Long
    ) : ReviewResult

    data class TransactionRestored(
        val transactionId: Long
    ) : ReviewResult

    data class CategoryModified(
        val transactionId: Long,
        val newCategoryId: Long
    ) : ReviewResult

    data class TransactionUpdated(
        val transaction: Transaction
    ) : ReviewResult

    data class ConfidenceFilterChanged(
        val minConfidence: Float
    ) : ReviewResult

    data object AllHighConfidenceConfirmed : ReviewResult

    data class Error(
        val message: String
    ) : ReviewResult
}

class ReviewReducer {
    fun reduce(
        currentState: ReviewState,
        result: ReviewResult
    ): ReviewState {
        return when (result) {
            is ReviewResult.Loaded -> {
                val reviewed = currentState.sessionConfirmedCount + currentState.sessionDiscardedCount
                val total = maxOf(currentState.sessionTotalInitial, result.transactions.size + reviewed)
                currentState.copy(
                    transactions = result.transactions,
                    allCategories = result.categories,
                    accounts = result.accounts,
                    isLoading = false,
                    sessionTotalInitial = total,
                    error = null
                )
            }
            is ReviewResult.TransactionConfirmed -> {
                val confirmedTx = currentState.transactions.find { it.id == result.transactionId }
                currentState.copy(
                    transactions = currentState.transactions.filterNot { it.id == result.transactionId },
                    sessionConfirmedCount = currentState.sessionConfirmedCount + 1,
                    sessionConfirmedAmount = currentState.sessionConfirmedAmount + (confirmedTx?.amount ?: 0.0)
                )
            }
            is ReviewResult.TransactionRejected -> currentState.copy(
                transactions = currentState.transactions.filterNot { it.id == result.transactionId },
                sessionDiscardedCount = currentState.sessionDiscardedCount + 1
            )
            is ReviewResult.TransactionRestored -> currentState.copy(
                sessionDiscardedCount = (currentState.sessionDiscardedCount - 1).coerceAtLeast(0)
            )
            is ReviewResult.CategoryModified -> currentState.copy(
                transactions = currentState.transactions.map { tx ->
                    if (tx.id == result.transactionId) tx.copy(categoryId = result.newCategoryId) else tx
                }
            )
            is ReviewResult.TransactionUpdated -> currentState.copy(
                transactions = currentState.transactions.map { tx ->
                    if (tx.id == result.transaction.id) result.transaction else tx
                }
            )
            is ReviewResult.ConfidenceFilterChanged -> currentState.copy(
                selectedConfidenceFilter = result.minConfidence
            )
            is ReviewResult.AllHighConfidenceConfirmed -> {
                val confirmedTxs = currentState.transactions.filter { it.confidence >= 0.85f }
                currentState.copy(
                    transactions = currentState.transactions.filterNot { it.confidence >= 0.85f },
                    sessionConfirmedCount = currentState.sessionConfirmedCount + confirmedTxs.size,
                    sessionConfirmedAmount = currentState.sessionConfirmedAmount + confirmedTxs.sumOf { it.amount }
                )
            }
            is ReviewResult.Error -> currentState.copy(
                isLoading = false,
                error = result.message
            )
        }
    }
}
