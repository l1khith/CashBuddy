package com.cashbuddy

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.cashbuddy.core.prob.MessagePipeline
import com.cashbuddy.core.prob.PipelineOutcome
import com.cashbuddy.core.prob.RawMessage
import com.cashbuddy.core.prob.SourceType
import com.cashbuddy.domain.repository.SettingsRepository
import com.cashbuddy.ocr.OcrEngine
import com.cashbuddy.platform.MotionPolicy
import com.cashbuddy.presentation.CashBuddyApp
import com.cashbuddy.presentation.components.CashBuddyOrb
import com.cashbuddy.presentation.components.LocalOrbMotionAllowed
import com.cashbuddy.presentation.components.OrbBehavior
import com.cashbuddy.presentation.theme.CashBuddyTheme
import com.cashbuddy.presentation.theme.PrimaryIndigo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.util.UUID

class MainActivity : FragmentActivity() {
    private val settingsRepository: SettingsRepository by inject()
    private val ocrEngine: OcrEngine by inject()
    private val pipeline: MessagePipeline by inject()

    private enum class AuthState { LOADING, AUTHENTICATED, LOCKED }

    private var authState by mutableStateOf(AuthState.LOADING)
    private var showNotificationAccessDialog by mutableStateOf(false)
    private var currentNavigationRoute by mutableStateOf<String?>(null)
    private var pendingClipboardUtr by mutableStateOf<String?>(null)
    private var isBiometricRequired = false
    private lateinit var motionPolicy: MotionPolicy
    private var lastBackgroundTimestamp: Long = 0L

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            // POST_NOTIFICATIONS result handled
        }

    companion object {
        private const val TIMEOUT_LOCK_MS = 300_000L // 5 minutes
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        motionPolicy = MotionPolicy(this).also { it.attach(lifecycle) }

        if (BuildConfig.DEBUG) {
            // Disabled in debug builds to allow device mirroring/scrcpy on laptop
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }

        checkAndPromptNotificationPermissions()

        if (savedInstanceState != null) {
            lastBackgroundTimestamp = savedInstanceState.getLong("KEY_LAST_BACKGROUND_TIMESTAMP", 0L)
            isBiometricRequired = savedInstanceState.getBoolean("KEY_BIOMETRIC_REQUIRED", false)
            currentNavigationRoute = savedInstanceState.getString("KEY_CURRENT_NAV_ROUTE")
            val savedAuth = savedInstanceState.getString("KEY_AUTH_STATE")
            val restoredState = savedAuth?.let { runCatching { AuthState.valueOf(it) }.getOrNull() }
            if (restoredState == AuthState.AUTHENTICATED) {
                authState = AuthState.AUTHENTICATED
            }
        }

        if (savedInstanceState == null || authState == AuthState.LOADING) {
            lifecycleScope.launch {
                val biometricEnabled = settingsRepository.getBiometricEnabled().firstOrNull() ?: false
                if (biometricEnabled) {
                    isBiometricRequired = true
                    authState = AuthState.LOCKED
                    promptBiometricUnlock()
                } else {
                    authState = AuthState.AUTHENTICATED
                    checkClipboardForUtr()
                }
            }
        }

        // Seed defaults and load learned merchant rules and trusted senders into pure Kotlin core
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val categoryRepo: com.cashbuddy.domain.repository.CategoryRepository by inject()
                val accountRepo: com.cashbuddy.domain.repository.AccountRepository by inject()
                categoryRepo.seedDefaults(now)
                accountRepo.seedDefaults(now)

                val merchantRuleRepository: com.cashbuddy.domain.repository.MerchantRuleRepository by inject()
                val categoryEngine: com.cashbuddy.core.CategoryEngine by inject()
                val rules = merchantRuleRepository.getAll().firstOrNull() ?: emptyList()
                val entries = rules.map {
                    com.cashbuddy.core.MerchantRuleEntry(
                        merchant = it.pattern,
                        category = it.categoryName ?: "Unknown"
                    )
                }
                categoryEngine.loadUserRules(entries)
            } catch (e: Throwable) {
                android.util.Log.e("MainActivity", "Failed to seed defaults or load rules", e)
            }
        }

        // Layer 2: Handle incoming share intents (text/plain from GPay or image/* screenshots)
        if (savedInstanceState == null) {
            val initialRoute = intent?.getStringExtra("EXTRA_NAVIGATE_TO")
            if (!initialRoute.isNullOrBlank()) {
                currentNavigationRoute = initialRoute
            }
            handleIncomingShareIntent(intent)
        }

        setContent {
            val allowMotion by motionPolicy.allowMotion.collectAsStateWithLifecycle()
            CashBuddyTheme {
                CompositionLocalProvider(LocalOrbMotionAllowed provides allowMotion) {
                    ReportDrawnWhen { authState == AuthState.AUTHENTICATED }
                    when (authState) {
                        AuthState.LOADING -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CashBuddyOrb(
                                        size = 52.dp,
                                        behavior = OrbBehavior.VAULT_WAIT
                                    )
                                    Text(
                                        text = getString(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = getString(R.string.unlocking_locally),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                        }
                        AuthState.AUTHENTICATED -> {
                            @OptIn(ExperimentalComposeUiApi::class)
                            CashBuddyApp(
                                modifier = Modifier.semantics { testTagsAsResourceId = true },
                                initialRoute = currentNavigationRoute,
                                onRouteConsumed = { currentNavigationRoute = null },
                                clipboardUtr = pendingClipboardUtr,
                                onConsumeClipboardUtr = {
                                    pendingClipboardUtr = null
                                    com.cashbuddy.clipboard.ClipboardMonitor
                                        .setLastProcessedUtr(null)
                                },
                                onOpenNotificationSettings = {
                                    try {
                                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                    } catch (e: Throwable) {
                                        android.util.Log.e("MainActivity", "Failed to open notification settings", e)
                                    }
                                }
                            )
                            // Debug-only E2E harness (docs/E2E_NOTIFICATION_TEST_PLAN.md).
                            // Variant source sets provide: debug = full harness, release = no-op stub.
                            com.cashbuddy.debug.E2eDebugHarness()

                            if (showNotificationAccessDialog) {
                                AlertDialog(
                                    onDismissRequest = { showNotificationAccessDialog = false },
                                    title = { Text(getString(R.string.notif_prompt_title)) },
                                    text = { Text(getString(R.string.notif_prompt_message)) },
                                    confirmButton = {
                                        Button(onClick = {
                                            showNotificationAccessDialog = false
                                            try {
                                                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                            } catch (e: Throwable) {
                                                android.util.Log.e("MainActivity", "Could not open notification settings", e)
                                            }
                                        }) {
                                            Text(getString(R.string.notif_prompt_enable))
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showNotificationAccessDialog = false }) {
                                            Text(getString(R.string.notif_prompt_later))
                                        }
                                    }
                                )
                            }
                        }
                        AuthState.LOCKED -> {
                            var showWhyBiometrics by androidx.compose.runtime.remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    CashBuddyOrb(
                                        size = 64.dp,
                                        ringColor = PrimaryIndigo.copy(alpha = 0.18f),
                                        behavior = OrbBehavior.VAULT_WAIT,
                                        animateWarmCompletion = true,
                                        contentDescription = getString(R.string.lock_screen_cd_locked)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = getString(R.string.lock_screen_title),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = getString(R.string.lock_screen_reassurance),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(24.dp))
                                    Button(onClick = { promptBiometricUnlock() }) {
                                        Text(getString(R.string.lock_screen_unlock))
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    androidx.compose.material3.TextButton(onClick = { showWhyBiometrics = !showWhyBiometrics }) {
                                        Text(getString(R.string.lock_screen_why_biometrics))
                                    }
                                    if (showWhyBiometrics) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = getString(R.string.lock_screen_why_explanation),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::motionPolicy.isInitialized) {
            motionPolicy.onTrimMemory(level)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val route = intent.getStringExtra("EXTRA_NAVIGATE_TO")
        if (!route.isNullOrBlank()) {
            currentNavigationRoute = route
        }
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return

        val intentType = intent.type
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()

        when {
            intentType?.startsWith("text/") == true || (!sharedText.isNullOrBlank() && intentType == null) -> {
                // GPay / PhonePe / Paytm / Bank Share Flow — NO OCR
                if (!sharedText.isNullOrBlank()) {
                    handleSharedText(sharedText)
                }
            }
            intentType?.startsWith("image/") == true -> {
                // Screenshot Flow — RUN OCR
                handleSharedImages(intent)
            }
        }
    }

    private fun handleSharedText(text: String) {
        val raw = RawMessage(
            id = UUID.randomUUID().toString(),
            sourceType = SourceType.UPI_RECEIPT,
            packageName = "share_sheet",
            senderId = null,
            title = "UPI Receipt",
            text = text,
            timestamp = System.currentTimeMillis()
        )
        currentNavigationRoute = "review_inbox"
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val outcome = pipeline.ingest(raw)
                when (outcome) {
                    is PipelineOutcome.Logged,
                    is PipelineOutcome.PendingReview,
                    is PipelineOutcome.Merged,
                    is PipelineOutcome.DuplicateSkipped -> {
                        com.cashbuddy.presentation.review.OcrProgressStore
                            .clear()
                    }
                    is PipelineOutcome.Ignored -> {
                        com.cashbuddy.presentation.review.OcrProgressStore.setFailed(
                            message = "Could not recognize transaction in shared text."
                        )
                    }
                }
            } catch (e: Throwable) {
                android.util.Log.e("MainActivity", "Failed to ingest shared text receipt", e)
                com.cashbuddy.presentation.review.OcrProgressStore.setFailed(
                    message = "Failed to process shared receipt."
                )
            }
        }
    }

    private fun handleSharedImages(intent: Intent) {
        if (!ocrEngine.isAvailable) {
            currentNavigationRoute = "review_inbox"
            com.cashbuddy.presentation.review.OcrProgressStore.setFailed(
                message = "Screenshot OCR is not available on this device."
            )
            return
        }

        val screenshotHandler = com.cashbuddy.screenshot.ScreenshotHandler(this)
        val urisToProcess = mutableListOf<android.net.Uri>()

        if (intent.action == Intent.ACTION_SEND) {
            val imageUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (imageUri != null) {
                urisToProcess.add(imageUri)
            }
        } else if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
            }
            uris?.let { urisToProcess.addAll(it) }
        }

        if (urisToProcess.isNotEmpty()) {
            // T9: Navigate to Review immediately with persistent inline progress
            com.cashbuddy.presentation.review.OcrProgressStore
                .setReading(1, urisToProcess.size)
            currentNavigationRoute = "review_inbox"
            lifecycleScope.launch(Dispatchers.IO) {
                val cachedScreenshotFiles = mutableListOf<java.io.File>()
                for (uri in urisToProcess) {
                    screenshotHandler.copyUriToCache(uri)?.let { cachedScreenshotFiles.add(it) }
                }
                if (cachedScreenshotFiles.isEmpty()) {
                    com.cashbuddy.presentation.review.OcrProgressStore.setFailed(
                        message = "Could not open shared screenshot."
                    )
                    return@launch
                }
                runOcrBatch(screenshotHandler, cachedScreenshotFiles)
            }
        }
    }

    private fun runOcrBatch(
        screenshotHandler: com.cashbuddy.screenshot.ScreenshotHandler,
        cachedScreenshotFiles: List<java.io.File>
    ) {
        lifecycleScope.launch(Dispatchers.IO) {
            val createdIds = mutableListOf<Long>()
            var hadError = false
            try {
                cachedScreenshotFiles.forEachIndexed { index, file ->
                    com.cashbuddy.presentation.review.OcrProgressStore.setReading(
                        currentIndex = index + 1,
                        totalCount = cachedScreenshotFiles.size
                    )
                    createdIds.addAll(screenshotHandler.processScreenshots(listOf(file)))
                }
            } catch (_: Throwable) {
                hadError = true
            }

            if (createdIds.isNotEmpty()) {
                com.cashbuddy.presentation.review.OcrProgressStore
                    .clear()
                cachedScreenshotFiles.forEach { file -> runCatching { file.delete() } }
            } else {
                com.cashbuddy.presentation.review.OcrProgressStore.setFailed(
                    message = if (hadError) "OCR failed while reading screenshot." else "Could not recognize a transaction in screenshot.",
                    retryAction = { runOcrBatch(screenshotHandler, cachedScreenshotFiles) }
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("KEY_AUTH_STATE", authState.name)
        outState.putLong("KEY_LAST_BACKGROUND_TIMESTAMP", lastBackgroundTimestamp)
        outState.putBoolean("KEY_BIOMETRIC_REQUIRED", isBiometricRequired)
        outState.putString("KEY_CURRENT_NAV_ROUTE", currentNavigationRoute)
    }

    override fun onResume() {
        super.onResume()
        if (hasWindowFocus() && authState == AuthState.AUTHENTICATED) {
            checkClipboardForUtr()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && authState == AuthState.AUTHENTICATED) {
            checkClipboardForUtr()
        }
    }

    private fun checkClipboardForUtr() {
        if (!hasWindowFocus()) return
        try {
            com.cashbuddy.clipboard.ClipboardMonitor.checkClipboard(this)?.let { utr ->
                pendingClipboardUtr = utr
            }
        } catch (_: Throwable) {
            // Silently ignore if OS denies clipboard access before window manager grants focus
        }
    }

    override fun onStart() {
        super.onStart()
        if (isBiometricRequired && lastBackgroundTimestamp > 0) {
            val elapsed = System.currentTimeMillis() - lastBackgroundTimestamp
            if (elapsed >= TIMEOUT_LOCK_MS) {
                authState = AuthState.LOCKED
                promptBiometricUnlock()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        lastBackgroundTimestamp = System.currentTimeMillis()
    }

    private fun promptBiometricUnlock() {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    authState = AuthState.AUTHENTICATED
                    checkClipboardForUtr()
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence
                ) {
                    super.onAuthenticationError(errorCode, errString)
                    // Security non-negotiable: Never auto-unlock on error.
                    // Keep authState as LOCKED. User must tap "Unlock" or retry with PIN/biometrics.
                    authState = AuthState.LOCKED
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo
            .Builder()
            .setTitle("CashBuddy Authentication")
            .setSubtitle("Authenticate to access your offline ledger")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ).build()

        prompt.authenticate(promptInfo)
    }

    private fun checkAndPromptNotificationPermissions() {
        // Suppress during automated benchmark runs
        if (intent.getBooleanExtra("skip_permission_prompts", false) || BuildConfig.BUILD_TYPE == "benchmark") {
            return
        }

        // 1. Android 13+ POST_NOTIFICATIONS runtime permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // 2. NotificationListenerService Access check (prompt once; recoverable from Home)
        val isListenerGranted = NotificationManagerCompat
            .getEnabledListenerPackages(this)
            .contains(packageName)
        if (!isListenerGranted) {
            val prefs = getSharedPreferences("cashbuddy_prefs", MODE_PRIVATE)
            if (!prefs.getBoolean("has_prompted_notification_access", false)) {
                prefs.edit { putBoolean("has_prompted_notification_access", true) }
                showNotificationAccessDialog = true
            }
        }
    }
}
