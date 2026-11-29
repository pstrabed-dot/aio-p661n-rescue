// Harness v1.3.9 — Probe sinkron DA2 DICABUT (divonis perangkat,
// log 20261129-131527: DA2 menolak percakapan sinkron gaya DA1)
// + pembuka tahap DA2 = handle_sla kedua acuan, jalur dummy.
//
// Menguji:
//  A. Kode perintah tahap DA2 == kedua acuan (mtkclient
//     xflash_param.py Cmd == Penumbra cmd.rs): UPLOAD 0x010002,
//     READ_DATA 0x010005, BOOT_TO 0x010008, DEVICE_CTRL
//     0x010009, GET_PACKET_LENGTH 0x040007,
//     GET_PARTITION_TBL_CATA 0x040009, SLA_ENABLED_STATUS
//     0x040016, SET_REMOTE_SEC_POLICY 0x02000B (BARU),
//     SETUP_ENVIRONMENT 0x010100, SETUP_HW_INIT_PARAMS
//     0x010101, SYNC_SIGNAL 0x434E5953. SET_REMOTE_SEC_POLICY
//     lolos allowlist (mesin sesi); GET_DEV_FW_INFO 0x040013
//     SENGAJA tetap tertolak (jalur dummy tidak memanggilnya);
//     kode tulis tetap tertolak.
//  B. DA2_POST_BOOT_STEPS persis 7 anak tangga berurutan —
//     DA2_SYNC_PROBE hilang, SLA_AUTH sesudah SLA_STATUS.
//  C. Tabel vonis slaAuthOutcome (4 kombinasi).
//  D. SLA_DUMMY_SIGNATURE_SIZE == 256 + buildEnvParams 20 byte
//     (byte fase DA1 tidak berubah).
//  E. Ikatan source DaSessionClient: probe BENAR-BENAR hilang
//     (syncDa2Session/drainPackets/Da2SyncOutcome/da2SyncVerdict
//     tidak ada di source produksi mana pun yang diperiksa);
//     attemptDa2SlaDummyAuth memakai SET_REMOTE_SEC_POLICY lewat
//     devctrlSet + ByteArray(SLA_DUMMY_SIGNATURE_SIZE) +
//     slaAuthOutcome; GET_DEV_FW_INFO tidak muncul di client;
//     urutan definisi bootToDa2 < readSlaEnabledStatus <
//     attemptDa2SlaDummyAuth < refreshPacketLength; status ekor
//     BOOT_TO tetap dicatat.
//  F. Ikatan source MainActivity handler 3b: urutan panggilan
//     bootToDa2 -> readSlaEnabledStatus ->
//     attemptDa2SlaDummyAuth -> refreshPacketLength ->
//     readPartitionTblCata; otentikasi digerbang nilai SLA
//     (slaValue != 0L); tidak ada panggilan probe.
//  G. Klasifikasi warna baris-baris log baru (LogSeverityLogic):
//     pembuka otentikasi WARN, LOLOS = OK, ditolak/transport
//     NETRAL, status ekor & SLA & packet length NETRAL.
//  J. Versi 1.3.10 / versionCode 120.
//
// PERUBAHAN dari v138 (pengungkapan per butir):
//  - B: daftar langkah diganti (probe keluar, SLA_AUTH masuk).
//  - C: tabel da2SyncVerdict (5 uji) DIGANTI tabel
//    slaAuthOutcome (4 uji) — fungsi probe dihapus dari produksi.
//  - D: dua uji konstanta drain DIGANTI satu uji ukuran dummy.
//  - E/F/G: ikatan & warna baris probe DIGANTI ikatan & warna
//    baris otentikasi SLA; uji baris drain dihapus (barisnya
//    tidak ada lagi). Uji status ekor BOOT_TO dipertahankan.
//  - A: ditambah SET_REMOTE_SEC_POLICY + penolakan
//    GET_DEV_FW_INFO. Sisanya identik v138.
//
// Argumen: [0]=DaSessionClient.kt [1]=MainActivity.kt
//          [2]=build.gradle.kts [3]=DaSessionLogic.kt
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
    val logicSrc = File(args[3]).readText()
    val L = DaSessionLogic

    // ---- A: kode perintah vs acuan ----
    check("A: UPLOAD == 0x010002 (acuan)", DaSessionLogic.Cmd.UPLOAD.code == 0x010002L)
    check("A: READ_DATA == 0x010005 (acuan)", DaSessionLogic.Cmd.READ_DATA.code == 0x010005L)
    check("A: BOOT_TO == 0x010008 (acuan)", DaSessionLogic.Cmd.BOOT_TO.code == 0x010008L)
    check("A: DEVICE_CTRL == 0x010009 (acuan)", DaSessionLogic.Cmd.DEVICE_CTRL.code == 0x010009L)
    check("A: GET_PACKET_LENGTH == 0x040007 (acuan)", DaSessionLogic.Cmd.GET_PACKET_LENGTH.code == 0x040007L)
    check("A: GET_PARTITION_TBL_CATA == 0x040009 (acuan)", DaSessionLogic.Cmd.GET_PARTITION_TBL_CATA.code == 0x040009L)
    check("A: SLA_ENABLED_STATUS == 0x040016 (acuan)", DaSessionLogic.Cmd.SLA_ENABLED_STATUS.code == 0x040016L)
    check("A: SET_REMOTE_SEC_POLICY == 0x02000B (acuan)", DaSessionLogic.Cmd.SET_REMOTE_SEC_POLICY.code == 0x02000BL)
    check("A: SETUP_ENVIRONMENT == 0x010100 (acuan)", DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code == 0x010100L)
    check("A: SETUP_HW_INIT_PARAMS == 0x010101 (acuan)", DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code == 0x010101L)
    check("A: SYNC_SIGNAL == 0x434E5953 (acuan)", L.SYNC_SIGNAL == 0x434E5953L)
    check("A: SLA lolos allowlist (GET read-only)", L.validateCommand(DaSessionLogic.Cmd.SLA_ENABLED_STATUS.code))
    check("A: SET_REMOTE_SEC_POLICY lolos allowlist (mesin sesi)", L.validateCommand(DaSessionLogic.Cmd.SET_REMOTE_SEC_POLICY.code))
    check("A: GET_DEV_FW_INFO tetap tertolak (jalur dummy tidak memanggilnya)", !L.validateCommand(0x040013L))
    check("A: DOWNLOAD tetap tertolak", !L.validateCommand(0x010001L))
    check("A: WRITE_DATA tetap tertolak", !L.validateCommand(0x010004L))
    check("A: FORMAT tetap tertolak", !L.validateCommand(0x010003L))
    check("A: FORMAT_PARTITION tetap tertolak", !L.validateCommand(0x010006L))

    // ---- B: anak tangga sesudah BOOT_TO ----
    check(
        "B: DA2_POST_BOOT_STEPS persis (tanpa probe, dengan SLA_AUTH)",
        L.DA2_POST_BOOT_STEPS == listOf(
            "BOOT_TO", "SLA_STATUS", "SLA_AUTH", "PACKET_LENGTH",
            "PARTITION_TBL_CATA", "UPLOAD_PGPT", "READ_DATA_FALLBACK",
        ),
        L.DA2_POST_BOOT_STEPS.toString(),
    )

    // ---- C: vonis otentikasi dummy ----
    check("C: sendData ok -> ACCEPTED",
        L.slaAuthOutcome(true, 0L) == DaSessionLogic.SlaAuthOutcome.ACCEPTED)
    check("C: sendData ok + status SYNC -> ACCEPTED",
        L.slaAuthOutcome(true, L.SYNC_SIGNAL) == DaSessionLogic.SlaAuthOutcome.ACCEPTED)
    check("C: gugur + status tidak terbaca (-1) -> TRANSPORT_FAILED",
        L.slaAuthOutcome(false, -1L) == DaSessionLogic.SlaAuthOutcome.TRANSPORT_FAILED)
    check("C: gugur + status perangkat bukan-0 -> REJECTED",
        L.slaAuthOutcome(false, 0xC002004AL) == DaSessionLogic.SlaAuthOutcome.REJECTED)

    // ---- D: ukuran dummy + env params fase DA1 utuh ----
    check("D: SLA_DUMMY_SIGNATURE_SIZE == 256", L.SLA_DUMMY_SIGNATURE_SIZE == 256)
    check("D: buildEnvParams 20 byte (byte fase DA1)", L.buildEnvParams().size == 20)

    // ---- E: ikatan source DaSessionClient ----
    val boot = region(clientSrc, "fun bootToDa2", "fun readPartitionTblCata")
    check("E: bootToDa2 mencatat nilai status ekor", boot.contains("status ekor BOOT_TO = "))
    check("E: probe hilang dari client (syncDa2Session)", !clientSrc.contains("syncDa2Session"))
    check("E: probe hilang dari client (drainPackets)", !clientSrc.contains("drainPackets"))
    check("E: probe hilang dari logic (Da2SyncOutcome)", !logicSrc.contains("Da2SyncOutcome"))
    check("E: probe hilang dari logic (da2SyncVerdict)", !logicSrc.contains("da2SyncVerdict"))
    check("E: probe hilang dari logic (DA2_DRAIN)", !logicSrc.contains("DA2_DRAIN"))
    val auth = region(clientSrc, "fun attemptDa2SlaDummyAuth", "fun refreshPacketLength")
    check("E: attemptDa2SlaDummyAuth bertipe SlaAuthOutcome",
        clientSrc.contains("fun attemptDa2SlaDummyAuth(): DaSessionLogic.SlaAuthOutcome"))
    check("E: otentikasi lewat devctrlSet SET_REMOTE_SEC_POLICY",
        auth.contains("devctrlSet(") && auth.contains("DaSessionLogic.Cmd.SET_REMOTE_SEC_POLICY"))
    check("E: payload dummy = ByteArray(SLA_DUMMY_SIGNATURE_SIZE)",
        auth.contains("ByteArray(DaSessionLogic.SLA_DUMMY_SIGNATURE_SIZE)"))
    check("E: vonis lewat slaAuthOutcome(lastSendStatus)",
        auth.contains("DaSessionLogic.slaAuthOutcome(ok, lastSendStatus)"))
    check("E: otentikasi bebas perintah tulis flash",
        !auth.contains("writeData") && !auth.contains("formatFlash") && !auth.contains("WriteCmd") && !auth.contains("DOWNLOAD"))
    check("E: GET_DEV_FW_INFO tidak muncul di client", !clientSrc.contains("GET_DEV_FW_INFO"))
    check("E: readSlaEnabledStatus memakai SLA_ENABLED_STATUS",
        region(clientSrc, "fun readSlaEnabledStatus", "fun attemptDa2SlaDummyAuth").contains("DaSessionLogic.Cmd.SLA_ENABLED_STATUS"))
    check("E: refreshPacketLength memakai GET_PACKET_LENGTH",
        region(clientSrc, "fun refreshPacketLength", "// ---------- v1.3.0: operasi TULIS DA").contains("DaSessionLogic.Cmd.GET_PACKET_LENGTH"))
    val iBoot = clientSrc.indexOf("fun bootToDa2")
    val iSla = clientSrc.indexOf("fun readSlaEnabledStatus")
    val iAuth = clientSrc.indexOf("fun attemptDa2SlaDummyAuth")
    val iPkt = clientSrc.indexOf("fun refreshPacketLength")
    check("E: urutan definisi bootToDa2 < sla < auth < packetLength",
        iBoot >= 0 && iBoot < iSla && iSla < iAuth && iAuth < iPkt)

    // ---- F: ikatan source handler 3b ----
    val hBoot = mainSrc.indexOf("session.bootToDa2(")
    val hSla = mainSrc.indexOf("session.readSlaEnabledStatus()")
    val hAuth = mainSrc.indexOf("session.attemptDa2SlaDummyAuth()")
    val hPkt = mainSrc.indexOf("session.refreshPacketLength()")
    val hCata = mainSrc.indexOf("session.readPartitionTblCata()")
    check("F: handler 3b urut bootToDa2 -> sla -> auth -> packetLength -> cata",
        hBoot >= 0 && hBoot < hSla && hSla < hAuth && hAuth < hPkt && hPkt < hCata)
    check("F: otentikasi digerbang nilai SLA bukan-nol",
        mainSrc.contains("if (slaValue != null && slaValue != 0L)"))
    check("F: tidak ada panggilan probe di MainActivity", !mainSrc.contains("syncDa2Session"))

    // ---- G: warna baris log baru ----
    val sev = LogSeverityLogic
    check("G: status ekor BOOT_TO NETRAL",
        sev.classify("Sesi DA: status ekor BOOT_TO = 0x434E5953 (SYNC_SIGNAL).") == LogSeverityLogic.Level.NEUTRAL)
    check("G: baris pembuka otentikasi WARN (mengirim)",
        sev.classify("Sesi DA2: mengirim otentikasi SLA dummy acuan — SET_REMOTE_SEC_POLICY dengan tanda tangan nol 256 byte (tidak ada kunci SLA untuk DA ini di acuan publik).") == LogSeverityLogic.Level.WARN)
    check("G: otentikasi LOLOS = OK",
        sev.classify("Sesi DA2: otentikasi dummy LOLOS — perangkat menerima SET_REMOTE_SEC_POLICY, status 0x00000000.") == LogSeverityLogic.Level.OK)
    check("G: otentikasi dijawab status = NETRAL",
        sev.classify("Sesi DA2: otentikasi dummy dijawab status 0xC002004A (SLA_CHECK_FAILED) — lanjut ke bacaan partisi; vonisnya di status bacaan.") == LogSeverityLogic.Level.NEUTRAL)
    check("G: otentikasi transport = NETRAL",
        sev.classify("Sesi DA2: otentikasi dummy tidak terbaca statusnya (transport) — lanjut ke bacaan partisi.") == LogSeverityLogic.Level.NEUTRAL)
    check("G: SLA tidak terbaca NETRAL",
        sev.classify("Sesi DA2: status SLA tidak terbaca (devctrl gagal/ditolak) — lanjut tanpa vonis SLA.") == LogSeverityLogic.Level.NEUTRAL)
    check("G: nilai SLA NETRAL",
        sev.classify("Sesi DA2: SLA_ENABLED_STATUS = 1 (0 = SLA nonaktif di DA2).") == LogSeverityLogic.Level.NEUTRAL)
    check("G: packet length gugur NETRAL",
        sev.classify("Sesi DA2: GET_PACKET_LENGTH DA2 tidak terbaca — packet length sesi DA1 dipertahankan (tulis=32768 baca=32768).") == LogSeverityLogic.Level.NEUTRAL)

    // ---- J: versi ----
    check("J: versionCode 120", gradle.contains("versionCode = 120"))
    check("J: versionName 1.3.10", gradle.contains("versionName = \"1.3.10\""))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
