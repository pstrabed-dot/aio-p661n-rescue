import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.DaPatchLogic
import com.khajat.p661nrescue.usb.LinecodeLogic
import java.io.File
import java.security.MessageDigest

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS  $name") }
    else { fail++; println("FAIL  $name  $extra") }
}

fun main(args: Array<String>) {
    val LC = LinecodeLogic
    val BROM = BromReadOnlyLogic.MtkStage.BROM
    val PRE = BromReadOnlyLogic.MtkStage.PRELOADER
    val DA = BromReadOnlyLogic.MtkStage.DA_MODE

    // ------------------------------------------------------------------
    // (g) Ikatan hash: konstanta terpin persis brief/spec, dan
    // pemeriksaannya SHA-256 UTUH atas seluruh isi kontainer —
    // dibuktikan terhadap berkas NYATA (args[0] = MT6833_2.bin,
    // args[1] = MT6833_1.bin) + hash streaming per potongan.
    // ------------------------------------------------------------------
    check(
        "hash: konstanta terpin = fd05df0a… (MT6833_2.bin brief v1.2.0)",
        DaPatchLogic.EXPECTED_CONTAINER_SHA256 ==
            "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02",
        "actual=${DaPatchLogic.EXPECTED_CONTAINER_SHA256}",
    )
    val filePinned = File(args[0]).readBytes()
    val fileOther = File(args[1]).readBytes()
    check(
        "hash: MT6833_2.bin nyata COCOK terpin (containerMatchesSpec)",
        DaPatchLogic.containerMatchesSpec(filePinned),
    )
    check(
        "hash: MT6833_1.bin nyata TIDAK cocok terpin",
        !DaPatchLogic.containerMatchesSpec(fileOther),
    )
    // Streaming per potongan 64 KiB atas berkas yang sama harus
    // menghasilkan digest yang sama dengan hash utuh di memori —
    // membuktikan pemeriksaan atas SELURUH isi, bukan awalan.
    val md = MessageDigest.getInstance("SHA-256")
    File(args[0]).inputStream().use { ins ->
        val buf = ByteArray(65536)
        while (true) {
            val n = ins.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
    }
    val streamed = md.digest().joinToString("") { "%02x".format(it) }
    check(
        "hash: streaming per potongan == hash utuh == nilai terpin",
        streamed == DaPatchLogic.sha256Hex(filePinned) &&
            streamed == DaPatchLogic.EXPECTED_CONTAINER_SHA256,
        "streamed=$streamed",
    )
    check(
        "hash: potongan awalan berkas terpin TIDAK lolos (bukan cek parsial)",
        !DaPatchLogic.containerMatchesSpec(filePinned.copyOf(filePinned.size / 2)),
    )

    val pinned = DaPatchLogic.containerMatchesSpec(filePinned)
    val notPinned = DaPatchLogic.containerMatchesSpec(fileOther)

    // ------------------------------------------------------------------
    // (a) PRELOADER + DA terpin -> Kirim DA klasik DIIZINKAN.
    // (b) PRELOADER + DA lain -> DITOLAK bernama PRELOADER_PINNED_ONLY.
    // (c) BROM: aturan lama persis (file mana pun), plus tepi sesi.
    // ------------------------------------------------------------------
    check(
        "(a) preloader + terpin: verdict ALLOWED",
        LC.classicDaVerdict(PRE, true, true, pinned) == LinecodeLogic.ClassicDaVerdict.ALLOWED,
    )
    check(
        "(a) preloader + terpin: canSendClassicDa true",
        LC.canSendClassicDa(PRE, true, true, pinned),
    )
    check(
        "(b) preloader + file lain: verdict PRELOADER_PINNED_ONLY",
        LC.classicDaVerdict(PRE, true, true, notPinned) ==
            LinecodeLogic.ClassicDaVerdict.PRELOADER_PINNED_ONLY,
    )
    check(
        "(b) preloader + file lain: canSendClassicDa false",
        !LC.canSendClassicDa(PRE, true, true, notPinned),
    )
    check(
        "(c) BROM + file lain: ALLOWED (aturan lama tidak berubah)",
        LC.classicDaVerdict(BROM, true, true, notPinned) == LinecodeLogic.ClassicDaVerdict.ALLOWED,
    )
    check(
        "(c) BROM + terpin: ALLOWED",
        LC.canSendClassicDa(BROM, true, true, pinned),
    )
    check(
        "(c) BROM tanpa file: NO_FILE",
        LC.classicDaVerdict(BROM, true, false, false) == LinecodeLogic.ClassicDaVerdict.NO_FILE,
    )
    check(
        "(c) BROM handshake belum OK: NO_SESSION",
        LC.classicDaVerdict(BROM, false, true, pinned) == LinecodeLogic.ClassicDaVerdict.NO_SESSION,
    )
    check(
        "tepi: tanpa sesi (stage null): NO_SESSION",
        LC.classicDaVerdict(null, true, true, pinned) == LinecodeLogic.ClassicDaVerdict.NO_SESSION,
    )
    check(
        "tepi: tahap DA_MODE: NO_SESSION (Kirim DA bukan dari sesi DA)",
        LC.classicDaVerdict(DA, true, true, pinned) == LinecodeLogic.ClassicDaVerdict.NO_SESSION,
    )
    check(
        "tepi: preloader tanpa file: NO_FILE (file dicek sebelum hash)",
        LC.classicDaVerdict(PRE, true, false, false) == LinecodeLogic.ClassicDaVerdict.NO_FILE,
    )
    check(
        "tepi: preloader handshake belum OK: NO_SESSION",
        LC.classicDaVerdict(PRE, false, true, pinned) == LinecodeLogic.ClassicDaVerdict.NO_SESSION,
    )

    // ------------------------------------------------------------------
    // (d) Sesi PRELOADER tidak membuka Linecode: T1 terkunci secara
    // struktural (unlockHwCodeForT1 null), T2 terkunci (T1 tidak
    // pernah lolos), Kirim DA tangga terkunci — TERMASUK sesudah
    // lompatan klasik dari preloader berhasil.
    // ------------------------------------------------------------------
    check(
        "(d) unlockHwCodeForT1(PRELOADER, 0x989) = null (T1 terkunci)",
        LC.unlockHwCodeForT1(PRE, LinecodeLogic.HW_CODE) == null,
    )
    check(
        "(d) unlockHwCodeForT1(BROM, 0x989) = 0x989 (regresi v1.1.0)",
        LC.unlockHwCodeForT1(BROM, LinecodeLogic.HW_CODE) == LinecodeLogic.HW_CODE,
    )
    check(
        "(d) canRunT1 dari bacaan preloader (hwCode null) = false",
        !LC.canRunT1(true, LC.unlockHwCodeForT1(PRE, LinecodeLogic.HW_CODE)),
    )
    var st = LC.onClassicDaJumped(LinecodeLogic.LadderState())
    check("(d) sesudah lompatan klasik: T2 tetap terkunci", !LC.canRunT2(st))
    check("(d) sesudah lompatan klasik: Kirim DA tangga tetap terkunci", !LC.canSendDaInLadder(st))

    // ------------------------------------------------------------------
    // (e) Lompatan klasik (dari preloader) memenuhi prasyarat T3a,
    // sama seperti lompatan tangga; T3a hanya jalan sekali per sesi
    // DA dan terbuka lagi sesudah sesi DA diputus.
    // ------------------------------------------------------------------
    check("(e) sebelum lompatan: T3a terkunci", !LC.canRunT3a(LinecodeLogic.LadderState()))
    check("(e) sesudah lompatan klasik: T3a TERBUKA", LC.canRunT3a(st))
    st = LC.onT3aPassed(st)
    check("(e) sesudah T3a lolos: T3a terkunci lagi", !LC.canRunT3a(st))
    val stRe = LC.onDaSessionDisconnect(st)
    check(
        "(e) putus sesi DA: T3a bisa diulang dari lompatan klasik yang sama",
        LC.canRunT3a(stRe) && stRe.classicDaJumped,
    )

    // ------------------------------------------------------------------
    // (f) v1.3.6 (A): T3b terbuka dari sesi tersinkron mana pun.
    // Jalur klasik (3a lolos) membuka 3b tetapi BUKAN Backup;
    // jalur tangga penuh (regresi) tetap membuka keduanya.
    // ------------------------------------------------------------------
    // v1.3.6 (A — pengungkapan perubahan pin, KEBALIKAN vonis lama):
    // gerbang Linecode untuk 3b DICABUT atas perintah user — di
    // perangkat, sesi klasik tersinkron membuktikan DA1 hidup dan
    // acuan (mtkclient/Penumbra) menjalankan bootToDa2 dari sesi
    // DA1 tersinkron mana pun. Pin lama ("TETAP terkunci") diganti
    // pin baru: jalur klasik + T3a lolos kini MEMBUKA 3b. Backup
    // tetap terkunci sampai 3b lolos (tidak berubah).
    check("(f) jalur klasik + T3a lolos: T3b TERBUKA (v1.3.6 A)", LC.canRunT3b(st))
    check("(f) jalur klasik + T3a lolos: Backup TETAP terkunci", !LC.canBackup(st))
    var lad = LinecodeLogic.LadderState()
    lad = LC.onT1Passed(lad)
    lad = LC.onT2Passed(lad)
    lad = LC.onDaJumped(lad)
    check("(f) regresi tangga: T3a terbuka dari lompatan tangga", LC.canRunT3a(lad))
    lad = LC.onT3aPassed(lad)
    check("(f) regresi tangga: T3b terbuka hanya di jalur tangga (T2 lolos)", LC.canRunT3b(lad))
    lad = LC.onT3bPassed(lad)
    check("(f) regresi tangga: Backup terbuka sesudah T3b", LC.canBackup(lad))
    check(
        "(f) putus BROM menggugurkan semuanya (termasuk classicDaJumped)",
        LC.onDisconnect(st).let {
            !it.classicDaJumped && !LC.canRunT3a(it) && !LC.canRunT3b(it)
        },
    )

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS") else println("ADA UJI GAGAL")
}
