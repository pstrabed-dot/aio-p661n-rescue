package com.khajat.p661nrescue.usb

/**
 * Klasifikasi command fastboot yang WAJIB lewat dialog
 * konfirmasi sebelum dijalankan (v1.2.1, permintaan user:
 * command yang fatal bila salah pencet tidak boleh satu
 * ketukan). Logika murni — tanpa Android — supaya bisa diuji
 * offline (harness v121 A5).
 *
 * Id command = bentuk command fastboot-nya apa adanya:
 * "set_active:a", "flashing lock", "erase:userdata",
 * "flash:boot", "-w", "getvar:current-slot", "reboot", dst.
 * Perbandingan tidak peka huruf besar/kecil dan mengabaikan
 * spasi tepi.
 *
 * Yang digerbang: pengalihan slot aktif (boot-critical),
 * flashing lock/unlock, erase, format, wipe, dan flash
 * partisi — destruktif, tidak bisa dibatalkan, atau bisa
 * membuat HP gagal boot. Yang TIDAK digerbang: command
 * read-only dan reboot (getvar, devices, reboot, dst.) —
 * tetap satu ketukan.
 */
object CommandGuardLogic {

    /** Id persis yang selalu digerbang. */
    val GUARDED_EXACT_IDS: Set<String> = setOf(
        "set_active:a",
        "set_active:b",
        "flashing lock",
        "flashing unlock",
        "wipe",
        "-w",
    )

    /** Awalan command berparameter yang selalu digerbang. */
    private val GUARDED_PREFIXES: List<String> = listOf("erase:", "flash:", "format")

    private fun normalize(commandId: String): String = commandId.trim().lowercase()

    /** True bila command ini wajib dikonfirmasi dulu lewat dialog. */
    fun requiresConfirmation(commandId: String): Boolean {
        val id = normalize(commandId)
        if (id in GUARDED_EXACT_IDS) return true
        if (id == "erase" || id == "flash" || id == "format") return true
        return GUARDED_PREFIXES.any { id.startsWith(it) }
    }

    /** Judul dialog konfirmasi; null bila command tidak digerbang. */
    fun warningTitle(commandId: String): String? {
        if (!requiresConfirmation(commandId)) return null
        val id = normalize(commandId)
        return when {
            id == "set_active:a" -> "Set active slot A?"
            id == "set_active:b" -> "Set active slot B?"
            id == "flashing lock" -> "Lock the bootloader (flashing lock)?"
            id == "flashing unlock" -> "Unlock the bootloader (flashing unlock)?"
            id == "wipe" || id == "-w" -> "Wipe data (factory reset)?"
            id.startsWith("erase") -> "Erase partition (erase)?"
            id.startsWith("format") -> "Format partition?"
            id.startsWith("flash") -> "Flash partition?"
            else -> "Run this command?"
        }
    }

    /**
     * Isi peringatan dialog konfirmasi — bahasa Indonesia polos,
     * istilah teknis tetap Inggris. Null bila command tidak
     * digerbang. v1.3.6 (C6): isi dipadatkan ke peringatan
     * terpendek yang tetap jelas — substansi bahayanya utuh.
     */
    fun warningText(commandId: String): String? {
        if (!requiresConfirmation(commandId)) return null
        val id = normalize(commandId)
        return when {
            id == "set_active:a" || id == "set_active:b" -> {
                val slot = id.substringAfter(':').uppercase()
                "The target phone will boot from slot $slot. If slot $slot is not intact, the phone may fail to boot. This can be reversed via fastboot."
            }
            id == "flashing lock" ->
                "The bootloader will be locked. Modified partitions / root / custom ROM = RED STATE. Only do this when all stock partitions are complete and the phone is proven to boot normally."
            id == "flashing unlock" ->
                "The bootloader will be unlocked and ALL DATA on the target will be erased automatically. This cannot be undone."
            id == "wipe" || id == "-w" ->
                "fastboot -w erases userdata + metadata — a factory reset. Data is lost permanently."
            id.startsWith("erase") -> {
                val part = id.removePrefix("erase").removePrefix(":")
                val target = if (part.isNotEmpty()) "partition $part" else "target partition"
                "The entire contents of the $target will be erased permanently. For userdata this means a factory reset."
            }
            id.startsWith("format") ->
                "The target partition will be formatted — its entire contents will be erased permanently."
            id.startsWith("flash") -> {
                val part = id.removePrefix("flash").removePrefix(":")
                val target = if (part.isNotEmpty()) "partition $part" else "target partition"
                "The $target will be overwritten with a new image. A wrong image can make the phone fail to boot. This cannot be undone."
            }
            else -> "This command changes the state of the target phone. Continue only if you are sure."
        }
    }
}
