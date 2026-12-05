import com.khajat.p661nrescue.usb.ForceStageLogic
import com.khajat.p661nrescue.usb.PreflightLogic
import com.khajat.p661nrescue.usb.SideloadDeviceLogic
import com.khajat.p661nrescue.usb.SwitchReadyV2Logic
import java.io.File

// Uji offline v1.4.3 — fokus Force Fastboot + Flasher + M3.
//   A: Switch READY v2 (jendela adaptif + keputusan per-interface)
//   B: ForceStageLogic (pemetaan stepper)
//   C: PreflightLogic (vonis + parse ukuran + hash pendek)
//   D: SideloadDeviceLogic (persen dari perangkat)
//   E: ikatan source (PreloaderBurst, AdbClient, MainActivity)
//   J: versi
// args: [0]=PreloaderBurst.kt [1]=AdbClient.kt [2]=MainActivity.kt [3]=build.gradle.kts

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}

fun main(args: Array<String>) {
    // --- A: Switch READY v2 ---
    check("A1 jendela percobaan 0 = basis 600", SwitchReadyV2Logic.huntWindowMs(0) == 600L)
    check("A2 jendela tumbuh +400", SwitchReadyV2Logic.huntWindowMs(1) == 1000L && SwitchReadyV2Logic.huntWindowMs(2) == 1400L)
    check("A3 jendela dibatasi 2000", SwitchReadyV2Logic.huntWindowMs(4) == 2000L && SwitchReadyV2Logic.huntWindowMs(99) == 2000L)
    check("A4 indeks negatif = 0", SwitchReadyV2Logic.huntWindowMs(-3) == 600L)
    check("A5 interface belum dicoba boleh", SwitchReadyV2Logic.shouldAttemptOnInterface(setOf(1, 3), 5))
    check("A6 interface sudah dicoba ditolak", !SwitchReadyV2Logic.shouldAttemptOnInterface(setOf(1, 3), 3))
    check("A7 indeks berikutnya = ukuran set", SwitchReadyV2Logic.nextAttemptIndex(setOf(1, 3)) == 2 && SwitchReadyV2Logic.nextAttemptIndex(emptySet()) == 0)

    // --- B: tahapan stepper ---
    check("B1 label 6 tahap", ForceStageLogic.STAGE_LABELS.size == 6)
    check("B2 IDLE/LISTENING = tahap 0", ForceStageLogic.activeStageIndex("IDLE", false, false) == 0 && ForceStageLogic.activeStageIndex("LISTENING", false, false) == 0)
    check("B3 BURSTING polos = 1", ForceStageLogic.activeStageIndex("BURSTING", false, false) == 1)
    check("B4 BURSTING + READY = 2", ForceStageLogic.activeStageIndex("BURSTING", true, false) == 2)
    check("B5 BURSTING + switch = 3", ForceStageLogic.activeStageIndex("BURSTING", true, true) == 3)
    check("B6 WAITING = 4, akhir = 5", ForceStageLogic.activeStageIndex("WAITING_FASTBOOT", true, true) == 4 && ForceStageLogic.activeStageIndex("SUCCESS", true, true) == 5 && ForceStageLogic.activeStageIndex("FAILED", false, false) == 5)
    check("B7 tahap selesai: sukses menuntaskan 0..4", ForceStageLogic.stageDone(0, 5, true) && ForceStageLogic.stageDone(4, 5, true) && !ForceStageLogic.stageDone(5, 5, true))
    // B8 (dikoreksi saat pengembangan): semantik produksi yang
    // dipin — di tahap Result, GAGAL tidak menuntaskan tahap
    // mana pun (yang menuntaskan hanya sukses, B7).
    check("B8 tahap selesai: gagal tidak menuntaskan apa pun", !ForceStageLogic.stageDone(4, 5, false) && !ForceStageLogic.stageDone(2, 5, false) && !ForceStageLogic.stageDone(0, 5, false))

    // --- C: PreflightLogic ---
    fun inp(
        connected: Boolean = true, hasFile: Boolean = true, imageSize: Long = 1000,
        isSparse: Boolean = false, expanded: Long? = null, part: Long? = 2000,
        product: String? = "P661N", unlocked: String? = "yes", slot: String? = "a",
    ) = PreflightLogic.Input(connected, hasFile, imageSize, isSparse, expanded, part, product, unlocked, slot)
    check("C1 pas & terbaca = boleh", PreflightLogic.evaluate(inp()).canFlash)
    check("C2 image > partisi = blokir", !PreflightLogic.evaluate(inp(imageSize = 3000)).canFlash)
    check("C3 sparse memakai ekspansi: file kecil ekspansi besar = blokir",
        !PreflightLogic.evaluate(inp(imageSize = 500, isSparse = true, expanded = 3000)).canFlash)
    check("C4 sparse ekspansi muat = boleh", PreflightLogic.evaluate(inp(imageSize = 500, isSparse = true, expanded = 1500)).canFlash)
    check("C5 ukuran partisi tak terbaca = boleh + peringatan",
        PreflightLogic.evaluate(inp(part = null)).let { it.canFlash && it.warnings.isNotEmpty() })
    check("C6 tidak terhubung = blokir", !PreflightLogic.evaluate(inp(connected = false)).canFlash)
    check("C7 tanpa file = blokir", !PreflightLogic.evaluate(inp(hasFile = false)).canFlash)
    check("C8 product kosong = peringatan saja", PreflightLogic.evaluate(inp(product = null)).let { it.canFlash && it.warnings.isNotEmpty() })
    check("C9 parse desimal", PreflightLogic.parsePartitionSize("67108864") == 67108864L)
    check("C10 parse hex 0x", PreflightLogic.parsePartitionSize("0x4000000") == 67108864L)
    check("C11 parse sampah/nol = null", PreflightLogic.parsePartitionSize("abc") == null && PreflightLogic.parsePartitionSize("0") == null && PreflightLogic.parsePartitionSize(null) == null)
    check("C12 hash pendek", PreflightLogic.shortHash("9dd0dd657b3bff69ffccc047ac9e6bb0a726bb619760c36311207a9636e1ec9b") == "9dd0dd657b…ec9b")
    check("C13 effectiveSize raw", PreflightLogic.effectiveSize(700, false, 3000) == 700L)

    // --- D: persen sideload dari perangkat ---
    check("D1 persen pola serving", SideloadDeviceLogic.parseDevicePercent("serving: 'paket.zip' (~47%)") == 47)
    check("D2 persen pola installing", SideloadDeviceLogic.parseDevicePercent("installing 12%") == 12)
    check("D3 tanpa persen = null", SideloadDeviceLogic.parseDevicePercent("Total xfer: 1.00x") == null)
    check("D4 persen terakhir yang dipakai", SideloadDeviceLogic.parseDevicePercent("dari 10% ke 80%") == 80)
    check("D5 persen >100 ditolak", SideloadDeviceLogic.parseDevicePercent("150%") == null)

    // --- E: ikatan source ---
    val burstSrc = File(args[0]).readText()
    val adbSrc = File(args[1]).readText()
    val mainSrc = File(args[2]).readText()
    check("E1 burst memakai keputusan per-interface v2", burstSrc.contains("SwitchReadyV2Logic.shouldAttemptOnInterface(switchAttemptedIfaces, iface.id)"))
    check("E2 burst memakai jendela adaptif + timing ms", burstSrc.contains("SwitchReadyV2Logic.huntWindowMs(attemptIndex)") && burstSrc.contains("READY tertangkap pada +"))
    check("E3 gerbang READY tetap: guard sebelum sequence", burstSrc.indexOf("if (!scanner.found) return null") in 1 until burstSrc.indexOf("for (step in AupSwitchLogic.sequence())"))
    check("E4 fallback burst tetap ada", burstSrc.contains("ForceFastbootLogic.burstAction("))
    check("E5 AdbClient meneruskan persen perangkat", adbSrc.contains("SideloadDeviceLogic.parseDevicePercent") && adbSrc.contains("onDeviceProgress"))
    // v1.4.5 SENGAJA DIBALIK (perintah user 2 Des 19:42): tampilan
    // Force direstorasi ke era v1.4.2 — stepper + chip sesi DIBUANG
    // dari UI; Lanjut Flash tetap ada; logika stepper tetap diuji
    // di seksi B harness ini (level logika murni).
    // v1.4.6 DIBALIK KE BENTUK v1.4.3 (penajaman user 2 Des 20:37):
    // stepper Force + chip sesi Cycles KEMBALI (basis UI v1.4.3
    // harfiah; pin v1.4.5 "TANPA stepper" lahir dari restorasi
    // salah-acuan yang dicabut user).
    check("E6 Force: stepper + chip Cycles ADA (bentuk v1.4.3, DIBALIK v1.4.6)", mainSrc.contains("ForceStageStepper(") && mainSrc.contains("AssistChip(onClick = {}, label = { Text(\"Cycles \$cycles\") }"))
    check("E7 Force: jembatan membuka Flasher", mainSrc.contains("onOpenFlasher = {") && mainSrc.contains("openTool = AppNavLogic.Tool.FLASHER"))
    check("E8 Flasher: kartu identitas + kartu file + pre-flight", mainSrc.contains("Unknown product") && mainSrc.contains("Pre-flight: OK for") && mainSrc.contains("PreflightLogic.evaluate("))
    check("E9 Flasher: tombol Flash digerbang vonis pre-flight", mainSrc.contains("enabled = flashVerdict.canFlash && !busy"))
    check("E10 checklist wizard dipakai 3 metode + gerbang Lock BL", mainSrc.split("WizardStepChecklist(").size - 1 >= 5 && mainSrc.contains("Gate 1 — Connected"))
    check("E11 sideload fase install tampil", mainSrc.contains("Perangkat memasang") && mainSrc.contains("sideloadDevicePct"))
    // v1.4.8 DIBALIK (pass tipografi M3, perintah user 04:45):
    // override fontWeight SemiBold pada judul Lock BL dibuang —
    // judul kini murni peran titleSmall. Sifat yang dipin E12
    // (judul Lock BL berperan tipografi + warna error) tetap.
    check("E12 zona bahaya: judul Lock BL titleSmall murni + warna error + token Spacing (DIBALIK v1.4.8)", mainSrc.contains("Text(\"Lock BL\", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)") && mainSrc.contains("Spacing.CARD_INNER") && mainSrc.contains("ExperimentalBadge()"))
    val logLinesAup = (burstSrc + mainSrc).lines().filter { it.contains("log(\"") || it.contains("addLog(\"") }.any { it.contains("AUP") }
    check("E13 tidak ada kata AUP di baris log", !logLinesAup)
    val terlarang = listOf("gaya Penumbra", "baca-saja", "Baca-Saja", "setara AUP")
    check("E14 frasa terlarang nol di MainActivity", terlarang.none { mainSrc.contains(it) })

    // --- J: versi ---
    val gradleSrc = File(args[3]).readText()
    check("J1 versionName 1.4.13", gradleSrc.contains("versionName = \"1.4.13\""))
    check("J2 versionCode 134", gradleSrc.contains("versionCode = 134"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
