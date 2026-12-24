package com.cashbuddy.screenshot

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.cashbuddy.domain.model.Transaction
import com.cashbuddy.domain.model.TransactionStatus
import com.cashbuddy.domain.repository.CategoryRepository
import com.cashbuddy.domain.repository.TrainingDataRepository
import com.cashbuddy.domain.repository.TransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import java.io.FileOutputStream

class ScreenshotHandler(
    private val context: Context
) : KoinComponent {
    private val transactionRepository: TransactionRepository by inject()
    private val categoryRepository: CategoryRepository by inject()
    private val trainingDataRepository: TrainingDataRepository by inject()
    private val pipeline: com.cashbuddy.core.prob.MessagePipeline by inject()
    private val ocrEngine: com.cashbuddy.ocr.OcrEngine by inject()
    private val screenshotParserEngine: com.cashbuddy.core.ScreenshotParserEngine by inject()
    private val parser by lazy { ScreenshotParser(ocrEngine, screenshotParserEngine) }

    companion object {
        private const val TAG = "ScreenshotHandler"
    }

    /**
     * CRITICAL for Samsung/OEM devices: Immediately copy shared image stream to app cache
     * synchronously during intent handling before content URI access expires.
     */
    @android.annotation.SuppressLint("Recycle")
    fun copyUriToCache(uri: Uri): File? {
        if (uri.scheme != android.content.ContentResolver.SCHEME_CONTENT) {
            Log.w(TAG, "Rejected non-content screenshot URI scheme: ${uri.scheme}")
            return null
        }
        val cacheFolder = File(context.cacheDir, "screenshots").apply { mkdirs() }
        val destFile = File(cacheFolder, "screenshot_${System.currentTimeMillis()}_${(1000..9999).random()}.jpg")
        var delayMs = 150L

        repeat(5) { attempt ->
            try {
                val input = context.contentResolver.openInputStream(uri)
                if (input != null) {
                    input.use { inStream ->
                        FileOutputStream(destFile).use { output ->
                            inStream.copyTo(output)
                        }
                    }
                }
                if (destFile.exists() && destFile.length() > 0) {
                    Log.d(TAG, "Cached screenshot: ${destFile.name} (${destFile.length()} bytes)")
                    return destFile
                }
            } catch (e: Throwable) {
                if (attempt == 4) {
                    Log.e(TAG, "Failed to cache screenshot URI: $uri", e)
                }
            }
            try {
                Thread.sleep(delayMs)
            } catch (_: InterruptedException) {
            }
            delayMs *= 2
        }
        return null
    }

    /**
     * Process list of cached screenshot files, run OCR, deduplicate, and record into Unified Ledger.
     * Returns the list of newly created transaction IDs.
     */
    suspend fun processScreenshots(files: List<File>): List<Long> =
        withContext(Dispatchers.IO) {
            val createdIds = mutableListOf<Long>()
            Log.i(TAG, "Processing ${files.size} screenshot(s)")

            for (file in files) {
                try {
                    val parsed = parser.parseImageFile(file)
                    if (parsed == null) {
                        Log.w(TAG, "Could not parse screenshot: ${file.name}")
                        file.delete()
                        continue
                    }

                    val timestamp = System.currentTimeMillis()
                    val fullStructuredText = when {
                        parsed.isTypeAmbiguous -> "UPI Receipt ₹${parsed.amount} ${parsed.merchant}. ${parsed.rawText}"
                        parsed.transactionType == com.cashbuddy.core.TransactionType.CREDIT ->
                            "Received ₹${parsed.amount} from ${parsed.merchant}. Credited to account. ${parsed.rawText}"
                        else ->
                            "Paid ₹${parsed.amount} to ${parsed.merchant}. ${parsed.rawText}"
                    }
                    val rawMessage = com.cashbuddy.core.prob.RawMessage(
                        id = "scr_${timestamp}_${(1000..9999).random()}",
                        sourceType = com.cashbuddy.core.prob.SourceType.SCREENSHOT,
                        packageName = parsed.appName?.lowercase()?.replace(" ", "") ?: "screenshot",
                        senderId = null,
                        title = parsed.appName ?: "Screenshot",
                        text = fullStructuredText,
                        timestamp = timestamp,
                        imagePath = file.absolutePath
                    )

                    val outcome = pipeline.ingest(rawMessage)

                    try {
                        trainingDataRepository.recordRawNotification(
                            rawText = parsed.rawText,
                            source = "screenshot",
                            sourceApp = parsed.appName ?: "screenshot",
                            extractedAmount = parsed.amount,
                            extractedType = parsed.transactionType.name,
                            extractedMerchant = parsed.merchant,
                            timestamp = timestamp
                        )
                    } catch (e: Throwable) {
                        Log.w(TAG, "Failed to record training data", e)
                    }

                    when (outcome) {
                        is com.cashbuddy.core.prob.PipelineOutcome.Logged -> {
                            createdIds.add(outcome.txId)
                            Log.i(TAG, "Screenshot logged: txId=${outcome.txId}")
                        }
                        is com.cashbuddy.core.prob.PipelineOutcome.PendingReview -> {
                            createdIds.add(outcome.txId)
                            Log.i(TAG, "Screenshot flagged for review: txId=${outcome.txId}")
                        }
                        is com.cashbuddy.core.prob.PipelineOutcome.Merged -> {
                            createdIds.add(outcome.txId)
                            Log.i(TAG, "Screenshot merged with existing transaction: txId=${outcome.txId}")
                        }
                        is com.cashbuddy.core.prob.PipelineOutcome.DuplicateSkipped -> {
                            Log.i(TAG, "Screenshot duplicate skipped: rawId=${outcome.rawId}")
                        }
                        else -> {
                            Log.i(TAG, "Screenshot outcome: $outcome. Checking fallback.")
                            if (parsed.amount > 0.0 && parsed.merchant.isNotBlank() && parsed.merchant != "UPI Merchant") {
                                // Check deduplication before fallback insertion
                                val utr = parsed.utrOrRef
                                val recentTxs = transactionRepository.getByDateRange(timestamp - (24 * 60 * 60 * 1000L), timestamp + (24 * 60 * 60 * 1000L)).firstOrNull() ?: emptyList()
                                val existingMatch = if (!utr.isNullOrBlank()) {
                                    recentTxs.find { it.rawText.contains(utr, ignoreCase = true) }
                                } else {
                                    recentTxs.find {
                                        kotlin.math.abs(it.amount - parsed.amount) < 0.01 &&
                                            (it.merchant.contains(parsed.merchant, ignoreCase = true) || parsed.merchant.contains(it.merchant, ignoreCase = true))
                                    }
                                }

                                if (existingMatch != null) {
                                    Log.i(TAG, "Fallback deduplication found existing transaction txId=${existingMatch.id}. Merging.")
                                    val combinedNotes = existingMatch.notes ?: "Captured via Screenshot (${parsed.appName ?: "UPI"})"
                                    transactionRepository.update(
                                        existingMatch.copy(
                                            merchant = if (parsed.merchant.length > existingMatch.merchant.length) parsed.merchant else existingMatch.merchant,
                                            notes = combinedNotes,
                                            updatedAt = timestamp
                                        )
                                    )
                                    createdIds.add(existingMatch.id)
                                } else {
                                    val allCategories = categoryRepository.getAll().firstOrNull() ?: emptyList()
                                    val categoryId = allCategories.find { it.name.equals(parsed.category, ignoreCase = true) }?.id ?: 1L
                                    val domainTxType = when (parsed.transactionType) {
                                        com.cashbuddy.core.TransactionType.DEBIT -> com.cashbuddy.domain.model.TransactionType.DEBIT
                                        com.cashbuddy.core.TransactionType.CREDIT -> com.cashbuddy.domain.model.TransactionType.CREDIT
                                    }
                                    val tx = Transaction(
                                        accountId = 1L,
                                        categoryId = categoryId,
                                        amount = parsed.amount,
                                        type = domainTxType,
                                        timestamp = timestamp,
                                        merchant = parsed.merchant,
                                        notes = "Captured via Screenshot (${parsed.appName ?: "UPI"})",
                                        status = TransactionStatus.PENDING,
                                        confidence = parsed.confidence,
                                        sourceApp = parsed.appName ?: "screenshot",
                                        rawText = parsed.rawText
                                    )
                                    val insertedId = transactionRepository.insert(tx)
                                    createdIds.add(insertedId)
                                }
                            }
                        }
                    }
                } catch (e: Throwable) {
                    Log.e(TAG, "Failed to process screenshot: ${file.name}", e)
                } finally {
                    file.delete()
                }
            }

            if (createdIds.isNotEmpty()) {
                try {
                    context.sendBroadcast(
                        Intent("com.cashbuddy.ACTION_TRANSACTIONS_UPDATED").setPackage(context.packageName)
                    )
                } catch (e: Throwable) {
                    Log.w(TAG, "Failed sending transactions updated broadcast", e)
                }
            }

            Log.i(TAG, "Screenshot processing complete: ${createdIds.size} transaction(s) created")
            createdIds
        }
}
