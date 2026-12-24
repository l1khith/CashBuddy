package com.cashbuddy.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Regression coverage for real OCR output variations in payment screenshots.
 *
 * The receipt template intentionally mirrors a minimal Google Pay/UPI receipt so each
 * test isolates the amount line. Keep these cases in sync with production OCR fixtures
 * whenever a new currency-glyph or OCR typo is reported.
 */
class ScreenshotParserOcrRegressionTest {
    private fun parseAmount(amountLine: String): ScreenshotTransaction? {
        val text = """
            Google Pay
            $amountLine
            Paid to Chai Point
            Completed
        """.trimIndent()
        return ScreenshotParserEngine().parse(text)
    }

    private fun assertAmount(
        expected: Double,
        amountLine: String
    ) {
        val tx = parseAmount(amountLine)
        assertNotNull(tx, "Expected OCR amount line to parse: $amountLine")
        assertEquals(expected, tx.amount, "Unexpected amount parsed from: $amountLine")
    }

    @Test
    fun parsesRupeeSymbolAmount() {
        assertAmount(75.0, "₹75")
    }

    @Test
    fun parsesRupeeSymbolWithSpaceAndDecimals() {
        assertAmount(75.0, "₹ 75.00")
    }

    @Test
    fun parsesRupeeSymbolWithIndianGrouping() {
        assertAmount(1149.0, "₹1,149")
    }

    @Test
    fun parsesRupeeSymbolWithLakhGroupingAndPaise() {
        assertAmount(125000.5, "₹1,25,000.50")
    }

    @Test
    fun parsesRsDotAmount() {
        assertAmount(75.0, "Rs. 75")
    }

    @Test
    fun parsesRsWithoutSpace() {
        assertAmount(75.0, "Rs.75")
    }

    @Test
    fun parsesRsColonAmount() {
        assertAmount(75.0, "Rs: 75")
    }

    @Test
    fun parsesRsWithCommaAndDecimals() {
        assertAmount(1149.0, "Rs 1,149.00")
    }

    @Test
    fun parsesInrAmount() {
        assertAmount(75.0, "INR 75")
    }

    @Test
    fun parsesInrColonAmountWithDecimals() {
        assertAmount(75.5, "INR: 75.50")
    }

    @Test
    fun parsesSpelledOutRupeesAmount() {
        assertAmount(75.0, "Rupees 75")
    }

    @Test
    fun parsesSpelledOutRupeesWithoutSpace() {
        assertAmount(75.0, "Rupees75")
    }

    @Test
    fun parsesOcrTypoRupessAmountAs75Not775() {
        // Regression: OCR previously produced "rupess75" and the amount could be read as 775.
        assertAmount(75.0, "rupess75")
    }

    @Test
    fun parsesOcrTypoRupesAmountAs75Not775() {
        assertAmount(75.0, "rupes75")
    }

    @Test
    fun parsesOcrTypoRupessWithGrouping() {
        assertAmount(1250.0, "Rupess 1,250")
    }

    @Test
    fun parsesStandaloneDigitsWhenCurrencyGlyphIsDroppedByOcr() {
        assertAmount(18.0, "18")
    }

    @Test
    fun preservesStandaloneAmbiguousNumberAsParsedValue() {
        // Without a currency cue, "775" is a legitimate amount. This documents the
        // contract used by Review Inbox (screenshots are always PENDING and editable).
        assertAmount(775.0, "775")
    }

    @Test
    fun ignoresDigitsInsideTransactionReferenceWhenRupeeAmountIsPresent() {
        val text = """
            Google Pay
            ₹75
            Paid to Chai Point
            Completed
            UPI transaction ID: 775123456789
        """.trimIndent()

        val tx = ScreenshotParserEngine().parse(text)
        assertNotNull(tx)
        assertEquals(75.0, tx.amount)
        assertEquals("775123456789", tx.utrOrRef)
    }
}
