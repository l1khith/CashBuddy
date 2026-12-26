package com.cashbuddy.core

import com.cashbuddy.core.prob.EvidenceExtractor
import com.cashbuddy.core.prob.NoOpCalibrator
import com.cashbuddy.core.prob.PolicyEngine
import com.cashbuddy.core.prob.ProbabilisticClassifier
import com.cashbuddy.core.prob.RawMessage
import com.cashbuddy.core.prob.SourceDetector
import com.cashbuddy.core.prob.SourceType
import com.cashbuddy.core.prob.gate.GateModelProvider
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Direct CSV-to-Algorithm evaluator that runs the production Kotlin parsing pipeline
 * (GateModelProvider + SourceDetector + EvidenceExtractor + ProbabilisticClassifier + PolicyEngine)
 * against any labeled CSV file on disk and writes a row-by-row comparison report.
 *
 * Usage:
 *   ./gradlew :shared:testAndroidHostTest --tests "com.cashbuddy.core.CsvEvaluationTest"
 *   ./gradlew :shared:testAndroidHostTest --tests "com.cashbuddy.core.CsvEvaluationTest" -DcsvPath="path/to/your.csv"
 */
class CsvEvaluationTest {
    data class CsvRow(
        val id: String,
        val sourceType: SourceType,
        val packageName: String?,
        val senderId: String?,
        val text: String,
        val expectedRaw: String,
        val expectedIsTx: Boolean,
        val expectedAmount: Double?,
        val expectedType: String?,
        val expectedMerchant: String?,
        val expectedAccount: String?
    )

    private fun findRepoRoot(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").exists()) {
                return dir
            }
            dir = dir.parentFile
        }
        return File("").absoluteFile
    }

    private fun parseCsvRecords(content: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < content.length) {
            val ch = content[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < content.length && content[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\r' -> {
                        // ignore CR
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        if (currentRow.any { it.isNotBlank() }) {
                            records.add(currentRow.toList())
                        }
                        currentRow.clear()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            if (currentRow.any { it.isNotBlank() }) {
                records.add(currentRow.toList())
            }
        }
        return records
    }

    private fun parseExpectedIsTx(label: String): Boolean? {
        return when (label.trim().uppercase()) {
            "AUTO_LOG", "LOG_AND_FLAG", "REVIEW", "PENDING_REVIEW", "LOGGED", "MERGED",
            "RIGHT", "TRUE", "1", "YES", "TX", "TRANSACTION", "VALID", "PASS" -> true
            "IGNORE", "IGNORED", "WRONG", "FALSE", "0", "NO", "NON_TX", "SPAM", "PROMO", "OTP", "FAIL" -> false
            else -> null
        }
    }

    private fun loadCsv(file: File): List<CsvRow> {
        val records = parseCsvRecords(file.readText(Charsets.UTF_8))
        if (records.isEmpty()) return emptyList()

        val header = records.first().map { it.trim().lowercase().removePrefix("\uFEFF") }

        fun col(
            row: List<String>,
            vararg names: String
        ): String {
            for (name in names) {
                val idx = header.indexOf(name)
                if (idx >= 0 && idx < row.size) return row[idx].trim()
            }
            return ""
        }

        val rows = mutableListOf<CsvRow>()
        for ((index, row) in records.drop(1).withIndex()) {
            val text = col(row, "text", "raw_text", "message", "body")
            if (text.isBlank() || text.contains("[REDACTED")) continue

            val labelStr = col(
                row,
                "ground_truth_action",
                "ground_truth",
                "expected_action",
                "expected",
                "label",
                "is_transaction",
                "right_or_wrong",
                "status",
                "outcome",
                "old_outcome"
            )
            val expectedIsTx = parseExpectedIsTx(labelStr) ?: continue

            val id = col(row, "id", "timestamp").ifBlank { (index + 1).toString() }
            val srcStr = col(row, "source_type", "source")
            val sourceType = if (srcStr.equals("SMS", ignoreCase = true)) SourceType.SMS else SourceType.NOTIFICATION
            val pkg = col(row, "package_name", "package").ifBlank { null }
            val sender = col(row, "sender_id", "sender").ifBlank { null }
            val expAmt = col(row, "expected_amount", "amount").toDoubleOrNull()
            val expType = col(row, "expected_type", "type").ifBlank { null }
            val expMerchant = col(row, "expected_merchant", "merchant").ifBlank { null }
            val expAccount = col(row, "expected_account", "account").ifBlank { null }

            rows.add(
                CsvRow(
                    id = id,
                    sourceType = sourceType,
                    packageName = pkg,
                    senderId = sender,
                    text = text,
                    expectedRaw = labelStr,
                    expectedIsTx = expectedIsTx,
                    expectedAmount = expAmt,
                    expectedType = expType,
                    expectedMerchant = expMerchant,
                    expectedAccount = expAccount
                )
            )
        }
        return rows
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\n", " ").replace("\r", "")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    @Test
    fun evaluateCsvAgainstProductionAlgorithm() =
        runBlocking {
            val repoRoot = findRepoRoot()
            val csvPathProp = System.getProperty("csvPath")?.takeIf { it.isNotBlank() }
            val csvFile = if (csvPathProp != null) {
                val f = File(csvPathProp)
                if (f.isAbsolute) f else File(repoRoot, csvPathProp)
            } else {
                File(repoRoot, "docs/accuracy/labelled_v1.csv")
            }

            assertTrue(csvFile.exists(), "CSV file not found at: ${csvFile.absolutePath}")

            val composeFilesDir = File(repoRoot, "shared/src/commonMain/composeResources")
            val gateProvider = GateModelProvider { relPath ->
                File(composeFilesDir, relPath).readBytes()
            }
            val loadedGate = gateProvider.model()
            assertNotNull(loadedGate, "Failed to load production gate model: ${gateProvider.failureReason()}")

            val sourceDetector = SourceDetector()
            val evidenceExtractor = EvidenceExtractor()
            val classifier = ProbabilisticClassifier(
                calibrator = NoOpCalibrator,
                evidenceExtractor = evidenceExtractor,
                gateModelProvider = gateProvider
            )
            val policy = PolicyEngine()

            val rows = loadCsv(csvFile)
            assertTrue(rows.isNotEmpty(), "No valid labeled rows found in ${csvFile.absolutePath}")

            var tp = 0
            var fp = 0
            var fn = 0
            var tn = 0

            var amountChecked = 0
            var amountMatched = 0
            var typeChecked = 0
            var typeMatched = 0
            var merchantChecked = 0
            var merchantMatched = 0
            var accountChecked = 0
            var accountMatched = 0

            val diffLines = mutableListOf(
                "id,expected_label,expected_is_tx,predicted_action,predicted_is_tx,p_transaction,match_status,expected_amount,predicted_amount,expected_type,predicted_type,expected_merchant,predicted_merchant,expected_account,predicted_account,raw_text"
            )

            for (row in rows) {
                val raw = RawMessage(
                    id = "csv-${row.id}",
                    sourceType = row.sourceType,
                    packageName = row.packageName,
                    senderId = row.senderId,
                    title = row.senderId ?: row.packageName ?: "",
                    text = row.text,
                    timestamp = 1727600000000L
                )

                val source = sourceDetector.detect(row.packageName ?: row.senderId ?: "", row.text)
                val evidence = evidenceExtractor.extract(raw, source)
                val classification = classifier.classifySuspending(
                    evidence = evidence,
                    rawText = row.text,
                    source = source,
                    packageName = row.packageName
                )
                val predictedAction = policy.action(
                    p = classification.pTransaction,
                    hasAccount = classification.accountLast4 != null,
                    amount = classification.amount ?: 0.0
                )
                val predictedIsTx = predictedAction != PolicyEngine.Action.IGNORE

                val matchStatus = when {
                    row.expectedIsTx && predictedIsTx -> {
                        tp++
                        "MATCH_TP"
                    }
                    !row.expectedIsTx && !predictedIsTx -> {
                        tn++
                        "MATCH_TN"
                    }
                    !row.expectedIsTx && predictedIsTx -> {
                        fp++
                        "FALSE_POSITIVE"
                    }
                    else -> {
                        fn++
                        "FALSE_NEGATIVE"
                    }
                }

                if (row.expectedIsTx && predictedIsTx) {
                    row.expectedAmount?.let { exp ->
                        amountChecked++
                        if (classification.amount != null && abs(classification.amount - exp) < 0.01) amountMatched++
                    }
                    row.expectedType?.let { exp ->
                        typeChecked++
                        if (classification.type?.name.equals(exp, ignoreCase = true)) typeMatched++
                    }
                    row.expectedMerchant?.let { exp ->
                        merchantChecked++
                        if (classification.merchant?.equals(exp, ignoreCase = true) == true) merchantMatched++
                    }
                    row.expectedAccount?.let { exp ->
                        accountChecked++
                        if (classification.accountLast4 == exp) accountMatched++
                    }
                }

                diffLines.add(
                    listOf(
                        csvEscape(row.id),
                        csvEscape(row.expectedRaw),
                        row.expectedIsTx.toString(),
                        predictedAction.name,
                        predictedIsTx.toString(),
                        "%.4f".format(classification.pTransaction),
                        matchStatus,
                        row.expectedAmount?.toString() ?: "",
                        classification.amount?.toString() ?: "",
                        row.expectedType ?: "",
                        classification.type?.name ?: "",
                        csvEscape(row.expectedMerchant ?: ""),
                        csvEscape(classification.merchant ?: ""),
                        row.expectedAccount ?: "",
                        classification.accountLast4 ?: "",
                        csvEscape(row.text)
                    ).joinToString(",")
                )
            }

            val reportsDir = File(repoRoot, "build/reports").apply { mkdirs() }
            val diffFile = File(reportsDir, "csv_comparison_diff.csv")
            diffFile.writeText(diffLines.joinToString("\n"), Charsets.UTF_8)

            val total = rows.size
            val accuracy = (tp + tn).toDouble() / total
            val precision = if (tp + fp > 0) tp.toDouble() / (tp + fp) else 1.0
            val recall = if (tp + fn > 0) tp.toDouble() / (tp + fn) else 1.0
            val f1 = if (precision + recall > 0) 2.0 * precision * recall / (precision + recall) else 0.0

            println("==========================================================")
            println("CSV ALGORITHM COMPARISON REPORT")
            println("CSV Input : ${csvFile.absolutePath}")
            println("Gate Model: ${loadedGate.weights.modelVersion} (degraded=${loadedGate.degradedReason})")
            println("Total Rows: $total | TP=$tp, TN=$tn, FP=$fp, FN=$fn")
            println("Accuracy  : ${"%.2f".format(accuracy * 100)}%")
            println("Precision : ${"%.2f".format(precision * 100)}%")
            println("Recall    : ${"%.2f".format(recall * 100)}%")
            println("F1-Score  : ${"%.2f".format(f1 * 100)}%")
            if (amountChecked > 0) println("Amount    : $amountMatched / $amountChecked")
            if (typeChecked > 0) println("Type      : $typeMatched / $typeChecked")
            if (merchantChecked > 0) println("Merchant  : $merchantMatched / $merchantChecked")
            if (accountChecked > 0) println("Account   : $accountMatched / $accountChecked")
            println("Diff CSV  : ${diffFile.absolutePath}")
            println("==========================================================")
        }
}
