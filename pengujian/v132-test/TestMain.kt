// ============================================================
// v1.3.6 — PENGUNGKAPAN PERUBAHAN PIN di harness ini:
//  (E bahasa) judul seksi Indonesia -> Inggris polos mengikuti
//    rename produksi: Info perangkat->Device Info, Riwayat->
//    History, Alat->Tools, Kirim Download Agent->Send DA,
//    Tes BROM Read-Only->Read-Only Test, Linecode Tahap->Stage,
//    Cek DA->Check DA, label Lanjutan->Advanced.
//  (I navigasi) tombol nav 64dp/22dp -> 52dp/18dp.
//  (C teks) paragraf bukti "Terbukti di P661N (firmware V660): Read-Only Test"
//    pindah dari teks tampak ke InfoHint Connection dengan
//    redaksi teknis baru; pin mengikuti frasa barunya.
//  (C catatan) pin catatan T3b + versi: lihat blok di tempatnya.
//  Substansi semua pin (urutan, pelipatan, hierarki) TIDAK berubah.
// ============================================================
// Harness v1.3.2 — LAPISAN PRESENTASI: semua ikatan v1.3.1
// (diet teks + Back sistem + deep link + tombol info + bawaan
// GELAP) TETAP, ditambah seksi E: tombol navigasi BERDIRI
// SENDIRI spec user (bukan pill bersama) + penyederhanaan
// tata letak Beranda/BROM (pengungkapan bertahap).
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

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
