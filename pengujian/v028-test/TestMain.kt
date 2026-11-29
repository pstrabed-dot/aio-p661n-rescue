import com.khajat.p661nrescue.usb.BrickDiagnosisLogic
import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.DaInspectorLogic
import com.khajat.p661nrescue.usb.KnownDaDatabase
import java.io.File

var failures = 0
var total = 0
fun check(name: String, cond: Boolean, detail: String = "") {
    total++
    println((if (cond) "PASS" else "FAIL") + "  " + name + if (detail.isNotEmpty()) "  [$detail]" else "")
    if (!cond) failures++
}

fun main() {
    // =====================================================================
    // Bagian 1 — Pelabelan tahap (fitur 1): penjelasan per tahap
    // =====================================================================
    val bromExpl = BromReadOnlyLogic.stageExplanation(BromReadOnlyLogic.MtkStage.BROM)
    check("tahap BROM: penjelasan menyebut BROM murni", bromExpl.isNotEmpty() && bromExpl[0].contains("BROM murni"))
    check(
        "tahap BROM: uji baca-saja diizinkan",
        BromReadOnlyLogic.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.BROM),
    )
    val preExpl = BromReadOnlyLogic.stageExplanation(BromReadOnlyLogic.MtkStage.PRELOADER)
    check(
        "tahap preloader: memuat kalimat wajib 'preloader hidup — fastboot/ADB mungkin masih bisa dijangkau; BROM belum tercapai'",
        preExpl.any { it.contains("fastboot/ADB mungkin masih bisa dijangkau") && it.contains("BROM belum tercapai") },
        preExpl.firstOrNull() ?: "",
    )
    check(
        "tahap preloader: menyarankan metode masuk BROM (Vol Down / Panduan)",
        preExpl.any { it.contains("Vol Down") && it.contains("Panduan Masuk BROM") },
    )
    check(
        // PEMBALIKAN KEBIJAKAN SENGAJA (v1.1.0, dipertahankan v1.1.1):
        // asersi ini semula menuntut tahap preloader TIDAK diizinkan
        // uji baca-saja (kebijakan era v0.28). Bukti perangkat 28 Nov
        // 2026 membuktikan HP sehat hanya pernah memunculkan preloader,
        // dan mtkclient memulai sesinya dari port itu — jadi sejak
        // v1.1.0 Tes Read-Only SENGAJA diizinkan dari sesi preloader
        // (label tahap tetap jujur PRELOADER; Linecode tetap khusus
        // BROM). Asersi diperbarui ke kebijakan yang berlaku.
        "tahap preloader: uji baca-saja diizinkan (kebijakan v1.1.0+)",
        BromReadOnlyLogic.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.PRELOADER),
    )
    val daExpl = BromReadOnlyLogic.stageExplanation(BromReadOnlyLogic.MtkStage.DA_MODE)
    check(
        "tahap DA: penjelasan menyatakan DA sudah berjalan",
        daExpl.isNotEmpty() && daExpl[0].contains("Download Agent") && daExpl[0].contains("SUDAH berjalan"),
    )
    check(
        "tahap DA: uji baca-saja TIDAK diizinkan",
        !BromReadOnlyLogic.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.DA_MODE),
    )
    check(
        "tahap lain (MTK_OTHER/NOT_MTK): penjelasan tidak kosong & uji tidak diizinkan",
        BromReadOnlyLogic.stageExplanation(BromReadOnlyLogic.MtkStage.MTK_OTHER).isNotEmpty() &&
            BromReadOnlyLogic.stageExplanation(BromReadOnlyLogic.MtkStage.NOT_MTK).isNotEmpty() &&
            !BromReadOnlyLogic.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.MTK_OTHER) &&
            !BromReadOnlyLogic.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.NOT_MTK),
    )

    // =====================================================================
    // Bagian 2 — Panduan Masuk BROM (fitur 2): urutan & kejujuran label
    // =====================================================================
    val methods = BromReadOnlyLogic.entryMethods
    check("panduan: tepat 4 metode", methods.size == 4, "n=${methods.size}")
    // v1.3.6 (C5 — pengungkapan perubahan pin): langkah Panduan
    // dipadatkan ke bentuk aksi terpendek atas perintah user;
    // pin teks di bawah mengikuti redaksi padat yang baru. Substansi
    // yang dipin tidak berubah: urutan/identitas metode, label bukti,
    // sifat satu-arah #3, dan status infoOnly. Satu-satunya isi yang
    // gugur dalam pemadatan: kode status 0xC0060003 di langkah #3
    // (detail bukti, bukan aksi — tetap tercatat di dokumen riset).
    check("panduan: #1 = Vol Down SAJA", methods[0].title.contains("Vol Down saja"))
    check(
        "panduan: #1 berlabel belum teruji di unit user",
        methods[0].evidence.contains("Belum teruji di unit user"),
    )
    check("panduan: #2 = Vol Up + Vol Down (boot key resmi)", methods[1].title.contains("Vol Up + Vol Down"))
    check(
        "panduan: #2 mencatat kegagalan penangkapan OTG 2x di unit user",
        methods[1].evidence.contains("gagal 2x di unit user"),
    )
    check("panduan: #3 = hapus preloader, infoOnly", methods[2].infoOnly && methods[2].title.contains("Hapus preloader"))
    check(
        "panduan: #3 menyatakan TIDAK disediakan aplikasi",
        methods[2].title.contains("tidak disediakan") &&
            methods[2].steps.any { it.contains("Tidak ada langkah") },
    )
    check(
        "panduan: #3 menyebut sifat satu-arah (kode 0xC0060003 gugur dalam pemadatan C5)",
        methods[2].steps.any { it.contains("satu-arah") },
    )
    check(
        "panduan: #4 = crash preloader terbukti gagal",
        methods[3].title.contains("Crash preloader") && methods[3].evidence.contains("TERBUKTI GAGAL"),
    )
    check(
        "panduan: hanya #3 yang infoOnly",
        methods.count { it.infoOnly } == 1,
    )
    check(
        "panduan: semua metode punya langkah + status bukti tidak kosong",
        methods.all { it.steps.isNotEmpty() && it.evidence.isNotBlank() },
    )

    // =====================================================================
    // Bagian 3 — Diagnosis Kelas Brick (fitur 3): 13 kelas gelombang 5 §1
    // =====================================================================
    val classes = BrickDiagnosisLogic.classes
    check("diagnosis: tepat 13 kelas", classes.size == 13, "n=${classes.size}")
    check("diagnosis: id unik", classes.map { it.id }.distinct().size == 13)
    check(
        "diagnosis: semua kelas terisi lengkap (gejala/penyebab/jalan keluar/sumber/catatan)",
        classes.all {
            it.symptom.isNotBlank() && it.cause.isNotBlank() && it.provenExit.isNotBlank() &&
                it.sourceClass.isNotBlank() && it.appNote.isNotBlank()
        },
    )
    val expectedIds = listOf(
        "bootloop_fastboot", "bootloop_fastbootd_only", "recovery_only", "red_state",
        "orange_state", "dm_verity", "bootloop_after_lock", "dead_brom_only",
        "dead_no_usb", "system_destroyed", "nvram_imei", "frp", "dead_wrong_preloader",
    )
    check("diagnosis: id sesuai daftar tugas gelombang 5", classes.map { it.id } == expectedIds, classes.map { it.id }.toString())
    check("diagnosis: byId menemukan & menolak id asing", BrickDiagnosisLogic.byId("red_state") != null && BrickDiagnosisLogic.byId("tidak_ada") == null)
    val red = BrickDiagnosisLogic.byId("red_state")!!
    check(
        "diagnosis: red state jujur NONE + jalan terbukti AMT",
        red.appTarget == BrickDiagnosisLogic.AppTarget.NONE && red.provenExit.contains("AMT"),
    )
    val orange = BrickDiagnosisLogic.byId("orange_state")!!
    check(
        "diagnosis: orange state dinyatakan BUKAN brick",
        orange.cause.contains("BUKAN brick") && orange.appTarget == BrickDiagnosisLogic.AppTarget.NONE,
    )
    val destroyed = BrickDiagnosisLogic.byId("system_destroyed")!!
    check(
        "diagnosis: 'system destroyed' dicatat istilah Xiaomi + padanan red state",
        destroyed.cause.contains("XIAOMI") && destroyed.provenExit.contains("Red State"),
    )
    val deadBrom = BrickDiagnosisLogic.byId("dead_brom_only")!!
    check(
        "diagnosis: mati total BROM -> target Uji BROM",
        deadBrom.appTarget == BrickDiagnosisLogic.AppTarget.BROM_TEST,
    )
    val deadUsb = BrickDiagnosisLogic.byId("dead_no_usb")!!
    check(
        "diagnosis: mati total tanpa USB -> NONE + chip-off teknisi",
        deadUsb.appTarget == BrickDiagnosisLogic.AppTarget.NONE && deadUsb.provenExit.contains("chip-off"),
    )
    val wrongPl = BrickDiagnosisLogic.byId("dead_wrong_preloader")!!
    check(
        "diagnosis: salah preloader -> chip-off terbukti P661N disebut",
        wrongPl.provenExit.contains("chip-off UFS"),
    )
    val frp = BrickDiagnosisLogic.byId("frp")!!
    check(
        "diagnosis: FRP hanya arahan sah (akun pemilik sendiri), tanpa bypass",
        frp.provenExit.contains("PEMILIK SENDIRI") && frp.appNote.contains("TIDAK membangun bypass FRP"),
    )
    val nvram = BrickDiagnosisLogic.byId("nvram_imei")!!
    check(
        "diagnosis: NVRAM menekankan backup MILIK UNIT SENDIRI",
        nvram.provenExit.contains("MILIK UNIT ITU SENDIRI"),
    )
    check(
        "diagnosis: kelas fastboot mengarah ke Flasher",
        BrickDiagnosisLogic.byId("bootloop_fastboot")!!.appTarget == BrickDiagnosisLogic.AppTarget.FASTBOOT_WIZARD &&
            BrickDiagnosisLogic.byId("dm_verity")!!.appTarget == BrickDiagnosisLogic.AppTarget.FASTBOOT_WIZARD,
    )
    check(
        "diagnosis: label tombol lompat konsisten (NONE -> null)",
        BrickDiagnosisLogic.appTargetLabel(BrickDiagnosisLogic.AppTarget.NONE) == null &&
            BrickDiagnosisLogic.appTargetLabel(BrickDiagnosisLogic.AppTarget.FASTBOOT_WIZARD) != null &&
            BrickDiagnosisLogic.appTargetLabel(BrickDiagnosisLogic.AppTarget.BROM_TEST) != null &&
            BrickDiagnosisLogic.appTargetLabel(BrickDiagnosisLogic.AppTarget.BROM_GUIDE) != null,
    )

    // =====================================================================
    // Bagian 4 — Basis hash DA dikenal (fitur 4) vs berkas NYATA di disk
    // Hash acuan dihitung independen (sha256sum) dari berkas yang sama.
    // =====================================================================
    check("basis: tepat 8 entri", KnownDaDatabase.files.size == 8, "n=${KnownDaDatabase.files.size}")
    check("basis: semua hash format 64 heksadesimal huruf kecil", KnownDaDatabase.files.all { it.sha256.matches(Regex("[0-9a-f]{64}")) })
    check("basis: hash unik", KnownDaDatabase.files.map { it.sha256 }.distinct().size == 8)

    fun hashOf(path: String): String = DaInspectorLogic.sha256Hex(File(path).readBytes())
    val diablo = "/home/hatch/workspace/rea-cases/da-diablosat"
    val cases = listOf(
        Triple("$diablo/MT6833_2.bin", "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02", KnownDaDatabase.KnownKind.P661N_CANDIDATE),
        Triple("$diablo/MT6833_1.bin", "3d3b463eba3a01d7e97d674c9c5ba25aeebc0331d0d5e65db2a42e4d9e23ad91", KnownDaDatabase.KnownKind.P661N_CANDIDATE),
        Triple("$diablo/tecno.auth", "29ecf8e115cf0984e8b363b9b7418b7d0d089cbfc44d4999f19ddded1a985f5a", KnownDaDatabase.KnownKind.P661N_CANDIDATE),
        Triple("$diablo/DA_PL_M6833_HONOR.bin", "2e6baf9685be3a5a57075cccc835f0ab6c27d3a3d3afcb55452be10de450231c", KnownDaDatabase.KnownKind.WRONG_VENDOR),
        Triple("$diablo/MT6833_DA2_from-saidanimelek26.bin", "21ef28d3e389bee8458d2a744c3507618e31ddd08e00d1991cf2e535c6f40e0e", KnownDaDatabase.KnownKind.KNOWN_GENERIC),
        Triple("/home/hatch/workspace/user/files/MTK_AllInOne_DA_1_33jr.bin", "c59b5d096ffc5465ab092ca58574836a126dd0dc23444c104c102f5871be6f28", KnownDaDatabase.KnownKind.KNOWN_GENERIC),
        Triple("/home/hatch/workspace/user/files/auth_sv5_0_m4wa.auth", "4e5a6ff51d131ab7cf1020751633b77d964110179fcba8b1f36703b5618356e6", KnownDaDatabase.KnownKind.KNOWN_GENERIC),
        Triple("/home/hatch/workspace/rea-cases/da-gelombang5/Oppo_Realme_Oneplus_DA_MT6833_15_2025_DA1.bin", "722bc21475bca1a6794ae0a703808d148b457768ee1258ca3532a758408b61b9", KnownDaDatabase.KnownKind.WRONG_VENDOR),
    )
    for ((path, expectedHash, expectedKind) in cases) {
        val name = path.substringAfterLast('/')
        val h = hashOf(path)
        check("hash berkas nyata $name cocok sha256sum", h == expectedHash, h)
        val known = KnownDaDatabase.lookup(h)
        check("basis: $name dikenali dengan jenis benar", known != null && known.kind == expectedKind, known?.displayName ?: "null")
    }
    val oppo = KnownDaDatabase.lookup("722bc21475bca1a6794ae0a703808d148b457768ee1258ca3532a758408b61b9")!!
    check(
        "basis: entri Oppo berlabel PERINGATAN LABEL BOHONG",
        oppo.identity.contains("LABEL BOHONG") && oppo.identity.contains("Oppo"),
    )
    val cand = KnownDaDatabase.lookup("fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02")!!
    check(
        "basis: MT6833_2 teridentifikasi Transsion Customized 2025",
        cand.identity.contains("Transsion Customized. 2025-01-16"),
    )
    check(
        "basis: lookup menerima huruf besar + spasi",
        KnownDaDatabase.lookup("  FD05DF0A1B8F96B137E886BD84E37CCF9749B562353E04DED316CAA4F9153D02 ") != null,
    )
    check(
        "basis: hash asing -> null (bukan vonis)",
        KnownDaDatabase.lookup("0".repeat(64)) == null && KnownDaDatabase.lookup("bukan-hash") == null,
    )
    check(
        "sha256Hex: vektor uji kosong = e3b0c442...",
        DaInspectorLogic.sha256Hex(ByteArray(0)) == "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
    )

    println()
    println("TOTAL: $total cek")
    if (failures == 0) println("SEMUA UJI LULUS") else println("$failures UJI GAGAL")
}
