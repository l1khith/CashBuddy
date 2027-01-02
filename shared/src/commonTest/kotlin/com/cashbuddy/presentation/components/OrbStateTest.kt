// NO-NETWORK
package com.cashbuddy.presentation.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OrbStateTest {
    // --- resolveBehavior (6 tests) ---

    @Test
    fun `resolveBehavior forces STATIC when allowMotion is false`() {
        val state = OrbState(
            isListenerDisconnected = true,
            isParsingOrOcrActive = true,
            isVaultOrDbBusy = true,
            pendingReviewCount = 5,
            oneShotEvent = OrbOneShotEvent(id = 1L, behavior = OrbBehavior.CELEBRATE, mood = OrbMood.HAPPY)
        )
        assertEquals(OrbBehavior.STATIC, state.resolveBehavior(allowMotion = false))
    }

    @Test
    fun `resolveBehavior prioritizes disconnected listener ALERT_SHAKE and falls through when suppressed`() {
        val state = OrbState(
            isListenerDisconnected = true,
            isParsingOrOcrActive = true,
            isVaultOrDbBusy = true,
            pendingReviewCount = 3,
            oneShotEvent = OrbOneShotEvent(id = 1L, behavior = OrbBehavior.CELEBRATE, mood = OrbMood.HAPPY)
        )
        assertEquals(OrbBehavior.ALERT_SHAKE, state.resolveBehavior(allowMotion = true))
        assertEquals(
            OrbBehavior.SEARCHING,
            state.resolveBehavior(allowMotion = true, alertAlreadyPlayed = true)
        )
    }

    @Test
    fun `resolveBehavior prioritizes parsing or ocr over vault busy and one shot`() {
        val state = OrbState(
            isParsingOrOcrActive = true,
            isVaultOrDbBusy = true,
            pendingReviewCount = 2,
            oneShotEvent = OrbOneShotEvent(id = 2L, behavior = OrbBehavior.NOD, mood = OrbMood.HAPPY)
        )
        assertEquals(OrbBehavior.SEARCHING, state.resolveBehavior(allowMotion = true))
    }

    @Test
    fun `resolveBehavior prioritizes vault busy over one shot and pending count`() {
        val state = OrbState(
            isVaultOrDbBusy = true,
            pendingReviewCount = 2,
            oneShotEvent = OrbOneShotEvent(id = 3L, behavior = OrbBehavior.CELEBRATE, mood = OrbMood.HAPPY)
        )
        assertEquals(OrbBehavior.VAULT_WAIT, state.resolveBehavior(allowMotion = true))
    }

    @Test
    fun `resolveBehavior prioritizes one shot completion over pending count`() {
        val celebrate = OrbState(
            pendingReviewCount = 4,
            oneShotEvent = OrbOneShotEvent(id = 10L, behavior = OrbBehavior.CELEBRATE, mood = OrbMood.HAPPY)
        )
        val nod = OrbState(
            pendingReviewCount = 4,
            oneShotEvent = OrbOneShotEvent(id = 11L, behavior = OrbBehavior.NOD, mood = OrbMood.HAPPY)
        )
        assertEquals(OrbBehavior.CELEBRATE, celebrate.resolveBehavior(allowMotion = true))
        assertEquals(OrbBehavior.NOD, nod.resolveBehavior(allowMotion = true))
    }

    @Test
    fun `resolveBehavior returns IDLE_WATCH for pending and healthy idle when motion allowed`() {
        assertEquals(
            OrbBehavior.IDLE_WATCH,
            OrbState(pendingReviewCount = 1).resolveBehavior(allowMotion = true)
        )
        assertEquals(
            OrbBehavior.IDLE_WATCH,
            OrbState(pendingReviewCount = 0).resolveBehavior(allowMotion = true)
        )
        assertEquals(
            OrbBehavior.STATIC,
            OrbState(pendingReviewCount = 0).resolveBehavior(allowMotion = false)
        )
    }

    // --- resolveMood (4 tests) ---

    @Test
    fun `resolveMood returns NEUTRAL when motion is disallowed or state is clean idle`() {
        assertEquals(
            OrbMood.NEUTRAL,
            OrbState(pendingReviewCount = 2).resolveMood(allowMotion = false)
        )
        assertEquals(
            OrbMood.NEUTRAL,
            OrbState(pendingReviewCount = 0).resolveMood(allowMotion = true)
        )
    }

    @Test
    fun `resolveMood returns DOUBTFUL when listener disconnected or pending review items exist`() {
        assertEquals(
            OrbMood.DOUBTFUL,
            OrbState(isListenerDisconnected = true).resolveMood(allowMotion = true)
        )
        assertEquals(
            OrbMood.DOUBTFUL,
            OrbState(pendingReviewCount = 3).resolveMood(allowMotion = true)
        )
    }

    @Test
    fun `resolveMood returns HAPPY for positive one shot event`() {
        assertEquals(
            OrbMood.HAPPY,
            OrbState(
                oneShotEvent = OrbOneShotEvent(id = 1L, behavior = OrbBehavior.NOD, mood = OrbMood.HAPPY)
            ).resolveMood(allowMotion = true)
        )
    }

    @Test
    fun `resolveMood returns SAD for discard one shot event`() {
        assertEquals(
            OrbMood.SAD,
            OrbState(
                oneShotEvent = OrbOneShotEvent(id = 2L, behavior = OrbBehavior.ALERT_SHAKE, mood = OrbMood.SAD)
            ).resolveMood(allowMotion = true)
        )
    }

    // --- setParsingActive (2 tests) ---

    @Test
    fun `setParsingActive true sets parsing state flow to true`() {
        OrbStatusStore.setParsingActive(true)
        assertTrue(OrbStatusStore.isParsingActive.value)
        OrbStatusStore.setParsingActive(false)
    }

    @Test
    fun `setParsingActive false resets parsing state flow to false`() {
        OrbStatusStore.setParsingActive(true)
        OrbStatusStore.setParsingActive(false)
        assertFalse(OrbStatusStore.isParsingActive.value)
    }

    // --- setVaultBusy (2 tests) ---

    @Test
    fun `setVaultBusy true sets vault busy state flow to true`() {
        OrbStatusStore.setVaultBusy(true)
        assertTrue(OrbStatusStore.isVaultBusy.value)
        OrbStatusStore.setVaultBusy(false)
    }

    @Test
    fun `setVaultBusy false resets vault busy state flow to false`() {
        OrbStatusStore.setVaultBusy(true)
        OrbStatusStore.setVaultBusy(false)
        assertFalse(OrbStatusStore.isVaultBusy.value)
    }

    // --- emitCompletion (2 tests) ---

    @Test
    fun `emitCompletion maps saved and queue cleared to HAPPY with unique ids`() {
        OrbStatusStore.emitCompletion(OrbCompletionEvent.TRANSACTION_SAVED)
        val saved = OrbStatusStore.oneShotEvent.value
        requireNotNull(saved)
        assertEquals(OrbBehavior.NOD, saved.behavior)
        assertEquals(OrbMood.HAPPY, saved.mood)

        OrbStatusStore.emitCompletion(OrbCompletionEvent.REVIEW_QUEUE_CLEARED)
        val cleared = OrbStatusStore.oneShotEvent.value
        requireNotNull(cleared)
        assertNotEquals(saved.id, cleared.id)
        assertEquals(OrbBehavior.CELEBRATE, cleared.behavior)
        assertEquals(OrbMood.HAPPY, cleared.mood)
        OrbStatusStore.consumeOneShot(cleared.id)
    }

    @Test
    fun `emitCompletion maps discarded to SAD and logs exported to NEUTRAL`() {
        OrbStatusStore.emitCompletion(OrbCompletionEvent.TRANSACTION_DISCARDED)
        val discarded = OrbStatusStore.oneShotEvent.value
        requireNotNull(discarded)
        assertEquals(OrbBehavior.ALERT_SHAKE, discarded.behavior)
        assertEquals(OrbMood.SAD, discarded.mood)

        OrbStatusStore.emitCompletion(OrbCompletionEvent.LOGS_EXPORTED)
        val exported = OrbStatusStore.oneShotEvent.value
        requireNotNull(exported)
        assertNotEquals(discarded.id, exported.id)
        assertEquals(OrbBehavior.NOD, exported.behavior)
        assertEquals(OrbMood.NEUTRAL, exported.mood)
        OrbStatusStore.consumeOneShot(exported.id)
    }

    // --- consumeOneShot (2 tests) ---

    @Test
    fun `consumeOneShot ignores stale id and keeps newer event`() {
        OrbStatusStore.emitCompletion(OrbCompletionEvent.TRANSACTION_SAVED)
        val first = OrbStatusStore.oneShotEvent.value
        OrbStatusStore.emitCompletion(OrbCompletionEvent.TRANSACTION_DISCARDED)
        val second = OrbStatusStore.oneShotEvent.value
        requireNotNull(first)
        requireNotNull(second)

        OrbStatusStore.consumeOneShot(first.id)
        assertEquals(second.id, OrbStatusStore.oneShotEvent.value?.id)
        OrbStatusStore.consumeOneShot(second.id)
    }

    @Test
    fun `consumeOneShot clears current event when id matches`() {
        OrbStatusStore.emitCompletion(OrbCompletionEvent.LOGS_EXPORTED)
        val current = OrbStatusStore.oneShotEvent.value
        requireNotNull(current)

        OrbStatusStore.consumeOneShot(current.id)
        assertNull(OrbStatusStore.oneShotEvent.value)
    }
}
