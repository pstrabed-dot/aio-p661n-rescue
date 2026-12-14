package com.khajat.p661nrescue.usb

/**
 * Logika murni Linecode / Kamakiri2 untuk MT6833 (hw_code 0x989) —
 * v1.0, dari SPEC-LINECODE-IMPLEMENTASI.md (ekstraksi eksak kode
 * mtkclient `kamakiri2.py` + Penumbra `linecode.rs`; kedua tool
 * sepakat pada parameter & urutan primitif). File ini TANPA
 * dependensi Android: isinya konstanta, perhitungan urutan nilai
 * kontrol CDC, vonis Tahap 1, dan mesin gerbang tangga. Yang
 * menggerakkan byte di kabel USB adalah BromClient.
 *
 * Status bukti: [K] terbukti dari kode dua implementasi referensi +
 * uji offline. BELUM PERNAH dijalankan ke perangkat — vonis hidup/
 * mati bug CDC di unit user adalah hasil uji perangkat, bukan janji.
 */
object LinecodeLogic {

    // ---- Parameter 0x989 (spec §1; brom_config.py:1665-1682 + kamakiri.csv) ----
    const val HW_CODE = 0x989
    const val WDT = 0x10007000
    const val PTR_USBDL = 0xDFE0
    const val PTR_DA = 0xE4A0
    const val CERT_ADDR = 0x100A00
    const val DA_PAYLOAD_ADDR = 0x201000

    /** Payload BROM mtkclient (aset aplikasi: assets/mt6833_payload.bin). */
    const val PAYLOAD_SIZE = 612
    const val PAYLOAD_SHA256 = "921590545eadd986ebdb152e268afea672e0d0930c43a0b25c5743623569ef03"

    /**
     * LUBANG-1 spec: wValue GET_DESCRIPTOR pemicu berbeda antar-tool
     * (mtkclient 0x02FF vs Penumbra 0x0200). Keputusan spec: bawaan
     * 0x02FF (jalur yang terbukti di log #1001), fallback 0x0200.
     */
    const val WVALUE_PRIMARY = 0x02FF
    const val WVALUE_FALLBACK = 0x0200

    /** Status primitif 0xDA "Kamakiri2 failed, cache issue" (spec §2.3). */
    const val STATUS_CACHE_ISSUE = 0x1A1D

    /**
     * Urutan nilai `val` untuk panggilan ctrl_sequence di dalam SATU
     * operasi da_read/da_write pada [address] (spec §2.4 langkah 1-2,
     * diverifikasi ke kamakiri2.py:44-55):
     *  - selalu: ptr_da+5, ptr_da+6, ptr_da+7 (0xE4A5..0xE4A7)
     *  - address < 0x40: ptr_da-2, -3, -4, -5 (0xE49E..0xE49B)
     *  - address >= 0x40: ptr_da-2, -3, -4 (0xE49E..0xE49C)
     * Urutan & jumlah TIDAK boleh diubah/digabung/di-cache antar
     * operasi — pointer internal BROM bergeser kumulatif.
     */
    fun ctrlValsForOp(address: Int, ptrDa: Int = PTR_DA): List<Int> {
        val vals = mutableListOf(ptrDa + 5, ptrDa + 6, ptrDa + 7)
        if (address < 0x40) {
            for (i in 0..3) vals += ptrDa - 6 + (4 - i)
        } else {
            for (i in 0..2) vals += ptrDa - 5 + (3 - i)
        }
        return vals
    }

    /** Alamat efektif yang dikirim ke primitif 0xDA (spec §2.4 langkah 2). */
    fun effectiveAddress(address: Int): Int = if (address < 0x40) address else address - 0x40

    /** Vonis Tahap 1 dari dua bacaan da_read(PTR_USBDL, 4). */
    enum class T1Verdict { ALIVE, DEAD, INCONCLUSIVE }

    /**
     * Bukti sukses objektif spec §6 Tahap 1: nilai di 0xDFE0 terbaca,
     * bukan 0, dan konsisten antar dua bacaan. Nilai 0 pada bacaan
     * yang berhasil = bug tidak hidup / BROM ter-patch (vonis DEAD —
     * hasil sah, bukan kegagalan aplikasi). Error/konsistensi gagal
     * = INCONCLUSIVE (ulangi dari sesi BROM baru).
     */
    fun verdictT1(first: Int?, second: Int?): T1Verdict = when {
        first == null || second == null -> T1Verdict.INCONCLUSIVE
        first == 0 && second == 0 -> T1Verdict.DEAD
        first == second -> T1Verdict.ALIVE
        else -> T1Verdict.INCONCLUSIVE
    }

    fun verdictT1Label(verdict: T1Verdict): String = when (verdict) {
        T1Verdict.ALIVE -> "The CDC bug is ALIVE on this unit — the ptr_usbdl value reads consistently. Stage 2 is open."
        T1Verdict.DEAD -> "The CDC bug is NOT alive on this unit (0xDFE0 read = 0) — the Linecode path is dead for this unit. This is a verdict proven from the device, not an assumption."
        T1Verdict.INCONCLUSIVE -> "Reads inconsistent/failed — no verdict yet. Replug into a fresh BROM session and repeat Stage 1."
    }

    // ------------------------------------------------------------------
    // Mesin gerbang tangga (spec §6): T1 -> T2 -> Kirim DA -> T3a -> T3b.
    // Setiap tahap hanya terbuka sesudah tahap sebelumnya sukses di
    // SESI yang sama. Putus koneksi = semua gerbang gugur.
    // ------------------------------------------------------------------
    data class LadderState(
        val t1Passed: Boolean = false,
        val t2Passed: Boolean = false,
        val daJumped: Boolean = false,
        val t3aPassed: Boolean = false,
        val t3bPassed: Boolean = false,
        /**
         * v1.2.0: lompatan DA KLASIK (di luar tangga — dari sesi
         * BROM tanpa Tahap 2, atau dari sesi PRELOADER dengan DA
         * terpin hash) juga membuka Tahap 3a, sama seperti lompatan
         * tangga. Bendera TERPISAH dari [daJumped] supaya riwayat
         * jalurnya tercatat; sejak v1.3.6 ia TIDAK lagi membatasi
         * Tahap 3b (lihat canRunT3b).
         */
        val classicDaJumped: Boolean = false,
    )

    fun canRunT1(handshakeOk: Boolean, hwCode: Int?): Boolean =
        handshakeOk && hwCode == HW_CODE

    /**
     * Gerbang tahap sesi untuk T1 (v1.1.0): HW code hanya membuka
     * T1 bila dibaca dari sesi tahap BROM murni (PID 0x0003). HW code
     * yang terbaca dari sesi PRELOADER (0x2000) dikembalikan sebagai
     * null — secara struktural sesi preloader TIDAK BISA membuka
     * T1/T2/Kirim DA, seberapa pun bagusnya bacaannya. Ini fungsi
     * satu-satunya yang boleh mengisi hwCodeRead tangga di UI.
     */
    fun unlockHwCodeForT1(stage: BromReadOnlyLogic.MtkStage, hwCode: Int?): Int? =
        if (stage == BromReadOnlyLogic.MtkStage.BROM) hwCode else null

    /** T2 TERKUNCI sampai T1 sukses di sesi yang sama (keputusan user 27 Nov: bertahap). */
    fun canRunT2(state: LadderState): Boolean = state.t1Passed && !state.t2Passed

    /** Kirim DA di dalam tangga hanya sesudah T2 (DA1 ter-ikat-hash hanya sah di BROM ter-defuse). */
    fun canSendDaInLadder(state: LadderState): Boolean = state.t2Passed

    /**
     * Tahap 3a (sinkron DA1 + info storage, read-only) terbuka oleh
     * lompatan DA mana pun di sesi ini: lompatan tangga (Tahap 2 ->
     * Kirim DA) ATAU lompatan klasik v1.2.0 (Kirim DA klasik dari
     * sesi BROM, atau dari sesi PRELOADER dengan DA terpin hash).
     */
    fun canRunT3a(state: LadderState): Boolean =
        (state.daJumped || state.classicDaJumped) && !state.t3aPassed

    /**
     * Tahap 3b (upload DA2 + baca PGPT, read-only) — v1.3.6 (A):
     * gerbang DIBUKA untuk sesi klasik. Dulu menuntut Tahap 2
     * (t2Passed) dengan alasan "DA2 ter-patch hanya boleh di-upload
     * ke BROM yang ter-defuse" — gerbang itu lahir SEBELUM sesi DA1
     * klasik terbukti di perangkat. Di alur acuan XFlash (mtkclient
     * xflash_lib.upload_da + Penumbra da/xflash), bootToDa2 berjalan
     * DARI sesi DA1 yang sudah tersinkron, dari jalur masuk mana
     * pun; tidak ada syarat Linecode. Sesudah T3a lolos di perangkat
     * dari sesi klasik (29 Nov 2026, log 20261129-090004), gerbang
     * lama hanya menyisakan tombol abu-abu tanpa dasar protokol.
     * Syarat kini: 3a lolos sesi ini (yang hanya bisa terpasang
     * sesudah sinkron DA1 + info storage terbaca) dan 3b belum
     * lolos; gerbang sesi tersinkron hidup ditegakkan UI
     * (daSession.sessionSynced). Backup tetap di belakang 3b.
     */
    fun canRunT3b(state: LadderState): Boolean =
        state.t3aPassed && !state.t3bPassed

    /** Backup NVRAM/NVDATA hanya bila sesi T3b hidup (PGPT terbaca dari DA2). */
    fun canBackup(state: LadderState): Boolean = state.t3bPassed

    fun onT1Passed(state: LadderState): LadderState = state.copy(t1Passed = true)
    fun onT2Passed(state: LadderState): LadderState = state.copy(t2Passed = true)
    fun onDaJumped(state: LadderState): LadderState = state.copy(daJumped = true)
    fun onClassicDaJumped(state: LadderState): LadderState = state.copy(classicDaJumped = true)
    fun onT3aPassed(state: LadderState): LadderState = state.copy(t3aPassed = true)
    fun onT3bPassed(state: LadderState): LadderState = state.copy(t3bPassed = true)

    /** Putus koneksi / ganti perangkat = tangga mulai dari nol. */
    fun onDisconnect(state: LadderState): LadderState = LadderState()

    /**
     * Putus SESI DA (audit total #2 lubang #2, v1.0.1): tahap yang
     * buktinya milik sesi DA — 3a & 3b — gugur, sama seperti putus
     * BROM menggugurkan tangga. Sesudah ini Backup terkunci lagi
     * sampai T3b lolos di sesi DA yang BARU. Tahap BROM (T1, T2,
     * lompatan DA) TIDAK ikut gugur: perangkat & perjalanan sesinya
     * sama, yang berganti hanya koneksi USB sesi DA — dan T3a memang
     * harus bisa diulang untuk menyinkronkan sesi baru itu.
     */
    fun onDaSessionDisconnect(state: LadderState): LadderState =
        state.copy(t3aPassed = false, t3bPassed = false)

    // ------------------------------------------------------------------
    // v1.2.0 — Gerbang Kirim DA KLASIK menurut tahap sesi.
    //
    // Dasar perangkat (terbukti 28 Nov 2026, log ekspor user): unit
    // user terbaca SBC AKTIF / SLA NONAKTIF / DAA AKTIF (config
    // 0x00000005) dari sesi PRELOADER yang ditahan — persis profil
    // "DAA on, SLA off" yang DA bertanda tangannya bisa jalan. Alur
    // standar SP Flash Tool / mtkclient memang mengirim DA lewat
    // port preloader; gerbang lama (Kirim DA hanya dari sesi BROM)
    // lebih ketat dari alur acuan itu. v1.2.0 melonggarkan SATU
    // jalur ini dengan syarat keras:
    //  - Sesi BROM: aturan lama persis (file DA mana pun boleh;
    //    cabang tangga ter-patch diatur terpisah oleh t2Passed).
    //  - Sesi PRELOADER: HANYA file yang SHA-256 utuhnya PERSIS
    //    MT6833_2.bin terpin (DaPatchLogic.EXPECTED_CONTAINER_SHA256)
    //    — DA Transsion bertanda tangan yang DAA-nya sedang diuji.
    //    File lain ditolak bernama (PRELOADER_PINNED_ONLY).
    //  - Tahap lain (DA_MODE / tidak ada sesi): tidak ada Kirim DA.
    // DA yang dikirim jalur klasik hanya dimuat ke SRAM target;
    // gerbang ini tidak menambah kemampuan tulis flash apa pun, dan
    // TIDAK membuka T1/T2 (keduanya tetap menuntut sesi BROM lewat
    // unlockHwCodeForT1).
    // ------------------------------------------------------------------
    enum class ClassicDaVerdict { ALLOWED, NO_SESSION, NO_FILE, PRELOADER_PINNED_ONLY }

    fun classicDaVerdict(
        stage: BromReadOnlyLogic.MtkStage?,
        handshakeOk: Boolean,
        hasFile: Boolean,
        pinnedHashMatches: Boolean,
    ): ClassicDaVerdict = when {
        stage != BromReadOnlyLogic.MtkStage.BROM &&
            stage != BromReadOnlyLogic.MtkStage.PRELOADER -> ClassicDaVerdict.NO_SESSION
        !handshakeOk -> ClassicDaVerdict.NO_SESSION
        !hasFile -> ClassicDaVerdict.NO_FILE
        stage == BromReadOnlyLogic.MtkStage.PRELOADER && !pinnedHashMatches ->
            ClassicDaVerdict.PRELOADER_PINNED_ONLY
        else -> ClassicDaVerdict.ALLOWED
    }

    fun canSendClassicDa(
        stage: BromReadOnlyLogic.MtkStage?,
        handshakeOk: Boolean,
        hasFile: Boolean,
        pinnedHashMatches: Boolean,
    ): Boolean = classicDaVerdict(stage, handshakeOk, hasFile, pinnedHashMatches) ==
        ClassicDaVerdict.ALLOWED
}
