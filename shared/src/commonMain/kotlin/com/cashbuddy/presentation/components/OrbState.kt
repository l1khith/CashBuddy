// NO-NETWORK
package com.cashbuddy.presentation.components

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * KMP-safe composition local driven by platform MotionPolicy on Android.
 * When false, CashBuddyOrb renders OrbBehavior.STATIC with zero active animation loops.
 */
val LocalOrbMotionAllowed = staticCompositionLocalOf { true }

enum class OrbCompletionEvent {
    TRANSACTION_SAVED,
    TRANSACTION_DISCARDED,
    REVIEW_QUEUE_CLEARED,
    LOGS_EXPORTED
}

data class OrbOneShotEvent(
    val id: Long,
    val behavior: OrbBehavior,
    val mood: OrbMood = OrbMood.NEUTRAL
)

data class OrbState(
    val isListenerDisconnected: Boolean = false,
    val isParsingOrOcrActive: Boolean = false,
    val isVaultOrDbBusy: Boolean = false,
    val pendingReviewCount: Int = 0,
    val oneShotEvent: OrbOneShotEvent? = null
) {
    /**
     * Pure priority mapper (highest wins):
     * 0. allowMotion == false -> STATIC (zero loops)
     * 1. Listener disconnected / revoked -> ALERT_SHAKE
     * 2. Parsing / OCR active -> SEARCHING
     * 3. Vault / DB / Backup busy -> VAULT_WAIT
     * 4. One-shot completion event -> CELEBRATE or NOD
     * 5. Pending review items waiting -> IDLE_WATCH
     * 6. Healthy & idle -> IDLE_WATCH (STATIC is strictly reserved for allowMotion == false)
     */
    fun resolveBehavior(
        allowMotion: Boolean,
        alertAlreadyPlayed: Boolean = false
    ): OrbBehavior {
        if (!allowMotion) return OrbBehavior.STATIC
        if (isListenerDisconnected && !alertAlreadyPlayed) return OrbBehavior.ALERT_SHAKE
        if (isParsingOrOcrActive) return OrbBehavior.SEARCHING
        if (isVaultOrDbBusy) return OrbBehavior.VAULT_WAIT
        if (oneShotEvent != null) return oneShotEvent.behavior
        if (pendingReviewCount > 0) return OrbBehavior.IDLE_WATCH
        return OrbBehavior.IDLE_WATCH
    }

    /**
     * Resolves the facial mood for Gulla based on current live state.
     */
    fun resolveMood(allowMotion: Boolean): OrbMood {
        if (!allowMotion) return OrbMood.NEUTRAL
        if (isListenerDisconnected) return OrbMood.DOUBTFUL
        if (oneShotEvent != null) return oneShotEvent.mood
        if (pendingReviewCount > 0) return OrbMood.DOUBTFUL
        return OrbMood.NEUTRAL
    }
}

object OrbStatusStore {
    private val _isParsingActive = MutableStateFlow(false)
    val isParsingActive: StateFlow<Boolean> = _isParsingActive.asStateFlow()

    private val _isVaultBusy = MutableStateFlow(false)
    val isVaultBusy: StateFlow<Boolean> = _isVaultBusy.asStateFlow()

    private var nextEventId = 1L
    private val _oneShotEvent = MutableStateFlow<OrbOneShotEvent?>(null)
    val oneShotEvent: StateFlow<OrbOneShotEvent?> = _oneShotEvent.asStateFlow()

    fun setParsingActive(active: Boolean) {
        _isParsingActive.value = active
    }

    fun setVaultBusy(busy: Boolean) {
        _isVaultBusy.value = busy
    }

    fun emitCompletion(event: OrbCompletionEvent) {
        val (behavior, mood) = when (event) {
            OrbCompletionEvent.REVIEW_QUEUE_CLEARED -> OrbBehavior.CELEBRATE to OrbMood.HAPPY
            OrbCompletionEvent.TRANSACTION_SAVED -> OrbBehavior.NOD to OrbMood.HAPPY
            OrbCompletionEvent.TRANSACTION_DISCARDED -> OrbBehavior.ALERT_SHAKE to OrbMood.SAD
            OrbCompletionEvent.LOGS_EXPORTED -> OrbBehavior.NOD to OrbMood.NEUTRAL
        }
        _oneShotEvent.value = OrbOneShotEvent(id = nextEventId++, behavior = behavior, mood = mood)
    }

    fun consumeOneShot(eventId: Long) {
        if (_oneShotEvent.value?.id == eventId) {
            _oneShotEvent.value = null
        }
    }
}
