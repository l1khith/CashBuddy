// NO-NETWORK
package com.cashbuddy.platform

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

private const val UX_LOG_FILE_NAME = "ux_friction.log"

// Safe disk-guard ceiling only (never auto-deletes earlier journey).
private const val UX_LOG_MAX_BYTES = 10L * 1024L * 1024L
private val uxLogWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private val uxLogLock = Any()

@Volatile
private var uxLogLimitReached = false

private fun collectAndroidDiagnostics(): SupportDiagnosticInfo =
    SupportDiagnosticInfo(
        appVersionName = getAppVersionName(),
        appVersionCode = getAppVersionCode(),
        buildFlavor = getAppBuildFlavor(),
        osVersion = Build.VERSION.RELEASE ?: "unknown",
        apiLevel = Build.VERSION.SDK_INT,
        deviceManufacturer = Build.MANUFACTURER ?: "unknown",
        deviceModel = Build.MODEL ?: "unknown"
    )

private fun resolveUxLog(includeUxLog: Boolean): String? = if (includeUxLog) UxFrictionRecorder.shared.exportCompactReport().ifBlank { null } else null

actual fun getUxLogHeaderMeta(): String {
    val info = collectAndroidDiagnostics()
    return "v${info.appVersionName}(${info.appVersionCode}) ${info.buildFlavor} | Android ${info.osVersion}"
}

actual fun getSupportDiagnosticHeaderComment(): String = buildDebugLogCsvHeaderComment(collectAndroidDiagnostics())

actual fun persistUxLogLine(line: String) {
    val ctx = getAppContext() ?: return
    if (uxLogLimitReached) return
    uxLogWriteScope.launch {
        synchronized(uxLogLock) {
            if (uxLogLimitReached) return@synchronized
            runCatching {
                val file = File(ctx.filesDir, UX_LOG_FILE_NAME)
                if (file.exists() && file.length() >= UX_LOG_MAX_BYTES) {
                    val marker = "${System.currentTimeMillis()} | ${UxFrictionEventType.LOG_LIMIT_REACHED.name} | app | storage | 0.00,0.00 | 0.0s\n"
                    file.appendText(marker, Charsets.UTF_8)
                    uxLogLimitReached = true
                    return@synchronized
                }
                file.appendText("$line\n", Charsets.UTF_8)
            }
        }
    }
}

actual fun clearPersistedUxLog() {
    val ctx = getAppContext() ?: return
    uxLogWriteScope.launch {
        synchronized(uxLogLock) {
            runCatching {
                val file = File(ctx.filesDir, UX_LOG_FILE_NAME)
                if (file.exists()) {
                    file.delete()
                }
                uxLogLimitReached = false
            }
        }
    }
}

actual fun getUxLogFileSizeBytes(): Long {
    val ctx = getAppContext() ?: return 0L
    return synchronized(uxLogLock) {
        val file = File(ctx.filesDir, UX_LOG_FILE_NAME)
        if (file.exists()) file.length() else 0L
    }
}

actual fun exportUxLogViaEmail(): Result<Unit> =
    shareDiagnosticLogsViaEmail(
        debugCsvContent = null,
        includeUxLogFile = true
    )

actual fun openGitHubIssue(includeUxLog: Boolean) {
    val ctx = getAppContext() ?: return
    val url = buildGitHubIssueUrl(collectAndroidDiagnostics(), resolveUxLog(includeUxLog))
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { ctx.startActivity(intent) }
}

actual fun openEmailSupport(includeUxLog: Boolean) {
    val ctx = getAppContext() ?: return
    val info = collectAndroidDiagnostics()
    val uxLog = resolveUxLog(includeUxLog)
    val mailtoUri = buildMailtoUri(info, uxLog).toUri()
    val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
        putExtra(Intent.EXTRA_SUBJECT, buildEmailSubject(info))
        putExtra(Intent.EXTRA_TEXT, buildEmailBody(info, uxLog))
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { ctx.startActivity(intent) }
}

actual fun shareDebugLogsViaEmail(
    csvContent: String,
    includeUxLog: Boolean
): Result<Unit> =
    shareDiagnosticLogsViaEmail(
        debugCsvContent = csvContent,
        includeUxLogFile = includeUxLog
    )

actual fun shareDiagnosticLogsViaEmail(
    debugCsvContent: String?,
    includeUxLogFile: Boolean
): Result<Unit> {
    val ctx = getAppContext()
        ?: return Result.failure(IllegalStateException("App context unavailable"))
    return runCatching {
        val info = collectAndroidDiagnostics()
        val dir = File(ctx.cacheDir, "support_logs")
        if (dir.exists()) {
            dir.listFiles()?.forEach { it.delete() }
        } else {
            dir.mkdirs()
        }

        val uris = ArrayList<Uri>(2)
        val mimeTypes = ArrayList<String>(2)

        if (!debugCsvContent.isNullOrBlank()) {
            val csvFile = File(dir, "cashbuddy_debug_logs_${System.currentTimeMillis()}.csv")
            csvFile.writeText(buildDebugLogCsvHeaderComment(info) + debugCsvContent, Charsets.UTF_8)
            uris.add(FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", csvFile))
            mimeTypes.add("text/csv")
        }

        if (includeUxLogFile) {
            val persistedText = synchronized(uxLogLock) {
                val file = File(ctx.filesDir, UX_LOG_FILE_NAME)
                if (file.exists()) file.readText(Charsets.UTF_8) else ""
            }
            if (persistedText.isNotBlank()) {
                val uxFile = File(dir, UX_LOG_FILE_NAME)
                val header = "UX Log | ${getUxLogHeaderMeta()}\n"
                uxFile.writeText(header + persistedText, Charsets.UTF_8)
                uris.add(FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", uxFile))
                mimeTypes.add("text/plain")
            }
        }

        if (uris.isEmpty()) {
            error("No logs available to attach")
        }

        val subject = buildEmailSubject(info)
        val body = buildEmailBody(info, uxLog = null)
        val mailtoSelector = Intent(Intent.ACTION_SENDTO, "mailto:".toUri())

        val emailIntent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putExtra(Intent.EXTRA_STREAM, uris[0])
                selector = mailtoSelector
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                selector = mailtoSelector
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        val directResult = runCatching { ctx.startActivity(emailIntent) }
        if (directResult.isFailure) {
            val fallback = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeTypes[0]
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                    putExtra(Intent.EXTRA_STREAM, uris[0])
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            ctx.startActivity(fallback)
        }
    }
}
