// NO-NETWORK
package com.cashbuddy.core.prob

import com.cashbuddy.core.CategoryEngine
import com.cashbuddy.core.MerchantLabels
import com.cashbuddy.debug.DebugLogger
import com.cashbuddy.domain.model.CategoryType
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.model.TransactionType
import com.cashbuddy.domain.repository.CategoryRepository
import com.cashbuddy.domain.repository.RawMessageRepository
import com.cashbuddy.domain.repository.SettingsRepository
import com.cashbuddy.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToLong

sealed interface PipelineOutcome {
    val outcomeName: String
    val resultingTxId: String? get() = null
    val mergeTargetId: String? get() = null

    data class Ignored(
        val rawId: String,
        val p: Double,
        val reason: String? = null
    ) : PipelineOutcome {
        override val outcomeName: String = "IGNORED"
    }

    data class PendingReview(
        val txId: Long,
        val p: Double,
        val amount: Double = 0.0,
        val merchant: String = ""
    ) : PipelineOutcome {
        override val outcomeName: String = "PENDING_REVIEW"
        override val resultingTxId: String = txId.toString()
    }

    data class Logged(
        val txId: Long,
        val p: Double,
        val amount: Double = 0.0,
        val merchant: String = ""
    ) : PipelineOutcome {
        override val outcomeName: String = "LOGGED"
        override val resultingTxId: String = txId.toString()
    }

    data class Merged(
        val txId: Long,
        val p: Double
    ) : PipelineOutcome {
        override val outcomeName: String = "MERGED"
        override val mergeTargetId: String = txId.toString()
    }

    data class DuplicateSkipped(
        val rawId: String
    ) : PipelineOutcome {
        override val outcomeName: String = "DUPLICATE_SKIPPED"
    }
}

class MessagePipeline(
    private val sourceDetector: SourceDetector,
    private val evidenceExtractor: EvidenceExtractor,
    private val classifier: ProbabilisticClassifier,
    private val policy: PolicyEngine,
    private val dedup: DedupEngine,
    private val accountRegistry: AccountRegistry,
    private val categoryEngine: CategoryEngine,
    private val transactionRepo: TransactionRepository,
    private val rawMessageRepo: RawMessageRepository,
    private val categoryRepo: CategoryRepository,
    private val debugLogger: DebugLogger? = null,
    private val recentStateRepository: RecentStateRepository? = null,
    private val settingsRepo: SettingsRepository? = null,
    private val budgetAlertScheduler: com.cashbuddy.core.budget.BudgetAlertScheduler? = null,
    private val recurringPatternRepo: com.cashbuddy.domain.repository.RecurringPatternRepository? = null,
    private val fraudDetector: com.cashbuddy.core.FraudDetector = com.cashbuddy.core.FraudDetector(transactionRepo, recurringPatternRepo),
    private val anomalyNotifier: com.cashbuddy.core.anomaly.AnomalyNotifier? = null,
    // C1: when provided, tx insert + raw_message audit-link commit in one driver-level transaction.
    // Tests construct the pipeline without it → fallback below replicates the exact old two-step write.
    private val ingestStore: com.cashbuddy.data.repository.TransactionIngestStore? = null,
    // Phase 3 Loop: when provided, unambiguous auto-outcomes feed the likelihood
    // self-calibration loop (see observeSignals).
    private val calibrator: Calibrator? = null,
    private val learnedTokenRepository: com.cashbuddy.domain.repository.LearnedTokenRepository? = null
) {
    companion object {
        /** Recurring-pattern amount tolerance: a tx matches a pattern if within ±10% of its amount. */
        const val RECURRENCE_AMOUNT_TOLERANCE_RATIO = 0.10

        /** Run [com.cashbuddy.core.analytics.RecurrenceDetector] after every N auto-confirmed inserts. */
        const val RECURRENCE_CHECK_EVERY_N_CONFIRMED = 10L
    }

    private val mutex = Mutex()
    private var confirmedInsertsSinceRecurrenceCheck = 0L

    suspend fun ingest(raw: RawMessage): PipelineOutcome =
        mutex.withLock {
            recentStateRepository?.recordRaw(raw.timestamp, raw.packageName)
            val logId = debugLogger?.captureRaw(raw, raw.sourceType.name, raw.packageName, raw.senderId) ?: ""
            try {
                // 1. Audit trail
                rawMessageRepo.insert(raw)

                // 2. Source detection
                val source = sourceDetector.detect(raw.packageName ?: raw.senderId ?: "", raw.text)
                val fullText = if (raw.title.isNotBlank()) "${raw.title} ${raw.text}" else raw.text

                // 3. Fast qualification-first classification:
                // Evaluates the trained statistical text gate first on rawText (ZERO regexes, microseconds).
                // If non-financial noise (p < 0.30), drops early without running EvidenceExtractor, regex amount,
                // or merchant resolution.
                val classification = classifier.classifyRaw(raw, fullText, source)
                val evidence = classification.evidence

                // 4.1 Recurring Pattern Check (T6 / AC-2)
                // The recurring match participates in the policy decision directly (see the
                // AUTO_LOG branch below) — we no longer hardcode-override pTransaction to 0.95,
                // which silently bypassed the probabilistic classifier's actual verdict.
                var isRecurringMatch = false
                if (classification.merchant != null && classification.amount != null && classification.amount > 0.0) {
                    val amountPaise = (classification.amount * 100.0).roundToLong()
                    val candidatePatterns = recurringPatternRepo?.findByMerchant(classification.merchant) ?: emptyList()
                    val pattern = candidatePatterns.firstOrNull { p ->
                        if (p.amountPaise == amountPaise) {
                            true
                        } else {
                            val patAmount = p.amountPaise / 100.0
                            patAmount > 0.0 && (kotlin.math.abs(classification.amount - patAmount) / patAmount) <= RECURRENCE_AMOUNT_TOLERANCE_RATIO
                        }
                    }
                    if (pattern != null) {
                        isRecurringMatch = true
                    }
                }

                debugLogger?.recordClassification(
                    logId = logId,
                    detectedSource = source.name,
                    evidence = evidence,
                    pTransaction = classification.pTransaction,
                    contributions = classification.contributions,
                    fieldConfidences = classification.fieldConfidences
                )

                // 5. Policy decision
                val maxAutoConfirm = settingsRepo?.getAutoConfirmThreshold()?.firstOrNull() ?: PolicyEngine.HUMAN_IN_THE_LOOP_MAX_AMOUNT
                val action = if (raw.sourceType == SourceType.SCREENSHOT) {
                    // Rule 6: Screenshot OCR receipts must always be routed to Review Inbox (PENDING)
                    if (classification.pTransaction >= 0.30) PolicyEngine.Action.LOG_AND_FLAG else PolicyEngine.Action.IGNORE
                } else if (isRecurringMatch && (classification.amount ?: 0.0) < maxAutoConfirm) {
                    PolicyEngine.Action.AUTO_LOG
                } else {
                    policy.action(
                        p = classification.pTransaction,
                        hasAccount = classification.accountLast4 != null,
                        amount = classification.amount ?: 0.0,
                        maxAutoConfirmAmount = maxAutoConfirm
                    )
                }
                debugLogger?.recordPolicy(logId, action.name)

                val outcome: PipelineOutcome = when (action) {
                    PolicyEngine.Action.IGNORE -> {
                        // Auto-label calibrator only (never poison learnedTokenRepository with
                        // unreviewed automatic drops — explicit user rejects in Review Inbox
                        // record negative tokens with real ground truth).
                        observeSignals(classification.contributions, wasCorrect = true, wasPositive = false)

                        PipelineOutcome.Ignored(raw.id, classification.pTransaction)
                    }

                    PolicyEngine.Action.ASK_USER,
                    PolicyEngine.Action.LOG_AND_FLAG,
                    PolicyEngine.Action.AUTO_LOG -> {
                        val amount = classification.amount ?: 0.0
                        if (amount <= 0.0) {
                            PipelineOutcome.Ignored(raw.id, classification.pTransaction, "Zero or unparsed amount")
                        } else {
                            // 6. Dedup against recent 5-min window (or 24-hour window if UTR present)
                            val now = raw.timestamp
                            val utr = classification.utr
                            val windowMs = if (utr != null) 24 * 60 * 60 * 1000L else DedupEngine.WINDOW_MS
                            val recentTxs = transactionRepo.getByDateRange(now - windowMs, now + windowMs).firstOrNull() ?: emptyList()
                            val candidates = recentTxs.map {
                                val candidateUtr = it.utr
                                    ?: evidenceExtractor.extractUtr(it.rawText)
                                    ?: (if (it.notes != null) evidenceExtractor.extractUtr(it.notes) else null)
                                DedupEngine.ExistingCandidate(
                                    id = it.id,
                                    amount = it.amount,
                                    merchant = it.merchant,
                                    accountLast4 = it.sourceApp,
                                    pTransaction = it.confidence.toDouble(),
                                    timestamp = it.timestamp,
                                    utr = candidateUtr
                                )
                            }

                            val dedupDecision = dedup.resolve(
                                newTx = DedupEngine.DedupInput(
                                    amount = amount,
                                    merchant = classification.merchant,
                                    accountLast4 = classification.accountLast4,
                                    pTransaction = classification.pTransaction,
                                    timestamp = raw.timestamp,
                                    utr = utr
                                ),
                                existing = candidates
                            )

                            when (dedupDecision) {
                                is DedupEngine.Decision.Insert -> {
                                    // 7. Account resolution: Only user-created accounts (and seeded Primary) exist.
                                    // Match by last-4 if a user account owns it; otherwise assign to Primary.
                                    val activeAccounts = accountRegistry.getActiveAccounts()
                                    val matchedByLast4 = classification.accountLast4?.let { last4 ->
                                        activeAccounts.find { it.number?.takeLast(4) == last4 }
                                    }
                                    val accountId = matchedByLast4?.id ?: accountRegistry.resolvePrimaryAccountId(activeAccounts)

                                    // 8. Categorization via User DB Rules -> VPA Grammar -> Context Prior
                                    val categoryMatch = categoryEngine.getCategory(
                                        rawMerchant = classification.merchant,
                                        timestamp = raw.timestamp,
                                        amount = amount
                                    )
                                    val allCategories = categoryRepo.getAll().firstOrNull() ?: emptyList()
                                    val matchedCategory = allCategories.find {
                                        it.name.equals(categoryMatch.category, ignoreCase = true)
                                    } ?: if (classification.type == TransactionType.CREDIT) {
                                        allCategories.find { it.type == CategoryType.INCOME }
                                            ?: allCategories.firstOrNull()
                                    } else {
                                        allCategories.firstOrNull()
                                    }
                                    val categoryId = matchedCategory?.id ?: 1L

                                    // Strict Human-in-the-Loop Gate:
                                    // Both transaction confidence (PolicyEngine) AND category confidence must be >= 0.85
                                    // to bypass the Review Inbox and auto-log directly as CONFIRMED.
                                    val isCategoryKnownOrConfirmed = categoryMatch.confidence >= 0.85f && categoryMatch.category != "Unknown"
                                    val isPolicyAutoLog = action == PolicyEngine.Action.AUTO_LOG
                                    // Non-negotiable #6: an undetectable direction (no debit/credit verb)
                                    // is a human-in-the-loop case — never auto-confirm a guessed type.
                                    val isTypeUncertain = classification.type == null

                                    val candidateMerchant = classification.merchant ?: MerchantLabels.UNKNOWN_MERCHANT
                                    val anomaly = fraudDetector.checkAnomaly(
                                        merchant = candidateMerchant,
                                        amount = amount,
                                        timestamp = raw.timestamp
                                    )
                                    val isAnomalous = anomaly.isAnomalous
                                    val note = if (isAnomalous) formatAnomalyNote(anomaly.score, anomaly.median, anomaly.mad) else null

                                    val finalStatus = if ((isPolicyAutoLog && (isCategoryKnownOrConfirmed || isRecurringMatch)) && !isAnomalous && !isTypeUncertain) {
                                        TransactionStatus.CONFIRMED
                                    } else {
                                        TransactionStatus.PENDING
                                    }

                                    val tx = Transaction(
                                        id = 0L,
                                        accountId = accountId,
                                        categoryId = categoryId,
                                        amount = amount,
                                        type = classification.type ?: TransactionType.DEBIT,
                                        status = finalStatus,
                                        rawText = fullText,
                                        sourceApp = raw.packageName ?: raw.senderId ?: "unknown",
                                        merchant = candidateMerchant,
                                        confidence = classification.pTransaction.toFloat(),
                                        notes = note,
                                        timestamp = raw.timestamp,
                                        createdAt = raw.timestamp,
                                        updatedAt = raw.timestamp,
                                        paymentMethod = paymentMethodFor(source),
                                        isLoanGiven = false
                                    )

                                    val insertedId = if (ingestStore != null) {
                                        // C1: tx insert + raw_message audit-link commit atomically
                                        // (single driver-level transaction). recentState below stays
                                        // outside — it is in-memory cache state, not DB source of truth.
                                        ingestStore.insertAndLink(raw.id, tx)
                                    } else {
                                        // Legacy fallback (pre-C1 behavior, used by unit tests that
                                        // construct the pipeline without the store).
                                        val insertedId = transactionRepo.insert(tx)
                                        rawMessageRepo.updateResultingTx(raw.id, insertedId.toString())
                                        insertedId
                                    }
                                    recentStateRepository?.record(
                                        RecentTx(
                                            amount = amount,
                                            merchant = tx.merchant,
                                            sourcePackage = raw.packageName,
                                            timestamp = raw.timestamp
                                        )
                                    )

                                    if (isAnomalous) {
                                        try {
                                            anomalyNotifier?.sendAnomalyAlert(insertedId, tx.amount, tx.merchant)
                                        } catch (_: Throwable) {
                                            // Non-blocking best-effort anomaly alert
                                        }
                                    }

                                    try {
                                        budgetAlertScheduler?.checkAndAlert(raw.timestamp)
                                    } catch (_: Throwable) {
                                        // Non-blocking best-effort alert check
                                    }

                                    if (finalStatus == TransactionStatus.CONFIRMED) {
                                        // Auto-label: pipeline + category gate auto-confirmed this
                                        // transaction → true positives for present signals.
                                        observeSignals(classification.contributions, wasCorrect = true, wasPositive = true)
                                        if (fullText.isNotBlank()) {
                                            val confirmedTokens = Tokenizer.tokenize(fullText)
                                            if (confirmedTokens.isNotEmpty()) {
                                                learnedTokenRepository?.record(isTransaction = true, tokens = confirmedTokens, rawId = raw.id)
                                            }
                                        }
                                        if (recurringPatternRepo != null) {
                                            try {
                                                // Counter-based cadence (replaces the fragile
                                                // `totalCount % 10 == 0` check, which skipped runs
                                                // whenever deletes/skipped inserts broke the exact
                                                // multiple): run detection every N confirmed inserts.
                                                confirmedInsertsSinceRecurrenceCheck++
                                                if (confirmedInsertsSinceRecurrenceCheck >= RECURRENCE_CHECK_EVERY_N_CONFIRMED) {
                                                    confirmedInsertsSinceRecurrenceCheck = 0
                                                    val totalCount = transactionRepo.getCount().firstOrNull() ?: 0L
                                                    if (totalCount > 0) {
                                                        val windowStart = raw.timestamp - com.cashbuddy.core.analytics.RecurrenceDetector.WINDOW_MS
                                                        val windowTxs = transactionRepo.getByDateRange(windowStart, raw.timestamp).firstOrNull() ?: emptyList()
                                                        val detected = com.cashbuddy.core.analytics.RecurrenceDetector
                                                            .detect(windowTxs, raw.timestamp)
                                                        recurringPatternRepo.upsertAll(detected)
                                                    }
                                                }
                                            } catch (_: Throwable) {
                                                // Non-blocking recurrence detection
                                            }
                                        }
                                        PipelineOutcome.Logged(insertedId, classification.pTransaction, amount, tx.merchant)
                                    } else {
                                        PipelineOutcome.PendingReview(insertedId, classification.pTransaction, amount, tx.merchant)
                                    }
                                }

                                is DedupEngine.Decision.Merge -> {
                                    val existing = recentTxs.find { it.id == dedupDecision.existingId }
                                    if (existing != null) {
                                        val newStatus = if (dedupDecision.upgradedFields.clearReview) {
                                            TransactionStatus.CONFIRMED
                                        } else {
                                            existing.status
                                        }
                                        if (newStatus == TransactionStatus.CONFIRMED) {
                                            // Auto-label: dedup auto-confirmed the merge → true positives.
                                            observeSignals(classification.contributions, wasCorrect = true, wasPositive = true)
                                            if (fullText.isNotBlank()) {
                                                val confirmedTokens = Tokenizer.tokenize(fullText)
                                                if (confirmedTokens.isNotEmpty()) {
                                                    learnedTokenRepository?.record(isTransaction = true, tokens = confirmedTokens, rawId = raw.id)
                                                }
                                            }
                                        }
                                        val upgradedAccount = classification.accountLast4?.let {
                                            accountRegistry.findOrCreate(it, classification.bankHint)
                                        } ?: existing.accountId

                                        val upgradedMerchant = dedupDecision.upgradedFields.merchant ?: existing.merchant
                                        val combinedRawText = if (existing.rawText.contains(fullText)) existing.rawText else "${existing.rawText}\n---\n$fullText"

                                        transactionRepo.update(
                                            existing.copy(
                                                accountId = upgradedAccount,
                                                merchant = upgradedMerchant,
                                                status = newStatus,
                                                confidence = maxOf(existing.confidence, classification.pTransaction.toFloat()),
                                                rawText = combinedRawText,
                                                updatedAt = raw.timestamp
                                            )
                                        )
                                        rawMessageRepo.updateResultingTx(raw.id, dedupDecision.existingId.toString())
                                    }
                                    PipelineOutcome.Merged(dedupDecision.existingId, classification.pTransaction)
                                }

                                is DedupEngine.Decision.Skip -> {
                                    PipelineOutcome.DuplicateSkipped(raw.id)
                                }
                            }
                        }
                    }
                }

                debugLogger?.recordOutcome(
                    logId = logId,
                    outcome = outcome.outcomeName,
                    txId = outcome.resultingTxId,
                    mergeTarget = outcome.mergeTargetId,
                    error = if (outcome is PipelineOutcome.Ignored) outcome.reason else null,
                    rawText = raw.text
                )
                return outcome
            } catch (t: Throwable) {
                debugLogger?.recordOutcome(
                    logId = logId,
                    outcome = "ERROR",
                    txId = null,
                    mergeTarget = null,
                    error = t.message,
                    rawText = raw.text
                )
                throw t
            }
        }

    /**
     * Derives the payment-method label from the detected source instead of
     * hardcoding "UPI" for every transaction. Bank-rail messages (NEFT/RTGS/IMPS
     * content signals → SourceDetector.BANK) get an honest "Bank Transfer" label;
     * UPI-centric sources keep the "UPI" default, which the UI suppresses.
     */
    private fun paymentMethodFor(source: NotificationSource): String =
        when (source) {
            NotificationSource.BANK -> "Bank Transfer"
            NotificationSource.UPI_APP,
            NotificationSource.MERCHANT_APP,
            NotificationSource.UNKNOWN -> "UPI"
        }

    private fun format2Decimals(v: Double): String {
        val isNegative = v < 0
        val absVal = kotlin.math.abs(v)
        val scaled = kotlin.math.round(absVal * 100.0).toLong()
        val whole = scaled / 100
        val fraction = scaled % 100
        val prefix = if (isNegative) "-" else ""
        val fracStr = if (fraction < 10) "0$fraction" else "$fraction"
        return "$prefix$whole.$fracStr"
    }

    private fun formatAnomalyNote(
        score: Double,
        median: Double,
        mad: Double
    ): String {
        return "anomaly_score=${format2Decimals(score)} median=${format2Decimals(median)} mad=${format2Decimals(mad)}"
    }

    /**
     * Phase 3 Loop — self-calibration. Only AUTO-outcomes are observed here because
     * they carry unambiguous ground truth:
     *  - policy IGNORE → classified (and presumed correctly dropped) as a
     *    non-transaction → true negatives for every present signal;
     *  - auto-confirmed insert / auto-confirmed dedup merge → true positives.
     * Ambiguous outcomes (PENDING_REVIEW, zero-amount parse failures, duplicate
     * skips) are intentionally NOT observed here — those get labeled later by the
     * user's confirm/reject via ConfirmTransactionUseCase / RejectTransactionUseCase.
     */
    private suspend fun observeSignals(
        contributions: List<Contribution>,
        wasCorrect: Boolean,
        wasPositive: Boolean
    ) {
        val cal = calibrator ?: return
        for (contribution in contributions) {
            try {
                cal.observe(contribution.signal, wasCorrect = wasCorrect, wasPositive = wasPositive)
            } catch (_: Throwable) {
                // Non-blocking best-effort calibration feedback
            }
        }
    }
}
