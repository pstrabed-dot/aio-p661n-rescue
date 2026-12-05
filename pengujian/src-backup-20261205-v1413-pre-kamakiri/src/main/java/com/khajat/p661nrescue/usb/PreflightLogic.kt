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
 * v1.4.13 (planning user 3 Des 2026 16:31–16:36) — peringatan ISI
 * file untuk Flash Partition. Flash Partition sebelumnya tidak
 * pernah memeriksa apakah JENIS file yang dipilih cocok dengan
 * partisi tujuan (yang diperiksa hanya ukuran). Kini kepala file
 * dibaca dan keluarganya dikenali dari MAGIC BYTE ISI — tidak
 * pernah dari nama file (nama bisa diganti siapa pun; isi tidak
 * berbohong semudah itu).
 *
 * Sifatnya PERINGATAN SAJA (keputusan user eksplisit: "jangan di
 * block, tapi di peringatin aja") — fungsi ini tidak pernah
 * memblokir tombol Flash, bahkan untuk ketidakcocokan yang jelas.
 *
 * Keluarga yang dikenali:
 *  - BOOT: magic "ANDROID!" — boot & vendor_boot (satu keluarga).
 *  - DTBO: magic 0xD7B7AB1E di offset 0.
 *  - VBMETA: magic "AVB0" — vbmeta, vbmeta_system, vbmeta_vendor.
 *  - FILESYSTEM: ext4 (magic 0xEF53 di offset 1080) atau EROFS
 *    (magic 0xE0F5E1E2 di offset 1024) — isi wajar super & vendor.
 *  - SPARSE: magic 0xED26FF3A — BUNGKUSAN, bukan isi; vonis
 *    memakai kepala hasil ekspansinya (dua lapis). Bila kepala
 *    ekspansi tidak terbaca, keluarganya SPARSE_UNKNOWN.
 *  - UNKNOWN: tidak ada magic yang dikenal.
 * lk & logo tidak punya magic baku: file apa pun untuk keduanya
 * selalu berakhir peringatan (terdeteksi keluarga lain = jelas
 * salah; tak terdeteksi = tak dikenal) — sesuai rancangan user.
 *
 * Logika murni atas ByteArray kepala (2048 byte cukup untuk
 * semua offset di atas) — diuji offline.
 */
object ImageMagicLogic {

    enum class Family { BOOT, DTBO, VBMETA, FILESYSTEM, SPARSE_UNKNOWN, UNKNOWN }

    /** Panjang kepala yang perlu dibaca pemanggil. */
    const val HEAD_BYTES = 2048

    fun detect(head: ByteArray, isSparse: Boolean): Family {
        if (isSparse) {
            // head di sini = kepala HASIL EKSPANSI sparse.
            val inner = detectRaw(head)
            return if (inner == Family.UNKNOWN) Family.SPARSE_UNKNOWN else inner
        }
        return detectRaw(head)
    }

    private fun detectRaw(head: ByteArray): Family {
        if (head.size >= 8 &&
            head.copyOfRange(0, 8).contentEquals("ANDROID!".toByteArray(Charsets.US_ASCII))
        ) return Family.BOOT
        if (head.size >= 4 && head[0] == 0xD7.toByte() && head[1] == 0xB7.toByte() &&
            head[2] == 0xAB.toByte() && head[3] == 0x1E.toByte()
        ) return Family.DTBO
        if (head.size >= 4 &&
            head.copyOfRange(0, 4).contentEquals("AVB0".toByteArray(Charsets.US_ASCII))
        ) return Family.VBMETA
        // EROFS: magic LE 0xE0F5E1E2 di offset 1024.
        if (head.size >= 1028 && head[1024] == 0xE2.toByte() && head[1025] == 0xE1.toByte() &&
            head[1026] == 0xF5.toByte() && head[1027] == 0xE0.toByte()
        ) return Family.FILESYSTEM
        // ext4: magic 0xEF53 (LE: 53 EF) di offset 1080.
        if (head.size >= 1082 && head[1080] == 0x53.toByte() && head[1081] == 0xEF.toByte()) {
            return Family.FILESYSTEM
        }
        return Family.UNKNOWN
    }

    /** Partisi tujuan yang cocok untuk tiap keluarga. */
    private fun matches(family: Family, partition: String): Boolean = when (family) {
        Family.BOOT -> partition == "boot" || partition == "vendor_boot"
        Family.DTBO -> partition == "dtbo"
        Family.VBMETA -> partition == "vbmeta" || partition == "vbmeta_system" ||
            partition == "vbmeta_vendor"
        Family.FILESYSTEM -> partition == "super" || partition == "vendor"
        Family.SPARSE_UNKNOWN, Family.UNKNOWN -> false
    }

    private fun typeLabel(family: Family): String = when (family) {
        Family.BOOT -> "a boot image"
        Family.DTBO -> "a dtbo image"
        Family.VBMETA -> "a vbmeta image"
        Family.FILESYSTEM -> "a filesystem image"
        Family.SPARSE_UNKNOWN -> "a sparse image"
        Family.UNKNOWN -> ""
    }

    /**
     * Teks peringatan untuk kartu file, atau null bila cocok
     * (diam). Wording PERSIS persetujuan user 3 Des 2026 16:36
     * (bahasa Inggris). Peringatan ini tidak pernah memblokir.
     */
    fun warningFor(family: Family, partition: String): String? {
        if (matches(family, partition)) return null
        return if (family == Family.UNKNOWN || family == Family.SPARSE_UNKNOWN) {
            "Warning: file type not recognized. Double-check the file before flashing."
        } else {
            "Warning: this file looks like ${typeLabel(family)}, but the target partition is $partition. Double-check the file before flashing."
        }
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
