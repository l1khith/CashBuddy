package com.cashbuddy.platform

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UxFrictionRecorderTest {
    private var nowMs = 1_000L

    private fun newRecorder(
        onPersistLine: (String) -> Unit = {},
        onClearPersisted: () -> Unit = {}
    ): UxFrictionRecorder =
        UxFrictionRecorder(
            clock = { nowMs },
            headerMetaProvider = { "v1.0.10(11) play | Android 15" },
            onPersistLine = onPersistLine,
            onClearPersisted = onClearPersisted
        ).apply {
            updateViewport(widthPx = 1080, heightPx = 2400, density = 3f, fontScale = 1.15f)
        }

    @Test
    fun deadTap_isRecordedOutsideRegisteredBounds() {
        val recorder = newRecorder()
        recorder.registerBounds("fab_add", Rect(800f, 2000f, 1000f, 2200f))
        nowMs = 5_200L
        recorder.onTap(Offset(540f, 816f))

        val report = recorder.exportCompactReport()
        assertTrue(report.startsWith("UX Log | v1.0.10(11) play | Android 15 | 360x800dp 1.15x"))
        assertTrue(report.contains("DEAD_TAP | Home | none | 0.50,0.34 | 4.2s"))
    }

    @Test
    fun rageTap_isRecordedOnThreeCloseRapidTaps() {
        val recorder = newRecorder()
        recorder.registerBounds("save_btn", Rect(400f, 2000f, 700f, 2200f))

        recorder.onTap(Offset(540f, 2100f))
        nowMs += 300L
        recorder.onTap(Offset(550f, 2105f))
        nowMs += 400L
        recorder.onTap(Offset(545f, 2095f))

        val report = recorder.exportCompactReport()
        assertTrue(report.contains("RAGE_TAP | Home | save_btn |"))
        assertTrue(report.contains("| 0.7s"))
    }

    @Test
    fun dialogStuck_recordsOutsideTargetAfter15Seconds() {
        val recorder = newRecorder()
        recorder.registerBounds("save_btn", Rect(400f, 2000f, 700f, 2200f))
        recorder.onScreenChanged("AddTx")
        recorder.onOverlayOpened("EditCatSheet")
        nowMs += 18_400L
        recorder.onTap(Offset(130f, 480f))

        val report = recorder.exportCompactReport()
        assertTrue(report.contains("DIALOG_STUCK | AddTx/EditCatSheet | outside |"))
        assertTrue(report.contains("| 18.4s"))
    }

    @Test
    fun nearMiss_recordsWhenHitFollowsCloseDeadTap() {
        val recorder = newRecorder()
        recorder.registerBounds("fab_add", Rect(800f, 2000f, 1000f, 2200f))
        recorder.onTap(Offset(790f, 2100f))
        nowMs += 400L
        recorder.onTap(Offset(850f, 2100f))

        val report = recorder.exportCompactReport()
        assertTrue(report.contains("NEAR_MISS | Home | fab_add |"))
        assertTrue(report.contains("| 0.4s"))
    }

    @Test
    fun screenThrash_recordsRapidAlternation() {
        val recorder = newRecorder()
        nowMs += 500L
        recorder.onScreenChanged("Analytics")
        nowMs += 500L
        recorder.onScreenChanged("Home")
        nowMs += 500L
        recorder.onScreenChanged("Analytics")
        nowMs += 500L
        recorder.onScreenChanged("Home")

        val report = recorder.exportCompactReport()
        assertTrue(report.contains("SCREEN_THRASH |"))
    }

    @Test
    fun abandonAfterError_recordsOnAppBackgrounded() {
        val recorder = newRecorder()
        recorder.onScreenChanged("AddTx")
        recorder.onErrorState("save_error")
        nowMs += 2_300L
        recorder.onAppBackgrounded()

        val report = recorder.exportCompactReport()
        assertTrue(report.contains("ABANDON_AFTER_ERROR | AddTx | save_error | 0.00,0.00 | 2.3s"))
        assertTrue(report.contains("APP_BG | AddTx | app | 0.00,0.00 | 2.3s"))
    }

    @Test
    fun fullJourney_emitsLifecycleScreenAndOverlayEvents() {
        val persisted = ArrayList<String>()
        val recorder = newRecorder(onPersistLine = { persisted.add(it) })

        recorder.onAppStart()
        nowMs += 1_500L
        recorder.onScreenChanged("Analytics")
        nowMs += 2_000L
        recorder.onOverlayOpened("FilterSheet")
        nowMs += 3_500L
        recorder.onOverlayClosed("FilterSheet")
        nowMs += 1_000L
        recorder.onAppBackgrounded()

        assertTrue(persisted.any { it.contains("| APP_START | Home |") })
        assertTrue(persisted.any { it.contains("| SCREEN | Home->Analytics |") && it.contains("| 1.5s") })
        assertTrue(persisted.any { it.contains("| OVERLAY_OPEN | Analytics/FilterSheet |") })
        assertTrue(persisted.any { it.contains("| OVERLAY_CLOSE | Analytics/FilterSheet |") && it.contains("| 3.5s") })
        assertTrue(persisted.any { it.contains("| APP_BG | Analytics |") })
    }

    @Test
    fun toggleOff_stopsRecordingWithoutDeletingExistingLog_andClearDeletesPersisted() {
        val persisted = ArrayList<String>()
        var clearedCount = 0
        val recorder = newRecorder(
            onPersistLine = { persisted.add(it) },
            onClearPersisted = { clearedCount++ }
        )

        recorder.onAppStart()
        assertEquals(1, persisted.size)

        recorder.setEnabled(false)
        recorder.onScreenChanged("Settings")
        recorder.onOverlayOpened("TestDialog")
        recorder.onTap(Offset(100f, 100f))
        recorder.onAppBackgrounded()
        assertEquals(1, persisted.size)
        assertEquals(0, clearedCount)

        recorder.clear()
        assertEquals(0, recorder.eventCount.value)
        assertEquals(1, clearedCount)
        assertEquals("", recorder.exportCompactReport())
    }

    @Test
    fun inlineCompactReport_enforcesSizeAndLineCaps() {
        val persisted = ArrayList<String>()
        val recorder = newRecorder(onPersistLine = { persisted.add(it) })
        recorder.registerBounds("btn", Rect(0f, 0f, 10f, 10f))

        repeat(60) {
            nowMs += 2_000L
            recorder.onTap(Offset(500f, 500f))
        }

        // All 60 persisted continuously (never dropped), inline snippet stays compact
        assertEquals(60, persisted.size)
        assertEquals(UxFrictionRecorder.MAX_IN_MEMORY_EVENTS, recorder.eventCount.value)
        val report = recorder.exportCompactReport()
        val lines = report.lines()
        assertTrue(lines.size <= 13)
        assertTrue(report.encodeToByteArray().size <= UxFrictionRecorder.DEFAULT_EXPORT_MAX_BYTES)
        assertFalse(report.lowercase().contains("android_id"))
        assertFalse(report.lowercase().contains("imei"))
    }
}
