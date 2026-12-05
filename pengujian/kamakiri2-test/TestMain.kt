import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.DaPatchLogic
import com.khajat.p661nrescue.usb.Kamakiri2Logic
import java.io.File

// Uji offline v1.4.14 — BROM Patch (Kamakiri2).
// Cakupan: tabel parameter 0x989, pin payload, vonis per langkah,
// gerbang sesi (BROM 0x0003 saja + penolakan preloader bernama),
// urutan langkah di BromClient, verifyPair pada kontainer nyata
// (termasuk 0x10A4C yang dirusak), ikatan source produksi, pin versi.
// args: [0]=MT6833_2-PAIR-KAMAKIRI.bin [1]=MainActivity.kt
//       [2]=app/build.gradle.kts [3]=BromClient.kt [4]=DaPatchLogic.kt

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, detail: String = "") {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name${if (detail.isEmpty()) "" else " | $detail"}") }
}

fun main(args: Array<String>) {
    val pairBytes = File(args[0]).readBytes()
    val mainSrc = File(args[1]).readText()
    val gradleSrc = File(args[2]).readText()
    val bromSrc = File(args[3]).readText()
    val patchSrc = File(args[4]).readText()

    // ---------- P: tabel parameter & pin ----------
    check("P1 HW code 0x989", Kamakiri2Logic.HW_CODE == 0x989)
    check("P2 WDT 0x10007000", Kamakiri2Logic.WDT == 0x10007000)
    check("P3 PTR_USBDL 0xDFE0", Kamakiri2Logic.PTR_USBDL == 0xDFE0)
    check("P4 PTR_DA 0xE4A0", Kamakiri2Logic.PTR_DA == 0xE4A0)
    check("P5 payload addr 0x100A00", Kamakiri2Logic.PAYLOAD_ADDR == 0x100A00)
    check("P6 tabel parameter memuat 8 entri", Kamakiri2Logic.PARAMS_0X989.size == 8, "size=${Kamakiri2Logic.PARAMS_0X989.size}")
    check("P7 tabel memuat WDT & PATCH_OFFSET",
        Kamakiri2Logic.PARAMS_0X989.any { it.name == "WDT" && it.value == 0x10007000L } &&
            Kamakiri2Logic.PARAMS_0X989.any { it.name == "PATCH_OFFSET" && it.value == 0x10A4CL })
    check("P8 payload 612 byte", Kamakiri2Logic.PAYLOAD_SIZE == 612)
    check("P9 pin SHA payload", Kamakiri2Logic.PAYLOAD_SHA256 ==
        "921590545eadd986ebdb152e268afea672e0d0930c43a0b25c5743623569ef03")
    check("P10 pin SHA payload == LinecodeLogic", Kamakiri2Logic.PAYLOAD_SHA256 == LinecodeLogicConst.PAYLOAD_SHA256)
    check("P11 pin ukuran kontainer", Kamakiri2Logic.PAIR_SIZE == 771152)
    check("P12 pin SHA kontainer", Kamakiri2Logic.PAIR_SHA256 ==
        "ca053daf6c8bf899c2cc25d6b2c83b936d04605fd60381e12faae30048c2b208")
    check("P13 pin SHA DA1", Kamakiri2Logic.DA1_SHA256 ==
        "2e6406aa8586352111d4b14eec7bc1d071ba6eea65022a0cfd8a410aed99b25a")
    check("P14 pin SHA DA2 nosig", Kamakiri2Logic.DA2_NOSIG_SHA256 ==
        "c2d316853cc9ff1a4c3b31e85f42051946df3a564069293c27cd68536115f30c")
    check("P15 offset patch 0x10A4C", Kamakiri2Logic.PATCH_OFFSET == 0x10A4C)
    check("P16 penanda patch 00 20 70 47", Kamakiri2Logic.isPatchMarker(byteArrayOf(0, 0x20, 0x70, 0x47)))
    check("P17 ACK di kabel = A1 A2 A3 A4",
        Kamakiri2Logic.ACK_WIRE.contentEquals(byteArrayOf(0xA1.toByte(), 0xA2.toByte(), 0xA3.toByte(), 0xA4.toByte())))
    check("P18 ACK tafsir LE 0xA4A3A2A1", Kamakiri2Logic.ACK_WORD_LE == 0xA4A3A2A1.toInt())
    check("P19 handshake kirim A0 0A 50 05",
        Kamakiri2Logic.HANDSHAKE_SEND.contentEquals(byteArrayOf(0xA0.toByte(), 0x0A, 0x50, 0x05)))
    check("P20 gema handshake 5F F5 AF FA",
        Kamakiri2Logic.HANDSHAKE_ECHO.contentEquals(byteArrayOf(0x5F, 0xF5.toByte(), 0xAF.toByte(), 0xFA.toByte())))

    // ---------- V: vonis per langkah ----------
    check("V1 payload benar = OK", Kamakiri2Logic.payloadVerdict(612, Kamakiri2Logic.PAYLOAD_SHA256) == Kamakiri2Logic.StepVerdict.OK)
    check("V2 payload ukuran salah = GAGAL", Kamakiri2Logic.payloadVerdict(611, Kamakiri2Logic.PAYLOAD_SHA256) == Kamakiri2Logic.StepVerdict.GAGAL)
    check("V3 payload hash salah = GAGAL", Kamakiri2Logic.payloadVerdict(612, "00") == Kamakiri2Logic.StepVerdict.GAGAL)
    check("V4 gema benar = OK", Kamakiri2Logic.handshakeEchoVerdict(Kamakiri2Logic.HANDSHAKE_ECHO) == Kamakiri2Logic.StepVerdict.OK)
    check("V5 gema salah = GAGAL", Kamakiri2Logic.handshakeEchoVerdict(byteArrayOf(1, 2, 3, 4)) == Kamakiri2Logic.StepVerdict.GAGAL)
    check("V6 gema tidak terbaca = TRANSPORT", Kamakiri2Logic.handshakeEchoVerdict(null) == Kamakiri2Logic.StepVerdict.TRANSPORT)
    check("V7 ACK benar = OK", Kamakiri2Logic.ackVerdict(Kamakiri2Logic.ACK_WIRE) == Kamakiri2Logic.StepVerdict.OK)
    check("V8 ACK terbalik (A4 A3 A2 A1) = GAGAL",
        Kamakiri2Logic.ackVerdict(byteArrayOf(0xA4.toByte(), 0xA3.toByte(), 0xA2.toByte(), 0xA1.toByte())) == Kamakiri2Logic.StepVerdict.GAGAL)
    check("V9 ACK tidak terbaca = TRANSPORT", Kamakiri2Logic.ackVerdict(null) == Kamakiri2Logic.StepVerdict.TRANSPORT)
    check("V10 gabungan: TRANSPORT menang", Kamakiri2Logic.combine(
        Kamakiri2Logic.StepVerdict.OK, Kamakiri2Logic.StepVerdict.GAGAL, Kamakiri2Logic.StepVerdict.TRANSPORT) == Kamakiri2Logic.StepVerdict.TRANSPORT)
    check("V11 gabungan: GAGAL sesudah TRANSPORT absen", Kamakiri2Logic.combine(
        Kamakiri2Logic.StepVerdict.OK, Kamakiri2Logic.StepVerdict.GAGAL) == Kamakiri2Logic.StepVerdict.GAGAL)
    check("V12 gabungan semua OK", Kamakiri2Logic.combine(
        Kamakiri2Logic.StepVerdict.OK, Kamakiri2Logic.StepVerdict.OK) == Kamakiri2Logic.StepVerdict.OK)

    // ---------- G: gerbang sesi ----------
    fun gate(
        session: Boolean = true,
        hs: Boolean = true,
        stage: BromReadOnlyLogic.MtkStage? = BromReadOnlyLogic.MtkStage.BROM,
        hw: Int? = 0x989,
        payload: Boolean = true,
        pair: Boolean = true,
        busy: Boolean = false,
    ) = Kamakiri2Logic.gate(session, hs, stage, hw, payload, pair, if (pair) null else "pasangan ditolak", busy)

    check("G1 BROM 0x0003 + semua benar = terbuka", gate().open)
    check("G2 sesi preloader DITOLAK", gate(stage = BromReadOnlyLogic.MtkStage.PRELOADER).reason == Kamakiri2Logic.GateReason.PRELOADER_SESSION)
    check("G3 teks preloader persis",
        gate(stage = BromReadOnlyLogic.MtkStage.PRELOADER).text ==
            "Butuh BROM (0x0003). Sesi preloader tidak cukup — pakai unit yang jatuh sendiri ke BROM.")
    check("G4 preloader menang atas pasangan buruk",
        gate(stage = BromReadOnlyLogic.MtkStage.PRELOADER, pair = false).text == Kamakiri2Logic.PRELOADER_REJECTION)
    check("G5 DA mode ditolak", gate(stage = BromReadOnlyLogic.MtkStage.DA_MODE).reason == Kamakiri2Logic.GateReason.NOT_BROM)
    check("G6 tanpa sesi ditolak", gate(session = false).reason == Kamakiri2Logic.GateReason.NO_SESSION)
    check("G7 handshake gagal ditolak", gate(hs = false).reason == Kamakiri2Logic.GateReason.NO_SESSION)
    check("G8 HW code lain ditolak", gate(hw = 0x6833).reason == Kamakiri2Logic.GateReason.HW_MISMATCH)
    check("G9 HW belum terbaca (null) tidak memblokir", gate(hw = null).open)
    check("G10 payload rusak mengunci", gate(payload = false).reason == Kamakiri2Logic.GateReason.PAYLOAD_UNVERIFIED)
    check("G11 pasangan buruk mengunci", gate(pair = false).reason == Kamakiri2Logic.GateReason.DA_NOT_PAIR)
    check("G12 sibuk mengunci", gate(busy = true).reason == Kamakiri2Logic.GateReason.BUSY)

    // ---------- B: urutan langkah di BromClient ----------
    val iPayload = bromSrc.indexOf("Kamakiri2Logic.payloadVerdict")
    val iReadPtr = bromSrc.indexOf("daRead(LinecodeLogic.PTR_USBDL, 4, wValue)", iPayload.coerceAtLeast(0))
    val iWritePayload = bromSrc.indexOf("daWrite(Kamakiri2Logic.PAYLOAD_ADDR, payload, true, wValue)", iReadPtr.coerceAtLeast(0))
    val iWritePtr = bromSrc.indexOf("daWrite(ptrSend, addrBytes, false, wValue)", iWritePayload.coerceAtLeast(0))
    val iHandshake = bromSrc.indexOf("write(Kamakiri2Logic.HANDSHAKE_SEND, 2000)", iWritePtr.coerceAtLeast(0))
    val iAck = bromSrc.indexOf("Kamakiri2Logic.ackVerdict(ack)", iHandshake.coerceAtLeast(0))
    check("B1 payload diverifikasi lebih dulu", iPayload >= 0)
    check("B2 urutan: verifikasi < baca ptr < tulis payload < tulis ptr < handshake < ACK",
        iPayload >= 0 && iReadPtr > iPayload && iWritePayload > iReadPtr &&
            iWritePtr > iWritePayload && iHandshake > iWritePtr && iAck > iHandshake)
    check("B3 kamakiri tidak memakai SEND_DA",
        !bromSrc.substring(iPayload.coerceAtLeast(0), iAck.coerceAtLeast(0)).contains("sendDa"))
    check("B4 overload SEND_DA region pasangan ada",
        bromSrc.contains("fun sendDa(da1: ByteArray, sigLen: Int, sendAddr: Int): Boolean"))
    check("B5 overload memakai sendDaImage",
        bromSrc.contains("return sendDaImage(da1, sigLen, sendAddr)"))

    // ---------- C: verifyPair pada kontainer nyata ----------
    check("C1 ukuran kontainer di disk", pairBytes.size == Kamakiri2Logic.PAIR_SIZE, "size=${pairBytes.size}")
    val verdict = DaPatchLogic.verifyPair(pairBytes)
    check("C2 verifyPair = Ok", verdict is DaPatchLogic.PairVerdict.Ok, verdict.toString())
    if (verdict is DaPatchLogic.PairVerdict.Ok) {
        val ev = verdict.evidence
        check("C3 SHA kontainer", ev.containerSha256 == Kamakiri2Logic.PAIR_SHA256, ev.containerSha256)
        check("C4 SHA DA1", ev.da1Sha256 == Kamakiri2Logic.DA1_SHA256, ev.da1Sha256)
        check("C5 SHA DA2 nosig", ev.da2NoSigSha256 == Kamakiri2Logic.DA2_NOSIG_SHA256, ev.da2NoSigSha256)
        check("C6 0x10A4C = 00 20 70 47", ev.patchAt10A4C == "00 20 70 47", ev.patchAt10A4C)
        check("C7 binding true", ev.bindingOk)
        check("C8 slot hash 0x3B740 / mode 2", ev.hashPos == 0x3B740 && ev.hashMode == 2, "pos=${ev.hashPos} mode=${ev.hashMode}")
        check("C9 anti-rollback nol", ev.antiRollbackZeroed)
        check("C10 alamat DA2 0x40000000", ev.da2Addr == 0x40000000L)
        check("C11 sig DA1 256", ev.da1SigLen == 256)
        check("C12 DA2 nosig 421724 byte", verdict.pair.da2PatchedNoSig.size == 421724, "size=${verdict.pair.da2PatchedNoSig.size}")
        check("C13 marker di pair", Kamakiri2Logic.hasPatchMarker(verdict.pair.da2PatchedNoSig))
        check("C14 hash DA1 pair utuh", DaPatchLogic.sha256Hex(verdict.pair.da1Patched) == Kamakiri2Logic.DA1_SHA256)
    } else {
        repeat(14) { check("C${it + 3} (dilewati: verifyPair bukan Ok)", false) }
    }

    // ---------- D: 0x10A4C dirusak ----------
    val corrupted = pairBytes.copyOf()
    val markerFileOffset = Kamakiri2Logic.DA2_OFFSET + Kamakiri2Logic.PATCH_OFFSET
    corrupted[markerFileOffset] = (corrupted[markerFileOffset].toInt() xor 0xFF).toByte()
    val bad = DaPatchLogic.verifyPair(corrupted)
    check("D1 0x10A4C dirusak = Rejected", bad is DaPatchLogic.PairVerdict.Rejected)
    if (bad is DaPatchLogic.PairVerdict.Rejected) {
        check("D2 alasan menyebut 0x10A4C", bad.reasons.any { it.contains("0x10A4C") }, bad.reasons.joinToString("; "))
        check("D3 alasan menyebut penanda patch", bad.reasons.any { it.contains("00 20 70 47") }, bad.reasons.joinToString("; "))
    } else {
        check("D2 alasan menyebut 0x10A4C", false)
        check("D3 alasan menyebut penanda patch", false)
    }
    val headerCorrupt = pairBytes.copyOf()
    headerCorrupt[0x64] = (headerCorrupt[0x64].toInt() xor 0x01).toByte()
    check("D4 byte header diubah = Rejected", DaPatchLogic.verifyPair(headerCorrupt) is DaPatchLogic.PairVerdict.Rejected)

    // ---------- S: ikatan source produksi ----------
    check("S1 MainActivity memakai gerbang Kamakiri2", mainSrc.contains("Kamakiri2Logic.gate("))
    check("S2 MainActivity memanggil brom.kamakiri(payload, t1WValue)",
        mainSrc.contains("brom.kamakiri(payload, t1WValue)"))
    check("S3 MainActivity memakai overload SEND_DA pasangan",
        mainSrc.contains("brom.sendDa(pair.da1Patched, pair.da1SigLen.toInt(), Kamakiri2Logic.DA_LOAD_ADDR)"))
    check("S4 daSentPatched = true di jalur ini", mainSrc.contains("daSentPatched = true"))
    check("S5 kamakiriPair = verified", mainSrc.contains("kamakiriPair = verified"))
    check("S6 3b memakai da2PatchedNoSig pasangan",
        mainSrc.contains("kPair.pair.da2PatchedNoSig"))
    check("S7 3b memeriksa 0x10A4C sebelum BOOT_TO",
        mainSrc.indexOf("0x10A4C = 00 20 70 47 terverifikasi sebelum BOOT_TO") in 0 until mainSrc.indexOf("session.bootToDa2"))
    check("S8 tombol Experimental ada", mainSrc.contains("Run BROM Patch (Kamakiri2) — Experimental"))
    check("S9 penolakan preloader ada dan persis",
        Kamakiri2Logic.PRELOADER_REJECTION == "Butuh BROM (0x0003). Sesi preloader tidak cukup — pakai unit yang jatuh sendiri ke BROM." && mainSrc.contains("Kamakiri2Logic.gate("))
    check("S10 tidak ada perintah crash preloader di source",
        !mainSrc.contains("crash_preloader") && !mainSrc.contains("CRASH_PRELOADER"))
    check("S11 DaPatchLogic punya verifyPair", patchSrc.contains("fun verifyPair(container: ByteArray): PairVerdict"))

    // ---------- R: pin versi ----------
    check("R1 versionName 1.4.14", gradleSrc.contains("versionName = \"1.4.14\""))
    check("R2 versionCode 135", gradleSrc.contains("versionCode = 135"))

    println("TOTAL: $pass PASS, $fail FAIL")
    if (fail > 0) kotlin.system.exitProcess(1)
}

/** Salinan pin Linecode yang dibandingkan — harness tidak mengompilasi LinecodeLogic. */
object LinecodeLogicConst {
    const val PAYLOAD_SHA256 = "921590545eadd986ebdb152e268afea672e0d0930c43a0b25c5743623569ef03"
}
