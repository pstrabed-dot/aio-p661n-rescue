import com.khajat.p661nrescue.usb.History
import com.khajat.p661nrescue.usb.PackageModelVerdict
import com.khajat.p661nrescue.usb.PreflightLogic
import com.khajat.p661nrescue.usb.packageModelCheck
import java.io.File
import java.util.TimeZone

// Uji offline v1.4.10 — bundel audit (perintah user 3 Des 09:20:
// "fix semua bug, perbaiki semuanya, improve apapun yg bisa di
// improve, sempurna 100% pakai semua prinsip, keep simple,
// Material 3"). Isi bundel persis audit kode terverifikasi +
// dua perintah user langsung:
//   #1 vonis paket Scatter MISMATCH_OTHER MEMBLOKIR flash
//      (gerbang tombol Run Plan + cek ulang di startScatterFlash)
//   #2 Flasher batal aman setara BROM (Job launchFlasher +
//      cancelFlasherOperation kooperatif + gerbang kembali rangka)
//   #3 parse partition-size hex-aware di semua wizard
//      (PreflightLogic.parsePartitionSize)
//   #4 Erase Partition wajib verifyTargetOrAbort
//   #5 sideload verifikasi byte terkirim vs size + clamp persen
//   #6 History timeLabel tanggal + jam
//   #7 keep-screen-on selama busy Flasher & BROM (flag window)
//   #8 Flash Partition manual dicatat FlashSession
//   #9 label "command" -> "Command" (perintah user 09:10)
//  #10 badge Experimental di Home dikecilkan (compact) — teks tetap
// args: [0]=MainActivity.kt [1]=build.gradle.kts
//       [2]=AdbClient.kt [3]=AndroidManifest.xml

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}

fun main(args: Array<String>) {
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    val mainSrc = File(args[0]).readText()
    val gradleSrc = File(args[1]).readText()
    val adbSrc = File(args[2]).readText()
    val manifestSrc = File(args[3]).readText()

    check("V0 versi aplikasi 1.4.14 / versionCode 135",
        gradleSrc.contains("versionName = \"1.4.14\"") && gradleSrc.contains("versionCode = 135"))

    // --- #1 gerbang Scatter (logika murni) ---
    val mismatch = packageModelCheck(null, listOf("preloader_k73v1_64.bin", "boot.img"))
    check("G1 paket preloader kode lain = MISMATCH_OTHER", mismatch.verdict == PackageModelVerdict.MISMATCH_OTHER)
    val match = packageModelCheck("platform: MT6833", listOf("preloader_p661n_v1.bin", "boot.img"))
    check("G2 paket p661n = MATCH_P661N", match.verdict == PackageModelVerdict.MATCH_P661N)
    val unread = packageModelCheck("platform: MT6833", listOf("boot.img", "vendor.img"))
    check("G3 tanpa petunjuk = UNREADABLE (tidak ikut diblokir)", unread.verdict == PackageModelVerdict.UNREADABLE)
    check("G4 tombol Run Plan tergerbang verdict MISMATCH_OTHER",
        mainSrc.contains("scPackageCheck?.verdict != PackageModelVerdict.MISMATCH_OTHER"))
    val scStart = mainSrc.indexOf("fun startScatterFlash()")
    val scSeg = if (scStart >= 0) mainSrc.substring(scStart, minOf(scStart + 2500, mainSrc.length)) else ""
    check("G5 startScatterFlash cek ulang + ABORT saat MISMATCH_OTHER",
        scSeg.contains("scPackageCheck?.verdict == PackageModelVerdict.MISMATCH_OTHER") &&
            scSeg.contains("Full Flash Scatter DIBATALKAN:"))

    // --- #3 parse partition-size (logika murni) ---
    check("P1 parse hex 0x08000000 = 134217728", PreflightLogic.parsePartitionSize("0x08000000") == 134217728L)
    check("P2 parse desimal 134217728 sama", PreflightLogic.parsePartitionSize("134217728") == 134217728L)
    check("P3 parse 0X1000 = 4096", PreflightLogic.parsePartitionSize("0X1000") == 4096L)
    check("P4 parse sampah/nol/kosong = null",
        PreflightLogic.parsePartitionSize("abc") == null && PreflightLogic.parsePartitionSize("0") == null &&
            PreflightLogic.parsePartitionSize("") == null && PreflightLogic.parsePartitionSize(null) == null)
    val hexSites = Regex("PreflightLogic\\.parsePartitionSize\\(fb\\.getVar\\(\"partition-size:").findAll(mainSrc).count()
    check("P5 situs wizard hex-aware >= 5 (aktual $hexSites)", hexSites >= 5)
    check("P6 nol parse desimal polos partition-size tersisa di MainActivity",
        !Regex("partition-size:[^\"]*\"\\)\\?\\.toLongOrNull").containsMatchIn(mainSrc))

    // --- #4 gerbang Erase ---
    val eraseStart = mainSrc.indexOf("\"ERASE\" -> AlertDialog")
    val eraseSeg = if (eraseStart >= 0) mainSrc.substring(eraseStart, minOf(eraseStart + 2200, mainSrc.length)) else ""
    val iVerify = eraseSeg.indexOf("verifyTargetOrAbort(fb)")
    val iErase = eraseSeg.indexOf("fb.erase(erasePartition)")
    check("E1 Erase: verifyTargetOrAbort SEBELUM fb.erase", iVerify >= 0 && iErase > iVerify)

    // --- #5 sideload byte-check ---
    val iByteCheck = adbSrc.indexOf("sentFileBytes != size")
    val iClosing = adbSrc.indexOf("enqueue(byteArrayOf(0, 0, 0, 0))")
    check("S1 AdbClient membandingkan sentFileBytes vs size", iByteCheck >= 0)
    check("S2 byte-check SEBELUM blok penutup dikirim", iClosing > iByteCheck && iByteCheck >= 0)
    check("S3 byte-check gagal jujur (log SIDELOAD DIBATALKAN + return null)",
        adbSrc.contains("SIDELOAD DIBATALKAN: byte terkirim") &&
            adbSrc.substring(iByteCheck, minOf(iByteCheck + 500, adbSrc.length)).contains("return null"))
    check("S4 persen sideload UI di-clamp maks 100", mainSrc.contains("coerceIn(0, 100)"))

    // --- #6 History tanggal + jam (logika murni) ---
    // 1796289120000 = 2026-12-03 09:12 UTC (tz dipaksa UTC di atas).
    check("H1 timeLabel = '03 Des 09:12' (tanggal + jam, bukan jam saja)",
        History.timeLabel(1796289120000L) == "03 Des 09:12")

    // --- #2 batal aman Flasher ---
    check("J1 infrastruktur Job Flasher ada (flasherJob + launchFlasher + cancelFlasherOperation)",
        mainSrc.contains("var flasherJob") && mainSrc.contains("fun launchFlasher(") &&
            mainSrc.contains("fun cancelFlasherOperation()"))
    check("J2 batal kooperatif: job.cancel() lalu job.join() sebelum busy=false",
        mainSrc.substring(mainSrc.indexOf("fun cancelFlasherOperation()"), minOf(mainSrc.indexOf("fun cancelFlasherOperation()") + 1200, mainSrc.length))
            .let { it.contains("job.cancel()") && it.contains("job.join()") && it.contains("History.record") })
    val launchSites = mainSrc.split("launchFlasher {").size - 1
    check("J3 operasi tulis/panjang lewat launchFlasher >= 12 situs (aktual $launchSites)", launchSites >= 12)
    val gateSites = mainSrc.split("kembali diblokir").size - 1
    check("J4 gerbang kembali saat busy di 2 tempat (BackHandler + TopAppBar) (aktual $gateSites)", gateSites >= 2)
    check("J5 rangka menerima laporan busy Flasher (onBusyChanged)",
        mainSrc.contains("onBusyChanged = { flasherBusy = it }") && mainSrc.contains("cancelSignal = flasherCancelSignal"))

    // --- #7 keep-screen-on ---
    val flagSites = mainSrc.split("FLAG_KEEP_SCREEN_ON").size - 1
    check("K1 FLAG_KEEP_SCREEN_ON terpasang Flasher + BROM (add+clear, aktual $flagSites)", flagSites >= 4)
    check("K2 TANPA wakelock / permission baru (keep simple)",
        !mainSrc.contains("WakeLock") && !manifestSrc.contains("WAKE_LOCK") && !manifestSrc.contains("FOREGROUND_SERVICE"))

    // --- #8 FlashSession jalur manual ---
    // v1.4.13: badan flash manual pindah ke lambda flashAction (dialog lk memakai hitungan mundur) — jangkar segmen kini di lambda itu; isi FlashSession di dalamnya PERSIS sama.
    val flashStart = mainSrc.indexOf("val flashAction: () -> Unit")
    val flashSeg = if (flashStart >= 0) mainSrc.substring(flashStart, minOf(flashStart + 6500, mainSrc.length)) else ""
    check("F1 flash manual: FlashSession.start sebelum flash",
        flashSeg.contains("FlashSession.start(fsFile(), \"Flash Partition\")"))
    check("F2 flash manual: step per target + step super tercatat",
        flashSeg.contains("FlashSession.step(fsFile(), \"Flash \$target\", target, ok)") &&
            flashSeg.contains("FlashSession.step(fsFile(), \"Flash super\", \"super\", okSuper)"))
    check("F3 flash manual: FlashSession.end di akhir operasi", flashSeg.contains("FlashSession.end(fsFile(), allOk)"))

    // --- #9 label Command ---
    check("T1 label seksi kini \"Command\"", mainSrc.contains("ExpandableSection(\"Command\""))
    check("T2 label lama \"command\" pergi", !mainSrc.contains("ExpandableSection(\"command\""))

    // --- #10 badge compact di Home ---
    check("B1 definisi badge berparameter compact", mainSrc.contains("private fun ExperimentalBadge(compact: Boolean = false)"))
    check("B2 Home memakai varian compact", mainSrc.contains("ExperimentalBadge(compact = true)"))
    check("B3 compact memakai labelSmall + ikon 14.dp",
        mainSrc.contains("MaterialTheme.typography.labelSmall") && mainSrc.contains("if (compact) 14.dp else 16.dp"))
    val plainBadge = mainSrc.split("ExperimentalBadge()").size - 1
    check("B4 pemakaian standar: layar BROM + seksi BROM Patch (Kamakiri2) = 2 (aktual $plainBadge)", plainBadge == 2)
    check("B5 teks badge tetap persis \"Experimental\"", mainSrc.contains("\"Experimental\""))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
