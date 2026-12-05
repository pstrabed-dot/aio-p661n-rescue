package com.khajat.p661nrescue.usb

/**
 * Logika murni upgrade Force Fastboot — v1.4.0 (rilis BERSIH dari
 * basis v1.3.10; tidak ada mekanisme baru di luar jalur yang sudah
 * terbukti: burst "FASTBOOT" ke preloader + reboot ADB ke
 * bootloader). Tanpa dependensi Android: semua keputusan diuji
 * offline di harness v140.
 *
 * Yang diatur di sini:
 *  - Polling sesi: ForceScreen dulu hanya bereaksi ke broadcast
 *    ATTACHED + daftar perangkat saat Start ditekan. Penampakan
 *    yang lolos dari keduanya (izin sudah diberikan sebelumnya,
 *    enumerasi ulang sesudah WAITING_FASTBOOT, perangkat ADB yang
 *    menyala normal) kini ditangkap loop polling 100 ms — pola
 *    yang sama dengan CatchLogic.AUTO_DETECT_POLL_MS di jalur
 *    BROM (jendela preloader cuma ±2,5–3 detik).
 *  - Izin USB ditolak: dulu satu penolakan = sesi buta selamanya
 *    (tidak pernah diminta lagi). Kini diminta ulang otomatis
 *    dengan cooldown, dibatasi jumlahnya, lalu berhenti jujur —
 *    pola C-B4 v1.3.0 di jalur BROM, diterapkan ke Force.
 *  - Rotasi interface burst: dulu burst menempel di interface
 *    PERTAMA yang bisa diklaim sampai perangkat lepas / 120 dtk
 *    habis; interface yang salah (menulis OK tapi tidak didengar
 *    preloader) membuang seluruh sesi. Kini tiap interface diberi
 *    irisan waktu, lalu burst pindah ke kandidat berikutnya dan
 *    berputar round-robin; kegagalan beruntun tetap vonis
 *    perangkat-lepas, tetapi hanya di interface TERAKHIR.
 *  - Ringkasan sesi satu baris untuk kartu status (HUKUM TEKS:
 *    satu baris data, bukan paragraf).
 */
object ForceFastbootLogic {

    /** Interval loop polling ForceScreen saat LISTENING/WAITING_FASTBOOT. */
    const val POLL_INTERVAL_MS = 100L

    /** Jeda minimum sebelum izin USB yang ditolak diminta ulang. */
    const val PERMISSION_COOLDOWN_MS = 10_000L

    /** Batas total percobaan minta izin per perangkat per sesi. */
    const val MAX_PERMISSION_ATTEMPTS = 3

    /** Irisan waktu burst per interface sebelum rotasi ke kandidat berikutnya. */
    const val BURST_SLICE_MS = 2_500L

    /** Anggaran total satu sesi burst (sama dengan batas lama 120 detik). */
    const val BURST_TOTAL_MS = 120_000L

    /** Jendela tunggu perangkat muncul kembali sebagai fastboot. */
    const val WAIT_FASTBOOT_MS = 45_000L

    /** Kegagalan tulis beruntun yang menandakan perangkat berhenti menjawab. */
    const val FAILURE_THRESHOLD = 6

    /**
     * Keputusan murni minta-izin-ulang: boleh TEPAT bila percobaan
     * belum habis DAN cooldown sejak penolakan terakhir sudah lewat.
     * attempts = jumlah penolakan yang sudah tercatat untuk
     * perangkat itu di sesi ini.
     */
    fun shouldReRequestPermission(attempts: Int, lastDeniedAtMs: Long, nowMs: Long): Boolean =
        attempts < MAX_PERMISSION_ATTEMPTS && nowMs - lastDeniedAtMs >= PERMISSION_COOLDOWN_MS

    /** Keputusan burst sesudah tiap tembakan / kegagalan. */
    enum class BurstAction { CONTINUE, NEXT_INTERFACE, DEVICE_GONE }

    /**
     * Keputusan murni rotasi burst:
     *  - Kegagalan beruntun mencapai ambang: perangkat berhenti
     *    menjawab. Di interface terakhir itu vonis DEVICE_GONE
     *    (perilaku lama); di interface lain, pindah dulu — bisa
     *    jadi interface ini yang mati, bukan perangkatnya.
     *  - Irisan waktu interface habis: NEXT_INTERFACE (round-robin
     *    diatur pemanggil; di interface terakhir pun NEXT berarti
     *    putaran berikutnya mulai lagi dari kandidat pertama).
     *  - Selain itu CONTINUE.
     * Kegagalan didahulukan dari irisan waktu: interface yang sudah
     * mati tidak menunggu irisan habis.
     */
    fun burstAction(elapsedOnInterfaceMs: Long, consecutiveFailures: Int, isLastInterface: Boolean): BurstAction = when {
        consecutiveFailures >= FAILURE_THRESHOLD ->
            if (isLastInterface) BurstAction.DEVICE_GONE else BurstAction.NEXT_INTERFACE
        elapsedOnInterfaceMs >= BURST_SLICE_MS -> BurstAction.NEXT_INTERFACE
        else -> BurstAction.CONTINUE
    }

    /** Satu baris ringkasan sesi untuk kartu status Force Fastboot. */
    fun sessionSummary(cycles: Int, shots: Int, elapsedMs: Long): String =
        "Siklus preloader: %d • Tembakan: %d • Sesi: %d dtk".format(cycles, shots, elapsedMs / 1000)
}
