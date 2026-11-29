// Harness v1.3.10 — Probe diskriminator tahap DA1 (eksperimen
// read-only yang dipilih user; diskriminator bernama dari
// BEDAH PASCA-v1.3.9: string log cmd_upload/cmd_read_data ada
// di biner DA1, kedua acuan menerbitkan operasi flash hanya
// sesudah BOOT_TO, UPLOAD tahap DA1 belum pernah dicoba di
// perangkat).
//
// Menguji:
//  A. DA1_PROBE_STEPS persis (CATA -> UPLOAD_PGPT ->
//     READ_DATA_FALLBACK); kode set baca == acuan & lolos
//     allowlist (GET_PARTITION_TBL_CATA 0x040009, UPLOAD
//     0x010002, READ_DATA 0x010005); kode tulis tetap tertolak.
//  B. Tabel vonis murni da1ProbeVerdict (9 kombinasi):
//     kategori bukan-GPT didahulukan, bacaan berhasil
//     mengalahkan sampel penolakan, REJECTED hanya dari
//     sampel UNSUPPORTED_COMMAND, sisanya TRANSPORT_FAILED.
//  C. Konstanta: UNSUPPORTED_COMMAND == 0xC0010003,
//     PARTITION_TBL_CATA_GPT == 0x64.
//  D. Ikatan source DaSessionClient: lastSendStatus kini
//     terbaca luar (var + private set) untuk penyampelan
//     handler; mesin 3b utuh (bootToDa2,
//     attemptDa2SlaDummyAuth tetap ada); client TIDAK memuat
//     fungsi probe baru (probe dirangkai handler dari fungsi
//     produksi yang sama dengan 3b).
//  E. Ikatan source handler probe di MainActivity: urutan
//     readPartitionTblCata -> uploadPartition("PGPT") ->
//     readData(0, ...); tepat 3 penyampelan lastSendStatus;
//     vonis lewat da1ProbeVerdict; penjaga basi dipanggil;
//     gerbang memuat sessionSynced && !da2Stage; TIDAK ada
//     bootToDa2 / attemptDa2SlaDummyAuth / writeData /
//     formatFlash di wilayah probe; hasil READ mengisi
//     pgptEntries; tombol probe SESUDAH tombol 3b di source;
//     label tombol + baris subjudul persis.
//  F. Urutan handler 3b tidak berubah (pin v139 diteruskan:
//     bootToDa2 -> readSlaEnabledStatus ->
//     attemptDa2SlaDummyAuth -> refreshPacketLength ->
//     readPartitionTblCata, kemunculan pertama).
//  G. Klasifikasi warna baris-baris log probe
//     (LogSeverityLogic): pembuka WARN, LOLOS = OK, vonis
//     parse/kategori/ditolak/transport NETRAL.
//  J. Versi 1.3.10 / versionCode 120.
//
// Argumen: [0]=DaSessionClient.kt [1]=MainActivity.kt
//          [2]=build.gradle.kts
import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.DaSessionLogic.Da1ProbeVerdict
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

    // ---- A: langkah & kode set baca ----
    check(
        "A: DA1_PROBE_STEPS persis",
        L.DA1_PROBE_STEPS == listOf("PARTITION_TBL_CATA", "UPLOAD_PGPT", "READ_DATA_FALLBACK"),
        L.DA1_PROBE_STEPS.toString(),
    )
    check("A: GET_PARTITION_TBL_CATA == 0x040009 (acuan)", DaSessionLogic.Cmd.GET_PARTITION_TBL_CATA.code == 0x040009L)
    check("A: UPLOAD == 0x010002 (acuan)", DaSessionLogic.Cmd.UPLOAD.code == 0x010002L)
    check("A: READ_DATA == 0x010005 (acuan)", DaSessionLogic.Cmd.READ_DATA.code == 0x010005L)
    check("A: CATA lolos allowlist", L.validateCommand(DaSessionLogic.Cmd.GET_PARTITION_TBL_CATA.code))
    check("A: UPLOAD lolos allowlist", L.validateCommand(DaSessionLogic.Cmd.UPLOAD.code))
    check("A: READ_DATA lolos allowlist", L.validateCommand(DaSessionLogic.Cmd.READ_DATA.code))
    check("A: DOWNLOAD tetap tertolak", !L.validateCommand(0x010001L))
    check("A: WRITE_DATA tetap tertolak", !L.validateCommand(0x010004L))
    check("A: FORMAT tetap tertolak", !L.validateCommand(0x010003L))
    check("A: FORMAT_PARTITION tetap tertolak", !L.validateCommand(0x010006L))

    // ---- B: tabel vonis probe ----
    check("B: cata GPT + blok terbaca -> READ", L.da1ProbeVerdict(0x64L, true, false) == Da1ProbeVerdict.READ)
    check("B: cata null + blok terbaca -> READ", L.da1ProbeVerdict(null, true, false) == Da1ProbeVerdict.READ)
    check("B: blok terbaca mengalahkan sampel penolakan -> READ", L.da1ProbeVerdict(null, true, true) == Da1ProbeVerdict.READ)
    check("B: cata PMT -> CATEGORY_NOT_GPT", L.da1ProbeVerdict(0x65L, false, false) == Da1ProbeVerdict.CATEGORY_NOT_GPT)
    check("B: cata PMT didahulukan atas bacaan & penolakan", L.da1ProbeVerdict(0x65L, true, true) == Da1ProbeVerdict.CATEGORY_NOT_GPT)
    check("B: tanpa blok + sampel UNSUPPORTED -> REJECTED", L.da1ProbeVerdict(null, false, true) == Da1ProbeVerdict.REJECTED)
    check("B: cata GPT + tanpa blok + sampel UNSUPPORTED -> REJECTED", L.da1ProbeVerdict(0x64L, false, true) == Da1ProbeVerdict.REJECTED)
    check("B: tanpa blok + tanpa sampel -> TRANSPORT_FAILED", L.da1ProbeVerdict(null, false, false) == Da1ProbeVerdict.TRANSPORT_FAILED)
    check("B: cata GPT + tanpa blok + tanpa sampel -> TRANSPORT_FAILED", L.da1ProbeVerdict(0x64L, false, false) == Da1ProbeVerdict.TRANSPORT_FAILED)

    // ---- C: konstanta ----
    check("C: UNSUPPORTED_COMMAND == 0xC0010003", L.UNSUPPORTED_COMMAND == 0xC0010003L)
    check("C: PARTITION_TBL_CATA_GPT == 0x64", L.PARTITION_TBL_CATA_GPT == 0x64L)

    // ---- D: ikatan source DaSessionClient ----
    check("D: lastSendStatus terbaca luar (var, bukan private var)",
        clientSrc.contains("var lastSendStatus: Long = -1") && !clientSrc.contains("private var lastSendStatus"))
    check("D: lastSendStatus setter privat", clientSrc.contains("var lastSendStatus: Long = -1\n        private set"))
    check("D: mesin 3b utuh (bootToDa2 ada)", clientSrc.contains("fun bootToDa2"))
    check("D: mesin 3b utuh (attemptDa2SlaDummyAuth ada)", clientSrc.contains("fun attemptDa2SlaDummyAuth"))
    check("D: client tanpa fungsi probe baru", !Regex("fun\\s+\\w*[Pp]robe").containsMatchIn(clientSrc))

    // ---- E: ikatan source handler probe ----
    val probe = region(mainSrc, "v1.3.10: probe diskriminator tahap DA1", "if (pgptEntries.isNotEmpty())")
    check("E: wilayah probe ditemukan", probe.isNotEmpty())
    val pCata = probe.indexOf("session.readPartitionTblCata()")
    val pUp = probe.indexOf("session.uploadPartition(\"PGPT\")")
    val pRd = probe.indexOf("session.readData(0,")
    check("E: urutan probe cata -> upload PGPT -> readData", pCata >= 0 && pCata < pUp && pUp < pRd)
    check("E: tepat 3 penyampelan lastSendStatus di probe",
        probe.split("session.lastSendStatus == DaSessionLogic.UNSUPPORTED_COMMAND").size - 1 == 3)
    check("E: vonis lewat da1ProbeVerdict", probe.contains("DaSessionLogic.da1ProbeVerdict(cata, block != null, unsupportedSeen)"))
    check("E: penjaga basi dipanggil", probe.contains("invalidateStaleDaSession(\"sebelum Probe DA1\")"))
    check("E: gerbang sesi tersinkron + belum DA2", probe.contains("daSession!!.sessionSynced && !daSession!!.da2Stage"))
    check("E: probe bebas BOOT_TO & auth SLA", !probe.contains("bootToDa2") && !probe.contains("attemptDa2SlaDummyAuth"))
    check("E: probe bebas perintah tulis", !probe.contains("writeData") && !probe.contains("formatFlash") && !probe.contains("WriteCmd"))
    check("E: hasil READ mengisi pgptEntries", probe.contains("pgptEntries = gpt.partitions"))
    check("E: tombol probe sesudah tombol 3b di source",
        mainSrc.indexOf("Partition Table via DA1") > mainSrc.indexOf("Upload DA2 + Partition Table"))
    check("E: subjudul probe persis",
        mainSrc.contains("Baca tabel partisi di tahap DA1: GET_PARTITION_TBL_CATA, UPLOAD PGPT, READ_DATA. Tanpa BOOT_TO DA2, read-only."))

    // ---- F: urutan handler 3b tidak berubah ----
    val hBoot = mainSrc.indexOf("session.bootToDa2(")
    val hSla = mainSrc.indexOf("session.readSlaEnabledStatus()")
    val hAuth = mainSrc.indexOf("session.attemptDa2SlaDummyAuth()")
    val hPkt = mainSrc.indexOf("session.refreshPacketLength()")
    val hCata = mainSrc.indexOf("session.readPartitionTblCata()")
    check("F: handler 3b urut bootToDa2 -> sla -> auth -> packetLength -> cata (kemunculan pertama)",
        hBoot >= 0 && hBoot < hSla && hSla < hAuth && hAuth < hPkt && hPkt < hCata)

    // ---- G: warna baris log probe ----
    val sev = LogSeverityLogic
    check("G: baris pembuka probe WARN (mengirim)",
        sev.classify("Probe DA1: mengirim GET_PARTITION_TBL_CATA + UPLOAD \"PGPT\" + READ_DATA di tahap DA1 (sebelum BOOT_TO DA2).") == LogSeverityLogic.Level.WARN)
    check("G: vonis LOLOS = OK",
        sev.classify("Probe DA1: LOLOS — PGPT terbaca di tahap DA1: 24 partisi (sektor 4096); tahap DA1 melayani baca tabel partisi tanpa BOOT_TO DA2.") == LogSeverityLogic.Level.OK)
    check("G: vonis parse gagal NETRAL",
        sev.classify("Probe DA1: blok PGPT terbaca di tahap DA1 tapi parse GPT gagal (CRC/signature tidak cocok) — hasil tidak dipercaya.") == LogSeverityLogic.Level.NEUTRAL)
    check("G: vonis kategori bukan-GPT NETRAL",
        sev.classify("Probe DA1: DA1 menjawab kategori tabel partisi = 0x65 (bukan GPT 0x64 — PMT tidak diparse aplikasi ini).") == LogSeverityLogic.Level.NEUTRAL)
    check("G: vonis ditolak UNSUPPORTED NETRAL",
        sev.classify("Probe DA1: perintah baca tahap DA1 dijawab UNSUPPORTED_COMMAND (0xC0010003) — tahap DA1 tidak melayani CATA/UPLOAD/READ_DATA; hipotesis baca partisi via DA1 gugur.") == LogSeverityLogic.Level.NEUTRAL)
    check("G: vonis transport NETRAL",
        sev.classify("Probe DA1: transport macet/timeout — tidak ada status perangkat yang terbaca sebagai vonis; sesi mungkin mati. Putuskan sesi, matikan target total, lalu Send DA ulang untuk sesi baru.") == LogSeverityLogic.Level.NEUTRAL)

    // ---- J: versi ----
    check("J: versionCode 120", gradle.contains("versionCode = 120"))
    check("J: versionName 1.3.10", gradle.contains("versionName = \"1.3.10\""))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
