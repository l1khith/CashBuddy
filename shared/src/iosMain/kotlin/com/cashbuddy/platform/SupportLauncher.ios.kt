// NO-NETWORK
package com.cashbuddy.platform

actual fun getUxLogHeaderMeta(): String = "CashBuddy iOS"

actual fun getSupportDiagnosticHeaderComment(): String = "# CashBuddy Debug Logs | iOS\n"

actual fun openGitHubIssue(includeUxLog: Boolean) {
    // No-op on iOS
}

actual fun openEmailSupport(includeUxLog: Boolean) {
    // No-op on iOS
}

actual fun persistUxLogLine(line: String) {
    // No-op on iOS
}

actual fun clearPersistedUxLog() {
    // No-op on iOS
}

actual fun getUxLogFileSizeBytes(): Long = 0L

actual fun exportUxLogViaEmail(): Result<Unit> = Result.failure(UnsupportedOperationException("Not supported on iOS"))

actual fun shareDebugLogsViaEmail(
    csvContent: String,
    includeUxLog: Boolean
): Result<Unit> = Result.failure(UnsupportedOperationException("Not supported on iOS"))

actual fun shareDiagnosticLogsViaEmail(
    debugCsvContent: String?,
    includeUxLogFile: Boolean
): Result<Unit> = Result.failure(UnsupportedOperationException("Not supported on iOS"))
