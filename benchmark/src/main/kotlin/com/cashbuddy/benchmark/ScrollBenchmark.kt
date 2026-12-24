package com.cashbuddy.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Plain string mirrors of `com.cashbuddy.presentation.testing.TestTags` (exposed via
 * `semantics { testTagsAsResourceId = true }` in `CashBuddyApp.kt`). Kept local so the
 * self-instrumenting `:benchmark` module does not depend on `:shared`.
 */
private object BenchmarkTags {
    const val NAV_HOME = "nav_home"
    const val NAV_STATS = "nav_stats"
    const val NAV_HISTORY = "nav_history"
    const val UI_WAIT_TIMEOUT_MS = 5_000L
}

@RunWith(AndroidJUnit4::class)
class ScrollBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun scrollHomeScreen() =
        benchmarkRule.measureRepeated(
            packageName = "com.cashbuddy",
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.DEFAULT,
            startupMode = StartupMode.WARM,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait { intent ->
                    intent.putExtra("skip_permission_prompts", true)
                }
            }
        ) {
            swipeVerticalRoundTrip()
        }

    @Test
    fun scrollHistoryScreen() =
        benchmarkRule.measureRepeated(
            packageName = "com.cashbuddy",
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.DEFAULT,
            startupMode = StartupMode.WARM,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait { intent ->
                    intent.putExtra("skip_permission_prompts", true)
                }
                device.wait(Until.findObject(By.res(BenchmarkTags.NAV_HISTORY)), BenchmarkTags.UI_WAIT_TIMEOUT_MS)?.click()
                device.waitForIdle()
            }
        ) {
            swipeVerticalRoundTrip()
        }

    @Test
    fun switchBottomTabs() =
        benchmarkRule.measureRepeated(
            packageName = "com.cashbuddy",
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.DEFAULT,
            startupMode = StartupMode.WARM,
            iterations = 5,
            setupBlock = {
                pressHome()
                startActivityAndWait { intent ->
                    intent.putExtra("skip_permission_prompts", true)
                }
            }
        ) {
            device.wait(Until.findObject(By.res(BenchmarkTags.NAV_STATS)), BenchmarkTags.UI_WAIT_TIMEOUT_MS)?.click()
            device.waitForIdle()
            device.wait(Until.findObject(By.res(BenchmarkTags.NAV_HISTORY)), BenchmarkTags.UI_WAIT_TIMEOUT_MS)?.click()
            device.waitForIdle()
            device.wait(Until.findObject(By.res(BenchmarkTags.NAV_HOME)), BenchmarkTags.UI_WAIT_TIMEOUT_MS)?.click()
            device.waitForIdle()
        }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.swipeVerticalRoundTrip() {
        val startX = device.displayWidth / 2
        val startY = (device.displayHeight * 0.7).toInt()
        val endY = (device.displayHeight * 0.3).toInt()

        // Drag / swipe up to scroll down
        device.swipe(startX, startY, startX, endY, 20)
        device.waitForIdle()

        // Drag / swipe down to scroll back up
        device.swipe(startX, endY, startX, startY, 20)
        device.waitForIdle()
    }
}
