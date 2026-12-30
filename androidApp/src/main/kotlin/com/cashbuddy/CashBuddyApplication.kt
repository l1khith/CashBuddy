package com.cashbuddy

import android.app.Application
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.cashbuddy.debug.DebugConfig
import com.cashbuddy.di.androidModule
import com.cashbuddy.di.appModule
import com.cashbuddy.di.platformModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import java.io.File
import java.io.FileOutputStream

class CashBuddyApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        val assistantModule = org.koin.dsl.module {
            single<com.cashbuddy.core.anomaly.AnomalyNotifier> {
                com.cashbuddy.notification.AndroidAnomalyNotifier(get(), get())
            }
            // Bound so BudgetAlertScheduler (AppModule getOrNull) can actually deliver alerts
            single<com.cashbuddy.core.budget.BudgetNotifier> {
                com.cashbuddy.notification.AndroidBudgetNotifier(get())
            }
        }

        // Initialize Koin Dependency Injection
        startKoin {
            androidContext(this@CashBuddyApplication)
            modules(appModule, androidModule, platformModule, assistantModule)
        }

        // Load the trained transaction gate off the main thread so the first notification
        // does not pay for artifact parsing. Ingest falls back to the legacy likelihood
        // table if the artifact is missing or fails its contract check.
        val gateProvider = get<com.cashbuddy.core.prob.gate.GateModelProvider>()
        applicationScope.launch {
            val gate = gateProvider.warmUp()
            if (gate == null) {
                Log.w("CashBuddy", "Gate artifact unavailable: ${gateProvider.failureReason()}")
            } else {
                Log.i(
                    "CashBuddy",
                    "Gate ${gate.weights.modelVersion} loaded " +
                        "(threshold=${gate.weights.threshold}, " +
                        "ngrams=${gate.weights.ngrams.entries}, degraded=${gate.degradedReason})"
                )
            }
        }

        // Setup notification channels for Assistant features
        com.cashbuddy.notification.NotificationHelper
            .createChannels(this)

        // Audit fix 1.4: the learned-token GC is core data maintenance — schedule it
        // unconditionally so it can never be cancelled by the notifications toggle
        // (previously disabling smart notifications left learned_token growing unbounded).
        com.cashbuddy.worker.AssistantWorkManager
            .scheduleTokenPurge(this)
        com.cashbuddy.worker.AssistantWorkManager
            .scheduleRecurrenceWorker(this)

        // Observe smart notifications setting to schedule or cancel workers & persistent notification
        applicationScope.launch {
            try {
                val settingsRepository: com.cashbuddy.domain.repository.SettingsRepository = get()
                settingsRepository.getSmartNotificationsEnabled().collect { enabled ->
                    if (enabled) {
                        com.cashbuddy.worker.AssistantWorkManager
                            .scheduleAll(this@CashBuddyApplication)
                        com.cashbuddy.notification.QuickGlanceNotification
                            .update(this@CashBuddyApplication)
                    } else {
                        com.cashbuddy.worker.AssistantWorkManager
                            .cancelAll(this@CashBuddyApplication)
                        com.cashbuddy.notification.QuickGlanceNotification
                            .dismiss(this@CashBuddyApplication)
                    }
                }
            } catch (e: Throwable) {
                Log.e("CashBuddyApplication", "Failed to initialize Assistant workers", e)
            }
        }

        // Observe daily wrap-up reminder time
        applicationScope.launch {
            try {
                val settingsRepository: com.cashbuddy.domain.repository.SettingsRepository = get()
                settingsRepository.getDailyWrapUpTime().collect { (hour, minute) ->
                    com.cashbuddy.worker.AssistantWorkManager
                        .scheduleDailyWrapUp(this@CashBuddyApplication, hour, minute)
                }
            } catch (e: Throwable) {
                Log.e("CashBuddyApplication", "Failed to schedule daily wrap-up", e)
            }
        }

        // Listen for transaction updates to refresh persistent notification & Glance widget
        val filter = android.content.IntentFilter("com.cashbuddy.ACTION_TRANSACTIONS_UPDATED")
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            object : android.content.BroadcastReceiver() {
                override fun onReceive(
                    context: android.content.Context?,
                    intent: android.content.Intent?
                ) {
                    applicationScope.launch {
                        com.cashbuddy.notification.QuickGlanceNotification
                            .update(this@CashBuddyApplication)
                        try {
                            com.cashbuddy.widget
                                .CashBuddyWidget()
                                .updateAll(this@CashBuddyApplication)
                        } catch (e: Throwable) {
                            Log.w("CashBuddyApplication", "Widget update failed", e)
                        }
                    }
                }
            },
            filter,
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )

        // Configure DebugConfig with BuildConfig.DEBUG and dynamic app version info
        get<DebugConfig>().isDebugBuild = BuildConfig.DEBUG
        com.cashbuddy.platform.setAppContext(this)
        com.cashbuddy.platform.setAppVersionInfo(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildFlavor = BuildConfig.FLAVOR
        )

        // First-run warmup for F-Droid flavor: pre-copy bundled tessdata from assets
        if (BuildConfig.FLAVOR == "fdroid") {
            applicationScope.launch {
                try {
                    val tessDataDir = File(filesDir, "tessdata")
                    if (!tessDataDir.exists()) {
                        tessDataDir.mkdirs()
                    }
                    val assetFiles = assets.list("tessdata") ?: emptyArray()
                    for (fileName in assetFiles) {
                        if (!fileName.endsWith(".traineddata")) continue
                        val destFile = File(tessDataDir, fileName)
                        val assetBytes = assets.open("tessdata/$fileName").use { it.readBytes() }
                        if (!destFile.exists() || destFile.length() != assetBytes.size.toLong()) {
                            FileOutputStream(destFile).use { output ->
                                output.write(assetBytes)
                                output.flush()
                            }
                            Log.d("CashBuddyApplication", "Warmup copied tessdata/$fileName (${assetBytes.size} bytes)")
                        }
                    }
                } catch (e: Throwable) {
                    Log.w("CashBuddyApplication", "Tessdata warmup failed", e)
                }
            }
        }
    }
}
