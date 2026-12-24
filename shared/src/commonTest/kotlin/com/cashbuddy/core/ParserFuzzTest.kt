// NO-NETWORK
package com.cashbuddy.core

import com.cashbuddy.core.prob.EvidenceExtractor
import com.cashbuddy.core.prob.RawMessage
import com.cashbuddy.core.prob.SourceType
import com.cashbuddy.core.prob.Tokenizer
import com.cashbuddy.core.prob.gate.GateNgrams
import com.cashbuddy.core.prob.gate.GateTokenizer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Fast, deterministic seeded fuzz/property tests for untrusted-input parsers.
 * Reproducible via fixed [SEED]. Zero external dependencies.
 */
class ParserFuzzTest {
    companion object {
        private const val SEED = 42
        private const val ITERATIONS = 1000
    }

    private val alphabet = listOf(
        "₹",
        "Rs.",
        "INR",
        "rupees",
        "rupess",
        "0",
        "1",
        "9",
        ",",
        ".",
        " ",
        "\n",
        "debited",
        "credited",
        "paid",
        "received",
        "from",
        "to",
        "A/c",
        "XX1234",
        "UTR",
        "UPI",
        "OTP",
        "cashback",
        "@okaxis",
        "😀",
        "रुपये",
        "\u200B",
        "/",
        "-",
        ":"
    )

    private fun randomString(
        rng: Random,
        maxTokens: Int
    ): String {
        val count = rng.nextInt(0, maxTokens + 1)
        val sb = StringBuilder(count * 6)
        repeat(count) {
            sb.append(alphabet[rng.nextInt(alphabet.size)])
            if (rng.nextBoolean()) sb.append(' ')
        }
        return sb.toString()
    }

    @Test
    fun fuzzGateNgramsParseNeverThrows() {
        val rng = Random(SEED)
        repeat(ITERATIONS) {
            val len = rng.nextInt(0, 64)
            val bytes = rng.nextBytes(len)
            // Occasionally stamp valid magic header to exercise inner parsing branches
            if (len >= 4 && rng.nextInt(3) == 0) {
                bytes[0] = 0x43
                bytes[1] = 0x42
                bytes[2] = 0x47
                bytes[3] = 0x31
            }
            val expectedBuckets = when (rng.nextInt(4)) {
                0 -> 0
                1 -> -1
                2 -> 16
                else -> 1 shl 18
            }
            val scale = when (rng.nextInt(4)) {
                0 -> -5
                1 -> 0
                else -> 4096
            }
            val parsed = GateNgrams.parse(bytes, expectedBuckets, scale)
            if (parsed != null) {
                assertTrue(parsed.size > 0)
                assertTrue(parsed.scale > 0)
                val s = parsed.score(setOf(0, 1, expectedBuckets - 1))
                assertTrue(s.isFinite())
            }
        }
    }

    @Test
    fun fuzzGateTokenizerNeverThrowsAndRespectsMask() {
        val rng = Random(SEED + 1)
        val mask = (1 shl 18) - 1
        repeat(ITERATIONS) {
            val input = randomString(rng, maxTokens = 40)
            val buckets = GateTokenizer.buckets(input, mask)
            for (b in buckets) {
                assertTrue(b in 0..mask, "Bucket $b out of mask range 0..$mask")
            }
        }
        // Long-string safety check
        val longInput = "Rs.100 debited ".repeat(500)
        assertTrue(GateTokenizer.buckets(longInput, mask).isNotEmpty())
    }

    @Test
    fun fuzzTokenizerEnforcesLengthAndNonBlankInvariants() {
        val rng = Random(SEED + 2)
        val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789₹.,@ \n\t😀"
        repeat(ITERATIONS) {
            val len = rng.nextInt(0, 200)
            val sb = StringBuilder(len)
            repeat(len) { sb.append(chars[rng.nextInt(chars.length)]) }
            val tokens = Tokenizer.tokenize(sb.toString())
            for (t in tokens) {
                assertTrue(t.length in 3..Tokenizer.MAX_TOKEN_CHARS, "Token '$t' violated length bounds")
                assertTrue(t.all { it in 'a'..'z' }, "Token '$t' contained non-alpha char")
            }
        }
    }

    @Test
    fun fuzzEvidenceExtractorAndScreenshotParserNeverThrow() {
        val rng = Random(SEED + 3)
        val extractor = EvidenceExtractor()
        val screenshotParser = ScreenshotParserEngine()
        repeat(ITERATIONS) {
            val text = randomString(rng, maxTokens = 30)
            val raw = RawMessage(
                id = "fuzz_$it",
                sourceType = SourceType.NOTIFICATION,
                packageName = "com.fuzz.app",
                senderId = "AD-FUZZ",
                title = if (rng.nextBoolean()) "Alert" else "",
                text = text,
                timestamp = 1_700_000_000_000L
            )
            // Must never throw
            extractor.extract(raw)
            val tx = screenshotParser.parse(text)
            if (tx != null) {
                assertTrue(tx.amount.isFinite() && tx.amount > 0.0, "Invalid parsed amount: ${tx.amount}")
            }
        }
    }
}
