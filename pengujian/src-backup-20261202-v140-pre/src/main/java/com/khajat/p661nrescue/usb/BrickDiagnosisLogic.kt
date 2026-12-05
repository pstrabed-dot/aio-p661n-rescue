package com.khajat.p661nrescue.usb

/**
 * Logika murni fitur "Diagnosis Brick" (v0.28) — konversi F3
 * dari RISET-GELOMBANG-5-MATOT.md §1 (peta kelas brick × solusi ×
 * status bukti) + §5. TANPA dependensi Android; isinya DATA STATIS
 * dari dokumen riset itu — tidak ada solusi yang dikarang di sini:
 * kelas yang belum punya solusi gratis terbukti tertulis begitu,
 * persis vonis dokumennya.
 *
 * Fitur ini tidak menyentuh perangkat sama sekali. Ia menjawab:
 * gejala ini kelas brick apa, penyebab paling mungkin apa, jalan
 * keluar yang TERBUKTI apa (dan buktinya kelas apa), dan fitur
 * aplikasi mana yang relevan — atau pengakuan jujur bahwa aplikasi
 * ini tidak bisa, beserta jalur yang terbukti di luar aplikasi.
 */
object BrickDiagnosisLogic {

    /** Fitur aplikasi yang relevan untuk satu kelas brick. */
    enum class AppTarget { FASTBOOT_WIZARD, BROM_TEST, BROM_GUIDE, NONE }

    data class BrickClass(
        val id: String,
        /** Gejala sebagaimana dipilih pengguna dari daftar. */
        val symptom: String,
        /** Penyebab paling mungkin menurut peta gelombang 5. */
        val cause: String,
        /** Jalan keluar yang terbukti (+ kelas buktinya). */
        val provenExit: String,
        /** Kelas sumber bukti: komunitas / AMT / teknisi / generik. */
        val sourceClass: String,
        val appTarget: AppTarget,
        /** Catatan jujur soal relevansi aplikasi untuk kelas ini. */
        val appNote: String,
    )

    val classes: List<BrickClass> = listOf(
        BrickClass(
            id = "bootloop_fastboot",
            symptom = "Bootloop — fastboot masih bisa masuk",
            cause = "Partisi boot/sistem/vendor rusak atau tidak cocok (flash terputus, OTA gagal, atau image salah versi). Bootloader sendiri masih hidup.",
            provenExit = "Full flash firmware stok. Empat jalur: Up FW, Full Flash (Cara Grup), Full Flash Scatter, atau flash manual per partisi (vbmeta disable kalau HP menolak boot).",
            sourceClass = "Komunitas P661N (metode terbukti); eksekusi dari aplikasi ini belum pernah diuji di HP",
            appTarget = AppTarget.FASTBOOT_WIZARD,
            appNote = "Ini wilayah utama tab Flasher — semua wizard full-flash ada di sana.",
        ),
        BrickClass(
            id = "bootloop_fastbootd_only",
            symptom = "Fastboot bootloader mati — hanya fastbootd (dari recovery) yang hidup",
            cause = "lk (bootloader) rusak/gagal, sementara recovery masih bisa menyalakan fastbootd untuk partisi logis.",
            provenExit = "Flash partisi logis (super dkk.) lewat fastbootd dan pulihkan boot/vendor_boot dari stok. Batas kerasnya: kalau lk yang rusak, fastbootd TIDAK cukup — sisanya wilayah BROM/auth.",
            sourceClass = "Generik MTK/Android; nol kasus P661N spesifik yang terindeks",
            appTarget = AppTarget.FASTBOOT_WIZARD,
            appNote = "Pengirim super aplikasi ini (SparseFlasher) memang bekerja dari fastbootd — relevan untuk separuh pertama jalan keluar di atas.",
        ),
        BrickClass(
            id = "recovery_only",
            symptom = "Hanya recovery yang bisa masuk",
            cause = "Sistem tidak bisa boot tetapi recovery (stok/custom) masih hidup — biasanya data/sistem rusak, bootloader utuh.",
            provenExit = "Wipe dari recovery; atau dari fastboot: erase userdata → flash super (paket Global) → fastboot -w. TWRP build V612 bisa dekripsi data untuk flash super.",
            sourceClass = "Terbukti P661N sebagian (resep komunitas + Hovatek thread-49411)",
            appTarget = AppTarget.FASTBOOT_WIZARD,
            appNote = "Separuh fastboot dari resep itu ada di tab Flasher (flash super + hapus userdata).",
        ),
        BrickClass(
            id = "red_state",
            symptom = "Red State — 'device has failed verification' / peringatan merah, tidak mau boot",
            cause = "lk (bootloader) menilai boot GAGAL verifikasi pada boot itu juga — Red State bukan flag yang tersimpan di suatu tempat, melainkan kesimpulan yang ditarik ulang tiap HP menyala dari dua bahan: status lock di partisi seccfg dan hasil verifikasi vbmeta + isi partisi. Karena itu ada DUA kelas berbeda dan obatnya beda: (1) kelas LOCK — muncul sesudah lock/relock sementara isi partisi tidak lagi cocok; musuhnya adalah status lock itu sendiri. (2) kelas VBMETA pada HP yang MASIH UNLOCKED — vbmeta/partisi tidak cocok sementara bootloader tetap terbuka.",
            provenExit = "Kelas LOCK: yang terbukti bernama hanya dua — AMT ber-auth (Infinix Note 30 5G X6711, MT6833, pulih via teknisi AMT) dan unlock ulang lewat force-fastboot Android Utility di PC (satu kasus X6711, keyakinan sedang — klaim pelapor). Full flash fastboot TIDAK bisa jadi obat kelas ini: fastboot menolak tulis saat locked, jadi flash-nya sendiri tidak jalan. Kelas VBMETA (masih unlocked): full flash stok dua slot + super + vbmeta stok masuk akal secara mekanisme AVB dan itulah isi wizard aplikasi ini — TAPI untuk P661N belum ada satu pun kasus bernama yang membuktikannya; statusnya teori kuat, BUKAN terbukti. Jalur DA (Download Agent): secara mekanisme ADA calon jalannya — DA menulis flash di bawah lk, tidak ditahan status lock seperti fastboot, dan perkakas PC (mtkclient/Penumbra) punya kode tulis seccfg untuk membalik status lock — tetapi untuk P661N/Transsion MT6833 calon itu BELUM PERNAH terbukti di satu pun kasus bernama; kegagalan historisnya justru di gerbang DA (SP Flash/mtkclient ditolak perangkat). Kelas TAK TERATASI juga nyata: kasus P661N Harold M. Serrano — Auth Bypass/SP Flash/Bypass Utility/MTKClient semua gagal, tidak pulih.",
            sourceClass = "Verifikasi silang Riset Gelombang 6 §3: hanya 4 kasus bernama Transsion MT6833, semua laporan diri XDA tanpa log/video; NOL yang pulih lewat full flash fastboot. Mekanisme seccfg/DA: bedah source mtkclient (seccfg.py) + Penumbra (Seccfg.md, protocol.rs) di rea-cases proyek ini",
            appTarget = AppTarget.NONE,
            appNote = "Jujur saja: aplikasi ini TIDAK menjanjikan obat Red State. DA memang sudah terbukti diterima HP ini (lolos DAA di firmware V660) — tetapi sesi DA aplikasi ini read-only BY DESIGN: perintah tulis/format DA sengaja dimatikan di jalur perintah umumnya, jadi jalur DA di atas BUKAN fitur aplikasi ini dan belum pernah dicoba siapa pun di P661N. Bila HP-mu masih UNLOCKED, full flash stok di alat Flasher adalah jalan yang masuk akal (teori kuat, belum terbukti di P661N). Bila Red State muncul SESUDAH lock/relock, aplikasi tidak bisa — yang terbukti hanya AMT / unlock ulang via PC. Peran aplikasi yang sebenarnya untuk kelas ini adalah PENCEGAHAN: wizard Lock BL bergerbang mencegah Red State kelas lock terjadi.",
        ),
        BrickClass(
            id = "orange_state",
            symptom = "Orange State — peringatan 'bootloader unlocked' saat menyala, tapi HP tetap boot normal",
            cause = "Ini BUKAN brick. Orange State adalah penanda normal dan permanen selama bootloader terbuka (UBL).",
            provenExit = "Tidak perlu jalan keluar — HP sehat. Peringatan hilang hanya kalau bootloader dikunci lagi, dan mengunci tanpa stok penuh justru memicu Red State/bootloop pasca-lock.",
            sourceClass = "Terbukti P661N (komunitas)",
            appTarget = AppTarget.NONE,
            appNote = "Jangan 'diperbaiki'. Aplikasi menampilkan kelas ini murni sebagai edukasi supaya tidak ada yang mengobati HP yang sehat.",
        ),
        BrickClass(
            id = "dm_verity",
            symptom = "'Your device is corrupt' — dm-verity corruption",
            cause = "Metadata verity/vbmeta tidak cocok dengan isi partisi (umum sesudah modifikasi sistem atau flash parsial), sementara lk masih utuh, jadi fastboot masih ada.",
            provenExit = "Flash vbmeta STOK dengan verity dimatikan: fastboot --disable-verity --disable-verification flash vbmeta vbmeta.img. Laporan sukses di MT6833 lain juga menyebut fastboot oem cdms. Batasnya: kasus P661N yang kehilangan fastboot (Hovatek 46669) menggantung tanpa solusi — itu sudah kelas hard brick.",
            sourceClass = "Terbukti MT6833; kasus P661N terbagi (yang masih punya fastboot terbantu, yang tidak menggantung)",
            appTarget = AppTarget.FASTBOOT_WIZARD,
            appNote = "Flash vbmeta dengan flag disable persis seperti di atas tersedia di wizard Up FW (vbmeta dipatch flag-nya) dan flash manual tab Flasher.",
        ),
        BrickClass(
            id = "bootloop_after_lock",
            symptom = "Bootloop SESUDAH mengunci bootloader (flashing lock)",
            cause = "Saat lock ditekan, masih ada partisi/slot non-stok (paling sering slot B warisan atau odm/odm_dlkm belum stok). Bootloader terkunci menolak image itu dan unlock kembali ditolak.",
            provenExit = "Pemulihan yang terbukti: hanya AMT/servis ber-auth. Pencegahan yang terbukti: protokol lock aman komunitas — stok SEMUA slot + tes boot normal + lock dari slot A. Kasus Alif (P661N, AUP auto-lock): tindak lanjut publiknya tidak ditemukan — nasib HP-nya tidak diketahui, jangan percaya klaim pemulihan gratis untuk kelas ini.",
            sourceClass = "Kejadian terbukti P661N; solusi gratis TIDAK terverifikasi di mana pun",
            appTarget = AppTarget.FASTBOOT_WIZARD,
            appNote = "Yang disediakan aplikasi untuk kelas ini adalah PENCEGAHANNYA: wizard Lock BL bergerbang di tab Flasher (cek stok semua slot + odm + tes boot + slot A). Untuk unit yang sudah terlanjur bootloop pasca-lock, aplikasi belum punya jalur terbukti.",
        ),
        BrickClass(
            id = "dead_brom_only",
            symptom = "Mati total — hanya terdeteksi BROM (0x0003) di USB",
            cause = "Preloader tidak bisa jalan sama sekali (rusak/terhapus/salah flash), jadi Boot ROM berhenti di mode dengar USB. Inilah definisi hard brick MTK.",
            provenExit = "Yang terbukti hari ini: AMT berbayar (server auth Transsion). Gratis: BELUM ADA yang terbukti untuk P661N — pasangan DA Transsion 2025 sudah ada di tangan, tapi lolos-tidaknya ditentukan konfigurasi SLA/DAA unit itu sendiri.",
            sourceClass = "Terbukti untuk AMT; jalur gratis belum terbukti (gerbang riset aktif)",
            appTarget = AppTarget.BROM_TEST,
            appNote = "Kontribusi aplikasi di sini: Tes BROM Read-Only membaca gerbang SLA/DAA unit ini — satu-satunya cara tahu apakah pintu DA berpeluang terbuka, sebelum membayar apa pun atau mencoba apa pun.",
        ),
        BrickClass(
            id = "dead_no_usb",
            symptom = "Mati total — tidak terdeteksi USB sama sekali",
            cause = "Tidak ada tahap USB yang menyala: tersangka berurutan baterai/board, konektor, jalur storage (UFS), atau PMIC — wilayah hardware, bukan software.",
            provenExit = "Teknisi: pemeriksaan board dan, sebagai jalan terakhir yang terbukti di P661N, chip-off UFS (Alifa Flasher — ada bukti video unit hidup lagi). Jasa berbayar, perlu alat & keahlian fisik.",
            sourceClass = "Teknisi (chip-off terbukti P661N); aplikasi tidak menjangkau kelas ini",
            appTarget = AppTarget.NONE,
            appNote = "Jujur saja: aplikasi ini tidak bisa apa-apa untuk kelas ini — tidak ada HP yang bisa diajak bicara. Jalur yang terbukti adalah teknisi/chip-off di atas.",
        ),
        BrickClass(
            id = "system_destroyed",
            symptom = "'System has been destroyed' (teks persis ini)",
            cause = "Catatan penting: teks 'System has been destroyed' adalah istilah XIAOMI. Tidak ditemukan satu pun kasus P661N dengan teks persis ini — di P661N padanannya tampil sebagai Red State / dm-verity corruption.",
            provenExit = "Perlakukan sebagai kelas Red State atau dm-verity di daftar ini (pilih gejala yang paling dekat dengan tampilan layarmu), bukan sebagai kelas tersendiri.",
            sourceClass = "Generik MTK — sengaja TIDAK dipetakan 1:1 ke P661N",
            appTarget = AppTarget.NONE,
            appNote = "Aplikasi tidak mengarang padanan: baca dua kelas yang dirujuk di atas, lalu putuskan dari tampilan nyata HP-mu.",
        ),
        BrickClass(
            id = "nvram_imei",
            symptom = "IMEI hilang / baseband unknown (HP menyala normal)",
            cause = "Partisi NVRAM/NVDATA rusak atau terhapus (sering sesudah format/flash serampangan). Kasus P661N yang terdokumentasi: IMEI terbaca FFFFFFFFFFFFFFF.",
            provenExit = "Restore backup NVRAM/NVDATA MILIK UNIT ITU SENDIRI (backup dari unit lain tidak sah & tidak cocok); baseband unknown → flash stok (secro) dulu; tulis ulang hanya IMEI ASLI milik unit itu sendiri via Modem META/SN Writer. Kasus P661N sembuh via Android Utility v168 + flash stok via UAT Pro (berbayar).",
            sourceClass = "Terbukti P661N (Martview — jalur berbayar); restore backup sendiri = jalur sah generik MTK",
            appTarget = AppTarget.NONE,
            appNote = "Aplikasi ini tidak menulis IMEI dan tidak menyediakan restore NVRAM — yang sah dan aman ditekankan di sini hanya: backup milik unitmu sendiri adalah satu-satunya sumber restore yang benar. Buat backup itu SELAGI unit sehat.",
        ),
        BrickClass(
            id = "frp",
            symptom = "Terkunci FRP — minta akun Google lama sesudah reset",
            cause = "Factory Reset Protection: sesudah reset, Android menuntut akun Google yang sebelumnya tersinkron di unit itu.",
            provenExit = "Jalur sah: masuk dengan akun Google PEMILIK SENDIRI, atau servis resmi dengan bukti kepemilikan. Jalur teknisi berbayar ada (TSM Tool Pro mencatat log P661N 'Removing frp lock [META-TRN]: OK'); klaim bypass FRP 'gratis' untuk P661N tidak terverifikasi.",
            sourceClass = "Terbukti P661N untuk jalur teknisi berbayar; jalur sah = akun pemilik sendiri",
            appTarget = AppTarget.NONE,
            appNote = "Aplikasi ini TIDAK membangun bypass FRP — disengaja. Yang ditampilkan hanya arahan sah di atas.",
        ),
        BrickClass(
            id = "dead_wrong_preloader",
            symptom = "Mati sesudah SALAH flash preloader",
            cause = "Preloader yang ter-flash bukan untuk board/versi ini (atau terputus di tengah), sehingga rantai boot putus sebelum tahap apa pun sempat menyala normal.",
            provenExit = "Tangga perbaikan Hovatek untuk kelas ini terhalang dinding DA yang sama dengan hard brick biasa. Jalan terakhir yang TERBUKTI di P661N: chip-off UFS oleh teknisi (Alifa Flasher, bukti video unit hidup).",
            sourceClass = "Generik MTK + chip-off terbukti P661N",
            appTarget = AppTarget.BROM_TEST,
            appNote = "Kalau unit masih sempat terdeteksi BROM sesaat, Tes BROM Read-Only bisa membaca gerbangnya — tapi solusi tuntas kelas ini, menurut bukti yang ada, adalah teknisi/chip-off, bukan aplikasi.",
        ),
    )

    fun byId(id: String): BrickClass? = classes.firstOrNull { it.id == id }

    /** Label tombol lompat untuk target aplikasi satu kelas. */
    fun appTargetLabel(target: AppTarget): String? = when (target) {
        AppTarget.FASTBOOT_WIZARD -> "Buka Tab Flasher"
        AppTarget.BROM_TEST -> "Ke Tes BROM Read-Only (di tab ini)"
        AppTarget.BROM_GUIDE -> "Buka Panduan Masuk BROM"
        AppTarget.NONE -> null
    }
}
