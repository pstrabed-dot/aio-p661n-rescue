// Harness v1.3.7 — Workstream A (bedah DA_HASH_MISMATCH) + B
// (kejujuran tangkap-ulang sesudah Putuskan). Bukti perangkat:
// log v1.3.6 20261129-103839 — 3b gagal deterministik 0xC0070004
// (DA_HASH_MISMATCH) lalu 0xC0010001 generik; badai sambung-ulang
// sesudah Putuskan 10:37:12; PID 0x2001 tampil "(UNKNOWN)".
//
// Menguji:
//  A1. Identitas kontainer nyata + geometri region DA2.
//  A2. Byte upload stok: stockDa2NoSig == 421.724 byte, SHA-256
//      d9556aff… — PERSIS digest yang termuat di slot hash DA1
//      offset 243520 (dibuktikan lewat fungsi produksi
//      computeHashBinding/calcDaHash/verifyBinding, bukan hitung
//      ulang lepas).
//  A3. Digest DA2 TER-PATCH (e936c67a…) TIDAK termuat di DA1 stok
//      — akar mismatch v1.3.6; pasangan ter-patch konsisten-diri.
//  A4. Tabel keputusan da2UploadFor (stok vs ter-patch vs null).
//  A5. Ikatan source: bootToDa2 memasang bootToRejected + baris
//      makna DA_HASH_MISMATCH; handler 3b memilih byte via
//      da2UploadFor, menggugurkan tekanan ulang, tombol memuat
//      !bootToRejected; teks tebakan lama hilang.
//  B1. MtkDevices.classify: 0x2001 == DA_MODE; mode lain utuh.
//  B2. Baris B1/B2 + vonis tekanan-ulang 3b terklasifikasi
//      NETRAL (LogSeverityLogic); vonis akhir 3b tetap ERROR.
//  B3. Tabel keputusan kunci Putuskan (disconnectLatch*).
//  J.  Versi 1.3.10 / versionCode 120.
//
// Argumen: [0]=MT6833_2.bin [1]=DaSessionClient.kt
//          [2]=MainActivity.kt [3]=build.gradle.kts
import com.khajat.p661nrescue.usb.CatchLogic
import com.khajat.p661nrescue.usb.DaInspectorLogic
import com.khajat.p661nrescue.usb.DaPatchLogic
import com.khajat.p661nrescue.usb.LogSeverityLogic
import com.khajat.p661nrescue.usb.MtkDevices
import java.io.File
import java.security.MessageDigest

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS: $name") }
    else { fail++; println("FAIL: $name ${if (extra.isNotEmpty()) "($extra)" else ""}") }
}

fun sha256Hex(data: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(data)
        .joinToString("") { "%02x".format(it) }

fun main(args: Array<String>) {
    val container = File(args[0]).readBytes()
    val clientSrc = File(args[1]).readText()
    val mainSrc = File(args[2]).readText()
    val gradle = File(args[3]).readText()

    // --- A1: identitas + geometri --------------------------------
    check("A1: kontainer 771152 byte", container.size == 771152, "${container.size}")
    check(
        "A1: SHA-256 kontainer fd05df0a...",
        sha256Hex(container) == "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02",
    )
    check("A1: containerMatchesSpec", DaPatchLogic.containerMatchesSpec(container))
    val ext2 = DaPatchLogic.extractDa2(container)
    check("A2: extractDa2 ketemu", ext2 != null)
    if (ext2 != null) {
        check("A1: DA2 offset 349172", ext2.region.offset == 349172L, "${ext2.region.offset}")
        check("A1: DA2 panjang 421980", ext2.region.length == 421980L, "${ext2.region.length}")
        check("A1: DA2 sigLen 256", ext2.region.sigLen == 256L, "${ext2.region.sigLen}")
        check("A1: DA2 addr 0x40000000", ext2.region.addr == 0x40000000L)
    }

    // --- A2: byte stok = yang diharapkan DA1 stok ----------------
    val stock = DaPatchLogic.stockDa2NoSig(container)
    check("A2: stockDa2NoSig ketemu", stock != null)
    if (stock != null && ext2 != null) {
        check("A2: stok 421724 byte", stock.size == 421724, "${stock.size}")
        check(
            "A2: SHA-256 stok d9556aff...",
            sha256Hex(stock) == "d9556aff71ab7401c2d738b30dfef112d67e9464420d7dfff51e7bb09965f801",
            sha256Hex(stock),
        )
        check(
            "A2: stok == region DA2 terpotong sig",
            stock.contentEquals(ext2.bytes.copyOf(ext2.bytes.size - 256)),
        )
    }
    val da1Ext = DaInspectorLogic.extractDa1(container)
    check("A2: extractDa1 ketemu", da1Ext != null)
    if (da1Ext != null && ext2 != null) {
        val da1 = da1Ext.bytes
        val binding = DaPatchLogic.computeHashBinding(da1, ext2.bytes, 256)
        check("A2: computeHashBinding ketemu", binding != null)
        if (binding != null) {
            check("A2: mode hash SHA-256 (2)", binding.mode == 2, "${binding.mode}")
            check("A2: slot hash di DA1 offset 243520", binding.pos == 243520, "${binding.pos}")
            check("A2: hashLenInput 421724 (terpotong sig)", binding.hashLenInput == 421724, "${binding.hashLenInput}")
            check(
                "A2: verifyBinding(DA1 stok, DA2 utuh) true",
                DaPatchLogic.verifyBinding(da1, ext2.bytes, binding),
            )
        }
        // Slot mentah: 32 byte digest + 4 byte nol (mode SHA-256 v5).
        val slotTailZero = (0..3).all { da1[243520 + 32 + it] == 0.toByte() }
        check("A2: 4 byte ekor slot nol (mode SHA-256)", slotTailZero)
    }

    // --- A3: ter-patch TIDAK diharapkan DA1 stok ------------------
    val pair = DaPatchLogic.preparePatchedPair(container)
    check("A3: preparePatchedPair ketemu", pair != null)
    if (pair != null && da1Ext != null) {
        check(
            "A3: SHA-256 DA2 ter-patch e936c67a...",
            sha256Hex(pair.da2PatchedNoSig) == "e936c67a3651a47ec7c116c0063659a7977950a2e63b3c6e49cd43f2e6f86d57",
            sha256Hex(pair.da2PatchedNoSig),
        )
        val patchedDigest = MessageDigest.getInstance("SHA-256").digest(pair.da2PatchedNoSig)
        check(
            "A3: digest ter-patch TIDAK termuat di DA1 stok (akar mismatch)",
            DaPatchLogic.indexOf(da1Ext.bytes, patchedDigest) == -1,
        )
        check(
            "A3: pasangan konsisten-diri (DA1 ter-patch memuat hash DA2 ter-patch)",
            DaPatchLogic.verifyBinding(
                pair.da1Patched, pair.da2PatchedNoSig,
                DaPatchLogic.HashBinding(pair.hashPos, pair.hashMode, pair.da2PatchedNoSig.size),
            ),
        )
        check("A3: DA2 ter-patch 421724 byte", pair.da2PatchedNoSig.size == 421724)
    }

    // --- A4: tabel keputusan pemilihan byte -----------------------
    if (stock != null && pair != null) {
        check(
            "A4: sesi stok -> byte stok",
            DaPatchLogic.da2UploadFor(container, pair, false)?.contentEquals(stock) == true,
        )
        check(
            "A4: sesi ter-patch -> byte ter-patch",
            DaPatchLogic.da2UploadFor(container, pair, true)?.contentEquals(pair.da2PatchedNoSig) == true,
        )
        check(
            "A4: sesi stok tanpa pair -> byte stok",
            DaPatchLogic.da2UploadFor(container, null, false)?.contentEquals(stock) == true,
        )
        check(
            "A4: sesi ter-patch tanpa pair -> null (jujur, bukan tebakan)",
            DaPatchLogic.da2UploadFor(container, null, true) == null,
        )
        check(
            "A4: byte sesi stok hash-nya d9556aff (yang disimpan DA1 stok)",
            sha256Hex(DaPatchLogic.da2UploadFor(container, pair, false)!!) ==
                "d9556aff71ab7401c2d738b30dfef112d67e9464420d7dfff51e7bb09965f801",
        )
    }

    // --- A5: ikatan source ----------------------------------------
    check("A5: DaSessionClient punya bootToRejected", clientSrc.contains("var bootToRejected"))
    check(
        "A5: bootToDa2 memasang bootToRejected di semua jalur gagal (>=3)",
        clientSrc.split("bootToRejected = true").size - 1 >= 3,
        "${clientSrc.split("bootToRejected = true").size - 1}",
    )
    check(
        "A5: baris makna DA_HASH_MISMATCH terbukti",
        clientSrc.contains("BOOT_TO ditolak DA_HASH_MISMATCH — DA2 yang di-upload tidak cocok dengan hash DA2 yang disimpan DA1 yang sedang jalan."),
    )
    check(
        "A5: handler 3b memilih byte via da2UploadFor(daSentPatched)",
        mainSrc.contains("DaPatchLogic.da2UploadFor(bytes, pair, daSentPatched)"),
    )
    check(
        "A5: MainActivity tidak lagi meng-upload da2PatchedNoSig langsung",
        !mainSrc.contains("da2PatchedNoSig"),
    )
    check(
        "A5: handler 3b menggugurkan tekanan ulang di sesi tertolak",
        mainSrc.contains("if (session.bootToRejected)"),
    )
    check(
        "A5: tombol 3b memuat !bootToRejected",
        mainSrc.contains("!daSession!!.bootToRejected"),
    )
    check(
        "A5: rantai mencatat attDa1Patched dari cabang kirim yang sama",
        mainSrc.contains("attDa1Patched = ladder.t2Passed && pair != null"),
    )
    check(
        "A5: identitas lompatan dicatat di tingkat sesi BROM",
        mainSrc.contains("lastJumpDa1Patched = autoDa1Patched"),
    )
    check(
        "A5: teks tebakan lama (ikat hash / anti-rollback) hilang",
        !mainSrc.contains("ikat hash / anti-rollback / DA2 ditolak"),
    )
    check(
        "A5: gerbang pair==null lama di 3b hilang",
        !mainSrc.contains("3b butuh MT6833_2.bin (hash fd05df0a...)"),
    )

    // --- B1: klasifikasi PID ---------------------------------------
    check("B1: 0x0E8D/0x2001 == DA_MODE", MtkDevices.classify(0x0E8D, 0x2001) == MtkDevices.Mode.DA_MODE)
    check("B1: 0x0E8D/0x2000 == PRELOADER", MtkDevices.classify(0x0E8D, 0x2000) == MtkDevices.Mode.PRELOADER)
    check("B1: 0x0E8D/0x0003 == BROM", MtkDevices.classify(0x0E8D, 0x0003) == MtkDevices.Mode.BROM)
    check("B1: 0x0E8D/0x201C == FASTBOOT", MtkDevices.classify(0x0E8D, 0x201C) == MtkDevices.Mode.FASTBOOT)
    check("B1: 0x18D1/0xD00D == FASTBOOT", MtkDevices.classify(0x18D1, 0xD00D) == MtkDevices.Mode.FASTBOOT)
    check("B1: 0x0E8D/0x9999 == UNKNOWN", MtkDevices.classify(0x0E8D, 0x9999) == MtkDevices.Mode.UNKNOWN)
    check("B1: PID_DA_MODE == 0x2001", MtkDevices.PID_DA_MODE == 0x2001)
    check(
        "B1: loop Auto-Detect menjelaskan penampakan 0x2001",
        mainSrc.contains("target masih di mode DA (PID 0x2001, DA1 aktif di RAM)"),
    )

    // --- B2: warna baris baru --------------------------------------
    check(
        "B2: baris mode DA NETRAL",
        LogSeverityLogic.classify(
            "Auto-Detect: target masih di mode DA (PID 0x2001, DA1 aktif di RAM) — bukan preloader; matikan total lalu colok lagi untuk tangkapan baru.",
        ) == LogSeverityLogic.Level.NEUTRAL,
    )
    check(
        "B2: baris sesudah Putuskan NETRAL",
        LogSeverityLogic.classify(
            "Target mungkin masih hidup di mode DA/preloader — matikan total sebelum tangkapan berikutnya.",
        ) == LogSeverityLogic.Level.NEUTRAL,
    )
    check(
        "B2: baris Putuskan tampil di kedua tombol putus (2x)",
        mainSrc.split("Target mungkin masih hidup di mode DA/preloader — matikan total sebelum tangkapan berikutnya.").size - 1 == 2,
    )
    check(
        "B2: vonis tekanan-ulang 3b NETRAL",
        LogSeverityLogic.classify(
            "Tahap 3b: sesi DA sudah ditolak BOOT_TO — putuskan sesi, matikan target total, lalu Send DA ulang untuk sesi baru.",
        ) == LogSeverityLogic.Level.NEUTRAL,
    )
    check(
        "B2: vonis akhir 3b tetap ERROR",
        LogSeverityLogic.classify(
            "Tahap 3b: BOOT_TO DA2 gagal — status perangkat di log. Sesi DA mati untuk 3b; putuskan sesi lalu Send DA ulang untuk sesi baru.",
        ) == LogSeverityLogic.Level.ERROR,
    )

    // --- B3: kunci Putuskan -----------------------------------------
    check("B3: tanpa kunci -> tidak memblokir", !CatchLogic.disconnectLatchBlocks(null, 0x2000))
    check("B3: kunci PID sama -> memblokir", CatchLogic.disconnectLatchBlocks(0x2000, 0x2000))
    check("B3: kunci PID lain -> tidak memblokir", !CatchLogic.disconnectLatchBlocks(0x2000, 0x0003))
    check("B3: tanpa kunci -> tidak lepas", !CatchLogic.disconnectLatchClears(null, emptySet()))
    check("B3: PID masih terlihat -> kunci bertahan", !CatchLogic.disconnectLatchClears(0x2000, setOf(0x2000, 0x2001)))
    check("B3: PID hilang -> kunci lepas", CatchLogic.disconnectLatchClears(0x2000, setOf(0x0003)))
    check("B3: daftar kosong -> kunci lepas", CatchLogic.disconnectLatchClears(0x2000, emptySet()))
    check(
        "B3: Putuskan BROM memasang kunci dari sessionPid",
        mainSrc.contains("disconnectLatchPid = sessionPid ?: disconnectLatchPid"),
    )
    check(
        "B3: loop memakai disconnectLatchBlocks",
        mainSrc.contains("CatchLogic.disconnectLatchBlocks(disconnectLatchPid, device.productId)"),
    )
    check(
        "B3: loop memakai disconnectLatchClears",
        mainSrc.contains("CatchLogic.disconnectLatchClears(disconnectLatchPid"),
    )

    // --- J: versi ----------------------------------------------------
    check("J: versionCode 120", gradle.contains("versionCode = 120"))
    check("J: versionName 1.3.10", gradle.contains("versionName = \"1.3.10\""))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
