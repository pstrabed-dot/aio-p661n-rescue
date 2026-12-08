package com.khajat.p661nrescue.usb

import com.khajat.p661nrescue.usb.LogSeverityLogic.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Regression guard for the v1.3.6 "colour law" log classifier.
 *
 * The classifier is deliberately ordered (neutral overrides -> explicit
 * ERROR verdicts -> OK -> STAGE -> WARN -> neutral default). These tests
 * pin the order, because a reordering silently re-introduces the user's
 * complaint from 29 Nov 2026: "lines that were not failures shown red".
 */
class LogSeverityLogicTest {

    @Test
    fun neutralOverrideBeatsSuccessToken() {
        // "terhubung" is an OK marker, but "tidak terhubung" reports a state.
        assertEquals(Level.NEUTRAL, LogSeverityLogic.classify("Perangkat tidak terhubung"))
    }

    @Test
    fun neutralOverrideBeatsFailureToken() {
        // A control transfer rejected by the device that the session recovers from.
        assertEquals(
            Level.NEUTRAL,
            LogSeverityLogic.classify("SET_LINE_CODING ditolak perangkat (kode 0x1) — lanjut handshake"),
        )
        assertEquals(
            Level.NEUTRAL,
            LogSeverityLogic.classify("Status DA 0xC0010004 ditoleransi, sesi lanjut"),
        )
    }

    @Test
    fun finalVerdictTokensAreErrors() {
        assertEquals(Level.ERROR, LogSeverityLogic.classify("SEND_DA DITOLAK BROM"))
        assertEquals(Level.ERROR, LogSeverityLogic.classify("DIBATALKAN: cek keselamatan wizard"))
        assertEquals(Level.ERROR, LogSeverityLogic.classify("Kamakiri2 GAGAL"))
    }

    @Test
    fun genericFailureWordsStayNeutral() {
        // A step failing inside a flow that is still retrying is not a final verdict.
        assertEquals(Level.NEUTRAL, LogSeverityLogic.classify("Langkah itu gagal, mencoba jalur lain"))
    }

    @Test
    fun errorIsCheckedBeforeOk() {
        val line = "Terhubung, tetapi seluruh rangkaian gagal — GAGAL"
        assertEquals(Level.ERROR, LogSeverityLogic.classify(line))
    }

    @Test
    fun successMarkersAreOk() {
        assertEquals(Level.OK, LogSeverityLogic.classify("Handshake berhasil, sesi BROM terbuka"))
        assertEquals(Level.OK, LogSeverityLogic.classify("Kamakiri2 LOLOS"))
    }

    @Test
    fun stageMarkersAndPercentProgressAreStage() {
        assertEquals(Level.STAGE, LogSeverityLogic.classify("=== Sesi BROM baru ==="))
        assertEquals(Level.STAGE, LogSeverityLogic.classify("Mengirim data: 62%"))
        assertEquals(Level.STAGE, LogSeverityLogic.classify("Mengirim paket: 100%"))
    }

    @Test
    fun stageIsCheckedBeforeWarnSoProgressIsNotAmber() {
        // "mengirim" alone is a WARN marker; explicit progress wins.
        assertEquals(Level.WARN, LogSeverityLogic.classify("Mengirim otentikasi ke perangkat"))
        assertNotEquals(Level.WARN, LogSeverityLogic.classify("Mengirim data: 62%"))
    }

    @Test
    fun progressMarkersAreWarn() {
        assertEquals(Level.WARN, LogSeverityLogic.classify("Memantau preloader, menunggu READY"))
        assertEquals(Level.WARN, LogSeverityLogic.classify("Memindai koneksi USB"))
    }

    @Test
    fun kamakiriProgressLineIsNeutralNotError() {
        assertEquals(Level.NEUTRAL, LogSeverityLogic.classify("Kamakiri2: progres langkah 3/5"))
    }
}
