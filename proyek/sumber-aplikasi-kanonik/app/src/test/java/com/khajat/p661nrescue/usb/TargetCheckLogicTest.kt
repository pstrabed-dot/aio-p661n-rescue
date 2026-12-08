package com.khajat.p661nrescue.usb

import com.khajat.p661nrescue.usb.TargetCheckLogic.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Target-identity verification (v0.27). MISMATCH must abort the flash
 * session, UNKNOWN must only warn — a P661N image must never be written
 * to another MediaTek device silently.
 */
class TargetCheckLogicTest {

    @Test
    fun productContainingP661nIsMatch() {
        assertEquals(Verdict.MATCH, TargetCheckLogic.productVerdict("P661N"))
        assertEquals(Verdict.MATCH, TargetCheckLogic.productVerdict("p661n"))
        assertEquals(Verdict.MATCH, TargetCheckLogic.productVerdict("  itel-P661N-GL  "))
    }

    @Test
    fun otherProductIsMismatch() {
        assertEquals(Verdict.MISMATCH, TargetCheckLogic.productVerdict("Nokia-G10"))
        assertEquals(Verdict.MISMATCH, TargetCheckLogic.productVerdict("P661"))
    }

    @Test
    fun unreadableProductIsUnknown() {
        assertEquals(Verdict.UNKNOWN, TargetCheckLogic.productVerdict(null))
        assertEquals(Verdict.UNKNOWN, TargetCheckLogic.productVerdict(""))
        assertEquals(Verdict.UNKNOWN, TargetCheckLogic.productVerdict("   "))
    }

    @Test
    fun mismatchLogLineStopsTheSession() {
        val line = TargetCheckLogic.productLogLine("Nokia-G10")
        assertTrue(line.startsWith("BERHENTI:"))
        assertTrue(line.contains("BUKAN P661N"))
        assertTrue(line.contains("Sesi dibatalkan"))
    }

    @Test
    fun unknownLogLineWarnsWithoutBlocking() {
        val line = TargetCheckLogic.productLogLine(null)
        assertTrue(line.contains("tidak terverifikasi"))
        assertTrue(line.contains("lanjut dengan hati-hati"))
    }

    @Test
    fun matchLogLineReportsTheProduct() {
        val line = TargetCheckLogic.productLogLine("itel-P661N-GL")
        assertTrue(line.contains("terverifikasi"))
        assertTrue(line.contains("itel-P661N-GL"))
    }

    @Test
    fun verdictsAreExhaustive() {
        assertEquals(
            listOf(Verdict.MATCH, Verdict.MISMATCH, Verdict.UNKNOWN),
            Verdict.entries.toList(),
        )
    }
}
