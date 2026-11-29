// Harness v1.3.0 — RESTRUKTUR MATERIAL 3 + AUDIT PENUH + LAPISAN
// PROTOKOL TULIS DA. Menguji:
//  A. AppNavLogic: 3 destinasi (Beranda/Cari/Tentang), 3 alat,
//     indeks fitur + pencarian (token AND), mode tema.
//  B. LogMaskLogic (perbaikan audit C-B1): SOC ID / ME ID format
//     byte terpisah spasi (format BromReadOnlyLogic.hex di laporan
//     Tes Read-Only) kini ter-mask; token 0x panjang ter-mask;
//     kode status pendek tetap utuh.
//  C. parseGpt (perbaikan audit C-B2): entrySize raksasa x
//     numEntries besar TIDAK crash / tidak lolos — null.
//  D. UpFwLogic (perbaikan audit C-B6): DONT_CARE sesudah potongan
//     yang PENUH persis tidak melanggar serializedSize <= maxDl.
//  E. Lapisan protokol tulis DA (bedah scope-2): WriteCmd terpisah
//     dari allowlist umum (validateCommand tetap menolak semua
//     opcode tulis), checksum aditif 16-bit + triplet potongan
//     WRITE_DATA persis fixture acuan (mtkclient writeflash +
//     Penumbra download_data), normalisasi storage SDMMC -> 1,
//     nama status baru, ambang UFS V2 ala Penumbra.
//  F. Ikatan source (SRC): penanda UI M3 baru hadir, penanda lama
//     yang dihapus tidak ada, penanda fungsional warisan utuh,
//     versi 1.3.0/110, bootToDa2 membaca status ekor kedua.
//
// Argumen: [0]=MainActivity.kt [1]=Theme.kt [2]=build.gradle.kts
//          [3]=DaSessionClient.kt
import com.khajat.p661nrescue.usb.AppNavLogic
import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.LogMaskLogic
import com.khajat.p661nrescue.usb.SparseChunkDesc
import com.khajat.p661nrescue.usb.SparseFormat
import com.khajat.p661nrescue.usb.SparseInfo
import com.khajat.p661nrescue.usb.planSparsePieces
import java.io.File
import java.util.zip.CRC32

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS: $name") }
    else { fail++; println("FAIL: $name ${if (extra.isNotEmpty()) "($extra)" else ""}") }
}

fun hexOf(b: ByteArray): String = b.joinToString("") { "%02X".format(it) }

fun main(args: Array<String>) {
    // ---------- A. AppNavLogic ----------
    val dests = AppNavLogic.Destination.values()
    check("nav: tepat 2 destinasi (Cari pensiun v1.3.4)", dests.size == 2)
    check("nav: urutan Home/About (v1.3.6 E: label destinasi Inggris)",
        dests.map { it.label } == listOf("Home", "About"),
        dests.map { it.label }.toString())
    val tools = AppNavLogic.Tool.values()
    check("nav: tepat 3 alat", tools.size == 3)
    check("nav: alat FORCE/FLASHER/BROM",
        tools.map { it.name } == listOf("FORCE", "FLASHER", "BROM"))
    check("nav: semua alat punya judul + tagline non-kosong",
        tools.all { it.title.isNotBlank() && it.tagline.isNotBlank() })
    // v1.3.4 (DIUNGKAPKAN): indeks fitur + pencarian (12 cek di
    // blok ini pada v1.3.0–v1.3.3) PENSIUN bersama destinasi Cari
    // — penghapusan yang diminta user 29 Nov 2026 sesudah debat
    // panel AI. Cek bahasa dipertahankan atas teks alat.
    check("nav: tidak ada destinasi CARI", dests.none { it.name == "CARI" })
    val forbidden = listOf("gaya Penumbra", "baca-saja", "Baca-Saja", "setara AUP", "(gaya", "(setara")
    val indexText = tools.joinToString(" ") { it.title + " " + it.tagline }
    check("bahasa: frasa terlarang 0 di teks alat",
        forbidden.none { indexText.contains(it) })
    // Mode tema
    check("tema: stored 'gelap' -> GELAP", AppNavLogic.themeModeFromStored("gelap") == AppNavLogic.ThemeMode.GELAP)
    check("tema: stored 'terang' -> TERANG", AppNavLogic.themeModeFromStored("terang") == AppNavLogic.ThemeMode.TERANG)
    // v1.3.1 (spec user, SENGAJA DIGANTI): bawaan tema = GELAP —
    // stored null / tidak dikenal berarti belum ada pilihan.
    check("tema: stored null -> GELAP (default v1.3.1)", AppNavLogic.themeModeFromStored(null) == AppNavLogic.ThemeMode.GELAP)
    check("tema: stored sampah -> GELAP (default v1.3.1)", AppNavLogic.themeModeFromStored("ungu") == AppNavLogic.ThemeMode.GELAP)
    check("tema: roundtrip semua mode",
        AppNavLogic.ThemeMode.values().all { AppNavLogic.themeModeFromStored(it.stored) == it })
    check("tema: isDark SISTEM mengikuti sistem",
        AppNavLogic.isDark(AppNavLogic.ThemeMode.SISTEM, true) && !AppNavLogic.isDark(AppNavLogic.ThemeMode.SISTEM, false))
    check("tema: isDark TERANG selalu false",
        !AppNavLogic.isDark(AppNavLogic.ThemeMode.TERANG, true) && !AppNavLogic.isDark(AppNavLogic.ThemeMode.TERANG, false))
    check("tema: isDark GELAP selalu true",
        AppNavLogic.isDark(AppNavLogic.ThemeMode.GELAP, true) && AppNavLogic.isDark(AppNavLogic.ThemeMode.GELAP, false))

    // ---------- B. LogMaskLogic: format laporan asli ----------
    // Format persis BromReadOnlyLogic.hex(): byte hex dipisah spasi.
    val socSpaced = "SOC ID: 01 23 45 67 89 AB CD EF 01 23 45 67 89 AB CD EF"
    val socMasked = LogMaskLogic.mask(socSpaced)
    check("mask: SOC ID terpisah spasi ter-mask", !socMasked.contains("01 23 45 67"), socMasked)
    check("mask: SOC ID terpisah spasi menyisakan 4 karakter ekor saja", socMasked.endsWith("D EF") && !socMasked.contains("CD EF"), socMasked)
    val meSpaced = "ME ID: 01 23 45 67 89 AB CD EF 01 23 45 67"
    check("mask: ME ID terpisah spasi ter-mask", !LogMaskLogic.mask(meSpaced).contains("01 23 45 67"))
    val prefixed = LogMaskLogic.mask("token 0x0123456789ABCDEF0123 bocor")
    check("mask: token 0x panjang ter-mask", !prefixed.contains("0123456789ABCDEF"), prefixed)
    check("mask: kode status 0xC0020053 tetap utuh",
        LogMaskLogic.mask("status 0xC0020053") == "status 0xC0020053")
    check("mask: IMEI digit tetap ter-mask",
        !LogMaskLogic.mask("IMEI 354567890123456").contains("354567890123456"))
    check("mask: teks teknis biasa utuh",
        LogMaskLogic.mask("partisi boot ukuran 67108864 byte") == "partisi boot ukuran 67108864 byte")

    // ---------- C. parseGpt overflow ----------
    // GPT sintetis valid (sektor 512) lalu header-nya dirusak:
    // numEntries=128, entrySize=0x01000000 -> arrayLen Int meluap.
    val blkSz = 512
    val block = ByteArray(32 * 1024)
    fun putU32(b: ByteArray, off: Int, v: Long) = DaSessionLogic.putU32le(b, off, v)
    fun putU64(b: ByteArray, off: Int, v: Long) = DaSessionLogic.putU64le(b, off, v)
    val hdr = blkSz
    "EFI PART".forEachIndexed { i, c -> block[hdr + i] = c.code.toByte() }
    putU32(block, hdr + 12, 92)                       // headerSize
    putU64(block, hdr + 72, 2)                        // entryLba
    putU32(block, hdr + 80, 128)                      // numEntries
    putU32(block, hdr + 84, 0x01000000)               // entrySize raksasa
    putU32(block, hdr + 88, 0)                        // array CRC (tidak akan cocok bila dibaca)
    // CRC header dihitung atas header yang sudah dirusak, supaya
    // parser SAMPAI ke cek array (bukan berhenti di CRC header).
    val hdrCopy = block.copyOfRange(hdr, hdr + 92)
    DaSessionLogic.putU32le(hdrCopy, 16, 0)
    val crc = CRC32(); crc.update(hdrCopy, 0, 92)
    putU32(block, hdr + 16, crc.value)
    val overflowResult = try { DaSessionLogic.parseGpt(block) } catch (e: Exception) { "EXCEPTION" }
    check("gpt: entrySize raksasa -> null, bukan crash", overflowResult == null, "$overflowResult")
    // entrySize di bawah minimum GPT (128) juga ditolak.
    val block2 = block.copyOf()
    putU32(block2, hdr + 84, 64)
    val hdrCopy2 = block2.copyOfRange(hdr, hdr + 92)
    DaSessionLogic.putU32le(hdrCopy2, 16, 0)
    val crc2 = CRC32(); crc2.update(hdrCopy2, 0, 92)
    putU32(block2, hdr + 16, crc2.value)
    check("gpt: entrySize < 128 -> null", DaSessionLogic.parseGpt(block2) == null)

    // ---------- D. UpFwLogic DONT_CARE sesudah potongan penuh ----------
    val sparseInfo = SparseInfo(
        blkSz = 4096,
        totalBlks = 2,
        chunks = listOf(
            SparseChunkDesc(SparseFormat.CHUNK_RAW, 1, 0),
            SparseChunkDesc(SparseFormat.CHUNK_DONT_CARE, 1, 0),
        ),
    )
    // Potongan pertama PENUH persis: 28 (header file) + 12 + 4096.
    val maxExact = 28L + 12 + 4096
    val pieces = planSparsePieces(sparseInfo, maxExact)
    check("sparse: rencana untuk kasus penuh-persis tidak null", pieces != null)
    if (pieces != null) {
        check("sparse: semua potongan <= maxDownloadSize",
            pieces.all { it.serializedSize <= maxExact },
            pieces.map { it.serializedSize }.toString())
        check("sparse: DONT_CARE pindah ke potongan baru (2 potongan)",
            pieces.size == 2, "${pieces.size}")
        check("sparse: total blok tetap 2", pieces.sumOf { it.blocks } == 2L)
    }

    // ---------- E. Lapisan protokol tulis DA ----------
    check("tulis: validateWriteCommand menerima WRITE_DATA",
        DaSessionLogic.validateWriteCommand(DaSessionLogic.WriteCmd.WRITE_DATA.code))
    check("tulis: validateWriteCommand menerima FORMAT",
        DaSessionLogic.validateWriteCommand(DaSessionLogic.WriteCmd.FORMAT.code))
    check("tulis: validateWriteCommand menolak DOWNLOAD (satu sumber, tidak dibangun)",
        !DaSessionLogic.validateWriteCommand(0x010001))
    check("tulis: validateWriteCommand menolak FORMAT_PARTITION (satu sumber)",
        !DaSessionLogic.validateWriteCommand(0x010006))
    check("tulis: allowlist umum TETAP menolak WRITE_DATA",
        !DaSessionLogic.validateCommand(0x010004))
    check("tulis: allowlist umum TETAP menolak FORMAT",
        !DaSessionLogic.validateCommand(0x010003))
    check("tulis: allowlist umum TETAP menolak DOWNLOAD & FORMAT_PARTITION",
        !DaSessionLogic.validateCommand(0x010001) && !DaSessionLogic.validateCommand(0x010006))
    // Fixture B bedah scope-2: data DE AD BE EF -> checksum 0x338.
    val fixtureData = byteArrayOf(0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte())
    check("tulis: checksum aditif fixture = 0x338",
        DaSessionLogic.additiveChecksum16(fixtureData) == 0x338L,
        "0x${DaSessionLogic.additiveChecksum16(fixtureData).toString(16)}")
    val parts = DaSessionLogic.buildWriteChunkParts(fixtureData)
    check("tulis: triplet potongan = {0, checksum, data}",
        parts.size == 3 && hexOf(parts[0]) == "00000000" && hexOf(parts[1]) == "38030000" && parts[2].contentEquals(fixtureData),
        parts.map { hexOf(it) }.toString())
    // Params WRITE_DATA fixture B: eMMC User, addr 0x1000, size 4.
    val wparams = DaSessionLogic.buildFlashOpParams(1, 8, 0x1000, 4)
    check("tulis: FlashOpParams fixture B byte-identik",
        hexOf(wparams) == "01000000" + "08000000" + "0010000000000000" + "0400000000000000" + "00".repeat(32),
        hexOf(wparams))
    // Normalisasi SDMMC: kind mentah 2 -> storageTypeCode 1.
    val sdmmc = ByteArray(96)
    DaSessionLogic.putU32le(sdmmc, 0, 2)
    DaSessionLogic.putU32le(sdmmc, 4, 512)
    val sdInfo = DaSessionLogic.parseEmmcInfo(sdmmc)
    check("tulis: SDMMC terparse sebagai SDMMC", sdInfo?.kindLabel == "SDMMC")
    check("tulis: storageTypeCode SDMMC dinormalkan ke 1 (kedua acuan)",
        sdInfo?.storageTypeCode == 1L, "${sdInfo?.storageTypeCode}")
    val emmcRaw = ByteArray(96)
    DaSessionLogic.putU32le(emmcRaw, 0, 1)
    DaSessionLogic.putU32le(emmcRaw, 4, 512)
    check("tulis: storageTypeCode eMMC tetap 1",
        DaSessionLogic.parseEmmcInfo(emmcRaw)?.storageTypeCode == 1L)
    // Nama status baru dari audit byte sesi DA.
    check("status: 0xC0060003 bernama BROM_CMD_SEND_DA_FAILED",
        DaSessionLogic.statusName(0xC0060003) == "BROM_CMD_SEND_DA_FAILED")
    check("status: 0xC002002D bernama ANTI_ROLLBACK_VIOLATION",
        DaSessionLogic.statusName(0xC002002D) == "ANTI_ROLLBACK_VIOLATION")
    check("status: 0xC0030009 bernama INVALID_PMT",
        DaSessionLogic.statusName(0xC0030009) == "INVALID_PMT")
    // UFS: respons 200 byte memakai offset V2 (CID @34) — perilaku
    // lama & Penumbra sepakat di ukuran penuh ini.
    val ufs200 = ByteArray(200)
    DaSessionLogic.putU32le(ufs200, 0, 0x30)
    DaSessionLogic.putU32le(ufs200, 4, 4096)
    DaSessionLogic.putU64le(ufs200, 24, 0xEE5800000)
    for (i in 0 until 20) ufs200[34 + i] = (0xA0 + i).toByte()
    val ufsInfo = DaSessionLogic.parseUfsInfo(ufs200)
    check("ufs: respons 200 byte terparse V2 (LU2 + CID @34)",
        ufsInfo != null && ufsInfo.sections[2].second == 0xEE5800000L && ufsInfo.cidHex.startsWith("A0A1"),
        "${ufsInfo?.cidHex}")

    // ---------- F. Ikatan source ----------
    val mainSrc = File(args[0]).readText()
    val themeSrc = File(args[1]).readText()
    val gradleSrc = File(args[2]).readText()
    val daClientSrc = File(args[3]).readText()
    check("src: SearchBar pensiun bersama destinasi Cari (v1.3.4)", !mainSrc.contains("SearchBar("))
    check("src: MainActivity memakai SingleChoiceSegmentedButtonRow",
        mainSrc.contains("SingleChoiceSegmentedButtonRow"))
    check("src: MainActivity memakai AppNavLogic.isDark", mainSrc.contains("AppNavLogic.isDark"))
    // v1.3.6 (H — pengungkapan PEMBALIKAN pin): skema warna dinamis
    // DICABUT atas perintah user; tema kini palet arang monokrom
    // tetap. Pin lama ("Theme memakai dynamic…") dibalik menjadi
    // pin ketiadaan — perilaku yang dulu dipin kini dilarang.
    check("src: Theme TANPA dynamicDarkColorScheme (v1.3.6 H)", !themeSrc.contains("dynamicDarkColorScheme"))
    check("src: Theme TANPA dynamicLightColorScheme (v1.3.6 H)", !themeSrc.contains("dynamicLightColorScheme"))
    check("src: tidak ada header gradien lama", !mainSrc.contains("Brush.verticalGradient") && !mainSrc.contains("fun ScrollGradientHeader"))
    check("src: enum Tab lama hilang", !mainSrc.contains("enum class Tab("))
    check("src: penanda fungsional warisan utuh",
        mainSrc.contains("classicDaVerdict") && mainSrc.contains("shouldAutoRunDaChain") &&
            mainSrc.contains("invalidateStaleDaSession") && mainSrc.contains("GuardedCommandDialog") &&
            mainSrc.contains("BromLogStore"))
    check("src: catatan tulis DA jujur tampil di InfoHint DA Session (v1.3.6 C: pindah dari layar kerja)",
        mainSrc.contains("SENGAJA belum terhubung ke tombol"))
    // Pin versi DIPERBARUI mengikuti rilis (1.3.2/112 -> 1.3.4/114 -> 1.3.5/115),
    // pola yang sama seperti transisi sebelumnya; bukan pembalikan.
    check("src: versi 1.3.10 / versionCode 120",
        gradleSrc.contains("versionName = \"1.3.10\"") && gradleSrc.contains("versionCode = 120"))
    check("src: bootToDa2 membaca status ekor kedua (audit R2 #1)",
        daClientSrc.contains("tailStatus") && daClientSrc.contains("da2Stage = true"))
    check("src: metode tulis DA tergerbang tahap DA2",
        daClientSrc.contains("fun writeData(") && daClientSrc.contains("fun formatFlash(") &&
            daClientSrc.contains("writeGateOrLog"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
