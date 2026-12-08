package com.khajat.p661nrescue.usb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Command guard (v1.2.1): destructive fastboot commands must never run
 * from a single tap. Read-only commands stay single-tap by design.
 */
class CommandGuardLogicTest {

    @Test
    fun readOnlyAndRebootCommandsAreNotGuarded() {
        assertFalse(CommandGuardLogic.requiresConfirmation("getvar:current-slot"))
        assertFalse(CommandGuardLogic.requiresConfirmation("getvar:product"))
        assertFalse(CommandGuardLogic.requiresConfirmation("devices"))
        assertFalse(CommandGuardLogic.requiresConfirmation("reboot"))
        assertFalse(CommandGuardLogic.requiresConfirmation("reboot-bootloader"))
    }

    @Test
    fun destructiveCommandsAreGuarded() {
        assertTrue(CommandGuardLogic.requiresConfirmation("set_active:a"))
        assertTrue(CommandGuardLogic.requiresConfirmation("set_active:b"))
        assertTrue(CommandGuardLogic.requiresConfirmation("flashing lock"))
        assertTrue(CommandGuardLogic.requiresConfirmation("flashing unlock"))
        assertTrue(CommandGuardLogic.requiresConfirmation("wipe"))
        assertTrue(CommandGuardLogic.requiresConfirmation("-w"))
        assertTrue(CommandGuardLogic.requiresConfirmation("erase:userdata"))
        assertTrue(CommandGuardLogic.requiresConfirmation("flash:boot"))
        assertTrue(CommandGuardLogic.requiresConfirmation("format"))
        assertTrue(CommandGuardLogic.requiresConfirmation("erase"))
        assertTrue(CommandGuardLogic.requiresConfirmation("flash"))
    }

    @Test
    fun comparisonIgnoresCaseAndSurroundingSpaces() {
        assertTrue(CommandGuardLogic.requiresConfirmation("  SET_ACTIVE:A "))
        assertTrue(CommandGuardLogic.requiresConfirmation("Flash:Boot"))
        assertTrue(CommandGuardLogic.requiresConfirmation("  ERASE:USERDATA  "))
    }

    @Test
    fun titlesNameTheDangerousAction() {
        assertEquals("Set slot aktif B?", CommandGuardLogic.warningTitle("set_active:b"))
        assertEquals("Kunci bootloader (flashing lock)?", CommandGuardLogic.warningTitle("flashing lock"))
        assertEquals("Wipe data (factory reset)?", CommandGuardLogic.warningTitle("-w"))
        assertEquals("Hapus partisi (erase)?", CommandGuardLogic.warningTitle("erase:userdata"))
        assertEquals("Flash partisi?", CommandGuardLogic.warningTitle("flash:boot"))
        assertNull(CommandGuardLogic.warningTitle("reboot"))
    }

    @Test
    fun warningsNameTheAffectedPartitionAndConsequence() {
        val flash = CommandGuardLogic.warningText("flash:boot")
        assertTrue(flash!!.contains("partisi boot"))
        assertTrue(flash.contains("Tidak bisa dibatalkan"))

        val erase = CommandGuardLogic.warningText("erase:userdata")!!
        assertTrue(erase.contains("partisi userdata"))
        assertTrue(erase.contains("factory reset"))

        val unlock = CommandGuardLogic.warningText("flashing unlock")!!
        assertTrue(unlock.contains("SEMUA DATA target terhapus"))

        assertNull(CommandGuardLogic.warningText("getvar:product"))
    }
}
