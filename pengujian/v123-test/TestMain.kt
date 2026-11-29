// Harness v1.2.3 — regresi handshake v1.2.2 (banner "READY") + obatnya.
//
// Bukti perangkat (log ekspor 140411, 28 Nov 14:01–14:04): SEMUA
// sesi v1.2.2 gagal handshake 5/5; byte gema per percobaan =
// 0x52 0x45 0x41 0x44 0x59 = ASCII "READY" — banner tak diminta
// dari preloader. Mekanisme: RxFifo (J3 v1.2.2) mengantre seluruh
// paket banner; read(1) tiap percobaan mengonsumsi SATU byte
// banner, jadi retry berjalan menembus banner huruf demi huruf
// dan kehabisan percobaan sebelum gema asli (0x5F) terjangkau.
// Di v1.2.1 pola scratch-buang mengonsumsi satu PAKET per
// percobaan (banner segar terbaca 'R' di percobaan 1–3, gema asli
// lolos di percobaan 4) — discard per-transfer itu tanpa sengaja
// meniru flush eksplisit acuan Port.py run_handshake:
// "Discard any stale data" (ep_in(maxinsize, timeout=50)) sesudah
// tiap percobaan gagal. J3 membuang discard aksidental itu tanpa
// menambahkan flush yang disengaja -> regresi.
//
// Harness ini mensimulasikan operasi byte PRODUKSI (RxFifo asli +
// handshakePlan/expectedHandshakeEcho asli + HANDSHAKE_MAX_ATTEMPTS
// asli) dalam dua varian logika — v1.2.2 (tanpa flush) dan v1.2.3
// (flush sebelum percobaan pertama + di sela percobaan) — atas
// model perangkat yang sama, lalu mengikat simulasi ke source
// produksi BromClient lewat pemeriksaan source (pola A4/S2).
//
// args: [0] = path BromClient.kt produksi.

import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.RxFifo
import java.io.File

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS  $name") }
    else { fail++; println("FAIL  $name  $extra") }
}

fun inv(b: Byte): Byte = (b.toInt() xor 0xFF).toByte()

/**
 * Simulator handshake: model perangkat = antrean paket masuk
 * ("di kabel"); host = RxFifo PRODUKSI. read1() meniru
 * BromClient.read(1): tarik paket sampai FIFO punya >= 1 byte,
 * lalu take(1). flush() meniru flushRxStale v1.2.3: tarik SEMUA
 * paket yang menunggu lalu drain FIFO.
 *
 * [onWrite] adalah skrip perangkat: dipanggil tiap byte yang
 * ditulis host (dengan penanda apakah byte itu langkah bergema);
 * skrip boleh memasukkan paket balasan ke [pending].
 *
 * Model gema perangkat (konsisten dengan SEMUA log perangkat yang
 * ada): byte persiapan terpisah 0xA0 (langkah tanpa gema) TIDAK
 * menghasilkan gema yang mengantre — acuan mtkclient pun tidak
 * pernah membaca gema untuk byte itu, dan di log nyata byte
 * pertama yang terbaca percobaan 1 selalu banner/gema langkah
 * bergema, tak pernah gema byte persiapan. Tiap byte BERGEMA
 * menghasilkan tepat satu gema terbalik, terkonsumsi berurutan.
 * (Model awal harness ini menggemakan byte persiapan juga; itu
 * menciptakan jeda gema satu byte yang tidak pernah terlihat di
 * perangkat — dikoreksi di sini, BUKAN perubahan produksi.)
 */
class HsSim(
    private val flushEnabled: Boolean,
    private val plan: List<BromReadOnlyLogic.HandshakeStep>,
    private val onWrite: HsSim.(Byte, Boolean) -> Unit,
) {
    val fifo = RxFifo()
    val pending = java.util.ArrayDeque<ByteArray>()
    /** Byte gema pertama yang terbaca pada tiap percobaan (untuk fidelitas log). */
    val attemptFirstEchoes = mutableListOf<Int>()
    var attemptsUsed = 0
        private set

    fun enqueue(packet: ByteArray) = pending.addLast(packet)

    private fun pullOne(): Boolean {
        val p = pending.poll() ?: return false
        fifo.offer(p)
        return true
    }

    private fun read1(): Byte? {
        while (fifo.size < 1) {
            if (!pullOne()) return null
        }
        return fifo.take(1)!![0]
    }

    private fun flush() {
        while (pullOne()) { /* tarik semua yang menunggu */ }
        fifo.drain()
    }

    fun run(): Boolean {
        val preSteps = plan.takeWhile { !it.expectEcho }
        val echoedSteps = plan.drop(preSteps.size)
        for (step in preSteps) onWrite(step.byte, false)
        if (flushEnabled) flush()
        val maxAttempts = BromReadOnlyLogic.HANDSHAKE_MAX_ATTEMPTS
        for (attempt in 1..maxAttempts) {
            attemptsUsed = attempt
            var ok = true
            var firstStep = true
            for (step in echoedSteps) {
                onWrite(step.byte, true)
                val echo = read1()
                if (firstStep) {
                    attemptFirstEchoes.add(echo?.let { it.toInt() and 0xFF } ?: -1)
                    firstStep = false
                }
                if (echo == null || echo != step.expectedEcho) { ok = false; break }
            }
            if (ok) return true
            if (flushEnabled && attempt < maxAttempts) flush()
        }
        return false
    }
}

fun main(args: Array<String>) {
    val bromSrc = File(args[0]).readText()
    val plan = BromReadOnlyLogic.handshakePlan(BromReadOnlyLogic.HandshakeVariant.PRELOADER)
    val banner = BromReadOnlyLogic.READY_BANNER

    // ------------------------------------------------------------------
    // R0 — jangkar produksi: banner adalah ASCII "READY" persis
    // seperti byte-byte di log perangkat 14:01.
    // ------------------------------------------------------------------
    check("R0: READY_BANNER produksi = ASCII \"READY\"",
        String(banner, Charsets.US_ASCII) == "READY")
    check("R0: READY_BANNER = 52 45 41 44 59",
        banner.contentEquals(byteArrayOf(0x52, 0x45, 0x41, 0x44, 0x59)))

    // ------------------------------------------------------------------
    // R1 — Skenario A (sambungan segar, banner sudah di kabel):
    // perangkat memancarkan "READY" sekali saat connect dan
    // menggemakan terbalik SETIAP byte yang ditulis host.
    // ------------------------------------------------------------------
    fun deviceA(): HsSim.(Byte, Boolean) -> Unit = { b, echoed -> if (echoed) enqueue(byteArrayOf(inv(b))) }

    // v1.2.2 (tanpa flush): harus gagal 5/5 dengan byte persis log.
    val simAold = HsSim(false, plan, deviceA())
    simAold.enqueue(banner.copyOf())
    val aOldOk = simAold.run()
    check("R1/A: logika v1.2.2 GAGAL atas aliran perangkat", !aOldOk)
    check("R1/A: v1.2.2 menghabiskan 5 percobaan", simAold.attemptsUsed == 5,
        "attempts=${simAold.attemptsUsed}")
    check(
        "R1/A: byte gema per percobaan = log perangkat (52 45 41 44 59)",
        simAold.attemptFirstEchoes == listOf(0x52, 0x45, 0x41, 0x44, 0x59),
        "echoes=${simAold.attemptFirstEchoes}",
    )

    // v1.2.3 (flush): banner terkuras sebelum percobaan 1 -> lolos.
    val simAnew = HsSim(true, plan, deviceA())
    simAnew.enqueue(banner.copyOf())
    val aNewOk = simAnew.run()
    check("R1/A: logika v1.2.3 LOLOS dengan banner hadir", aNewOk)
    check("R1/A: v1.2.3 lolos di percobaan 1 (banner terkuras di flush awal)",
        simAnew.attemptsUsed == 1, "attempts=${simAnew.attemptsUsed}")
    check("R1/A: gema pertama v1.2.3 = 0x5F (gema asli 0xA0)",
        simAnew.attemptFirstEchoes.firstOrNull() == 0x5F,
        "echoes=${simAnew.attemptFirstEchoes}")

    // ------------------------------------------------------------------
    // R2 — Skenario B (banner TERLAMBAT: tiba di tengah percobaan
    // 1, varian byte terantre): perangkat menggemakan normal,
    // tetapi pada tulisan bergema pertama ia menyelipkan paket
    // "READY" sebelum gema. Flush AWAL tidak menangkap apa-apa;
    // flush SELA percobaan yang menyelamatkan.
    // ------------------------------------------------------------------
    fun deviceB(): HsSim.(Byte, Boolean) -> Unit {
        var bannerSent = false
        return { b, echoed ->
            if (echoed && !bannerSent) {
                enqueue(banner.copyOf())
                bannerSent = true
            }
            if (echoed) enqueue(byteArrayOf(inv(b)))
        }
    }
    val simBold = HsSim(false, plan, deviceB())
    val bOldOk = simBold.run()
    check("R2/B: logika v1.2.2 juga GAGAL pada banner terlambat", !bOldOk)
    check(
        "R2/B: v1.2.2 byte per percobaan tetap 52 45 41 44 59",
        simBold.attemptFirstEchoes == listOf(0x52, 0x45, 0x41, 0x44, 0x59),
        "echoes=${simBold.attemptFirstEchoes}",
    )
    val simBnew = HsSim(true, plan, deviceB())
    val bNewOk = simBnew.run()
    check("R2/B: logika v1.2.3 LOLOS pada banner terlambat", bNewOk)
    check("R2/B: v1.2.3 lolos di percobaan 2 (flush sela percobaan yang bekerja)",
        simBnew.attemptsUsed == 2, "attempts=${simBnew.attemptsUsed}")

    // ------------------------------------------------------------------
    // R3 — Skenario C (tanpa banner sama sekali, jalur bersih):
    // perbaikan tidak boleh merusak handshake normal.
    // ------------------------------------------------------------------
    fun deviceC(): HsSim.(Byte, Boolean) -> Unit = { b, echoed -> if (echoed) enqueue(byteArrayOf(inv(b))) }
    val simCold = HsSim(false, plan, deviceC())
    check("R3/C: tanpa banner, logika lama lolos percobaan 1",
        simCold.run() && simCold.attemptsUsed == 1)
    val simCnew = HsSim(true, plan, deviceC())
    check("R3/C: tanpa banner, logika v1.2.3 tetap lolos percobaan 1",
        simCnew.run() && simCnew.attemptsUsed == 1)

    // ------------------------------------------------------------------
    // R4 — Regresi fase DA (J3): semantik RxFifo PRODUKSI yang
    // menjadi fondasi SEND_DA/JUMP/sinkron TIDAK berubah oleh
    // perbaikan handshake (subset inti S4 v122).
    // ------------------------------------------------------------------
    val fifo = RxFifo()
    fifo.offer(byteArrayOf(0x00, 0x20, 0x00, 0x00, 0x00, 0x00)) // gema alamat + status ekor JUMP_DA
    val rd1 = fifo.take(4)
    check("R4: satu transfer melayani bacaan logis 1 (4 byte)",
        rd1 != null && rd1.contentEquals(byteArrayOf(0x00, 0x20, 0x00, 0x00)))
    val rd2 = fifo.take(2)
    check("R4: bacaan logis 2 (status ekor) tersaji tanpa kehilangan",
        rd2 != null && rd2.contentEquals(byteArrayOf(0x00, 0x00)))
    check("R4: FIFO kosong sesudah dua bacaan", fifo.size == 0)
    val fifo2 = RxFifo()
    fifo2.offer(byteArrayOf(0xC0.toByte(), 0x01, 0x02))
    check("R4: take melebihi isi -> null", fifo2.take(4) == null)
    check("R4: take gagal TIDAK mengonsumsi (isi tetap 3)", fifo2.size == 3, "size=${fifo2.size}")
    val drained = fifo2.drain()
    check("R4: drain mengembalikan isi & mengosongkan (dipakai flush & attach)",
        drained.contentEquals(byteArrayOf(0xC0.toByte(), 0x01, 0x02)) && fifo2.size == 0)

    // ------------------------------------------------------------------
    // Pemeriksaan source — ikatan simulasi ke produksi:
    // handshake() BromClient BENAR memanggil flushRxStale sebelum
    // loop percobaan dan di sela percobaan; flushRxStale membuang
    // lewat rx.drain(); fondasi J3/J4 tidak tersentuh.
    // ------------------------------------------------------------------
    check("SRC: BromClient punya flushRxStale", bromSrc.contains("fun flushRxStale("))
    val flushStart = bromSrc.indexOf("fun flushRxStale(")
    if (flushStart >= 0) {
        val nextFun = bromSrc.indexOf("\n    private fun ", flushStart + 10)
        val body = bromSrc.substring(flushStart, if (nextFun > 0) nextFun else bromSrc.length)
        check("SRC: flushRxStale membuang isi antrian via rx.drain()", body.contains("rx.drain()"))
        check("SRC: flushRxStale menarik transfer menunggu (bulkTransfer)", body.contains("bulkTransfer"))
    } else {
        check("SRC: flushRxStale membuang isi antrian via rx.drain()", false)
        check("SRC: flushRxStale menarik transfer menunggu (bulkTransfer)", false)
    }
    val hsStart = bromSrc.indexOf("fun handshake(")
    check("SRC: fun handshake ditemukan di BromClient", hsStart >= 0)
    if (hsStart >= 0) {
        val nextFun = bromSrc.indexOf("\n    fun ", hsStart + 10)
        val body = bromSrc.substring(hsStart, if (nextFun > 0) nextFun else bromSrc.length)
        val flushCalls = body.split("flushRxStale()").size - 1
        check("SRC: handshake memanggil flushRxStale >= 2x (awal + sela percobaan)",
            flushCalls >= 2, "calls=$flushCalls")
        val loopIdx = body.indexOf("for (attempt in 1..maxAttempts)")
        val firstFlushIdx = body.indexOf("flushRxStale()")
        check("SRC: flush pertama terjadi SEBELUM loop percobaan",
            firstFlushIdx >= 0 && loopIdx >= 0 && firstFlushIdx < loopIdx)
    } else {
        check("SRC: handshake memanggil flushRxStale >= 2x (awal + sela percobaan)", false)
        check("SRC: flush pertama terjadi SEBELUM loop percobaan", false)
    }
    check("SRC/J3 utuh: read() BromClient melayani dari FIFO (rx.take)", bromSrc.contains("rx.take(count)"))
    check("SRC/J4 utuh: BromClient punya consumeDaSyncByte", bromSrc.contains("fun consumeDaSyncByte"))
    // v1.2.4: bentuk panggilan SENGAJA DIBALIK — readWordBE()
    // polos menjadi readWordBE(JUMP_TRAILING_STATUS_TIMEOUT_MS)
    // (status ekor sabar 6000 ms; bukti perangkat 28 Nov 14:41
    // larian 1, status tiba >2 dtk). Semantik J2 utuh.
    check("SRC/J2 utuh: jumpDa membaca status ekor via readWordBE(timeout sabar v1.2.4)", bromSrc.contains("readWordBE(BromReadOnlyLogic.JUMP_TRAILING_STATUS_TIMEOUT_MS)"))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS") else println("ADA UJI GAGAL")
}
