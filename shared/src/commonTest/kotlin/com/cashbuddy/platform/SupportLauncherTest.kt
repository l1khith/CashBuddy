package com.cashbuddy.platform

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SupportLauncherTest {
    private val sampleInfo = SupportDiagnosticInfo(
        appVersionName = "1.0.10",
        appVersionCode = 11,
        buildFlavor = "play",
        osVersion = "15",
        apiLevel = 35,
        deviceManufacturer = "Google",
        deviceModel = "Pixel 9"
    )

    @Test
    fun gitHubIssueBody_containsRequiredSectionsAndMetadata() {
        val body = buildGitHubIssueBody(sampleInfo)

        assertTrue(body.contains("### What happened?"))
        assertTrue(body.contains("### Steps to reproduce"))
        assertTrue(body.contains("### Environment"))
        assertTrue(body.contains("1.0.10 (11)"))
        assertTrue(body.contains("play"))
        assertTrue(body.contains("15 (API 35)"))
        assertTrue(body.contains("Google Pixel 9"))
    }

    @Test
    fun gitHubIssueUrl_usesExpectedBaseAndPercentEncoding() {
        val url = buildGitHubIssueUrl(sampleInfo)

        assertTrue(url.startsWith("$GITHUB_NEW_ISSUE_URL?body="))
        val query = url.substringAfter("?body=")
        assertFalse(query.contains(" "))
        assertFalse(query.contains("\n"))
        assertFalse(query.contains("#"))
        assertTrue(query.contains("%23%23%23%20What%20happened%3F"))
        assertTrue(query.contains("1.0.10%20%2811%29"))
    }

    @Test
    fun emailSubjectAndBody_includeInstalledVersionAndMatchIssueFormat() {
        val subject = buildEmailSubject(sampleInfo)
        val body = buildEmailBody(sampleInfo)

        assertTrue(subject == "CashBuddy Support (1.0.10)")
        assertTrue(body == buildGitHubIssueBody(sampleInfo))
        assertTrue(body.contains("### What happened?"))
        assertTrue(body.contains("### Steps to reproduce"))
        assertTrue(body.contains("### Environment"))
        assertTrue(body.contains("1.0.10 (11)"))
        assertTrue(body.contains("play"))
        assertTrue(body.contains("15 (API 35)"))
        assertTrue(body.contains("Google Pixel 9"))
    }

    @Test
    fun mailtoUri_encodesSubjectAndBodyForGmailCompatibility() {
        val uri = buildMailtoUri(sampleInfo)

        assertTrue(uri.startsWith("mailto:$SUPPORT_EMAIL?subject="))
        assertTrue(uri.contains("subject=CashBuddy%20Support%20%281.0.10%29"))
        assertTrue(uri.contains("&body=%23%23%23%20What%20happened%3F"))
        assertTrue(uri.contains("1.0.10%20%2811%29"))
        assertFalse(uri.contains(" "))
        assertFalse(uri.contains("\n"))
    }

    @Test
    fun diagnosticMetadata_excludesHardwareIdentifiers() {
        val combined = buildGitHubIssueBody(sampleInfo) + "\n" + buildEmailBody(sampleInfo)
        val lower = combined.lowercase()

        assertFalse(lower.contains("android_id"))
        assertFalse(lower.contains("imei"))
        assertFalse(lower.contains("serial"))
    }

    @Test
    fun uxLogBlock_isIncludedOnlyWhenNonBlank() {
        val withoutLog = buildGitHubIssueBody(sampleInfo, uxLog = null)
        assertFalse(withoutLog.contains("### UX Friction Log"))

        val sampleUx = "UX Log | v1.0.10(11) play | Android 15 | 360x800dp 1.00x\nDEAD_TAP | Home | none | 0.50,0.34 | 4.2s"
        val withLog = buildGitHubIssueBody(sampleInfo, uxLog = sampleUx)
        assertTrue(withLog.contains("### UX Friction Log"))
        assertTrue(withLog.contains("DEAD_TAP | Home | none | 0.50,0.34 | 4.2s"))

        val emailWithLog = buildEmailBody(sampleInfo, uxLog = sampleUx)
        assertTrue(emailWithLog == withLog)

        val csvHeader = buildDebugLogCsvHeaderComment(sampleInfo)
        assertTrue(csvHeader.startsWith("# CashBuddy Debug Logs | v1.0.10(11) play"))
    }
}
