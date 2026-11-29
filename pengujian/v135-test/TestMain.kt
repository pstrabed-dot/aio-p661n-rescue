// Harness v1.3.5 — bedah T3a 29 Nov 2026 + vonis panel AI 4 model
// (diskusi -> debat; hanya yang selamat yang dikirim) + perbaikan
// UX BROM dari keluhan perangkat user 29 Nov 07:55.
// Menguji:
//  A. Tanda tangan gema-tidak-terbalik (BromReadOnlyLogic.
//     isUninvertedEcho): tabel kebenaran untuk byte handshake.
//  B. Gerbang retry tangkapan (CatchLogic.
//     shouldRetryCatchAfterFailure): tanda tangan TIDAK PERNAH
//     di-retry; bentuk lain persis shouldRetryCatch lama (sapuan
//     ekuivalensi penuh).
//  C. Konstanta fase sinkron v1.3.5: write 5000 ms, deadline
//     percakapan 15000 ms (< masa hidup DA 20000 ms), read 2500 ms
//     tidak berubah.
//  D. Ikatan source DaSessionClient: attach() TANPA pembersihan
//     endpoint (F1 panel); open() TIDAK berubah; writeRaw TANPA
//     transfer kontrol + jeda 100 ms (F2); deadline dicek antar
//     anak tangga syncSession (F3); label transfer header/payload
//     + baris durasi TX (F4).
//  E. Ikatan source BromClient: early-exit gema-tidak-terbalik,
//     baris per-percobaan lewat progressLog, vonis akhir membawa
//     alasan terakhir.
//  F. Ikatan source MainActivity: Putuskan selalu bisa diketuk
//     (cancelBromConnection/cancelDaSession, tanpa gerbang busy),
//     kunci Auto-Detect, baris tenang, teks status polos baru,
//     teks panjang lama pergi, gerbang Kirim DA TIDAK dilemahkan,
//     addLogProgress ada.
//  G. Versi 1.3.5 / versionCode 115.
//
// Argumen: [0]=DaSessionClient.kt [1]=BromClient.kt
//          [2]=MainActivity.kt [3]=build.gradle.kts
import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.CatchLogic
import com.khajat.p661nrescue.usb.DaSessionLogic
import java.io.File

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS: $name") }
    else { fail++; println("FAIL: $name ${if (extra.isNotEmpty()) "($extra)" else ""}") }
}

fun region(src: String, start: String, end: String): String {
    val a = src.indexOf(start)
    if (a < 0) return ""
    val b = src.indexOf(end, a + start.length)
    return if (b < 0) src.substring(a) else src.substring(a, b)
}

fun main(args: Array<String>) {
    val daClient = File(args[0]).readText()
    val bromClient = File(args[1]).readText()
    val main = File(args[2]).readText()
    val gradle = File(args[3]).readText()

    // ---------- A. isUninvertedEcho ----------
    val a0 = 0xA0.toByte(); val inv = 0x5F.toByte()
    check("echo: 0xA0->0xA0 adalah tanda tangan", BromReadOnlyLogic.isUninvertedEcho(a0, a0))
    check("echo: 0xA0->0x5F (invert sah) bukan", !BromReadOnlyLogic.isUninvertedEcho(a0, inv))
    check("echo: 0xA0->0x52 (READY) bukan", !BromReadOnlyLogic.isUninvertedEcho(a0, 0x52.toByte()))
    check("echo: 0xA0->0x00 bukan", !BromReadOnlyLogic.isUninvertedEcho(a0, 0.toByte()))
    for (b in BromReadOnlyLogic.HANDSHAKE_BYTES) {
        check(
            "echo: byte 0x%02X kembali utuh = tanda tangan".format(b),
            BromReadOnlyLogic.isUninvertedEcho(b, b),
        )
        check(
            "echo: byte 0x%02X invert = bukan tanda tangan".format(b),
            !BromReadOnlyLogic.isUninvertedEcho(b, BromReadOnlyLogic.expectedHandshakeEcho(b)),
        )
    }

    // ---------- B. shouldRetryCatchAfterFailure ----------
    check(
        "catch: tanda tangan -> TIDAK retry walau perangkat hadir & jendela segar",
        !CatchLogic.shouldRetryCatchAfterFailure(1, true, 100, uninvertedEcho = true),
    )
    check(
        "catch: tanda tangan -> TIDAK retry di percobaan terakhir sekalipun",
        !CatchLogic.shouldRetryCatchAfterFailure(4, true, 100, uninvertedEcho = true),
    )
    check(
        "catch: tanpa tanda tangan -> retry seperti aturan lama",
        CatchLogic.shouldRetryCatchAfterFailure(1, true, 100, uninvertedEcho = false),
    )
    // Sapuan ekuivalensi: tanpa tanda tangan, keputusan HARUS sama
    // persis dengan shouldRetryCatch di seluruh kisi parameter.
    var equiv = true
    for (att in 0..7) for (present in listOf(true, false)) for (elapsed in listOf(0L, 1L, 14_999L, 15_000L, 20_000L, 60_000L)) {
        if (CatchLogic.shouldRetryCatchAfterFailure(att, present, elapsed, uninvertedEcho = false) !=
            CatchLogic.shouldRetryCatch(att, present, elapsed)
        ) equiv = false
        if (CatchLogic.shouldRetryCatchAfterFailure(att, present, elapsed, uninvertedEcho = true)) equiv = false
    }
    check("catch: sapuan ekuivalensi penuh vs shouldRetryCatch (+ tanda tangan selalu false)", equiv)

    // ---------- C. Konstanta fase sinkron ----------
    check("sync: SYNC_WRITE_TIMEOUT_MS = 5000 (kembali)", DaSessionLogic.SYNC_WRITE_TIMEOUT_MS == 5000)
    check("sync: SYNC_READ_TIMEOUT_MS = 2500 (tidak berubah)", DaSessionLogic.SYNC_READ_TIMEOUT_MS == 2500)
    check("sync: deadline percakapan = 15000", DaSessionLogic.SYNC_CONVERSATION_DEADLINE_MS == 15000)
    check(
        "sync: deadline < masa hidup DA (20000)",
        DaSessionLogic.SYNC_CONVERSATION_DEADLINE_MS < 20_000,
    )

    // ---------- D. DaSessionClient ----------
    val attachRegion = region(daClient, "fun attach(", "fun close()")
    check("F1: attach() ada", attachRegion.isNotEmpty())
    // Catatan: yang dipin adalah PANGGILANNYA — kata
    // "clearEndpointHalts" sah muncul di komentar attach() yang
    // mencatat penghapusannya.
    check("F1: attach() TANPA panggilan clearEndpointHalts", !attachRegion.contains("clearEndpointHalts(iface)"))
    check("F1: attach() TANPA transfer kontrol apa pun", !attachRegion.contains("controlTransfer"))
    val openRegion = region(daClient, "fun open(device: UsbDevice)", "fun attach(")
    check("F1: open() TIDAK berubah — pembersihan endpoint tetap di jalur koneksi segar", openRegion.contains("clearEndpointHalts(iface)"))
    val writeRawRegion = region(daClient, "private fun writeRaw(", "private fun readExact(")
    check("F2: writeRaw ada", writeRawRegion.isNotEmpty())
    check("F2: writeRaw TANPA clearEndpointHalt", !writeRawRegion.contains("clearEndpointHalt"))
    check("F2: writeRaw TANPA controlTransfer", !writeRawRegion.contains("controlTransfer"))
    check("F2: writeRaw memakai jeda 100 ms sebelum percobaan ulang polos", writeRawRegion.contains("Thread.sleep(100)"))
    check("F4: writeRaw mencatat durasi kegagalan (elapsed ms)", writeRawRegion.contains("sesudah \$elapsed ms") || writeRawRegion.contains("elapsed"))
    val writePacketRegion = region(daClient, "private fun writePacket(", "private fun sendData(")
    check("F4: writePacket memberi label transfer header", writePacketRegion.contains("\"header\""))
    check("F4: writePacket memberi label transfer payload", writePacketRegion.contains("\"payload\""))
    check("F4: writePacket mencatat durasi TX paket", writePacketRegion.contains("TX paket selesai dalam"))
    val syncRegion = region(daClient, "fun syncSession(): Boolean", "fun readStorageInfo()")
    check("F3: syncSession memakai deadline percakapan", syncRegion.contains("SYNC_CONVERSATION_DEADLINE_MS"))
    check(
        "F3: deadline dicek antar anak tangga (>=4 titik cek)",
        syncRegion.split("syncDeadlineHit(").size - 1 >= 5, // 1 definisi + >=4 panggilan
        "ditemukan ${syncRegion.split("syncDeadlineHit(").size - 1}",
    )
    check("F3: cek sebelum SETUP_ENVIRONMENT", syncRegion.contains("syncDeadlineHit(\"SETUP_ENVIRONMENT\")"))
    check("F3: cek sebelum SETUP_HW_INIT_PARAMS", syncRegion.contains("syncDeadlineHit(\"SETUP_HW_INIT_PARAMS\")"))
    check("F5: byte paket tidak berubah — buildEnvParams tetap dipanggil syncSession", syncRegion.contains("DaSessionLogic.buildEnvParams()"))
    check("F5: urutan SYNC -> SETUP_ENVIRONMENT -> SETUP_HW_INIT_PARAMS utuh",
        syncRegion.indexOf("SYNC_SIGNAL") < syncRegion.indexOf("SETUP_ENVIRONMENT") &&
            syncRegion.indexOf("SETUP_ENVIRONMENT") < syncRegion.indexOf("SETUP_HW_INIT_PARAMS"))

    // ---------- E. BromClient ----------
    check("B: BromClient mengekspos lastHandshakeUninvertedEcho", bromClient.contains("var lastHandshakeUninvertedEcho"))
    check("B: BromClient memakai isUninvertedEcho", bromClient.contains("BromReadOnlyLogic.isUninvertedEcho"))
    check("B: early-exit hanya percobaan 1 langkah 0", bromClient.contains("attempt == 1 && stepIdx == 0"))
    check("C2: baris per-percobaan lewat progressLog", bromClient.contains("progressLog(\"handshake\""))
    check(
        "C2: baris per-percobaan TIDAK lagi log penuh",
        !bromClient.contains("log(\"Handshake percobaan"),
    )
    check(
        "C2: vonis akhir handshake membawa alasan terakhir",
        bromClient.contains("Handshake gagal sesudah \$maxAttempts percobaan — alasan terakhir:"),
    )

    // ---------- F. MainActivity ----------
    check(
        // v1.3.6 (E — pengungkapan perubahan pin): label tombol
        // Putuskan -> "Disconnect" (nama Inggris polos); sifat yang
        // dipin (selalu aktif, tanpa gerbang busy) TIDAK berubah.
        "C1: Putuskan BROM selalu aktif (cancelBromConnection, tanpa gerbang busy)",
        main.contains("OutlinedButton(onClick = { sfx.tap(); cancelBromConnection() }) { Text(\"Disconnect\") }"),
    )
    check(
        "C1: Putuskan Sesi DA selalu aktif (cancelDaSession, tanpa gerbang busy)",
        main.contains("OutlinedButton(onClick = { sfx.tap(); cancelDaSession() }) { Text(\"Disconnect\") }"),
    )
    check("C1: cancelBromConnection membatalkan Job", main.contains("fun cancelBromConnection()") && main.contains("bromJob?.cancel()"))
    check("C1: operasi panjang diluncurkan lewat launchBrom", main.contains("fun launchBrom(") && main.split("launchBrom {").size - 1 >= 6)
    check("C1: penjaga isActive di titik lanjut operasi", main.split("if (!isActive) return@launchBrom").size - 1 >= 6)
    check("B: connectAttempt memakai gerbang shouldRetryCatchAfterFailure", main.contains("CatchLogic.shouldRetryCatchAfterFailure"))
    check("B: kunci Auto-Detect uninvertedLatchPid ada", main.contains("uninvertedLatchPid"))
    check(
        "B: baris tenang muncul tepat 2x (log + teks kartu)",
        main.split("HP target belum siap ditangkap. Cabut kabel, pastikan HP target benar-benar mati, lalu colok lagi.").size - 1 == 2,
        "ditemukan ${main.split("HP target belum siap ditangkap").size - 1}",
    )
    check("C2: addLogProgress terdefinisi di AioApp", main.contains("fun addLogProgress(key: String, message: String)"))
    check("C2: baris retry tangkapan jadi progres", main.contains("addLogProgress(\"catch\""))
    check(
        "C2: baris retry tangkapan lama (log penuh) sudah pergi",
        !main.contains("gagal tapi perangkat masih terhubung — mengulang sambung+handshake"),
    )
    check(
        // v1.3.6 (C — pengungkapan perubahan pin): teks status
        // PRELOADER dipadatkan lagi mengikuti Hukum Teks; substansi
        // (ini preloader, Linecode tidak bisa dari sini) sama.
        "C3: teks PRELOADER polos baru ada",
        main.contains("Sesi PRELOADER, bukan BROM. Linecode tidak bisa dari sini."),
    )
    check(
        "C3: teks PRELOADER panjang lama pergi",
        !main.contains("Sesi PRELOADER (0x2000), bukan BROM: Tes Read-Only bisa jalan"),
    )
    check(
        "C3: vonis Kirim DA dipendekkan (T3a lolos otomatis)",
        main.contains("DA hidup, Tahap 3a lolos otomatis (info storage terbaca)."),
    )
    check(
        "GERBANG AMAN: Kirim DA tetap gerbang manual canSendClassicDa",
        main.contains("LinecodeLogic.canSendClassicDa(sessionStage, handshakeOk, daBytes != null, daPinned)"),
    )
    check(
        "GERBANG AMAN: tombol Kirim DA tetap enabled-gated (bukan selalu aktif)",
        main.contains("enabled = client != null && !busy &&"),
    )

    // ---------- G. Versi ----------
    check("versi: versionCode 120", gradle.contains("versionCode = 120"))
    check("versi: versionName 1.3.10", gradle.contains("versionName = \"1.3.10\""))

    println("TOTAL: $pass PASS / $fail FAIL")
    if (fail == 0) println("SEMUA UJI LULUS")
}
