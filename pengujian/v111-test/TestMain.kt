import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.CdcAcm

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS  $name") }
    else { fail++; println("FAIL  $name  $extra") }
}

fun main() {
    val L = BromReadOnlyLogic
    val inv = { b: Byte -> (b.toInt() xor 0xFF).toByte() }

    // ------------------------------------------------------------------
    // Perubahan 1 — gema handshake TERBALIK (akar masalah v1.1.0):
    // mtkclient Port.py expected_echo = ~b & 0xFF untuk start-command
    // A0 0A 50 05 -> 5F F5 AF FA, sama untuk BROM & preloader.
    // ------------------------------------------------------------------
    check("gema: 0xA0 -> 0x5F", L.expectedHandshakeEcho(0xA0.toByte()) == 0x5F.toByte())
    check("gema: 0x0A -> 0xF5", L.expectedHandshakeEcho(0x0A) == 0xF5.toByte())
    check("gema: 0x50 -> 0xAF", L.expectedHandshakeEcho(0x50) == 0xAF.toByte())
    check("gema: 0x05 -> 0xFA", L.expectedHandshakeEcho(0x05) == 0xFA.toByte())
    check("gema: 0x00 -> 0xFF", L.expectedHandshakeEcho(0x00) == 0xFF.toByte())
    check("gema: 0xFF -> 0x00", L.expectedHandshakeEcho(0xFF.toByte()) == 0x00.toByte())
    check(
        "gema: invert benar untuk semua 256 nilai byte",
        (0..255).all { v -> L.expectedHandshakeEcho(v.toByte()) == inv(v.toByte()) },
    )
    check(
        "gema: tidak pernah identik byte kirim (regresi aturan v1.1.0)",
        (0..255).all { v -> L.expectedHandshakeEcho(v.toByte()) != v.toByte() },
    )

    // Rencana BROM: byte kirim TIDAK berubah, gema yang diharapkan terbalik.
    val bromPlan = L.handshakePlan(BromReadOnlyLogic.HandshakeVariant.BROM)
    check(
        "rencana BROM: byte kirim tetap A0 0A 50 05",
        bromPlan.map { it.byte } == listOf(0xA0.toByte(), 0x0A, 0x50, 0x05),
        "actual=$bromPlan",
    )
    check("rencana BROM: semua langkah bergema", bromPlan.all { it.expectEcho })
    check(
        "rencana BROM: gema diharapkan 5F F5 AF FA",
        bromPlan.map { it.expectedEcho } == listOf(0x5F.toByte(), 0xF5.toByte(), 0xAF.toByte(), 0xFA.toByte()),
        "actual=${bromPlan.map { it.expectedEcho }}",
    )

    // Rencana PRELOADER: byte pra-kirim tanpa gema SEKALI di depan,
    // lalu urutan bergema yang sama dengan gema terbalik yang sama.
    val prePlan = L.handshakePlan(BromReadOnlyLogic.HandshakeVariant.PRELOADER)
    check("rencana PRELOADER: 5 langkah (1 pra-kirim + 4 bergema)", prePlan.size == 5, "actual=${prePlan.size}")
    check(
        "rencana PRELOADER: langkah pertama 0xA0 TANPA gema (pra-kirim, di luar retry)",
        prePlan[0].byte == 0xA0.toByte() && !prePlan[0].expectEcho,
    )
    check(
        "rencana PRELOADER: byte di kabel = A0 A0 0A 50 05 (urutan Port.py)",
        prePlan.map { it.byte } == listOf(0xA0.toByte(), 0xA0.toByte(), 0x0A, 0x50, 0x05),
    )
    val preEchoed = prePlan.filter { it.expectEcho }
    check(
        "rencana PRELOADER: urutan bergema = A0 0A 50 05",
        preEchoed.map { it.byte } == listOf(0xA0.toByte(), 0x0A, 0x50, 0x05),
    )
    check(
        "rencana PRELOADER: gema diharapkan 5F F5 AF FA (sama seperti BROM)",
        preEchoed.map { it.expectedEcho } == listOf(0x5F.toByte(), 0xF5.toByte(), 0xAF.toByte(), 0xFA.toByte()),
        "actual=${preEchoed.map { it.expectedEcho }}",
    )
    check(
        "semua langkah bergema: expectedEcho == invert(byte) dan != byte",
        (bromPlan + preEchoed).all { it.expectedEcho == inv(it.byte) && it.expectedEcho != it.byte },
    )

    // Simulasi kontrak driver (BromClient membandingkan echo[0] dengan
    // step.expectedEcho): perangkat yang menjawab invert DITERIMA,
    // perangkat yang menjawab identik DITOLAK — persis kebalikan dari
    // perilaku cacat v1.1.0 yang terbukti di perangkat user.
    fun simulatedHandshakeOk(plan: List<BromReadOnlyLogic.HandshakeStep>, reply: (Byte) -> Byte): Boolean =
        plan.filter { it.expectEcho }.all { reply(it.byte) == it.expectedEcho }
    check(
        "simulasi: jawaban invert diterima (kedua varian)",
        simulatedHandshakeOk(bromPlan) { inv(it) } && simulatedHandshakeOk(prePlan) { inv(it) },
    )
    check(
        "simulasi: jawaban identik ditolak (kedua varian) — regresi v1.1.0",
        !simulatedHandshakeOk(bromPlan) { it } && !simulatedHandshakeOk(prePlan) { it },
    )

    // ------------------------------------------------------------------
    // Perubahan 3 — kebijakan retry ala Port.py (konstanta murni)
    // ------------------------------------------------------------------
    check("retry: HANDSHAKE_MAX_ATTEMPTS = 5 (Port.py retries=5)", L.HANDSHAKE_MAX_ATTEMPTS == 5)
    check(
        "retry: jeda antar percobaan di rentang 10-50 ms",
        L.HANDSHAKE_RETRY_PAUSE_MS in 10..50,
        "actual=${L.HANDSHAKE_RETRY_PAUSE_MS}",
    )

    // ------------------------------------------------------------------
    // Perubahan 2 — payload SET_LINE_CODING 921600 8N1 (mesin CdcAcm)
    // 921600 = 0x000E1000 -> LE: 00 10 0E 00, stop 0, parity 0, data 8.
    // ------------------------------------------------------------------
    check(
        "line coding: buildLineCoding(921600) = 00 10 0E 00 00 00 08",
        CdcAcm.buildLineCoding(921600).contentEquals(byteArrayOf(0x00, 0x10, 0x0E, 0x00, 0x00, 0x00, 0x08)),
        "actual=${CdcAcm.buildLineCoding(921600).joinToString(" ") { "%02X".format(it) }}",
    )
    check("line coding: REQUEST_SET_LINE_CODING = 0x20", CdcAcm.REQUEST_SET_LINE_CODING == 0x20)
    check("line coding: REQUEST_SET_CONTROL_LINE_STATE = 0x22", CdcAcm.REQUEST_SET_CONTROL_LINE_STATE == 0x22)
    check(
        "line coding: wValue DTR|RTS = 0x03",
        (CdcAcm.CONTROL_DTR or CdcAcm.CONTROL_RTS) == 0x03,
    )
    check("line coding: REQUEST_TYPE_CLASS_INTERFACE = 0x21", CdcAcm.REQUEST_TYPE_CLASS_INTERFACE == 0x21)
    check("line coding: CLASS_COMM = 0x02 (pemilihan interface kontrol)", CdcAcm.CLASS_COMM == 0x02)

    // ------------------------------------------------------------------
    // Regresi gerbang (kebijakan v1.1.0 dipertahankan di v1.1.1)
    // ------------------------------------------------------------------
    check("regresi: varian PID 0x2000 = PRELOADER", L.handshakeVariantForPid(0x2000) == BromReadOnlyLogic.HandshakeVariant.PRELOADER)
    check("regresi: varian PID 0x0003 = BROM", L.handshakeVariantForPid(0x0003) == BromReadOnlyLogic.HandshakeVariant.BROM)
    check("regresi: readOnlyTestAllowed(PRELOADER) = true", L.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.PRELOADER))
    check("regresi: readOnlyTestAllowed(BROM) = true", L.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.BROM))
    check("regresi: !readOnlyTestAllowed(DA_MODE)", !L.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.DA_MODE))

    println("== v111-test: $pass PASS, $fail FAIL ==")
    if (fail > 0) kotlin.system.exitProcess(1)
}
