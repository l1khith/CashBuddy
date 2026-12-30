// NO-NETWORK
package com.cashbuddy.platform

import android.content.Intent
import android.net.Uri
import android.os.Build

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

actual fun openGitHubIssue() {
    val ctx = getAppContext() ?: return
    val url = buildGitHubIssueUrl(collectAndroidDiagnostics())
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { ctx.startActivity(intent) }
}

actual fun openEmailSupport() {
    val ctx = getAppContext() ?: return
    val info = collectAndroidDiagnostics()
    val mailtoUri = Uri.parse(buildMailtoUri(info))
    val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
        putExtra(Intent.EXTRA_SUBJECT, buildEmailSubject(info))
        putExtra(Intent.EXTRA_TEXT, buildEmailBody(info))
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { ctx.startActivity(intent) }
}
