// NO-NETWORK
package com.cashbuddy.presentation.home

import com.cashbuddy.domain.model.Transaction
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Holds optimistically added transactions (T8) between tapping Save in AddTransaction
 * and SQLDelight confirming the write, allowing Home to render & animate the row immediately
 * and roll back cleanly if persistence fails.
 */
object OptimisticTransactionStore {
    private val _pending = MutableStateFlow<List<Transaction>>(emptyList())
    val pending: StateFlow<List<Transaction>> = _pending.asStateFlow()

    private val _rollbackErrors = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val rollbackErrors: SharedFlow<Unit> = _rollbackErrors.asSharedFlow()

    fun addPending(tx: Transaction) {
        _pending.update { listOf(tx) + it.filterNot { item -> item.id == tx.id } }
    }

    fun removePending(tempId: Long) {
        _pending.update { it.filterNot { item -> item.id == tempId } }
    }

    fun emitRollbackError() {
        _rollbackErrors.tryEmit(Unit)
    }
}
