package com.cashbuddy.domain.usecase

import com.cashbuddy.domain.model.DateRangeSummary
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CalculateBalanceUseCase(
    private val repository: TransactionRepository,
    private val accountRepository: AccountRepository? = null
) {
    operator fun invoke(): Flow<Double> = accountRepository?.getTotalActiveBalance() ?: repository.getBalance()
}

class GetRecentTransactionsUseCase(
    private val repository: TransactionRepository
) {
    operator fun invoke(limit: Int = 10): Flow<List<Transaction>> = repository.getRecent(limit.toLong())
}

class GetTransactionsByDateRangeWithLimitUseCase(
    private val repository: TransactionRepository
) {
    operator fun invoke(
        start: Long,
        end: Long,
        limit: Long = 15
    ): Flow<List<Transaction>> = repository.getByDateRangeWithLimit(start, end, limit)
}

class GetDateRangeSummaryUseCase(
    private val repository: TransactionRepository
) {
    operator fun invoke(
        start: Long,
        end: Long
    ): Flow<DateRangeSummary> = repository.getSummaryByDateRange(start, end)
}

class GetUnreviewedCountUseCase(
    private val repository: TransactionRepository
) {
    operator fun invoke(): Flow<Int> = repository.getPending().map { it.size }
}
