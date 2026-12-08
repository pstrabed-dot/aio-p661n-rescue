package com.khajat.p661nrescue.usb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression guard for the session-log export masking (v1.0 + v1.3.0 gap).
 * These values are device identifiers; the export must not carry them out
 * of the phone, while short status codes stay readable for support.
 */
class LogMaskLogicTest {

    @Test
    fun longDigitRunKeepsOnlyLastFour() {
        val out = LogMaskLogic.mask("IMEI: 123456789012345")
        assertFalse(out.contains("123456789012345"))
        assertTrue(out.endsWith("2345"))
        assertTrue(out.contains("*".repeat(11)))
    }

    @Test
    fun spacedHexIdentifierIsMasked() {
        val out = LogMaskLogic.mask("SOC ID: AA BB CC DD EE FF 00 11")
        assertFalse(out.contains("AA BB CC DD EE FF"))
        assertTrue(out.contains("*".repeat(19)))
    }

    @Test
    fun sevenSpacedPairsAreBelowThreshold() {
        val raw = "AA BB CC DD EE FF 00"
        assertEquals(raw, LogMaskLogic.mask(raw))
    }

    @Test
    fun fusedHexTokenIsMaskedWhole() {
        // Masking the hex token first stops the digit pass from leaving a hex tail.
        val out = LogMaskLogic.mask("1234567890123abcdef")
        assertEquals("*".repeat(15) + "cdef", out)
    }

    @Test
    fun shortStatusCodeIsPreserved() {
        assertEquals("status DA 0xC0020053 diterima", LogMaskLogic.mask("status DA 0xC0020053 diterima"))
        assertEquals("status DA 0xC0010004", LogMaskLogic.mask("status DA 0xC0010004"))
    }

    @Test
    fun longPrefixedHexIsMasked() {
        val out = LogMaskLogic.mask("HRID 0x0011223344556677")
        assertFalse(out.contains("0011223344556677"))
        assertTrue(out.endsWith("6677"))
    }

    @Test
    fun exportMasksEverySection() {
        val out = LogMaskLogic.buildExport(
            header = "AIO P661N — ekspor log",
            sessionJsonl = "{\"soc\":\"AA BB CC DD EE FF 00 11\"}",
            panelLines = listOf("IMEI: 123456789012345", "status DA 0xC0020053"),
        )
        assertTrue(out.startsWith("AIO P661N — ekspor log"))
        assertTrue(out.contains("=== SESI FLASH (flash-session.jsonl) ==="))
        assertTrue(out.contains("=== LOG PANEL ==="))
        assertFalse(out.contains("123456789012345"))
        assertFalse(out.contains("AA BB CC DD EE FF 00 11"))
        assertTrue(out.contains("status DA 0xC0020053"))
    }

    @Test
    fun exportHandlesEmptyInputs() {
        val out = LogMaskLogic.buildExport("header", null, emptyList())
        assertTrue(out.contains("(tidak ada sesi flash tercatat)"))
        assertTrue(out.contains("(log panel kosong)"))
    }
}
