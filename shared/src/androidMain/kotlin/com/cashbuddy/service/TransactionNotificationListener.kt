package com.cashbuddy.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import com.cashbuddy.core.CategoryEngine
import com.cashbuddy.core.MerchantRuleEntry
import com.cashbuddy.domain.repository.AccountRepository
import com.cashbuddy.domain.repository.CategoryRepository
import com.cashbuddy.domain.repository.MerchantRuleRepository
import com.cashbuddy.domain.repository.SettingsRepository
import com.cashbuddy.domain.repository.TrainingDataRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

open class TransactionNotificationListener :
    NotificationListenerService(),
    KoinComponent {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // private val transactionRepository: TransactionRepository by inject()
    private val accountRepository: AccountRepository by inject()
    private val categoryRepository: CategoryRepository by inject()
    private val settingsRepository: SettingsRepository by inject()
    private val trainingDataRepository: TrainingDataRepository by inject()
    private val merchantRuleRepository: MerchantRuleRepository by inject()
    private val categoryEngine: CategoryEngine by inject()
    private val sourceDetector: com.cashbuddy.core.prob.SourceDetector by inject()
    private val messagePipeline: com.cashbuddy.core.prob.MessagePipeline by inject()

    companion object {
        private const val TAG = "TxNotificationListener"
        const val REVIEW_CHANNEL_ID = "cashbuddy_review_channel"
        const val REVIEW_CHANNEL_NAME = "Transaction Reviews"
        const val NOTIFICATION_ID_BASE = 1000

        // Audit fix P2: bounded notification input (see onNotificationPosted).
        private const val MAX_TEXT_CHARS = 4000
        private const val MAX_TITLE_CHARS = 200
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        loadRulesIntoEngine()
        seedDefaultsIfEmpty()
    }

    private fun seedDefaultsIfEmpty() {
        serviceScope.launch {
            try {
                val now = System.currentTimeMillis()
                categoryRepository.seedDefaults(now)
                accountRepository.seedDefaults(now)
            } catch (e: Throwable) {
                Log.w(TAG, "Failed seeding defaults in listener", e)
            }
        }
    }

    private fun loadRulesIntoEngine() {
        serviceScope.launch {
            try {
                val rules = merchantRuleRepository.getAll().firstOrNull() ?: emptyList()
                val entries = rules.map {
                    MerchantRuleEntry(
                        merchant = it.pattern,
                        category = it.categoryName ?: "Unknown"
                    )
                }
                categoryEngine.loadUserRules(entries)
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to load rules into CategoryEngine", e)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val activeSbn = sbn ?: return
        if (activeSbn.isOngoing) return
        // Skip Android group summary notifications (e.g. Gmail "2 new messages"); individual
        // child notifications carry the actual subject/body text.
        if ((activeSbn.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY) != 0) return

        val packageName = activeSbn.packageName ?: return
        if (packageName == applicationContext.packageName) return
        val extras = activeSbn.notification?.extras ?: return

        val rawTitle = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString() ?: ""
        val subText = extras.getCharSequence(android.app.Notification.EXTRA_SUB_TEXT)?.toString()
        // Email apps put the user's email address in EXTRA_SUB_TEXT; avoid prepending it to title.
        val usableSubText = subText?.takeUnless { it.contains('@') }
        var effectiveTitle = when {
            rawTitle.isNotBlank() && !usableSubText.isNullOrBlank() && !rawTitle.contains(usableSubText, ignoreCase = true) -> "$usableSubText · $rawTitle"
            rawTitle.isBlank() && !usableSubText.isNullOrBlank() -> usableSubText
            else -> rawTitle
        }
        val shortText = extras
            .getCharSequence(android.app.Notification.EXTRA_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()
        val bigText = extras
            .getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()
        var text = when {
            bigText.isNotBlank() && shortText.isNotBlank() && !bigText.contains(shortText, ignoreCase = true) ->
                "$shortText\n$bigText"
            bigText.isNotBlank() -> bigText
            else -> shortText
        }

        // Extract from InboxStyle notifications (e.g. grouped app notifications)
        val lines = extras.getCharSequenceArray(android.app.Notification.EXTRA_TEXT_LINES)
        if (!lines.isNullOrEmpty()) {
            val linesJoined = lines.filterNotNull().joinToString(" ") { it.toString().trim() }
            if (linesJoined.isNotBlank()) {
                text = if (text.isBlank()) linesJoined else "$text $linesJoined"
            }
        }

        // Extract from MessagingStyle notifications (e.g. Google Messages, Samsung Messages)
        var senderId: String? = null
        val messagingStyle = androidx.core.app.NotificationCompat.MessagingStyle
            .extractMessagingStyleFromNotification(activeSbn.notification)
        if (messagingStyle != null) {
            val messages = messagingStyle.messages
            if (messages.isNotEmpty()) {
                val lastMessage = messages.last()
                val msgText = lastMessage.text?.toString()
                if (!msgText.isNullOrBlank()) {
                    text = msgText
                }
                val personName = lastMessage.person?.name?.toString()
                val conversationTitle = messagingStyle.conversationTitle?.toString()
                senderId = personName ?: conversationTitle
            }
        }

        // Fallback: If title or subtext looks like an Indian bank sender ID (e.g., "JM-UNIONB-T")
        if (senderId == null) {
            if (!subText.isNullOrBlank() && (subText.contains('-') || subText.length in 3..12)) {
                senderId = subText
            } else if (rawTitle.contains('-') || (rawTitle.length in 3..12 && rawTitle.all { it.isLetterOrDigit() || it == '-' })) {
                senderId = rawTitle
            }
        }

        // Audit fix P2: cap notification input size. InboxStyle extras and BIG_TEXT can be
        // arbitrarily large (a single notification carrying hundreds of lines); everything
        // downstream (SentenceScopedExtractor, Naive Bayes tokenization, regex passes,
        // raw-text storage) is linear in input length. A real bank SMS/notification never
        // exceeds a few hundred chars — 4000 is a generous ceiling that keeps worst-case
        // parsing bounded without clipping any legitimate transaction text.
        if (text.length > MAX_TEXT_CHARS) text = text.take(MAX_TEXT_CHARS)
        if (effectiveTitle.length > MAX_TITLE_CHARS) effectiveTitle = effectiveTitle.take(MAX_TITLE_CHARS)

        if (effectiveTitle.isBlank() && text.isBlank()) return
        val postTime = if (activeSbn.postTime > 0) activeSbn.postTime else System.currentTimeMillis()

        serviceScope.launch {
            com.cashbuddy.presentation.components.OrbStatusStore
                .setParsingActive(true)
            try {
                // Check if package is in user ignore list
                if (settingsRepository.isPackageIgnored(packageName)) return@launch

                // Verify notifications are enabled in settings
                val isEnabled = settingsRepository.getNotificationEnabled().firstOrNull() ?: true
                if (!isEnabled) return@launch

                // 1. Ingest into MessagePipeline (captures raw, classifies, applies policy, dedups, logs debug)
                val rawMessage = com.cashbuddy.core.prob.RawMessage(
                    id = "notif_${postTime}_${java.util.UUID.randomUUID().toString().substring(0, 8)}",
                    sourceType = com.cashbuddy.core.prob.SourceType.NOTIFICATION,
                    packageName = packageName,
                    senderId = senderId,
                    title = effectiveTitle,
                    text = text,
                    timestamp = postTime
                )

                val outcome = messagePipeline.ingest(rawMessage)
                if (outcome !is com.cashbuddy.core.prob.PipelineOutcome.Ignored) {
                    settingsRepository.setLastSyncTimestamp(postTime)
                }

                // 2. Training Data Pipeline: Record raw notification for banking apps or parsed transactions
                val source = sourceDetector.detect(packageName, if (effectiveTitle.isNotBlank()) "$effectiveTitle: $text" else text)
                if (source != com.cashbuddy.core.prob.NotificationSource.UNKNOWN || outcome !is com.cashbuddy.core.prob.PipelineOutcome.Ignored) {
                    val fullRawText = if (effectiveTitle.isNotBlank()) "$effectiveTitle: $text" else text
                    try {
                        trainingDataRepository.recordRawNotification(
                            rawText = fullRawText,
                            source = "notification",
                            sourceApp = packageName,
                            extractedAmount = when (outcome) {
                                is com.cashbuddy.core.prob.PipelineOutcome.Logged -> outcome.amount
                                is com.cashbuddy.core.prob.PipelineOutcome.PendingReview -> outcome.amount
                                else -> null
                            },
                            extractedType = null,
                            extractedMerchant = when (outcome) {
                                is com.cashbuddy.core.prob.PipelineOutcome.Logged -> outcome.merchant
                                is com.cashbuddy.core.prob.PipelineOutcome.PendingReview -> outcome.merchant
                                else -> null
                            },
                            timestamp = postTime
                        )
                    } catch (e: Throwable) {
                        Log.w(TAG, "Failed to record raw notification for training", e)
                    }
                }

                // 3. If PENDING, show local Review Alert
                if (outcome is com.cashbuddy.core.prob.PipelineOutcome.PendingReview) {
                    showReviewAlert(outcome.txId, outcome.amount, outcome.merchant)
                }

                // 4. Notify Assistant layer (Glance widget & persistent status) of new transaction
                if (outcome is com.cashbuddy.core.prob.PipelineOutcome.Logged ||
                    outcome is com.cashbuddy.core.prob.PipelineOutcome.PendingReview
                ) {
                    try {
                        val updateIntent = Intent("com.cashbuddy.ACTION_TRANSACTIONS_UPDATED").apply {
                            setPackage(applicationContext.packageName)
                        }
                        sendBroadcast(updateIntent)
                    } catch (e: Throwable) {
                        Log.w(TAG, "Failed sending transactions updated broadcast", e)
                    }
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to process notification from ${activeSbn.packageName}", e)
            } finally {
                com.cashbuddy.presentation.components.OrbStatusStore
                    .setParsingActive(false)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REVIEW_CHANNEL_ID,
                REVIEW_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts for transactions requiring review"
            }
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun showReviewAlert(
        transactionId: Long,
        amount: Double,
        merchant: String
    ) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        // Launch app directly into review flow
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_NAVIGATE_TO", "review_inbox")
            putExtra("EXTRA_TRANSACTION_ID", transactionId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            transactionId.toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formattedAmount = "₹" + if (amount == amount.toLong().toDouble()) {
            amount.toLong().toString()
        } else {
            String.format("%.2f", amount)
        }

        val notification = NotificationCompat
            .Builder(this, REVIEW_CHANNEL_ID)
            .setSmallIcon(
                com.cashbuddy.platform.GullaNotificationIcon
                    .smallIcon(com.cashbuddy.presentation.components.OrbMood.DOUBTFUL)
            ).setLargeIcon(
                com.cashbuddy.platform.GullaNotificationIcon
                    .largeIcon(com.cashbuddy.presentation.components.OrbMood.DOUBTFUL)
            ).setContentTitle("Transaction Review Required")
            .setContentText("$formattedAmount at $merchant needs your confirmation")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify((NOTIFICATION_ID_BASE + ((transactionId.hashCode() and 0x7FFFFFFF) % 100000)).toInt(), notification)
    }
}
