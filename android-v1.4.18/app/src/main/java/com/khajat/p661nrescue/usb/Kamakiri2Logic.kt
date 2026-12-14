package com.khajat.p661nrescue.usb

/**
 * v1.4.14 — logika murni "BROM Patch (Kamakiri2)" untuk
 * MT6833 (hw_code 0x0989) / itel P55 5G (P661N).
 *
 * Isi file ini TANPA dependensi Android: tabel parameter 0x989,
 * pin payload, vonis per langkah (OK / GAGAL / TRANSPORT), gerbang
 * sesi (BROM 0x0003 SAJA), alasan penolakan per tahap sesi, dan
 * pin identitas kontainer pasangan.
 *
 * Batas keras yang ditegakkan file ini:
 *  - Preloader (0x2000) TIDAK PERNAH membuka mode ini. Unit harus
 *    sudah parkir di BROM karena jalannya sendiri.
 *  - Tidak ada perintah crash preloader, tidak ada penambalan DA
 *    di jalur ini (kontainer pasangan SUDAH ter-patch), dan DA2
 *    stok tidak dipakai.
 *
 * Status bukti: [K] konstanta & pin diverifikasi offline terhadap
 * berkas nyata (kontainer pasangan + payload mtkclient). Urutan
 * kabel BELUM dijalankan ke perangkat mana pun — UNSETTLED.
 */
object Kamakiri2Logic {

    // ---- Tabel parameter 0x989 (LinecodeLogic / brom_config.py) ----
    const val HW_CODE = 0x989
    const val WDT = 0x10007000
    const val PTR_USBDL = 0xDFE0
    const val PTR_DA = 0xE4A0
    const val PAYLOAD_ADDR = 0x100A00
    const val DA_LOAD_ADDR = 0x200000
    const val DA2_LOAD_ADDR = 0x40000000

    data class Param(val name: String, val value: Long, val note: String)

    /** Tabel parameter yang dipakai mode ini — satu sumber untuk UI & harness. */
    val PARAMS_0X989: List<Param> = listOf(
        Param("HW_CODE", HW_CODE.toLong(), "MT6833 / Dimensity 6080 (P661N)"),
        Param("WDT", WDT.toLong(), "watchdog register; da_read priming address"),
        Param("PTR_USBDL", PTR_USBDL.toLong(), "BROM ptr_send slot (read at +8)"),
        Param("PTR_DA", PTR_DA.toLong(), "pointer register access 0xDA"),
        Param("PAYLOAD_ADDR", PAYLOAD_ADDR.toLong(), "612-byte payload loaded in SRAM"),
        Param("DA_LOAD_ADDR", DA_LOAD_ADDR.toLong(), "DA1 load address (SEND_DA/JUMP_DA)"),
        Param("DA2_LOAD_ADDR", DA2_LOAD_ADDR.toLong(), "DA2 load address (BOOT_TO)"),
        Param("PATCH_OFFSET", PATCH_OFFSET.toLong(), "patch marker offset in DA2 (nosig)"),
    )

    // ---- Payload mtkclient (aset aplikasi) ----
    // Nilai HARUS sama dengan LinecodeLogic.PAYLOAD_SIZE / PAYLOAD_SHA256;
    // kesamaan itu diuji harness, bukan dijamin oleh kompilator.
    const val PAYLOAD_SIZE = 612
    const val PAYLOAD_SHA256 =
        "921590545eadd986ebdb152e268afea672e0d0930c43a0b25c5743623569ef03"

    // ---- Protokol payload (wire bytes, bukan tafsir angka) ----
    val HANDSHAKE_SEND = byteArrayOf(0xA0.toByte(), 0x0A, 0x50, 0x05)
    val HANDSHAKE_ECHO = byteArrayOf(0x5F, 0xF5.toByte(), 0xAF.toByte(), 0xFA.toByte())
    /** ACK payload di kabel: A1 A2 A3 A4 (mtkclient pack(">I", 0xA1A2A3A4)). */
    val ACK_WIRE = byteArrayOf(0xA1.toByte(), 0xA2.toByte(), 0xA3.toByte(), 0xA4.toByte())

    /**
     * Tafsir little-endian dari [ACK_WIRE] = 0xA4A3A2A1. Dipakai
     * hanya untuk log/verifikasi silang; perbandingan kabel SELALU
     * memakai [ACK_WIRE] (menunggu 0xA4A3A2A1 sebagai byte mentah
     * justru salah urutan).
     */
    val ACK_WORD_LE: Int = 0xA4A3A2A1.toInt()

    // ---- Penanda patch di DA2 (nosig), sejarak 0x10A4C dari awal region ----
    const val PATCH_OFFSET = 0x10A4C
    val PATCH_BYTES = byteArrayOf(0x00, 0x20, 0x70, 0x47)

    // ---- Pin identitas kontainer pasangan (bukti berkas, bukan tebakan) ----
    const val PAIR_SIZE = 771152
    const val PAIR_SHA256 =
        "ca053daf6c8bf899c2cc25d6b2c83b936d04605fd60381e12faae30048c2b208"
    const val DA1_OFFSET = 14812
    const val DA1_LENGTH = 334360
    const val DA1_SHA256 =
        "2e6406aa8586352111d4b14eec7bc1d071ba6eea65022a0cfd8a410aed99b25a"
    const val DA2_OFFSET = 349172
    const val DA2_LENGTH = 421980
    const val DA2_NOSIG_LENGTH = 421724
    const val DA2_NOSIG_SHA256 =
        "c2d316853cc9ff1a4c3b31e85f42051946df3a564069293c27cd68536115f30c"
    const val DA1_SIG_LEN = 256
    const val DA2_SIG_LEN = 256

    /** Slot hash DA1 (offset di region DA1) — diverifikasi pada berkas nyata. */
    const val HASH_SLOT = 0x3B740
    const val HASH_MODE = 2

    /** Konstanta anti-rollback yang sudah dinolkan di DA2 pasangan. */
    const val ANTI_ROLLBACK_OFF_1 = 0x9394
    const val ANTI_ROLLBACK_OFF_2 = 0x48EBC

    // ------------------------------------------------------------------
    // Vonis per langkah
    // ------------------------------------------------------------------

    enum class StepVerdict { OK, GAGAL, TRANSPORT }

    fun payloadVerdict(size: Int, sha256: String): StepVerdict = when {
        size != PAYLOAD_SIZE -> StepVerdict.GAGAL
        sha256 != PAYLOAD_SHA256 -> StepVerdict.GAGAL
        else -> StepVerdict.OK
    }

    /** Empat byte balasan handshake; null = transport (tidak terbaca). */
    fun handshakeEchoVerdict(bytes: ByteArray?): StepVerdict = when {
        bytes == null -> StepVerdict.TRANSPORT
        bytes.contentEquals(HANDSHAKE_ECHO) -> StepVerdict.OK
        else -> StepVerdict.GAGAL
    }

    /** Empat byte ACK payload; null = transport. */
    fun ackVerdict(bytes: ByteArray?): StepVerdict = when {
        bytes == null -> StepVerdict.TRANSPORT
        bytes.contentEquals(ACK_WIRE) -> StepVerdict.OK
        else -> StepVerdict.GAGAL
    }

    /**
     * Vonis gabungan satu percobaan: TRANSPORT bila ada langkah yang
     * tidak terbaca sama sekali, GAGAL bila ada yang menjawab tetapi
     * salah, OK hanya bila semuanya cocok.
     */
    fun combine(vararg verdicts: StepVerdict): StepVerdict = when {
        verdicts.any { it == StepVerdict.TRANSPORT } -> StepVerdict.TRANSPORT
        verdicts.any { it == StepVerdict.GAGAL } -> StepVerdict.GAGAL
        else -> StepVerdict.OK
    }

    fun isPatchMarker(bytes: ByteArray): Boolean =
        bytes.size == PATCH_BYTES.size && bytes.contentEquals(PATCH_BYTES)

    fun patchBytesHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it) }

    /** Penanda patch di dalam DA2 nosig (bukan di DA1). */
    fun patchMarkerIn(da2NoSig: ByteArray): ByteArray? {
        if (PATCH_OFFSET < 0 || PATCH_OFFSET + PATCH_BYTES.size > da2NoSig.size) return null
        return da2NoSig.copyOfRange(PATCH_OFFSET, PATCH_OFFSET + PATCH_BYTES.size)
    }

    fun hasPatchMarker(da2NoSig: ByteArray): Boolean =
        patchMarkerIn(da2NoSig)?.let { isPatchMarker(it) } == true

    // ------------------------------------------------------------------
    // Gerbang sesi
    // ------------------------------------------------------------------

    enum class GateReason {
        OPEN,
        NO_SESSION,
        NOT_BROM,
        PRELOADER_SESSION,
        HW_MISMATCH,
        PAYLOAD_UNVERIFIED,
        DA_NOT_PAIR,
        BUSY,
    }

    data class Gate(val reason: GateReason, val text: String) {
        val open: Boolean get() = reason == GateReason.OPEN
    }

    /** Kalimat penolakan preloader yang diminta spec — dipakai UI apa adanya. */
    const val PRELOADER_REJECTION =
        "Needs BROM (0x0003). A preloader session is not enough — use a unit that dropped into BROM on its own."

    /**
     * Gerbang utama: sesi aktif + tahap BROM murni (PID 0x0003) +
     * payload terverifikasi + kontainer pasangan lolos + tidak sibuk.
     * [hwCode] opsional: bila sudah terbaca dan bukan 0x989, mode
     * ditolak bernama (tidak menebak SoC lain).
     */
    fun gate(
        hasSession: Boolean,
        handshakeOk: Boolean,
        stage: BromReadOnlyLogic.MtkStage?,
        hwCode: Int?,
        payloadVerified: Boolean,
        pairOk: Boolean,
        pairText: String?,
        busy: Boolean,
    ): Gate = when {
        busy -> Gate(GateReason.BUSY, "Session is busy — wait for the running process to finish.")
        !hasSession || !handshakeOk -> Gate(
            GateReason.NO_SESSION,
            "No live BROM session yet — connect the target in BROM mode first.",
        )
        stage == BromReadOnlyLogic.MtkStage.PRELOADER -> Gate(
            GateReason.PRELOADER_SESSION, PRELOADER_REJECTION,
        )
        stage != BromReadOnlyLogic.MtkStage.BROM -> Gate(
            GateReason.NOT_BROM,
            "Needs BROM (0x0003). This session stage is not BROM — this mode does not open the preloader or DA-mode path.",
        )
        hwCode != null && hwCode != HW_CODE -> Gate(
            GateReason.HW_MISMATCH,
            "HW code read as 0x%04X, not 0x0989 — the Kamakiri2 parameters in this file do not apply.".format(hwCode),
        )
        !payloadVerified -> Gate(
            GateReason.PAYLOAD_UNVERIFIED,
            "Payload mt6833_payload.bin did not pass verification (612 bytes / pinned SHA-256) — mode locked.",
        )
        !pairOk -> Gate(
            GateReason.DA_NOT_PAIR,
            pairText ?: "The pair container did not pass verification — select the pinned MT6833_2-PAIR-KAMAKIRI.bin.",
        )
        else -> Gate(GateReason.OPEN, "Gate open: BROM 0x0003 session + verified pair.")
    }
}
