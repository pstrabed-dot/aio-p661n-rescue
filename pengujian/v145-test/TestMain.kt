import java.io.File
import java.security.MessageDigest

// Uji offline v1.4.4 — hotfix tampilan/kredit + poin 3-6 (19:01):
//   A: badge Experimental compact kustom (bukan AssistChip)
//   B: struktur kartu alat BROM (badge di baris judul, tagline utuh)
//   C: badge di header kartu Connection BROM + subteks tetap
//   D: kredit About persis "Built by @Evenimaycry7" (perintah user)
//   E: frasa terlarang nol
//   F: (poin 3) daftar Flasher pola ListItem FlashFileRow + format
//      ringkasan Scatter berpemisah
//   G: (poin 4) Sfx klik Material baru — volume & hash tap.ogg
//   H: (poin 5) adaptif: nol lebar tetap > 320dp di MainActivity
//   I: (poin 6) panel log surfaceContainerHighest + elevasi 3dp
//   K: (poin 7) tangga lapisan kartu — wadah Container, kartu
//      High, outline outlineVariant (mode gelap tidak melebur)
//   L: (poin 8) warna teks status = pasangan dua tema
//      (statusOkText/statusBadText/statusWarnText), panel log
//      memakai logLineColorThemed, stepper outlineVariant
//   M: (poin 9) polish token — padding Spacing & tangga type
//      token di komponen bersama layar yang disentuh bundel
//   J: versi
// args: [0]=MainActivity.kt [1]=build.gradle.kts [2]=Sfx.kt [3]=tap.ogg

fun sha256(f: File): String =
    MessageDigest.getInstance("SHA-256").digest(f.readBytes())
        .joinToString("") { "%02x".format(it) }

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}

fun main(args: Array<String>) {
    val mainSrc = File(args[0]).readText()

    // --- A: badge compact ---
    val badgeStart = mainSrc.indexOf("private fun ExperimentalBadge(") // v1.4.10: definisi kini berparameter compact (perintah user kecilkan badge Home)
    // v1.4.6: fungsi sesudah badge di pohon v1.4.3 adalah
    // ForceStageStepper (bukan ForceScreen) — batas segmen digeser
    // supaya pin badge tidak menangkap badan stepper.
    val badgeEnd = mainSrc.indexOf("private fun ForceStageStepper", badgeStart)
    val badge = if (badgeStart >= 0 && badgeEnd > badgeStart) mainSrc.substring(badgeStart, badgeEnd) else ""
    check("A1 fungsi badge ketemu", badge.isNotEmpty())
    // v1.4.6 DIBALIK KE BENTUK v1.4.3 (penajaman user 2 Des 20:37 +
    // screenshot ground truth): badge Experimental = AssistChip M3
    // dengan ikon Info — bentuk compact kustom v1.4.4/v1.4.5 yang
    // dipin A2–A6 versi lama DICABUT user ("tampilan kayak 1.4.3").
    check("A2 badge = AssistChip, BUKAN Surface kustom (DIBALIK v1.4.6)", badge.contains("AssistChip(") && !badge.contains("Surface("))
    check("A3 badge ikon Info (standar 16dp / compact Home 14dp) (DIBALIK v1.4.10)", badge.contains("Icons.Filled.Info") && badge.contains("16.dp") && badge.contains("14.dp"))
    check("A4 badge warna lewat AssistChipDefaults (DIBALIK v1.4.6)", badge.contains("AssistChipDefaults.assistChipColors"))
    check("A5 badge tonal tertiaryContainer (DIBALIK v1.4.6)", badge.contains("tertiaryContainer"))
    check("A6 badge TANPA bentuk compact v1.4.4 (tinggi 22dp / titik 6dp) (DIBALIK v1.4.6)", !badge.contains("Modifier.height(22.dp)") && !badge.contains("Modifier.size(6.dp)"))
    check("A7 badge teks persis Experimental", badge.contains("Text(\n                \"Experimental\"") || badge.contains("\"Experimental\""))

    // --- B: kartu alat Beranda ---
    val toolsStart = mainSrc.indexOf("SectionCard(\"Tools\"")
    val toolsEnd = mainSrc.indexOf("ExpandableSection(\"Device Info\"", toolsStart)
    val tools = if (toolsStart >= 0 && toolsEnd > toolsStart) mainSrc.substring(toolsStart, toolsEnd) else ""
    check("B1 kartu Tools ketemu", tools.isNotEmpty())
    val iTitle = tools.indexOf("tool.title")
    val iBadge = tools.indexOf("ExperimentalBadge(") // v1.4.10: pemanggilan Home kini ExperimentalBadge(compact = true)
    val iTagline = tools.indexOf("tool.tagline")
    // v1.4.6 DIBALIK KE BENTUK v1.4.3: kolom judul+tagline dulu,
    // badge di samping kanan baris kartu (sesudah kolom), bukan
    // menyelip di baris judul seperti v1.4.4.
    // v1.4.7 DIBALIK LAGI atas perintah user 3 Des 03:29: badge
    // nyelep di samping kolom tagline membuat kalimat BROM patah
    // dan dinilai "Jelek" — badge PINDAH ke baris judul (judul <
    // badge < tagline utuh selebar kartu), mengalahkan bentuk
    // v1.4.3 untuk penempatan badge saja.
    check("B2 urutan kartu: judul < badge di baris judul < tagline utuh (DIBALIK v1.4.7)",
        iTitle >= 0 && iBadge > iTitle && iTagline > iBadge)
    check("B3 badge hanya untuk BROM", tools.contains("if (tool == AppNavLogic.Tool.BROM)"))
    check("B4 chevron tetap ada di kartu", tools.contains("Icons.Filled.KeyboardArrowRight"))

    // --- C: badge di kartu Connection BROM ---
    // v1.4.6 DIBALIK KE BENTUK v1.4.3: SectionCard TIDAK punya
    // param headerBadge (itu tambahan v1.4.4); badge duduk di badan
    // kartu Connection, satu Row dengan subteks "Belum tuntas".
    check("C1 SectionCard TANPA param headerBadge (basis v1.4.3, DIBALIK v1.4.6)",
        !mainSrc.contains("headerBadge: @Composable (() -> Unit)? = null"))
    check("C2 Connection TANPA headerBadge (DIBALIK v1.4.6)",
        !mainSrc.contains("headerBadge = { ExperimentalBadge() }"))
    check("C3 subteks belum tuntas tetap satu baris",
        mainSrc.contains("Belum tuntas — sebagian jalur belum terbukti di perangkat."))
    val connStart = mainSrc.indexOf("SectionCard(\"Connection\"")
    val connBadge = mainSrc.indexOf("ExperimentalBadge()", connStart)
    val connSub = mainSrc.indexOf("Belum tuntas", connStart)
    check("C4 urutan Connection: badge badan kartu sebelum subteks (DIBALIK v1.4.6)",
        connStart >= 0 && connBadge > connStart && connSub > connBadge)

    // --- D: kredit About ---
    val aboutStart = mainSrc.indexOf("private fun AboutScreen(")
    val settingsIdx = mainSrc.indexOf("SectionCard(\"Settings\")", aboutStart)
    val builtIdx = mainSrc.indexOf("Built by @Evenimaycry7", aboutStart)
    check("D1 string persis Built by @Evenimaycry7 ada", builtIdx >= 0)
    check("D2 kredit di dalam kartu About (sebelum Settings)",
        aboutStart >= 0 && builtIdx > aboutStart && builtIdx < settingsIdx)
    // v1.4.8 DIBALIK (pass tipografi M3 04:45): kredit tidak
    // lagi memakai override FontWeight.SemiBold — kini murni
    // peran type scale (titleSmall). Sifat yang dipin (kredit
    // digambar menonjol sebagai Text) tidak berubah.
    check("D3 kredit digambar sebagai Text berperan titleSmall (DIBALIK v1.4.8)",
        mainSrc.substring(maxOf(0, builtIdx - 200), minOf(mainSrc.length, builtIdx + 200))
            .contains("MaterialTheme.typography.titleSmall"))

    // --- E: frasa terlarang ---
    val terlarang = listOf("gaya Penumbra", "baca-saja", "Baca-Saja", "setara AUP")
    check("E1 frasa terlarang nol di MainActivity", terlarang.none { mainSrc.contains(it) })

    // --- F: daftar Flasher pola ListItem (poin 3) ---
    val rowStart = mainSrc.indexOf("private fun FlashFileRow(")
    val rowEnd = mainSrc.indexOf("private fun ExperimentalBadge(", rowStart) // v1.4.10: definisi berparameter compact
    val row = if (rowStart >= 0 && rowEnd > rowStart) mainSrc.substring(rowStart, rowEnd) else ""
    check("F1 FlashFileRow ketemu & memakai ListItem M3", row.contains("ListItem(") && row.contains("ListItemDefaults.colors"))
    check("F2 FlashFileRow headline+supporting, tanpa Monospace",
        row.contains("headlineContent") && row.contains("supportingContent") && !row.contains("Monospace"))
    check("F3 FlashFileRow adaptif fillMaxWidth + ellipsis headline",
        row.contains("Modifier.fillMaxWidth()") && row.contains("TextOverflow.Ellipsis"))
    check("F4 FlashFileRow dipakai daftar Scatter+Grup+Upgrade (>= 9 kemunculan)",
        mainSrc.split("FlashFileRow(").size - 1 >= 9)
    check("F5 label ringkasan lama yang bertabrakan hilang",
        !mainSrc.contains("\"Langkah flash / total data\""))
    check("F6 format ringkasan Scatter berpemisah sendiri (flash • total)",
        mainSrc.contains("flash • total \${formatSize(plan.totalBytes)}"))
    check("F7 headline Scatter baru Langkah flash", mainSrc.contains("headline = \"Langkah flash\""))

    // --- G: suara (poin 4) ---
    val sfxSrc = File(args[2]).readText()
    // v1.4.5 DIBALIK (perintah user 19:48 — tap v1.4.4 SENYAP di
    // perangkat): jalur putar ditulis ulang — stream MEDIA +
    // volume penuh 1,0 lewat helper play() ber-load-guard.
    // v1.4.6 DIBALIK TOTAL (perintah user 2 Des 20:32 "suara klik
    // ketuknya hapus aja"): TAP DIHAPUS — Sfx hanya success/error;
    // pin keberadaan tap diganti pin KETIDAKADAAN tap.
    check("G1 Sfx TANPA jalur tap sama sekali (DIBALIK v1.4.6)", !sfxSrc.contains("R.raw.tap") && !sfxSrc.contains("fun tap") && !sfxSrc.contains("tapId"))
    check("G2 success/error 0,9 di stream media (tetap)", sfxSrc.contains("play(successId, 0.9f)") && sfxSrc.contains("play(errorId, 0.9f)") && sfxSrc.contains(".setUsage(AudioAttributes.USAGE_MEDIA)"))
    check("G6 load-guard success/error tetap: OnLoadCompleteListener + pending (DIBALIK v1.4.6 — tanpa coreLoaded/tap)", sfxSrc.contains("setOnLoadCompleteListener") && sfxSrc.contains("pendingVol") && !sfxSrc.contains("fun coreLoaded()"))
    check("G3 aset tap.ogg TIDAK ADA (DIBALIK v1.4.6)", !File(args[3]).exists())
    check("G4 Sfx tanpa pop/boing prosedural v1.4.5 (DIBALIK v1.4.6)", !sfxSrc.contains("R.raw.pop") && !sfxSrc.contains("R.raw.boing") && !sfxSrc.contains("fun pop") && !sfxSrc.contains("fun boing"))
    check("G5 Sfx tetap satu pintu SoundPool + success/error", sfxSrc.contains("SoundPool") && sfxSrc.contains("R.raw.success") && sfxSrc.contains("R.raw.error"))

    // --- H: adaptif semua DPI (poin 5) ---
    val fixedWidths = Regex("""\.width\((\d+)\.dp\)""").findAll(mainSrc).map { it.groupValues[1].toInt() }.toList()
    check("H1 nol lebar tetap > 320dp di MainActivity", fixedWidths.none { it > 320 })
    check("H2 font daftar pakai sp (tipografi M3 di FlashFileRow)",
        row.contains("MaterialTheme.typography.bodyMedium") && row.contains("MaterialTheme.typography.bodySmall"))

    // --- I: panel log kontras tegas (poin 6) ---
    val logStart = mainSrc.indexOf("private fun LogPanel(")
    val logEnd = mainSrc.indexOf("private fun GuardedCommandDialog", logStart)
    val logPanel = if (logStart >= 0 && logEnd > logStart) mainSrc.substring(logStart, logEnd) else ""
    check("I1 panel log ketemu", logPanel.isNotEmpty())
    check("I2 panel log surfaceContainerHighest", logPanel.contains("surfaceContainerHighest"))
    check("I3 panel log elevasi 3dp (melayang)", logPanel.contains("defaultElevation = 3.dp"))
    check("I4 header LOG kontras penuh onSurface", logPanel.contains("\"LOG\"") && logPanel.contains("color = MaterialTheme.colorScheme.onSurface"))

    // --- K: tangga lapisan kartu (poin 7) ---
    val outlinePin = "BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)"
    // v1.4.5 SENGAJA DIBALIK (vonis user 2 Des 19:38-19:40):
    // outline kartu alat v1.4.4 dinilai user AI slop — kartu alat
    // Beranda kini High TANPA outline sama sekali.
    // v1.4.6 DIBALIK KE BENTUK v1.4.3: kartu alat tonal
    // surfaceContainer polos TANPA outline (basis harfiah v1.4.3).
    check("K1 kartu alat surfaceContainer TANPA outline (basis v1.4.3, DIBALIK v1.4.6)", tools.contains("containerColor = MaterialTheme.colorScheme.surfaceContainer") && !tools.contains(outlinePin) && !tools.contains("BorderStroke"))
    val expStart = mainSrc.indexOf("private fun ExpandableSection(")
    val expEnd = mainSrc.indexOf("private fun LogPanel(", expStart)
    val expSeg = if (expStart >= 0 && expEnd > expStart) mainSrc.substring(expStart, expEnd) else ""
    // v1.4.5 SENGAJA DIBALIK (keputusan final user 19:45 +
    // kunci Device Info/History dicabut 19:53): ExpandableSection
    // kembali Container TANPA outline (era v1.4.2).
    check("K2 ExpandableSection Container TANPA outline (DIBALIK v1.4.5)", expSeg.contains("surfaceContainer)") && !expSeg.contains(outlinePin) && !expSeg.contains("BorderStroke"))
    val secStart = mainSrc.indexOf("private fun SectionCard(")
    val secEnd = mainSrc.indexOf("private fun EmptyState", secStart)
    val secSeg = if (secStart >= 0 && secEnd > secStart) mainSrc.substring(secStart, secEnd) else ""
    // v1.4.5 SENGAJA DIBALIK (keputusan final user 19:45):
    // wadah SectionCard kembali Low TANPA outline (era v1.4.2).
    check("K3 wadah SectionCard Low TANPA outline (DIBALIK v1.4.5)",
        secSeg.contains("containerColor = MaterialTheme.colorScheme.surfaceContainerLow") && !secSeg.contains(outlinePin))
    check("K4 tangga lengkap: Container < High < Highest hadir",
        mainSrc.contains("surfaceContainer)") && mainSrc.contains("surfaceContainerHigh") && mainSrc.contains("surfaceContainerHighest"))

    // --- L: warna teks dua tema (poin 8) ---
    check("L1 akses pasangan dua tema ada", mainSrc.contains("fun statusOkText()") && mainSrc.contains("fun statusBadText()") && mainSrc.contains("fun statusWarnText()"))
    check("L2 panel log memakai logLineColorThemed", logPanel.contains("logLineColorThemed(lastLine)") && logPanel.contains("logLineColorThemed(line)"))
    check("L3 panel log bebas warna status mentah latar-gelap", !logPanel.contains("StatusWarn") && !logPanel.contains("0xFFD8D8DC"))
    // v1.4.6 DIBALIK KE BENTUK v1.4.3: judul status Force memakai
    // token mentah StatusWarn seperti pohon v1.4.3 (pasangan dua
    // tema v1.4.4 poin 8 tidak ikut basis yang user tunjuk).
    check("L4 judul status Force: LISTENING kuning + BURSTING/WAITING biru primary (planning user v1.4.14, MENGGANTI pemetaan v1.4.3)", mainSrc.contains("SessionState.LISTENING -> StatusWarn") && mainSrc.contains("SessionState.BURSTING, SessionState.WAITING_FASTBOOT -> MaterialTheme.colorScheme.primary"))
    // v1.4.5 SENGAJA DIBALIK (perintah user 2 Des 19:42): stepper
    // Force DIBUANG dari UI (restorasi tampilan era v1.4.2) —
    // ForceStageStepper & label Stage tidak ada lagi di source.
    // v1.4.6 DIBALIK LAGI KE BENTUK v1.4.3 (user 2 Des 20:37):
    // stepper Force KEMBALI persis seperti screenshot acuan.
    check("L5 Force: stepper ADA lagi (basis v1.4.3, DIBALIK v1.4.6)", mainSrc.contains("ForceStageStepper") && mainSrc.contains("ForceStageLogic.STAGE_LABELS"))
    val modeStart = mainSrc.indexOf("private fun modeColor(")
    val modeSeg = if (modeStart >= 0) mainSrc.substring(modeStart, minOf(modeStart + 500, mainSrc.length)) else ""
    check("L6 modeColor bertema (tanpa A6A6A6)", modeSeg.contains("statusWarnText()") && !modeSeg.contains("0xFFA6A6A6"))

    // --- M: polish token (poin 9) ---
    // v1.4.5 SENGAJA DIBALIK (restorasi era v1.4.2): padding
    // ExpandableSection kembali 14/10 seperti era lama.
    check("M1 ExpandableSection padding 14/10 era lama (DIBALIK v1.4.5)", expSeg.contains("padding(horizontal = 14.dp, vertical = 10.dp)"))
    check("M2 panel log inset token MD", logPanel.contains("padding(horizontal = Spacing.MD, vertical = 6.dp)"))
    // v1.4.6 DIBALIK KE BENTUK v1.4.3: SectionCard/InfoRow/
    // EmptyState pohon v1.4.3 memakai ukuran literal (token
    // Spacing/typography v1.4.4 poin 9 tidak ikut basis user).
    // v1.4.8 DIBALIK LAGI (pass tipografi M3, perintah user
    // 04:45 "Improve material 3"): ukuran literal di ketiga
    // komponen ini diganti peran type scale resmi — judul
    // SectionCard titleMedium, label InfoRow bodyMedium, teks
    // EmptyState bodySmall. Padding & warna tidak berubah.
    check("M3 SectionCard padding literal 20dp + judul titleMedium (DIBALIK v1.4.8)", secSeg.contains("padding(20.dp)") && secSeg.contains("typography.titleMedium"))
    val infoRowStart = mainSrc.indexOf("private fun InfoRow(")
    val infoRowSeg = if (infoRowStart >= 0) mainSrc.substring(infoRowStart, minOf(infoRowStart + 600, mainSrc.length)) else ""
    check("M4 InfoRow label bodyMedium (DIBALIK v1.4.8)", infoRowSeg.contains("typography.bodyMedium"))
    val emptyStart = mainSrc.indexOf("private fun EmptyState(")
    val emptySeg = if (emptyStart >= 0) mainSrc.substring(emptyStart, minOf(emptyStart + 1100, mainSrc.length)) else ""
    check("M5 EmptyState bodySmall + onSurfaceVariant (DIBALIK v1.4.8)", emptySeg.contains("typography.bodySmall") && emptySeg.contains("onSurfaceVariant"))

    // --- J: versi ---
    val gradleSrc = File(args[1]).readText()
    check("J1 versionName 1.4.14", gradleSrc.contains("versionName = \"1.4.14\""))
    check("J2 versionCode 135", gradleSrc.contains("versionCode = 135"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
