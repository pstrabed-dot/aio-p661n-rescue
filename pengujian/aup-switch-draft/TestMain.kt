import com.khajat.p661nrescue.usb.AupSwitchLogic

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}
fun le(vararg dwords: Int): ByteArray {
    val out = ByteArray(dwords.size * 4)
    for ((i, d) in dwords.withIndex()) {
        out[i * 4] = (d and 0xFF).toByte()
        out[i * 4 + 1] = ((d shr 8) and 0xFF).toByte()
        out[i * 4 + 2] = ((d shr 16) and 0xFF).toByte()
        out[i * 4 + 3] = ((d shr 24) and 0xFF).toByte()
    }
    return out
}

fun main() {
    // --- Payload: byte persis, dibuktikan dua jalur independen ---
    // Jalur 1: hex string .rdata AUP. Jalur 2: dword LE dari tabel
    // laporan bedah (4,1,1 / 4,1,0xC0000001 / 6,1,0xC0000001,0x8000).
    check("P1 panjang 12", AupSwitchLogic.PAYLOAD_1.size == 12)
    check("P2 panjang 12", AupSwitchLogic.PAYLOAD_2.size == 12)
    check("P3 panjang 16", AupSwitchLogic.PAYLOAD_3.size == 16)
    check("P1 == dword LE (4,1,1)", AupSwitchLogic.PAYLOAD_1.contentEquals(le(4, 1, 1)))
    check("P2 == dword LE (4,1,0xC0000001)", AupSwitchLogic.PAYLOAD_2.contentEquals(le(4, 1, 0xC0000001.toInt())))
    check("P3 == dword LE (6,1,0xC0000001,0x8000)", AupSwitchLogic.PAYLOAD_3.contentEquals(le(6, 1, 0xC0000001.toInt(), 0x8000)))
    check("hex P1 persis string AUP", AupSwitchLogic.PAYLOAD_1_HEX == "040000000100000001000000")
    check("hex P2 persis string AUP", AupSwitchLogic.PAYLOAD_2_HEX == "0400000001000000010000C0")
    check("hex P3 persis string AUP", AupSwitchLogic.PAYLOAD_3_HEX == "0600000001000000010000C000800000")
    check("token FASTBOOT 8 byte ASCII", AupSwitchLogic.TOKEN_FASTBOOT.contentEquals("FASTBOOT".toByteArray(Charsets.US_ASCII)) && AupSwitchLogic.TOKEN_FASTBOOT.size == 8)
    check("token DISCONNECT 10 byte ASCII", AupSwitchLogic.TOKEN_DISCONNECT.size == 10 && String(AupSwitchLogic.TOKEN_DISCONNECT, Charsets.US_ASCII) == "DISCONNECT")
    check("banner READY 5 byte", AupSwitchLogic.READY_BANNER.size == 5)

    // --- Urutan langkah persis disassembly ---
    val seq = AupSwitchLogic.sequence()
    check("urutan 8 langkah", seq.size == 8)
    val labels = seq.map {
        when (it) {
            is AupSwitchLogic.Step.Write -> "W:" + it.label
            is AupSwitchLogic.Step.ReadResponse -> "R:" + it.maxBytes
        }
    }
    check(
        "urutan = FASTBOOT,P1,P2,P3,R13,P1-ulang,R13,DISCONNECT",
        labels == listOf("W:FASTBOOT", "W:P1", "W:P2", "W:P3", "R:13", "W:P1-ulang", "R:13", "W:DISCONNECT"),
    )
    val totalWrite = seq.filterIsInstance<AupSwitchLogic.Step.Write>().sumOf { it.data.size }
    check("total byte tulisan 70", totalWrite == 70)
    val reads = seq.filterIsInstance<AupSwitchLogic.Step.ReadResponse>()
    check("dua baca respons, 13 byte, timeout 1000", reads.size == 2 && reads.all { it.maxBytes == 13 && it.timeoutMs == 1000L })
    val p1ulang = (seq[5] as AupSwitchLogic.Step.Write).data
    check("langkah 6 = P1 yang sama persis", p1ulang.contentEquals(AupSwitchLogic.PAYLOAD_1))

    // --- ReadyScanner ---
    fun scan(chunks: List<String>): Boolean {
        val s = AupSwitchLogic.ReadyScanner()
        var r = false
        for (c in chunks) { val b = c.toByteArray(Charsets.US_ASCII); if (s.feed(b, b.size)) r = true }
        return r
    }
    check("READY satu potong", scan(listOf("READY")))
    check("READY terpotong RE+ADY", scan(listOf("RE", "ADY")))
    check("READY terpotong huruf per huruf", scan(listOf("R", "E", "A", "D", "Y")))
    check("READY sesudah noise", scan(listOf("xxREADYyy")))
    check("READY ganda (READYREADY)", scan(listOf("READYREADY")))
    check("READY nyambung antar potong dengan noise", scan(listOf("abR", "EADYzz")))
    check("READX bukan READY", !scan(listOf("READX")))
    check("REA saja belum", !scan(listOf("REA")))
    check("ready huruf kecil bukan", !scan(listOf("ready")))
    check("kosong bukan", !scan(listOf("")))
    check("indeks READY di buffer", AupSwitchLogic.readyIndexIn("abREADY".toByteArray(Charsets.US_ASCII), 7) == 2)
    check("indeks -1 bila tak ada", AupSwitchLogic.readyIndexIn("abREAD".toByteArray(Charsets.US_ASCII), 6) == -1)

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
