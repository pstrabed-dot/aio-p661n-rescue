package com.khajat.p661nrescue.usb

/**
 * Logika murni Switch READY v2 + tahapan visual Force Fastboot —
 * v1.4.3 (fokus Force Fastboot & Flasher; BROM diparkir).
 *
 * v1.4.1: percobaan switch READY maksimal SATU kali per burst(),
 * di interface pertama yang berhasil diklaim, jendela berburu
 * kaku [AupSwitchLogic.READY_WINDOW_MS] (600 ms). Kelemahan yang
 * diakui di rilis itu: READY yang muncul di interface lain atau
 * telat dari 600 ms tidak pernah dicoba lagi di siklus yang sama.
 *
 * v2 (keputusan murni di sini, eksekusi di PreloaderBurst):
 *  - Percobaan switch boleh SATU kali per interface yang diklaim
 *    di dalam satu burst(); burst() baru (= siklus preloader
 *    baru) mereset daftarnya — jadi percobaan ikut tiap interface
 *    DAN tiap siklus, bukan sekali seumur sesi.
 *  - Jendela berburu ADAPTIF: percobaan ke-n mendapat jendela
 *    [huntWindowMs] yang tumbuh dari basis 600 ms dan dibatasi
 *    [MAX_HUNT_WINDOW_MS] — READY yang telat di interface
 *    berikutnya masih sempat tertangkap tanpa memakan seluruh
 *    irisan burst interface itu.
 *  - GERBANG MUTLAK TIDAK BERUBAH: urutan switch hanya jalan
 *    bila banner READY benar-benar tertangkap di percobaan itu
 *    (AupSwitchLogic.ReadyScanner), dan vonis sukses tetap
 *    re-enumerasi fastboot + jawaban getvar di ForceScreen.
 *
 * Tanpa dependensi Android: semua keputusan diuji offline.
 */
object SwitchReadyV2Logic {

    /** Kenaikan jendela berburu per percobaan berikutnya (ms). */
    const val HUNT_WINDOW_STEP_MS = 400L

    /** Batas atas jendela berburu READY per percobaan (ms). */
    const val MAX_HUNT_WINDOW_MS = 2_000L

    /**
     * Jendela berburu READY untuk percobaan ke-[attemptIndex]
     * (0 = percobaan pertama di burst ini): basis
     * [AupSwitchLogic.READY_WINDOW_MS], tumbuh per langkah,
     * dibatasi MAX. attemptIndex negatif diperlakukan sebagai 0.
     */
    fun huntWindowMs(attemptIndex: Int): Long {
        val idx = maxOf(0, attemptIndex)
        return minOf(AupSwitchLogic.READY_WINDOW_MS + HUNT_WINDOW_STEP_MS * idx, MAX_HUNT_WINDOW_MS)
    }

    /**
     * Keputusan murni: bolehkah percobaan switch jalan di
     * interface ini? Boleh tepat bila interface itu belum pernah
     * dicoba di burst() ini. [attemptedInterfaceIds] adalah
     * daftar id interface yang sudah dicoba pemanggil.
     */
    fun shouldAttemptOnInterface(attemptedInterfaceIds: Set<Int>, interfaceId: Int): Boolean =
        interfaceId !in attemptedInterfaceIds

    /** Indeks percobaan berikutnya = jumlah interface yang sudah dicoba. */
    fun nextAttemptIndex(attemptedInterfaceIds: Set<Int>): Int = attemptedInterfaceIds.size
}

/**
 * Tahapan visual Force Fastboot (stepper v1.4.3): enam tahap
 * tetap, dipetakan murni dari keadaan sesi + penanda READY/switch
 * yang dicatat ForceScreen dari log burst. Pemetaan di sini
 * supaya UI tinggal menggambar dan logika tahapnya teruji
 * offline. SUCCESS/FAILED adalah tahap akhir (Menunggu Fastboot
 * digantikan vonisnya).
 */
object ForceStageLogic {

    enum class Stage { LISTENING, PRELOADER_CAUGHT, READY_CAUGHT, SWITCH_SENT, WAITING_FASTBOOT, DONE }

    val STAGE_LABELS: List<String> = listOf(
        "Listening", "Preloader", "READY", "Switch", "Fastboot", "Result",
    )

    /**
     * Indeks tahap aktif (0..5) dari nama keadaan sesi
     * (SessionState di MainActivity, dilewatkan sebagai string
     * supaya logika ini tidak bergantung Compose) + penanda
     * READY tertangkap / switch terkirim di siklus berjalan.
     * Keadaan tak dikenal = tahap Listening.
     */
    fun activeStageIndex(sessionState: String, readyCaught: Boolean, switchSent: Boolean): Int = when {
        sessionState == "SUCCESS" || sessionState == "FAILED" -> 5
        sessionState == "WAITING_FASTBOOT" -> 4
        sessionState == "BURSTING" && switchSent -> 3
        sessionState == "BURSTING" && readyCaught -> 2
        sessionState == "BURSTING" -> 1
        else -> 0
    }

    /**
     * Tahap selesai: sebelum tahap akhir, tahap sebelum yang
     * aktif sudah terlewati. Di tahap akhir (Result): hanya
     * sukses yang menuntaskan 0..4 — gagal TIDAK menuntaskan
     * tahap yang tidak pernah tercapai (mis. fastboot tidak
     * pernah menjawab sesudah switch).
     */
    fun stageDone(index: Int, activeIndex: Int, success: Boolean): Boolean =
        if (activeIndex == 5) success && index < 5 else index < activeIndex
}
