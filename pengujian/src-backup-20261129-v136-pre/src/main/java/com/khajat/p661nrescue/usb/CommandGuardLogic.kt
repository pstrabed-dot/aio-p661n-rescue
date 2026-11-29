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
     * digerbang.
     */
    fun warningText(commandId: String): String? {
        if (!requiresConfirmation(commandId)) return null
        val id = normalize(commandId)
        return when {
            id == "set_active:a" || id == "set_active:b" -> {
                val slot = id.substringAfter(':').uppercase()
                "Command set_active membuat HP target boot dari slot $slot pada boot berikutnya. " +
                    "Kalau sistem di slot $slot tidak lengkap atau rusak, HP bisa gagal boot (tidak bisa masuk ke sistem). " +
                    "Pastikan slot $slot berisi sistem yang utuh sebelum melanjutkan. Pilihan ini bisa dibalik dengan menyetel slot satunya lagi — asal HP masih bisa masuk fastboot."
            }
            id == "flashing lock" ->
                "Command flashing lock mengunci bootloader HP target. Bila masih ada partisi modifikasi, root, atau custom ROM, HP bisa masuk RED STATE dan gagal boot. " +
                    "Jalankan hanya bila semua partisi sudah stok penuh dan HP terbukti boot normal."
            id == "flashing unlock" ->
                "Command flashing unlock membuka bootloader dan MENGHAPUS SEMUA DATA di HP target secara otomatis (foto, aplikasi, akun). " +
                    "Tindakan ini tidak bisa dibatalkan."
            id == "wipe" || id == "-w" ->
                "Command wipe (fastboot -w) menghapus userdata dan metadata di HP target — factory reset. " +
                    "Semua data pengguna hilang permanen dan tidak bisa dikembalikan."
            id.startsWith("erase") -> {
                val part = id.removePrefix("erase").removePrefix(":")
                val target = if (part.isNotEmpty()) "partisi $part" else "partisi target"
                "Command erase menghapus SELURUH isi $target secara permanen. Untuk userdata, itu berarti factory reset. " +
                    "Isi yang terhapus tidak bisa dikembalikan."
            }
            id.startsWith("format") ->
                "Command format memformat partisi target — seluruh isinya terhapus permanen dan tidak bisa dikembalikan."
            id.startsWith("flash") -> {
                val part = id.removePrefix("flash").removePrefix(":")
                val target = if (part.isNotEmpty()) "partisi $part" else "partisi target"
                "Command flash menimpa $target dengan image baru. Image yang salah atau tidak cocok bisa membuat HP gagal boot. " +
                    "Tindakan ini tidak bisa dibatalkan."
            }
            else -> "Command ini mengubah keadaan HP target dan bisa berakibat fatal bila salah pencet. Lanjutkan hanya bila kamu yakin."
        }
    }
}
