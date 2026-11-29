import com.khajat.p661nrescue.usb.CommandGuardLogic
import com.khajat.p661nrescue.usb.DaInspectorLogic
import java.io.File
import java.security.MessageDigest

// Uji offline v1.2.1 — bundel perbaikan SEND_DA (bedah
// references/bedah-send-da-0x2000.md, spesifikasi F1–F3,
// asersi A1–A4) + tambahan menu command (klasifikasi
// CommandGuardLogic, asersi A5).
//
// A1 memakai parser PRODUKSI DaInspectorLogic yang dikompilasi
// bersama harness ini (bukan tiruan) atas berkas NYATA
// MT6833_2.bin. A2 memakai literal format yang sama persis
// dengan F2 di BromClient.sendDa — keterikatannya ke source
// produksi dijaga asersi source A4 (literal utuh ada di source).
// A3 mereplikasi operasi byte PERSIS yang dipakai produksi:
// readStatus() = baca 2 byte, urai u16 LE; writeEcho32() =
// tulis be32 lalu baca 4 byte dan tuntut sama dengan be32 yang
// sama. BromClient sendiri terikat android.hardware.usb
// sehingga I/O-nya tidak bisa dijalankan di JVM — simulasi ini
// mereplikasi urutan bacanya byte-per-byte, dan A4 memastikan
// source produksi benar-benar memakai urutan itu.
//   args[0] = MT6833_2.bin nyata
//   args[1] = BromClient.kt produksi

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS  $name") }
    else { fail++; println("FAIL  $name  $extra") }
}

fun sha256Hex(b: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(b)
        .joinToString("") { "%02x".format(it) }

fun be32(value: Int): ByteArray = byteArrayOf(
    (value ushr 24).toByte(), (value ushr 16).toByte(),
    (value ushr 8).toByte(), value.toByte(),
)

/** Aliran byte perangkat yang disimulasikan untuk A3. */
class FakeStream(private val data: ByteArray) {
    var pos = 0
        private set
    fun read(count: Int): ByteArray? {
        if (pos + count > data.size) return null
        val out = data.copyOfRange(pos, pos + count)
        pos += count
        return out
    }
    /** Replika readStatus() produksi: 2 byte, u16 LE, -1 bila tak terbaca. */
    fun readStatus(): Int {
        val s = read(2) ?: return -1
        return (s[0].toInt() and 0xFF) or ((s[1].toInt() and 0xFF) shl 8)
    }
    /** Replika writeEcho32() produksi: gema 4 byte harus sama dengan be32(value). */
    fun consumeEcho32(value: Int): Boolean {
        val echo = read(4) ?: return false
        return echo.contentEquals(be32(value))
    }
}

fun main(args: Array<String>) {
    val daFile = File(args[0]).readBytes()
    val bromSrc = File(args[1]).readText()

    // ------------------------------------------------------------------
    // A1 — oracle ekstraksi: parser produksi atas berkas nyata.
    // ------------------------------------------------------------------
    check(
        "A1: sha256 berkas = fd05df0a… (MT6833_2.bin terpin)",
        sha256Hex(daFile) == "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02",
        "actual=${sha256Hex(daFile)}",
    )
    val ext = DaInspectorLogic.extractDa1(daFile, 0x00200000L)
    check("A1: extractDa1 menemukan region DA1", ext != null)
    if (ext != null) {
        check(
            "A1: tuple (addr, len, sig_len) = (0x00200000, 334360, 256)",
            ext.region.addr == 0x00200000L && ext.bytes.size == 334360 && ext.region.sigLen == 256L,
            "actual=(0x%08X, %d, %d)".format(ext.region.addr, ext.bytes.size, ext.region.sigLen),
        )
        check(
            "A1: offset region = 14812, entry hw = 0x6833",
            ext.region.offset == 14812L && ext.entryHwCode == 0x6833,
            "actual offset=${ext.region.offset} hw=0x%04X".format(ext.entryHwCode),
        )
        check(
            "A1: sha256 payload DA1 = df464021… (oracle bedah)",
            sha256Hex(ext.bytes) == "df4640211d9212131a7fce484c7eb7a4eccbb3c12444b01889e0e34c9e4749c8",
            "actual=${sha256Hex(ext.bytes)}",
        )
    }

    // ------------------------------------------------------------------
    // A2 — literal format F2 (persis seperti di BromClient.sendDa
    // sesudah perbaikan) atas nilai ekstraksi nyata.
    // ------------------------------------------------------------------
    if (ext != null) {
        val line = "SEND_DA: kontainer AllInOne terdeteksi — region DA1 entri HW 0x%04X diekstrak: %d byte @0x%08X (sig %d byte) dari file %d byte."
            .format(ext.entryHwCode, ext.bytes.size, ext.region.addr.toInt(), ext.region.sigLen.toInt(), daFile.size)
        check("A2: baris log memuat \"0x6833\"", line.contains("0x6833"), line)
        check(
            "A2: baris log memuat \"334360 byte @0x00200000 (sig 256 byte)\"",
            line.contains("334360 byte @0x00200000 (sig 256 byte)"), line,
        )
        check("A2: baris log memuat \"771152\"", line.contains("771152"), line)
        check("A2: tidak ada sisa '%' di baris log", !line.contains('%'), line)
    }

    // ------------------------------------------------------------------
    // A3 — regresi aliran byte: gema parameter + status asli.
    // Aliran perangkat sesudah gema perintah 0xD7:
    //   be32(addr) be32(len) be32(sig) <status u16 LE>
    // Urutan baca LAMA (write polos -> readStatus): 2 byte pertama
    // gema alamat be32(0x00200000)=00 20 00 00 terbaca sebagai
    // status palsu 0x2000. Urutan BARU (writeEcho32 x3 ->
    // readStatus): status asli yang terbaca.
    // ------------------------------------------------------------------
    val addr = 0x00200000
    val len = 334360
    val sig = 256
    fun deviceStream(realStatus: Int): ByteArray =
        be32(addr) + be32(len) + be32(sig) +
            byteArrayOf(realStatus.toByte(), (realStatus ushr 8).toByte())

    // Skenario 1: perangkat sebenarnya menjawab status 0 (OK).
    run {
        val old = FakeStream(deviceStream(0x0000))
        val oldStatus = old.readStatus()
        check(
            "A3: urutan LAMA menghasilkan status palsu 0x2000 persis",
            oldStatus == 0x2000, "actual=0x%04X".format(oldStatus),
        )
        val fixed = FakeStream(deviceStream(0x0000))
        val echoesOk = fixed.consumeEcho32(addr) && fixed.consumeEcho32(len) && fixed.consumeEcho32(sig)
        val fixedStatus = fixed.readStatus()
        check("A3: urutan BARU — ketiga gema parameter cocok", echoesOk)
        check(
            "A3: urutan BARU membaca status asli 0x0000",
            fixedStatus == 0x0000, "actual=0x%04X".format(fixedStatus),
        )
        check(
            "A3: urutan BARU mengonsumsi aliran sampai habis (tanpa sisa desinkron)",
            fixed.pos == deviceStream(0x0000).size, "pos=${fixed.pos}",
        )
    }
    // Skenario 2: perangkat sebenarnya MENOLAK dengan 0x1D0D (SLA) —
    // urutan lama tetap menelan 0x2000 palsu; urutan baru
    // memunculkan penolakan asli apa adanya.
    run {
        val old = FakeStream(deviceStream(0x1D0D))
        check(
            "A3: urutan LAMA tetap 0x2000 palsu walau status asli 0x1D0D",
            old.readStatus() == 0x2000,
        )
        val fixed = FakeStream(deviceStream(0x1D0D))
        fixed.consumeEcho32(addr); fixed.consumeEcho32(len); fixed.consumeEcho32(sig)
        val st = fixed.readStatus()
        check(
            "A3: urutan BARU memunculkan status asli 0x1D0D",
            st == 0x1D0D, "actual=0x%04X".format(st),
        )
    }
    // Skenario 3: gema parameter rusak harus membatalkan (writeEcho32 false).
    run {
        val corrupt = be32(addr) + be32(999) + be32(sig) + byteArrayOf(0, 0)
        val s = FakeStream(corrupt)
        val ok = s.consumeEcho32(addr) && s.consumeEcho32(len)
        check("A3: gema panjang yang rusak ditolak writeEcho32", !ok)
    }

    // ------------------------------------------------------------------
    // A4 — pemeriksaan source produksi (grep-level):
    // sendDaImage memakai writeEcho32 tepat 3x SEBELUM readStatus()
    // pertamanya, dan tidak ada lagi write(be32( di badannya;
    // literal F2 utuh ada sebagai satu literal; jumpDa (F3)
    // membaca status ekor.
    // ------------------------------------------------------------------
    val sendDaImageStart = bromSrc.indexOf("fun sendDaImage")
    check("A4: fun sendDaImage ditemukan di source", sendDaImageStart >= 0)
    if (sendDaImageStart >= 0) {
        val nextFun = bromSrc.indexOf("\n    fun ", sendDaImageStart + 10)
        val body = bromSrc.substring(sendDaImageStart, if (nextFun > 0) nextFun else bromSrc.length)
        val echoCount = body.split("writeEcho32(").size - 1
        check(
            "A4: writeEcho32( muncul tepat 3x di badan sendDaImage",
            echoCount == 3, "actual=$echoCount",
        )
        // Jangkar = pernyataan status tahap parameter itu sendiri
        // (komentar dok di badan fungsi boleh menyebut readStatus()
        // sebagai prose — yang diasersikan urutan KODE-nya).
        val lastEcho = body.lastIndexOf("writeEcho32(")
        val firstStatus = body.indexOf("val statusAfterParams = readStatus()")
        check(
            "A4: ketiga writeEcho32 sebelum readStatus() tahap parameter",
            lastEcho >= 0 && firstStatus > lastEcho,
            "lastEcho=$lastEcho firstStatus=$firstStatus",
        )
        check(
            "A4: tidak ada write(be32( tersisa di badan sendDaImage",
            !body.contains("write(be32("),
        )
    }
    check(
        "A4/F2: literal format utuh satu literal ada di source",
        bromSrc.contains("region DA1 entri HW 0x%04X diekstrak: %d byte @0x%08X (sig %d byte) dari file %d byte."),
    )
    check(
        "A4/F2: bentuk lama (literal ditempel \"+\") sudah hilang",
        !bromSrc.contains("diekstrak: \" +"),
    )
    val jumpStart = bromSrc.indexOf("fun jumpDa")
    check("A4/F3: fun jumpDa ditemukan di source", jumpStart >= 0)
    if (jumpStart >= 0) {
        val nextFun = bromSrc.indexOf("\n    fun ", jumpStart + 10)
        val body = bromSrc.substring(jumpStart, if (nextFun > 0) nextFun else bromSrc.length)
        // v1.2.2 (bedah JUMP_DA, J2): asersi F3 versi v1.2.1
        // ("status ekor readStatus LE dibaca sesudah gerbang
        // matchesAddress") SENGAJA DIBALIK — struktur itu
        // terbukti salah di perangkat: gerbang LE membuat status
        // ekor tidak pernah dibaca sama sekali. Bentuk yang
        // benar kini: status ekor dibaca BIG-endian via
        // readWordBE() dan SELALU dibaca (keputusan vonis
        // sesudahnya). Preseden pembalikan yang sama: asersi
        // basi v028 (v1.1.1) dan parse LE v101/v110 (v1.2.2).
        check(
            // v1.2.4: bentuk panggilan SENGAJA DIBALIK dari
            // "readWordBE()" polos menjadi readWordBE(timeout
            // eksplisit) — bukti perangkat 28 Nov 14:41 larian 1:
            // status ekor tiba >2 dtk sesudah gema alamat dan
            // batas lama 2000 ms memalsukan lompatan sah menjadi
            // gagal (terbaca 0xFFFFFFFF). Kini jumpDa memanggil
            // readWordBE(JUMP_TRAILING_STATUS_TIMEOUT_MS = 6000).
            // Semantik J2 (BE, selalu dibaca) TIDAK berubah.
            "A4/F3': jumpDa membaca status ekor BIG-endian via readWordBE(timeout sabar v1.2.4)",
            body.contains("readWordBE(BromReadOnlyLogic.JUMP_TRAILING_STATUS_TIMEOUT_MS)"),
        )
        check(
            "A4/F3': gerbang lama 'if (!reply.matchesAddress) return false' sudah hilang",
            !body.contains("if (!reply.matchesAddress) return false"),
        )
        check(
            "A4/F3: jumpDa menuntut status ekor 0 (log \"status ekor\")",
            body.contains("status ekor"),
        )
    }

    // ------------------------------------------------------------------
    // A5 — klasifikasi CommandGuardLogic (produksi, dikompilasi
    // bersama harness): command fatal-salah-pencet WAJIB
    // digerbang dialog; command read-only/reboot TIDAK.
    // ------------------------------------------------------------------
    val G = CommandGuardLogic
    check("A5: slot A digerbang (set_active:a)", G.requiresConfirmation("set_active:a"))
    check("A5: slot B digerbang (set_active:b)", G.requiresConfirmation("set_active:b"))
    check("A5: flashing lock digerbang", G.requiresConfirmation("flashing lock"))
    check("A5: flashing unlock digerbang", G.requiresConfirmation("flashing unlock"))
    check("A5: erase digerbang (erase:userdata)", G.requiresConfirmation("erase:userdata"))
    check("A5: erase tanpa parameter digerbang", G.requiresConfirmation("erase"))
    check("A5: format digerbang", G.requiresConfirmation("format"))
    check("A5: format berparameter digerbang (format:ext4:userdata)", G.requiresConfirmation("format:ext4:userdata"))
    check("A5: wipe digerbang", G.requiresConfirmation("wipe"))
    check("A5: -w digerbang", G.requiresConfirmation("-w"))
    check("A5: flash partisi digerbang (flash:boot)", G.requiresConfirmation("flash:boot"))
    check("A5: getvar TIDAK digerbang", !G.requiresConfirmation("getvar:current-slot"))
    check("A5: getvar:unlocked TIDAK digerbang", !G.requiresConfirmation("getvar:unlocked"))
    check("A5: reboot TIDAK digerbang", !G.requiresConfirmation("reboot"))
    check("A5: reboot-bootloader TIDAK digerbang", !G.requiresConfirmation("reboot-bootloader"))
    check("A5: reboot-recovery TIDAK digerbang", !G.requiresConfirmation("reboot-recovery"))
    check("A5: devices TIDAK digerbang", !G.requiresConfirmation("devices"))
    check(
        "A5: klasifikasi tidak peka huruf/spasi tepi",
        G.requiresConfirmation("  Set_Active:A ") && !G.requiresConfirmation(" Reboot "),
    )
    check(
        "A5: teks peringatan slot menyebut risiko gagal boot",
        (G.warningText("set_active:b") ?: "").contains("gagal boot"),
        "actual=${G.warningText("set_active:b")}",
    )
    check(
        "A5: judul+teks peringatan ada untuk semua kategori digerbang",
        listOf("set_active:a", "flashing lock", "flashing unlock", "erase:boot", "format", "wipe", "flash:boot")
            .all { G.warningTitle(it) != null && (G.warningText(it) ?: "").isNotBlank() },
    )
    check(
        "A5: command aman tidak punya peringatan (null)",
        G.warningTitle("getvar:current-slot") == null && G.warningText("reboot") == null,
    )
    check(
        "A5: GUARDED_EXACT_IDS memuat slot a/b + lock + unlock + wipe",
        G.GUARDED_EXACT_IDS.containsAll(
            listOf("set_active:a", "set_active:b", "flashing lock", "flashing unlock", "wipe", "-w"),
        ),
        "actual=${G.GUARDED_EXACT_IDS}",
    )

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS") else println("ADA UJI GAGAL")
}
