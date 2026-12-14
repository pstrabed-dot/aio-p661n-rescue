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

    enum class Level { NEUTRAL, OK, WARN, ERROR, STAGE, EVENT, QUERY, DETAIL }

    /**
     * Penimpa NETRAL: potongan baris (huruf kecil) dari emisi yang
     * terbukti BUKAN kegagalan akhir. Urutan pertama — mengalahkan
     * semua token lain di baris yang sama.
     */
    private val NEUTRAL_OVERRIDES = listOf(
        // v1.4.17 (item 14 — seluruh isi aplikasi jadi Bahasa
        // Inggris atas perintah user 6 Des): daftar ini kini
        // memuat padanan Inggris dari emisi yang sama; makna &
        // urutannya TIDAK berubah dari versi Indonesianya.
        // Connection negation (a state, not a failure; must not
        // let the "connected" token paint it green).
        "not connected",
        "no device",
        // DA statuses tolerated by the protocol (session goes on).
        "tolerated, session continues",
        // Control-transfer rejections whose flow continues.
        "continuing handshake",
        "rejected by the device (code",
        // DA session fallback scan (waiting for the device).
        "da session (fallback):",
        "no da mode device",
        "no da sync on the brom connection",
        // Stale session cleanup (recovery, not a failure).
        "old attach session still attached",
        "da session dropped with it",
        "cleaned up so",
        "already gone from usb \u2014 cleaned up",
        "failed-handshake session released automatically",
        // Capture window summary: observation continues.
        "all failed.",
        // Per-attempt handshake verdicts (detail, not the
        // action's final verdict \u2014 that is on the caller line).
        "handshake failed after",
        // B1: JUMP trailing status proves nothing, on to 0xC0.
        "continuing to wait for the sync byte",
        "trailing status proves nothing",
        // Automatic retry notice of the DA chain (B2).
        "da chain: retrying",
        "da chain: attempt",
        // A step result inside a chain that will be retried.
        "not passed yet \u2014 see the da session log",
        // v1.3.7 (B1): PID 0x2001 sighting = target still in DA
        // mode \u2014 a reported state, not a failure.
        "target still in da mode",
        // v1.3.7 (B2): note after a user Disconnect \u2014 target
        // state information, not a failure.
        "still alive in da/preloader mode",
        // v1.4.14: Kamakiri2 progress line \u2014 a step in
        // progress, not a verdict. Its final verdict is
        // "Kamakiri2 PASSED" (OK) or "Kamakiri2 FAILED"
        // (ERROR, via the FAILED token).
        "kamakiri2: progress",
        // v1.3.7 (A): one-line verdict for a repeated 3b push in
        // a session already rejected by BOOT_TO \u2014 its red was
        // already issued at the first rejection; repeats show
        // neutral.
        "already rejected by boot_to",
    )

    /**
     * Token vonis ERROR (dicocokkan pada baris asli untuk "GAGAL"
     * peka huruf besar/kecil, sisanya huruf kecil): hanya pola
     * vonis akhir aksi yang sudah diaudit.
     */
    private val ERROR_PATTERNS = listOf(
        // v1.4.17: padanan Inggris dari pola vonis yang sama.
        "rejected by brom", // SEND_DA REJECTED BY BROM (parameter/final stage)
        "cancelled:", // CANCELLED: wizard safety check (final verdict)
        "lock cancelled",
        "stage 3a failed",
        "boot_to da2 failed",
        "da chain failed",
        "jump not counted as successful",
        "handshake failed \u2014 see the log",
        "not counted as successful",
        // Wizard final summary stopping at a failed step (the
        // step line itself also carries FAILED).
        "stopped at the failed step",
    )

    private val OK_PATTERNS = listOf(
        // v1.4.17: padanan Inggris dari token sukses yang sama.
        " ok", "okay", "successful", "succeeded", "connected",
        "opened", "passed", "in sync", "accepted in sram",
        "proven", "finished successfully",
        // Hasil nyata yang dulu tenggelam NEUTRAL — kata
        // penyelesaian & hasil bacaan generik. Dicek SESUDAH
        // EVENT/DETAIL/QUERY, jadi baris paket mentah & hasil
        // query tidak ikut hijau.
        "done", "read back",
    )

    private val WARN_PATTERNS = listOf(
        // v1.4.17: kosakata proses Inggris tetap (glosarium
        // item 14) + baris status kode tengah jalan
        // ("status 0x…") — AMBER di panel, bukan abu. Penimpa
        // NEUTRAL "keadaan" tetap menang karena dicek awal.
        "listening", "waiting", "sending", "retrying",
        "observing", "scanning", "reading", "connecting",
        "reconnecting",
        "status 0x",
    )

    /**
     * v1.4.17 (planning warna log berkelompok 6 Des 2026,
     * referensi log AUP user): EVENT perangkat — baris momen
     * USB/perangkat (colok, lepas, tertangkap, tersambung).
     * Di panel tampil UNGU lembut, dan baris DETAIL sesudahnya
     * di dalam blok yang sama ikut ungu (pewarisan di pemanggil
     * panel, bukan di sini). Dicek sesudah ERROR, sebelum OK:
     * "USB terhubung:" adalah event, bukan vonis hijau.
     * Daftar dari audit log nyata ekspor user (aio-p661n-log-*).
     */
    private val EVENT_PATTERNS = listOf(
        "usb connected",
        "usb disconnected",
        "auto-detect: seen",
        "auto-detect: gone",
        "auto-detect: device",
        "caught",
        "connected to vid",
        "fastboot device detected",
        "device detected",
        "connection agent =",
    )

    /**
     * v1.4.17: QUERY & HASIL BACAAN — pertanyaan ke perangkat
     * dan data yang dibaca balik (getvar, info storage, PGPT,
     * identitas BROM mentah, blok Tes BROM). Di panel tampil
     * ORANYE, blok hasil di bawahnya ikut oranye lewat
     * pewarisan DETAIL. Dari audit log nyata user.
     */
    private val QUERY_PATTERNS = listOf(
        "getvar",
        "asking for",
        "storage:",
        "pgpt",
        "cid =",
        "lun =",
        "lu0 =", "lu1 =", "lu2 =",
        "raw:",
        "brom test:",
        "hw code",
        "soc id",
        "me id",
        "target config",
    )

    /**
     * v1.4.17: DETAIL teknis mentah — lalu lintas paket &
     * gema per percobaan. Di panel tampil abu REDUP, atau
     * MEWARISI warna blok induknya (EVENT/QUERY) bila baris
     * sebelumnya adalah event/query (pewarisan di pemanggil).
     * Dicek sebelum OK/QUERY supaya "TX paket selesai…"
     * tidak kehijauan dan tidak keoranyean.
     */
    private val DETAIL_PATTERNS = listOf(
        "rx packet",
        "tx packet",
        "wrong echo",
        "stale bytes",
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
    private val STAGE_PROGRESS = Regex("""sending (data|packet): \d+%""")

    fun classify(line: String): Level {
        val lower = line.lowercase()
        if (NEUTRAL_OVERRIDES.any { lower.contains(it) }) return Level.NEUTRAL
        if (line.contains("FAILED") || ERROR_PATTERNS.any { lower.contains(it) }) {
            return Level.ERROR
        }
        // v1.4.17: kelompok baru (EVENT -> DETAIL -> QUERY)
        // disisipkan di antara ERROR dan OK — urutan ini yang
        // menjaga Hukum Warna: merah tetap HANYA pola ERROR
        // persis di atas, penimpa NEUTRAL "keadaan" tetap menang
        // paling awal, dan baris mentah tidak menelan vonis.
        if (EVENT_PATTERNS.any { lower.contains(it) }) return Level.EVENT
        if (DETAIL_PATTERNS.any { lower.contains(it) }) return Level.DETAIL
        if (QUERY_PATTERNS.any { lower.contains(it) }) return Level.QUERY
        if (OK_PATTERNS.any { lower.contains(it) }) return Level.OK
        if (line.trimStart().startsWith("===") || STAGE_PROGRESS.containsMatchIn(lower)) {
            return Level.STAGE
        }
        if (WARN_PATTERNS.any { lower.contains(it) }) return Level.WARN
        return Level.NEUTRAL
    }
}
