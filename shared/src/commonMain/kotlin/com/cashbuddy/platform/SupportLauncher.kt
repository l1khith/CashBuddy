// NO-NETWORK
package com.cashbuddy.platform

const val SUPPORT_EMAIL = "likid2d21@gmail.com"
const val GITHUB_NEW_ISSUE_URL = "https://github.com/l1khith/CashBuddy/issues/new"

/**
 * Non-identifying diagnostic metadata attached to GitHub issue drafts and support emails.
 * Strictly excludes ANDROID_ID, serial numbers, IMEI, and any other hardware identifier.
 */
data class SupportDiagnosticInfo(
    val appVersionName: String,
    val appVersionCode: Int,
    val buildFlavor: String,
    val osVersion: String,
    val apiLevel: Int,
    val deviceManufacturer: String,
    val deviceModel: String
)

fun formatEnvironmentBlock(info: SupportDiagnosticInfo): String =
    buildString {
        appendLine("- App version: ${info.appVersionName} (${info.appVersionCode})")
        appendLine("- Build flavor: ${info.buildFlavor}")
        appendLine("- Android version: ${info.osVersion} (API ${info.apiLevel})")
        append("- Device: ${info.deviceManufacturer} ${info.deviceModel}".trimEnd())
    }

fun buildGitHubIssueBody(info: SupportDiagnosticInfo): String =
    buildString {
        appendLine("### What happened?")
        appendLine()
        appendLine()
        appendLine("### Steps to reproduce")
        appendLine("1. ")
        appendLine("2. ")
        appendLine("3. ")
        appendLine()
        appendLine("### Environment")
        append(formatEnvironmentBlock(info))
    }

fun buildGitHubIssueUrl(info: SupportDiagnosticInfo): String {
    val encodedBody = encodeUriComponent(buildGitHubIssueBody(info))
    return "$GITHUB_NEW_ISSUE_URL?body=$encodedBody"
}

fun buildEmailSubject(info: SupportDiagnosticInfo): String = "CashBuddy Support (${info.appVersionName})"

fun buildEmailBody(info: SupportDiagnosticInfo): String = buildGitHubIssueBody(info)

fun buildMailtoUri(info: SupportDiagnosticInfo): String {
    val encodedSubject = encodeUriComponent(buildEmailSubject(info))
    val encodedBody = encodeUriComponent(buildEmailBody(info))
    return "mailto:$SUPPORT_EMAIL?subject=$encodedSubject&body=$encodedBody"
}

/**
 * Minimal RFC-3986 percent-encoder for query parameter values in pure Kotlin.
 * Spaces are encoded as `%20` (not `+`) so GitHub Markdown and mailto clients parse cleanly.
 */
internal fun encodeUriComponent(value: String): String {
    val hex = "0123456789ABCDEF"
    val bytes = value.encodeToByteArray()
    val sb = StringBuilder(bytes.size * 2)
    for (b in bytes) {
        val c = b.toInt() and 0xFF
        val isUnreserved =
            (c in 'A'.code..'Z'.code) ||
                (c in 'a'.code..'z'.code) ||
                (c in '0'.code..'9'.code) ||
                c == '-'.code ||
                c == '_'.code ||
                c == '.'.code ||
                c == '~'.code
        if (isUnreserved) {
            sb.append(c.toChar())
        } else {
            sb.append('%')
            sb.append(hex[(c ushr 4) and 0x0F])
            sb.append(hex[c and 0x0F])
        }
    }
    return sb.toString()
}

expect fun openGitHubIssue()

expect fun openEmailSupport()
