import com.khajat.p661nrescue.usb.CdcAcm

var failures = 0
fun check(name: String, cond: Boolean, detail: String = "") {
    println((if (cond) "PASS" else "FAIL") + "  " + name + if (detail.isNotEmpty()) "  [$detail]" else "")
    if (!cond) failures++
}

fun hex(b: ByteArray): String = b.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

fun main() {
    // ---------- (a) paket SET_LINE_CODING ----------
    val lc = CdcAcm.lineCoding1152008N1()
    check(
        "line coding 115200 8N1 = 00 C2 01 00 00 00 08",
        lc.contentEquals(byteArrayOf(0x00, 0xC2.toByte(), 0x01, 0x00, 0x00, 0x00, 0x08)),
        hex(lc),
    )
    check("line coding panjang tepat 7 byte", lc.size == 7)
    // baud lain: 9600 = 0x2580 -> LE 80 25 00 00
    val lc9600 = CdcAcm.buildLineCoding(9600, 8, 0, 0)
    check(
        "line coding 9600 8N1 = 80 25 00 00 00 00 08",
        lc9600.contentEquals(byteArrayOf(0x80.toByte(), 0x25, 0x00, 0x00, 0x00, 0x00, 0x08)),
        hex(lc9600),
    )
    // variasi format: 115200, 7 data bit, 2 stop bit (bCharFormat=2), parity even (2)
    val lcVar = CdcAcm.buildLineCoding(115200, 7, 2, 2)
    check(
        "line coding variasi: byte format/parity/databits benar",
        lcVar[4].toInt() == 2 && lcVar[5].toInt() == 2 && lcVar[6].toInt() == 7,
        hex(lcVar),
    )

    // ---------- (b) konstanta permintaan kontrol ----------
    check("SET_LINE_CODING = 0x20", CdcAcm.REQUEST_SET_LINE_CODING == 0x20)
    check("SET_CONTROL_LINE_STATE = 0x22", CdcAcm.REQUEST_SET_CONTROL_LINE_STATE == 0x22)
    check("requestType kelas-interface = 0x21", CdcAcm.REQUEST_TYPE_CLASS_INTERFACE == 0x21)
    check("DTR bit = 0x01", CdcAcm.CONTROL_DTR == 0x01)
    check("interval burst = 50 ms (samakan referensi)", CdcAcm.BURST_INTERVAL_MS == 50L)

    // ---------- (c) pemilihan interface dari deskriptor sintetis ----------
    // Perangkat preloader MTK tipikal: iface 0 = komunikasi CDC (ACM,
    // interrupt IN saja), iface 1 = data CDC (bulk IN+OUT).
    val mtkPreloader = listOf(
        CdcAcm.IfaceDesc(0, 0x02, 0x02, 0x01, hasBulkOut = false, hasBulkIn = false),
        CdcAcm.IfaceDesc(1, 0x0A, 0x00, 0x00, hasBulkOut = true, hasBulkIn = true),
    )
    check("MTK preloader: comm terpilih iface 0", CdcAcm.selectCommInterface(mtkPreloader)?.id == 0)
    check("MTK preloader: data terpilih iface 1 (CDC data)", CdcAcm.selectDataInterface(mtkPreloader)?.id == 1)

    // Perangkat vendor murni (tanpa CDC): data jatuh ke vendor yang bisa ditulisi, comm null.
    val vendorOnly = listOf(
        CdcAcm.IfaceDesc(0, 0xFF, 0x42, 0x03, hasBulkOut = true, hasBulkIn = true),
    )
    check("vendor-only: comm null (fallback)", CdcAcm.selectCommInterface(vendorOnly) == null)
    check("vendor-only: data terpilih iface 0", CdcAcm.selectDataInterface(vendorOnly)?.id == 0)

    // CDC data didahulukan atas vendor walau vendor muncul lebih dulu.
    val mixed = listOf(
        CdcAcm.IfaceDesc(0, 0xFF, 0x00, 0x00, hasBulkOut = true, hasBulkIn = true),
        CdcAcm.IfaceDesc(1, 0x02, 0x02, 0x01, hasBulkOut = false, hasBulkIn = false),
        CdcAcm.IfaceDesc(2, 0x0A, 0x00, 0x00, hasBulkOut = true, hasBulkIn = true),
    )
    check("campuran: data CDC (iface 2) mengalahkan vendor (iface 0)", CdcAcm.selectDataInterface(mixed)?.id == 2)
    check("campuran: comm terpilih iface 1", CdcAcm.selectCommInterface(mixed)?.id == 1)

    // Comm non-ACM tetap dipilih bila hanya itu yang ada (kelas COMM lain).
    val commNonAcm = listOf(
        CdcAcm.IfaceDesc(0, 0x02, 0x00, 0x00, hasBulkOut = false, hasBulkIn = false),
        CdcAcm.IfaceDesc(1, 0x0A, 0x00, 0x00, hasBulkOut = true, hasBulkIn = true),
    )
    check("comm non-ACM tetap terpilih", CdcAcm.selectCommInterface(commNonAcm)?.id == 0)

    // ACM didahulukan atas comm lain.
    val twoComm = listOf(
        CdcAcm.IfaceDesc(0, 0x02, 0x00, 0x00, hasBulkOut = false, hasBulkIn = false),
        CdcAcm.IfaceDesc(1, 0x02, 0x02, 0x01, hasBulkOut = false, hasBulkIn = false),
    )
    check("dua comm: ACM (iface 1) didahulukan", CdcAcm.selectCommInterface(twoComm)?.id == 1)

    // Tidak ada yang bisa ditulisi -> data null.
    val noWritable = listOf(
        CdcAcm.IfaceDesc(0, 0x02, 0x02, 0x01, hasBulkOut = false, hasBulkIn = false),
    )
    check("tanpa bulk OUT: data null", CdcAcm.selectDataInterface(noWritable) == null)
    check("daftar kosong: comm & data null",
        CdcAcm.selectCommInterface(emptyList()) == null && CdcAcm.selectDataInterface(emptyList()) == null)

    println(if (failures == 0) "\nSEMUA UJI LULUS" else "\n$failures UJI GAGAL")
    if (failures > 0) kotlin.system.exitProcess(1)
}
