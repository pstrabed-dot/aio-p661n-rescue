import com.khajat.p661nrescue.usb.*
import java.io.File

var failures = 0
fun check(name: String, cond: Boolean, detail: String = "") {
    println((if (cond) "PASS" else "FAIL") + "  " + name + if (detail.isNotEmpty()) "  [$detail]" else "")
    if (!cond) failures++
}

fun e(relPath: String, size: Long = 1000L): FolderEntry {
    val name = relPath.substringAfterLast('/')
    return FolderEntry(relPath, name, size)
}

fun main() {
    // =====================================================================
    // Bagian 1 — extractDa1 terhadap berkas NYATA MT6833_2.bin (diablosat)
    // Angka acuan dari bedah statis independen (python struct):
    // kontainer v4, 1 entri HW 0x6833, 3 region:
    //   r0 offset 14188 len 624    addr 0x50000000 sig 0
    //   r1 offset 14812 len 334360 addr 0x00200000 sig 256   <- DA1
    //   r2 offset 349172 len 421980 addr 0x40000000 sig 256  <- DA2
    // =====================================================================
    val daFile = File("/home/hatch/workspace/rea-cases/da-diablosat/MT6833_2.bin")
    val daBytes = daFile.readBytes()
    check("MT6833_2.bin: ukuran 771152 byte", daBytes.size == 771152, "size=${daBytes.size}")
    val ext = DaInspectorLogic.extractDa1(daBytes)
    check("extractDa1: kontainer dikenali (hasil tidak null)", ext != null)
    if (ext != null) {
        check("extractDa1: entri HW = 0x6833", ext.entryHwCode == 0x6833, "hw=0x%04X".format(ext.entryHwCode))
        check("extractDa1: region offset = 14812", ext.region.offset == 14812L, "off=${ext.region.offset}")
        check("extractDa1: region panjang = 334360", ext.region.length == 334360L, "len=${ext.region.length}")
        check("extractDa1: region addr = 0x00200000 (SRAM/DA_LOAD_ADDR)", ext.region.addr == 0x00200000L, "addr=0x%X".format(ext.region.addr))
        check("extractDa1: region sig = 256", ext.region.sigLen == 256L, "sig=${ext.region.sigLen}")
        check("extractDa1: byte hasil = panjang region", ext.bytes.size == 334360, "bytes=${ext.bytes.size}")
        check(
            "extractDa1: byte hasil PERSIS irisan berkas pada offset region",
            ext.bytes.contentEquals(daBytes.copyOfRange(14812, 14812 + 334360)),
        )
        check(
            "extractDa1: region di dalam batas berkas (offset+panjang <= ukuran)",
            ext.region.offset + ext.region.length <= daBytes.size,
        )
        check(
            "extractDa1: BUKAN region DA2 (addr 0x40000000 tidak terpilih)",
            ext.region.addr != 0x40000000L && ext.bytes.size != 421980,
        )
    }
    // MT6833_1.bin (pasangan Dec 2023): struktur sama-sama wajar.
    val da1File = File("/home/hatch/workspace/rea-cases/da-diablosat/MT6833_1.bin")
    val ext1 = DaInspectorLogic.extractDa1(da1File.readBytes())
    check("extractDa1: MT6833_1.bin juga terekstrak", ext1 != null)
    if (ext1 != null) {
        check(
            "extractDa1: MT6833_1 DA1 di 0x200000 & di dalam batas",
            ext1.region.addr == 0x00200000L &&
                ext1.region.offset + ext1.region.length <= da1File.length(),
            "off=${ext1.region.offset} len=${ext1.region.length}",
        )
    }
    // Negatif: berkas auth (GFH) bukan kontainer -> null.
    val authBytes = File("/home/hatch/workspace/rea-cases/da-diablosat/tecno.auth").readBytes()
    check("extractDa1: tecno.auth -> null (bukan kontainer)", DaInspectorLogic.extractDa1(authBytes) == null)
    // Negatif: byte acak -> null.
    check("extractDa1: byte acak -> null", DaInspectorLogic.extractDa1(ByteArray(4096) { (it * 7 % 251).toByte() }) == null)
    // Negatif: kontainer terpotong (header utuh, region di luar batas) -> null.
    check(
        "extractDa1: kontainer terpotong 200 byte -> null",
        DaInspectorLogic.extractDa1(daBytes.copyOf(200)) == null,
    )
    // Negatif: alamat DA1 lain yang tidak ada region-nya -> null.
    check(
        "extractDa1: alamat 0x12340000 (tidak ada region) -> null",
        DaInspectorLogic.extractDa1(daBytes, 0x12340000L) == null,
    )

    // =====================================================================
    // Bagian 2 — Metode Grup dengan odm (perbaikan ②)
    // =====================================================================
    val inti = listOf(
        e("boot.img"), e("vendor_boot.img"), e("vbmeta.img"), e("vbmeta_system.img"),
        e("vbmeta_vendor.img"), e("lk.img"), e("dtbo.img"), e("userdata.img"),
        e("super.img", 4_000_000_000L), e("Global/super.img", 1_000_000_000L),
    )
    val withOdm = classifyFirmwareFolder(inti + listOf(e("odm.img"), e("odm_dlkm.img")))
    check("odm: paket dengan odm -> slotted 9 partisi", withOdm.slotted.size == 9, withOdm.slotted.keys.toString())
    check("odm: odmComplete = true", withOdm.odmComplete && withOdm.missingOdm.isEmpty())
    val planOdm = planFullFlash(withOdm)
    check("odm: missingSlotted kosong", planOdm.missingSlotted.isEmpty())
    check("odm: plan.missingOdm kosong", planOdm.missingOdm.isEmpty())
    check(
        "odm: langkah odm_a/odm_b/odm_dlkm_a/odm_dlkm_b ada",
        listOf("odm_a", "odm_b", "odm_dlkm_a", "odm_dlkm_b").all { t ->
            planOdm.steps.any { it.target == t && it.kind == FullFlashStepKind.IMAGE }
        },
        planOdm.steps.map { it.target }.toString(),
    )
    check("odm: total langkah = 23 (18 slotted + userdata + 2 super + 2 erase)", planOdm.steps.size == 23, "steps=${planOdm.steps.size}")

    val noOdm = classifyFirmwareFolder(inti)
    check("tanpa odm: slotted 7 inti", noOdm.slotted.size == 7)
    check("tanpa odm: missingOdm = [odm, odm_dlkm]", noOdm.missingOdm == listOf("odm", "odm_dlkm"))
    check("tanpa odm: odmComplete = false", !noOdm.odmComplete)
    val planNoOdm = planFullFlash(noOdm)
    check("tanpa odm: missingSlotted TETAP kosong (paket tidak ditolak)", planNoOdm.missingSlotted.isEmpty())
    check("tanpa odm: plan.missingOdm tercatat", planNoOdm.missingOdm == listOf("odm", "odm_dlkm"))
    check("tanpa odm: total langkah = 19 (sama seperti v0.22)", planNoOdm.steps.size == 19, "steps=${planNoOdm.steps.size}")
    check(
        "tanpa odm: tidak ada langkah odm sama sekali",
        planNoOdm.steps.none { it.target.startsWith("odm") },
    )

    val onlyOdm = classifyFirmwareFolder(inti + listOf(e("odm.img")))
    check("hanya odm: missingOdm = [odm_dlkm]", onlyOdm.missingOdm == listOf("odm_dlkm"))
    val planOnlyOdm = planFullFlash(onlyOdm)
    check(
        "hanya odm: langkah odm ada, odm_dlkm tidak",
        planOnlyOdm.steps.any { it.target == "odm_a" } && planOnlyOdm.steps.none { it.target.startsWith("odm_dlkm") },
    )
    check("hanya odm: missingSlotted tetap kosong", planOnlyOdm.missingSlotted.isEmpty())

    // =====================================================================
    // Bagian 3 — gerbang Lock BL aturan odm (perbaikan ②)
    // =====================================================================
    fun gate(done: Boolean, odmOk: Boolean, claim: Boolean) = LockGateState(
        connected = true, unlocked = "yes",
        fullFlashDoneThisSession = done, userClaimsFullFlash = claim,
        bootTestConfirmed = true, currentSlot = "a",
        groupFlashOdmComplete = odmOk,
    )
    check(
        "gerbang: sesi grup selesai + odm lengkap -> LULUS (tanpa blocker)",
        lockBlockers(gate(done = true, odmOk = true, claim = false)).isEmpty(),
    )
    check(
        "gerbang: sesi grup selesai + odm TIDAK lengkap + tanpa pernyataan -> ODM_UNVERIFIED, tidak lulus",
        lockBlockers(gate(done = true, odmOk = false, claim = false)) == listOf(LockBlocker.ODM_UNVERIFIED) &&
            !lockReady(gate(done = true, odmOk = false, claim = false)),
        lockBlockers(gate(done = true, odmOk = false, claim = false)).toString(),
    )
    check(
        "gerbang: odm tidak lengkap TETAPI user menyatakan (jalur pernyataan) -> lulus",
        lockReady(gate(done = true, odmOk = false, claim = true)),
    )
    check(
        "gerbang: tanpa sesi grup + tanpa pernyataan -> NO_FULL_FLASH (perilaku lama utuh)",
        lockBlockers(gate(done = false, odmOk = false, claim = false)) == listOf(LockBlocker.NO_FULL_FLASH),
    )
    check(
        "gerbang: tanpa sesi grup + pernyataan -> lulus (perilaku lama utuh)",
        lockReady(gate(done = false, odmOk = false, claim = true)),
    )
    check(
        "gerbang: konstruksi lama tanpa field odm (bawaan true) tidak berubah",
        lockReady(
            LockGateState(
                connected = true, unlocked = "yes", fullFlashDoneThisSession = true,
                userClaimsFullFlash = false, bootTestConfirmed = true, currentSlot = "a",
            )
        ),
    )

    // =====================================================================
    // Bagian 4 — parser getvar product (perbaikan ③)
    // =====================================================================
    check("product: 'P661N' -> MATCH", TargetCheckLogic.productVerdict("P661N") == TargetCheckLogic.Verdict.MATCH)
    check("product: 'p661n' huruf kecil -> MATCH", TargetCheckLogic.productVerdict("p661n") == TargetCheckLogic.Verdict.MATCH)
    check("product: 'itel P661N-GL' mengandung -> MATCH", TargetCheckLogic.productVerdict("itel P661N-GL") == TargetCheckLogic.Verdict.MATCH)
    check("product: ' P661N ' spasi -> MATCH", TargetCheckLogic.productVerdict(" P661N ") == TargetCheckLogic.Verdict.MATCH)
    check("product: 'MT6833' -> MISMATCH", TargetCheckLogic.productVerdict("MT6833") == TargetCheckLogic.Verdict.MISMATCH)
    check("product: 'k6833v1_64' -> MISMATCH", TargetCheckLogic.productVerdict("k6833v1_64") == TargetCheckLogic.Verdict.MISMATCH)
    check("product: '' -> UNKNOWN", TargetCheckLogic.productVerdict("") == TargetCheckLogic.Verdict.UNKNOWN)
    check("product: null -> UNKNOWN", TargetCheckLogic.productVerdict(null) == TargetCheckLogic.Verdict.UNKNOWN)
    check(
        "product: baris log MISMATCH menyebut BUKAN P661N",
        TargetCheckLogic.productLogLine("MT6833").contains("BUKAN P661N"),
    )
    check(
        "product: baris log UNKNOWN menyebut tidak terverifikasi",
        TargetCheckLogic.productLogLine(null).contains("tidak terverifikasi"),
    )

    // =====================================================================
    // Bagian 5 — FlashSession round-trip berkas (perbaikan ④)
    // =====================================================================
    val tmp = File.createTempFile("flash-session-test", ".jsonl")
    try {
        check("sesi: berkas tanpa START -> read null", FlashSession.read(tmp) == null)
        FlashSession.start(tmp, "Full Flash Scatter")
        var info = FlashSession.read(tmp)
        check("sesi: sesudah start -> ada, belum selesai", info != null && !info.finished && info.steps.isEmpty())
        check("sesi: nama wizard tercatat", info?.wizard == "Full Flash Scatter")
        FlashSession.step(tmp, "boot slot A", "boot_a", true)
        FlashSession.step(tmp, "super dalam", "super", false)
        info = FlashSession.read(tmp)
        check("sesi: 2 langkah tercatat urut", info?.steps?.size == 2 && info.steps[0].target == "boot_a" && info.steps[1].target == "super")
        check("sesi: status langkah tercatat (ok lalu gagal)", info?.steps?.get(0)?.ok == true && info?.steps?.get(1)?.ok == false)
        check("sesi: tanpa END -> finished=false (terputus)", info?.finished == false)
        FlashSession.end(tmp, false)
        info = FlashSession.read(tmp)
        check("sesi: sesudah END -> finished=true, finishedOk=false", info?.finished == true && info?.finishedOk == false)
        FlashSession.start(tmp, "Up FW")
        info = FlashSession.read(tmp)
        check("sesi: start baru menimpa sesi lama", info?.wizard == "Up FW" && info?.steps?.isEmpty() == true && info?.finished == false)
        FlashSession.clear(tmp)
        check("sesi: clear -> read null", FlashSession.read(tmp) == null)
        // Baris rusak di tengah tidak merontokkan seluruh catatan.
        tmp.writeText("START|1000|Wizard X\nGARBAGE\nSTEP|1001|langkah|satu|1\nEND|1002|1\n")
        info = FlashSession.read(tmp)
        check(
            "sesi: baris rusak dilewati, sesi tetap terbaca",
            info?.wizard == "Wizard X" && info?.steps?.size == 1 && info?.finished == true && info?.finishedOk == true,
        )
    } finally {
        tmp.delete()
    }

    println()
    if (failures == 0) println("SEMUA UJI LULUS") else println("$failures UJI GAGAL")
}
