package com.khajat.p661nrescue.usb

/**
 * v1.3.6 (D) — Klasifikasi tingkat keparahan baris log panel.
 *
 * Masalah lama (keluhan user 29 Nov 2026: "ada beberapa log yang
 * padahal bukan gagal, tapi diwarnai merah"): warna panel dulu
 * ditebak dari kata kunci longgar — baris apa pun yang memuat
 * "gagal" / "ditolak" / "tidak ada" / "tidak bisa" / "belum
 * berhasil" dicat MERAH, termasuk baris yang alurnya justru
 * berlanjut dan berhasil (mis. "SET_LINE_CODING ditolak perangkat
 * — lanjut handshake", status DA 0xC0010004 yang ditoleransi,
 * pindaian fallback yang memang sedang menunggu).
 *
 * Aturan baru (Hukum Warna user): MERAH hanya untuk vonis akhir
 * GAGAL dari aksi user saat ini sesudah semua percobaan ulang
 * habis. Klasifikasi di sini berjalan dengan tabel berurutan:
 *  1. Penimpa NETRAL eksplisit — emisi non-kegagalan yang sudah
 *     diaudit satu per satu (daftar di bawah; cocok = NETRAL,
 *     apa pun kata lain di baris itu).
 *  2. Vonis ERROR eksplisit — token vonis akhir ("GAGAL" huruf
 *     besar sebagai kata vonis, "DITOLAK BROM", "DIBATALKAN")
 *     dari emisi akhir aksi yang sudah diaudit.
 *  3. OK — penanda keberhasilan yang sudah dikenal.
 *  4. WARN — progres / menunggu / mencoba.
 *  5. Bawaan NETRAL — kata kegagalan generik ("gagal", "ditolak",
 *     "tidak ada") TIDAK lagi cukup untuk merah; kegagalan
 *     langkah di tengah alur yang masih berlanjut tampil netral,
 *     dan vonis akhirnya yang membawa warna.
 *
 * Fungsi murni, tanpa dependensi Android — diuji offline
 * (harness v136) dengan tabel baris audit dari log perangkat.
 */
object LogSeverityLogic {

    enum class Level { NEUTRAL, OK, WARN, ERROR, STAGE }

    /**
     * Penimpa NETRAL: potongan baris (huruf kecil) dari emisi yang
     * terbukti BUKAN kegagalan akhir. Urutan pertama — mengalahkan
     * semua token lain di baris yang sama.
     */
    private val NEUTRAL_OVERRIDES = listOf(
        // Negasi koneksi (keadaan, bukan kegagalan; jangan sampai
        // token "terhubung" mengecatnya hijau).
        "tidak terhubung",
        "belum terhubung",
        "tidak ada perangkat",
        // Status DA yang ditoleransi protokol (sesi berlanjut).
        "ditoleransi, sesi lanjut",
        // Penolakan transfer kontrol yang alurnya berlanjut.
        "lanjut handshake",
        "ditolak perangkat (kode",
        // Pindaian fallback sesi DA (sedang menunggu perangkat).
        "sesi da (fallback):",
        "tidak ada perangkat da mode",
        "tidak ada sinkron da di koneksi brom",
        // Pembersihan sesi basi (pemulihan, bukan kegagalan).
        "sesi attach lama menempel",
        "sesi da ikut gugur",
        "dibersihkan supaya",
        "sudah lepas dari usb — dibersihkan",
        "sesi gagal-handshake dilepas otomatis",
        // Ringkasan jendela tangkapan: pengamatan berlanjut.
        "semua gagal.",
        // Vonis operasi handshake per percobaan (detail, bukan
        // vonis akhir aksi — vonis akhirnya di baris pemanggil).
        "handshake gagal sesudah",
        // B1: status ekor JUMP tak membuktikan, lanjut ke 0xC0.
        "lanjut menunggu byte sinkron",
        "status ekor tidak membuktikan",
        // Pemberitahuan percobaan ulang otomatis rantai DA (B2).
        "rantai da: mengulang",
        "rantai da: percobaan",
        // Hasil langkah di dalam rantai yang masih akan diulang.
        "belum lolos — lihat log sesi da",
        // v1.3.7 (B1): penampakan PID 0x2001 = target masih di mode
        // DA — keadaan yang dilaporkan, bukan kegagalan.
        "target masih di mode da",
        // v1.3.7 (B2): catatan sesudah Putuskan oleh pengguna —
        // informasi keadaan target, bukan kegagalan.
        "masih hidup di mode da/preloader",
        // v1.4.14: baris progres Kamakiri2 — langkah yang sedang
        // berjalan, bukan vonis. Vonis akhirnya "Kamakiri2 LOLOS"
        // (OK) atau "Kamakiri2 GAGAL" (ERROR, lewat token GAGAL).
        "kamakiri2: progres",
        // v1.3.7 (A): vonis satu baris untuk tekanan 3b ulang di
        // sesi yang sudah ditolak BOOT_TO — merahnya sudah terbit
        // di penolakan pertama; pengulangan tampil netral.
        "sudah ditolak boot_to",
    )

    /**
     * Token vonis ERROR (dicocokkan pada baris asli untuk "GAGAL"
     * peka huruf besar/kecil, sisanya huruf kecil): hanya pola
     * vonis akhir aksi yang sudah diaudit.
     */
    private val ERROR_PATTERNS = listOf(
        "ditolak brom", // SEND_DA DITOLAK BROM (tahap parameter/akhir)
        "dibatalkan:", // DIBATALKAN: cek keselamatan wizard (vonis akhir)
        "lock dibatalkan",
        "tahap 3a gagal",
        "boot_to da2 gagal",
        "rantai da gagal",
        "lompatan tidak dianggap berhasil",
        "handshake gagal — lihat log",
        "tidak dianggap berhasil",
        // Ringkasan akhir wizard yang berhenti di langkah gagal
        // (baris langkahnya sendiri juga membawa GAGAL).
        "berhenti di langkah yang gagal",
    )

    private val OK_PATTERNS = listOf(
        " ok", "okay", "berhasil", "terhubung", "terbuka",
        "lolos", "tersinkron", "diterima di sram", "terbukti",
        "selesai sukses", "sukses",
    )

    private val WARN_PATTERNS = listOf(
        "memantau", "menunggu", "mengirim", "mencoba lagi",
        "mengamati", "memindai",
    )

    /**
     * v1.4.13 (permintaan user 3 Des 2026 17:47): baris TAHAP —
     * penanda sesi/tahap ("=== … ===") dan baris progres persen
     * pengiriman ("Mengirim data: 62%", "Mengirim paket: 62%").
     * Keluhan user: log "abu-abu semuanya" — mayoritas baris memang
     * NEUTRAL; baris tahap & progres kini tampil BIRU lembut di
     * panel (pemetaan warna di UI). Pola SENGAJA sempit: kata
     * "mengirim" generik (mis. "mengirim otentikasi") tetap WARN
     * seperti sebelumnya — yang berubah hanya penanda tahap dan
     * progres persen yang eksplisit. Dicek sesudah ERROR & OK
     * (vonis tetap menang) dan sebelum WARN.
     */
    private val STAGE_PROGRESS = Regex("""mengirim (data|paket): \d+%""")

    fun classify(line: String): Level {
        val lower = line.lowercase()
        if (NEUTRAL_OVERRIDES.any { lower.contains(it) }) return Level.NEUTRAL
        if (line.contains("GAGAL") || ERROR_PATTERNS.any { lower.contains(it) }) {
            return Level.ERROR
        }
        if (OK_PATTERNS.any { lower.contains(it) }) return Level.OK
        if (line.trimStart().startsWith("===") || STAGE_PROGRESS.containsMatchIn(lower)) {
            return Level.STAGE
        }
        if (WARN_PATTERNS.any { lower.contains(it) }) return Level.WARN
        return Level.NEUTRAL
    }
}
