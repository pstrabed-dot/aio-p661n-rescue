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
            id == "set_active:a" -> "Set slot aktif A?"
            id == "set_active:b" -> "Set slot aktif B?"
            id == "flashing lock" -> "Kunci bootloader (flashing lock)?"
            id == "flashing unlock" -> "Unlock bootloader (flashing unlock)?"
            id == "wipe" || id == "-w" -> "Wipe data (factory reset)?"
            id.startsWith("erase") -> "Hapus partisi (erase)?"
            id.startsWith("format") -> "Format partisi?"
            id.startsWith("flash") -> "Flash partisi?"
            else -> "Jalankan command ini?"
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
                "HP target akan boot dari slot $slot. Kalau slot $slot tidak utuh, HP bisa gagal boot. Bisa dibalik lewat fastboot."
            }
            id == "flashing lock" ->
                "Bootloader dikunci. Partisi modifikasi / root / custom ROM = RED STATE. Hanya bila semua partisi stok penuh dan HP terbukti boot normal."
            id == "flashing unlock" ->
                "Bootloader dibuka dan SEMUA DATA target terhapus otomatis. Tidak bisa dibatalkan."
            id == "wipe" || id == "-w" ->
                "fastboot -w menghapus userdata + metadata — factory reset. Data hilang permanen."
            id.startsWith("erase") -> {
                val part = id.removePrefix("erase").removePrefix(":")
                val target = if (part.isNotEmpty()) "partisi $part" else "partisi target"
                "Seluruh isi $target terhapus permanen. Untuk userdata = factory reset."
            }
            id.startsWith("format") ->
                "Partisi target diformat — seluruh isinya terhapus permanen."
            id.startsWith("flash") -> {
                val part = id.removePrefix("flash").removePrefix(":")
                val target = if (part.isNotEmpty()) "partisi $part" else "partisi target"
                "$target ditimpa image baru. Image yang salah bisa membuat HP gagal boot. Tidak bisa dibatalkan."
            }
            else -> "Command ini mengubah keadaan HP target. Lanjutkan hanya bila yakin."
        }
    }
}
