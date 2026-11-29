// ============================================================
// v1.3.6 — PENGUNGKAPAN PERUBAHAN PIN di harness ini:
//  (E bahasa) rename produksi diikuti pin: Koneksi BROM->
//    Connection, Kirim Download Agent->Send DA, Sesi DA->DA
//    Session, Tes BROM Read-Only->Read-Only Test, Linecode
//    Tahap->Stage, Info perangkat (getvar)->Device Info
//    (getvar), Hapus partisi->Erase Partition, Lanjutan->
//    Advanced, label destinasi Beranda/Tentang->Home/About,
//    tombol Bagikan->Share, Pakai DA terakhir->Use Last DA.
//  (I navigasi) tombol nav 64dp/22dp -> 52dp/18dp.
//  (C teks) paragraf bukti pindah ke InfoHint Connection.
//  (C catatan) pin catatan T3b + versi: lihat blok di tempatnya.
//  Substansi semua pin TIDAK berubah.
// ============================================================
// Harness v1.3.4 — semua ikatan v1.3.3 (seksi A–F di bawah,
// dengan pensiun pencarian/deep-link yang DIUNGKAPKAN di A/B/D/E)
// TETAP, ditambah seksi G: SELAMAT DARI PANEL AI (nav dua tombol,
// sapuan lembut 20 dp + Divider pergi, Hubungkan BROM tonal
// statis, Bagikan log manual ter-mask, DA terakhir diingat,
// EmptyState bersama, audit komposisi malas P4).
// Menguji:
//  A. Keputusan Back murni (AppNavLogic.backAction): tabel
//     lengkap destinasi x alat-terbuka x log-terbuka — Back
//     meniru panah TopAppBar (alat -> Beranda), melipat panel
//     log lebih dulu, dan EXIT hanya di akar Beranda.
//  B. Deep link pencarian: setiap FeatureEntry.section sah di
//     SECTIONS alatnya (atau null = akar alat); sectionFor
//     menurunkan id basi menjadi null (tanpa jalan buntu);
//     setiap id kanonik benar-benar berjangkar di MainActivity
//     (sectionRequester("<id>")).
//  C. Bawaan tema: tanpa pilihan tersimpan -> GELAP; pilihan
//     eksplisit tetap dihormati (roundtrip).
//  D. Ikatan source (SRC): BackHandler terpasang & memakai
//     backAction; InfoHint bersama ada (ModalBottomSheet, ikon
//     Info, tint netral onSurfaceVariant) dan dipakai seksi
//     berpenjelasan; pill nav terpisah (margin bawah 18 dp,
//     bayangan 6 dp); paragraf panjang hasil diet sudah pergi;
//     catatan jujur T3b (frasa pin v130) tetap ada; versi
//     1.3.1/111.
//
// Argumen: [0]=MainActivity.kt [1]=build.gradle.kts
import com.khajat.p661nrescue.usb.AppNavLogic
import java.io.File

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS: $name") }
    else { fail++; println("FAIL: $name ${if (extra.isNotEmpty()) "($extra)" else ""}") }
}

fun main(args: Array<String>) {
    val dest = AppNavLogic.Destination.values()
    val ba = AppNavLogic.BackAction.values()

    // ---------- A. Keputusan Back (tabel lengkap) ----------
    // Log terbuka selalu dilipat dulu, di destinasi & keadaan apa pun.
    for (d in dest) for (tool in listOf(false, true)) {
        check(
            "back: log terbuka -> COLLAPSE_LOG ($d, tool=$tool)",
            AppNavLogic.backAction(d, tool, true) == AppNavLogic.BackAction.COLLAPSE_LOG,
        )
    }
    // Alat terbuka (log tertutup) -> tutup alat, dari destinasi mana pun.
    for (d in dest) {
        check(
            "back: alat terbuka -> CLOSE_TOOL ($d)",
            AppNavLogic.backAction(d, true, false) == AppNavLogic.BackAction.CLOSE_TOOL,
        )
    }
    // Destinasi atas tanpa alat -> Beranda.
    // v1.3.4 (DIUNGKAPKAN): destinasi Cari DIHAPUS atas perintah
    // user — cek Back untuk Cari pensiun; diganti cek jumlah
    // destinasi (tepat 2: Beranda + Tentang).
    check(
        "nav: tepat 2 destinasi (Cari pensiun di v1.3.4)",
        dest.size == 2 && dest.none { it.name == "CARI" },
        dest.map { it.name }.toString(),
    )
    check(
        "back: Tentang polos -> GO_BERANDA",
        AppNavLogic.backAction(AppNavLogic.Destination.TENTANG, false, false) == AppNavLogic.BackAction.GO_BERANDA,
    )
    // Akar Beranda -> EXIT (diserahkan ke sistem).
    check(
        "back: akar Beranda -> EXIT",
        AppNavLogic.backAction(AppNavLogic.Destination.BERANDA, false, false) == AppNavLogic.BackAction.EXIT,
    )
    check("back: tepat 4 aksi", ba.size == 4, ba.map { it.name }.toString())

    // ---------- B. Deep link pencarian — PENSIUN di v1.3.4 ----------
    // (DIUNGKAPKAN: seluruh seksi ini — 7 cek indeks fitur +
    // sectionFor — menguji fitur pencarian destinasi Cari.
    // Fiturnya dihapus atas perintah user 29 Nov 2026 sesudah
    // debat panel AI; asersinya pensiun bersama fiturnya. Bukti
    // kepergian mesinnya dicek di seksi D.)

    // ---------- C. Bawaan tema GELAP ----------
    check(
        "tema: tanpa stored -> GELAP (bawaan v1.3.1)",
        AppNavLogic.themeModeFromStored(null) == AppNavLogic.ThemeMode.GELAP,
    )
    check(
        "tema: stored tidak dikenal -> GELAP (dianggap belum memilih)",
        AppNavLogic.themeModeFromStored("ungu") == AppNavLogic.ThemeMode.GELAP,
    )
    check(
        "tema: pilihan eksplisit tetap dihormati (roundtrip)",
        AppNavLogic.ThemeMode.values().all { AppNavLogic.themeModeFromStored(it.stored) == it },
    )

    // ---------- D. Ikatan source ----------
    val mainSrc = File(args[0]).readText()
    val gradleSrc = File(args[1]).readText()
    check("src: BackHandler terpasang di AioApp", mainSrc.contains("BackHandler("))
    check(
        "src: BackHandler memakai keputusan murni AppNavLogic.backAction",
        mainSrc.contains("AppNavLogic.backAction(destination, openTool != null, logExpanded)"),
    )
    check(
        "src: BackHandler nonaktif di EXIT (Back keluar hanya di akar)",
        mainSrc.contains("backAction != AppNavLogic.BackAction.EXIT"),
    )
    // v1.3.4 (DIUNGKAPKAN): dua cek jangkar deep link di sini
    // (missingAnchors + konsumsi requestedSection) PENSIUN
    // bersama fitur pencarian; diganti cek bahwa mesin deep
    // link & layar Cari benar-benar sudah pergi dari source.
    check(
        "src: mesin deep link pensiun (tidak ada sectionRequester/SearchScreen/CARI)",
        !mainSrc.contains("sectionRequester(") && !mainSrc.contains("SearchScreen") &&
            !mainSrc.contains("Destination.CARI"),
    )
    check("src: InfoHint bersama ada", mainSrc.contains("private fun InfoHint("))
    check("src: InfoHint membuka ModalBottomSheet", mainSrc.contains("ModalBottomSheet("))
    check(
        "src: InfoHint ikon Info tint netral onSurfaceVariant",
        mainSrc.contains("Icons.Filled.Info") &&
            mainSrc.contains("tint = MaterialTheme.colorScheme.onSurfaceVariant"),
    )
    check(
        "src: tombol info terpasang di seksi berpenjelasan (>= 6 infoText)",
        mainSrc.split("infoText = ").size - 1 >= 6,
        "${mainSrc.split("infoText = ").size - 1}",
    )
    check(
        "src: pill nav terpisah — margin bawah 18 dp",
        mainSrc.contains("padding(top = 8.dp, bottom = 18.dp)"),
    )
    check(
        "src: pill nav terpisah — bayangan 6 dp",
        mainSrc.contains("shadowElevation = 6.dp"),
    )
    // Diet: paragraf panjang lama harus sudah pergi dari layar.
    val gone = listOf(
        "Tiga metode di bawah tujuannya sama",
        "baru jalankan dari layar rencana",
        "Full flash stok pakai cara manual grup P661N (catatan Rose + varian Neko)",
        "Percakapan Sesi DA (Tahap 3a) masih menunggu bukti perangkat terakhir",
        "Anak tangga sesudah Linecode Tahap 2 di tangga tab ini",
        "Dynamic color (Material You) aktif otomatis di Android 12+; di perangkat lama",
        "Colok target yang bootloop lewat OTG. FASTBOOT ditembakkan ke preloader",
    )
    check(
        "src: paragraf panjang hasil diet sudah tidak ada di layar",
        gone.none { mainSrc.contains(it) },
        gone.filter { mainSrc.contains(it) }.toString(),
    )
    check(
        // v1.3.6 (C — pengungkapan perubahan pin): blok Catatan
        // DIHAPUS dari layar kerja atas perintah user; pengungkapan
        // yang sama kini hidup di InfoHint DA Session dengan redaksi
        // teknis baru. Pin mengikuti lokasi + redaksi barunya —
        // substansi (pengungkapan wajib ada di aplikasi) tidak berubah.
        "src: catatan jujur T3b tetap ada (pin v130, pindah ke InfoHint v1.3.6)",
        mainSrc.contains("SENGAJA belum terhubung ke tombol"),
    )
    check(
        "src: penanda fungsional warisan utuh",
        mainSrc.contains("classicDaVerdict") && mainSrc.contains("shouldAutoRunDaChain") &&
            mainSrc.contains("invalidateStaleDaSession") && mainSrc.contains("GuardedCommandDialog"),
    )
    check(
        // Pin versi DIPERBARUI mengikuti rilis (1.3.2/112 ->
        // 1.3.4/114 -> 1.3.5/115), pola yang sama seperti transisi sebelumnya.
        "src: versi 1.3.10 / versionCode 120",
        gradleSrc.contains("versionName = \"1.3.10\"") && gradleSrc.contains("versionCode = 120"),
    )


    // ---------- E. v1.3.2: nav berdiri sendiri + penyederhanaan ----------
    val navRegion = mainSrc.substring(
        mainSrc.indexOf("private fun FloatingNav("),
        mainSrc.indexOf("private fun LogPanel("),
    )
    check(
        "src: nav = tombol berdiri sendiri (NavButton ada, pill bersama 300 dp pergi)",
        mainSrc.contains("private fun NavButton(") && !mainSrc.contains("Modifier.width(300.dp)"),
    )
    check(
        "src: nav charcoal spec #27252B (gelap) + padanan tonal terang #2E3135",
        mainSrc.contains("Color(0xFF27252B)") && mainSrc.contains("Color(0xFF2E3135)"),
    )
    check(
        "src: ikon nav outline (nonaktif) + filled (aktif)",
        mainSrc.contains("Icons.Outlined.Home") &&
            mainSrc.contains("Icons.Outlined.Person") && mainSrc.contains("Icons.Filled.Home") &&
            mainSrc.contains("Icons.Filled.Person") && !mainSrc.contains("Icons.Outlined.Search") &&
            !mainSrc.contains("Icons.Filled.Search"),
    )
    check(
        "src: ikon nav putih, tombol 52 dp, radius 18 dp, jarak antar tombol 16 dp",
        mainSrc.contains("tint = Color.White") && mainSrc.contains("Modifier.size(52.dp)") &&
            mainSrc.contains("RoundedCornerShape(18.dp)") && mainSrc.contains("Arrangement.spacedBy(16.dp)"),
    )
    check(
        "src: komponen nav tanpa label teks & tanpa indikator secondaryContainer",
        !navRegion.contains("secondaryContainer") && !navRegion.contains("Text("),
    )
    check(
        "src: Beranda ringkas — tile ringkasan duplikat chip banner pergi",
        !mainSrc.contains("SummaryTile") && !mainSrc.contains("Status OTG"),
    )
    check(
        "src: Beranda — Info perangkat & Riwayat terlipat (ExpandableSection)",
        mainSrc.contains("ExpandableSection(\"Device Info\"") &&
            mainSrc.contains("ExpandableSection(\"History\""),
    )
    check(
        "src: Beranda — kartu Alat tampil sebelum Info perangkat",
        mainSrc.indexOf("SectionCard(\"Tools\")") in 1 until mainSrc.indexOf("ExpandableSection(\"Device Info\""),
    )
    check(
        "src: BROM — kartu 'Status jalur ini' dilebur ke Koneksi (teks status tetap tampil)",
        !mainSrc.contains("SectionCard(\"Status jalur ini\")") &&
            mainSrc.contains("Terbukti di P661N (firmware V660): Read-Only Test"),
    )
    check(
        // DIPERBARUI di v1.3.3 (diungkapkan): Tes Read-Only berubah
        // dari SectionCard penuh menjadi ExpandableSection terlipat
        // di grup Lanjutan (penyederhanaan menu dalam v1.3.3).
        // Semantik urutan TIDAK berubah: Kirim DA tetap tampil
        // sebelum entri Tes Read-Only.
        "src: BROM — Kirim DA tampil sebelum Tes Read-Only (aksi utama di depan)",
        mainSrc.indexOf("SectionCard(\"Send DA\"") in 1 until mainSrc.indexOf("ExpandableSection(\"Read-Only Test\""),
    )
    check(
        "src: BROM — grup Lanjutan: label + Tahap 1/Tahap 2/Cek DA terlipat",
        mainSrc.contains("\"Advanced\"") && mainSrc.contains("ExpandableSection(\"Linecode Stage 1") &&
            mainSrc.contains("ExpandableSection(\"Linecode Stage 2") &&
            mainSrc.contains("ExpandableSection(\"Check DA & Auth\""),
    )
    check(
        // v1.3.4 (DIUNGKAPKAN): cek cabang advOpen deep link di
        // sini PENSIUN bersama fitur pencarian; akordeon Lanjutan
        // kini dibuka manual (state advOpen tetap hidup lewat
        // onToggle tiap entri).
        "src: BROM — akordeon Lanjutan manual (advOpen via onToggle, tanpa deep link)",
        mainSrc.contains("advOpen = if (advOpen == \"tes\") null else \"tes\"") &&
            !mainSrc.contains("advOpen = target"),
    )

    // ---------- F. v1.3.3: polish gerak + menu dalam ----------
    check(
        "src: konstanta gerak bersama Anim (easing + 3 spring)",
        mainSrc.contains("private object Anim") && mainSrc.contains("FastOutSlowInEasing") &&
            mainSrc.contains("spring(dampingRatio = 0.55f, stiffness = 900f)") &&
            mainSrc.contains("spring(dampingRatio = 0.5f, stiffness = 620f)") &&
            mainSrc.contains("spring(dampingRatio = 0.7f, stiffness = 800f)"),
    )
    check(
        "src: TIDAK ada animasi tak berujung / terus-menerus",
        !mainSrc.contains("rememberInfiniteTransition") && !mainSrc.contains("infiniteRepeatable"),
    )
    check(
        "src: nav — umpan balik tekan (pressed state + skala 0,90 + graphicsLayer)",
        navRegion.contains("collectIsPressedAsState") && navRegion.contains("0.90f") &&
            navRegion.contains("graphicsLayer"),
    )
    check(
        "src: nav — ikon filled/outline ber-crossfade alpha (bukan tukar mendadak)",
        navRegion.contains(".alpha(1f - fillMix)") && navRegion.contains(".alpha(fillMix)") &&
            !navRegion.contains("if (selected) filled else outlined"),
    )
    check(
        "src: nav — skala ikon aktif tetap 1,12 (spring Pop)",
        navRegion.contains("1.12f") && navRegion.contains("Anim.Pop"),
    )
    check(
        "src: transisi destinasi fade + geser vertikal tipis dua arah",
        mainSrc.contains("slideInVertically") && mainSrc.contains("slideOutVertically"),
    )
    check(
        "src: ExpandableSection — tinggi halus + chevron berputar",
        mainSrc.contains("expandVertically") && mainSrc.contains("shrinkVertically") &&
            mainSrc.contains("rotationZ = chevronTurn"),
    )
    check(
        "src: LogPanel — tween tinggi 220 ms easing bersama + chevron berputar",
        mainSrc.contains("tween(220, easing = Anim.Ease)") &&
            mainSrc.contains("rotationZ = logChevronTurn"),
    )
    check(
        "src: pressShrink bersama terpasang di kartu alat (0,97); hasil Cari pensiun v1.3.4",
        mainSrc.contains("private fun Modifier.pressShrink(") &&
            mainSrc.contains("pressShrink(toolInteraction, 0.97f)") &&
            !mainSrc.contains("resultInteraction"),
    )
    val idxKoneksi = mainSrc.indexOf("SectionCard(\"Connection\"")
    val idxKirimDa = mainSrc.indexOf("SectionCard(\"Send DA\"")
    val idxSesiDa = mainSrc.indexOf("SectionCard(\"DA Session")
    val idxTes = mainSrc.indexOf("ExpandableSection(\"Read-Only Test\"")
    val idxTahap1 = mainSrc.indexOf("ExpandableSection(\"Linecode Stage 1")
    check(
        "src: BROM — alur depan berurutan Koneksi < Kirim DA < Sesi DA < Tes < Tahap 1",
        idxKoneksi in 1 until idxKirimDa && idxKirimDa in 1 until idxSesiDa &&
            idxSesiDa in 1 until idxTes && idxTes in 1 until idxTahap1,
    )
    check(
        "src: BROM — entri Tes duduk di bawah label Lanjutan BROM (label terakhir di berkas)",
        mainSrc.lastIndexOf("\"Advanced\"") in 1 until mainSrc.indexOf("ExpandableSection(\"Read-Only Test\""),
    )
    check(
        "src: Flasher — dump getvar terlipat (Info perangkat (getvar))",
        mainSrc.contains("ExpandableSection(\"Device Info (getvar)\""),
    )
    check(
        "src: label Lanjutan kini di dua alat (BROM + Flasher)",
        mainSrc.split("\"Advanced\"").size - 1 >= 2,
        "${mainSrc.split("\"Advanced\"").size - 1}",
    )
    check(
        "src: hierarki tombol — langkah sesi BROM turun ke FilledTonalButton",
        mainSrc.contains("FilledTonalButton(") &&
            mainSrc.split("FilledTonalButton(").size - 1 >= 6,
        "${mainSrc.split("FilledTonalButton(").size - 1}",
    )
    check(
        "src: hierarki tombol — aksi bahaya TETAP fill error (Kirim DA + Tahap 2)",
        mainSrc.split("containerColor = MaterialTheme.colorScheme.error").size - 1 >= 3,
        "${mainSrc.split("containerColor = MaterialTheme.colorScheme.error").size - 1}",
    )
    val idxBootloader = mainSrc.indexOf("ExpandableSection(\"Bootloader")
    val idxHapus = mainSrc.indexOf("ExpandableSection(\"Erase Partition\"")
    val idxLanjutanFlasher = mainSrc.indexOf("\"Advanced\"", idxBootloader)
    check(
        "src: Flasher — label Lanjutan di antara Bootloader dan Hapus partisi",
        idxLanjutanFlasher in idxBootloader until idxHapus,
    )


    // ---------- G. v1.3.4: yang selamat dari panel AI ----------
    check(
        "nav: label destinasi tepat Home/About",
        dest.map { it.label } == listOf("Home", "About"),
        dest.map { it.label }.toString(),
    )
    check(
        "src: nav dua tombol — wilayah nav tanpa CARI/Search",
        !navRegion.contains("CARI") && !navRegion.contains("Search"),
    )
    check(
        "src: radius kartu disatukan 20 dp (16 dp pergi)",
        !mainSrc.contains("RoundedCornerShape(16.dp)") && mainSrc.contains("RoundedCornerShape(20.dp)"),
    )
    check(
        "src: Divider keras pergi (pemisah = spasi/tonal)",
        !mainSrc.contains("Divider("),
    )
    check(
        "src: BROM Hubungkan tonal statis (P7) — bukan Button fill primary",
        mainSrc.contains("FilledTonalButton(onClick = { connect() }, modifier = Modifier.fillMaxWidth())") &&
            !mainSrc.contains("\n            Button(onClick = { connect() }"),
    )
    check(
        "src: Bagikan log manual (P8 selamat) — ACTION_SEND + isi ter-mask buildExport",
        mainSrc.contains("Text(\"Share\"") && mainSrc.contains("Intent.ACTION_SEND") &&
            mainSrc.split("LogMaskLogic.buildExport").size - 1 >= 2,
        "${mainSrc.split("LogMaskLogic.buildExport").size - 1}",
    )
    check(
        "src: DA terakhir diingat (recent_da) + tombol satu ketuk pakai lagi",
        mainSrc.contains("\"recent_da\"") && mainSrc.contains("Use Last DA: "),
    )
    check(
        "src: EmptyState bersama terpasang (getvar kosong)",
        mainSrc.contains("private fun EmptyState(") &&
            mainSrc.contains("EmptyState(\"Belum ada data getvar"),
    )
    check(
        "src: audit P4 — seksi terlipat AnimatedVisibility + log LazyColumn",
        mainSrc.contains("AnimatedVisibility(") && mainSrc.contains("LazyColumn("),
    )

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
