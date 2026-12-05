package com.khajat.p661nrescue.usb

/**
 * Logika murni keandalan TANGKAPAN (catch) preloader/BROM —
 * v1.2.4, dari bedah timing dua log perangkat 28 Nov 2026
 * (12:44 log 124609 + 14:43 log 144342). Tanpa dependensi
 * Android: semua keputusan diuji offline di harness v124.
 *
 * Angka terukur yang menjadi dasar (STATUS.md, seksi bedah
 * tangkapan v1.2.4):
 *  - Tangkapan sukses (7x di dua log): terlihat -> tersambung ->
 *    byte handshake pertama, semua < 1 detik.
 *  - Penampakan preloader TANPA sesi tertahan hidup cuma
 *    ±2,5–3 detik (selisih terlihat->lepas di 9 jendela gagal),
 *    jadi seluruh anggaran tangkapan memang sesempit itu.
 *  - Kegagalan 14:39:50: controlTransfer SET_LINE_CODING
 *    memblokir ±3 detik (timeout parameter 250 ms TIDAK
 *    dihormati kernel untuk transfer kontrol ke perangkat yang
 *    sedang lepas) — byte handshake pertama baru dicoba di
 *    detik ke-4 dan gagal tulis.
 *  - Kegagalan senyap (9 jendela): sesi lama yang perangkatnya
 *    sudah lepas tidak dibersihkan, gerbang `client == null`
 *    di loop Auto-Detect menghalangi connect() tanpa jejak.
 *
 * Model acuan: mtkclient Port.py — run_handshake(retries=5)
 * dengan timeout per byte 500 ms + flush byte basi sebelum
 * retry, dan loop connect `while not self.cdc.connected` yang
 * mengulang SELURUH sambung+handshake selama port masih ada,
 * bukan menunggu colok ulang.
 */
object CatchLogic {

    /**
     * Interval polling loop Auto-Detect. Nilai lama 500 ms bisa
     * membuang sampai setengah detik dari jendela ±2,5–3 detik
     * sebelum connect() bahkan dimulai; 100 ms membuat latensi
     * deteksi tidak berarti dibanding anggaran jendela, dengan
     * biaya hanya membaca deviceList.
     */
    const val AUTO_DETECT_POLL_MS = 100L

    /** Batas percobaan sambung+handshake dalam SATU jendela penampakan. */
    const val MAX_CATCH_ATTEMPTS = 5

    /**
     * Batas umur satu jendela tangkapan (ms). Penampakan nyata
     * berakhir jauh lebih cepat (±3 dtk) karena perangkat lepas;
     * batas ini pengaman supaya loop tidak berputar selamanya
     * pada enumerasi yang anehnya tidak lepas-lepas.
     */
    const val CATCH_WINDOW_MS = 15000L

    /**
     * Watchdog persiapan CDC (SET_LINE_CODING +
     * SET_CONTROL_LINE_STATE) di handshake(). Persiapan itu
     * bagian dari jalur tangkapan yang TERBUKTI sukses (selalu
     * dieksekusi sebelum handshake di 7 tangkapan sukses, kembali
     * cepat tanpa penolakan), jadi TIDAK dibuang — tapi ia
     * best-effort menurut definisinya sendiri, dan satu
     * controlTransfer yang memblokir ±3 detik pernah membunuh
     * tangkapan 14:39:50. Persiapan jalan di thread pekerja;
     * handshake menunggu paling lama nilai ini, lalu lanjut ke
     * byte handshake apa pun status persiapannya (transfernya
     * tetap berjalan di latar di endpoint kontrol, terpisah dari
     * endpoint bulk tempat byte handshake lewat).
     */
    const val SETUP_WATCHDOG_MS = 400L

    /**
     * Keputusan murni retry tangkapan: ulang sambung+handshake
     * di jendela yang sama TEPAT bila perangkatnya masih
     * ter-enumerasi, percobaan belum habis, dan jendela belum
     * kedaluwarsa. Perangkat lepas = jendela mati = berhenti
     * jujur (tidak ada retry ke perangkat hantu).
     */
    fun shouldRetryCatch(attemptsUsed: Int, deviceStillPresent: Boolean, windowElapsedMs: Long): Boolean =
        deviceStillPresent && attemptsUsed < MAX_CATCH_ATTEMPTS && windowElapsedMs < CATCH_WINDOW_MS

    /**
     * v1.3.5: gerbang retry tangkapan sesudah kegagalan handshake
     * yang membawa tanda tangan gema-tidak-terbalik
     * (BromReadOnlyLogic.isUninvertedEcho). Tanda tangan itu
     * terbukti persisten di seluruh jendela (log 29 Nov 07:43:
     * ±25 percobaan per jendela, beberapa jendela, semua sama) —
     * mengulang di jendela yang sama hanya membanjiri log dan
     * menahan pengguna; tangkapan harus berhenti, sesi dilepas,
     * dan pengguna dipandu colok ulang. Kegagalan bentuk lain
     * mengikuti aturan shouldRetryCatch yang lama persis.
     */
    fun shouldRetryCatchAfterFailure(attemptsUsed: Int, deviceStillPresent: Boolean, windowElapsedMs: Long, uninvertedEcho: Boolean): Boolean =
        !uninvertedEcho && shouldRetryCatch(attemptsUsed, deviceStillPresent, windowElapsedMs)

    /**
     * Keputusan murni pembersihan sesi tertahan yang BASI:
     * sesi BROM/preloader yang ditahan aplikasi hanya sah selama
     * perangkatnya masih ter-enumerasi. Bila perangkatnya sudah
     * tidak ada di daftar USB, sesi itu mayat — dan selama ia
     * tidak dibersihkan, gerbang `client == null` di loop
     * Auto-Detect menghalangi semua tangkapan berikutnya tanpa
     * jejak (9 jendela gagal senyap di log 28 Nov).
     */
    fun heldSessionIsStale(sessionHeld: Boolean, heldDeviceStillPresent: Boolean): Boolean =
        sessionHeld && !heldDeviceStillPresent

    /**
     * v1.3.7 (B3): kunci anti-tangkap-ulang sesudah pengguna menekan
     * Putuskan. Bukti perangkat v1.3.6 (29 Nov 10:37:12): target
     * yang masih tercolok ditangkap ulang loop Auto-Detect di detik
     * yang sama sesudah Putuskan, lalu handshake ke preloader yang
     * sudah tidak mendengarkan (tulis 0xA0 ditolak, 5/5 gagal).
     * Selama perangkat yang sama TERUS terlihat, tangkapan otomatis
     * ke PID itu diblokir; colok manual (tombol Hubungkan) tidak
     * lewat gerbang ini. Pola sama dengan kunci gema-tidak-terbalik
     * v1.3.5, kunci terpisah karena pemicunya beda (keputusan
     * pengguna, bukan tanda tangan perangkat).
     */
    fun disconnectLatchBlocks(latchPid: Int?, candidatePid: Int): Boolean =
        latchPid != null && latchPid == candidatePid

    /**
     * Kunci Putuskan lepas begitu PID-nya hilang dari daftar USB —
     * colok ulang sesudah hilang adalah penampakan baru yang sah
     * dan ditangkap normal (pola lepas yang sama dengan v1.3.5).
     */
    fun disconnectLatchClears(latchPid: Int?, presentPids: Set<Int>): Boolean =
        latchPid != null && latchPid !in presentPids
}
