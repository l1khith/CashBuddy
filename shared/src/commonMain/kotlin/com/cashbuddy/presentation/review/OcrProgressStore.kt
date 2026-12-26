// NO-NETWORK
package com.cashbuddy.presentation.review

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface OcrImportStatus {
    data object Idle : OcrImportStatus

    data class Reading(
        val currentIndex: Int,
        val totalCount: Int
    ) : OcrImportStatus

    data class Failed(
        val message: String? = null,
        val retryAction: (() -> Unit)? = null
    ) : OcrImportStatus
}

/**
 * Shared in-memory state for screenshot OCR progress & retry (T9),
 * observed directly by ReviewScreen so shared screenshots never block on Toasts.
 */
object OcrProgressStore {
    private val _status = MutableStateFlow<OcrImportStatus>(OcrImportStatus.Idle)
    val status: StateFlow<OcrImportStatus> = _status.asStateFlow()

    fun setReading(
        currentIndex: Int,
        totalCount: Int
    ) {
        _status.value = OcrImportStatus.Reading(currentIndex, totalCount.coerceAtLeast(1))
    }

    fun setFailed(
        message: String? = null,
        retryAction: (() -> Unit)? = null
    ) {
        _status.value = OcrImportStatus.Failed(message = message, retryAction = retryAction)
    }

    fun clear() {
        _status.value = OcrImportStatus.Idle
    }
}
