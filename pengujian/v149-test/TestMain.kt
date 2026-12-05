import java.io.File

// Uji offline v1.4.8 — dua perbaikan sempit dari vonis user atas
// v1.4.7 (3 Des 04:39–04:42):
//   D: PEMBATAS TEGAS UBL <-> Lock BL di seksi Bootloader
//      (perintah 04:39): divider resmi M3 (HorizontalDivider,
//      token outlineVariant) + Spacer MD di kedua sisi + blok
//      Lock BL dibungkus Card tonal surfaceContainerHigh di
//      dalam kartu seksi surfaceContainer. Menggantikan aturan
//      lama v1.4.3 "pemisah hanya spasi/tonal tanpa garis".
//   B: ATURAN PUTAR BANNER (perintah 04:40, dilunakkan 04:42,
//      angka final 04:42): penanda bannerVideoCompleted hanya
//      ter-set oleh (a) satu putaran UTUH (onCompleted), atau
//      (b) BANNER_VIDEO_MAX_INTERRUPTIONS = 2 putaran terputus
//      (onInterrupted: dispose selagi muter, bukan selesai /
//      bukan error). bannerVideoStarted PERGI — itulah bug-nya
//      (ter-set saat video mulai, putaran terputus tak pernah
//      muter lagi). Error (onFailed) TIDAK menandai selesai.
//   M: PENYELARASAN MOTION M3 (perintah 04:59 "animasi smooth
//      gak kaku"): easing bersama = emphasized resmi M3
//      cubic-bezier(0.2, 0, 0, 1) menggantikan FastOutSlowIn
//      (M2); durasi transisi destinasi 250/150 & Expandable-
//      Section 250/200 masuk tangga durasi M3; crossfade banner
//      tetap 500; durasi komponen TERKUNCI (panel log 220, nav)
//      sengaja TIDAK diubah.
//   G: LOGO ORIGAMI (perintah final user 04:55, menggantikan
//      gagak & kucing): ikon launcher = gambar burung origami
//      apa adanya — latar putih, foreground xxxhdpi 432 px
//      dengan sudut putih & burung gelap di tengah; legacy
//      192 px. Label launcher tetap "AIO".
//   L: NAMA LAUNCHER (perintah 04:52): android:label aplikasi
//      = "AIO" saja; nama di DALAM aplikasi tetap "AIO P661N
//      Rescue" persis (judul Beranda dll.) — nol perubahan
//      string in-app.
//   T: PASS KESESUAIAN MATERIAL 3 (perintah 04:45 "Improve
//      material 3"): tangga tipografi — NOL literal fontSize /
//      fontWeight tersisa di MainActivity (195 panggilan Text
//      dipetakan ke peran type scale resmi); tangga bentuk —
//      literal RoundedCornerShape di MainActivity tersisa SATU
//      (radius 18 dp nav melayang = custom terkunci keputusan
//      user, dicatat di tabel audit STATUS); klip lingkaran
//      StatusChip memakai token CircleShape.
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
    val bannerSrc = File(pkgDir, "ui/BannerVideo.kt").readText()

    // --- D: pembatas UBL <-> Lock BL ---
    val secStart = mainSrc.indexOf("ExpandableSection(\"Bootloader (UBL & Lock BL)\"")
    val secEnd = mainSrc.indexOf("ExpandableSection(\"Erase Partition\"", secStart)
    val sec = if (secStart >= 0 && secEnd > secStart) mainSrc.substring(secStart, secEnd) else ""
    val iUblBtn = sec.indexOf("Text(\"Unlock Bootloader (UBL)\")")
    val iDiv = sec.indexOf("HorizontalDivider(")
    // NB: kata surfaceContainerHigh juga muncul di KOMENTAR di
    // atas divider — yang dipin adalah pemakaian Card-nya.
    val iCard = sec.indexOf("containerColor = MaterialTheme.colorScheme.surfaceContainerHigh")
    val iLockTitle = sec.indexOf("Text(\"Lock BL\"")
    val iExec = sec.indexOf("Text(\"Execute Lock BL (flashing lock)\")")
    check("D1 divider M3 di antara tombol UBL dan judul Lock BL",
        iUblBtn >= 0 && iDiv > iUblBtn && iLockTitle > iDiv)
    check("D2 divider memakai token outlineVariant",
        sec.contains("HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)"))
    check("D3 Spacer MD di KEDUA sisi divider",
        sec.contains("Spacer(Modifier.height(Spacing.MD))\n        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)\n        Spacer(Modifier.height(Spacing.MD))"))
    check("D4 blok Lock BL dibungkus wadah tonal surfaceContainerHigh (sesudah divider, sebelum judul)",
        iCard > iDiv && iLockTitle > iCard)
    check("D5 tombol Execute Lock BL tetap DI DALAM wadah tonal Lock BL",
        iExec > iCard && iCard >= 0)

    // --- B: aturan putar banner ---
    check("B1 penanda bannerVideoCompleted ada; bannerVideoStarted PERGI (bug v1.4.6/47)",
        mainSrc.contains("bannerVideoCompleted") && !mainSrc.contains("bannerVideoStarted"))
    check("B2 batas putaran terputus = 2 (angka final user 04:42)",
        mainSrc.contains("BANNER_VIDEO_MAX_INTERRUPTIONS = 2"))
    check("B3 handler terputus menaikkan hitungan & menandai selesai pada ambang",
        mainSrc.contains("bannerVideoInterruptions += 1") &&
            mainSrc.contains("bannerVideoInterruptions >= BANNER_VIDEO_MAX_INTERRUPTIONS"))
    check("B4 BannerVideo membedakan TIGA jalur: onCompleted + onFailed + onInterrupted",
        bannerSrc.contains("onCompleted: () -> Unit") &&
            bannerSrc.contains("onFailed: () -> Unit") &&
            bannerSrc.contains("onInterrupted: () -> Unit"))
    check("B5 listener penyelesaian -> onCompleted; listener error -> onFailed (bukan sebaliknya)",
        bannerSrc.contains("setOnCompletionListener { completed = true; onCompleted() }") &&
            bannerSrc.contains("setOnErrorListener { _, _, _ -> failed = true; onFailed(); true }"))
    check("B6 onInterrupted hanya bila SEDANG muter (started && !completed && !failed)",
        bannerSrc.contains("if (started && !completed && !failed) onInterrupted()"))
    check("B7 HomeScreen: lapisan video awal dari !bannerVideoCompleted + onInterrupted ter-wire",
        mainSrc.contains("mutableStateOf(!bannerVideoCompleted)") &&
            mainSrc.contains("onInterrupted = onBannerVideoInterrupted"))

    // --- M: penyelarasan motion Material 3 ---
    check("M1 easing bersama = emphasized M3 cubic-bezier(0.2, 0, 0, 1); FastOutSlowIn tak lagi dipakai kode",
        mainSrc.contains("CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)") && !mainSrc.contains("Easing = FastOutSlowInEasing"))
    check("M2 transisi destinasi di tangga durasi M3 (masuk 250, keluar 150)",
        mainSrc.contains("fadeIn(tween(250, easing = Anim.Ease))") &&
            mainSrc.contains("fadeOut(tween(150, easing = Anim.Ease))"))
    check("M3 ExpandableSection di tangga durasi M3 (expand 250, shrink 200)",
        mainSrc.contains("expandVertically(tween(250, easing = Anim.Ease))") &&
            mainSrc.contains("shrinkVertically(tween(200, easing = Anim.Ease))"))
    check("M4 crossfade banner tetap 500 ms (tangga long M3)",
        mainSrc.contains("tween(500, easing = Anim.Ease)"))
    check("M5 durasi panel log TERKUNCI tidak diubah (tween tinggi 220 tetap)",
        mainSrc.contains("tween(220, easing = Anim.Ease)"))

    // --- G: logo origami ---
    val fgFile = File(srcMain, "res/mipmap-xxxhdpi/ic_launcher_foreground.png")
    val fgImg = if (fgFile.exists()) javax.imageio.ImageIO.read(fgFile) else null
    check("G1 foreground origami xxxhdpi 432x432, sudut PUTIH (gambar apa adanya)",
        fgImg != null && fgImg.width == 432 && fgImg.height == 432 &&
            (fgImg.getRGB(2, 2) and 0xFFFFFF) == 0xFFFFFF)
    var darkNearCenter = false
    if (fgImg != null) {
        var y = 150
        while (y < 282 && !darkNearCenter) {
            var x = 150
            while (x < 282) {
                val rgb = fgImg.getRGB(x, y)
                val lum = ((rgb shr 16 and 0xFF) + (rgb shr 8 and 0xFF) + (rgb and 0xFF)) / 3
                if (lum < 100) { darkNearCenter = true; break }
                x += 6
            }
            y += 6
        }
    }
    check("G2 burung gelap hadir di tengah foreground (bukan kanvas kosong)", darkNearCenter)
    val legFile = File(srcMain, "res/mipmap-xxxhdpi/ic_launcher.png")
    val legImg = if (legFile.exists()) javax.imageio.ImageIO.read(legFile) else null
    check("G3 legacy ic_launcher xxxhdpi 192x192 ada", legImg != null && legImg.width == 192 && legImg.height == 192)

    // --- L: nama launcher vs nama in-app ---
    val manifestSrc = File(srcMain, "AndroidManifest.xml").readText()
    check("L1 android:label launcher = \"AIO\" saja",
        manifestSrc.contains("android:label=\"AIO\"") && !manifestSrc.contains("android:label=\"AIO P661N\""))
    check("L2 nama in-app tetap \"AIO P661N Rescue\"",
        mainSrc.contains("\"AIO P661N Rescue\""))

    // --- T: kesesuaian Material 3 ---
    // DIBALIK v1.4.10 atas vonis user 3 Des 06:09 ("font nya jelek
    // yg di forcefasboot"): tipografi layar Force Fastboot kembali
    // ke nilai literal v1.4.3 — literal fontSize/fontWeight kini
    // ADA dan jumlahnya terpin persis (8 fontSize + 5 fontWeight,
    // semuanya wilayah Force: 7+4 di ForceScreen/ForceStageStepper
    // + 1 fontWeight judul TopAppBar cabang Force). Di luar Force
    // tangga type scale v1.4.8 tetap berlaku (dipin v150-test).
    val fsUses = mainSrc.split("fontSize = ").size - 1
    val fwUses = mainSrc.split("fontWeight = ").size - 1
    check("T1 literal fontSize terpin persis 8 (DIBALIK v1.4.10: restorasi Force v1.4.3; aktual $fsUses)",
        fsUses == 8)
    check("T2 literal fontWeight terpin persis 5 (DIBALIK v1.4.10: restorasi Force v1.4.3; aktual $fwUses)",
        fwUses == 5)
    val rcUses = mainSrc.split("RoundedCornerShape(").size - 1
    check("T3 literal RoundedCornerShape tersisa 1 (nav terkunci 18 dp; aktual $rcUses)",
        rcUses == 1 && mainSrc.contains("RoundedCornerShape(18.dp)"))
    check("T4 StatusChip memakai token CircleShape",
        mainSrc.contains("clip(CircleShape)"))
    val typeUses = mainSrc.split("MaterialTheme.typography.").size - 1
    check("T5 peran typography dipakai luas di MainActivity (>= 150 situs, aktual $typeUses)",
        typeUses >= 150)

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
