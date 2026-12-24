// NO-NETWORK
package com.cashbuddy.core.prob

/**
 * Tokenized substring check against generic financial vocabulary.
 * Used ONLY as a weak hint feeding the probabilistic classifier's senderLooksBank evidence field.
 * NEVER gates acceptance and NEVER contains specific bank sender IDs.
 */
object SenderFingerprint {
    private val BANK_ROOTS = listOf("bk", "inb", "cb", "crd", "bank", "upi", "pay")

    fun isBankLike(sender: String?): Boolean {
        if (sender.isNullOrBlank()) return false
        val parts = sender
            .lowercase()
            .trim()
            .split('-')
            .filter { it.isNotEmpty() }
        if (parts.size !in 2..3) return false
        val prefix = parts[0]
        if (prefix.length != 2 || !prefix.all { it.isLetter() }) return false
        val core = parts[1]
        if (core.length !in 3..10 || !core.all { it.isLetterOrDigit() }) return false

        return BANK_ROOTS.any { root -> core.endsWith(root) || core.contains("bank") || core.contains("upi") }
    }
}
