import java.io.File

// Uji offline v1.4.7 — perbaikan bug tumpang-tindih LOG/konten +
// full Material 3 upgrade + badge Experimental pindah baris judul
// (perintah user 3 Des 03:26 & 03:29). Pin-pin baru ronde ini:
//   K: daerah gulir dibatasi di atas strip melayang (pill LOG
//      terlipat 48 dp + strip nav 78 dp = 126 dp) — konten tidak
//      lagi membentang ke bawah lapisan LOG/nav; padding bawah
//      lama 158 dp di dalam guliran PERGI; margin mentok 24 dp.
//   S: tokenisasi bentuk M3 — Theme AppShapes.large = 20 dp dan
//      semua Card MainActivity merujuk MaterialTheme.shapes.large;
//      literal RoundedCornerShape(20.dp) di MainActivity NOL.
//   B: badge Experimental kartu BROM Beranda PINDAH ke baris
//      judul (perintah 03:29): urutan segmen Tools judul < badge
//      < tagline; tagline BROM di AppNavLogic SATU string utuh.
// args: [0]=MainActivity.kt [1]=build.gradle.kts [2]=Sfx.kt
//       [3]=dir src/main

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}

fun main(args: Array<String>) {
    val mainSrc = File(args[0]).readText()
    val srcMain = File(args[3])
    val pkgDir = File(srcMain, "java/com/khajat/p661nrescue")
    val themeSrc = File(pkgDir, "ui/Theme.kt").readText()
    val navSrc = File(pkgDir, "usb/AppNavLogic.kt").readText()

    // --- K: perbaikan tumpang-tindih ---
    check("K1 daerah gulir dibatasi 126 dp di atas strip LOG+nav",
        mainSrc.contains(".padding(bottom = 126.dp).verticalScroll"))
    check("K2 padding bawah lama 158 dp PERGI", !mainSrc.contains("bottom = 158.dp"))
    check("K3 margin napas gulir mentok 24 dp di dalam daerah aman",
        mainSrc.contains("top = 16.dp, bottom = 24.dp"))

    // --- S: tokenisasi bentuk Material 3 ---
    check("S1 Theme AppShapes.large = 20 dp (token radius kartu)",
        themeSrc.contains("large = RoundedCornerShape(20.dp)"))
    check("S2 literal RoundedCornerShape(20.dp) di MainActivity NOL",
        !mainSrc.contains("RoundedCornerShape(20.dp)"))
    val shapeUses = mainSrc.split("MaterialTheme.shapes.large").size - 1
    check("S3 Card MainActivity merujuk shapes.large (>= 8 situs, aktual $shapeUses)", shapeUses >= 8)

    // --- B: badge Experimental di baris judul kartu BROM ---
    val toolsStart = mainSrc.indexOf("SectionCard(\"Tools\"")
    val toolsEnd = mainSrc.indexOf("ExpandableSection(\"Device Info\"", toolsStart)
    val tools = if (toolsStart >= 0 && toolsEnd > toolsStart) mainSrc.substring(toolsStart, toolsEnd) else ""
    val iTitle = tools.indexOf("tool.title")
    val iBadge = tools.indexOf("ExperimentalBadge(") // v1.4.10: pemanggilan Home kini ExperimentalBadge(compact = true)
    val iTagline = tools.indexOf("tool.tagline")
    check("B1 urutan kartu BROM: judul < badge (baris judul) < tagline",
        iTitle >= 0 && iBadge > iTitle && iTagline > iBadge)
    check("B2 penanda v1.4.7 badge pindah baris judul ada",
        mainSrc.contains("badge\n                    // Experimental PINDAH ke baris judul") || mainSrc.contains("Experimental PINDAH ke baris judul"))
    check("B3 tagline BROM SATU string utuh di AppNavLogic",
        navSrc.contains("\"Handshake BROM/preloader, Send DA, sesi DA XFlash, Brick Diagnosis\""))
    check("B4 teks badge tetap persis Experimental",
        mainSrc.contains("\"Experimental\""))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
