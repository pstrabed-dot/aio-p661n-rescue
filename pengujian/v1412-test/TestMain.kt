import java.io.File

// Uji offline v1.4.12 — REVERT desain Force Fastboot ke model
// v1.4.10 dari backup + bundel tambahan perintah user
// 3 Des 15:22 (audit bug / optimasi terukur / rapi) dan
// 15:24–15:31 (suara deteksi USB Win10, stream ALARM statis,
// gain 0,7, debounce sekali per attach/detach).
// Vonis user atas v1.4.11 Fokus Tengah: 3 Des 15:18
// ("Gasuka jelek, balikin aja" + "Pakai backup an").
//   R: versi 1.4.12/133; snapshot backup ada; seluruh app/src
//      identik byte-per-byte dengan snapshot KECUALI delta
//      yang diizinkan & terpin di sini: MainActivity.kt (hanya
//      +3 baris panggil bunyi USB — dibuktikan strip-compare),
//      usb/Sfx.kt (pool ALARM baru — dipin seksi S), dan 2
//      file resource baru res/raw/usb_connect.wav +
//      usb_disconnect.wav (byte-identik dengan kandidat
//      pilihan final user). Penanda Fokus Tengah ABSEN; pin
//      tipografi/teks model lama lulus lagi; gradle = snapshot
//      + bump versi SAJA.
//   S: suara deteksi USB — file resource byte-identik dengan
//      kandidat Win10 colok/cabut pilihan user 15:30; pool
//      USAGE_ALARM; gain tetap USB_GAIN 0,7; debounce 1500 ms
//      per jenis; pool media success/error TIDAK berubah;
//      volume sistem TIDAK disentuh (nol AudioManager /
//      setStreamVolume); suara tap tetap TIDAK ada.
// args: [0]=MainActivity.kt [1]=build.gradle.kts
//       [2]=dir snapshot [3]=dir kandidat sfx-usb

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}

fun main(args: Array<String>) {
    val mainFile = File(args[0]).canonicalFile
    val mainSrc = mainFile.readText()
    val gradleSrc = File(args[1]).readText()
    val snapDir = File(args[2])
    val snapSrcRoot = File(snapDir, "src")
    val snapMain = File(snapSrcRoot, "main/java/com/khajat/p661nrescue/MainActivity.kt")
    val snapSrc = if (snapMain.exists()) snapMain.readText() else ""
    val kandidatDir = File(args[3])

    check("R1 versi aplikasi 1.4.12 / versionCode 133",
        gradleSrc.contains("versionName = \"1.4.12\"") && gradleSrc.contains("versionCode = 133"))
    check("R2 folder snapshot backup ada", snapDir.isDirectory && snapSrcRoot.isDirectory)
    check("R3 CATATAN-BACKUP.md ada di snapshot",
        File(snapDir, "CATATAN-BACKUP.md").exists())

    // Root src saat ini: naik dari MainActivity.kt sampai nama "src".
    var srcRoot = mainFile
    while (srcRoot.name != "src" && srcRoot.parentFile != null) srcRoot = srcRoot.parentFile
    check("R4 root src saat ini ditemukan (${srcRoot.path})", srcRoot.name == "src" && srcRoot.isDirectory)

    // Delta yang diizinkan di luar snapshot (relatif terhadap src/):
    val allowedChanged = setOf(
        "main/java/com/khajat/p661nrescue/MainActivity.kt",
        "main/java/com/khajat/p661nrescue/usb/Sfx.kt",
    )
    val allowedNew = setOf(
        "main/res/raw/usb_connect.wav",
        "main/res/raw/usb_disconnect.wav",
    )
    val snapFiles = snapSrcRoot.walkTopDown().filter { it.isFile }.toList()
    var allIdentical = snapFiles.isNotEmpty()
    for (f in snapFiles) {
        val rel = f.relativeTo(snapSrcRoot).path
        if (rel in allowedChanged) continue
        val cur = File(srcRoot, rel)
        if (!cur.exists() || !cur.readBytes().contentEquals(f.readBytes())) {
            allIdentical = false; println("  beda: $rel")
        }
    }
    var noExtra = true
    for (f in srcRoot.walkTopDown().filter { it.isFile }) {
        val rel = f.relativeTo(srcRoot).path
        if (!File(snapSrcRoot, rel).exists() && rel !in allowedNew) {
            noExtra = false; println("  ekstra: $rel")
        }
    }
    check("R5 app/src identik snapshot KECUALI delta terizinkan (${snapFiles.size} file snapshot; tanpa-ekstra-terlarang=$noExtra)",
        allIdentical && noExtra)

    // MainActivity: buang 3 baris panggil bunyi -> harus byte-identik snapshot.
    val callLines = mainSrc.lines().filter {
        val t = it.trim()
        t.startsWith("sfx.usbConnect()") || t.startsWith("sfx.usbDisconnect()")
    }
    val stripped = mainSrc.lines().filterNot {
        val t = it.trim()
        t.startsWith("sfx.usbConnect()") || t.startsWith("sfx.usbDisconnect()")
    }.joinToString("\n")
    check("R6a tepat 3 baris panggil bunyi USB di MainActivity (aktual ${callLines.size})", callLines.size == 3)
    check("R6b MainActivity tanpa 3 baris itu identik byte-per-byte dengan snapshot (revert murni terbukti)",
        snapSrc.isNotEmpty() && stripped.trimEnd('\n') == snapSrc.trimEnd('\n'))
    check("R6c titik panggil: penerima USB umum 1 sambung + 1 lepas, Force handlePreloader 1 sambung",
        mainSrc.lines().count { it.trim().startsWith("sfx.usbConnect()") } == 2 &&
            mainSrc.lines().count { it.trim().startsWith("sfx.usbDisconnect()") } == 1 &&
            mainSrc.indexOf("sfx.usbConnect() // v1.4.12: bunyi preloader tertangkap") > mainSrc.indexOf("private fun ForceScreen"))

    check("R7 penanda Fokus Tengah ABSEN dari MainActivity (forceRingPulse/forceStatusColor)",
        !mainSrc.contains("forceRingPulse") && !mainSrc.contains("forceStatusColor"))
    check("R8 ring 76.dp Fokus Tengah ABSEN dari segmen Force",
        !mainSrc.contains("Modifier.size(76.dp)"))

    val fStart = mainSrc.indexOf("private fun ForceStageStepper")
    val fEnd = mainSrc.indexOf("// Tab Flasher", fStart)
    val forceSeg = if (fStart >= 0 && fEnd > fStart) mainSrc.substring(fStart, fEnd) else ""
    check("R9 segmen Force ditemukan", forceSeg.isNotEmpty())
    check("R10 statusTitle model lama harfiah utuh",
        forceSeg.contains("Text(statusTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = statusColor)"))
    check("R11 statusDetail model lama harfiah utuh",
        forceSeg.contains("Text(statusDetail, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)"))
    check("R12 Start/Stop + Lanjut Flash harfiah utuh",
        forceSeg.contains("Text(if (listening) \"Stop\" else \"Start\", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)") &&
            forceSeg.contains("Text(\"Lanjut Flash\", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)"))
    val fsAll = mainSrc.split("fontSize = ").size - 1
    val fwAll = mainSrc.split("fontWeight = ").size - 1
    check("R13 hitungan literal tipografi kembali ke pin snapshot (fontSize $fsAll / fontWeight $fwAll, terpin 8/5)",
        fsAll == 8 && fwAll == 5)
    check("R14 teks petunjuk Standby utuh kata-per-kata",
        forceSeg.contains("\"Tekan Start, lalu colok HP target yang bootloop lewat OTG.\""))
    check("R15 penanda mekanisme Force utuh (stepper sesi, jembatan Flasher)",
        forceSeg.contains("ForceStageStepper(state, readyCaught, switchSent)") &&
            forceSeg.contains("onOpenFlasher"))

    val snapGradle = File(snapDir, "app-build.gradle.kts")
    val snapGradleSrc = if (snapGradle.exists()) snapGradle.readText() else ""
    val restored = snapGradleSrc
        .replace("versionCode = 131", "versionCode = 133")
        .replace("versionName = \"1.4.10\"", "versionName = \"1.4.12\"")
    check("R16 build.gradle.kts = snapshot + bump versi SAJA (nol perubahan lain)",
        snapGradleSrc.isNotEmpty() && gradleSrc == restored)

    // --- S: suara deteksi USB (scope 15:24–15:31) ---
    val sfxFile = File(srcRoot, "main/java/com/khajat/p661nrescue/usb/Sfx.kt")
    val sfxSrc = if (sfxFile.exists()) sfxFile.readText() else ""
    val wavConnect = File(srcRoot, "main/res/raw/usb_connect.wav")
    val wavDisconnect = File(srcRoot, "main/res/raw/usb_disconnect.wav")
    val kandConnect = File(kandidatDir, "usb-win10-colok.wav")
    val kandDisconnect = File(kandidatDir, "usb-win10-cabut.wav")
    check("S1 usb_connect.wav byte-identik kandidat Win10 colok pilihan final user (148.264 byte)",
        wavConnect.exists() && kandConnect.exists() &&
            wavConnect.readBytes().contentEquals(kandConnect.readBytes()) && wavConnect.length() == 148264L)
    check("S2 usb_disconnect.wav byte-identik kandidat Win10 cabut pilihan final user (105.876 byte)",
        wavDisconnect.exists() && kandDisconnect.exists() &&
            wavDisconnect.readBytes().contentEquals(kandDisconnect.readBytes()) && wavDisconnect.length() == 105876L)
    check("S3 pool USB memakai USAGE_ALARM + memuat kedua raw dari alarmPool",
        sfxSrc.contains("AudioAttributes.USAGE_ALARM") &&
            sfxSrc.contains("alarmPool.load(appContext, R.raw.usb_connect, 1)") &&
            sfxSrc.contains("alarmPool.load(appContext, R.raw.usb_disconnect, 1)"))
    check("S4 gain statis SEDANG terpin: USB_GAIN = 0.7f dipakai playAlarm (bukan 1.0)",
        sfxSrc.contains("const val USB_GAIN = 0.7f") &&
            sfxSrc.contains("alarmPool.play(id, USB_GAIN, USB_GAIN, 1, 0, 1f)") &&
            !sfxSrc.contains("alarmPool.play(id, 1.0f"))
    check("S5 debounce terpin: USB_DEBOUNCE_MS = 1500L + penjaga waktu kedua jenis bunyi",
        sfxSrc.contains("const val USB_DEBOUNCE_MS = 1500L") &&
            sfxSrc.contains("now - lastUsbConnectAt < USB_DEBOUNCE_MS") &&
            sfxSrc.contains("now - lastUsbDisconnectAt < USB_DEBOUNCE_MS"))
    check("S6 pool media success/error TIDAK berubah (USAGE_MEDIA + gain 0,9)",
        sfxSrc.contains("AudioAttributes.USAGE_MEDIA") &&
            sfxSrc.contains("play(successId, 0.9f)") && sfxSrc.contains("play(errorId, 0.9f)"))
    check("S7 volume sistem TIDAK disentuh (nol AudioManager/setStreamVolume/adjustStreamVolume di Sfx)",
        !sfxSrc.contains("AudioManager") && !sfxSrc.contains("setStreamVolume") &&
            !sfxSrc.contains("adjustStreamVolume"))
    check("S8 suara tap tetap TIDAK ada (nol fun tap / sfx.tap)",
        !sfxSrc.contains("fun tap(") && !mainSrc.contains("sfx.tap"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
