package com.khajat.p661nrescue.usb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Firmware chain data (v1.0, research wave 6 §5). The chain is static
 * reference data shown to the user; these tests pin its shape so an edit
 * cannot silently break the "OTA chain ends at V660" claim or the
 * recovery-versus-kernel mapping note.
 */
class FirmwareInfoLogicTest {

    @Test
    fun chainHasSevenStepsFromV80() {
        assertEquals(7, FirmwareInfoLogic.chain.size)
        assertEquals("V80", FirmwareInfoLogic.chain.first().from)
        assertEquals("V660", FirmwareInfoLogic.chain.last().to)
    }

    @Test
    fun chainIsContinuous() {
        val chain = FirmwareInfoLogic.chain
        for (i in 0 until chain.size - 1) {
            assertEquals(
                "step $i must end where step ${i + 1} starts",
                chain[i].to,
                chain[i + 1].from,
            )
        }
    }

    @Test
    fun lastStepIsTheV641ToV660Incremental() {
        val last = FirmwareInfoLogic.chain.last()
        assertEquals("V641", last.from)
        assertEquals("V660", last.to)
        assertTrue(last.sizeLabel.contains("99,9 MB"))
    }

    @Test
    fun fingerprintPinsTheLastKnownBuild() {
        assertTrue(FirmwareInfoLogic.FINGERPRINT.startsWith("Itel/P661N-GL/itel-P661N:13/"))
        assertTrue(FirmwareInfoLogic.FINGERPRINT.contains("250723V660"))
        assertTrue(FirmwareInfoLogic.FINGERPRINT.endsWith("user/release-keys"))
    }

    @Test
    fun notesCarryTheTwoUserFacingWarnings() {
        assertTrue(FirmwareInfoLogic.NOTE.contains("berakhir di V660"))
        assertTrue(FirmwareInfoLogic.KERNEL_NOTE.contains("V124 = kernel 4.19"))
        assertTrue(FirmwareInfoLogic.KERNEL_NOTE.contains("V612 ke atas = kernel 5.10"))
    }
}
