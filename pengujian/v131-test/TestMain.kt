// Harness v1.3.1 — LAPISAN PRESENTASI: diet teks + navigasi pill
// terpisah penuh + tombol Back sistem + deep link pencarian +
// tombol info (sheet penjelasan) + bawaan tema GELAP.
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

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
