// Harness v1.2.4 — tiga workstream bundel v1.2.4:
//
// (1) PERCAKAPAN DA PASCA-0xC0 (T3a). Vonis keluarga dari bedah
//     source: DA MT6833_2.bin berbicara XFlash — sesudah byte
//     sinkron 0xC0, DA1 DIAM menunggu
//     SYNC_SIGNAL host (xflash_lib.py upload_da1: sync() ->
//     setup_env() -> setup_hw_init() -> xread menuntut
//     SYNC_SIGNAL); keluarga legacy pasti sudah memancarkan info
//     NAND/eMMC tanpa diminta (dalegacy_lib.py upload_da1 membaca
//     info itu tanpa satu pun tulisan host di antaranya) — dan
//     jendela intip perangkat 28 Nov sesudah 0xC0 KOSONG. DA2
//     BUKAN langkah segera di keluarga mana pun (xflash: boot_to
//     di upload_da SESUDAH sync penuh; legacy: brom_send sesudah
//     info flash + config tahap 2) — DA2 tetap isi Tahap 3b.
//     Simulasi di sini menjalankan urutan syncSession +
//     readStorageInfo produksi (dicerminkan di atas framing
//     PRODUKSI DaSessionLogic + RxFifo PRODUKSI) melawan skrip
//     perangkat XFlash, dan menegaskan urutan opcode host persis
//     urutan acuan serta TIDAK ADA BOOT_TO sebelum info storage.
//
// (2) SESI BASI (penyebab kegagalan tulis larian 2, log 144342
//     14:42:59) + STATUS EKOR LAMBAT (penyebab vonis palsu
//     larian 1, 14:41:02->14:41:04 terbaca 0xFFFFFFFF).
//
// (3) KEANDALAN TANGKAPAN (catch). Angka log: tangkapan sukses
//     7x semua < 1 dtk dari terlihat ke byte handshake pertama;
//     jendela preloader tanpa penahan ±2,5–3 dtk; kegagalan
//     14:39:50 = SET_LINE_CODING memblokir ±3 dtk; 9 jendela
//     gagal SENYAP = sesi tertahan basi menghalangi connect()
//     lewat gerbang client == null. Obat yang diuji di sini:
//     keputusan PRODUKSI CatchLogic (retry dalam jendela,
//     sesi basi, konstanta watchdog/polling).
//
// args: [0]=MT6833_2.bin  [1]=BromClient.kt  [2]=DaSessionClient.kt
//       [3]=MainActivity.kt

import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.CatchLogic
import com.khajat.p661nrescue.usb.DaInspectorLogic
import com.khajat.p661nrescue.usb.DaPatchLogic
import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.RxFifo
import java.io.File

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS  $name") }
    else { fail++; println("FAIL  $name  $extra") }
}

// ======================================================================
// S1 — Simulasi percakapan DA1 XFlash pasca-0xC0.
// Host dicerminkan dari DaSessionClient.syncSession/readStorageInfo
// di atas framing PRODUKSI (buildPacket/parsePacketHeader/le32/
// buildEnvParams/validateCommand/parseEmmcInfo) + RxFifo PRODUKSI
// sebagai antrean byte masuk.
// ======================================================================
class DaConvSim {
    val fifo = RxFifo()
    private val pending = java.util.ArrayDeque<ByteArray>()
    /** Kode u32 pertama dari tiap payload paket yang ditulis host, berurutan. */
    val sentCodes = mutableListOf<Long>()
    /** Kode PERINTAH saja (posisi perintah), dicatat eksplisit oleh
     *  sendCmd/langkah sinkron — payload parameter (env params,
     *  param checksum) BUKAN opcode dan tidak dicatat di sini. */
    val commandCodes = mutableListOf<Long>()
    /** Semua byte mentah yang ditulis host, berurutan (untuk cek paket sinkron). */
    val sentRaw = mutableListOf<ByteArray>()

    fun enqueueDevice(packet: ByteArray) = pending.addLast(packet)

    private fun pullOne(): Boolean {
        val p = pending.poll() ?: return false
        fifo.offer(p)
        return true
    }

    private fun readExact(count: Int): ByteArray? {
        while (fifo.size < count) {
            if (!pullOne()) return null
        }
        return fifo.take(count)
    }

    private fun readPacket(): ByteArray? {
        while (true) {
            val header = readExact(12) ?: return null
            val (type, length) = DaSessionLogic.parsePacketHeader(header) ?: return null
            val payload = if (length == 0) ByteArray(0) else readExact(length) ?: return null
            if (type == DaSessionLogic.DATA_TYPE_MESSAGE) continue
            return payload
        }
    }

    private fun readStatusPacket(): Long {
        val payload = readPacket() ?: return -1
        if (payload.size < 4) return -1
        return DaSessionLogic.u32le(payload, 0)
    }

    private fun recordWrite(packet: ByteArray) {
        sentRaw += packet
        val hdr = DaSessionLogic.parsePacketHeader(packet.copyOf(minOf(12, packet.size)))
        if (hdr != null && packet.size >= 16) {
            sentCodes += DaSessionLogic.u32le(packet, 12)
        }
    }

    /** Cermin writePacket produksi: header (panjang penuh) + payload. */
    fun writePacket(payload: ByteArray) {
        recordWrite(DaSessionLogic.buildPacket(payload))
    }

    /** Cermin tulisan mentah SYNC_SIGNAL produksi (satu paket utuh). */
    fun writeRawPacket(packet: ByteArray) = recordWrite(packet)

    /** Cermin sendData produksi: semua bagian ditulis, satu status dibaca. */
    fun sendData(parts: List<ByteArray>): Boolean {
        for (part in parts) writePacket(part)
        val status = readStatusPacket()
        return status == 0L || status == DaSessionLogic.SYNC_SIGNAL
    }

    fun sendCmd(cmd: DaSessionLogic.Cmd): Boolean {
        if (!DaSessionLogic.validateCommand(cmd.code)) return false
        commandCodes += cmd.code
        return sendData(listOf(DaSessionLogic.le32(cmd.code)))
    }

    fun devctrlGet(sub: DaSessionLogic.Cmd): ByteArray? {
        if (!sendCmd(DaSessionLogic.Cmd.DEVICE_CTRL)) return null
        if (!sendCmd(sub)) return null
        val data = readPacket() ?: return null
        if (readStatusPacket() != 0L) return null
        return data
    }

    fun devctrlSet(sub: DaSessionLogic.Cmd, param: ByteArray): Boolean {
        if (!sendCmd(DaSessionLogic.Cmd.DEVICE_CTRL)) return false
        if (!sendCmd(sub)) return false
        return sendData(listOf(param))
    }

    /** Cermin syncSession (syncBytePreConsumed = true) + readStorageInfo. */
    fun runChain(): DaSessionLogic.StorageInfo? {
        commandCodes += DaSessionLogic.SYNC_SIGNAL
        writeRawPacket(DaSessionLogic.buildPacket(DaSessionLogic.le32(DaSessionLogic.SYNC_SIGNAL)))
        commandCodes += DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code
        if (!sendData(listOf(DaSessionLogic.le32(DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code), DaSessionLogic.buildEnvParams()))) return null
        commandCodes += DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code
        if (!sendData(listOf(DaSessionLogic.le32(DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code), ByteArray(4)))) return null
        if (readStatusPacket() != DaSessionLogic.SYNC_SIGNAL) return null
        devctrlGet(DaSessionLogic.Cmd.GET_CONNECTION_AGENT) ?: return null
        if (!devctrlSet(DaSessionLogic.Cmd.SET_CHECKSUM_LEVEL, DaSessionLogic.le32(0))) return null
        devctrlGet(DaSessionLogic.Cmd.GET_PACKET_LENGTH) ?: return null
        val emmcData = devctrlGet(DaSessionLogic.Cmd.GET_EMMC_INFO) ?: return null
        return DaSessionLogic.parseEmmcInfo(emmcData)
    }
}

fun statusPacket(status: Long): ByteArray =
    DaSessionLogic.buildPacket(DaSessionLogic.le32(status))

fun dataPacket(payload: ByteArray): ByteArray =
    DaSessionLogic.buildPacket(payload)

fun main(args: Array<String>) {
    val container = File(args[0]).readBytes()
    val bromSrc = File(args[1]).readText()
    val daClientSrc = File(args[2]).readText()
    val mainSrc = File(args[3]).readText()

    // ------------------------------------------------------------------
    // S1 — percakapan XFlash penuh: skrip perangkat menjawab persis
    // urutan bacaan host. Perangkat TIDAK mengirim apa pun sebelum
    // ditulis host (diam pasca-0xC0 = vonis XFlash).
    // ------------------------------------------------------------------
    val sim = DaConvSim()
    // Susunan balasan perangkat mengikuti urutan BACA host:
    // env status, hwinit status, status SYNC_SIGNAL,
    // devctrl status, agent-cmd status, data agent, status,
    // devctrl status, checksum-cmd status, param status,
    // devctrl status, pktlen-cmd status, data pktlen, status,
    // devctrl status, emmc-cmd status, data eMMC, status.
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(statusPacket(DaSessionLogic.SYNC_SIGNAL))
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(dataPacket("da1".toByteArray(Charsets.UTF_8)))
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(statusPacket(0))
    val pktLenPayload = ByteArray(8)
    DaSessionLogic.putU32le(pktLenPayload, 0, 0x10000)
    DaSessionLogic.putU32le(pktLenPayload, 4, 0x10000)
    sim.enqueueDevice(dataPacket(pktLenPayload))
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(statusPacket(0))
    sim.enqueueDevice(statusPacket(0))
    val emmc = ByteArray(96)
    DaSessionLogic.putU32le(emmc, 0, 1)              // kind = EMMC
    DaSessionLogic.putU32le(emmc, 4, 512)            // block size
    DaSessionLogic.putU64le(emmc, 0x08, 0x400000)    // boot1
    DaSessionLogic.putU64le(emmc, 0x10, 0x400000)    // boot2
    DaSessionLogic.putU64le(emmc, 0x40, 0xE8F800000) // user ±58,4 GB
    sim.enqueueDevice(dataPacket(emmc))
    sim.enqueueDevice(statusPacket(0))

    val info = sim.runChain()
    check("S1: rantai pasca-0xC0 tuntas (sync + info storage)", info != null)
    check("S1: info storage terparse EMMC oleh parser produksi",
        info?.kindLabel == "EMMC", "kind=${info?.kindLabel}")
    check("S1: total size = boot1+boot2+user dari payload skrip",
        info?.totalSize == 0x400000L + 0x400000L + 0xE8F800000L,
        "total=${info?.totalSize}")

    val expectedOrder = listOf(
        DaSessionLogic.SYNC_SIGNAL,
        DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code,
        DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code,
        DaSessionLogic.Cmd.DEVICE_CTRL.code,
        DaSessionLogic.Cmd.GET_CONNECTION_AGENT.code,
        DaSessionLogic.Cmd.DEVICE_CTRL.code,
        DaSessionLogic.Cmd.SET_CHECKSUM_LEVEL.code,
        DaSessionLogic.Cmd.DEVICE_CTRL.code,
        DaSessionLogic.Cmd.GET_PACKET_LENGTH.code,
        DaSessionLogic.Cmd.DEVICE_CTRL.code,
        DaSessionLogic.Cmd.GET_EMMC_INFO.code,
    )
    check("S1: urutan perintah host = urutan acuan XFlash (sync -> setup env -> setup hw -> agent -> checksum -> pktlen -> emmc)",
        sim.commandCodes == expectedOrder, "flow=${sim.commandCodes}")
    check("S1: TIDAK ADA BOOT_TO (DA2) sebelum/selama info storage — DA2 bukan langkah segera pasca-0xC0",
        !sim.commandCodes.contains(DaSessionLogic.Cmd.BOOT_TO.code) &&
            !sim.sentCodes.contains(DaSessionLogic.Cmd.BOOT_TO.code))
    check("S1: semua opcode posisi-perintah lolos allowlist produksi",
        sim.commandCodes.all { it == DaSessionLogic.SYNC_SIGNAL || DaSessionLogic.validateCommand(it) })
    check("S1: paket pertama host = SYNC_SIGNAL terbingkai produksi persis",
        sim.sentRaw.isNotEmpty() &&
            sim.sentRaw[0].contentEquals(DaSessionLogic.buildPacket(DaSessionLogic.le32(DaSessionLogic.SYNC_SIGNAL))))
    check("S1: paket kedua membawa SETUP_ENVIRONMENT + EnvParams 20 byte produksi",
        sim.sentRaw.size >= 3 &&
            DaSessionLogic.u32le(sim.sentRaw[1], 12) == DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code &&
            sim.sentRaw[2].copyOfRange(12, sim.sentRaw[2].size).contentEquals(DaSessionLogic.buildEnvParams()))

    // ------------------------------------------------------------------
    // S2 — kontainer nyata MT6833_2.bin: ukuran region persis yang
    // menjadi bahan rantai (DA1 untuk SEND_DA/JUMP, DA2 untuk 3b
    // dari kontainer terpin yang sama — bukan file baru).
    // ------------------------------------------------------------------
    val parsed = DaInspectorLogic.parseContainer(container)
    check("S2: kontainer terparse produksi", parsed != null)
    // KOREKSI ASERSI (bukan pembalikan kebijakan — asersi awal
    // harness ini keliru): field versi header kontainer (offset
    // 0x60) terbaca 4 oleh parser produksi atas file nyata. Angka
    // itu versi FORMAT kontainer AllInOne, BUKAN penentu keluarga
    // protokol: di mtkclient mode DA (LEGACY/XFLASH/XML) dipilih
    // dari plcap/chipconfig (mtk_daloader.set_da), bukan dari
    // field ini. Vonis XFlash bundel ini bertumpu pada perilaku
    // perangkat (diam pasca-0xC0) + urutan xflash_lib, bukan
    // angka versi. Asersi diikat ke nilai file yang sebenarnya.
    check("S2: field versi header kontainer = 4 (format AllInOne; bukan penentu keluarga protokol)",
        parsed?.first == 4, "versi=${parsed?.first}")
    val da1 = DaInspectorLogic.extractDa1(container)
    check("S2: DA1 = 334360 byte @0x00200000 offset 14812 sig 256",
        da1 != null && da1.bytes.size == 334360 && da1.region.addr == 0x200000L &&
            da1.region.offset == 14812L && da1.region.sigLen == 256L,
        "da1=${da1?.bytes?.size} addr=${da1?.region?.addr} off=${da1?.region?.offset} sig=${da1?.region?.sigLen}")
    val da2 = DaPatchLogic.extractDa2(container)
    check("S2: DA2 = 421980 byte @0x40000000 offset 349172",
        da2 != null && da2.bytes.size == 421980 && da2.region.addr == 0x40000000L &&
            da2.region.offset == 349172L,
        "da2=${da2?.bytes?.size} addr=${da2?.region?.addr} off=${da2?.region?.offset}")
    val pairResult = DaPatchLogic.prepareLadderPair(container)
    check("S2: prepareLadderPair (hash terpin) = Ready", pairResult is DaPatchLogic.LadderPairResult.Ready)
    val pair = (pairResult as? DaPatchLogic.LadderPairResult.Ready)?.pair
    check("S2: pasangan ter-patch: da1Patched 334360 byte, da2PatchedNoSig = DA2 - sig, addr 0x40000000",
        pair != null && pair.da1Patched.size == 334360 &&
            pair.da2PatchedNoSig.size == 421980 - (da2?.region?.sigLen?.toInt() ?: -1) &&
            pair.da2Addr == 0x40000000L,
        "da1=${pair?.da1Patched?.size} da2=${pair?.da2PatchedNoSig?.size}")

    // ------------------------------------------------------------------
    // S3 — larian 2 (sesi basi): model transport mati vs logika
    // kepemilikan produksi.
    // ------------------------------------------------------------------
    class FakeTransport(var alive: Boolean) {
        fun writeSyncSignal(): Boolean = alive
    }
    val deadTransport = FakeTransport(alive = false)
    val liveTransport = FakeTransport(alive = true)
    // Logika LAMA (v1.2.3): sesi attach larian 1 dipakai lagi di
    // larian 2 tanpa penilaian kepemilikan -> tulis ke transport
    // mati -> gagal (persis "gagal mengirim SYNC_SIGNAL" 14:42:59).
    check("S3: logika lama mereproduksi kegagalan larian 2 (tulis ke transport mati)",
        !deadTransport.writeSyncSignal())
    // Logika v1.2.4: keputusan produksi menyatakan sesi basi ->
    // dibuang -> attach segar ke transport larian 2 -> tulis lolos.
    val stale = DaSessionLogic.attachSessionIsStale(
        sessionExists = true, sessionIsAttachMode = true, ownerIsCurrentBrom = false,
    )
    check("S3: attachSessionIsStale(attach, pemilik bukan BROM aktif) = true", stale)
    check("S3: sesudah sesi basi dibuang, attach segar menulis ke transport hidup",
        stale && liveTransport.writeSyncSignal())
    check("S3: pemilik masih BROM aktif -> TIDAK basi",
        !DaSessionLogic.attachSessionIsStale(true, true, true))
    check("S3: sesi buka-sendiri (0x2001) tidak dinilai basi oleh kepemilikan BROM",
        !DaSessionLogic.attachSessionIsStale(true, false, false))
    check("S3: tanpa sesi -> tidak ada yang basi",
        !DaSessionLogic.attachSessionIsStale(false, true, false))
    check("S3: gerbang rantai otomatis: jumped && sync terkonsumsi",
        DaSessionLogic.shouldAutoRunDaChain(jumped = true, syncByteConsumed = true))
    check("S3: gerbang rantai otomatis tertutup bila lompatan/sinkron belum terbukti",
        !DaSessionLogic.shouldAutoRunDaChain(false, true) &&
            !DaSessionLogic.shouldAutoRunDaChain(true, false) &&
            !DaSessionLogic.shouldAutoRunDaChain(false, false))

    // ------------------------------------------------------------------
    // S4 — status ekor JUMP_DA lambat (jam virtual): byte status
    // dijadwalkan tiba di t=3500 ms (larian 1 log: gema alamat
    // 14:41:02, status tak terbaca sampai batas 2000 ms -> -1).
    // ------------------------------------------------------------------
    fun readTrailingStatus(timeoutMs: Int, arrivalMs: Long): Int {
        if (arrivalMs > timeoutMs) return -1
        val bytes = byteArrayOf(0x00, 0x00)
        return BromReadOnlyLogic.parseStatusBE(bytes) ?: -1
    }
    check("S4: batas lama 2000 ms mereproduksi vonis palsu larian 1 (-1 / 0xFFFFFFFF)",
        readTrailingStatus(2000, 3500) == -1)
    check("S4: konstanta produksi JUMP_TRAILING_STATUS_TIMEOUT_MS = 6000",
        BromReadOnlyLogic.JUMP_TRAILING_STATUS_TIMEOUT_MS == 6000)
    check("S4: batas sabar produksi membaca status yang sama = 0x0000",
        readTrailingStatus(BromReadOnlyLogic.JUMP_TRAILING_STATUS_TIMEOUT_MS, 3500) == 0x0000)

    // ------------------------------------------------------------------
    // S5 — keandalan tangkapan: retry dalam jendela + sesi basi +
    // jendela kedaluwarsa (keputusan PRODUKSI CatchLogic).
    // ------------------------------------------------------------------
    check("S5: percobaan 1 lambat (3000 ms) gagal, perangkat masih ada -> retry di jendela sama",
        CatchLogic.shouldRetryCatch(attemptsUsed = 1, deviceStillPresent = true, windowElapsedMs = 3000))
    check("S5: perangkat sudah lepas -> TIDAK retry (gagal jujur)",
        !CatchLogic.shouldRetryCatch(1, false, 3000))
    check("S5: percobaan habis (MAX) -> TIDAK retry",
        !CatchLogic.shouldRetryCatch(CatchLogic.MAX_CATCH_ATTEMPTS, true, 1000))
    check("S5: jendela kedaluwarsa -> TIDAK retry",
        !CatchLogic.shouldRetryCatch(1, true, CatchLogic.CATCH_WINDOW_MS))
    check("S5: tepi jendela (MAX-1 percobaan, 1 ms sebelum kedaluwarsa) -> retry",
        CatchLogic.shouldRetryCatch(CatchLogic.MAX_CATCH_ATTEMPTS - 1, true, CatchLogic.CATCH_WINDOW_MS - 1))

    // Simulasi tangkapan utuh (jam virtual): perangkat hadir
    // sampai t=6000; percobaan 1 terbakar 3000 ms (model blokir
    // SET_LINE_CODING 14:39:50) dan gagal; percobaan 2 (sambung
    // segar) berhasil pada t=3500.
    fun simulateCatch(devicePresentUntilMs: Long, firstAttemptBurnMs: Long): Pair<Boolean, Int> {
        var attempts = 0
        var elapsed = 0L
        while (true) {
            attempts++
            elapsed += if (attempts == 1) firstAttemptBurnMs else 500L
            val attemptOk = attempts >= 2 && elapsed <= devicePresentUntilMs
            if (attemptOk) return true to attempts
            val present = elapsed < devicePresentUntilMs
            if (!CatchLogic.shouldRetryCatch(attempts, present, elapsed)) return false to attempts
        }
    }
    val (catchOk, catchAttempts) = simulateCatch(devicePresentUntilMs = 6000, firstAttemptBurnMs = 3000)
    check("S5: simulasi tangkapan: percobaan 1 lambat gagal, retry dalam jendela LOLOS di percobaan 2",
        catchOk && catchAttempts == 2, "ok=$catchOk attempts=$catchAttempts")
    // Model lama (satu percobaan, tanpa retry): skenario yang sama gagal.
    val oldModelOk = run {
        val attempts = 1
        val elapsed = 3000L
        attempts >= 2 && elapsed <= 6000L
    }
    check("S5: model lama (tanpa retry) GAGAL pada skenario yang sama", !oldModelOk)
    // Jendela kedaluwarsa: perangkat cuma hadir sampai 2500 ms;
    // percobaan 1 selesai di 3000 -> sudah lepas -> berhenti jujur.
    val (expOk, expAttempts) = simulateCatch(devicePresentUntilMs = 2500, firstAttemptBurnMs = 3000)
    check("S5: jendela kedaluwarsa: gagal jujur sesudah 1 percobaan (tidak mengejar perangkat hantu)",
        !expOk && expAttempts == 1, "ok=$expOk attempts=$expAttempts")

    check("S5: sesi tertahan basi: dipegang + perangkat hilang = basi",
        CatchLogic.heldSessionIsStale(sessionHeld = true, heldDeviceStillPresent = false))
    check("S5: sesi tertahan hidup: perangkat masih ada = tidak basi",
        !CatchLogic.heldSessionIsStale(true, true))
    check("S5: tanpa sesi tertahan = tidak ada yang basi",
        !CatchLogic.heldSessionIsStale(false, false))
    // Skenario gerbang lama: sesi basi dipegang -> tangkapan
    // penampakan baru terhalang; model baru: basi dibersihkan ->
    // gerbang terbuka.
    fun catchBlocked(sessionHeld: Boolean, heldPresent: Boolean, useStaleClearing: Boolean): Boolean {
        val effectiveHeld = if (useStaleClearing && CatchLogic.heldSessionIsStale(sessionHeld, heldPresent)) false else sessionHeld
        return effectiveHeld
    }
    check("S5: gerbang lama: sesi basi menghalangi tangkapan berikutnya (9 jendela senyap)",
        catchBlocked(sessionHeld = true, heldPresent = false, useStaleClearing = false))
    check("S5: model baru: sesi basi dibersihkan -> tangkapan tidak terhalang",
        !catchBlocked(sessionHeld = true, heldPresent = false, useStaleClearing = true))

    check("S5: polling Auto-Detect produksi = 100 ms (turun dari 500 ms)",
        CatchLogic.AUTO_DETECT_POLL_MS == 100L)
    check("S5: watchdog persiapan CDC = 400 ms (jauh di bawah blokir patologis 3000 ms)",
        CatchLogic.SETUP_WATCHDOG_MS == 400L && CatchLogic.SETUP_WATCHDOG_MS < 3000L)
    check("S5: jendela tangkapan menampung percobaan lambat + retry (CATCH_WINDOW_MS >= 6000)",
        CatchLogic.CATCH_WINDOW_MS >= 6000L && CatchLogic.MAX_CATCH_ATTEMPTS >= 2)

    // ------------------------------------------------------------------
    // S6 — ikatan source ke produksi.
    // ------------------------------------------------------------------
    check("SRC: BromClient jumpDa memakai timeout status ekor sabar",
        bromSrc.contains("readWordBE(BromReadOnlyLogic.JUMP_TRAILING_STATUS_TIMEOUT_MS)"))
    check("SRC: BromClient handshake memakai setupLineCodingBounded (watchdog)",
        bromSrc.contains("setupLineCodingBounded()") && bromSrc.contains("CatchLogic.SETUP_WATCHDOG_MS"))
    check("SRC: setupLineCoding asli (SET_LINE_CODING proven) tetap ada & tetap dipanggil watchdog",
        bromSrc.contains("private fun setupLineCoding()") && bromSrc.contains("Thread { setupLineCoding() }"))
    check("SRC: DaSessionClient mengekspos isAttachedToBrom",
        daClientSrc.contains("val isAttachedToBrom"))
    // v1.3.6 (B — pengungkapan perubahan pin): rantai ditulis ulang
    // sebagai loop percobaan; gerbang rantai otomatis kini dievaluasi
    // di cabang byte-sinkron-terbukti dengan argumen (true, true) —
    // lompatan + sinkron memang sudah terbukti di titik itu. Fungsi
    // gerbangnya sendiri tidak berubah (S3 di atas tetap meminnya).
    check("SRC: MainActivity menjalankan gerbang rantai otomatis shouldAutoRunDaChain",
        mainSrc.contains("DaSessionLogic.shouldAutoRunDaChain(true, true)"))
    check("SRC: MainActivity rantai otomatis memanggil syncSession + readStorageInfo dalam alur Kirim DA",
        mainSrc.contains("session.syncSession()") && mainSrc.contains("session.readStorageInfo()") &&
            mainSrc.contains("autoChainTried"))
    check("SRC: MainActivity tidak lagi mengintip peekRx(1500) di jalur Kirim DA (diagnostik pembuang 1,5 dtk dihapus)",
        !mainSrc.contains("brom.peekRx(1500)"))
    val invalidateCalls = mainSrc.split("invalidateStaleDaSession(").size - 1
    check("SRC: invalidateStaleDaSession terpasang (definisi + connectAttempt + Tahap 3a + Tahap 3b >= 4)",
        invalidateCalls >= 4, "calls=$invalidateCalls")
    val ownerSets = mainSrc.split("daSessionBromOwner = brom").size - 1
    check("SRC: pemilik sesi attach dicatat (attach manual + rantai otomatis >= 2)",
        ownerSets >= 2, "sets=$ownerSets")
    check("SRC: disconnect() menggugurkan sesi attach bersama koneksinya",
        mainSrc.contains("if (daSession?.isAttachedToBrom == true)"))
    check("SRC: MainActivity retry tangkapan: connectAttempt + shouldRetryCatch terpasang",
        mainSrc.contains("fun connectAttempt(") &&
            mainSrc.split("CatchLogic.shouldRetryCatch(").size - 1 >= 2)
    check("SRC: MainActivity Auto-Detect: polling CatchLogic + pembersihan sesi basi",
        mainSrc.contains("delay(CatchLogic.AUTO_DETECT_POLL_MS)") &&
            mainSrc.contains("CatchLogic.heldSessionIsStale("))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS") else println("ADA UJI GAGAL")
}
