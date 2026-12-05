import java.io.File

// Uji offline v1.4.10 — perbaikan SEMPIT dari vonis user atas
// v1.4.8 (3 Des 06:09, screenshot Force Fastboot): "Font nya
// jelek / Yg di forcefasboot". Pass pemetaan type scale M3
// v1.4.8 mengubah rasa tipografi layar Force; user menuntut
// tipografi Force kembali PERSIS ke v1.4.3. Ronde ini:
//   F: nilai gaya teks SEMUA elemen layar Force Fastboot
//      dipulihkan harfiah dari snapshot v1.4.3
//      (src-backup-20261202-v144-pre): judul layar (cabang
//      TopAppBar khusus Force: fontWeight Bold), statusTitle
//      Bold 18, statusDetail 13, deviceInfo 12 Monospace,
//      "Device Response" 14 SemiBold, baris getvar 12
//      Monospace, Start/Stop 16 SemiBold, Lanjut Flash 15
//      SemiBold. Label stepper "Stage:" TIDAK berubah
//      (labelSmall di kedua versi) dan chip sesi tetap
//      default chip (sama di kedua versi).
//   Layar LAIN tidak disentuh: pemetaan v1.4.8 dipertahankan
//   (pin titik F11/F12). Pin lama v149-test T1/T2 (nol literal)
//   DIBALIK menjadi hitungan persis 8 fontSize / 5 fontWeight.
// args: [0]=MainActivity.kt [1]=build.gradle.kts [2]=Sfx.kt
//       [3]=dir src/main

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}

fun main(args: Array<String>) {
    val mainSrc = File(args[0]).readText()
    val gradleSrc = File(args[1]).readText()

    // Segmen Force: dari ForceStageStepper sampai sebelum
    // komentar tab Flasher.
    val fStart = mainSrc.indexOf("private fun ForceStageStepper")
    val fEnd = mainSrc.indexOf("// Tab Flasher", fStart)
    val forceSeg = if (fStart >= 0 && fEnd > fStart) mainSrc.substring(fStart, fEnd) else ""

    check("F0 versi aplikasi 1.4.14 / versionCode 135",
        gradleSrc.contains("versionName = \"1.4.14\"") && gradleSrc.contains("versionCode = 135"))
    check("F1 segmen Force ditemukan", forceSeg.isNotEmpty())
    check("F2 statusTitle v1.4.3 harfiah (Bold 18.sp, warna status)",
        forceSeg.contains("Text(statusTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = statusColor)"))
    check("F3 statusDetail v1.4.3 harfiah (13.sp)",
        forceSeg.contains("Text(statusDetail, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)"))
    check("F4 deviceInfo v1.4.3 harfiah (12.sp Monospace)",
        forceSeg.contains("Text(it, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)"))
    check("F5 judul Device Response v1.4.3 harfiah (14.sp SemiBold)",
        forceSeg.contains("Text(\"Device Response\", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)"))
    check("F6 baris getvar v1.4.3 harfiah (k & v 12.sp Monospace)",
        forceSeg.contains("Text(k, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)") &&
            forceSeg.contains("Text(v, fontSize = 12.sp, fontFamily = FontFamily.Monospace)"))
    check("F7 teks Start/Stop v1.4.3 harfiah (16.sp SemiBold)",
        forceSeg.contains("Text(if (listening) \"Stop\" else \"Start\", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)"))
    check("F8 teks Lanjut Flash v1.4.3 harfiah (15.sp SemiBold)",
        forceSeg.contains("Text(\"Lanjut Flash\", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)"))
    check("F9 bentuk peran v1.4.8 untuk elemen Force itu PERGI",
        !forceSeg.contains("Text(statusTitle, style = MaterialTheme.typography.titleLarge") &&
            !forceSeg.contains("Text(if (listening) \"Stop\" else \"Start\", style =") &&
            !forceSeg.contains("Text(\"Lanjut Flash\", style ="))
    check("F10 label stepper Stage: tetap labelSmall (identik v1.4.3 & sekarang)",
        forceSeg.contains("\"Stage: \${ForceStageLogic.STAGE_LABELS[active]}\"") &&
            forceSeg.contains("style = MaterialTheme.typography.labelSmall"))
    check("F11 judul TopAppBar: cabang Force = Bold v1.4.3, cabang lain tetap titleLarge v1.4.8",
        mainSrc.contains("if (openTool == AppNavLogic.Tool.FORCE) {\n                            Text(topTitle, fontWeight = FontWeight.Bold)") &&
            mainSrc.contains("Text(topTitle, style = MaterialTheme.typography.titleLarge)"))
    val fsForce = forceSeg.split("fontSize = ").size - 1
    val fwForce = forceSeg.split("fontWeight = ").size - 1
    check("F12 semua literal tipografi terkandung di wilayah Force (segmen: $fsForce fontSize / $fwForce fontWeight; +1 fontWeight judul Force)",
        fsForce == 8 && fwForce == 4)
    check("F13 layar lain mempertahankan pemetaan v1.4.8 (FlashFileRow bodyMedium, judul Lock BL titleSmall)",
        mainSrc.contains("style = MaterialTheme.typography.bodyMedium") &&
            mainSrc.contains("Text(\"Lock BL\", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
