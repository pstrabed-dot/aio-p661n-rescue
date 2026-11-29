import com.khajat.p661nrescue.usb.*

var failures = 0
fun check(name: String, cond: Boolean, detail: String = "") {
    println((if (cond) "PASS" else "FAIL") + "  " + name + if (detail.isNotEmpty()) "  [$detail]" else "")
    if (!cond) failures++
}

fun f(name: String, size: Long = 1000L): FolderEntry = FolderEntry(name, name, size)
fun gf(name: String, size: Long = 1000L): FolderEntry = FolderEntry("Global/$name", name, size)

/** Scatter sintetis gaya MTK V1.1.2 (YAML longgar) untuk MT6833. */
fun scatterText(extra: String = ""): String = """
##########################################################
#  MTK Scatter (sintetis untuk uji parser)
##########################################################
- general: MTK_PLATFORM_CFG
  config_version: V1.1.2
  platform: MT6833
  project: p661n
  storage: EMMC
- partition_index: SYS0
  partition_name: preloader
  file_name: preloader_p661n.bin
  is_download: true
  type: NORMAL_ROM
  linear_start_addr: 0x0
  physical_start_addr: 0x0
  partition_size: 0x80000
  region: EMMC_BOOT1_BOOT2
  storage: HW_STORAGE_EMMC
  boundary_check: true
  is_reserved: false
  operation_type: BOOTLOADERS
- partition_index: SYS1
  partition_name: para
  file_name: NONE
  is_download: false
  type: NORMAL_ROM
  linear_start_addr: 0x80000
  partition_size: 0x80000
  region: EMMC_USER
  operation_type: RESERVED
- partition_index: SYS2
  partition_name: md1img
  file_name: md1img.img
  is_download: true
  type: NORMAL_ROM
  linear_start_addr: 0x100000
  partition_size: 0x6400000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS3
  partition_name: lk
  file_name: lk.img
  is_download: true
  type: NORMAL_ROM
  linear_start_addr: 0x6500000
  partition_size: 0x200000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS4
  partition_name: boot
  file_name: boot.img
  is_download: true
  type: NORMAL_ROM
  linear_start_addr: 0x6700000
  partition_size: 0x2800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS5
  partition_name: vendor_boot
  file_name: vendor_boot.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x4000000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS6
  partition_name: dtbo
  file_name: dtbo.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS7
  partition_name: tee1
  file_name: tee.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x500000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS8
  partition_name: tee2
  file_name: tee.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x500000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS9
  partition_name: vbmeta
  file_name: vbmeta.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS10
  partition_name: vbmeta_system
  file_name: vbmeta_system.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS11
  partition_name: vbmeta_vendor
  file_name: vbmeta_vendor.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS12
  partition_name: logo
  file_name: logo.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS13
  partition_name: super
  file_name: super.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x180000000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS14
  partition_name: userdata
  file_name: userdata.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x100000000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS15
  partition_name: tkv
  file_name: tkv.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS16
  partition_name: tranfs
  file_name: tranfs.img
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS17
  partition_name: seccfg
  file_name: NONE
  is_download: true
  type: NORMAL_ROM
  partition_size: 0x80000
  region: EMMC_USER
  operation_type: RESERVED
- partition_index: SYS18
  partition_name: protect1
  file_name: protect1.img
  is_download: false
  type: NORMAL_ROM
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: PROTECTED
- partition_index: SYS19
  partition_name: nvram
  file_name: NONE
  is_download: false
  type: NORMAL_ROM
  partition_size: 0x500000
  region: EMMC_USER
  operation_type: BINREGION
$extra""".trimIndent()

fun rootFiles(): MutableMap<String, FolderEntry> = mutableMapOf(
    "preloader_p661n.bin" to f("preloader_p661n.bin", 524288),
    "md1img.img" to f("md1img.img", 10_000),
    "lk.img" to f("lk.img", 2_000),
    "boot.img" to f("boot.img", 40_000),
    "vendor_boot.img" to f("vendor_boot.img", 60_000),
    "dtbo.img" to f("dtbo.img", 8_000),
    "tee.img" to f("tee.img", 5_000),
    "vbmeta.img" to f("vbmeta.img", 1_000),
    "vbmeta_system.img" to f("vbmeta_system.img", 1_000),
    "vbmeta_vendor.img" to f("vbmeta_vendor.img", 1_000),
    "logo.img" to f("logo.img", 3_000),
    "super.img" to f("super.img", 4_000_000_000L),
    "userdata.img" to f("userdata.img", 15_000),
    "tkv.img" to f("tkv.img", 4_000),
    "tranfs.img" to f("tranfs.img", 4_000),
    "protect1.img" to f("protect1.img", 8_000),
)

fun main() {
    // ---------- (a) parser ----------
    val entries = parseScatter(scatterText())
    check("parser: 20 entri partisi (blok general bukan partisi)", entries.size == 20, "n=${entries.size}")
    val pre = entries.first { it.name == "preloader" }
    check("parser: preloader file_name terbaca", pre.fileName == "preloader_p661n.bin")
    check("parser: preloader is_download=true", pre.isDownload)
    check("parser: preloader region BOOT1_BOOT2", pre.region == "EMMC_BOOT1_BOOT2")
    check("parser: ukuran hex 0x80000 -> 524288", pre.partitionSize == 524288L, "${pre.partitionSize}")
    check("parser: index SYS0 terbaca", pre.index == "SYS0")
    check("parser: file_name NONE -> null", entries.first { it.name == "para" }.fileName == null)
    check("parser: is_download=false terbaca", !entries.first { it.name == "protect1" }.isDownload)
    check("parser: urutan berkas dipertahankan", entries[1].name == "para" && entries.last().name == "nvram")
    // CRLF tidak mengubah hasil
    val crlf = parseScatter(scatterText().replace("\n", "\r\n"))
    check("parser: CRLF setara LF", crlf.size == entries.size && crlf.map { it.name } == entries.map { it.name })
    // nama berslot
    check("nama: scatterBaseName(boot_a)=boot", scatterBaseName("boot_a") == "boot")
    check("nama: scatterSlotSuffix(vbmeta_b)=b", scatterSlotSuffix("vbmeta_b") == "b")
    check("nama: scatterSlotSuffix(tee1)=null", scatterSlotSuffix("tee1") == null)

    // ---------- (b) rencana bawaan: tkv/tranfs mati, format menyala ----------
    val plan = buildScatterPlan(
        entries, null, rootFiles(), emptyMap(),
        SCATTER_DEFAULT_SLOTTED, includeTkv = false, includeTranfs = false, formatData = true,
    )
    val expectedTargets = listOf(
        "md1img",
        "lk_a", "lk_b",
        "boot_a", "boot_b",
        "vendor_boot_a", "vendor_boot_b",
        "dtbo_a", "dtbo_b",
        "tee1", "tee2",
        "vbmeta_a", "vbmeta_b",
        "vbmeta_system_a", "vbmeta_system_b",
        "vbmeta_vendor_a", "vbmeta_vendor_b",
        "logo",
        "super",
        "userdata",
        "userdata", // erase
        "metadata", // erase
    )
    check("rencana: urutan target persis scatter", plan.steps.map { it.target } == expectedTargets, plan.steps.map { it.target }.toString())
    check("rencana: index langkah berurutan 0..n-1", plan.steps.map { it.index } == plan.steps.indices.toList())
    check("rencana: tidak ada langkah preloader", plan.steps.none { it.base == "preloader" })
    check("rencana: super berkind SUPER", plan.steps.first { it.target == "super" }.kind == FullFlashStepKind.SUPER)
    check("rencana: dua langkah penutup erase", plan.steps.takeLast(2).map { it.kind } == listOf(FullFlashStepKind.ERASE_USERDATA, FullFlashStepKind.ERASE_METADATA))
    val skipKinds = plan.skipped.associate { it.name to it.kind }
    check(
        "rencana: preloader dilewati-terkunci",
        skipKinds["preloader"] == ScatterSkipKind.PRELOADER_LOCKED,
    )
    check("rencana: tkv+tranfs OPTIONAL_OFF", skipKinds["tkv"] == ScatterSkipKind.OPTIONAL_OFF && skipKinds["tranfs"] == ScatterSkipKind.OPTIONAL_OFF)
    check("rencana: seccfg NO_IMAGE", skipKinds["seccfg"] == ScatterSkipKind.NO_IMAGE)
    check("rencana: protect1 NOT_DOWNLOAD", skipKinds["protect1"] == ScatterSkipKind.NOT_DOWNLOAD)
    check("rencana: alasan tkv menyebut verified-boot & OTA", plan.skipped.first { it.name == "tkv" }.reason.contains("verified-boot") && plan.skipped.first { it.name == "tkv" }.reason.contains("OTA"))
    check("rencana: ignoredCount=2 (para + nvram)", plan.ignoredCount == 2, "${plan.ignoredCount}")
    check("rencana: tidak ada file hilang", plan.missingFiles.isEmpty(), plan.missingFiles.toString())
    check("rencana: tidak ada slot pincang", plan.incompleteSlots.isEmpty())
    check("rencana: valid", plan.valid)
    val expectedBytes = 10_000L + 2 * 2_000 + 2 * 40_000 + 2 * 60_000 + 2 * 8_000 +
        5_000 + 5_000 + 2 * 1_000 * 3 + 3_000 + 4_000_000_000L + 15_000
    check("rencana: totalBytes (berslot dihitung 2x)", plan.totalBytes == expectedBytes, "${plan.totalBytes} vs $expectedBytes")
    check("rencana: rootScatterFound, global tidak", plan.rootScatterFound && !plan.globalScatterFound)

    // ---------- (c) sakelar tkv menyala ----------
    val planTkv = buildScatterPlan(
        entries, null, rootFiles(), emptyMap(),
        SCATTER_DEFAULT_SLOTTED, includeTkv = true, includeTranfs = false, formatData = false,
    )
    check("tkv on: langkah tkv ada sebelum erase/tidak ada erase", planTkv.steps.any { it.target == "tkv" } && planTkv.steps.none { it.kind == FullFlashStepKind.ERASE_USERDATA })
    check("tkv on: tranfs tetap dilewati", planTkv.skipped.any { it.name == "tranfs" && it.kind == ScatterSkipKind.OPTIONAL_OFF })
    check("tkv on: tetap valid", planTkv.valid)

    // ---------- (d) file hilang di tahap root -> rencana DITOLAK ----------
    val filesKurang = rootFiles().also { it.remove("dtbo.img") }
    val planKurang = buildScatterPlan(
        entries, null, filesKurang, emptyMap(),
        SCATTER_DEFAULT_SLOTTED, includeTkv = false, includeTranfs = false, formatData = true,
    )
    check("file hilang: missingFiles = [dtbo (dtbo.img)]", planKurang.missingFiles == listOf("dtbo (dtbo.img)"), planKurang.missingFiles.toString())
    check("file hilang: rencana TIDAK valid", !planKurang.valid)
    check("file hilang: tidak ada langkah dtbo", planKurang.steps.none { it.base == "dtbo" })
    // File milik partisi yang dilewati hilang -> TIDAK menggagalkan
    val filesSkipHilang = rootFiles().also { it.remove("tkv.img"); it.remove("preloader_p661n.bin") }
    val planSkipHilang = buildScatterPlan(
        entries, null, filesSkipHilang, emptyMap(),
        SCATTER_DEFAULT_SLOTTED, includeTkv = false, includeTranfs = false, formatData = true,
    )
    check("file dilewati hilang: rencana tetap valid", planSkipHilang.valid && planSkipHilang.missingFiles.isEmpty(), planSkipHilang.missingFiles.toString())

    // ---------- (e) scatter Global terdeteksi ----------
    val globalText = """
- partition_index: SYS0
  partition_name: preloader
  file_name: preloader_p661n.bin
  is_download: true
  partition_size: 0x80000
  region: EMMC_BOOT1_BOOT2
  operation_type: BOOTLOADERS
- partition_index: SYS1
  partition_name: vbmeta
  file_name: vbmeta.img
  is_download: true
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS2
  partition_name: super
  file_name: super.img
  is_download: true
  partition_size: 0x80000000
  region: EMMC_USER
  operation_type: UPDATE
""".trimIndent()
    val globalEntries = parseScatter(globalText)
    val planGlobal = buildScatterPlan(
        entries, globalEntries, rootFiles(),
        mapOf("super.img" to gf("super.img", 1_000_000_000L)),
        SCATTER_DEFAULT_SLOTTED, includeTkv = false, includeTranfs = false, formatData = true,
    )
    check("global: globalScatterFound", planGlobal.globalScatterFound)
    val stage2 = planGlobal.steps.filter { it.stage == 2 }
    check("global: hanya super Global yang jadi langkah tahap 2", stage2.map { it.target } == listOf("super"), stage2.map { it.target }.toString())
    check("global: super Global SESUDAH super root", planGlobal.steps.indexOfLast { it.kind == FullFlashStepKind.SUPER && it.stage == 2 } > planGlobal.steps.indexOfFirst { it.kind == FullFlashStepKind.SUPER && it.stage == 1 })
    check("global: fileRelPath super Global benar", stage2.single().fileRelPath == "Global/super.img")
    check("global: vbmeta Global hilang dicatat, bukan menggagalkan", planGlobal.globalMissing == listOf("vbmeta (vbmeta.img)") && planGlobal.valid, planGlobal.globalMissing.toString())
    check("global: preloader Global juga terkunci", planGlobal.skipped.any { it.name == "preloader" && it.stage == 2 && it.kind == ScatterSkipKind.PRELOADER_LOCKED })

    // ---------- (f) slot eksplisit pincang -> DITOLAK; lengkap -> jalan ----------
    val slotTextPincang = """
- partition_index: SYS0
  partition_name: boot_a
  file_name: boot.img
  is_download: true
  partition_size: 0x2800000
  region: EMMC_USER
  operation_type: UPDATE
""".trimIndent()
    val planPincang = buildScatterPlan(
        parseScatter(slotTextPincang), null, rootFiles(), emptyMap(),
        SCATTER_DEFAULT_SLOTTED, includeTkv = false, includeTranfs = false, formatData = false,
    )
    check("slot pincang: incompleteSlots=[boot]", planPincang.incompleteSlots == listOf("boot"), planPincang.incompleteSlots.toString())
    check("slot pincang: rencana TIDAK valid", !planPincang.valid)
    val slotTextLengkap = slotTextPincang + "\n" + """
- partition_index: SYS1
  partition_name: boot_b
  file_name: boot.img
  is_download: true
  partition_size: 0x2800000
  region: EMMC_USER
  operation_type: UPDATE
""".trimIndent()
    val planLengkap = buildScatterPlan(
        parseScatter(slotTextLengkap), null, rootFiles(), emptyMap(),
        SCATTER_DEFAULT_SLOTTED, includeTkv = false, includeTranfs = false, formatData = false,
    )
    check("slot lengkap: target boot_a,boot_b persis", planLengkap.steps.map { it.target } == listOf("boot_a", "boot_b"), planLengkap.steps.map { it.target }.toString())
    check("slot lengkap: valid", planLengkap.valid)

    // ---------- (g) tanpa scatter root ----------
    val planKosong = buildScatterPlan(
        null, null, rootFiles(), emptyMap(),
        SCATTER_DEFAULT_SLOTTED, includeTkv = false, includeTranfs = false, formatData = true,
    )
    check("tanpa scatter: tidak valid & rootScatterFound=false", !planKosong.valid && !planKosong.rootScatterFound)
    check("tanpa scatter: hanya langkah erase yang tersisa", planKosong.fileStepCount == 0)

    // ---------- (h) slottedBases dari perangkat menambah slot ----------
    val planDevSlot = buildScatterPlan(
        entries, null, rootFiles(), emptyMap(),
        SCATTER_DEFAULT_SLOTTED + "md1img", includeTkv = false, includeTranfs = false, formatData = false,
    )
    check(
        "has-slot perangkat: md1img jadi dua langkah",
        planDevSlot.steps.filter { it.base == "md1img" }.map { it.target } == listOf("md1img_a", "md1img_b"),
        planDevSlot.steps.filter { it.base == "md1img" }.map { it.target }.toString(),
    )

    println()
    if (failures == 0) println("SEMUA UJI LULUS") else println("GAGAL: $failures uji")
    kotlin.system.exitProcess(if (failures == 0) 0 else 1)
}
