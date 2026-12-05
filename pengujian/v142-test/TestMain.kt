import com.khajat.p661nrescue.usb.AupSwitchLogic
import java.io.File

// Uji offline v1.4.1 — integrasi switch READY (AupSwitchLogic) ke
// PreloaderBurst. Bagian logika = 29 asersi draft aup-switch-draft
// apa adanya. Bagian SRC mengikat integrasi di source produksi:
//   args[0] = PreloaderBurst.kt produksi
//   args[1] = AupSwitchLogic.kt produksi
//   args[2] = build.gradle.kts aplikasi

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

fun main(args: Array<String>) {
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

    // --- SRC: ikatan integrasi PreloaderBurst produksi ---
    val burstSrc = File(args[0]).readText()
    val logicSrc = File(args[1]).readText()
    val gradleSrc = File(args[2]).readText()
    val bodyStart = burstSrc.indexOf("private fun tryAupSwitch")
    check("SRC tryAupSwitch ada di PreloaderBurst", bodyStart >= 0)
    val body = if (bodyStart >= 0) burstSrc.substring(bodyStart) else ""
    val scanIdx = body.indexOf("AupSwitchLogic.ReadyScanner()")
    val guardIdx = body.indexOf("if (!scanner.found) return null")
    val seqIdx = body.indexOf("AupSwitchLogic.sequence()")
    check("SRC scanner dipakai di tryAupSwitch", scanIdx >= 0)
    check("SRC sequence dipakai di tryAupSwitch", seqIdx >= 0)
    check("SRC scanner sebelum sequence", scanIdx >= 0 && seqIdx > scanIdx)
    check("SRC gerbang READY: guard return null sebelum sequence", guardIdx > scanIdx && seqIdx > guardIdx)
    check("SRC jendela READY dari konstanta logika", body.contains("AupSwitchLogic.READY_WINDOW_MS") && body.contains("AupSwitchLogic.READ_CHUNK_TIMEOUT_MS"))
    check("SRC Write wajib utuh (written != size membatalkan)", body.contains("if (written != step.data.size)"))
    check("SRC sukses switch dipetakan ke DeviceGone(aupWrites)", burstSrc.contains("return Result.DeviceGone(aupWrites)"))
    check("SRC tepat satu titik panggil tryAupSwitch", burstSrc.split("tryAupSwitch(connection").size - 1 == 1)
    // v1.4.3 SENGAJA DIBALIK: penanda "satu percobaan per burst"
    // (aupAttempted v1.4.1) diganti daftar per-interface
    // SwitchReadyV2Logic — percobaan kini satu kali PER INTERFACE
    // per burst. Asersi lama diganti asersi bentuk barunya.
    check("SRC penanda per-interface v2 (switchAttemptedIfaces)", burstSrc.contains("switchAttemptedIfaces") && burstSrc.contains("SwitchReadyV2Logic.shouldAttemptOnInterface") && !burstSrc.contains("aupAttempted"))
    val callIdx = burstSrc.indexOf("tryAupSwitch(connection")
    val burstWriteIdx = burstSrc.indexOf("val written = connection.bulkTransfer(outEndpoint, payload, payload.size, 120)")
    check("SRC fallback burst tetap ada sesudah titik panggil switch", callIdx >= 0 && burstWriteIdx > callIdx && burstSrc.contains("ForceFastbootLogic.burstAction("))
    val logLinesAup = burstSrc.lines().filter { it.contains("log(") }.any { it.contains("AUP") }
    check("SRC tidak ada kata AUP di baris log PreloaderBurst", !logLinesAup)
    val terlarang = listOf("gaya Penumbra", "baca-saja", "Baca-Saja", "setara AUP")
    check("SRC frasa terlarang nol di dua file integrasi", terlarang.none { burstSrc.contains(it) || logicSrc.contains(it) })
    check("SRC versi aplikasi 1.4.13 / 134 (label diperbarui v1.4.13)", gradleSrc.contains("versionName = \"1.4.13\"") && gradleSrc.contains("versionCode = 134"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
