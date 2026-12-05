import java.io.File

// Uji offline v1.4.5 — HOTFIX UI SEMPIT (perintah user 2 Des
// 19:38-19:42, hasil sesi planning):
//   A: Beranda — wadah "Tools" TANPA kotak (SectionCard varian
//      bare khusus Beranda) + 3 kartu alat TANPA BorderStroke,
//      pemisahan MURNI tonal surfaceContainerHigh di atas latar
//      background/surface — berlaku di KEDUA tema (pasangan
//      token skema yang sama; pin nilai Theme untuk gelap &
//      terang). SectionCard global TIDAK berubah (cabang
//      non-bare tetap Container + outline seperti v1.4.4).
//   B: Force Fastboot — tampilan DIRESTORASI ke era v1.4.2
//      (kartu status Low tanpa border, teks status polos,
//      sessionSummary sebagai teks, Device Response Low):
//      stepper 6 tahap + chip sesi v1.4.3 TIDAK ada lagi;
//      warna judul status TETAP pasangan dua tema v1.4.4
//      (hardcode pucat era lama TIDAK kembali); fungsi di
//      baliknya (Switch READY v2, vonis getvar, Lanjut Flash)
//      tetap terpin lewat harness v142/v144.
//   C: yang dikunci user TIDAK berubah: ExpandableSection
//      (Device Info & History), panel log, kredit About.
//   J: versi.
// args: [0]=MainActivity.kt [1]=build.gradle.kts [2]=Theme.kt
//       [3]=Sfx.kt [4]=BannerIntro.kt [5]=ic_launcher_colors.xml
//   D: Sfx perbaikan senyap (19:48) — stream media, load-guard.
//   E: banner animasi (19:54/19:55/19:56/19:58) — struktur
//      adegan, titik suara, crossfade, sekali putar.
//   F: logo baru (19:54) — latar adaptive icon hitam.

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}

fun main(args: Array<String>) {
    val mainSrc = File(args[0]).readText()
    val themeSrc = File(args[2]).readText()
    val outlinePin = "BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)"

    // --- A: Beranda tanpa kotak & tanpa outline kartu ---
    val secStart = mainSrc.indexOf("private fun SectionCard(")
    val secEnd = mainSrc.indexOf("private fun EmptyState", secStart)
    val secSeg = if (secStart >= 0 && secEnd > secStart) mainSrc.substring(secStart, secEnd) else ""
    check("A1 SectionCard punya varian bare opsional (bawaan false)", secSeg.contains("bare: Boolean = false"))
    // v1.4.5 DIBALIK (restorasi penuh 19:45): cabang non-bare
    // ikut kembali ke era v1.4.2 — Low TANPA outline.
    check("A2 cabang bare ada; non-bare Low TANPA outline (DIBALIK v1.4.5)", secSeg.contains("if (bare)") && !secSeg.contains(outlinePin) && secSeg.contains("containerColor = MaterialTheme.colorScheme.surfaceContainerLow"))
    check("A3 Beranda memakai SectionCard Tools bare", mainSrc.contains("SectionCard(\"Tools\", bare = true)"))
    val toolsStart = mainSrc.indexOf("SectionCard(\"Tools\"")
    val toolsEnd = mainSrc.indexOf("ExpandableSection(\"Device Info\"", toolsStart)
    val tools = if (toolsStart >= 0 && toolsEnd > toolsStart) mainSrc.substring(toolsStart, toolsEnd) else ""
    check("A4 segmen Tools ketemu", tools.isNotEmpty())
    check("A5 kartu alat TANPA BorderStroke sama sekali", !tools.contains("BorderStroke"))
    check("A6 kartu alat tonal surfaceContainerHigh", tools.contains("containerColor = MaterialTheme.colorScheme.surfaceContainerHigh"))
    check("A7 isi kartu tetap: badge + chevron + tagline", tools.contains("ExperimentalBadge()") && tools.contains("Icons.Filled.KeyboardArrowRight") && tools.contains("tool.tagline"))
    // Pasangan token dua tema (penegasan user 19:42 — mode terang
    // justru yang paling parah): latar background/surface dan
    // kartu surfaceContainerHigh terdefinisi di KEDUA skema.
    check("A8 tema gelap: latar 131313 -> kartu High 282828", themeSrc.contains("background = Color(0xFF131313)") && themeSrc.contains("surfaceContainerHigh = Color(0xFF282828)"))
    check("A9 tema terang: latar F7F7F7 -> kartu High E4E4E4", themeSrc.contains("background = Color(0xFFF7F7F7)") && themeSrc.contains("surfaceContainerHigh = Color(0xFFE4E4E4)"))

    // --- B: Force Fastboot restorasi era v1.4.2 ---
    val fStart = mainSrc.indexOf("private fun ForceScreen(")
    val fEnd = mainSrc.indexOf("// Tab Flasher", fStart)
    val force = if (fStart >= 0 && fEnd > fStart) mainSrc.substring(fStart, fEnd) else ""
    check("B1 ForceScreen ketemu", force.isNotEmpty())
    check("B2 stepper v1.4.3 TIDAK ada lagi", !mainSrc.contains("ForceStageStepper") && !mainSrc.contains("ForceStageLogic"))
    check("B3 chip sesi Cycles TIDAK ada lagi", !mainSrc.contains("label = { Text(\"Cycles"))
    check("B4 kartu status + Device Response kembali Low", force.split("surfaceContainerLow").size - 1 >= 2)
    check("B5 wilayah Force TANPA BorderStroke", !force.contains("BorderStroke"))
    check("B6 sessionSummary kembali sebagai teks kartu", force.contains("ForceFastbootLogic.sessionSummary("))
    check("B7 warna judul status tetap token dua tema", force.contains("statusWarnText()") && force.contains("statusOkText()") && force.contains("statusBadText()"))
    check("B8 hardcode pucat era lama TIDAK kembali (A6A6A6/C6C6C6)", !force.contains("0xFFA6A6A6") && !force.contains("0xFFC6C6C6"))
    check("B9 Lanjut Flash tetap ada saat SUCCESS", force.contains("Text(\"Lanjut Flash\"") && force.contains("SessionState.SUCCESS"))

    // --- C: terkunci tidak berubah ---
    val expStart = mainSrc.indexOf("private fun ExpandableSection(")
    val expEnd = mainSrc.indexOf("private fun LogPanel(", expStart)
    val expSeg = if (expStart >= 0 && expEnd > expStart) mainSrc.substring(expStart, expEnd) else ""
    // v1.4.5 DIBALIK (user 19:53 mencabut kunci Device Info &
    // History): ExpandableSection ikut restorasi era v1.4.2 —
    // Container TANPA outline di semua layar.
    check("C1 ExpandableSection Container TANPA outline (DIBALIK v1.4.5)", expSeg.contains("surfaceContainer)") && !expSeg.contains(outlinePin) && !expSeg.contains("BorderStroke"))
    val logStart = mainSrc.indexOf("private fun LogPanel(")
    val logEnd = mainSrc.indexOf("private fun GuardedCommandDialog", logStart)
    val logPanel = if (logStart >= 0 && logEnd > logStart) mainSrc.substring(logStart, logEnd) else ""
    check("C2 panel log tetap Highest + elevasi 3dp (dikunci)", logPanel.contains("surfaceContainerHighest") && logPanel.contains("defaultElevation = 3.dp"))
    check("C3 kredit About tetap persis", mainSrc.contains("Built by @Evenimaycry7"))

    // --- D: Sfx perbaikan senyap (user 19:48) ---
    val sfxSrc = File(args[3]).readText()
    check("D1 Sfx stream MEDIA (bukan sonification teredam)", sfxSrc.contains(".setUsage(AudioAttributes.USAGE_MEDIA)") && !sfxSrc.contains(".setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)"))
    check("D2 load-guard: listener sebelum load + pending diputar saat selesai", sfxSrc.contains("setOnLoadCompleteListener") && sfxSrc.contains("pendingVol") && sfxSrc.contains("loadedIds"))
    check("D3 volume penuh: tap 1,0 / success-error 0,9 / pop 1,0 / boing 0,95", sfxSrc.contains("play(tapId, 1f)") && sfxSrc.contains("play(successId, 0.9f)") && sfxSrc.contains("play(errorId, 0.9f)") && sfxSrc.contains("play(popId, 1f)") && sfxSrc.contains("play(boingId, 0.95f)"))
    check("D4 aset pop & boing dimuat dari raw", sfxSrc.contains("R.raw.pop") && sfxSrc.contains("R.raw.boing"))
    check("D5 coreLoaded gerbang ketersediaan semua sampel", sfxSrc.contains("fun coreLoaded()"))

    // --- E: banner animasi pembuka (user 19:54–19:58) ---
    val introSrc = File(args[4]).readText()
    check("E1 BannerIntro ada & dipanggil Beranda sekali-putar via state AioApp", mainSrc.contains("BannerIntro(") && mainSrc.contains("introPlayed") && mainSrc.contains("showIntro = !introPlayed"))
    check("E2 durasi mengikuti asli 12160 ms", introSrc.contains("INTRO_TOTAL_MS = 12160f"))
    check("E3 teks pemetaan AIO: titik AIO + baris utama + brand Built by", introSrc.contains("\"AIO\"") && introSrc.contains("AIO P661N Rescue.") && introSrc.contains("Built by @Evenimaycry7"))
    check("E4 titik suara timeline lengkap (pop/boing/tap/success)", introSrc.contains("sfx.pop()") && introSrc.contains("sfx.boing()") && introSrc.contains("sfx.tap()") && introSrc.contains("sfx.success()"))
    check("E5 jam mulai hanya sesudah Sfx termuat (gerbang coreLoaded)", introSrc.contains("sfx.coreLoaded()"))
    check("E6 crossfade halus ke foto statis (fadeAlpha + tween 500)", introSrc.contains("fadeAlpha") && introSrc.contains("tween(durationMillis = 500"))
    check("E7 adegan wajah lengkap: asterisk/melirik/kedip/OO/>< + tumpukan warna", introSrc.contains("\"*\"") && introSrc.contains("\"O\"") && introSrc.contains("\">\"") && introSrc.contains("PILE") && introSrc.contains("FacePurple") && introSrc.contains("FaceOrange") && introSrc.contains("FaceGreen") && introSrc.contains("FaceBlue") && introSrc.contains("FaceCharcoal"))
    check("E8 chip status tetap digambar sesudah lapisan animasi", mainSrc.indexOf("BannerIntro(") in 1 until mainSrc.indexOf("StatusChip("))

    // --- F: logo baru (user 19:54) ---
    val iconColors = File(args[5]).readText()
    check("F1 latar adaptive icon hitam (logo kucing berlatar hitam)", iconColors.contains("ic_launcher_background\">#000000<"))

    // --- J: versi ---
    val gradleSrc = File(args[1]).readText()
    check("J1 versionName 1.4.5", gradleSrc.contains("versionName = \"1.4.5\""))
    check("J2 versionCode 126", gradleSrc.contains("versionCode = 126"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
