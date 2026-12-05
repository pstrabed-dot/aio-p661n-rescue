import java.io.File

// Uji offline v1.4.11 — desain Force Fastboot "Fokus Tengah"
// (desain No. 5 dari 10 contoh, dipilih user 3 Des 2026 14:33;
// demo Space demo-force-fastboot-fokus-tengah). Syarat mutlak
// user: ADA BACKUP desain Force saat ini supaya bisa dibalikin
// kalau user nggak suka. Ronde ini HANYA layout layar Force:
//   G: versi, backup snapshot pra-edit ada & berisi desain lama,
//      elemen tata-tengah terpin di segmen Force, tipografi
//      v1.4.9/v1.4.3 utuh (nol literal baru), teks utuh,
//      mekanisme utuh (semua file usb/ identik dengan snapshot;
//      MainActivity di LUAR segmen Force identik byte-per-byte
//      dengan snapshot — panel LOG & layar lain nol berubah).
// args: [0]=MainActivity.kt [1]=build.gradle.kts [2]=dir snapshot

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}

fun main(args: Array<String>) {
    val mainSrc = File(args[0]).readText()
    val gradleSrc = File(args[1]).readText()
    val snapDir = File(args[2])
    val snapMain = File(snapDir, "src/main/java/com/khajat/p661nrescue/MainActivity.kt")
    val snapSrc = if (snapMain.exists()) snapMain.readText() else ""

    check("G1 versi aplikasi 1.4.11 / versionCode 132",
        gradleSrc.contains("versionName = \"1.4.11\"") && gradleSrc.contains("versionCode = 132"))

    // --- Backup (syarat mutlak user) ---
    check("G2 folder snapshot pra-edit ada", snapDir.isDirectory)
    check("G3 CATATAN-BACKUP.md ada di snapshot",
        File(snapDir, "CATATAN-BACKUP.md").exists())
    check("G4 snapshot memuat MainActivity desain LAMA (tanpa penanda Fokus Tengah)",
        snapSrc.isNotEmpty() && !snapSrc.contains("forceRingPulse") &&
            snapSrc.contains("Text(statusTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = statusColor)"))
    check("G5 catatan backup menyebut hash APK v1.4.10 jalur revert",
        File(snapDir, "CATATAN-BACKUP.md").let { it.exists() && it.readText().contains("d1b3b264ad288e0aa06cbf63ab1408c12ec29cbdab88219d47249b0f4452ded0") })

    // --- Segmen Force ---
    val fStart = mainSrc.indexOf("private fun ForceStageStepper")
    val fEnd = mainSrc.indexOf("// Tab Flasher", fStart)
    val forceSeg = if (fStart >= 0 && fEnd > fStart) mainSrc.substring(fStart, fEnd) else ""
    check("G6 segmen Force ditemukan", forceSeg.isNotEmpty())
    check("G7 ring status Fokus Tengah terpin (76.dp, BorderStroke warna status beranimasi)",
        forceSeg.contains("Modifier.size(76.dp)") && forceSeg.contains("BorderStroke(3.dp, statusColorAnim)") &&
            forceSeg.contains("forceRingPulse") && forceSeg.contains("forceStatusColor"))
    val centerCount = forceSeg.split("horizontalAlignment = Alignment.CenterHorizontally").size - 1
    check("G8 tata tengah di 3 wadah Force (stepper, kartu status, kartu Device Response; aktual $centerCount)",
        centerCount == 3)
    check("G9 animasi memakai token M3 aplikasi (tween + Anim.Ease, tanpa spring/blur baru)",
        forceSeg.contains("animationSpec = tween(250, easing = Anim.Ease)") &&
            forceSeg.contains("animationSpec = tween(450, easing = Anim.Ease)"))

    // --- Tipografi & teks utuh (pin v1.4.9/v1.4.3 tidak dilanggar) ---
    check("G10 statusTitle harfiah utuh", forceSeg.contains("Text(statusTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = statusColor)"))
    check("G11 statusDetail harfiah utuh", forceSeg.contains("Text(statusDetail, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)"))
    check("G12 Start/Stop + Lanjut Flash harfiah utuh",
        forceSeg.contains("Text(if (listening) \"Stop\" else \"Start\", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)") &&
            forceSeg.contains("Text(\"Lanjut Flash\", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)"))
    val fsAll = mainSrc.split("fontSize = ").size - 1
    val fwAll = mainSrc.split("fontWeight = ").size - 1
    check("G13 nol literal tipografi baru di seluruh MainActivity (fontSize $fsAll / fontWeight $fwAll, terpin 8/5)",
        fsAll == 8 && fwAll == 5)
    check("G14 teks petunjuk Standby utuh kata-per-kata",
        forceSeg.contains("\"Tekan Start, lalu colok HP target yang bootloop lewat OTG.\""))

    // --- Mekanisme utuh ---
    val curUsb = File(args[0]).parentFile.resolve("usb")
    val snapUsb = File(snapDir, "src/main/java/com/khajat/p661nrescue/usb")
    val snapFiles = snapUsb.listFiles()?.filter { it.isFile } ?: emptyList()
    var usbIdentical = snapFiles.isNotEmpty()
    for (f in snapFiles) {
        val cur = File(curUsb, f.name)
        if (!cur.exists() || !cur.readBytes().contentEquals(f.readBytes())) { usbIdentical = false; println("  beda: usb/${f.name}") }
    }
    check("G15 SEMUA file usb/ identik byte-per-byte dengan snapshot (mekanisme Force/BROM/DA nol berubah; ${snapFiles.size} file)", usbIdentical)
    val sStart = snapSrc.indexOf("private fun ForceStageStepper")
    val tailMarker = "private val FLASH_PARTITIONS"
    val curTail = mainSrc.indexOf(tailMarker)
    val snapTail = snapSrc.indexOf(tailMarker)
    check("G16 MainActivity SEBELUM segmen Force identik dengan snapshot (judul TopAppBar Force dll utuh)",
        sStart > 0 && fStart > 0 && mainSrc.substring(0, fStart) == snapSrc.substring(0, sStart))
    check("G17 MainActivity SESUDAH segmen Force identik dengan snapshot (Flasher/BROM/LOG/layar lain nol berubah)",
        curTail > 0 && snapTail > 0 && mainSrc.substring(curTail) == snapSrc.substring(snapTail))
    check("G18 penanda mekanisme Force utuh (stepper sesi, jembatan Flasher)",
        forceSeg.contains("ForceStageStepper(state, readyCaught, switchSent)") &&
            forceSeg.contains("onOpenFlasher"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
