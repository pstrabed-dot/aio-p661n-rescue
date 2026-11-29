import com.khajat.p661nrescue.usb.*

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
    // ---------- (a) klasifikasi folder paket stok lengkap (root + Global) ----------
    val full = listOf(
        e("boot.img"), e("vendor_boot.img"), e("vbmeta.img"), e("vbmeta_system.img"),
        e("vbmeta_vendor.img"), e("lk.img"), e("dtbo.img"), e("userdata.img"),
        e("super.img", 4_000_000_000L),
        e("preloader.img"), e("tee.img"), e("tkv.img"), e("tranfs.img"),
        e("vendor.img"), e("logo.img"), e("MT6833_Android_scatter.txt"),
        e("Global/super.img", 1_000_000_000L), e("Global/vbmeta.img"),
    )
    val scan = classifyFirmwareFolder(full)
    // v0.27: GROUP_SLOTTED_PARTITIONS kini 9 (7 inti + odm + odm_dlkm).
    // Paket sintetis ini TIDAK memuat odm.img/odm_dlkm.img, jadi yang
    // terklasifikasi tepat 7 inti; odm tercatat hilang secara terpisah.
    val inti7 = listOf("boot", "vendor_boot", "vbmeta", "vbmeta_system", "vbmeta_vendor", "lk", "dtbo")
    check("klasifikasi: 7 partisi inti lengkap (paket tanpa odm)", scan.slotted.keys == inti7.toSet(), scan.slotted.keys.toString())
    check("klasifikasi: urutan slotted = urutan metode grup", scan.slotted.keys.toList() == inti7)
    check("klasifikasi v0.27: missingOdm = [odm, odm_dlkm], odmComplete=false", scan.missingOdm == listOf("odm", "odm_dlkm") && !scan.odmComplete)
    check("klasifikasi: userdata ditemukan", scan.userdata?.relPath == "userdata.img")
    check("klasifikasi: super luar = root", scan.superOuter?.relPath == "super.img" && scan.superOuter?.size == 4_000_000_000L)
    check("klasifikasi: super dalam = Global/super.img", scan.superInner?.relPath == "Global/super.img" && scan.superInner?.size == 1_000_000_000L)
    check("klasifikasi: supersFound = 2", scan.supersFound == 2)
    check("klasifikasi: upFwSuper memilih super DALAM Global", scan.upFwSuper?.relPath == "Global/super.img")
    val skippedPaths = scan.skipped.map { it.relPath }.toSet()
    check(
        "klasifikasi: preloader/tee/tkv/tranfs/vendor/logo/scatter/Global-vbmeta dilewati",
        skippedPaths == setOf(
            "preloader.img", "tee.img", "tkv.img", "tranfs.img",
            "vendor.img", "logo.img", "MT6833_Android_scatter.txt", "Global/vbmeta.img",
        ),
        skippedPaths.toString(),
    )

    // ---------- (b) rencana full flash: urutan langkah persis ----------
    val plan = planFullFlash(scan)
    val expectedTargets = mutableListOf<String>()
    // Hanya partisi yang file-nya ada di paket sintetis (7 inti; odm
    // absen -> tidak ada langkahnya, dicatat di plan.missingOdm).
    for (p in inti7) {
        expectedTargets.add("${p}_a"); expectedTargets.add("${p}_b")
    }
    expectedTargets.add("userdata")           // flash userdata.img
    expectedTargets.add("super")               // luar
    expectedTargets.add("super")               // dalam Global
    expectedTargets.add("userdata")            // erase
    expectedTargets.add("metadata")            // erase
    check("rencana: total 19 langkah", plan.steps.size == 19, "steps=${plan.steps.size}")
    check(
        "rencana: urutan target persis (kedua slot -> userdata -> super x2 -> erase x2)",
        plan.steps.map { it.target } == expectedTargets,
        plan.steps.map { it.target }.toString(),
    )
    check(
        "rencana: super luar mendahului super dalam Global",
        plan.steps.filter { it.kind == FullFlashStepKind.SUPER }.map { it.relPath } ==
            listOf("super.img", "Global/super.img"),
    )
    check(
        "rencana: dua langkah terakhir erase userdata lalu metadata",
        plan.steps.takeLast(2).map { it.kind } ==
            listOf(FullFlashStepKind.ERASE_USERDATA, FullFlashStepKind.ERASE_METADATA),
    )
    check(
        "rencana: semua langkah IMAGE menunjuk file yang benar",
        plan.steps.filter { it.kind == FullFlashStepKind.IMAGE }.all { s ->
            s.relPath != null && full.any { it.relPath == s.relPath }
        },
    )
    check("rencana: tidak ada langkah menyentuh preloader", plan.steps.none { it.relPath?.contains("preloader") == true })
    check("rencana: missingSlotted kosong untuk paket lengkap", plan.missingSlotted.isEmpty())
    check("rencana v0.27: missingOdm tercatat, rencana TIDAK gagal karenanya", plan.missingOdm == listOf("odm", "odm_dlkm"))
    check("rencana: supersFound = 2", plan.supersFound == 2)

    // ---------- (c) paket hanya satu super (tanpa folder Global) ----------
    val oneSuper = classifyFirmwareFolder(full.filter { !it.relPath.startsWith("Global/") })
    check("satu super: supersFound = 1", oneSuper.supersFound == 1)
    check("satu super: upFwSuper jatuh ke super luar", oneSuper.upFwSuper?.relPath == "super.img")
    val plan1 = planFullFlash(oneSuper)
    check(
        "satu super: rencana punya tepat 1 langkah SUPER",
        plan1.steps.count { it.kind == FullFlashStepKind.SUPER } == 1,
    )

    // ---------- (d) paket tidak lengkap: partisi hilang terdeteksi ----------
    val incomplete = classifyFirmwareFolder(
        full.filter { it.relPath != "dtbo.img" && it.relPath != "vbmeta_vendor.img" }
    )
    val planInc = planFullFlash(incomplete)
    check(
        "tak lengkap: missingSlotted = [vbmeta_vendor, dtbo] (urutan metode grup)",
        planInc.missingSlotted == listOf("vbmeta_vendor", "dtbo"),
        planInc.missingSlotted.toString(),
    )
    check(
        "tak lengkap: rencana tidak memuat langkah dtbo/vbmeta_vendor",
        planInc.steps.none { it.target.startsWith("dtbo") || it.target.startsWith("vbmeta_vendor") },
    )

    // ---------- (e) huruf besar/kecil & folder global huruf acak ----------
    val messy = classifyFirmwareFolder(
        listOf(
            e("BOOT.IMG"), e("Vendor_Boot.img"), e("VBMETA.IMG"), e("vbmeta_system.IMG"),
            e("Vbmeta_Vendor.img"), e("LK.img"), e("DTBO.IMG"), e("SUPER.IMG"),
            e("gLoBaL/Super.img"),
        )
    )
    check("huruf acak: 7 slotted tetap lengkap", messy.slotted.size == 7, messy.slotted.keys.toString())
    check("huruf acak: super dalam ketemu di gLoBaL", messy.superInner?.relPath == "gLoBaL/Super.img")
    check("huruf acak: upFwSuper = super dalam", messy.upFwSuper?.relPath == "gLoBaL/Super.img")

    // ---------- (f) gerbang Lock BL: matriks kombinasi ----------
    val good = LockGateState(
        connected = true, unlocked = "yes",
        fullFlashDoneThisSession = true, userClaimsFullFlash = false,
        bootTestConfirmed = true, currentSlot = "a",
    )
    check("gerbang: semua lulus -> siap, tanpa blocker", lockReady(good) && lockBlockers(good).isEmpty())
    check(
        "gerbang: tidak terhubung -> hanya NOT_CONNECTED",
        lockBlockers(good.copy(connected = false)) == listOf(LockBlocker.NOT_CONNECTED),
    )
    check(
        "gerbang: unlocked=no -> ALREADY_LOCKED",
        lockBlockers(good.copy(unlocked = "no")) == listOf(LockBlocker.ALREADY_LOCKED),
    )
    check(
        "gerbang: unlocked belum dibaca -> UNLOCKED_UNKNOWN",
        lockBlockers(good.copy(unlocked = null)) == listOf(LockBlocker.UNLOCKED_UNKNOWN),
    )
    check(
        "gerbang: tanpa full flash & tanpa klaim -> NO_FULL_FLASH",
        lockBlockers(good.copy(fullFlashDoneThisSession = false)) == listOf(LockBlocker.NO_FULL_FLASH),
    )
    check(
        "gerbang: klaim user menggantikan full flash sesi",
        lockReady(good.copy(fullFlashDoneThisSession = false, userClaimsFullFlash = true)),
    )
    check(
        "gerbang: tes boot belum dicentang -> BOOT_TEST_UNCONFIRMED",
        lockBlockers(good.copy(bootTestConfirmed = false)) == listOf(LockBlocker.BOOT_TEST_UNCONFIRMED),
    )
    check(
        "gerbang: slot b -> SLOT_NOT_A",
        lockBlockers(good.copy(currentSlot = "b")) == listOf(LockBlocker.SLOT_NOT_A),
    )
    check(
        "gerbang: slot belum dibaca -> SLOT_NOT_A",
        lockBlockers(good.copy(currentSlot = null)) == listOf(LockBlocker.SLOT_NOT_A),
    )
    check(
        "gerbang: jawaban getvar mentah ' yes '/' A ' dinormalisasi",
        lockReady(good.copy(unlocked = " yes ", currentSlot = " A ")),
    )
    val allBad = LockGateState(
        connected = true, unlocked = null,
        fullFlashDoneThisSession = false, userClaimsFullFlash = false,
        bootTestConfirmed = false, currentSlot = "b",
    )
    check(
        "gerbang: semua gagal -> 4 blocker berurutan tetap",
        lockBlockers(allBad) == listOf(
            LockBlocker.UNLOCKED_UNKNOWN, LockBlocker.NO_FULL_FLASH,
            LockBlocker.BOOT_TEST_UNCONFIRMED, LockBlocker.SLOT_NOT_A,
        ),
        lockBlockers(allBad).toString(),
    )
    check(
        "gerbang: sudah terkunci + slot b -> ALREADY_LOCKED & SLOT_NOT_A (lock tetap tertutup)",
        !lockReady(allBad.copy(unlocked = "no")),
    )

    println(if (failures == 0) "\nSEMUA UJI LULUS" else "\n$failures UJI GAGAL")
    if (failures > 0) kotlin.system.exitProcess(1)
}
