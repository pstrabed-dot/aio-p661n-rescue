package com.khajat.p661nrescue.usb

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import java.io.InputStream

/**
 * Klien protokol fastboot lengkap untuk kebutuhan penyelamatan P661N:
 * getvar (baca), flash (tulis partisi, streaming), erase, reboot, set_active.
 *
 * Protokol fastboot lewat USB: host mengirim perintah ASCII; perangkat
 * menjawab paket berawalan 4 huruf status — OKAY (selesai), FAIL (gagal),
 * INFO (pesan, lanjut membaca), DATA (untuk perintah download: perangkat
 * siap menerima tepat sekian byte data mentah).
 *
 * Flash berjalan begini: host kirim "download:<ukuran hex 8 digit>",
 * perangkat menjawab DATA<ukuran yang diterima>, host mengalirkan byte
 * image persis sebanyak itu, lalu perangkat mem-flash dan menjawab OKAY.
 */
class FastbootClient(
    private val connection: UsbDeviceConnection,
    private val log: (String) -> Unit,
) {
    private var inEndpoint: UsbEndpoint? = null
    private var outEndpoint: UsbEndpoint? = null
    private var claimed: UsbInterface? = null

    fun open(device: UsbDevice): Boolean {
        val iface = findFastbootInterface(device) ?: run {
            log("Interface fastboot tidak ditemukan di perangkat ini.")
            return false
        }
        inEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_IN)
        outEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_OUT)
        if (inEndpoint == null || outEndpoint == null) {
            log("Endpoint fastboot tidak lengkap.")
            return false
        }
        if (!connection.claimInterface(iface, true)) {
            log("Gagal klaim interface fastboot.")
            return false
        }
        claimed = iface
        return true
    }

    fun close() {
        claimed?.let { connection.releaseInterface(it) }
        claimed = null
    }

    /**
     * Pembersihan endpoint untuk sesi fastboot yang baru saja didapat lewat
     * Force Fastboot — dipanggil SETELAH open() dan SEBELUM getvar pertama,
     * dan HANYA dari jalur Force Fastboot (koneksi fastboot normal tidak
     * diubah perilakunya).
     *
     * Mengikuti implementasi referensi ardiandideyashidiq/force-fastboot-
     * android (GPL-3.0; mekanisme force-fastboot dari R0rt1z2): perangkat
     * MTK yang baru beralih dari preloader bisa membawa state data-toggle
     * basi di endpoint bulk-nya, sehingga urutan ini dijalankan:
     *   1. kuras (drain) sisa byte di endpoint IN,
     *   2. CLEAR_FEATURE(ENDPOINT_HALT) ke endpoint OUT lalu IN —
     *      mereset data toggle ke DATA0 (USB 2.0 §9.4.1),
     *   3. SET_INTERFACE alt=0 — mereset semua endpoint di interface
     *      (USB 2.0 §9.4.11).
     * Semua langkah usaha-terbaik: kegagalan satu langkah dicatat ke log
     * dan tidak menggagalkan sesi.
     */
    fun resetEndpointsAfterForceFastboot() {
        val inn = inEndpoint ?: return
        val out = outEndpoint ?: return
        val iface = claimed ?: return

        // 1. Kuras sisa byte di endpoint IN (timeout pendek; berhenti saat kosong).
        try {
            val drain = ByteArray(512)
            var rounds = 0
            while (rounds < 100 && connection.bulkTransfer(inn, drain, drain.size, 50) > 0) {
                rounds++
            }
            log("Pembersihan endpoint: drain IN selesai ($rounds paket sisa).")
        } catch (e: Exception) {
            log("Pembersihan endpoint: drain IN dilewati (${e.message}).")
        }

        // 2. CLEAR_FEATURE(ENDPOINT_HALT): bmRequestType 0x02 (standard,
        //    recipient endpoint), bRequest 0x01, wValue 0 (ENDPOINT_HALT),
        //    wIndex = alamat endpoint.
        for (ep in listOf(out, inn)) {
            try {
                val r = connection.controlTransfer(0x02, 0x01, 0, ep.address, null, 0, 1000)
                log("Pembersihan endpoint: CLEAR_FEATURE(ENDPOINT_HALT) 0x${Integer.toHexString(ep.address)} -> $r.")
            } catch (e: Exception) {
                log("Pembersihan endpoint: CLEAR_FEATURE 0x${Integer.toHexString(ep.address)} dilewati (${e.message}).")
            }
        }

        // 3. SET_INTERFACE alt setting 0: bmRequestType 0x01 (standard,
        //    recipient interface), bRequest 0x0B, wValue 0, wIndex = id interface.
        try {
            val r = connection.controlTransfer(0x01, 0x0B, 0, iface.id, null, 0, 1000)
            log("Pembersihan endpoint: SET_INTERFACE alt=0 -> $r.")
        } catch (e: Exception) {
            log("Pembersihan endpoint: SET_INTERFACE dilewati (${e.message}).")
        }
    }

    // ---------- lapisan paket ----------

    private data class Response(val header: String, val payload: String)

    /**
     * v1.3.0 (audit PB-1): penanda operasi terakhir berakhir TIMEOUT.
     * Timeout fastboot berbahaya beda dari FAIL: FAIL adalah jawaban
     * protokol yang sah (aliran tetap sinkron), sedangkan timeout
     * berarti jawaban OKAY bisa tiba TERLAMBAT dan mengantre di
     * endpoint IN — tanpa penanganan, jawaban basi itu terbaca
     * sebagai jawaban perintah BERIKUTNYA (terbukti di perangkat
     * 28 Nov 2026 pk 08:49: nilai getvar tercatat di bawah nama
     * variabel yang salah). Obatnya: sesudah timeout, endpoint
     * di-resync (kuras IN + CLEAR_FEATURE) sebelum perintah lain
     * dikirim, dan queryBasics MEMBATALKAN sisa batch-nya.
     */
    private var lastOpTimedOut = false

    /** Resync endpoint sesudah timeout: kuras IN + CLEAR_FEATURE(ENDPOINT_HALT) IN. Usaha-terbaik. */
    private fun resyncAfterTimeout() {
        val inn = inEndpoint ?: return
        try {
            val drain = ByteArray(512)
            var rounds = 0
            while (rounds < 100 && connection.bulkTransfer(inn, drain, drain.size, 50) > 0) {
                rounds++
            }
            connection.controlTransfer(0x02, 0x01, 0, inn.address, null, 0, 1000)
            log("Resync endpoint sesudah timeout: $rounds paket basi dikuras, toggle IN di-reset.")
        } catch (e: Exception) {
            log("Resync endpoint sesudah timeout dilewati (${e.message}).")
        }
    }

    /** Membaca satu paket jawaban. Mengembalikan null bila habis waktu / transfer gagal. */
    private fun readPacket(timeoutMs: Int): Response? {
        val inn = inEndpoint ?: return null
        val buffer = ByteArray(4096)
        val read = connection.bulkTransfer(inn, buffer, buffer.size, timeoutMs)
        if (read < 4) return null
        val header = String(buffer, 0, 4, Charsets.US_ASCII)
        val payload = if (read > 4) String(buffer, 4, read - 4, Charsets.US_ASCII).trim() else ""
        return Response(header, payload)
    }

    /** Membaca jawaban sampai OKAY/FAIL/DATA; INFO dicatat ke log. */
    private fun readFinalResponse(timeoutMs: Int): Response? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val resp = readPacket(2000) ?: continue
            when (resp.header) {
                "INFO" -> log("  info: ${resp.payload}")
                "OKAY", "FAIL", "DATA" -> return resp
                else -> {
                    log("Jawaban fastboot tidak dikenal: ${resp.header} ${resp.payload}")
                    return null
                }
            }
        }
        return null
    }

    private fun sendRaw(bytes: ByteArray, offset: Int, length: Int, timeoutMs: Int): Boolean {
        val out = outEndpoint ?: return false
        var sent = 0
        while (sent < length) {
            val n = connection.bulkTransfer(out, bytes, offset + sent, length - sent, timeoutMs)
            if (n < 0) return false
            sent += n
        }
        return true
    }

    private fun sendCommandText(command: String): Boolean {
        val bytes = command.toByteArray(Charsets.US_ASCII)
        return sendRaw(bytes, 0, bytes.size, 5000)
    }

    // ---------- perintah publik ----------

    /** Mengembalikan nilai variabel, atau null bila FAIL / tidak menjawab. */
    fun getVar(name: String): String? {
        if (!sendCommandText("getvar:$name")) {
            log("Gagal mengirim getvar:$name")
            return null
        }
        val resp = readFinalResponse(5000) ?: run {
            log("getvar:$name timeout.")
            // v1.3.0 (PB-1): jawaban terlambat TIDAK boleh terbaca
            // sebagai jawaban perintah berikutnya — resync dulu.
            lastOpTimedOut = true
            resyncAfterTimeout()
            return null
        }
        lastOpTimedOut = false
        return when (resp.header) {
            "OKAY" -> resp.payload
            "FAIL" -> {
                log("getvar:$name dijawab FAIL (${resp.payload})")
                null
            }
            else -> null
        }
    }

    /** Tiga variabel pembuktian bahwa perangkat benar-benar hidup di fastboot. */
    fun queryBasics(): Map<String, String> {
        val result = linkedMapOf<String, String>()
        for (name in listOf("version-bootloader", "current-slot", "max-download-size", "unlocked")) {
            val value = getVar(name)
            if (value != null) result[name] = value
            // v1.3.0 (PB-1): satu timeout membatalkan sisa batch —
            // menulis terus ke endpoint yang macet hanya menumpuk
            // jawaban basi. FAIL (jawaban sah) tidak membatalkan.
            if (lastOpTimedOut) {
                log("Info perangkat dihentikan di getvar:$name (timeout) — sisa variabel tidak ditanya ke endpoint yang belum pulih.")
                break
            }
        }
        return result
    }

    /** Perintah sederhana yang jawabannya cukup OKAY/FAIL: reboot, erase, set_active, dll. */
    fun simpleCommand(command: String, timeoutMs: Int = 30000): Boolean {
        if (!sendCommandText(command)) {
            log("Gagal mengirim perintah: $command")
            return false
        }
        val resp = readFinalResponse(timeoutMs) ?: run {
            log("Perintah $command timeout.")
            // v1.3.0 (PB-1): sama seperti getvar — jangan biarkan
            // jawaban terlambat mengotori perintah berikutnya.
            lastOpTimedOut = true
            resyncAfterTimeout()
            return false
        }
        lastOpTimedOut = false
        return when (resp.header) {
            "OKAY" -> true
            "FAIL" -> {
                log("Perintah $command dijawab FAIL (${resp.payload})")
                false
            }
            else -> false
        }
    }

    fun erase(partition: String): Boolean {
        log("Menghapus partisi $partition ...")
        return simpleCommand("erase:$partition", 60000)
    }

    /**
     * max-download-size perangkat dalam byte. Fastboot menjawabnya
     * sebagai heksadesimal. Null bila perangkat tidak menjawab.
     */
    fun maxDownloadSize(): Long? {
        val raw = getVar("max-download-size") ?: return null
        val hex = raw.trim().removePrefix("0x").removePrefix("0X")
        return hex.toLongOrNull(16)?.takeIf { it > 0 }
    }

    /**
     * Flash vbmeta dengan verity + verification DINONAKTIFKAN (Up FW
     * langkah 1, v0.20): header AVB divalidasi dulu (magic "AVB0"),
     * lalu flags di offset 120 diset 3 pada SALINAN stream saat
     * dikirim. File asli user tidak diubah. Batal total (tidak ada
     * byte yang dikirim) bila image bukan AVB.
     * BELUM PERNAH DIUJI DI HP.
     */
    fun flashVbmetaDisable(
        partition: String,
        size: Long,
        openStream: () -> InputStream?,
        onProgress: (sentBytes: Long) -> Unit,
    ): Boolean {
        val probe = openStream() ?: run {
            log("File vbmeta tidak bisa dibuka.")
            return false
        }
        val head = probe.use { input ->
            val buf = ByteArray(VbmetaPatch.HEADER_MIN)
            var got = 0
            while (got < buf.size) {
                val n = input.read(buf, got, buf.size - got)
                if (n < 0) break
                got += n
            }
            buf.copyOf(got)
        }
        if (!VbmetaPatch.isAvb(head)) {
            log("DIBATALKAN: $partition bukan image vbmeta AVB (magic AVB0 tidak ditemukan). Tidak ada yang dikirim.")
            return false
        }
        val oldFlags = VbmetaPatch.readFlags(head)
        log("vbmeta $partition: magic AVB0 OK, flags lama=$oldFlags -> diset 3 (verity+verification nonaktif) pada salinan kiriman.")
        return flash(partition, size, { openStream()?.let { VbmetaPatchingInputStream(it) } }, onProgress)
    }

    /**
     * Flash satu partisi dari stream. [size] = ukuran pasti file dalam byte.
     * Mengembalikan true hanya bila perangkat menjawab OKAY di akhir.
     */
    fun flash(
        partition: String,
        size: Long,
        openStream: () -> InputStream?,
        onProgress: (sentBytes: Long) -> Unit,
    ): Boolean {
        if (size <= 0) {
            log("Ukuran file tidak valid untuk flash.")
            return false
        }
        // v1.3.0 (audit H-3): bidang ukuran perintah download: hanya
        // 8 digit hex — file di atas 4 GiB akan meluap diam-diam.
        // Jalur sparse tidak lewat sini per potongan > 4 GiB, jadi
        // penolakan ini hanya menyentuh image mentah raksasa.
        if (size > 0xFFFFFFFFL) {
            log("Ukuran file $size byte melebihi batas protokol fastboot (4 GiB) untuk satu perintah download — flash dibatalkan sebelum ada byte dikirim. Pakai jalur sparse (Full Flash) untuk image sebesar itu.")
            return false
        }
        val sizeHex = "%08x".format(size)
        if (!sendCommandText("download:$sizeHex")) {
            log("Gagal mengirim perintah download.")
            return false
        }
        val dataResp = readFinalResponse(10000) ?: run {
            log("Perangkat tidak menjawab perintah download.")
            return false
        }
        if (dataResp.header == "FAIL") {
            log("Download ditolak perangkat: ${dataResp.payload}")
            return false
        }
        if (dataResp.header != "DATA") {
            log("Jawaban download tidak terduga: ${dataResp.header} ${dataResp.payload}")
            return false
        }
        val accepted = dataResp.payload.trim().toLongOrNull(16) ?: -1
        if (accepted < size) {
            log(
                "Perangkat hanya menerima $accepted byte (max-download-size), " +
                    "file ini $size byte. Flash dibatalkan sebelum data dikirim."
            )
            return false
        }
        val stream = openStream() ?: run {
            log("File image tidak bisa dibuka.")
            return false
        }
        var sent = 0L
        val chunk = ByteArray(64 * 1024)
        stream.use { input ->
            while (sent < size) {
                val want = minOf(chunk.size.toLong(), size - sent).toInt()
                val read = input.read(chunk, 0, want)
                if (read < 0) {
                    log("File berakhir sebelum $size byte terkirim (terkirim $sent).")
                    return false
                }
                if (!sendRaw(chunk, 0, read, 30000)) {
                    log("Transfer data gagal di byte $sent.")
                    return false
                }
                sent += read
                onProgress(sent)
            }
        }
        log("Data terkirim penuh ($sent byte). Menunggu konfirmasi download...")
        val dlResp = readFinalResponse(60000) ?: run {
            log("Perangkat tidak mengonfirmasi download (timeout).")
            lastOpTimedOut = true
            resyncAfterTimeout()
            return false
        }
        if (dlResp.header != "OKAY") {
            log("Download dijawab ${dlResp.header} (${dlResp.payload})")
            return false
        }
        log("Download diterima. Flash ke partisi $partition ...")
        if (!sendCommandText("flash:$partition")) {
            log("Gagal mengirim perintah flash:$partition")
            return false
        }
        val resp = readFinalResponse(180000) ?: run {
            log("Perangkat tidak menjawab setelah flash (habis waktu).")
            lastOpTimedOut = true
            resyncAfterTimeout()
            return false
        }
        return when (resp.header) {
            "OKAY" -> true
            "FAIL" -> {
                log("Flash dijawab FAIL (${resp.payload})")
                false
            }
            else -> false
        }
    }

    private fun findFastbootInterface(device: UsbDevice): UsbInterface? {
        var fallback: UsbInterface? = null
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            val hasIn = bulkEndpoint(iface, UsbConstants.USB_DIR_IN) != null
            val hasOut = bulkEndpoint(iface, UsbConstants.USB_DIR_OUT) != null
            if (!hasIn || !hasOut) continue
            if (iface.interfaceClass == 0xFF && iface.interfaceSubclass == 0x42 && iface.interfaceProtocol == 0x03) {
                return iface
            }
            if (fallback == null) fallback = iface
        }
        return fallback
    }

    private fun bulkEndpoint(iface: UsbInterface, direction: Int): UsbEndpoint? {
        for (i in 0 until iface.endpointCount) {
            val ep = iface.getEndpoint(i)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == direction) return ep
        }
        return null
    }
}
