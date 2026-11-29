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
        MtkStage.BROM -> "BROM (PID 0x0003) — tahap paling awal; tes read-only bisa jalan sesudah handshake."
        MtkStage.PRELOADER -> "Preloader (PID 0x2000) — BROM sudah menyerahkan ke preloader. Bukan BROM, dan laporan tes tidak akan menyebutnya BROM. Bila sesi preloader ini ditahan aplikasi (Auto-Detect / Hubungkan), Tes Read-Only tetap bisa jalan dari sesi ini; Linecode tetap khusus BROM murni, dan Kirim DA klasik dari sesi ini hanya dengan DA terpin hash (MT6833_2.bin)."
        MtkStage.DA_MODE -> "Mode DA (PID 0x2001) — sebuah Download Agent sudah berjalan di perangkat."
        MtkStage.MTK_OTHER -> "Perangkat MediaTek lain (bukan tahap BROM/preloader/DA yang dikenal)."
        MtkStage.NOT_MTK -> "Bukan perangkat MediaTek."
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
            "Ini BROM murni (Boot ROM) — tahap paling awal, sebelum preloader. Inilah tahap yang dicari jalur matot.",
            "Langkah berikutnya: 'Hubungkan ke BROM', lalu jalankan Tes BROM Read-Only untuk baca HW code + bit SBC/SLA/DAA HP ini.",
        )
        MtkStage.PRELOADER -> listOf(
            "Preloader HIDUP — fastboot/ADB mungkin masih bisa dijangkau; BROM belum tercapai. Tahap ini BUKAN BROM dan tidak akan dilaporkan sebagai BROM.",
            "Dinding auth (SBC/SLA/DAA) berlaku juga di tahap preloader — tahap ini BUKAN jalan memutar buat mengelak auth (terbukti dari kode mtkclient).",
            "Yang BISA dari tahap ini (v1.1.0): Tes Read-Only — asal sesi preloader-nya DITAHAN aplikasi ini (Auto-Detect BROM menangkap & menahannya, atau tombol Hubungkan saat preloader terlihat). mtkclient sendiri memulai sesinya dari port preloader ini. Jendelanya cuma beberapa detik, jadi Auto-Detect harus sudah aktif SEBELUM colok.",
            "Yang bisa juga dari tahap ini (v1.2.0): Kirim DA klasik — hanya dengan MT6833_2.bin terpin hash, mengikuti alur standar SP Flash Tool / mtkclient; DA dimuat ke SRAM, bukan flash. Yang TIDAK bisa dari tahap ini: Linecode (T1/T2) — hanya dari sesi BROM murni (0x0003). Metode di Panduan Masuk BROM (Vol Down, Vol Up+Down) tetap tercatat di tab ini, tetapi di unit sehat yang terverifikasi keduanya TIDAK membuat BROM parkir — yang muncul memang preloader ini; BROM parkir alami terjadi saat preloader mati (hard brick).",
            "Kalau target masih bisa boot/fastboot, jalur fastboot (tab Flasher) jauh lebih aman daripada mengejar BROM.",
        )
        MtkStage.DA_MODE -> listOf(
            "Mode DA artinya sebuah Download Agent SUDAH berjalan di perangkat — ada sesi flash via DA yang sedang hidup (dari tool ini atau tool lain).",
            "Aplikasi ini tidak mengambil alih sesi DA milik tool lain. Bila DA ini bukan dari sesi yang kamu mulai, biarkan tool pemiliknya yang melanjutkan/memutuskannya.",
            "Tes BROM Read-Only TIDAK jalan di tahap ini — ia jalan di tahap BROM (0x0003) atau sesi preloader (0x2000) yang ditahan aplikasi.",
        )
        MtkStage.MTK_OTHER -> listOf(
            "Perangkat MediaTek terdeteksi, tetapi PID-nya bukan tahap BROM (0x0003), preloader (0x2000), atau DA (0x2001) yang dikenal — misalnya tahap fastboot.",
            "Kalau target sebenarnya bisa fastboot, pakai tab Flasher. Tes BROM Read-Only hanya jalan di tahap BROM (0x0003) atau sesi preloader (0x2000) yang ditahan aplikasi.",
        )
        MtkStage.NOT_MTK -> listOf(
            "Bukan perangkat MediaTek (VID bukan 0x0E8D) — tidak ada tahap BROM yang bisa dibaca dari perangkat ini.",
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
            title = "① Vol Down saja sambil colok",
            steps = listOf(
                "Aktifkan Auto-Detect.",
                "Matikan HP target total.",
                "Tahan Vol Down saja, colok kabel OTG.",
            ),
            evidence = "Bukti: laporan pemilik P661N (Hovatek) — yang muncul preloader, bukan BROM murni. Belum teruji di unit user.",
        ),
        BromEntryMethod(
            title = "② Vol Up + Vol Down sambil colok (boot key resmi)",
            steps = listOf(
                "Aktifkan Auto-Detect.",
                "Matikan HP target total.",
                "Tahan Vol Up + Vol Down, colok kabel OTG; lepas saat terdeteksi.",
            ),
            evidence = "Bukti: boot key resmi P661N (ROMProvider, RepairMyMobile). Penangkapan via OTG pernah gagal 2x di unit user.",
        ),
        BromEntryMethod(
            title = "③ Hapus preloader — destruktif, tidak disediakan",
            steps = listOf(
                "Tidak ada langkah — disengaja. Metode ini merusak partisi preloader supaya Boot ROM jatuh ke BROM; satu-arah, dan BROM P661N tetap menuntut DA/auth. Aplikasi tidak menyediakannya.",
            ),
            evidence = "Bukti: mekanisme terkonfirmasi (DeepWiki BROM + Hovatek Transsion); belum terbukti di P661N.",
            infoOnly = true,
        ),
        BromEntryMethod(
            title = "④ Crash preloader — terbukti gagal",
            steps = listOf(
                "Metode lama mtkclient/AUP untuk memaksa BROM dari preloader. Hanya riwayat.",
            ),
            evidence = "Bukti: TERBUKTI GAGAL di MT6833 Transsion patch 2023+ (Pova 5 Pro; XDA Note 30 5G).",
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
        0x1D0D to "SLA_ERROR — SLA dituntut: sesudah SEND_DA perangkat meminta tantangan SLA dijawab (mtkclient berhenti di sini tanpa kunci yang cocok)",
        0x1D15 to "DA_SIG_LEN_IS_ZERO_AND_DAA_ACTIVE — panjang tanda tangan DA nol padahal DAA aktif",
        0x1D17 to "DA_BLOCKS_INCONSISTENT_WITH_TOOL_AUTH — blok DA tidak konsisten dengan tool-auth",
        0x7015 to "DAA_Security_Error_Signature",
        0x7017 to "DAA_Security_Error — auth/tool-auth tidak diterima",
        0x7024 to "DAA_SIG_VERIFY_FAILED — verifikasi tanda tangan oleh DAA gagal",
    )

    /** Nama status yang dikenal; null bila kode tidak ada di tabel. */
    fun statusName(code: Int): String? = STATUS_NAMES[code]

    /** Kode tahap DA 32-bit yang dikenal (bukan status preloader 16-bit). */
    fun daStageStatusName(code: Long): String? = when (code) {
        0xC0070004L -> "DA_HASH_MISMATCH — hash DA2 tidak cocok menurut DA1 (gerbang Carbonara/DAA di tahap DA)"
        else -> null
    }

    fun describeHwCode(hwCode: Int): String =
        if (hwCode == HW_CODE_MT6833) {
            "0x%04X = MT6833 (Dimensity 6080 — SoC Itel P55 5G / P661N)".format(hwCode)
        } else {
            "0x%04X (bukan 0x0989/MT6833 — ditampilkan apa adanya)".format(hwCode)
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
        lines += "Tahap USB: ${stageLabel(stage)}"
        if (hw == null) {
            lines += "HW code: TIDAK TERBACA (GET_HW_CODE gagal — lihat log)."
        } else {
            lines += "HW code: ${describeHwCode(hw.hwCode)} [mentah: ${hw.rawHex}, status 0x%04X${statusName(hw.status)?.let { " ($it)" } ?: ""}]".format(hw.status)
        }
        if (socId == null) {
            lines += "SOC ID: tidak terbaca."
        } else if (socId.value == null) {
            lines += "SOC ID: panjang jawaban tidak masuk akal (${socId.declaredLength}) — tidak dipakai."
        } else {
            lines += "SOC ID: ${socId.valueHex} [status 0x%04X]".format(socId.status)
        }
        if (meId == null) {
            lines += "ME ID: tidak terbaca (di sebagian perangkat memang tidak tersedia)."
        } else if (meId.value == null) {
            lines += "ME ID: panjang jawaban tidak masuk akal (${meId.declaredLength}) — tidak dipakai."
        } else {
            lines += "ME ID: ${meId.valueHex} [status 0x%04X]".format(meId.status)
        }
        if (cfg == null) {
            lines += "Target config: TIDAK TERBACA — vonis keamanan tidak bisa diberikan. Ulangi tesnya (BROM sensitif soal timing)."
            lines += "Catatan: tes ini cuma membaca identitas & konfigurasi. Tidak ada SEND_AUTH, tidak ada SEND_DA, tidak ada tantangan auth yang dijawab."
            return lines
        }
        val c = cfg.config
        lines += "Target config mentah: 0x%08X [${cfg.rawHex}, status 0x%04X]".format(c.raw, cfg.status)
        lines += if (c.sbc) {
            "SBC: AKTIF — Secure Boot Control menyala; tanda tangan DA diverifikasi perangkat."
        } else {
            "SBC: nonaktif — verifikasi tanda tangan DA tidak berlaku dari bit ini."
        }
        lines += if (c.sla) {
            "SLA: AKTIF — kirim DA akan menuntut auth: tantangan SLA harus dijawab dengan kunci yang cocok. Tes ini TIDAK menjawabnya — berhenti di sini memang tujuannya."
        } else {
            "SLA: nonaktif — kirim DA tidak menuntut tantangan SLA dari bit ini."
        }
        lines += if (c.daa) {
            "DAA: AKTIF — Download Agent Authentication menyala; BROM hanya menerima DA1 yang lolos verifikasi tanda tangan DAA."
        } else {
            "DAA: nonaktif — verifikasi tanda tangan DA1 oleh BROM tidak berlaku dari bit ini."
        }
        if (c.extraBitsSet.isNotEmpty()) {
            lines += "Bit lain yang menyala: ${c.extraBitsSet.joinToString(", ") { "bit$it" }} (nama bit 3-8 beda antar-sumber; dilaporkan apa adanya)."
        }
        lines += when {
            c.sla && c.daa -> "Vonis terbaca: SLA + DAA aktif — gerbang auth tertutup untuk DA generik; hanya DA bertanda tangan Transsion + auth yang cocok yang berpeluang lewat (itu wilayah tes terpisah, bukan fitur ini)."
            c.sla -> "Vonis terbaca: SLA aktif — DA akan ditolak tanpa jawaban tantangan SLA yang benar."
            c.daa -> "Vonis terbaca: DAA aktif — DA generik tanpa tanda tangan yang diterima BROM akan ditolak."
            c.sbc -> "Vonis terbaca: hanya SBC yang aktif — DA tetap diverifikasi tanda tangannya, tanpa tantangan SLA/DAA."
            else -> "Vonis terbaca: SBC/SLA/DAA semua nonaktif pada bitmask ini — gerbang auth tidak terdeteksi menyala."
        }
        lines += "Catatan: tes ini cuma membaca identitas & konfigurasi. Tidak ada SEND_AUTH, tidak ada SEND_DA, tidak ada tantangan auth yang dijawab."
        return lines
    }
}
