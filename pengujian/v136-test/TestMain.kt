// Harness v1.3.6 — workstream A–I (perintah user 29 Nov 2026 pagi,
// sesudah T3a LOLOS di perangkat pada v1.3.5, log 20261129-090004).
// Menguji:
//  A. Gerbang 3b dibuka di sesi tersinkron mana pun:
//     LinecodeLogic.canRunT3b == (t3aPassed && !t3bPassed), TANPA
//     syarat t2Passed/Linecode; canBackup tetap di belakang 3b;
//     ikatan UI (enabled memuat sessionSynced + canRunT3b; baris
//     syarat tampil, bukan abu-abu diam); bootToDa2 membaca DUA
//     status (sendData + status ekor) sesuai audit v1.3.0.
//  B. Rantai Send DA satu tekanan: tabel keputusan B1
//     (jumpOutcome: gema x status ekor), jumpProceedsToSyncWait,
//     hitungan ulang B2 (shouldRetryChain: 1,2 ulang; 3 berhenti;
//     batal berhenti), ikatan source rantai di MainActivity
//     (panelProgress kunci "da-chain", vonis merah tunggal akhir).
//  C. Purge teks: string penjelasan yang dibunuh TIDAK ada lagi di
//     MainActivity; blok Catatan WRITE_DATA hilang dari layar kerja.
//  D. Hukum Warna: LogSeverityLogic — baris non-kegagalan audit
//     (status ditoleransi 0xC0010004, penolakan transfer kontrol,
//     fallback, pemberitahuan ulang, B1) BUKAN ERROR; vonis akhir
//     tetap ERROR; isToleratedStatus persis 0xC0010004.
//  E. Aturan bahasa + standar penjelasan singkat TEKNIS (koreksi
//     user 09:28): nilai tagline final persis; nama Inggris tampil;
//     nama Indonesia lama hilang dari konteks UI-nya.
//  F. Suara klik baru: hash tap.ogg == rekaman generasi v1.3.6
//     (acc319be…), != hash lama (09f15155…); Sfx tetap SoundPool +
//     R.raw.tap.
//  G. Banner foto statis: nol .gif di res/, tepat 3 foto banner di
//     drawable-nodpi, GifBanner.kt tidak ada, StaticBanner memakai
//     painterResource, MainActivity memuat BANNER_PHOTOS.
//  H. Palet monokrom arang: Theme.kt tanpa skema dinamis & tanpa
//     konstanta biru lama; latar arang 0xFF131313 terpin.
//  I. Navigasi 52dp / sudut 18dp di NavButton.
//  J. Versi 1.3.6 / versionCode 120.
//
// Argumen: [0]=DaSessionClient.kt [1]=BromClient.kt
//          [2]=MainActivity.kt [3]=build.gradle.kts [4]=Theme.kt
//          [5]=tap.ogg [6]=Sfx.kt [7]=dir src/main (res + ui)
import com.khajat.p661nrescue.usb.AppNavLogic
import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.DaChainLogic
import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.FullFlashMethods
import com.khajat.p661nrescue.usb.LinecodeLogic
import com.khajat.p661nrescue.usb.LogSeverityLogic
import java.io.File
import java.security.MessageDigest

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS: $name") }
    else { fail++; println("FAIL: $name ${if (extra.isNotEmpty()) "($extra)" else ""}") }
}

fun region(src: String, start: String, end: String): String {
    val a = src.indexOf(start)
    if (a < 0) return ""
    val b = src.indexOf(end, a + start.length)
    return if (b < 0) src.substring(a) else src.substring(a, b)
}

fun sha256(f: File): String =
    MessageDigest.getInstance("SHA-256").digest(f.readBytes())
        .joinToString("") { "%02x".format(it) }

fun main(args: Array<String>) {
    val daClient = File(args[0]).readText()
    val bromClient = File(args[1]).readText()
    val main = File(args[2]).readText()
    val gradle = File(args[3]).readText()
    val theme = File(args[4]).readText()
    val tapFile = File(args[5])
    val sfx = File(args[6]).readText()
    val srcMain = File(args[7])

    // ---------- A. Gerbang 3b ----------
    val base = LinecodeLogic.LadderState()
    check("3b: state kosong tertutup", !LinecodeLogic.canRunT3b(base))
    check(
        "3b: t3a lolos TANPA t2 (jalur klasik) TERBUKA",
        LinecodeLogic.canRunT3b(base.copy(t3aPassed = true)),
    )
    check(
        "3b: t3a+t2 lolos (jalur Linecode) terbuka",
        LinecodeLogic.canRunT3b(base.copy(t3aPassed = true, t2Passed = true)),
    )
    check(
        "3b: t2 saja (tanpa t3a) tetap tertutup",
        !LinecodeLogic.canRunT3b(base.copy(t2Passed = true)),
    )
    check(
        "3b: sesudah 3b lolos tombol tutup lagi",
        !LinecodeLogic.canRunT3b(base.copy(t3aPassed = true, t3bPassed = true)),
    )
    check("backup: tertutup sebelum 3b", !LinecodeLogic.canBackup(base.copy(t3aPassed = true)))
    check("backup: terbuka sesudah 3b", LinecodeLogic.canBackup(base.copy(t3bPassed = true)))
    check(
        "3b UI: enabled = sessionSynced && canRunT3b",
        main.contains("enabled = daSession != null && daSession!!.sessionSynced && LinecodeLogic.canRunT3b(ladder) && !busy"),
    )
    check(
        "3b UI: syarat tampil sebagai baris status (bukan abu-abu diam)",
        main.contains("Upload DA2 terkunci sampai sesi DA tersinkron (Sync + Storage Info lolos)."),
    )
    val boot = region(daClient, "fun bootToDa2", "fun readPartitionTblCata")
    check("bootToDa2: sendData(param+data) ada", boot.contains("sendData(listOf(param, data), 60000)"))
    check("bootToDa2: status ekor dibaca (status kedua)", boot.contains("readStatusPacket(60000)"))
    check(
        "bootToDa2: urutan sendData sebelum status ekor",
        boot.indexOf("sendData(listOf(param, data), 60000)") in 0 until boot.indexOf("readStatusPacket(60000)"),
    )

    // ---------- B. Rantai satu tekanan ----------
    val jo = BromReadOnlyLogic.JumpOutcome::class
    check("B1: gema cocok + status 0 = PROVEN",
        BromReadOnlyLogic.jumpOutcome(true, 0) == BromReadOnlyLogic.JumpOutcome.PROVEN)
    check("B1: gema cocok + status tak terbaca = STATUS_UNPROVEN",
        BromReadOnlyLogic.jumpOutcome(true, null) == BromReadOnlyLogic.JumpOutcome.STATUS_UNPROVEN)
    check("B1: gema cocok + status non-nol = STATUS_UNPROVEN",
        BromReadOnlyLogic.jumpOutcome(true, 0x2000) == BromReadOnlyLogic.JumpOutcome.STATUS_UNPROVEN)
    check("B1: gema cocok + status 0xFFFFFFFF(-1 terbaca) = STATUS_UNPROVEN",
        BromReadOnlyLogic.jumpOutcome(true, -1) == BromReadOnlyLogic.JumpOutcome.STATUS_UNPROVEN)
    check("B1: gema beda + status 0 = ECHO_MISMATCH",
        BromReadOnlyLogic.jumpOutcome(false, 0) == BromReadOnlyLogic.JumpOutcome.ECHO_MISMATCH)
    check("B1: gema beda + tak terbaca = ECHO_MISMATCH",
        BromReadOnlyLogic.jumpOutcome(false, null) == BromReadOnlyLogic.JumpOutcome.ECHO_MISMATCH)
    check("B1: PROVEN lanjut tunggu 0xC0",
        DaChainLogic.jumpProceedsToSyncWait(BromReadOnlyLogic.JumpOutcome.PROVEN))
    check("B1: STATUS_UNPROVEN lanjut tunggu 0xC0",
        DaChainLogic.jumpProceedsToSyncWait(BromReadOnlyLogic.JumpOutcome.STATUS_UNPROVEN))
    check("B1: ECHO_MISMATCH berhenti",
        !DaChainLogic.jumpProceedsToSyncWait(BromReadOnlyLogic.JumpOutcome.ECHO_MISMATCH))
    check("B2: kuota total 3 percobaan", DaChainLogic.MAX_CHAIN_ATTEMPTS == 3)
    check("B2: gagal ke-1 diulang", DaChainLogic.shouldRetryChain(1, cancelled = false))
    check("B2: gagal ke-2 diulang", DaChainLogic.shouldRetryChain(2, cancelled = false))
    check("B2: gagal ke-3 berhenti", !DaChainLogic.shouldRetryChain(3, cancelled = false))
    check("B2: dibatalkan = berhenti walau kuota ada", !DaChainLogic.shouldRetryChain(1, cancelled = true))
    check("B2: 0 percobaan tidak diulang", !DaChainLogic.shouldRetryChain(0, cancelled = false))
    check("B rantai: BromClient.jumpDa mengembalikan JumpOutcome",
        bromClient.contains("val outcome = BromReadOnlyLogic.jumpOutcome("))
    check("B rantai: baris progres kunci da-chain SATU baris ter-update",
        main.contains("panelProgress(\"da-chain\", \"Rantai DA: mengulang SEND_DA"))
    check("B rantai: vonis akhir tunggal sesudah semua percobaan",
        main.contains("Rantai DA GAGAL sesudah \$attemptsUsed percobaan"))
    check("B rantai: gerbang ulang memanggil shouldRetryChain",
        main.contains("DaChainLogic.shouldRetryChain(attemptsUsed, cancelled = false)"))

    // ---------- C. Purge teks ----------
    val killed = listOf(
        "Sesudah DA melompat, Tahap 3a jalan sendiri",
        "Catatan: perintah DA (WRITE_DATA / FORMAT)",
        "SENGAJA belum dibuka ke tombol mana pun",
        "STATUS: BELUM PERNAH DIUJI DI HP — terutama langkah super",
        "Tiga metode menulis ulang firmware stok utuh dari folder yang dipilih.\n",
    )
    for ((i, s) in killed.withIndex()) {
        check("C: string penjelasan mati #${i + 1} absen dari MainActivity", !main.contains(s), s.take(40))
    }
    check("C: blok Catatan hilang dari layar kerja DA Session",
        !main.contains("Catatan: perintah DA"))
    check("C: pengungkapan WRITE_DATA tetap hidup di InfoHint DA Session",
        main.contains("Perintah tulis DA (WRITE_DATA / FORMAT): terbangun di lapisan protokol"))

    // ---------- D. Hukum Warna ----------
    val lv = LogSeverityLogic.Level::class
    fun lvl(line: String) = LogSeverityLogic.classify(line)
    check("D1: status ditoleransi 0xC0010004 BUKAN error",
        lvl("Sesi DA: status 0xC0010004 (UNSUPPORTED_DEVCTRL) — ditoleransi, sesi lanjut.") == LogSeverityLogic.Level.NEUTRAL)
    check("D1b: isToleratedStatus persis 0xC0010004",
        DaSessionLogic.isToleratedStatus(0xC0010004L) && !DaSessionLogic.isToleratedStatus(0L) &&
            !DaSessionLogic.isToleratedStatus(0xC0010005L))
    val nonFail = listOf(
        "SET_LINE_CODING 921600 8N1 ditolak perangkat (kode -1) — lanjut handshake.",
        "SET_CONTROL_LINE_STATE ditolak perangkat (kode -1) — lanjut handshake.",
        "Sesi DA (fallback): tidak ada sinkron DA di koneksi BROM sesi ini — memindai perangkat DA mode (0x0E8D:0x2001).",
        "Rantai DA: mengulang SEND_DA — percobaan 2/3…",
        "JUMP_DA ke 0x00200000: gema cocok, status ekor tidak membuktikan — lanjut menunggu byte sinkron 0xC0 sebagai penentu (v1.3.6 B1).",
        "Sesi DA lama sudah lepas dari USB — dibersihkan.",
        "Handshake gagal sesudah 3 percobaan di jendela ini.",
        "Tidak terhubung.",
    )
    for ((i, s) in nonFail.withIndex()) {
        check("D2: baris non-gagal audit #${i + 1} bukan ERROR", lvl(s) != LogSeverityLogic.Level.ERROR, s.take(50))
    }
    val finals = listOf(
        "Rantai DA GAGAL sesudah 3 percobaan — cabut-colok target, lalu tekan Send DA lagi.",
        "SEND_DA DITOLAK BROM: status akhir bukan 0x0000.",
        "Wizard BERHENTI di langkah yang gagal.",
        "Tahap 3a GAGAL: sesi tidak tersinkron.",
    )
    for ((i, s) in finals.withIndex()) {
        check("D3: vonis akhir #${i + 1} tetap ERROR", lvl(s) == LogSeverityLogic.Level.ERROR, s.take(50))
    }
    check("D4: 'diterima di sram' = OK",
        lvl("DA diterima di SRAM — DAA lolos.") == LogSeverityLogic.Level.OK)
    check("D ikatan: DaSessionClient memakai isToleratedStatus di sendData",
        daClient.contains("DaSessionLogic.isToleratedStatus(status)"))
    check("D ikatan: logLineColor mendelegasikan ke LogSeverityLogic",
        main.contains("LogSeverityLogic.classify"))

    // ---------- E. Bahasa + penjelasan singkat teknis ----------
    check("E: tagline Force Fastboot = contoh persetujuan user 09:28",
        AppNavLogic.Tool.FORCE.tagline == "Spam token FASTBOOT ke preloader via USB")
    check("E: tagline Flasher teknis padat",
        AppNavLogic.Tool.FLASHER.tagline == "Flash partisi/firmware via fastboot, Full Flash, UBL & Lock BL, sideload ADB")
    check("E: tagline BROM teknis padat",
        AppNavLogic.Tool.BROM.tagline == "Handshake BROM/preloader, Send DA, sesi DA XFlash, Brick Diagnosis")
    check("E: kata kaku 'sergap' tidak ada di tagline mana pun",
        AppNavLogic.Tool.values().none { it.tagline.contains("sergap", ignoreCase = true) })
    check("E: parafrase ngobrol 09:25 yang dibatalkan tidak ada",
        AppNavLogic.Tool.values().none { it.tagline.contains("pas dicolok") })
    check("E: tagline Scatter teknis",
        FullFlashMethods.ALL[0].tagline == "Rencana flash dari file scatter paket firmware; dry-run sebelum eksekusi")
    check("E: tagline Group teknis",
        FullFlashMethods.ALL[1].tagline == "Resep grup: 7 partisi inti + odm/odm_dlkm ke slot A+B, super, vbmeta stok")
    check("E: tagline Upgrade teknis",
        FullFlashMethods.ALL[2].tagline == "Upgrade firmware: vbmeta disable-verity, flash firmware + super, format data opsional")
    val names = listOf(
        "\"Send DA\"", "\"Connect DA Session\"", "\"Disconnect\"",
        "\"Sync + Storage Info\"", "\"Upload DA2 + Partition Table\"",
        "\"Brick Diagnosis\"", "\"How to Enter BROM\"", "\"Sources & Credits\"",
        "\"Use Last DA: ", "\"Read-Only Test\"", "\"Check DA & Auth\"",
    )
    for ((i, s) in names.withIndex()) {
        check("E: nama Inggris tampil #${i + 1}", main.contains(s), s)
    }
    val oldNames = listOf(
        "Text(\"Putuskan Sesi DA\")", "Text(\"Kirim DA + Lompat\")",
        "\"Tahap 3a — Sinkron + Info Storage\"", "\"Tahap 3b — Upload DA2 + Baca PGPT\"",
        "SectionCard(\"Diagnosis Brick\"",
        // "Sumber & kredit" hanya boleh hidup di komentar sejarah;
        // yang dipin adalah konteks UI-nya (judul kartu / teks).
        "SectionCard(\"Sumber & kredit\"", "Text(\"Sumber & kredit\")",
        "Text(\"Hubungkan ke BROM / Preloader\")",
    )
    for ((i, s) in oldNames.withIndex()) {
        check("E: nama Indonesia lama absen #${i + 1}", !main.contains(s), s)
    }
    check("E: label navigasi Home/About",
        AppNavLogic.Destination.BERANDA.label == "Home" && AppNavLogic.Destination.TENTANG.label == "About")

    // ---------- F. Suara klik ----------
    check("F: tap.ogg = hash generasi deep-tok v1.3.6",
        sha256(tapFile) == "acc319beb2ce974909f54b9d00ad703fa870a95efde21930dbc2b3fed2611cc5",
        sha256(tapFile))
    check("F: tap.ogg != hash klik lama",
        sha256(tapFile) != "09f1515526684383a351d16325a7a0c897012ebdd96ab980c1cd58260af39cd1")
    check("F: Sfx tetap SoundPool + R.raw.tap (jalur bersama)",
        sfx.contains("SoundPool") && sfx.contains("R.raw.tap"))

    // ---------- G. Banner foto statis ----------
    val resDir = File(srcMain, "res")
    val gifs = resDir.walkTopDown().filter { it.isFile && it.extension.equals("gif", true) }.toList()
    check("G: nol aset GIF di res/", gifs.isEmpty(), gifs.joinToString { it.name })
    val photos = File(resDir, "drawable-nodpi").listFiles()?.map { it.name }?.sorted() ?: emptyList()
    check("G: tepat 3 foto banner di drawable-nodpi",
        photos == listOf("banner_photo_1.jpg", "banner_photo_2.jpg", "banner_photo_3.jpg"),
        photos.joinToString())
    check("G: GifBanner.kt tidak ada lagi",
        !File(srcMain, "java/com/khajat/p661nrescue/ui/GifBanner.kt").exists())
    val staticBanner = File(srcMain, "java/com/khajat/p661nrescue/ui/StaticBanner.kt")
    check("G: StaticBanner ada + painterResource",
        staticBanner.exists() && staticBanner.readText().contains("painterResource"))
    check("G: MainActivity memakai BANNER_PHOTOS",
        main.contains("BANNER_PHOTOS") && main.contains("R.drawable.banner_photo_1"))
    check("G: BANNER_GIFS lama hilang", !main.contains("BANNER_GIFS"))

    // ---------- H. Palet monokrom arang ----------
    check("H: tanpa skema warna dinamis",
        !theme.contains("dynamicDarkColorScheme") && !theme.contains("dynamicLightColorScheme"))
    check("H: konstanta biru lama hilang",
        !theme.contains("0xFF0B57D0") && !theme.contains("0xFFA8C7FA"))
    check("H: latar arang gelap terpin 0xFF131313",
        theme.contains("background = Color(0xFF131313)"))
    check("H: permukaan kartu 0xFF353535 hadir", theme.contains("0xFF353535"))

    // ---------- I. Navigasi lebih kecil ----------
    val navBtn = region(main, "private fun NavButton", "private fun InfoHint")
    check("I: NavButton 52.dp", navBtn.contains("Modifier.size(52.dp)"), navBtn.take(60))
    check("I: NavButton sudut 18.dp", navBtn.contains("RoundedCornerShape(18.dp)"))
    check("I: NavButton bukan lagi 64.dp", !navBtn.contains("Modifier.size(64.dp)"))

    // ---------- J. Versi ----------
    check("J: versionCode 120", gradle.contains("versionCode = 120"))
    check("J: versionName 1.3.10", gradle.contains("versionName = \"1.3.10\""))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
