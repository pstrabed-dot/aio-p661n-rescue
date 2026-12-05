// Harness v1.4.0 — Upgrade Force Fastboot (rilis BERSIH dari basis
// v1.3.10; TIDAK ada mekanisme hardbrick/kamakiri2/DA terpatch/
// SLA bypass di rilis ini — yang diuji hanya jalur Force Fastboot
// yang sudah terbukti + penguatannya).
//
// Menguji:
//  A. Konstanta ForceFastbootLogic persis spesifikasi.
//  B. Matriks burstAction: ambang kegagalan 6 (DEVICE_GONE hanya
//     di interface terakhir; di interface lain NEXT_INTERFACE),
//     irisan 2500 ms (NEXT_INTERFACE termasuk di interface
//     terakhir = putaran round-robin berikutnya), kegagalan
//     didahulukan dari irisan waktu.
//  C. shouldReRequestPermission: batas attempts (3) & cooldown
//     (10_000 ms, batas inklusif), jam mundur = tidak meminta.
//  D. sessionSummary: format satu baris persis + detik dibulatkan
//     ke bawah (floor ms/1000).
//  E. Ikatan source PreloaderBurst: CLEAR_FEATURE(ENDPOINT_HALT)
//     pola FastbootClient + keputusan burstAction + rotasi.
//  F. Ikatan source MainActivity ForceScreen: polling 100 ms,
//     jalur ADB reboot("reboot:bootloader"), shouldReRequestPermission,
//     sessionSummary, timer WAIT_FASTBOOT_MS, batas BURST_TOTAL_MS.
//  G. F6 Persist Partition Guard (delta sesudah rilis inti):
//     persist bawaan MATI di rencana Scatter (skipped OPTIONAL_OFF
//     beralasan kalibrasi), sakelar includePersist menyalakannya,
//     tkv/tranfs tidak berubah, ikatan source wizard Scatter.
//  J. Versi 1.4.0 / versionCode 121.
//
// Argumen: [0]=MainActivity.kt [1]=PreloaderBurst.kt
//          [2]=build.gradle.kts
import com.khajat.p661nrescue.usb.ForceFastbootLogic
import com.khajat.p661nrescue.usb.FolderEntry
import com.khajat.p661nrescue.usb.SCATTER_DEFAULT_SLOTTED
import com.khajat.p661nrescue.usb.SCATTER_OPTIONAL_OFF
import com.khajat.p661nrescue.usb.SCATTER_PERSIST_REASON
import com.khajat.p661nrescue.usb.ScatterSkipKind
import com.khajat.p661nrescue.usb.buildScatterPlan
import com.khajat.p661nrescue.usb.parseScatter
import java.io.File

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, detail: String = "") {
    println((if (cond) "PASS" else "FAIL") + "  " + name + if (detail.isNotEmpty()) "  [$detail]" else "")
    if (cond) pass++ else fail++
}

fun main(args: Array<String>) {
    val mainSrc = File(args[0]).readText()
    val burstSrc = File(args[1]).readText()
    val gradle = File(args[2]).readText()
    val L = ForceFastbootLogic

    // ---- A: konstanta ----
    check("A: POLL_INTERVAL_MS = 100", L.POLL_INTERVAL_MS == 100L)
    check("A: PERMISSION_COOLDOWN_MS = 10_000", L.PERMISSION_COOLDOWN_MS == 10_000L)
    check("A: MAX_PERMISSION_ATTEMPTS = 3", L.MAX_PERMISSION_ATTEMPTS == 3)
    check("A: BURST_SLICE_MS = 2_500", L.BURST_SLICE_MS == 2_500L)
    check("A: BURST_TOTAL_MS = 120_000", L.BURST_TOTAL_MS == 120_000L)
    check("A: WAIT_FASTBOOT_MS = 45_000", L.WAIT_FASTBOOT_MS == 45_000L)
    check("A: FAILURE_THRESHOLD = 6", L.FAILURE_THRESHOLD == 6)

    // ---- B: matriks burstAction ----
    check("B: gagal 6 di interface terakhir -> DEVICE_GONE",
        L.burstAction(0L, 6, true) == ForceFastbootLogic.BurstAction.DEVICE_GONE)
    check("B: gagal 6 bukan di terakhir -> NEXT_INTERFACE",
        L.burstAction(0L, 6, false) == ForceFastbootLogic.BurstAction.NEXT_INTERFACE)
    check("B: gagal 5 di terakhir, irisan belum habis -> CONTINUE",
        L.burstAction(0L, 5, true) == ForceFastbootLogic.BurstAction.CONTINUE)
    check("B: gagal 7 (> ambang) di terakhir -> DEVICE_GONE",
        L.burstAction(100L, 7, true) == ForceFastbootLogic.BurstAction.DEVICE_GONE)
    check("B: irisan tepat 2500, tanpa gagal -> NEXT_INTERFACE",
        L.burstAction(2_500L, 0, false) == ForceFastbootLogic.BurstAction.NEXT_INTERFACE)
    check("B: irisan tepat 2500 di interface terakhir -> NEXT_INTERFACE (putaran baru)",
        L.burstAction(2_500L, 0, true) == ForceFastbootLogic.BurstAction.NEXT_INTERFACE)
    check("B: irisan 2499 -> CONTINUE",
        L.burstAction(2_499L, 0, false) == ForceFastbootLogic.BurstAction.CONTINUE)
    check("B: gagal 6 + irisan habis di terakhir -> DEVICE_GONE (gagal didahulukan)",
        L.burstAction(9_999L, 6, true) == ForceFastbootLogic.BurstAction.DEVICE_GONE)
    check("B: awal interface bersih -> CONTINUE",
        L.burstAction(0L, 0, false) == ForceFastbootLogic.BurstAction.CONTINUE)

    // ---- C: shouldReRequestPermission ----
    check("C: attempts 0, cooldown tepat 10_000 -> true",
        L.shouldReRequestPermission(0, 0L, 10_000L))
    check("C: attempts 0, cooldown 9_999 -> false",
        !L.shouldReRequestPermission(0, 0L, 9_999L))
    check("C: attempts 2, cooldown lewat -> true",
        L.shouldReRequestPermission(2, 0L, 10_000L))
    check("C: attempts 3 (habis), waktu jauh -> false",
        !L.shouldReRequestPermission(3, 0L, 999_999L))
    check("C: attempts 5 (lewat batas) -> false",
        !L.shouldReRequestPermission(5, 0L, 999_999L))
    check("C: jam mundur (now < lastDenied) -> false",
        !L.shouldReRequestPermission(0, 10_000L, 5_000L))
    check("C: attempts 1, pas di batas cooldown -> true",
        L.shouldReRequestPermission(1, 5_000L, 15_000L))

    // ---- D: sessionSummary ----
    check("D: format ringkasan persis",
        L.sessionSummary(3, 128, 65_000L) == "Siklus preloader: 3 • Tembakan: 128 • Sesi: 65 dtk",
        L.sessionSummary(3, 128, 65_000L))
    check("D: nol semua",
        L.sessionSummary(0, 0, 0L) == "Siklus preloader: 0 • Tembakan: 0 • Sesi: 0 dtk")
    check("D: detik floor (1999 ms -> 1 dtk)",
        L.sessionSummary(1, 7, 1_999L) == "Siklus preloader: 1 • Tembakan: 7 • Sesi: 1 dtk")

    // ---- E: ikatan source PreloaderBurst ----
    check("E: burst memuat CLEAR_FEATURE(ENDPOINT_HALT)",
        burstSrc.contains("CLEAR_FEATURE(ENDPOINT_HALT)"))
    check("E: pola controlTransfer(0x02, 0x01, 0, ep.address (pola FastbootClient)",
        burstSrc.contains("controlTransfer(0x02, 0x01, 0, ep.address"))
    check("E: burst memakai ForceFastbootLogic.burstAction",
        burstSrc.contains("ForceFastbootLogic.burstAction"))
    check("E: fungsi clearEndpointHalts ada",
        burstSrc.contains("fun clearEndpointHalts"))
    check("E: DEVICE_GONE dari keputusan logika",
        burstSrc.contains("ForceFastbootLogic.BurstAction.DEVICE_GONE"))
    check("E: NEXT_INTERFACE dari keputusan logika",
        burstSrc.contains("ForceFastbootLogic.BurstAction.NEXT_INTERFACE"))

    // ---- F: ikatan source MainActivity (ForceScreen) ----
    check("F: polling memakai delay(ForceFastbootLogic.POLL_INTERVAL_MS)",
        mainSrc.contains("delay(ForceFastbootLogic.POLL_INTERVAL_MS)"))
    check("F: polling memindai AdbClient.hasAdbInterface",
        mainSrc.contains("AdbClient.hasAdbInterface"))
    check("F: fungsi handleAdbDevice ada",
        mainSrc.contains("fun handleAdbDevice"))
    check("F: jalur ADB memanggil reboot(\"reboot:bootloader\")",
        mainSrc.contains("reboot(\"reboot:bootloader\")"))
    check("F: receiver memakai ForceFastbootLogic.shouldReRequestPermission",
        mainSrc.contains("ForceFastbootLogic.shouldReRequestPermission"))
    // v1.4.3 SENGAJA DIBALIK (poin 5 rancangan): kartu status
    // tidak lagi menampilkan sessionSummary sebagai teks — angka
    // sesi kini Chip M3 (siklus/tembakan/durasi). Fungsi
    // sessionSummary sendiri tetap diuji di seksi D harness ini.
    // v1.4.5 SENGAJA DIBALIK LAGI (perintah user 2 Des 19:42):
    // tampilan Force direstorasi ke era v1.4.2 — kartu status
    // kembali menampilkan sessionSummary sebagai teks; chip sesi
    // v1.4.3 dibuang. (Asersi ini sendiri hasil pembalikan v1.4.3.)
    // v1.4.6 DIBALIK KE BENTUK v1.4.3 (penajaman user 2 Des 20:37 —
    // restorasi v1.4.5 salah acuan): basis UI = pohon v1.4.3
    // harfiah, kartu status kembali memakai chip sesi M3 dan
    // sessionSummary tidak lagi digambar sebagai teks kartu.
    check("F: kartu status = chip sesi v1.4.3, BUKAN teks sessionSummary (DIBALIK v1.4.6)",
        !mainSrc.contains("ForceFastbootLogic.sessionSummary(") &&
            mainSrc.contains("AssistChip(onClick = {}, label = { Text(\"Cycles \$cycles\") })"))
    check("F: timer tunggu memakai ForceFastbootLogic.WAIT_FASTBOOT_MS",
        mainSrc.contains("delay(ForceFastbootLogic.WAIT_FASTBOOT_MS)"))
    check("F: batas burst memakai ForceFastbootLogic.BURST_TOTAL_MS",
        mainSrc.contains("ForceFastbootLogic.BURST_TOTAL_MS"))

    // ---- G: F6 Persist Partition Guard ----
    check("G: persist anggota SCATTER_OPTIONAL_OFF",
        "persist" in SCATTER_OPTIONAL_OFF && "tkv" in SCATTER_OPTIONAL_OFF && "tranfs" in SCATTER_OPTIONAL_OFF)
    check("G: SCATTER_PERSIST_REASON menyebut data kalibrasi unik perangkat",
        SCATTER_PERSIST_REASON.contains("data kalibrasi unik perangkat ini") &&
            SCATTER_PERSIST_REASON.contains("sidik jari") &&
            SCATTER_PERSIST_REASON.contains("kalibrasi permanen"))
    val scatterG = """
- partition_index: SYS0
  partition_name: persist
  file_name: persist.img
  is_download: true
  type: NORMAL_ROM
  linear_start_addr: 0x100000
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS1
  partition_name: tkv
  file_name: tkv.img
  is_download: true
  type: NORMAL_ROM
  linear_start_addr: 0x900000
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
- partition_index: SYS2
  partition_name: tranfs
  file_name: tranfs.img
  is_download: true
  type: NORMAL_ROM
  linear_start_addr: 0x1100000
  partition_size: 0x800000
  region: EMMC_USER
  operation_type: UPDATE
""".trimIndent()
    val entriesG = parseScatter(scatterG)
    val filesG = listOf("persist.img", "tkv.img", "tranfs.img")
        .associateBy({ it }, { FolderEntry(it, it, 1000L) })
    check("G: fixture terbaca 3 entri", entriesG.size == 3, "${entriesG.size}")
    // (a) persist mati -> skipped OPTIONAL_OFF beralasan persist
    val planPersistOff = buildScatterPlan(
        entriesG, null, filesG, emptyMap(),
        SCATTER_DEFAULT_SLOTTED, includeTkv = false, includeTranfs = false,
        formatData = false, includePersist = false,
    )
    val persistSkip = planPersistOff.skipped.firstOrNull { it.name == "persist" }
    check("G(a): persist mati -> skipped OPTIONAL_OFF",
        persistSkip?.kind == ScatterSkipKind.OPTIONAL_OFF)
    check("G(a): alasan persist persis pola bawaan-mati + SCATTER_PERSIST_REASON",
        persistSkip?.reason == "persist dilewati (bawaan mati): $SCATTER_PERSIST_REASON",
        persistSkip?.reason ?: "null")
    check("G(a): persist mati -> tidak ada langkah persist",
        planPersistOff.steps.none { it.base == "persist" })
    // (b) persist menyala -> jadi langkah rencana
    val planPersistOn = buildScatterPlan(
        entriesG, null, filesG, emptyMap(),
        SCATTER_DEFAULT_SLOTTED, includeTkv = false, includeTranfs = false,
        formatData = false, includePersist = true,
    )
    check("G(b): persist menyala -> langkah persist ada",
        planPersistOn.steps.any { it.base == "persist" && it.target == "persist" })
    check("G(b): persist menyala -> tidak lagi di skipped",
        planPersistOn.skipped.none { it.name == "persist" })
    // (c) tkv/tranfs tidak berubah
    check("G(c): tkv mati tetap OPTIONAL_OFF beralasan verified-boot",
        planPersistOff.skipped.firstOrNull { it.name == "tkv" }?.kind == ScatterSkipKind.OPTIONAL_OFF &&
            planPersistOff.skipped.first { it.name == "tkv" }.reason.contains("verified-boot"))
    val planTranfsOn = buildScatterPlan(
        entriesG, null, filesG, emptyMap(),
        SCATTER_DEFAULT_SLOTTED, includeTkv = false, includeTranfs = true,
        formatData = false, includePersist = false,
    )
    check("G(c): tranfs menyala tetap jadi langkah (persist tetap mati)",
        planTranfsOn.steps.any { it.base == "tranfs" } &&
            planTranfsOn.skipped.any { it.name == "persist" && it.kind == ScatterSkipKind.OPTIONAL_OFF })
    // (d) ikatan source wizard Scatter di MainActivity
    check("G(d): MainActivity meneruskan includePersist ke buildScatterPlan",
        mainSrc.contains("includePersist = scIncludePersist"))
    check("G(d): MainActivity memuat teks centang persist",
        mainSrc.contains("Sertakan persist (bawaan OFF"))

    // ---- J: versi ----
    check("J: versionCode 135", gradle.contains("versionCode = 135"))
    check("J: versionName 1.4.14", gradle.contains("versionName = \"1.4.14\""))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
