import com.khajat.p661nrescue.usb.ProbeV142Logic
import com.khajat.p661nrescue.usb.DaSessionLogic
import java.io.File

// Uji offline v1.4.2 — bundel probe read-only baru.
//   args[0] = MT6833_2.bin nyata (kontainer terpin)
//   args[1] = DaSessionClient.kt produksi
//   args[2] = BromClient.kt produksi
//   args[3] = MainActivity.kt produksi
//   args[4] = build.gradle.kts aplikasi

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}

fun main(args: Array<String>) {
    val container = File(args[0]).readBytes()
    val clientSrc = File(args[1]).readText()
    val bromSrc = File(args[2]).readText()
    val mainSrc = File(args[3]).readText()
    val gradleSrc = File(args[4]).readText()

    // --- A. CATA mayor: konstanta + tabel vonis ---
    check("A1 CATA mayor code 0x00040009", ProbeV142Logic.CATA_MAJOR_CODE == 0x40009L)
    check("A2 langkah probe v2", ProbeV142Logic.DA1_PROBE_V2_STEPS == listOf("CATA_MAJOR", "UPLOAD_PGPT", "READ_DATA_FALLBACK"))
    check("A3 vonis READ", ProbeV142Logic.cataMajorVerdict(-1, 0x64, true, false) == ProbeV142Logic.CataMajorVerdict.READ)
    check("A4 vonis kategori bukan GPT didahulukan", ProbeV142Logic.cataMajorVerdict(-1, 0x65, true, false) == ProbeV142Logic.CataMajorVerdict.CATEGORY_NOT_GPT)
    check("A5 vonis REJECTED dari unsupportedSeen", ProbeV142Logic.cataMajorVerdict(-1, null, false, true) == ProbeV142Logic.CataMajorVerdict.REJECTED)
    check("A6 vonis REJECTED dari status cmd", ProbeV142Logic.cataMajorVerdict(0xC0010003, null, false, false) == ProbeV142Logic.CataMajorVerdict.REJECTED)
    check("A7 vonis TRANSPORT", ProbeV142Logic.cataMajorVerdict(-1, null, false, false) == ProbeV142Logic.CataMajorVerdict.TRANSPORT_FAILED)
    check("A8 selektor default 0", ProbeV142Logic.CATA_SELECTOR_DEFAULT == 0L)

    // --- B. Devinfo + reinit: urutan & opcode vs acuan ---
    check("B1 devinfo 6 langkah", ProbeV142Logic.DA1_DEVINFO_STEPS.size == 6)
    check("B2 devinfo kode persis acuan", ProbeV142Logic.DA1_DEVINFO_STEPS.map { it.code } == listOf(0x4000CL, 0x4000BL, 0x4000DL, 0x40008L, 0x40014L, 0x80007L))
    check("B3 semua kode devinfo lolos allowlist", ProbeV142Logic.DA1_DEVINFO_STEPS.all { DaSessionLogic.validateCommand(it.code) })
    check("B4 reinit 8 langkah urutan mtkclient", ProbeV142Logic.DA2_REINIT_STEPS.map { it.label } == listOf("GET_RAM_INFO", "GET_EMMC_INFO", "GET_UFS_INFO", "GET_CHIP_ID", "GET_DA_VERSION", "GET_RANDOM_ID", "GET_USB_SPEED", "GET_CONNECTION_AGENT"))
    check("B5 semua kode reinit lolos allowlist", ProbeV142Logic.DA2_REINIT_STEPS.all { DaSessionLogic.validateCommand(it.code) })
    check("B6 opcode tulis tetap tertolak", !DaSessionLogic.validateCommand(0x010004L) && !DaSessionLogic.validateCommand(0x010003L) && !DaSessionLogic.validateCommand(0x010001L))
    check("B7 ringkasan devinfo", ProbeV142Logic.devinfoSummary(listOf("GET_RAM_INFO" to true, "GET_HRID" to false)).startsWith("Probe devinfo DA1: 1/2"))
    check("B8 toleransi lanjut", ProbeV142Logic.devinfoContinues(5, 6))

    // --- C. Pemindai offline atas berkas nyata ---
    val hits = ProbeV142Logic.scanCarbonaraMarkers(container)
    check("C1 pindai menghasilkan 5 marker", hits.size == 5)
    check("C2 P3 positif-palsu ADA di DA ini (fakta berkas)", hits[4].second >= 0)
    check("C3 string '2nd DA address is invalid' absen", hits[3].second == -1)
    check("C4 modulus tecno.auth ADA di kontainer nyata", ProbeV142Logic.tecnoModulusPresent(container))
    check("C5 blob modulus SLA DA2 ADA di kontainer nyata", ProbeV142Logic.slaModulusPresent(container))
    check("C6 modulus absen di buffer acak", !ProbeV142Logic.tecnoModulusPresent(ByteArray(1024)) && !ProbeV142Logic.slaModulusPresent(ByteArray(1024)))
    check("C7 hex modulus 512 char", ProbeV142Logic.TECNO_AUTH_MODULUS_HEX.length == 512 && ProbeV142Logic.DA2_SLA_MODULUS_HEX.length == 512)
    check("C8 laporan memuat peringatan marker-saja", ProbeV142Logic.scannerReportLines(hits, true, true).any { it.contains("MARKER SAJA") })
    check("C9 indexOfBytes dasar", ProbeV142Logic.indexOfBytes(byteArrayOf(1, 2, 3, 4), byteArrayOf(3, 4)) == 2 && ProbeV142Logic.indexOfBytes(byteArrayOf(1), byteArrayOf(9)) == -1)

    // --- D. READ32 whitelist ---
    check("D1 alamat watchdog MT6833", ProbeV142Logic.WATCHDOG_ADDR_MT6833 == 0x10007000L)
    check("D2 hanya hwcode 0x989", ProbeV142Logic.read32Applies(0x989) && !ProbeV142Logic.read32Applies(0x6785) && !ProbeV142Logic.read32Applies(null))
    check("D3 status sah <= 0xFF", ProbeV142Logic.read32StatusOk(0) && ProbeV142Logic.read32StatusOk(0xFF) && !ProbeV142Logic.read32StatusOk(0x100) && !ProbeV142Logic.read32StatusOk(-1))
    check("D4 opcode READ32 0xD1", ProbeV142Logic.READ32_CMD == 0xD1)

    // --- E. Ikatan source ---
    check("E1 client punya CATA mayor", clientSrc.contains("readPartitionTblCataMajor"))
    check("E2 client punya devinfo probe", clientSrc.contains("runDa1DevinfoProbe"))
    check("E3 client punya reinit DA2", clientSrc.contains("runDa2ReinitReads"))
    check("E4 BromClient punya READ32 probe", bromSrc.contains("read32WatchdogProbe"))
    check("E5 MainActivity kabel probe v2", mainSrc.contains("Partition Table via DA1 v2"))
    check("E6 MainActivity kabel devinfo", mainSrc.contains("DA1 Devinfo Probe"))
    check("E7 MainActivity kabel reinit di 3b", mainSrc.contains("runDa2ReinitReads()"))
    check("E8 MainActivity kabel pemindai", mainSrc.contains("scannerReportLines"))
    check("E9 MainActivity kabel READ32", mainSrc.contains("read32WatchdogProbe()"))
    check("E10 tanpa INIT_EXT_RAM crafted di jalur probe baru", !clientSrc.contains("runDa1DevinfoProbe") || !mainSrc.contains("emi_count"))

    // --- J. Versi ---
    check("J1 versionName 1.4.13", gradleSrc.contains("versionName = \"1.4.13\""))
    check("J2 versionCode 134", gradleSrc.contains("versionCode = 134"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
