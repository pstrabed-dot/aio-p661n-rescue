// Harness v1.2.5 — BEDAH PERCAKAPAN XFLASH + PERBAIKAN v1.2.5.
//
// Bukti perangkat (log 155055, dua larian identik): rantai
// otomatis v1.2.4 jalan dengan sesi attach SEGAR (sesi basi
// BUKAN penyebab lagi), tetapi sesudah "lanjut SYNC_SIGNAL"
// selalu ada stall ±5 dtk lalu tulisan gagal — rantai otomatis
// di SETUP_HW_INIT_PARAMS ("gagal menulis paket"), jalur ulang
// manual di SYNC_SIGNAL itu sendiri.
//
// Bedah byte-per-byte (app vs acuan):
// - Stall ±5 dtk BUKAN bacaan: semua bacaan fase sinkron
//   beranggaran 10 dtk (bacaan mati muncul di +10 dtk sebagai
//   status -1). 5 dtk persis = timeout bulkTransfer writeRaw.
//   Rekonstruksi: SYNC terkirim -> SETUP_ENVIRONMENT terkirim
//   DAN statusnya terbaca diterima -> tulisan
//   SETUP_HW_INIT_PARAMS memblokir penuh -> DA berhenti
//   mengalirkan endpoint OUT tepat sesudah memproses
//   SETUP_ENVIRONMENT.
// - Tabel divergensi vs mtkclient (xflash_lib.py sync()/
//   setup_env()/setup_hw_init()/xsend()/status(),
//   xflash_param.py, config/mtk_config.py) dan Penumbra
//   (da/xflash/protocol.rs upload_stage1, default CLI):
//   header paket (MAGIC 0xFEEEEEEF, type FLOW=1, panjang LE),
//   kode perintah (SYNC_SIGNAL 0x434E5953, SETUP_ENVIRONMENT
//   0x010100, SETUP_HW_INIT_PARAMS 0x010101), ukuran param
//   (env 20 byte, hw 4 byte), urutan langkah, dan pola baca
//   status (0/SYNC diterima; xread akhir menuntut SYNC_SIGNAL)
//   SEMUA IDENTIK — kecuali DUA hal:
//   (1) NILAI byte EnvParams log_channel: aplikasi 2 (USB)
//       vs acuan 1 (UART). mtkclient: mtk_config.py:81
//       logchannel="UART" -> setup_env log_channel=1.
//       Penumbra: usb_log_channel mati secara default (flag
//       --usb-log) -> log_channel = 1 + 0 = 1. Nilai lain
//       identik: log_level 2 = uartloglevel default,
//       system_os 1 = OS_LINUX (xflash_param.py:85).
//       Dengan channel USB, DA mengalihkan log-nya ke tautan
//       USB pada setup environment — titik persis aliran OUT
//       berhenti di log perangkat.
//   (2) POLA transfer paket SYNC: acuan menulis header dan
//       payload sebagai DUA tulisan (xsend usbwrite x2;
//       Penumbra write_all x2); v1.2.4 menulis 16 byte menyatu
//       dalam satu writeRaw. Byte identik, pola beda.
// - Kegagalan tulis sesudah stall: sekali endpoint OUT macet
//   (halt/data-toggle sisi perangkat), semua tulisan timeout
//   sampai detach — jalur DA tidak punya pemulihan apa pun.
//   Jalur fastboot aplikasi SUDAH punya obatnya dan terbukti
//   di keluarga perangkat ini: CLEAR_FEATURE(ENDPOINT_HALT)
//   + SET_INTERFACE (FastbootClient
//   .resetEndpointsAfterForceFastboot, log perangkat 12:44).
//
// Perbaikan v1.2.5 yang diuji harness ini:
//   F1 EnvParams log_channel default = 1 (produksi).
//   F2 Paket SYNC lewat writePacket (dua transfer, persis acuan).
//   F3 Pembersihan endpoint di attach/open + pemulihan
//      halt-dan-coba-lagi-sekali di writeRaw (diikat ke source).
//   F4 Timeout fase sinkron sempit (SYNC_WRITE 2000 /
//      SYNC_READ 2500): anggaran kasus-terburuk seluruh
//      percakapan 17.500 ms < masa hidup DA 20.000 ms.
//   F5 Ringkasan TX/RX paket fase sinkron di log (diikat source).
//
// Model perangkat di sini MODEL dari bentuk log, bukan klaim
// isi firmware DA: WedgeDevice menutup gerbang tulis OUT
// secara permanen sesudah memproses EnvParams ber-channel USB
// (mereproduksi urutan gagal log: sync OK, env OK, tulis hw
// mati, pemulihan halt TIDAK menolong — supaya harness jujur
// bahwa obat operatifnya adalah F1, bukan F3);
// TransientHaltDevice menutup gerbang sekali di tulisan
// perintah hw (halt transien — di titik inilah F3 menolong).
//
// args: [0]=DaSessionClient.kt [1]=BromClient.kt
//       [2]=MainActivity.kt [3]=build.gradle.kts

import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.RxFifo
import java.io.File

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS  $name") }
    else { fail++; println("FAIL  $name  $extra") }
}

// ------------------------------------------------------------------
// STREAM ACUAN — dibangun dari angka source acuan, BUKAN dari
// kode aplikasi: xflash_param.py (MAGIC 0xFEEEEEEF, DT_PROTOCOL
// _FLOW=1, SYNC_SIGNAL 0x434E5953), mtk_config.py (uartloglevel
// =2, logchannel "UART"->1), xflash_param.py (OS_LINUX=1).
// ------------------------------------------------------------------
fun refLe32(v: Long): ByteArray = ByteArray(4).also {
    it[0] = v.toByte(); it[1] = (v ushr 8).toByte(); it[2] = (v ushr 16).toByte(); it[3] = (v ushr 24).toByte()
}
fun refPacket(payload: ByteArray): ByteArray {
    val out = ByteArray(12 + payload.size)
    System.arraycopy(refLe32(0xFEEEEEEFL), 0, out, 0, 4)
    System.arraycopy(refLe32(1), 0, out, 4, 4)
    System.arraycopy(refLe32(payload.size.toLong()), 0, out, 8, 4)
    System.arraycopy(payload, 0, out, 12, payload.size)
    return out
}
val REF_ENV_PARAM: ByteArray = ByteArray(20).also {
    System.arraycopy(refLe32(2), 0, it, 0, 4)   // da_log_level = uartloglevel default
    System.arraycopy(refLe32(1), 0, it, 4, 4)   // log_channel = UART
    System.arraycopy(refLe32(1), 0, it, 8, 4)   // system_os = OS_LINUX
    System.arraycopy(refLe32(0), 0, it, 12, 4)  // ufs_provision
    System.arraycopy(refLe32(0), 0, it, 16, 4)  // reserved
}

// ------------------------------------------------------------------
// Model perangkat.
// ------------------------------------------------------------------
abstract class DeviceModel {
    val responses = java.util.ArrayDeque<ByteArray>()
    var gateOpen = true
    fun scriptResponses() {
        // Skrip balasan mengikuti urutan BACA host (sama seperti
        // harness v124 S1): env status, hw status, SYNC, lalu
        // devctrl agent/checksum/pktlen/emmc.
        fun st(v: Long) = refPacket(refLe32(v))
        fun data(p: ByteArray) = refPacket(p)
        responses.addLast(st(0)); responses.addLast(st(0)); responses.addLast(st(0x434E5953L))
        responses.addLast(st(0)); responses.addLast(st(0))
        responses.addLast(data("da1".toByteArray(Charsets.UTF_8)))
        responses.addLast(st(0)); responses.addLast(st(0)); responses.addLast(st(0))
        responses.addLast(st(0)); responses.addLast(st(0)); responses.addLast(st(0))
        val pkt = ByteArray(8)
        System.arraycopy(refLe32(0x10000), 0, pkt, 0, 4); System.arraycopy(refLe32(0x10000), 0, pkt, 4, 4)
        responses.addLast(data(pkt)); responses.addLast(st(0))
        responses.addLast(st(0)); responses.addLast(st(0))
        val emmc = ByteArray(96)
        System.arraycopy(refLe32(1), 0, emmc, 0, 4)
        System.arraycopy(refLe32(512), 0, emmc, 4, 4)
        fun put64(b: ByteArray, off: Int, v: Long) { for (i in 0..7) b[off + i] = (v ushr (8 * i)).toByte() }
        put64(emmc, 0x08, 0x400000); put64(emmc, 0x10, 0x400000); put64(emmc, 0x40, 0xE8F800000)
        responses.addLast(data(emmc)); responses.addLast(st(0))
    }
    open fun beforePacket(payload: ByteArray) {}
    open fun onPacketWritten(payload: ByteArray) {}
    /** true bila CLEAR_FEATURE membuka kembali gerbang tulis. */
    open fun clearHalt(): Boolean = false
}

class RefDevice : DeviceModel()

/** DA berhenti mengalirkan OUT secara permanen sesudah EnvParams ber-log_channel USB (2). */
class WedgeDevice : DeviceModel() {
    private var lastWasEnvCmd = false
    override fun onPacketWritten(payload: ByteArray) {
        if (payload.size == 4 && DaSessionLogic.u32le(payload, 0) == DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code) {
            lastWasEnvCmd = true
            return
        }
        if (lastWasEnvCmd && payload.size == 20) {
            if (DaSessionLogic.u32le(payload, 4) == 2L) gateOpen = false
        }
        lastWasEnvCmd = false
    }
    override fun clearHalt(): Boolean = false // macet logika DA — halt-clear tidak menolong
}

/** Gerbang tulis menutup SEKALI tepat di paket perintah SETUP_HW_INIT_PARAMS (halt transien). */
class TransientHaltDevice : DeviceModel() {
    private var tripped = false
    override fun beforePacket(payload: ByteArray) {
        if (!tripped && payload.size == 4 &&
            DaSessionLogic.u32le(payload, 0) == DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code
        ) {
            gateOpen = false
            tripped = true
        }
    }
    override fun clearHalt(): Boolean {
        if (!gateOpen) { gateOpen = true; return true }
        return false
    }
}

// ------------------------------------------------------------------
// Cermin host: OLD = perilaku v1.2.4 (sync menyatu satu transfer,
// EnvParams channel=2 eksplisit, tanpa pemulihan halt);
// NEW = perilaku v1.2.5 (sync lewat writePacket dua transfer,
// EnvParams produksi, pemulihan halt + coba lagi sekali).
// Framing selalu PRODUKSI (DaSessionLogic) — yang dibandingkan
// adalah perilaku percakapannya.
// ------------------------------------------------------------------
class HostSim(val device: DeviceModel, val newBehavior: Boolean) {
    val fifo = RxFifo()
    /** Setiap TRANSFER tulis mentah, berurutan (untuk cek pola pecah paket SYNC). */
    val transfers = mutableListOf<ByteArray>()
    /** Payload paket yang berhasil ditulis, berurutan. */
    val sentPayloads = mutableListOf<ByteArray>()
    val commandCodes = mutableListOf<Long>()
    var haltClears = 0
    var failedAt = ""

    private fun pullOne(): Boolean {
        val p = device.responses.poll() ?: return false
        fifo.offer(p)
        return true
    }
    private fun readExact(count: Int): ByteArray? {
        while (fifo.size < count) { if (!pullOne()) return null }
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

    private fun writeRaw(bytes: ByteArray): Boolean {
        if (!device.gateOpen) {
            if (!newBehavior) return false
            haltClears++
            if (!device.clearHalt()) return false
        }
        transfers += bytes
        return true
    }

    fun writePacket(payload: ByteArray): Boolean {
        device.beforePacket(payload)
        val header = DaSessionLogic.buildPacket(ByteArray(0)).copyOf(12)
        DaSessionLogic.putU32le(header, 8, payload.size.toLong())
        if (!writeRaw(header)) return false
        if (!writeRaw(payload)) return false
        sentPayloads += payload
        device.onPacketWritten(payload)
        return true
    }

    private fun sendData(parts: List<ByteArray>, step: String): Boolean {
        for (part in parts) {
            if (!writePacket(part)) { failedAt = step; return false }
        }
        val status = readStatusPacket()
        if (status != 0L && status != DaSessionLogic.SYNC_SIGNAL) { failedAt = step; return false }
        return true
    }
    private fun sendCmd(cmd: DaSessionLogic.Cmd, step: String): Boolean {
        if (!DaSessionLogic.validateCommand(cmd.code)) return false
        commandCodes += cmd.code
        return sendData(listOf(DaSessionLogic.le32(cmd.code)), step)
    }
    private fun devctrlGet(sub: DaSessionLogic.Cmd): ByteArray? {
        if (!sendCmd(DaSessionLogic.Cmd.DEVICE_CTRL, "devctrl")) return null
        if (!sendCmd(sub, "devctrl")) return null
        val data = readPacket() ?: return null
        if (readStatusPacket() != 0L) return null
        return data
    }
    private fun devctrlSet(sub: DaSessionLogic.Cmd, param: ByteArray): Boolean {
        if (!sendCmd(DaSessionLogic.Cmd.DEVICE_CTRL, "devctrl")) return false
        if (!sendCmd(sub, "devctrl")) return false
        return sendData(listOf(param), "devctrlSet")
    }

    /** Cermin syncSession (syncBytePreConsumed=true) + readStorageInfo. */
    fun runChain(): DaSessionLogic.StorageInfo? {
        commandCodes += DaSessionLogic.SYNC_SIGNAL
        if (newBehavior) {
            if (!writePacket(DaSessionLogic.le32(DaSessionLogic.SYNC_SIGNAL))) { failedAt = "SYNC_SIGNAL"; return null }
        } else {
            if (!writeRaw(DaSessionLogic.buildPacket(DaSessionLogic.le32(DaSessionLogic.SYNC_SIGNAL)))) { failedAt = "SYNC_SIGNAL"; return null }
            sentPayloads += DaSessionLogic.le32(DaSessionLogic.SYNC_SIGNAL)
            device.onPacketWritten(DaSessionLogic.le32(DaSessionLogic.SYNC_SIGNAL))
        }
        commandCodes += DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code
        val env = if (newBehavior) DaSessionLogic.buildEnvParams() else DaSessionLogic.buildEnvParams(logChannel = 2)
        if (!sendData(listOf(DaSessionLogic.le32(DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code), env), "SETUP_ENVIRONMENT")) return null
        commandCodes += DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code
        if (!sendData(listOf(DaSessionLogic.le32(DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code), ByteArray(4)), "SETUP_HW_INIT_PARAMS")) return null
        if (readStatusPacket() != DaSessionLogic.SYNC_SIGNAL) { failedAt = "SYNC_AKHIR"; return null }
        devctrlGet(DaSessionLogic.Cmd.GET_CONNECTION_AGENT) ?: return null
        if (!devctrlSet(DaSessionLogic.Cmd.SET_CHECKSUM_LEVEL, DaSessionLogic.le32(0))) return null
        devctrlGet(DaSessionLogic.Cmd.GET_PACKET_LENGTH) ?: return null
        val emmcData = devctrlGet(DaSessionLogic.Cmd.GET_EMMC_INFO) ?: return null
        return DaSessionLogic.parseEmmcInfo(emmcData)
    }
}

fun main(args: Array<String>) {
    val daClientSrc = File(args[0]).readText()
    val bromSrc = File(args[1]).readText()
    val mainSrc = File(args[2]).readText()
    val gradleSrc = File(args[3]).readText()

    // ------------------------------------------------------------------
    // R1 — EnvParams produksi == byte acuan persis (F1).
    // ------------------------------------------------------------------
    check("R1: EnvParams produksi identik byte acuan (log_level=2, log_channel=1/UART, os=1/LINUX, 0, 0)",
        DaSessionLogic.buildEnvParams().contentEquals(REF_ENV_PARAM),
        "prod=${DaSessionLogic.buildEnvParams().joinToString(" ") { "%02X".format(it) }}")
    check("R1: EnvParams channel USB (nilai lama) memang berbeda dari acuan tepat di byte log_channel",
        !DaSessionLogic.buildEnvParams(logChannel = 2).contentEquals(REF_ENV_PARAM) &&
            DaSessionLogic.buildEnvParams(logChannel = 2)[4] == 2.toByte() && REF_ENV_PARAM[4] == 1.toByte())

    // ------------------------------------------------------------------
    // R2 — Host BARU vs RefDevice: rantai tuntas dan aliran byte
    // host identik dengan stream acuan (F1+F2).
    // ------------------------------------------------------------------
    val refDev = RefDevice(); refDev.scriptResponses()
    val newHost = HostSim(refDev, newBehavior = true)
    val info = newHost.runChain()
    check("R2: host baru menuntaskan rantai (sync + info storage) melawan perangkat acuan", info != null)
    check("R2: info storage EMMC terparse parser produksi",
        info?.kindLabel == "EMMC" && info?.totalSize == 0x400000L + 0x400000L + 0xE8F800000L,
        "kind=${info?.kindLabel} total=${info?.totalSize}")
    // Stream acuan yang diharapkan (payload per paket):
    val expectedPayloads = mutableListOf<ByteArray>()
    expectedPayloads += refLe32(0x434E5953L)                       // SYNC_SIGNAL
    expectedPayloads += refLe32(DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code)
    expectedPayloads += REF_ENV_PARAM
    expectedPayloads += refLe32(DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code)
    expectedPayloads += ByteArray(4)
    // devctrl agent: DEVICE_CTRL, GET_CONNECTION_AGENT
    expectedPayloads += refLe32(DaSessionLogic.Cmd.DEVICE_CTRL.code)
    expectedPayloads += refLe32(DaSessionLogic.Cmd.GET_CONNECTION_AGENT.code)
    // devctrl checksum: DEVICE_CTRL, SET_CHECKSUM_LEVEL, param 0
    expectedPayloads += refLe32(DaSessionLogic.Cmd.DEVICE_CTRL.code)
    expectedPayloads += refLe32(DaSessionLogic.Cmd.SET_CHECKSUM_LEVEL.code)
    expectedPayloads += refLe32(0)
    // devctrl pktlen
    expectedPayloads += refLe32(DaSessionLogic.Cmd.DEVICE_CTRL.code)
    expectedPayloads += refLe32(DaSessionLogic.Cmd.GET_PACKET_LENGTH.code)
    // devctrl emmc
    expectedPayloads += refLe32(DaSessionLogic.Cmd.DEVICE_CTRL.code)
    expectedPayloads += refLe32(DaSessionLogic.Cmd.GET_EMMC_INFO.code)
    check("R2: urutan & isi payload host baru == stream acuan byte-per-byte",
        newHost.sentPayloads.size == expectedPayloads.size &&
            newHost.sentPayloads.indices.all { newHost.sentPayloads[it].contentEquals(expectedPayloads[it]) },
        "host=${newHost.sentPayloads.size} acuan=${expectedPayloads.size}")
    check("R2: paket SYNC terkirim sebagai DUA transfer (header 12 byte, lalu payload 4 byte) persis acuan",
        newHost.transfers.size >= 2 && newHost.transfers[0].size == 12 && newHost.transfers[1].size == 4 &&
            newHost.transfers[0].contentEquals(refPacket(refLe32(0x434E5953L)).copyOf(12)) &&
            newHost.transfers[1].contentEquals(refLe32(0x434E5953L)),
        "transfers=${newHost.transfers.take(2).map { it.size }}")

    // ------------------------------------------------------------------
    // R3 — Reproduksi kegagalan v1.2.4 (log 155055) di WedgeDevice:
    // host LAMA mati tepat di tulisan SETUP_HW_INIT_PARAMS;
    // host BARU tidak memicu wedge (channel=1) dan tuntas.
    // ------------------------------------------------------------------
    val wedgeOld = WedgeDevice(); wedgeOld.scriptResponses()
    val oldHost = HostSim(wedgeOld, newBehavior = false)
    val oldInfo = oldHost.runChain()
    check("R3: host lama MEREPRODUKSI kegagalan log 155055 (mati di SETUP_HW_INIT_PARAMS)",
        oldInfo == null && oldHost.failedAt == "SETUP_HW_INIT_PARAMS", "failedAt=${oldHost.failedAt}")
    check("R3: host lama sempat lolos SYNC + SETUP_ENVIRONMENT sebelum mati (bentuk log persis)",
        oldHost.sentPayloads.size >= 3 &&
            DaSessionLogic.u32le(oldHost.sentPayloads[2], 4) == 2L,
        "payloads=${oldHost.sentPayloads.size}")
    check("R3: paket SYNC host lama menyatu SATU transfer 16 byte (divergensi pola vs acuan)",
        oldHost.transfers.isNotEmpty() && oldHost.transfers[0].size == 16,
        "first=${oldHost.transfers.firstOrNull()?.size}")
    val wedgeNew = WedgeDevice(); wedgeNew.scriptResponses()
    val newHostW = HostSim(wedgeNew, newBehavior = true)
    val newInfoW = newHostW.runChain()
    check("R3: host baru TUNTAS melawan model wedge yang sama (channel=1 tidak memicu wedge)",
        newInfoW != null, "failedAt=${newHostW.failedAt}")
    check("R3: host baru tidak perlu pemulihan halt melawan wedge logika (F1 yang bekerja, bukan F3)",
        newHostW.haltClears == 0, "haltClears=${newHostW.haltClears}")
    // Kejujuran model: bila channel=2 tetap terkirim, gerbang
    // model menutup permanen dan CLEAR_FEATURE tidak menolong —
    // jadi obat operatif untuk bentuk gagal log adalah F1
    // (channel), sedangkan F3 hanya untuk halt transien (R4).
    val wedgeProp = run {
        val d = WedgeDevice()
        d.onPacketWritten(DaSessionLogic.le32(DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code))
        d.onPacketWritten(DaSessionLogic.buildEnvParams(logChannel = 2))
        !d.gateOpen && !d.clearHalt()
    }
    check("R3: model wedge channel=2 menutup gerbang permanen & CLEAR_FEATURE tidak menolong (obat operatif = F1)",
        wedgeProp)

    // ------------------------------------------------------------------
    // R4 — TransientHaltDevice: pemulihan halt (F3) menyelamatkan
    // percakapan; tanpa pemulihan, mati di titik yang sama.
    // ------------------------------------------------------------------
    val trNew = TransientHaltDevice(); trNew.scriptResponses()
    val trHostNew = HostSim(trNew, newBehavior = true)
    val trInfo = trHostNew.runChain()
    check("R4: host baru pulih dari halt transien (clear + coba lagi) dan tuntas",
        trInfo != null && trHostNew.haltClears == 1,
        "info=${trInfo != null} haltClears=${trHostNew.haltClears} failedAt=${trHostNew.failedAt}")
    val trOld = TransientHaltDevice(); trOld.scriptResponses()
    val trHostOld = HostSim(trOld, newBehavior = false)
    check("R4: host lama (tanpa pemulihan) mati di SETUP_HW_INIT_PARAMS pada halt yang sama",
        trHostOld.runChain() == null && trHostOld.failedAt == "SETUP_HW_INIT_PARAMS",
        "failedAt=${trHostOld.failedAt}")

    // ------------------------------------------------------------------
    // R5 — Anggaran waktu fase sinkron (F4) muat di masa hidup DA.
    // DIPERBARUI v1.3.5 (DIUNGKAPKAN): dua asersi asli seksi ini
    // mengikat model v1.2.5 (timeout per-langkah sempit sebagai
    // satu-satunya pembatas percakapan). Bedah T3a 29 Nov + vonis
    // panel membaliknya dengan sengaja: timeout tulis KEMBALI ke
    // 5000 ms (write SETUP_ENVIRONMENT mati persis di batas
    // 2000 ms di dua run perangkat) dan pembatas percakapan kini
    // DEADLINE KERAS 15000 ms yang dicek antar anak tangga di
    // syncSession (penegakannya dipin harness v135 seksi D).
    // Asersi pengganti mengikat invarian barunya persis.
    // ------------------------------------------------------------------
    check("R5: deadline keras percakapan sinkron 15000 ms < masa hidup DA 20000 ms",
        DaSessionLogic.SYNC_CONVERSATION_DEADLINE_MS == 15000 &&
            DaSessionLogic.SYNC_CONVERSATION_DEADLINE_MS < 20000)
    check("R5: timeout tulis sinkron kembali 5000 ms (vonis panel v1.3.5); baca tetap 2500 ms",
        DaSessionLogic.SYNC_WRITE_TIMEOUT_MS == 5000 && DaSessionLogic.SYNC_READ_TIMEOUT_MS == 2500)

    // ------------------------------------------------------------------
    // R6 — Ikatan source ke produksi (F2/F3/F5 + versi).
    // ------------------------------------------------------------------
    check("R6: BromClient mengekspos daInterface() untuk pembersihan SET_INTERFACE sesi DA",
        bromSrc.contains("fun daInterface()"))
    // DIPERBARUI v1.3.5 (DIUNGKAPKAN): asersi asli menuntut
    // attach() memanggil clearEndpointHalts(iface) — perilaku itu
    // justru TERSANGKA UTAMA bedah T3a (kegagalan bergeser satu
    // paket lebih awal tepat sesudah v1.2.5 menambahkannya) dan
    // DIHAPUS dari attach() atas vonis panel 4/4. Pembersihan
    // tetap ada di file untuk jalur open() (koneksi segar) —
    // asersi ini kini mengikat keberadaannya di sana; ketiadaan
    // panggilan di attach() dipin ketat oleh harness v135 (F1).
    check("R6: pembersihan endpoint tetap ada di file (v1.3.5: hanya jalur open())",
        daClientSrc.contains("clearEndpointHalts(iface)"))
    check("R6: pembersihan memakai CLEAR_FEATURE(ENDPOINT_HALT) persis jalur fastboot (0x02, 0x01, wIndex=alamat endpoint)",
        daClientSrc.contains("controlTransfer(0x02, 0x01, 0, ep.address, null, 0, 1000)"))
    // DIPERBARUI v1.3.5 (DIUNGKAPKAN): asersi asli menuntut
    // pemulihan CLEAR_FEATURE di writeRaw — di run perangkat
    // 29 Nov pemulihan itu sendiri mengembalikan -1 dan vonis
    // panel menghapusnya. Penggantinya dipin di sini: TANPA
    // panggilan pemulihan halt, DENGAN jeda 100 ms + percobaan
    // ulang polos (dipin per-region oleh harness v135 F2).
    check("R6: writeRaw v1.3.5 tanpa pemulihan CLEAR_FEATURE, dengan jeda 100 ms + coba ulang polos",
        !daClientSrc.contains("OUT (pemulihan)") && daClientSrc.contains("Thread.sleep(100)"))
    check("R6: SYNC_SIGNAL terkirim lewat writePacket dengan timeout fase sinkron (F2+F4)",
        daClientSrc.contains("writePacket(DaSessionLogic.le32(DaSessionLogic.SYNC_SIGNAL), DaSessionLogic.SYNC_WRITE_TIMEOUT_MS)"))
    check("R6: sendData SETUP_ENVIRONMENT & SETUP_HW_INIT_PARAMS memakai SYNC_READ/WRITE_TIMEOUT (F4)",
        daClientSrc.split("SYNC_READ_TIMEOUT_MS, DaSessionLogic.SYNC_WRITE_TIMEOUT_MS").size - 1 >= 2)
    check("R6: ringkasan TX/RX paket fase sinkron dicatat (F5)",
        daClientSrc.contains("Sesi DA: TX paket") && daClientSrc.contains("Sesi DA: RX paket"))
    check("R6: MainActivity menyerahkan interface BROM di kedua titik attach",
        mainSrc.split("iface = brom.daInterface()").size - 1 == 2)
    // DIPERBARUI mengikuti rilis (bukan dibalik): asersi pin versi
    // mengikuti rilis berjalan — harness v125 lahir di rilis
    // 1.2.5/109; diperbarui di 1.3.0/110, 1.3.1/111, 1.3.2/112,
    // 1.3.4/114 dan kini 1.3.5/115.
    // Semantik asersinya sama: file build.gradle.kts produksi
    // harus menyatakan versi rilis ini.
    check("R6: versi aplikasi 1.3.10 / versionCode 120",
        gradleSrc.contains("versionCode = 120") && gradleSrc.contains("versionName = \"1.3.10\""))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
