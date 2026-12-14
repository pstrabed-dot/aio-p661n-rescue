package com.khajat.p661nrescue.usb

/**
 * Logika murni fitur "Tes BROM Read-Only" (v0.26) —
 * TANPA dependensi Android supaya bisa diuji offline di JVM,
 * mengikuti pola UpFwLogic / GroupMethodLogic / ScatterLogic.
 *
 * Sumber byte perintah (dibaca langsung dari kode, bukan tebakan):
 *  - Penumbra (shomykohai/penumbra) core/src/preloader/cmd.rs +
 *    protocol.rs: handshake A0 0A 50 05 (tiap byte digemakan XOR/
 *    sama), GetHwCode 0xFD -> u16 BE + status, GetTargetConfig
 *    0xD8 -> u32 BE + status, GetSocId 0xE7 -> u32 BE panjang +
 *    data + status, GetMeId 0xE1 -> u32 BE panjang (16) + data +
 *    status. Bit target_config: bit0 SBC, bit1 SLA, bit2 DAA.
 *  - mtkclient (bkerler/mtkclient) Library/mtk_preloader.py:
 *    enum Cmd yang sama (GET_HW_CODE 0xFD, GET_TARGET_CONFIG 0xD8,
 *    GET_SOC_ID 0xE7, GET_ME_ID 0xE1); get_target_config mengurai
 *    ">IH" (u32 BE + status u16 BE); get_meid/get_socid membaca
 *    panjang u32 BE lalu data lalu status u16 LE; tabel status di
 *    Library/error.py (0x1D0D SLA_ERROR, 0x7024
 *    DAA_SIG_VERIFY_FAILED, ...).
 *
 * Fitur ini SENGAJA berhenti sesudah membaca: tidak ada SEND_AUTH
 * (0xE2), tidak ada SEND_DA (0xD7), tidak ada jawaban tantangan
 * SLA (0xE3) di jalur ini. Ia membuktikan apa yang BROM laporkan
 * tentang dirinya — gerbang riset sebelum keputusan apa pun soal DA.
 */
object BromReadOnlyLogic {

    // ------------------------------------------------------------------
    // Identitas USB MediaTek (VID/ PID)
    // ------------------------------------------------------------------

    const val VID_MEDIATEK = 0x0E8D
    const val PID_BROM = 0x0003
    const val PID_PRELOADER = 0x2000
    const val PID_DA_MODE = 0x2001

    /** Tahap perangkat MediaTek yang terlihat dari VID/PID USB saja. */
    enum class MtkStage { BROM, PRELOADER, DA_MODE, MTK_OTHER, NOT_MTK }

    fun detectStage(vendorId: Int, productId: Int): MtkStage = when {
        vendorId != VID_MEDIATEK -> MtkStage.NOT_MTK
        productId == PID_BROM -> MtkStage.BROM
        productId == PID_PRELOADER -> MtkStage.PRELOADER
        productId == PID_DA_MODE -> MtkStage.DA_MODE
        else -> MtkStage.MTK_OTHER
    }

    fun stageLabel(stage: MtkStage): String = when (stage) {
        MtkStage.BROM -> "BROM (PID 0x0003) — the earliest stage; the read-only test can run after the handshake."
        MtkStage.PRELOADER -> "Preloader (PID 0x2000) — BROM has already handed over to the preloader. Not BROM, and the test report will not call it BROM. If this preloader session is held by the app (Auto-Detect / Connect), the Read-Only Test can still run from this session; Linecode stays pure-BROM only, and classic Send DA from this session only with the hash-pinned DA (MT6833_2.bin)."
        MtkStage.DA_MODE -> "DA Mode (PID 0x2001) — a Download Agent is already running on the device."
        MtkStage.MTK_OTHER -> "Another MediaTek device (not a known BROM/preloader/DA stage)."
        MtkStage.NOT_MTK -> "Not a MediaTek device."
    }

    // ------------------------------------------------------------------
    // v0.28 — Penjelasan per tahap + langkah berikutnya (fitur 1
    // konversi Riset Gelombang 5, RISET-GELOMBANG-5-MATOT.md §5 F1).
    // Teks jujur berlabel: tahap preloader BUKAN BROM, dan dinding
    // auth (SBC/SLA/DAA) ditegakkan di KEDUA tahap (gel5-C §1b) —
    // tahap preloader bukan jalan memutar mengelak auth.
    // ------------------------------------------------------------------

    /**
     * Baris penjelasan + langkah berikutnya untuk satu tahap.
     * Baris pertama selalu penjelasan tahapnya; baris berikutnya
     * langkah yang masuk akal dari tahap itu.
     */
    fun stageExplanation(stage: MtkStage): List<String> = when (stage) {
        MtkStage.BROM -> listOf(
            "This is pure BROM (Boot ROM) — the earliest stage, before the preloader. This is the stage the hard-brick path is looking for.",
            "Next step: 'Connect to BROM', then run the BROM Read-Only Test to read this phone's HW code + SBC/SLA/DAA bits.",
        )
        MtkStage.PRELOADER -> listOf(
            "Preloader is ALIVE — fastboot/ADB may still be reachable; BROM has not been reached. This stage is NOT BROM and will not be reported as BROM.",
            "The auth wall (SBC/SLA/DAA) applies at the preloader stage too — this stage is NOT a detour around auth (proven from the mtkclient code).",
            "What IS possible from this stage (v1.1.0): the Read-Only Test — as long as the preloader session is HELD by this app (BROM Auto-Detect catches & holds it, or the Connect button while the preloader is visible). mtkclient itself starts its session from this preloader port. The window is only a few seconds, so Auto-Detect must already be active BEFORE plugging in.",
            "Also possible from this stage (v1.2.0): classic Send DA — only with the hash-pinned MT6833_2.bin, following the standard SP Flash Tool / mtkclient flow; the DA is loaded into SRAM, not flash. What is NOT possible from this stage: Linecode (T1/T2) — only from a pure BROM session (0x0003). The methods in the BROM Entry Guide (Vol Down, Vol Up+Down) are still listed on this tab, but on a verified healthy unit neither of them makes BROM park — what shows up is this preloader; BROM parks naturally when the preloader is dead (hard brick).",
            "If the target can still boot/fastboot, the fastboot path (Flasher tab) is far safer than chasing BROM.",
        )
        MtkStage.DA_MODE -> listOf(
            "DA Mode means a Download Agent is ALREADY running on the device — a live DA flash session exists (from this tool or another).",
            "This app does not take over another tool's DA session. If this DA is not from a session you started, let its owning tool continue/disconnect it.",
            "The BROM Read-Only Test does NOT run at this stage — it runs at the BROM stage (0x0003) or an app-held preloader session (0x2000).",
        )
        MtkStage.MTK_OTHER -> listOf(
            "A MediaTek device was detected, but its PID is not a known BROM (0x0003), preloader (0x2000), or DA (0x2001) stage — for example the fastboot stage.",
            "If the target can actually fastboot, use the Flasher tab. The BROM Read-Only Test only runs at the BROM stage (0x0003) or an app-held preloader session (0x2000).",
        )
        MtkStage.NOT_MTK -> listOf(
            "Not a MediaTek device (VID is not 0x0E8D) — no BROM stage can be read from this device.",
        )
    }

    /**
     * Tes Read-Only sah di tahap BROM murni DAN di sesi preloader
     * yang ditahan aplikasi (v1.1.0 — mtkclient memulai sesinya dari
     * port preloader; perintah yang dibaca tes ini adalah set
     * read-only yang sama). Tahap lain (DA mode, MTK lain, bukan
     * MTK) tetap tidak sah. Perintah tulis TIDAK pernah sah dari
     * gerbang ini — ini murni gerbang tes baca.
     */
    fun readOnlyTestAllowed(stage: MtkStage): Boolean =
        stage == MtkStage.BROM || stage == MtkStage.PRELOADER

    /** Tahap yang boleh disambung tombol Hubungkan / Auto-Detect untuk sesi tes: BROM atau preloader. */
    fun connectAllowed(stage: MtkStage): Boolean =
        stage == MtkStage.BROM || stage == MtkStage.PRELOADER

    // ------------------------------------------------------------------
    // v1.1.0 — Varian handshake menurut PID (mtkclient Port.py
    // run_handshake, dibaca langsung dari source lokal rea-cases):
    //   brom_pids = [0x3, 0xF200, 0xD1E9, 0xD1E2, 0xD1EC, 0xD1DD]
    //   PID di luar daftar itu (termasuk preloader 0x2000): byte
    //   pertama 0xA0 dikirim TERPISAH dulu (tanpa membaca gema),
    //   baru urutan start-command penuh A0 0A 50 05 seperti biasa.
    // PID BROM (0x0003): urutan byte yang dikirim tidak berubah.
    // Pilihan varian = fungsi murni dari PID supaya teruji offline;
    // rencana byte-nya pun data murni (HandshakeStep) yang digerakkan
    // BromClient apa adanya.
    //
    // v1.1.1 — GEMA HANDSHAKE TERBALIK (akar masalah terbukti dari
    // foto perangkat user 28 Nov 2026 + kode): protokol MediaTek
    // menggemakan byte handshake dalam bentuk INVERT — Port.py:
    //   expected_echo = bytes(~b & 0xFF for b in startcmd)
    //   A0 -> 5F, 0A -> F5, 50 -> AF, 05 -> FA
    // untuk PID BROM maupun preloader. v1.1.0 memeriksa gema harus
    // IDENTIK byte kirim, sehingga handshake MUSTAHIL berhasil di
    // perangkat mana pun (perintah biasa memang bergema identik —
    // itu aturan sendCmd, bukan handshake). HandshakeStep sekarang
    // membawa expectedEcho supaya aturan gema ini data murni yang
    // teruji offline, bukan logika yang terkubur di driver.
    // ------------------------------------------------------------------

    enum class HandshakeVariant { BROM, PRELOADER }

    /** Daftar PID yang dianggap tahap BROM oleh mtkclient Port.py (persis dari source-nya). */
    val BROM_PIDS: Set<Int> = setOf(0x0003, 0xF200, 0xD1E9, 0xD1E2, 0xD1EC, 0xD1DD)

    fun handshakeVariantForPid(productId: Int): HandshakeVariant =
        if (productId in BROM_PIDS) HandshakeVariant.BROM else HandshakeVariant.PRELOADER

    /** Gema yang diharapkan protokol MediaTek untuk satu byte handshake: invert bit-nya (~b & 0xFF). */
    fun expectedHandshakeEcho(byte: Byte): Byte = (byte.toInt() xor 0xFF).toByte()

    /**
     * v1.3.5 (log perangkat 29 Nov 07:43): tanda tangan kegagalan
     * "gema TIDAK terbalik" — byte yang kembali PERSIS byte yang
     * dikirim (0xA0 -> 0xA0), bukan inversnya (0x5F). Di log itu
     * tanda tangan ini muncul di SETIAP percobaan di beberapa
     * jendela tangkapan berturut-turut, sementara tangkapan yang
     * berhasil (07:44:02) lolos di percobaan pertama. Vonis jujur:
     * polanya terbukti, MEKANISMENYA UNSETTLED (kemungkinan
     * preloader tertangkap di luar jendela dengar-unduhnya tidak
     * bisa dibuktikan offline) — jadi tanda tangan ini hanya
     * dipakai sebagai pemicu berhenti-lebih-awal + panduan tenang
     * ke pengguna, TIDAK pernah ditulis sebagai penjelasan sebab
     * di teks yang dibaca pengguna.
     */
    fun isUninvertedEcho(sent: Byte, received: Byte): Boolean =
        received == sent && received != expectedHandshakeEcho(sent)

    /** Jumlah percobaan urutan handshake bergema — meniru retry Port.py run_handshake (retries = 5). */
    const val HANDSHAKE_MAX_ATTEMPTS = 5

    /** Jeda antar percobaan handshake (ms) — di rentang 10–50 ms ala Port.py (sleep 0.01). */
    const val HANDSHAKE_RETRY_PAUSE_MS = 25L

    /**
     * v1.2.3 — Banner tak diminta yang dikirim preloader (PID
     * 0x2000) di awal sesi: ASCII "READY" (0x52 0x45 0x41 0x44
     * 0x59), terbukti dari log perangkat 28 Nov 14:01–14:04 —
     * lima percobaan handshake v1.2.2 membaca tepat byte-byte ini
     * berurutan sebagai "gema". Acuan Port.py run_handshake
     * menangani byte basi semacam ini dengan FLUSH eksplisit
     * sesudah tiap percobaan gagal ("Discard any stale data",
     * ep_in(maxinsize, timeout=50)); BromClient.flushRxStale
     * meniru langkah itu sebelum percobaan pertama dan di sela
     * percobaan. Konstanta ini adalah jangkar uji offline —
     * flush-nya sendiri membuang SEMUA byte basi, bukan hanya
     * banner ini.
     */
    val READY_BANNER: ByteArray = byteArrayOf(0x52, 0x45, 0x41, 0x44, 0x59)

    /**
     * Satu langkah rencana handshake: byte yang ditulis, apakah
     * gemanya wajib dibaca, dan byte gema yang DIHARAPKAN (invert
     * dari byte kirim untuk langkah bergema; untuk langkah tanpa
     * gema nilainya tidak dipakai).
     */
    data class HandshakeStep(val byte: Byte, val expectEcho: Boolean, val expectedEcho: Byte)

    /**
     * Rencana byte handshake per varian:
     *  - BROM: A0 0A 50 05, semua dengan gema terbalik (5F F5 AF FA).
     *  - PRELOADER: 0xA0 tanpa gema dulu (byte terpisah ala Port.py,
     *    dikirim SEKALI di luar loop retry), lalu A0 0A 50 05 dengan
     *    gema terbalik yang sama.
     */
    fun handshakePlan(variant: HandshakeVariant): List<HandshakeStep> {
        val echoed = HANDSHAKE_BYTES.map { HandshakeStep(it, expectEcho = true, expectedEcho = expectedHandshakeEcho(it)) }
        return when (variant) {
            HandshakeVariant.BROM -> echoed
            HandshakeVariant.PRELOADER -> listOf(
                HandshakeStep(HANDSHAKE_BYTES[0], expectEcho = false, expectedEcho = expectedHandshakeEcho(HANDSHAKE_BYTES[0])),
            ) + echoed
        }
    }

    // ------------------------------------------------------------------
    // v1.1.0 — Akumulator penampakan USB (watch mode Deteksi +
    // log Auto-Detect). Logika murni: diberi daftar perangkat yang
    // SEDANG terlihat pada satu sampel + cap waktu, menghasilkan
    // peristiwa attach/detach sejak sampel sebelumnya dan daftar
    // akumulasi per perangkat distinct (kapan pertama terlihat,
    // kapan terakhir terlihat, masih terlihat atau sudah lepas,
    // berapa kali muncul). Tujuannya: percobaan yang gagal pun
    // menghasilkan DATA, bukan keheningan.
    // ------------------------------------------------------------------

    /** Kunci identitas perangkat USB untuk akumulasi: pasangan VID/PID. */
    data class UsbDeviceKey(val vendorId: Int, val productId: Int) {
        fun label(): String = "VID 0x%04X / PID 0x%04X".format(vendorId, productId)
    }

    /** Satu perangkat distinct yang pernah terlihat selama pengamatan. */
    data class Sighting(
        val key: UsbDeviceKey,
        val firstSeenMs: Long,
        val lastSeenMs: Long,
        val presentNow: Boolean,
        val attachCount: Int,
    )

    /** Peristiwa perubahan kehadiran antara dua sampel berurutan. */
    sealed class SightingEvent {
        abstract val key: UsbDeviceKey
        abstract val atMs: Long

        data class Attached(override val key: UsbDeviceKey, override val atMs: Long) : SightingEvent()
        data class Detached(override val key: UsbDeviceKey, override val atMs: Long) : SightingEvent()
    }

    class SightingAccumulator {
        private val sightings = LinkedHashMap<UsbDeviceKey, Sighting>()
        private var presentKeys: Set<UsbDeviceKey> = emptySet()

        /**
         * Beri makan satu sampel (perangkat yang terlihat SEKARANG +
         * cap waktunya). Mengembalikan peristiwa attach/detach sejak
         * sampel sebelumnya — attach dulu, lalu detach, masing-masing
         * terurut menurut kunci supaya keluaran deterministik.
         */
        fun observe(present: Collection<UsbDeviceKey>, nowMs: Long): List<SightingEvent> {
            val now = present.toSet()
            val events = mutableListOf<SightingEvent>()
            val byKey = compareBy<UsbDeviceKey> { it.vendorId }.thenBy { it.productId }
            for (key in (now - presentKeys).sortedWith(byKey)) {
                val prev = sightings[key]
                sightings[key] = Sighting(
                    key = key,
                    firstSeenMs = prev?.firstSeenMs ?: nowMs,
                    lastSeenMs = nowMs,
                    presentNow = true,
                    attachCount = (prev?.attachCount ?: 0) + 1,
                )
                events += SightingEvent.Attached(key, nowMs)
            }
            for (key in (presentKeys - now).sortedWith(byKey)) {
                val prev = sightings[key]
                if (prev != null) sightings[key] = prev.copy(presentNow = false)
                events += SightingEvent.Detached(key, nowMs)
            }
            // Perangkat yang tetap hadir: perbarui lastSeenMs saja.
            for (key in (now intersect presentKeys)) {
                val prev = sightings[key] ?: continue
                sightings[key] = prev.copy(lastSeenMs = nowMs, presentNow = true)
            }
            presentKeys = now
            return events
        }

        /** Semua perangkat distinct yang pernah terlihat, urut waktu pertama terlihat. */
        fun snapshot(): List<Sighting> = sightings.values.sortedBy { it.firstSeenMs }

        fun reset() {
            sightings.clear()
            presentKeys = emptySet()
        }
    }

    // ------------------------------------------------------------------
    // v0.28 — Panduan Masuk BROM (fitur 2 konversi gelombang 5;
    // sumber: gel5-A §1, terurut peluang). Teks statis jujur:
    // metode destruktif (hapus preloader) HANYA disebut sebagai
    // informasi — tanpa langkah operasional, tanpa tombol.
    // ------------------------------------------------------------------

    data class BromEntryMethod(
        val title: String,
        val steps: List<String>,
        /** Status bukti persis sebagaimana dossier menyatakannya. */
        val evidence: String,
        /** true = hanya informasi; aplikasi TIDAK menyediakan caranya. */
        val infoOnly: Boolean = false,
    )

    // v1.3.6 (C5 — Hukum Teks): langkah dipadatkan ke bentuk aksi
    // terpendek; bukti dipadatkan ke satu baris. Substansi & status
    // bukti tidak berubah.
    val entryMethods: List<BromEntryMethod> = listOf(
        BromEntryMethod(
            title = "① Vol Down only while plugging in",
            steps = listOf(
                "Turn on Auto-Detect.",
                "Power the target phone fully off.",
                "Hold Vol Down only, plug in the OTG cable.",
            ),
            evidence = "Evidence: P661N owner reports (Hovatek) — what shows up is the preloader, not pure BROM. Not yet tested on the user's unit.",
        ),
        BromEntryMethod(
            title = "② Vol Up + Vol Down while plugging in (official boot key)",
            steps = listOf(
                "Turn on Auto-Detect.",
                "Power the target phone fully off.",
                "Hold Vol Up + Vol Down, plug in the OTG cable; release when detected.",
            ),
            evidence = "Evidence: official P661N boot key (ROMProvider, RepairMyMobile). OTG capture has failed twice on the user's unit.",
        ),
        BromEntryMethod(
            title = "③ Erase preloader — destructive, not provided",
            steps = listOf(
                "No steps — on purpose. This method damages the preloader partition so the Boot ROM falls into BROM; it is one-way, and P661N BROM still demands DA/auth. The app does not provide it.",
            ),
            evidence = "Evidence: mechanism confirmed (DeepWiki BROM + Hovatek Transsion); not proven on P661N.",
            infoOnly = true,
        ),
        BromEntryMethod(
            title = "④ Crash preloader — proven failed",
            steps = listOf(
                "An old mtkclient/AUP method to force BROM from the preloader. History only.",
            ),
            evidence = "Evidence: PROVEN FAILED on MT6833 Transsion patch 2023+ (Pova 5 Pro; XDA Note 30 5G).",
        ),
    )

    // ------------------------------------------------------------------
    // Opcode protokol preloader/BROM (cmd.rs Penumbra / Cmd mtkclient)
    // ------------------------------------------------------------------

    val HANDSHAKE_BYTES = byteArrayOf(0xA0.toByte(), 0x0A, 0x50, 0x05)
    const val CMD_GET_TARGET_CONFIG = 0xD8
    const val CMD_GET_ME_ID = 0xE1
    const val CMD_GET_SOC_ID = 0xE7
    const val CMD_GET_HW_CODE = 0xFD

    /** HW code yang diharapkan untuk MT6833 / Dimensity 6080 (P661N). */
    const val HW_CODE_MT6833 = 0x0989

    // ------------------------------------------------------------------
    // Parser respons (byte mentah SESUDAH gema perintah dibuang)
    // ------------------------------------------------------------------

    fun hex(bytes: ByteArray): String = bytes.joinToString(" ") { "%02X".format(it) }

    private fun u16be(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 8) or (b[off + 1].toInt() and 0xFF)

    private fun u16le(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

    private fun u32be(b: ByteArray, off: Int): Long =
        ((b[off].toLong() and 0xFF) shl 24) or ((b[off + 1].toLong() and 0xFF) shl 16) or
            ((b[off + 2].toLong() and 0xFF) shl 8) or (b[off + 3].toLong() and 0xFF)

    /** Hasil GET_HW_CODE: u16 BE hw code + u16 BE status (mtkclient ">HH"). */
    data class HwCodeResult(val hwCode: Int, val status: Int, val rawHex: String) {
        val ok: Boolean get() = status == 0
    }

    fun parseHwCodeResponse(resp: ByteArray): HwCodeResult? {
        if (resp.size < 4) return null
        return HwCodeResult(u16be(resp, 0), u16be(resp, 2), hex(resp.copyOf(4)))
    }

    /** Konfigurasi keamanan target dari GET_TARGET_CONFIG. */
    data class BromTargetConfig(val raw: Int) {
        val sbc: Boolean get() = raw and 0x01 != 0
        val sla: Boolean get() = raw and 0x02 != 0
        val daa: Boolean get() = raw and 0x04 != 0
        /** Bit 3..8 yang menyala (nama antar-sumber tidak sepakat; dilaporkan apa adanya). */
        val extraBitsSet: List<Int> get() = (3..8).filter { raw and (1 shl it) != 0 }
    }

    /** Hasil GET_TARGET_CONFIG: u32 BE config + u16 BE status (mtkclient ">IH"). */
    data class TargetConfigResult(val config: BromTargetConfig, val status: Int, val rawHex: String) {
        val ok: Boolean get() = status == 0
    }

    fun parseTargetConfigResponse(resp: ByteArray): TargetConfigResult? {
        if (resp.size < 6) return null
        val cfg = BromTargetConfig(u32be(resp, 0).toInt())
        return TargetConfigResult(cfg, u16be(resp, 4), hex(resp.copyOf(6)))
    }

    /**
     * Hasil perintah berawalan panjang (GET_SOC_ID / GET_ME_ID):
     * u32 BE panjang + data + u16 LE status (sesuai get_socid/
     * get_meid mtkclient). [value] null bila panjang tidak masuk
     * akal (> [maxLen]) atau byte kurang.
     */
    data class IdResult(val value: ByteArray?, val declaredLength: Int, val status: Int, val rawHex: String) {
        val ok: Boolean get() = status == 0 && value != null
        val valueHex: String get() = value?.let { hex(it) } ?: "-"
    }

    fun parseIdResponse(resp: ByteArray, maxLen: Int = 64): IdResult? {
        if (resp.size < 4) return null
        val len = u32be(resp, 0).toInt()
        if (len < 0 || len > maxLen) {
            return IdResult(null, len, -1, hex(resp.copyOf(minOf(resp.size, 8))))
        }
        if (resp.size < 4 + len + 2) return null
        val value = resp.copyOfRange(4, 4 + len)
        val status = u16le(resp, 4 + len)
        return IdResult(value, len, status, hex(resp.copyOf(4 + len + 2)))
    }

    // ------------------------------------------------------------------
    // Tabel status statis (mtkclient Library/error.py + Penumbra error.rs)
    // ------------------------------------------------------------------

    private val STATUS_NAMES = mapOf(
        0x0000 to "OK",
        0x1D0D to "SLA_ERROR — SLA demanded: after SEND_DA the device asks for the SLA challenge to be answered (mtkclient stops here without a matching key)",
        0x1D15 to "DA_SIG_LEN_IS_ZERO_AND_DAA_ACTIVE — DA signature length is zero while DAA is active",
        0x1D17 to "DA_BLOCKS_INCONSISTENT_WITH_TOOL_AUTH — DA blocks inconsistent with tool-auth",
        0x7015 to "DAA_Security_Error_Signature",
        0x7017 to "DAA_Security_Error — auth/tool-auth not accepted",
        0x7024 to "DAA_SIG_VERIFY_FAILED — signature verification by DAA failed",
    )

    /** Nama status yang dikenal; null bila kode tidak ada di tabel. */
    fun statusName(code: Int): String? = STATUS_NAMES[code]

    /** Kode tahap DA 32-bit yang dikenal (bukan status preloader 16-bit). */
    fun daStageStatusName(code: Long): String? = when (code) {
        0xC0070004L -> "DA_HASH_MISMATCH — DA2 hash does not match according to DA1 (Carbonara/DAA gate at the DA stage)"
        else -> null
    }

    fun describeHwCode(hwCode: Int): String =
        if (hwCode == HW_CODE_MT6833) {
            "0x%04X = MT6833 (Dimensity 6080 — SoC Itel P55 5G / P661N)".format(hwCode)
        } else {
            "0x%04X (not 0x0989/MT6833 — shown as-is)".format(hwCode)
        }

    // ------------------------------------------------------------------
    // Balasan JUMP_DA (0xD5) — BIG-endian (bedah JUMP_DA v1.2.2,
    // references/bedah-jump-da.md; mengoreksi tafsir LE v1.0.1)
    // ------------------------------------------------------------------

    /**
     * Hasil parse balasan JUMP_DA 4 byte:
     *  - [dword]: gema alamat yang dibaca BIG-endian persis seperti
     *    mtkclient jump_da (rdword BE) — byte perangkat
     *    `00 20 00 00` berarti 0x00200000.
     *  - [matchesAddress]: vonis yang dipakai = dword BE sama
     *    dengan alamat lompat tujuan.
     *
     * v1.0.1–v1.2.1 merakit dword ini LITTLE-endian sehingga gema
     * yang benar terbaca 0x00002000 dan lompatan yang sebenarnya
     * berhasil dinyatakan gagal di perangkat (28 Nov 12:44) —
     * tafsir ganda LE dihapus total di v1.2.2 (bedah §1/J1).
     */
    data class JumpDaReply(val dword: Long, val matchesAddress: Boolean)

    /**
     * Parse balasan JUMP_DA (BIG-endian). Null bila [reply] kurang
     * dari 4 byte (balasan tidak utuh = tidak ada vonis).
     */
    fun parseJumpDaReply(reply: ByteArray, loadAddress: Int): JumpDaReply? {
        if (reply.size < 4) return null
        var dword = 0L
        for (i in 0..3) dword = (dword shl 8) or (reply[i].toLong() and 0xFF)
        return JumpDaReply(dword, dword == (loadAddress.toLong() and 0xFFFFFFFFL))
    }

    /**
     * Parse status u16 BIG-endian (2 byte) — dipakai status ekor
     * JUMP_DA, yang di acuan mtkclient dibaca dengan rword BE
     * (jump_da). Null bila [reply] kurang dari 2 byte. Status
     * perintah LAIN di aplikasi ini tetap dibaca LE (readStatus)
     * — belum ada bukti perangkat yang membedakan, tidak ditebak
     * (bedah JUMP_DA §3 butir 3).
     */
    fun parseStatusBE(reply: ByteArray): Int? {
        if (reply.size < 2) return null
        return ((reply[0].toInt() and 0xFF) shl 8) or (reply[1].toInt() and 0xFF)
    }

    /**
     * v1.2.4 — Batas waktu membaca status ekor JUMP_DA (ms).
     * Bukti perangkat 28 Nov 14:41 (larian 1 v1.2.3): gema alamat
     * tiba utuh tetapi status ekor tidak terbaca dalam batas lama
     * 2000 ms (terbaca -1 pada detik ke-2) sehingga lompatan yang
     * sebenarnya sah dinyatakan gagal; larian 2–3 di sesi yang
     * sama membacanya 0x0000 seketika. Status ekor dibaca dari
     * FIFO persisten — byte yang terlambat TIDAK hilang, jadi
     * batas yang sabar tidak mengubah semantik apa pun, hanya
     * memberi perangkat waktu menjawab. Nilai ini hanya untuk
     * status ekor JUMP_DA; bacaan lain tidak berubah.
     */
    const val JUMP_TRAILING_STATUS_TIMEOUT_MS = 6000

    /**
     * v1.3.6 (B1) — Vonis lompatan bertingkat. Bukti perangkat
     * 29 Nov 2026 (log 20261129-090004): percobaan pertama mati di
     * status ekor (terbaca 0xFFFFFFFF sesudah ±6 dtk) padahal gema
     * alamat cocok (00 20 00 00); user menekan lagi dan lolos.
     * Status ekor adalah laporan SISI PRELOADER; byte sinkron 0xC0
     * dipancarkan DA1 SENDIRI sesudah melompat — kedatangannya
     * bukti yang lebih kuat daripada status ekor. Kedua acuan
     * menggerbang sesi pada byte sinkron sesudah jump (mtkclient
     * xflash_lib.py upload_da1: usbread(1) harus 0xC0; Penumbra
     * da/xflash upload_stage1: read_u8 harus 0xC0). Maka:
     *  - PROVEN: gema cocok DAN status ekor 0.
     *  - STATUS_UNPROVEN: gema cocok, status ekor tak terbaca /
     *    bukan 0 — lompatan BELUM divonis; penentu = tunggu 0xC0.
     *  - ECHO_MISMATCH: gema tidak cocok / balasan tak terbaca —
     *    lompatan gagal; aliran byte tidak bisa dipercaya, jangan
     *    menunggu 0xC0 (mtkclient jump_da juga berhenti di sini).
     */
    enum class JumpOutcome { PROVEN, STATUS_UNPROVEN, ECHO_MISMATCH }

    /** Keputusan murni B1 dari (gema cocok?, status ekor terbaca). */
    fun jumpOutcome(echoMatches: Boolean, trailingStatus: Int?): JumpOutcome = when {
        !echoMatches -> JumpOutcome.ECHO_MISMATCH
        trailingStatus == 0 -> JumpOutcome.PROVEN
        else -> JumpOutcome.STATUS_UNPROVEN
    }

    // ------------------------------------------------------------------
    // Susunan laporan hasil uji (baris-baris kartu hasil)
    // ------------------------------------------------------------------

    /**
     * Menyusun baris laporan dari hasil baca yang tersedia. Argumen
     * null = langkah itu tidak terbaca; laporan menyatakannya
     * terang-terangan, tidak mengarang.
     */
    fun buildReport(
        stage: MtkStage,
        hw: HwCodeResult?,
        cfg: TargetConfigResult?,
        socId: IdResult?,
        meId: IdResult?,
    ): List<String> {
        val lines = mutableListOf<String>()
        lines += "USB stage: ${stageLabel(stage)}"
        if (hw == null) {
            lines += "HW code: NOT READ (GET_HW_CODE failed — see the log)."
        } else {
            lines += "HW code: ${describeHwCode(hw.hwCode)} [raw: ${hw.rawHex}, status 0x%04X${statusName(hw.status)?.let { " ($it)" } ?: ""}]".format(hw.status)
        }
        if (socId == null) {
            lines += "SOC ID: could not be read."
        } else if (socId.value == null) {
            lines += "SOC ID: reply length makes no sense (${socId.declaredLength}) — not used."
        } else {
            lines += "SOC ID: ${socId.valueHex} [status 0x%04X]".format(socId.status)
        }
        if (meId == null) {
            lines += "ME ID: could not be read (on some devices it is simply not available)."
        } else if (meId.value == null) {
            lines += "ME ID: reply length makes no sense (${meId.declaredLength}) — not used."
        } else {
            lines += "ME ID: ${meId.valueHex} [status 0x%04X]".format(meId.status)
        }
        if (cfg == null) {
            lines += "Target config: NOT READ — no security verdict can be given. Repeat the test (BROM is timing-sensitive)."
            lines += "Note: this test only reads identity & configuration. No SEND_AUTH, no SEND_DA, no auth challenge is answered."
            return lines
        }
        val c = cfg.config
        lines += "Target config raw: 0x%08X [${cfg.rawHex}, status 0x%04X]".format(c.raw, cfg.status)
        lines += if (c.sbc) {
            "SBC: ACTIVE — Secure Boot Control is on; the DA signature is verified by the device."
        } else {
            "SBC: inactive — DA signature verification does not apply from this bit."
        }
        lines += if (c.sla) {
            "SLA: ACTIVE — sending a DA will demand auth: the SLA challenge must be answered with a matching key. This test does NOT answer it — stopping here is the point."
        } else {
            "SLA: inactive — sending a DA does not demand an SLA challenge from this bit."
        }
        lines += if (c.daa) {
            "DAA: ACTIVE — Download Agent Authentication is on; BROM only accepts a DA1 that passes DAA signature verification."
        } else {
            "DAA: inactive — DA1 signature verification by BROM does not apply from this bit."
        }
        if (c.extraBitsSet.isNotEmpty()) {
            lines += "Other bits set: ${c.extraBitsSet.joinToString(", ") { "bit$it" }} (bit 3-8 names differ between sources; reported as-is)."
        }
        lines += when {
            c.sla && c.daa -> "Verdict read: SLA + DAA active — the auth gate is closed to generic DAs; only a Transsion-signed DA + matching auth has a chance (that is separate-test territory, not this feature)."
            c.sla -> "Verdict read: SLA active — a DA will be rejected without a correct SLA challenge answer."
            c.daa -> "Verdict read: DAA active — a generic DA without a BROM-accepted signature will be rejected."
            c.sbc -> "Verdict read: only SBC is active — the DA signature is still verified, without an SLA/DAA challenge."
            else -> "Verdict read: SBC/SLA/DAA all inactive in this bitmask — no auth gate detected on."
        }
        lines += "Note: this test only reads identity & configuration. No SEND_AUTH, no SEND_DA, no auth challenge is answered."
        return lines
    }
}
