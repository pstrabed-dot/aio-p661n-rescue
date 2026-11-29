import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.DaInspectorLogic
import java.io.File

var failures = 0
var total = 0
fun check(name: String, cond: Boolean, detail: String = "") {
    total++
    println((if (cond) "PASS" else "FAIL") + "  " + name + if (detail.isNotEmpty()) "  [$detail]" else "")
    if (!cond) failures++
}

fun bytes(vararg v: Int): ByteArray = ByteArray(v.size) { v[it].toByte() }

fun main(args: Array<String>) {
    val fixtureDir = args.getOrElse(0) { "/home/hatch/workspace/goals/aio-p661n-brick-rescue-app/references/da-auth-zip" }
    val userDir = args.getOrElse(1) { "/home/hatch/workspace/user/files" }

    // ================= Bagian A: BromReadOnlyLogic =================

    // Deteksi tahap USB dari VID/PID
    check("stage BROM 0x0003", BromReadOnlyLogic.detectStage(0x0E8D, 0x0003) == BromReadOnlyLogic.MtkStage.BROM)
    check("stage PRELOADER 0x2000", BromReadOnlyLogic.detectStage(0x0E8D, 0x2000) == BromReadOnlyLogic.MtkStage.PRELOADER)
    check("stage DA_MODE 0x2001", BromReadOnlyLogic.detectStage(0x0E8D, 0x2001) == BromReadOnlyLogic.MtkStage.DA_MODE)
    check("stage MTK_OTHER fastboot 0x201C", BromReadOnlyLogic.detectStage(0x0E8D, 0x201C) == BromReadOnlyLogic.MtkStage.MTK_OTHER)
    check("stage NOT_MTK google", BromReadOnlyLogic.detectStage(0x18D1, 0xD00D) == BromReadOnlyLogic.MtkStage.NOT_MTK)

    // GET_HW_CODE: 09 89 + status 0000 (BE)
    val hw = BromReadOnlyLogic.parseHwCodeResponse(bytes(0x09, 0x89, 0x00, 0x00))
    check("hwcode 0x0989 status OK", hw != null && hw.hwCode == 0x0989 && hw.ok, hw.toString())
    check("hwcode 0x0989 = MT6833", hw != null && BromReadOnlyLogic.describeHwCode(hw.hwCode).contains("MT6833"))
    val hwErr = BromReadOnlyLogic.parseHwCodeResponse(bytes(0x09, 0x89, 0x1D, 0x0D))
    check("hwcode status 0x1D0D terbaca BE", hwErr != null && hwErr.status == 0x1D0D && !hwErr.ok)
    check("hwcode respons pendek -> null", BromReadOnlyLogic.parseHwCodeResponse(bytes(0x09, 0x89)) == null)

    // GET_TARGET_CONFIG: u32 BE + u16 BE status
    val cfgAll = BromReadOnlyLogic.parseTargetConfigResponse(bytes(0x00, 0x00, 0x00, 0x07, 0x00, 0x00))
    check("config 0x07: SBC+SLA+DAA", cfgAll != null && cfgAll.config.sbc && cfgAll.config.sla && cfgAll.config.daa && cfgAll.ok)
    val cfgNone = BromReadOnlyLogic.parseTargetConfigResponse(bytes(0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
    check("config 0x00: semua nonaktif", cfgNone != null && !cfgNone.config.sbc && !cfgNone.config.sla && !cfgNone.config.daa)
    val cfgSla = BromReadOnlyLogic.parseTargetConfigResponse(bytes(0x00, 0x00, 0x00, 0x02, 0x00, 0x00))
    check("config 0x02: hanya SLA", cfgSla != null && !cfgSla.config.sbc && cfgSla.config.sla && !cfgSla.config.daa)
    val cfgDaa = BromReadOnlyLogic.parseTargetConfigResponse(bytes(0x00, 0x00, 0x00, 0x04, 0x00, 0x00))
    check("config 0x04: hanya DAA", cfgDaa != null && cfgDaa.config.daa && !cfgDaa.config.sla)
    val cfgExtra = BromReadOnlyLogic.parseTargetConfigResponse(bytes(0x00, 0x00, 0x01, 0x00, 0x00, 0x00))
    check("config bit8 tercatat sbg bit ekstra", cfgExtra != null && cfgExtra.config.extraBitsSet == listOf(8))
    check("config respons pendek -> null", BromReadOnlyLogic.parseTargetConfigResponse(bytes(0x00, 0x00)) == null)

    // GET_SOC_ID / GET_ME_ID: u32 BE panjang + data + u16 LE status
    val socBytes = ByteArray(4 + 32 + 2)
    socBytes[3] = 32
    for (i in 0 until 32) socBytes[4 + i] = (0xA0 + i).toByte()
    val soc = BromReadOnlyLogic.parseIdResponse(socBytes)
    check("socid 32 byte status LE 0 OK", soc != null && soc.ok && soc.value?.size == 32 && soc.valueHex.startsWith("A0 A1"))
    val meBytes = ByteArray(4 + 16 + 2)
    meBytes[3] = 16
    for (i in 0 until 16) meBytes[4 + i] = i.toByte()
    meBytes[4 + 16] = 0x24; meBytes[4 + 17] = 0x70 // status LE 0x7024
    val me = BromReadOnlyLogic.parseIdResponse(meBytes)
    check("meid status LE 0x7024 terbaca", me != null && me.status == 0x7024 && !me.ok)
    val badLen = BromReadOnlyLogic.parseIdResponse(bytes(0x00, 0x00, 0x03, 0xE8)) // 1000 > 64
    check("panjang 1000 ditolak (value null)", badLen != null && badLen.value == null && badLen.declaredLength == 1000)
    check("id respons terlalu pendek -> null", BromReadOnlyLogic.parseIdResponse(bytes(0x00, 0x00)) == null)

    // Tabel status statis
    check("status 0x0000 = OK", BromReadOnlyLogic.statusName(0x0000) == "OK")
    check("status 0x1D0D menyebut SLA", BromReadOnlyLogic.statusName(0x1D0D)?.contains("SLA") == true)
    check("status 0x7024 = DAA_SIG_VERIFY_FAILED", BromReadOnlyLogic.statusName(0x7024)?.contains("DAA_SIG_VERIFY_FAILED") == true)
    check("status tak dikenal -> null", BromReadOnlyLogic.statusName(0x1234) == null)
    check("status tahap DA 0xC0070004", BromReadOnlyLogic.daStageStatusName(0xC0070004L)?.contains("DA_HASH_MISMATCH") == true)

    // Susunan laporan
    val reportTertutup = BromReadOnlyLogic.buildReport(
        BromReadOnlyLogic.MtkStage.BROM, hw, cfgAll, soc, null,
    )
    check(
        "laporan SLA+DAA aktif",
        reportTertutup.any { it.startsWith("SLA: AKTIF") } &&
            reportTertutup.any { it.startsWith("DAA: AKTIF") } &&
            reportTertutup.any { it.startsWith("Vonis terbaca:") && it.contains("tertutup") },
        reportTertutup.joinToString(" | "),
    )
    check(
        "laporan memuat catatan berhenti (tanpa SEND_DA)",
        reportTertutup.last().contains("Tidak ada SEND_AUTH, tidak ada SEND_DA"),
    )
    check(
        "laporan memuat SOC ID hex",
        reportTertutup.any { it.startsWith("SOC ID: A0 A1") },
    )
    val reportTerbuka = BromReadOnlyLogic.buildReport(
        BromReadOnlyLogic.MtkStage.BROM, hw, cfgNone, null, null,
    )
    check(
        "laporan semua nonaktif",
        reportTerbuka.any { it.startsWith("SLA: nonaktif") } &&
            reportTerbuka.any { it.contains("semua nonaktif") },
    )
    val reportGagal = BromReadOnlyLogic.buildReport(
        BromReadOnlyLogic.MtkStage.BROM, null, null, null, null,
    )
    check(
        "laporan gagal baca: vonis tidak diberikan",
        reportGagal.any { it.contains("vonis keamanan tidak bisa diberikan") } &&
            reportGagal.none { it.startsWith("Vonis terbaca:") },
    )

    // ================= Bagian B: DaInspectorLogic (berkas sungguhan) =================

    fun inspectFile(f: File): DaInspectorLogic.Inspection {
        val data = f.readBytes()
        return DaInspectorLogic.inspect(f.name, data.size.toLong(), data, true)
    }

    // Kontainer AllInOne dari zip
    val aio = inspectFile(File(fixtureDir, "MT6833_DA_File/MTK_AllInOne_DA.bin"))
    check("AllInOne zip: kind DA_CONTAINER", aio.kind == DaInspectorLogic.FileKind.DA_CONTAINER, aio.kindLabel)
    check("AllInOne zip: versi 4", aio.containerVersion == 4, "${aio.containerVersion}")
    check(
        "AllInOne zip: nama kontainer AllInOne v3.3001",
        aio.containerName?.contains("MTK_AllInOne_DA_v3.3001") == true, "${aio.containerName}",
    )
    check(
        "AllInOne zip: entri hw 0x6833 + 0x6853",
        aio.entries.map { it.hwCode } == listOf(0x6833, 0x6853),
        aio.entries.map { "0x%04X".format(it.hwCode) }.toString(),
    )
    val e6833 = aio.entries.firstOrNull { it.hwCode == 0x6833 }
    check(
        "AllInOne zip: entri 0x6833 punya 3 region; region DA1 @0x200000 panjang 330088 sig 256",
        e6833 != null && e6833.regions.size == 3 &&
            e6833.regions[1].addr == 0x200000L && e6833.regions[1].length == 330088L && e6833.regions[1].sigLen == 256L,
        e6833?.regions.toString(),
    )
    check(
        "AllInOne zip: vonis GENERIK",
        aio.verdictKind == DaInspectorLogic.VerdictKind.GENERIC_INDICATED, aio.verdict,
    )
    check(
        "AllInOne zip: tanggal 2021/02/04 + Nov 3 2020 terbaca",
        aio.buildDates.any { it == "2021/02/04" } && aio.buildDates.any { it.contains("Nov") && it.contains("2020") },
        aio.buildDates.toString(),
    )

    // Kontainer AllInOne unggahan user (harus identik vonisnya)
    val aioUser = inspectFile(File(userDir, "MTK_AllInOne_DA_1_33jr.bin"))
    check(
        "AllInOne user: DA_CONTAINER, entri sama, vonis GENERIK",
        aioUser.kind == DaInspectorLogic.FileKind.DA_CONTAINER &&
            aioUser.entries.map { it.hwCode } == listOf(0x6833, 0x6853) &&
            aioUser.verdictKind == DaInspectorLogic.VerdictKind.GENERIC_INDICATED,
        aioUser.kindLabel,
    )

    // Auth sv5 dari zip + unggahan user
    for ((label, f) in listOf(
        "auth zip" to File(fixtureDir, "MT6833_DA_File/auth_sv5.auth"),
        "auth user" to File(userDir, "auth_sv5_0_m4wa.auth"),
    )) {
        val a = inspectFile(f)
        check("$label: kind AUTH_SV5", a.kind == DaInspectorLogic.FileKind.AUTH_SV5, a.kindLabel)
        check(
            "$label: blok GFH FILE_INFO(0) + TOOL_AUTH(5)",
            a.gfhBlocks.any { it.type == 0 } && a.gfhBlocks.any { it.type == 5 },
            a.gfhBlocks.toString(),
        )
        check("$label: ukuran dinyatakan FILE_INFO = 2256", a.gfhDeclaredFileSize == 2256L, "${a.gfhDeclaredFileSize}")
        check("$label: vonis INFO (kunci publik)", a.verdictKind == DaInspectorLogic.VerdictKind.INFO && a.verdict.contains("kunci PUBLIK"))
    }

    // Citra DA mentah: MT6833_DA1.bin (Nov 3 2020, tanpa penanda asal)
    val da1 = inspectFile(File(fixtureDir, "MT6833_DA1.bin"))
    check("DA1 mentah: kind DA_RAW_IMAGE", da1.kind == DaInspectorLogic.FileKind.DA_RAW_IMAGE, da1.kindLabel)
    check("DA1 mentah: tanggal Nov 3 2020", da1.buildDates.any { it.contains("Nov") && it.contains("2020") }, da1.buildDates.toString())
    check("DA1 mentah: MT6833 disebut", da1.mentionedChips.contains("MT6833"))
    check(
        "DA1 mentah: vonis NO_EVIDENCE (tidak mengarang)",
        da1.verdictKind == DaInspectorLogic.VerdictKind.NO_EVIDENCE, da1.verdict,
    )

    // Citra DA mentah dari build Oppo: MT6833_DA1 (2).bin memuat [oplus]
    val daOplus = inspectFile(File(fixtureDir, "MT6833_DA1 (2).bin"))
    check("DA1 (2): DA_RAW_IMAGE", daOplus.kind == DaInspectorLogic.FileKind.DA_RAW_IMAGE, daOplus.kindLabel)
    check(
        "DA1 (2): penanda [oplus] terbaca",
        daOplus.originMarkers.any { it.contains("[oplus]") }, daOplus.originMarkers.toString(),
    )
    check(
        "DA1 (2): vonis GENERIK (bukan P661N, asal Oppo)",
        daOplus.verdictKind == DaInspectorLogic.VerdictKind.GENERIC_INDICATED && daOplus.verdict.contains("Oppo"),
        daOplus.verdict,
    )

    // MT6833_15_2025_DA1.bin: build Oppo juga ([OPPO]), tanggal May 9 2021
    val da1525 = inspectFile(File(fixtureDir, "MT6833_15_2025_DA1.bin"))
    check(
        "DA1 15_2025: tanggal May 9 2021 + penanda OPPO + vonis GENERIK",
        da1525.buildDates.any { it.contains("May") && it.contains("2021") } &&
            da1525.originMarkers.isNotEmpty() &&
            da1525.verdictKind == DaInspectorLogic.VerdictKind.GENERIC_INDICATED,
        "${da1525.buildDates} ${da1525.originMarkers}",
    )

    // MT6833_2025_DA1.bin: Dec 19 2023 + string "DA SLA Customer Disabled."
    val da2025 = inspectFile(File(fixtureDir, "MT6833_2025_DA1.bin"))
    check(
        "DA1 2025: tanggal Dec 19 2023",
        da2025.buildDates.any { it.contains("Dec 19 2023") }, da2025.buildDates.toString(),
    )
    check(
        "DA1 2025: string 'DA SLA Customer Disabled.' tercatat",
        da2025.notableStrings.any { it.contains("DA SLA Customer Disabled") }, da2025.notableStrings.toString(),
    )

    // Berkas acak sintetis: tidak dikenali, tanpa vonis
    val junk = DaInspectorLogic.inspect("acak.bin", 4096, ByteArray(4096) { (it * 37 % 251).toByte() }, true)
    check("berkas acak: UNKNOWN + NO_EVIDENCE", junk.kind == DaInspectorLogic.FileKind.UNKNOWN && junk.verdictKind == DaInspectorLogic.VerdictKind.NO_EVIDENCE)

    // Sampel tidak lengkap dinyatakan di bukti
    val partial = DaInspectorLogic.inspect("besar.bin", 99_000_000, ByteArray(1024), false)
    check(
        "sampel sebagian: keterbatasan dinyatakan",
        partial.evidence.any { it.contains("hanya sebagian yang dipindai") },
    )

    println()
    println("$total uji, $failures gagal")
    if (failures == 0) println("SEMUA UJI LULUS") else println("ADA UJI GAGAL")
    if (failures > 0) kotlin.system.exitProcess(1)
}
