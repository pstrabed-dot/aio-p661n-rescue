package com.khajat.p661nrescue.usb

/**
 * Logika murni pre-flight check Flash Partition + persen
 * sideload dari perangkat — v1.4.3 (fokus Flasher).
 *
 * Pre-flight (poin 6 rancangan v1.4.3): sebelum tombol Flash
 * aktif, keadaan target & file dirangkum jadi SATU vonis murni:
 *  - terhubung / tidak, file dipilih / tidak;
 *  - ukuran EFEKTIF image (sparse memakai ukuran ekspansinya
 *    bila diketahui — yang ditulis ke partisi adalah hasil
 *    ekspansi, bukan ukuran file di disk) vs ukuran partisi
 *    dari getvar partition-size:<tujuan>;
 *  - product & unlocked & slot dibaca apa adanya untuk kartu
 *    identitas / kartu file (bukan gerbang, kecuali di bawah).
 * Yang MEMBLOKIR hanya: tidak terhubung, tidak ada file, dan
 * image efektif lebih besar dari partisi (bukti perangkat —
 * pola cek ukuran 24 Nov 2026 yang sudah ada, kini digerbang
 * SEBELUM dialog, bukan sesudah tombol ditekan).
 * Yang hanya PERINGATAN (tidak memblokir, dinyatakan jujur):
 * ukuran partisi tidak terbaca, product tidak terbaca.
 * unlocked TIDAK dijadikan gerbang di sini: fastboot sendiri
 * yang menolak flash di perangkat terkunci dengan FAIL yang
 * jelas, dan statusnya ditampilkan di kartu identitas.
 *
 * Tanpa dependensi Android: semua keputusan diuji offline.
 */
object PreflightLogic {

    data class Input(
        val connected: Boolean,
        val hasFile: Boolean,
        val imageSize: Long,
        val isSparse: Boolean,
        val sparseExpandedSize: Long?,
        val partitionSize: Long?,
        val product: String?,
        val unlocked: String?,
        val currentSlot: String?,
    )

    data class Verdict(
        val canFlash: Boolean,
        val blockers: List<String>,
        val warnings: List<String>,
        val effectiveSize: Long,
    )

    /** Ukuran yang benar-benar akan menempati partisi. */
    fun effectiveSize(imageSize: Long, isSparse: Boolean, sparseExpandedSize: Long?): Long =
        if (isSparse && sparseExpandedSize != null && sparseExpandedSize > 0) sparseExpandedSize else imageSize

    fun evaluate(input: Input): Verdict {
        val blockers = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val eff = effectiveSize(input.imageSize, input.isSparse, input.sparseExpandedSize)
        if (!input.connected) blockers += "not connected to fastboot"
        if (!input.hasFile || input.imageSize <= 0) blockers += "no image file selected"
        val part = input.partitionSize
        if (input.connected && input.hasFile) {
            if (part == null || part <= 0) {
                warnings += "partition size unreadable — size check skipped (logged)"
            } else if (eff > part) {
                blockers += "image ${eff} B exceeds partition ${part} B"
            }
        }
        if (input.connected && input.product.isNullOrBlank()) {
            warnings += "product unreadable from getvar"
        }
        return Verdict(blockers.isEmpty(), blockers, warnings, eff)
    }

    /**
     * Parse partition-size getvar: fastboot menjawab desimal
     * (pola lama aplikasi: toLongOrNull) — di sini ditambah
     * bentuk hex 0x.. yang sebagian build LK kirim. Nilai tak
     * valid / <= 0 = null (tidak terbaca), bukan 0.
     */
    fun parsePartitionSize(raw: String?): Long? {
        val s = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val v = if (s.startsWith("0x") || s.startsWith("0X")) {
            s.substring(2).toLongOrNull(16)
        } else {
            s.toLongOrNull()
        } ?: return null
        return v.takeIf { it > 0 }
    }

    /** Hash pendek untuk kartu file: 10 hex pertama + 4 terakhir. */
    fun shortHash(fullHex: String): String {
        val h = fullHex.trim().lowercase()
        return if (h.length <= 16) h else "${h.take(10)}…${h.takeLast(4)}"
    }
}

/**
 * Persen pemasangan dari PERANGKAT selama ADB sideload
 * (poin 9 v1.4.3). Recovery mengirim teks status lewat stream
 * yang sama (WRTE) — sebagian build menyertakan persen dalam
 * teksnya (mis. "serving: 'paket.zip' (~47%)" atau
 * "installing 47%"). Parser murni ini mengekstrak persen
 * terakhir yang masuk akal (0..100) dari satu teks status;
 * teks tanpa persen = null — UI lalu menampilkan indikator
 * indeterminate + catatan jujur, BUKAN mengarang angka.
 */
object SideloadDeviceLogic {

    private val PERCENT = Regex("""(\d{1,3})\s*%""")

    fun parseDevicePercent(text: String): Int? {
        val matches = PERCENT.findAll(text).mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it in 0..100 }.toList()
        return matches.lastOrNull()
    }
}
