// NO-NETWORK
package com.cashbuddy.platform

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.getSystemService
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Zero-polling motion guardrail for CashBuddyOrb.
 * Drops decorative animations to STATIC when reduced motion, Battery Saver,
 * low-RAM mode, memory trim, or non-RESUMED lifecycle is active.
 */
class MotionPolicy(
    context: Context
) : DefaultLifecycleObserver {
    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService<PowerManager>()
    private val activityManager = appContext.getSystemService<ActivityManager>()

    // Checked once at startup — never polled
    private val isLowRamDevice: Boolean = activityManager?.isLowRamDevice == true

    private var isResumed: Boolean = false
    private var isMemoryTrimmed: Boolean = false

    private val _allowMotion = MutableStateFlow(computeAllowMotion(source = "init"))
    val allowMotion: StateFlow<Boolean> = _allowMotion.asStateFlow()

    private val powerSaveReceiver = object : BroadcastReceiver() {
        override fun onReceive(
            context: Context?,
            intent: Intent?
        ) {
            refresh()
        }
    }

    private val animatorScaleObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refresh()
        }
    }

    fun attach(lifecycle: Lifecycle) {
        lifecycle.addObserver(this)
        isResumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        refresh(source = "attach")
    }

    /** Call from Application.onTrimMemory / ComponentActivity.onTrimMemory. */
    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        val trim = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        Log.d(TAG, "onTrimMemory level=$level willDisableMotion=$trim")
        if (trim) {
            isMemoryTrimmed = true
            refresh(source = "onTrimMemory($level)")
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        appContext.registerReceiver(
            powerSaveReceiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        )
        appContext.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            animatorScaleObserver
        )
        refresh(source = "onStart")
    }

    override fun onResume(owner: LifecycleOwner) {
        isResumed = true
        isMemoryTrimmed = false
        refresh(source = "onResume")
    }

    override fun onPause(owner: LifecycleOwner) {
        isResumed = false
        refresh(source = "onPause")
    }

    override fun onStop(owner: LifecycleOwner) {
        runCatching { appContext.unregisterReceiver(powerSaveReceiver) }
        runCatching { appContext.contentResolver.unregisterContentObserver(animatorScaleObserver) }
    }

    private fun refresh(source: String = "event") {
        _allowMotion.value = computeAllowMotion(source = source)
    }

    private fun computeAllowMotion(source: String): Boolean {
        val powerSave = powerManager?.isPowerSaveMode == true
        val scale = runCatching {
            Settings.Global.getFloat(
                appContext.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)

        val allowed = isResumed && !isLowRamDevice && !isMemoryTrimmed && !powerSave && scale > 0f
        Log.d(
            TAG,
            "[$source] allowMotion=$allowed " +
                "(isResumed=$isResumed, isLowRamDevice=$isLowRamDevice, " +
                "isMemoryTrimmed=$isMemoryTrimmed, isPowerSaveMode=$powerSave, " +
                "animatorDurationScale=$scale)"
        )
        return allowed
    }

    private companion object {
        const val TAG = "CashBuddyMotion"
    }
}
