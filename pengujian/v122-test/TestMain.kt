import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.RxFifo
import java.io.File

// Uji offline v1.2.2 — bundel perbaikan JUMP_DA + topologi sesi
// DA (bedah references/bedah-jump-da.md, spesifikasi J1–J6,
// asersi S1–S5).
//
// S1/S3/S4/S5 memakai logika PRODUKSI yang dikompilasi bersama
// harness ini (parseJumpDaReply + parseStatusBE di
// BromReadOnlyLogic, isDaSyncByte + t3aAttachRoute di
// DaSessionLogic, kelas RxFifo utuh). S2 mensimulasikan urutan
// baca jumpDa atas aliran byte perangkat yang tercatat
// (00 20 00 00 + status): logika v1.2.1 direplikasi apa adanya
// (parse LE + status tergerbang) untuk mereproduksi kegagalan
// log perangkat; logika BARU memakai parser produksi. BromClient
// terikat android.hardware.usb sehingga I/O-nya tidak bisa
// jalan di JVM — ikatan simulasi ke source produksi dijaga
// pemeriksaan source di akhir (pola A4 v121).
//   args[0] = BromClient.kt produksi
//   args[1] = DaSessionClient.kt produksi
//   args[2] = MainActivity.kt produksi

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS  $name") }
    else { fail++; println("FAIL  $name  $extra") }
}

/** Rakitan dword LITTLE-endian — algoritma LAMA (v1.0.1–v1.2.1) yang dibuang J1. */
fun leDword(b: ByteArray): Long {
    var d = 0L
    for (i in 0..3) d = d or ((b[i].toLong() and 0xFF) shl (8 * i))
    return d
}

/** Simulator aliran byte jumpDa: [gema alamat 4B][status ekor 2B]. */
class JumpSim(private val stream: ByteArray) {
    var pos = 0
        private set
    fun read(n: Int): ByteArray? {
        if (pos + n > stream.size) return null
        val out = stream.copyOfRange(pos, pos + n)
        pos += n
        return out
    }
    /** Logika v1.2.1: parse LE; status ekor (LE) hanya dibaca bila gema "cocok". */
    fun oldVerdict(addr: Int): Boolean {
        val raw = read(4) ?: return false
        if (leDword(raw) != addr.toLong()) return false // berhenti di sini — status tidak pernah dibaca
        val st = read(2) ?: return false
        val s = (st[0].toInt() and 0xFF) or ((st[1].toInt() and 0xFF) shl 8)
        return s == 0
    }
    /** Logika v1.2.2 (produksi): parse BE produksi + status ekor BE produksi, SELALU dibaca. */
    fun newVerdict(addr: Int): Boolean {
        val raw = read(4) ?: return false
        val reply = BromReadOnlyLogic.parseJumpDaReply(raw, addr) ?: return false
        val st = read(2)
        val status = st?.let { BromReadOnlyLogic.parseStatusBE(it) } ?: -1
        return reply.matchesAddress && status == 0
    }
}

fun main(args: Array<String>) {
    val bromSrc = File(args[0]).readText()
    val daClientSrc = File(args[1]).readText()
    val mainSrc = File(args[2]).readText()
    val addr = 0x00200000
    val devEcho = byteArrayOf(0x00, 0x20, 0x00, 0x00) // byte perangkat tercatat 28 Nov 12:44

    // ------------------------------------------------------------------
    // S1 — parse JUMP_DA BIG-endian (J1) + parseStatusBE.
    // ------------------------------------------------------------------
    val parsed = BromReadOnlyLogic.parseJumpDaReply(devEcho, addr)
    check("S1: parse BE 00 20 00 00 -> dword 0x00200000", parsed?.dword == 0x00200000L,
        "actual=${parsed?.dword}")
    check("S1: parse BE -> matchesAddress true", parsed?.matchesAddress == true)
    check(
        "S1: rakitan LE lama atas byte yang sama = 0x00002000 (bukti regresi log perangkat)",
        leDword(devEcho) == 0x00002000L, "actual=0x%08X".format(leDword(devEcho)),
    )
    check(
        "S1: susunan byte LE (00 00 20 00) kini TIDAK cocok alamat",
        BromReadOnlyLogic.parseJumpDaReply(byteArrayOf(0x00, 0x00, 0x20, 0x00), addr)?.matchesAddress == false,
    )
    check(
        "S1: balasan <4 byte -> null",
        BromReadOnlyLogic.parseJumpDaReply(byteArrayOf(0x00, 0x20), addr) == null,
    )
    check("S1: parseStatusBE 00 00 -> 0", BromReadOnlyLogic.parseStatusBE(byteArrayOf(0, 0)) == 0)
    check(
        "S1: parseStatusBE 1D 0D -> 0x1D0D (BE, bukan LE 0x0D1D)",
        BromReadOnlyLogic.parseStatusBE(byteArrayOf(0x1D, 0x0D)) == 0x1D0D,
    )
    check("S1: parseStatusBE <2 byte -> null", BromReadOnlyLogic.parseStatusBE(byteArrayOf(0)) == null)

    // ------------------------------------------------------------------
    // S2 — simulasi urutan baca jumpDa (J2): aliran perangkat
    // [00 20 00 00][00 00]. Logika lama gagal & status tak terbaca;
    // logika baru sukses & mengonsumsi seluruh aliran. Status
    // selalu dikonsumsi walau vonisnya gagal.
    // ------------------------------------------------------------------
    val okStream = byteArrayOf(0x00, 0x20, 0x00, 0x00, 0x00, 0x00)
    run {
        val s = JumpSim(okStream)
        val v = s.oldVerdict(addr)
        check("S2: logika v1.2.1 GAGAL atas aliran perangkat", !v)
        check("S2: logika v1.2.1 berhenti di 4 byte (status ekor tak pernah dibaca)", s.pos == 4, "pos=${s.pos}")
    }
    run {
        val s = JumpSim(okStream)
        val v = s.newVerdict(addr)
        check("S2: logika BARU sukses atas aliran perangkat", v)
        check("S2: logika BARU mengonsumsi seluruh aliran (pos=6)", s.pos == 6, "pos=${s.pos}")
    }
    run {
        val s = JumpSim(byteArrayOf(0x00, 0x20, 0x00, 0x00, 0x00, 0x01))
        val v = s.newVerdict(addr)
        check("S2: status ekor BE 0x0001 -> gagal walau gema cocok", !v)
        check("S2: status ekor tetap dikonsumsi saat vonis gagal (pos=6)", s.pos == 6, "pos=${s.pos}")
    }
    run {
        val s = JumpSim(byteArrayOf(0x00, 0x40, 0x00, 0x00, 0x00, 0x00))
        val v = s.newVerdict(addr)
        check("S2: gema alamat salah (0x00400000) -> gagal", !v)
        check("S2: status tetap dikonsumsi walau gema salah (pos=6)", s.pos == 6, "pos=${s.pos}")
    }

    // ------------------------------------------------------------------
    // S3 — konsumsi byte sinkron (J4): hanya 0xC0 yang menandai
    // sesi synced; byte lain tercatat tapi TIDAK menandai.
    // Keputusan penandaan meniru MainActivity: synced =
    // byte != null && DaSessionLogic.isDaSyncByte(byte).
    // ------------------------------------------------------------------
    fun markedSynced(byte: Int?): Boolean = byte != null && DaSessionLogic.isDaSyncByte(byte)
    check("S3: 0xC0 adalah byte sinkron DA", DaSessionLogic.isDaSyncByte(0xC0))
    check("S3: 0x00 bukan byte sinkron", !DaSessionLogic.isDaSyncByte(0x00))
    check("S3: 0xD7 (perintah SEND_DA) bukan byte sinkron", !DaSessionLogic.isDaSyncByte(0xD7))
    check("S3: 0x5A (ACK legacy) bukan byte sinkron", !DaSessionLogic.isDaSyncByte(0x5A))
    check("S3: byte 0xC0 terkonsumsi -> sesi ditandai synced", markedSynced(0xC0))
    check("S3: byte lain (0x52, byte nyasar handshake) -> TIDAK ditandai", !markedSynced(0x52))
    check("S3: tidak ada byte (null/timeout) -> TIDAK ditandai", !markedSynced(null))

    // ------------------------------------------------------------------
    // S4 — FIFO penerima produksi (J3): dua bacaan logis dari
    // SATU transfer fisik tanpa kehilangan; take yang gagal
    // tidak mengonsumsi; snapshot tidak mengonsumsi; drain
    // mengembalikan + mengosongkan.
    // ------------------------------------------------------------------
    val fifo = RxFifo()
    fifo.offer(byteArrayOf(0x00, 0x20, 0x00, 0x00, 0x00, 0x00)) // satu transfer: gema + status ekor
    val first = fifo.take(4)
    check(
        "S4: bacaan logis 1 (4 byte) tersaji dari satu transfer",
        first != null && first.contentEquals(byteArrayOf(0x00, 0x20, 0x00, 0x00)),
    )
    val second = fifo.take(2)
    check(
        "S4: bacaan logis 2 (2 byte) tersaji tanpa kehilangan",
        second != null && second.contentEquals(byteArrayOf(0x00, 0x00)),
    )
    check("S4: FIFO kosong sesudah dua bacaan", fifo.size == 0)
    val fifo2 = RxFifo()
    fifo2.offer(byteArrayOf(0xC0.toByte(), 0x01, 0x02))
    check("S4: take melebihi isi -> null", fifo2.take(4) == null)
    check("S4: take gagal TIDAK mengonsumsi (isi tetap 3)", fifo2.size == 3, "size=${fifo2.size}")
    fifo2.offer(byteArrayOf(0x03))
    val all4 = fifo2.take(4)
    check(
        "S4: sesudah offer tambahan take(4) utuh & berurutan",
        all4 != null && all4.contentEquals(byteArrayOf(0xC0.toByte(), 0x01, 0x02, 0x03)),
    )
    val fifo3 = RxFifo()
    fifo3.offer(byteArrayOf(0x0A, 0x0B))
    val snap = fifo3.snapshot()
    check(
        "S4: snapshot mengembalikan isi TANPA mengonsumsi",
        snap.contentEquals(byteArrayOf(0x0A, 0x0B)) && fifo3.size == 2,
    )
    val drained = fifo3.drain()
    check(
        "S4: drain mengembalikan isi & mengosongkan",
        drained.contentEquals(byteArrayOf(0x0A, 0x0B)) && fifo3.size == 0,
    )

    // ------------------------------------------------------------------
    // S5 — keputusan attach T3a (J5): keputusan murni produksi.
    // ------------------------------------------------------------------
    check(
        "S5: sinkron terbukti di koneksi BROM -> ATTACH_BROM_CONNECTION",
        DaSessionLogic.t3aAttachRoute(true) == DaSessionLogic.DaAttachRoute.ATTACH_BROM_CONNECTION,
    )
    check(
        "S5: tanpa sinkron -> SCAN_DA_DEVICE (fallback pindai 0x2001)",
        DaSessionLogic.t3aAttachRoute(false) == DaSessionLogic.DaAttachRoute.SCAN_DA_DEVICE,
    )

    // ------------------------------------------------------------------
    // Pemeriksaan source (pola A4 v121) — ikatan ke produksi:
    // jumpDa membaca status ekor BE tanpa gerbang parse lama,
    // log byte mentah (J6) ada, read() BromClient di atas RxFifo,
    // consumeDaSyncByte ada, DaSessionClient punya attach +
    // syncBytePreConsumed, MainActivity memanggil keduanya.
    // ------------------------------------------------------------------
    val jumpStart = bromSrc.indexOf("fun jumpDa")
    check("SRC: fun jumpDa ditemukan di BromClient", jumpStart >= 0)
    if (jumpStart >= 0) {
        val nextFun = bromSrc.indexOf("\n    fun ", jumpStart + 10)
        val body = bromSrc.substring(jumpStart, if (nextFun > 0) nextFun else bromSrc.length)
        // v1.2.4: bentuk panggilan SENGAJA DIBALIK — readWordBE()
        // polos menjadi readWordBE(JUMP_TRAILING_STATUS_TIMEOUT_MS)
        // (status ekor sabar 6000 ms; bukti perangkat 28 Nov 14:41
        // larian 1, status tiba >2 dtk). Semantik J2 utuh.
        check("SRC/J2: jumpDa membaca status ekor via readWordBE(timeout sabar v1.2.4)", body.contains("readWordBE(BromReadOnlyLogic.JUMP_TRAILING_STATUS_TIMEOUT_MS)"))
        check(
            "SRC/J2: gerbang lama 'if (!reply.matchesAddress) return false' sudah hilang",
            !body.contains("if (!reply.matchesAddress) return false"),
        )
        check("SRC/J6: jumpDa mencatat byte balasan mentah", body.contains("byte balasan mentah"))
    }
    check("SRC/J3: BromClient memakai RxFifo", bromSrc.contains("RxFifo()"))
    check("SRC/J3: read() BromClient melayani dari FIFO (rx.take)", bromSrc.contains("rx.take(count)"))
    check("SRC/J4: BromClient punya consumeDaSyncByte", bromSrc.contains("fun consumeDaSyncByte"))
    check("SRC/J5: DaSessionClient punya attach()", daClientSrc.contains("fun attach("))
    check("SRC/J5: DaSessionClient mengenal syncBytePreConsumed", daClientSrc.contains("syncBytePreConsumed"))
    check("SRC/J4: MainActivity mengonsumsi byte sinkron otomatis", mainSrc.contains("brom.consumeDaSyncByte()"))
    check(
        "SRC/J5: MainActivity memutuskan rute via t3aAttachRoute",
        mainSrc.contains("DaSessionLogic.t3aAttachRoute("),
    )
    check(
        "SRC/J5: MainActivity menyerahkan sisa FIFO saat attach (drainRx)",
        mainSrc.contains("brom.drainRx()"),
    )

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS") else println("ADA UJI GAGAL")
}
