// Harness v1.3.8 — Bedah percakapan DA2 sesudah BOOT_TO +
// percakapan DA2 baru (probe sinkron + pembuka acuan).
// Bukti perangkat: log v1.3.7 20261129-113356 — BOOT_TO lolos
// (ikat hash terbukti), lalu DEVICE_CTRL -> 0xC0010004 x2,
// UPLOAD "PGPT" -> 0xC0010003, READ_DATA -> 0xC0010003.
//
// Menguji:
//  A. Kode perintah tahap DA2 == kedua acuan (mtkclient
//     xflash_param.py Cmd == Penumbra cmd.rs): UPLOAD 0x010002,
//     READ_DATA 0x010005, BOOT_TO 0x010008, DEVICE_CTRL
//     0x010009, GET_PACKET_LENGTH 0x040007,
//     GET_PARTITION_TBL_CATA 0x040009, SLA_ENABLED_STATUS
//     0x040016, SETUP_ENVIRONMENT 0x010100,
//     SETUP_HW_INIT_PARAMS 0x010101, SYNC_SIGNAL 0x434E5953.
//     SLA kini LOLOS allowlist (GET read-only); kode tulis
//     tetap tertolak.
//  B. DA2_POST_BOOT_STEPS persis 7 anak tangga berurutan.
//  C. Tabel vonis da2SyncVerdict (5 kombinasi).
//  D. Konstanta drain (400 ms / 8 paket) + buildEnvParams 20 byte.
//  E. Ikatan source DaSessionClient: status ekor BOOT_TO
//     dicatat; syncDa2Session memakai buildEnvParams yang sama
//     dengan fase DA1 + da2SyncVerdict + drainPackets; urutan
//     definisi bootToDa2 < syncDa2Session < readSlaEnabledStatus
//     < refreshPacketLength; probe BEBAS perintah tulis.
//  F. Ikatan source MainActivity handler 3b: urutan panggilan
//     bootToDa2 -> syncDa2Session -> readSlaEnabledStatus ->
//     refreshPacketLength -> readPartitionTblCata.
//  G. Klasifikasi warna baris-baris log baru (LogSeverityLogic):
//     status ekor & toleransi NETRAL, probe WARN, tersinkron OK.
//  J. Versi 1.3.8 / versionCode 118.
//
// Argumen: [0]=DaSessionClient.kt [1]=MainActivity.kt
//          [2]=build.gradle.kts
import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.LogSeverityLogic
import java.io.File

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS: $name") }
    else { fail++; println("FAIL: $name ${if (extra.isNotEmpty()) "($extra)" else ""}") }
}

fun region(src: String, from: String, to: String): String {
    val a = src.indexOf(from)
    val b = src.indexOf(to, a + 1)
    if (a < 0 || b < 0) return ""
    return src.substring(a, b)
}

fun main(args: Array<String>) {
    val clientSrc = File(args[0]).readText()
    val mainSrc = File(args[1]).readText()
    val gradle = File(args[2]).readText()
    val L = DaSessionLogic

    // ---- A: kode perintah vs acuan ----
    check("A: UPLOAD == 0x010002 (acuan)", DaSessionLogic.Cmd.UPLOAD.code == 0x010002L)
    check("A: READ_DATA == 0x010005 (acuan)", DaSessionLogic.Cmd.READ_DATA.code == 0x010005L)
    check("A: BOOT_TO == 0x010008 (acuan)", DaSessionLogic.Cmd.BOOT_TO.code == 0x010008L)
    check("A: DEVICE_CTRL == 0x010009 (acuan)", DaSessionLogic.Cmd.DEVICE_CTRL.code == 0x010009L)
    check("A: GET_PACKET_LENGTH == 0x040007 (acuan)", DaSessionLogic.Cmd.GET_PACKET_LENGTH.code == 0x040007L)
    check("A: GET_PARTITION_TBL_CATA == 0x040009 (acuan)", DaSessionLogic.Cmd.GET_PARTITION_TBL_CATA.code == 0x040009L)
    check("A: SLA_ENABLED_STATUS == 0x040016 (acuan)", DaSessionLogic.Cmd.SLA_ENABLED_STATUS.code == 0x040016L)
    check("A: SETUP_ENVIRONMENT == 0x010100 (acuan)", DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code == 0x010100L)
    check("A: SETUP_HW_INIT_PARAMS == 0x010101 (acuan)", DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code == 0x010101L)
    check("A: SYNC_SIGNAL == 0x434E5953 (acuan)", L.SYNC_SIGNAL == 0x434E5953L)
    check("A: SLA lolos allowlist (GET read-only)", L.validateCommand(DaSessionLogic.Cmd.SLA_ENABLED_STATUS.code))
    check("A: DOWNLOAD tetap tertolak", !L.validateCommand(0x010001L))
    check("A: WRITE_DATA tetap tertolak", !L.validateCommand(0x010004L))
    check("A: FORMAT tetap tertolak", !L.validateCommand(0x010003L))
    check("A: FORMAT_PARTITION tetap tertolak", !L.validateCommand(0x010006L))

    // ---- B: anak tangga sesudah BOOT_TO ----
    check(
        "B: DA2_POST_BOOT_STEPS persis",
        L.DA2_POST_BOOT_STEPS == listOf(
            "BOOT_TO", "DA2_SYNC_PROBE", "SLA_STATUS", "PACKET_LENGTH",
            "PARTITION_TBL_CATA", "UPLOAD_PGPT", "READ_DATA_FALLBACK",
        ),
        L.DA2_POST_BOOT_STEPS.toString(),
    )

    // ---- C: vonis probe ----
    check("C: env+hw ok + akhir SYNC -> SYNCED",
        L.da2SyncVerdict(true, true, L.SYNC_SIGNAL) == DaSessionLogic.Da2SyncOutcome.SYNCED)
    check("C: env+hw ok + akhir 0 -> FINAL_NOT_SYNC",
        L.da2SyncVerdict(true, true, 0L) == DaSessionLogic.Da2SyncOutcome.FINAL_NOT_SYNC)
    check("C: env+hw ok + akhir -1 -> FINAL_NOT_SYNC",
        L.da2SyncVerdict(true, true, -1L) == DaSessionLogic.Da2SyncOutcome.FINAL_NOT_SYNC)
    check("C: env gugur -> REJECTED_ENV",
        L.da2SyncVerdict(false, false, -1L) == DaSessionLogic.Da2SyncOutcome.REJECTED_ENV)
    check("C: hw gugur -> REJECTED_HW_INIT",
        L.da2SyncVerdict(true, false, -1L) == DaSessionLogic.Da2SyncOutcome.REJECTED_HW_INIT)

    // ---- D: konstanta drain + env params ----
    check("D: DA2_DRAIN_IDLE_MS == 400", L.DA2_DRAIN_IDLE_MS == 400)
    check("D: DA2_DRAIN_MAX_PACKETS == 8", L.DA2_DRAIN_MAX_PACKETS == 8)
    check("D: buildEnvParams 20 byte (byte fase DA1)", L.buildEnvParams().size == 20)

    // ---- E: ikatan source DaSessionClient ----
    val boot = region(clientSrc, "fun bootToDa2", "fun readPartitionTblCata")
    check("E: bootToDa2 mencatat nilai status ekor", boot.contains("status ekor BOOT_TO = "))
    val probe = region(clientSrc, "fun syncDa2Session", "fun readSlaEnabledStatus")
    check("E: syncDa2Session ada & bertipe Da2SyncOutcome",
        clientSrc.contains("fun syncDa2Session(): DaSessionLogic.Da2SyncOutcome"))
    check("E: probe memakai buildEnvParams fase DA1", probe.contains("DaSessionLogic.buildEnvParams()"))
    check("E: probe memakai da2SyncVerdict", probe.contains("DaSessionLogic.da2SyncVerdict"))
    check("E: probe mendrain saat gugur", probe.contains("drainPackets("))
    check("E: probe mengirim SYNC_SIGNAL", probe.contains("DaSessionLogic.SYNC_SIGNAL"))
    check("E: probe bebas perintah tulis",
        !probe.contains("writeData") && !probe.contains("formatFlash") && !probe.contains("WriteCmd") && !probe.contains("DOWNLOAD"))
    check("E: readSlaEnabledStatus memakai SLA_ENABLED_STATUS",
        region(clientSrc, "fun readSlaEnabledStatus", "fun refreshPacketLength").contains("DaSessionLogic.Cmd.SLA_ENABLED_STATUS"))
    check("E: refreshPacketLength memakai GET_PACKET_LENGTH",
        region(clientSrc, "fun refreshPacketLength", "// ---------- v1.3.0: operasi TULIS DA").contains("DaSessionLogic.Cmd.GET_PACKET_LENGTH"))
    val iBoot = clientSrc.indexOf("fun bootToDa2")
    val iProbe = clientSrc.indexOf("fun syncDa2Session")
    val iSla = clientSrc.indexOf("fun readSlaEnabledStatus")
    val iPkt = clientSrc.indexOf("fun refreshPacketLength")
    check("E: urutan definisi bootToDa2 < probe < sla < packetLength",
        iBoot >= 0 && iBoot < iProbe && iProbe < iSla && iSla < iPkt)
    check("E: buildEnvParams dipakai >= 2x (DA1 + probe DA2)",
        clientSrc.split("buildEnvParams()").size - 1 >= 2)

    // ---- F: ikatan source handler 3b ----
    val hBoot = mainSrc.indexOf("session.bootToDa2(")
    val hProbe = mainSrc.indexOf("session.syncDa2Session()")
    val hSla = mainSrc.indexOf("session.readSlaEnabledStatus()")
    val hPkt = mainSrc.indexOf("session.refreshPacketLength()")
    val hCata = mainSrc.indexOf("session.readPartitionTblCata()")
    check("F: handler 3b urut bootToDa2 -> probe -> sla -> packetLength -> cata",
        hBoot >= 0 && hBoot < hProbe && hProbe < hSla && hSla < hPkt && hPkt < hCata)

    // ---- G: warna baris log baru ----
    val sev = LogSeverityLogic
    check("G: status ekor BOOT_TO NETRAL",
        sev.classify("Sesi DA: status ekor BOOT_TO = 0x434E5953 (SYNC_SIGNAL).") == LogSeverityLogic.Level.NEUTRAL)
    check("G: baris pembuka probe WARN (mengirim)",
        sev.classify("Sesi DA2: probe sinkronisasi DA2 — mengirim SYNC_SIGNAL + SETUP_ENVIRONMENT + SETUP_HW_INIT_PARAMS (byte parameter fase DA1).") == LogSeverityLogic.Level.WARN)
    check("G: DA2 tersinkron OK",
        sev.classify("Sesi DA2: DA2 tersinkron — sesi DA2 dibuka lewat sinkronisasi penuh.") == LogSeverityLogic.Level.OK)
    check("G: SLA tidak terbaca NETRAL",
        sev.classify("Sesi DA2: status SLA tidak terbaca (devctrl gagal/ditolak) — lanjut tanpa vonis SLA.") == LogSeverityLogic.Level.NEUTRAL)
    check("G: nilai SLA NETRAL",
        sev.classify("Sesi DA2: SLA_ENABLED_STATUS = 0 (0 = SLA nonaktif di DA2).") == LogSeverityLogic.Level.NEUTRAL)
    check("G: packet length gugur NETRAL",
        sev.classify("Sesi DA2: GET_PACKET_LENGTH DA2 tidak terbaca — packet length sesi DA1 dipertahankan (tulis=32768 baca=32768).") == LogSeverityLogic.Level.NEUTRAL)
    check("G: baris drain NETRAL",
        sev.classify("Sesi DA: drain (probe DA2 gugur di SETUP_ENVIRONMENT) paket 1 panjang=4 awalan=0xC0010003.") == LogSeverityLogic.Level.NEUTRAL)

    // ---- J: versi ----
    check("J: versionCode 118", gradle.contains("versionCode = 118"))
    check("J: versionName 1.3.8", gradle.contains("versionName = \"1.3.8\""))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
