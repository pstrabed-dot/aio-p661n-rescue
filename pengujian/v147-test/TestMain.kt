import java.io.File

// Uji offline v1.4.6 — ronde perbaikan dari vonis user atas v1.4.5
// (2 Des 20:32–20:45). Pin-pin baru ronde ini:
//   A: versi 127 / "1.4.6"
//   B: suara TAP DIHAPUS TOTAL (perintah 20:32) — nol pemanggilan
//      .tap(), Sfx tanpa fun tap/pop/boing, aset tap/pop/boing.ogg
//      TIDAK ADA; success/error TETAP (SoundPool + R.raw.success/
//      R.raw.error)
//   C: banner = VIDEO hasil edit pin.mp4 original (perintah 20:32 +
//      koreksi perilaku 20:35): BannerIntro prosedural TIDAK ADA,
//      res/raw/banner_intro.mp4 ADA, BannerVideo ter-wire,
//      bannerVideoStarted ada, StaticBanner TETAP jadi lapisan
//      istirahat, crossfade pulang 500 ms
//   C5 DIBALIK v1.4.8 (perintah user 04:40/04:42): penanda
//      bannerVideoStarted (ter-set saat MULAI) adalah bug-nya —
//      diganti bannerVideoCompleted (ter-set oleh putaran utuh
//      ATAU 2 putaran terputus). Sifat yang dipin C5 (ada state
//      penanda putar banner per proses) tidak berubah.
//   D: HISTORY WAJIB ADA di Beranda (temuan user 20:41 — v1.4.5
//      membuangnya diam-diam; pin anti-regresi ini)
//   E: basis UI = v1.4.3 harfiah (penajaman user 20:37 + 3 screenshot
//      ground truth): wadah SectionCard("Tools"), ForceStageStepper
//      + label "Stage:", badge Experimental = AssistChip + ikon Info,
//      Device Info ada
//   F: About — "Built by @Evenimaycry7" + Sources & Credits tulis-
//      ulang v1.4.5 (ardiandideyashidiq ada, "Rose + varian Neko"
//      TIDAK ADA)
//   G: warna teks log LEMBUT dua tema (perintah 20:45) —
//      logOkText/logBadText/logWarnText + 6 token pastel,
//      logLineColorThemed memakai akses log*
//   H: seksi Bootloader disederhanakan (pengecualian teks 20:44) —
//      checkbox ringkas + InfoHint rincian; peringatan Lock BL
//      verbatim TETAP; dialog format data terkunci (20:43):
//      "Enable format data?" / "Yes, Enable Format Data"
//   I: daftar Flasher anti-tabrakan tetap (FlashFileRow + format
//      ringkasan "flash • total")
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
    val sfxSrc = File(args[2]).readText()
    val srcMain = File(args[3])
    val resRaw = File(srcMain, "res/raw")
    val pkgDir = File(srcMain, "java/com/khajat/p661nrescue")

    // --- A: versi ---
    // v1.4.7: pin versi digeser 127/"1.4.6" -> 128/"1.4.7" (transisi standar).
    check("A1 versionCode 134", gradleSrc.contains("versionCode = 134"))
    check("A2 versionName 1.4.13", gradleSrc.contains("versionName = \"1.4.13\""))

    // --- B: tap dihapus total ---
    check("B1 nol pemanggilan .tap() di MainActivity", !mainSrc.contains(".tap()"))
    check("B2 Sfx tanpa fun tap/pop/boing", !sfxSrc.contains("fun tap") && !sfxSrc.contains("fun pop") && !sfxSrc.contains("fun boing"))
    check("B3 Sfx tanpa R.raw.tap/pop/boing", !sfxSrc.contains("R.raw.tap") && !sfxSrc.contains("R.raw.pop") && !sfxSrc.contains("R.raw.boing"))
    check("B4 aset tap.ogg TIDAK ada", !File(resRaw, "tap.ogg").exists())
    check("B5 aset pop.ogg & boing.ogg TIDAK ada", !File(resRaw, "pop.ogg").exists() && !File(resRaw, "boing.ogg").exists())
    check("B6 success/error TETAP di Sfx", sfxSrc.contains("fun success()") && sfxSrc.contains("fun error()") && sfxSrc.contains("R.raw.success") && sfxSrc.contains("R.raw.error") && sfxSrc.contains("SoundPool"))

    // --- C: banner video original edit-teks ---
    check("C1 BannerIntro.kt prosedural TIDAK ada", !File(pkgDir, "BannerIntro.kt").exists())
    check("C2 res/raw/banner_intro.mp4 ADA", File(resRaw, "banner_intro.mp4").exists())
    val bannerVideo = File(pkgDir, "ui/BannerVideo.kt")
    check("C3 BannerVideo.kt ada + memutar R.raw.banner_intro",
        bannerVideo.exists() && bannerVideo.readText().contains("R.raw.banner_intro"))
    check("C4 MainActivity me-wire BannerVideo + StaticBanner istirahat",
        mainSrc.contains("BannerVideo(") && mainSrc.contains("StaticBanner("))
    check("C5 state penanda banner ada (DIBALIK v1.4.8: bannerVideoCompleted, bukan Started)", mainSrc.contains("bannerVideoCompleted"))
    check("C6 crossfade pulang ke foto 500 ms", mainSrc.contains("tween(500"))

    // --- D: History anti-regresi (insiden v1.4.5) ---
    check("D1 seksi History ADA di Beranda", mainSrc.contains("ExpandableSection(\"History\""))
    check("D2 Device Info ADA di Beranda", mainSrc.contains("ExpandableSection(\"Device Info\""))

    // --- E: basis UI v1.4.3 ---
    check("E1 wadah Tools = SectionCard(\"Tools\")", mainSrc.contains("SectionCard(\"Tools\")"))
    check("E2 ForceStageStepper kembali", mainSrc.contains("ForceStageStepper"))
    check("E3 label Stage: stepper kembali", mainSrc.contains("\"Stage: \${ForceStageLogic.STAGE_LABELS[active]}\""))
    val badgeStart = mainSrc.indexOf("private fun ExperimentalBadge(") // v1.4.10: definisi kini berparameter compact (perintah user kecilkan badge Home)
    val badgeEnd = mainSrc.indexOf("private fun ForceStageStepper", badgeStart)
    val badge = if (badgeStart >= 0 && badgeEnd > badgeStart) mainSrc.substring(badgeStart, badgeEnd) else ""
    check("E4 badge Experimental = AssistChip + ikon Info (bentuk v1.4.3)",
        badge.contains("AssistChip(") && badge.contains("Icons.Filled.Info") && badge.contains("\"Experimental\""))

    // --- F: About ---
    check("F1 kredit persis Built by @Evenimaycry7", mainSrc.contains("\"Built by @Evenimaycry7\""))
    check("F2 S&C tulis-ulang: kredit fork ardiandideyashidiq ada", mainSrc.contains("ardiandideyashidiq"))
    check("F3 baris lama Rose + varian Neko TIDAK ada", !mainSrc.contains("Rose + varian Neko"))

    // --- G: warna log lembut ---
    check("G1 akses log* dua tema ada", mainSrc.contains("fun logOkText()") && mainSrc.contains("fun logBadText()") && mainSrc.contains("fun logWarnText()"))
    check("G2 token lembut tema gelap (81C784/FFD54F/E57373)",
        mainSrc.contains("0xFF81C784") && mainSrc.contains("0xFFFFD54F") && mainSrc.contains("0xFFE57373"))
    check("G3 token lembut tema terang (43A047/B26A00/EF5350)",
        mainSrc.contains("0xFF43A047") && mainSrc.contains("0xFFB26A00") && mainSrc.contains("0xFFEF5350"))
    val llStart = mainSrc.indexOf("private fun logLineColorThemed(")
    val llSeg = if (llStart >= 0) mainSrc.substring(llStart, minOf(llStart + 500, mainSrc.length)) else ""
    check("G4 logLineColorThemed memakai akses log* (bukan status*)",
        llSeg.contains("logOkText()") && llSeg.contains("logBadText()") && llSeg.contains("logWarnText()"))

    // --- H: Bootloader sederhana + dialog terkunci ---
    check("H1 checkbox UBL ringkas 1 baris inti", mainSrc.contains("\"Buka Kunci OEM sudah AKTIF di Opsi Developer HP target\""))
    check("H2 rincian pindah ke InfoHint Pernyataan full flash", mainSrc.contains("\"Pernyataan full flash\""))
    check("H3 peringatan Lock BL verbatim TETAP mencolok",
        mainSrc.contains("PERINGATAN: Lock BL paling berisiko") && mainSrc.contains("RED STATE. Terkunci sampai semua gerbang lulus. BELUM PERNAH DIUJI DI HP."))
    check("H4 dialog format data terkunci persis",
        mainSrc.contains("Text(\"Enable format data?\")") && mainSrc.contains("Text(\"Yes, Enable Format Data\")"))

    // --- I: Flasher anti-tabrakan ---
    check("I1 FlashFileRow ada", mainSrc.contains("private fun FlashFileRow("))
    check("I2 format ringkasan Scatter flash • total", mainSrc.contains("flash • total \${formatSize(plan.totalBytes)}"))

    // --- J: logo launcher (dipindah dari v146-test yang pensiun) ---
    // v1.4.8 DIBALIK (user mengganti logo 04:55): logo kucing
    // berlatar hitam DIGANTI burung origami berlatar putih —
    // latar adaptive icon kini #FFFFFF mengikuti gambar.
    val iconColors = File(srcMain, "res/values/ic_launcher_colors.xml").readText()
    check("J1 latar adaptive icon PUTIH (logo origami berlatar putih, DIBALIK v1.4.8)", iconColors.contains("ic_launcher_background\">#FFFFFF<"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
