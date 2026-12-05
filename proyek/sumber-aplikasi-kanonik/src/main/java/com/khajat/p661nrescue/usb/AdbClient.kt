package com.khajat.p661nrescue.usb

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import java.io.File
import java.io.InputStream
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

/**
 * Klien ADB minimal — untuk sideload recovery DAN reboot dari HP yang
 * masih menyala normal (layanan "reboot[:tujuan]").
 * Ini protokol ADB asli (bingkai pesan 24 byte + CNXN + OPEN + WRTE).
 *
 * Autentikasi RSA (perbaikan 24 Nov 2026 — sebelumnya klien ini MENYERAH
 * begitu perangkat menjawab AUTH, sehingga pop-up "Izinkan debugging USB?"
 * tidak pernah muncul di layar target): aplikasi membuat sepasang kunci
 * RSA 2048-bit sekali (disimpan di penyimpanan privat aplikasi), lalu
 * menjawab token AUTH dengan tanda tangan SHA1withRSA; bila kunci belum
 * dikenal perangkat, dikirim kunci publik format ADB dan perangkat
 * menampilkan pop-up izin — sekali diizinkan, kunci tersimpan di
 * /data/misc/adb/adb_keys target dan koneksi berikutnya langsung CNXN.
 * Recovery dalam mode sideload tidak menuntut AUTH (tanda tangan paket
 * zip itu sendiri yang menjadi gerbang keamanannya).
 */
class AdbClient(
    private val connection: UsbDeviceConnection,
    private val log: (String) -> Unit,
    private val context: Context? = null,
) {
    private var inEndpoint: UsbEndpoint? = null
    private var outEndpoint: UsbEndpoint? = null
    private var claimed: UsbInterface? = null
    private var remoteId: Int = 0
    private val localId: Int = 1

    companion object {
        private const val A_CNXN = 0x4e584e43
        private const val A_AUTH = 0x48545541
        private const val A_OPEN = 0x4e45504f
        private const val A_OKAY = 0x59414b4f
        private const val A_CLSE = 0x45534c43
        private const val A_WRTE = 0x45545257
        private const val VERSION = 0x01000000
        private const val MAX_PAYLOAD = 4096

        /** Apakah perangkat USB ini memaparkan interface ADB (FF/42/01)? */
        fun hasAdbInterface(device: UsbDevice): Boolean {
            for (i in 0 until device.interfaceCount) {
                val iface = device.getInterface(i)
                if (iface.interfaceClass == 0xFF && iface.interfaceSubclass == 0x42 && iface.interfaceProtocol == 0x01) {
                    return true
                }
            }
            return false
        }
    }

    private data class Message(val command: Int, val arg0: Int, val arg1: Int, val data: ByteArray)

    fun open(device: UsbDevice): Boolean {
        var iface: UsbInterface? = null
        for (i in 0 until device.interfaceCount) {
            val candidate = device.getInterface(i)
            if (candidate.interfaceClass == 0xFF && candidate.interfaceSubclass == 0x42 && candidate.interfaceProtocol == 0x01) {
                iface = candidate
                break
            }
        }
        if (iface == null) {
            log("Interface ADB (FF/42/01) tidak ditemukan di perangkat ini.")
            return false
        }
        inEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_IN)
        outEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_OUT)
        if (inEndpoint == null || outEndpoint == null) {
            log("Endpoint ADB tidak lengkap.")
            return false
        }
        if (!connection.claimInterface(iface, true)) {
            log("Gagal klaim interface ADB.")
            return false
        }
        claimed = iface
        return true
    }

    fun close() {
        claimed?.let { connection.releaseInterface(it) }
        claimed = null
    }

    // ---------- lapisan pesan ADB ----------

    private fun checksum(data: ByteArray): Int {
        var sum = 0
        for (b in data) sum += b.toInt() and 0xFF
        return sum
    }

    private fun sendMessage(command: Int, arg0: Int, arg1: Int, data: ByteArray): Boolean {
        val out = outEndpoint ?: return false
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(command)
        header.putInt(arg0)
        header.putInt(arg1)
        header.putInt(data.size)
        header.putInt(checksum(data))
        header.putInt(command.inv())
        if (!writeAll(out, header.array())) return false
        if (data.isNotEmpty()) return writeAll(out, data)
        return true
    }

    private fun writeAll(out: UsbEndpoint, bytes: ByteArray): Boolean {
        var sent = 0
        while (sent < bytes.size) {
            val n = connection.bulkTransfer(out, bytes, sent, bytes.size - sent, 10000)
            if (n < 0) return false
            sent += n
        }
        return true
    }

    private fun readExact(count: Int, timeoutMs: Int): ByteArray? {
        val inn = inEndpoint ?: return null
        val result = ByteArray(count)
        var got = 0
        val deadline = System.currentTimeMillis() + timeoutMs
        while (got < count && System.currentTimeMillis() < deadline) {
            val n = connection.bulkTransfer(inn, result, got, count - got, 2000)
            if (n < 0) continue
            got += n
        }
        return if (got == count) result else null
    }

    private fun readMessage(timeoutMs: Int): Message? {
        val headerBytes = readExact(24, timeoutMs) ?: return null
        val header = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN)
        val command = header.getInt(0)
        val arg0 = header.getInt(4)
        val arg1 = header.getInt(8)
        val length = header.getInt(12)
        val magic = header.getInt(20)
        if (magic != command.inv()) {
            log("Pesan ADB rusak (magic tidak cocok).")
            return null
        }
        if (length < 0 || length > 1024 * 1024) {
            log("Pesan ADB tidak wajar (panjang $length).")
            return null
        }
        val data = if (length > 0) readExact(length, timeoutMs) ?: return null else ByteArray(0)
        return Message(command, arg0, arg1, data)
    }

    // ---------- kunci RSA host (untuk AUTH) ----------

    // Muat kunci dari penyimpanan privat aplikasi, atau buat baru sekali
    // (RSA 2048-bit) bila belum ada / rusak. Kunci yang stabil = sidik
    // jari yang sama di pop-up target setiap kali, dan sekali diizinkan
    // target mengingatnya selamanya.
    private fun loadOrCreateKey(): KeyPair? {
        val ctx = context ?: return null
        val privFile = File(ctx.filesDir, "adb_host_key.priv")
        val pubFile = File(ctx.filesDir, "adb_host_key.pub")
        try {
            if (privFile.exists() && pubFile.exists()) {
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privFile.readBytes()))
                val pub = kf.generatePublic(X509EncodedKeySpec(pubFile.readBytes()))
                return KeyPair(pub, priv)
            }
        } catch (e: Exception) {
            log("Kunci ADB lama rusak, membuat baru.")
        }
        return try {
            val gen = KeyPairGenerator.getInstance("RSA")
            gen.initialize(2048)
            val kp = gen.generateKeyPair()
            privFile.writeBytes(kp.private.encoded)
            pubFile.writeBytes(kp.public.encoded)
            kp
        } catch (e: Exception) {
            log("Gagal membuat kunci ADB RSA: ${e.message}")
            null
        }
    }

    // Payload kunci publik format ADB (AOSP auth.cpp): base64 dari
    // [len LE][n0inv LE][modulus len byte LE][R^2 mod n len byte LE]
    // [exponen LE], lalu " " + nama + NUL. n0inv = -(n0^-1) mod 2^32.
    private fun adbPublicKeyPayload(pub: RSAPublicKey): ByteArray {
        val n = pub.modulus
        val len = (n.bitLength() + 7) / 8
        val two32 = BigInteger.ONE.shiftLeft(32)
        val n0 = n.mod(two32)
        val n0inv = two32.subtract(n0.modInverse(two32)).mod(two32)
        val rr = BigInteger.ONE.shiftLeft(2 * len * 8).mod(n)
        fun leBytes(v: BigInteger, size: Int): ByteArray {
            val raw = v.toByteArray() // big-endian; salin dari ujung jadi LE
            val out = ByteArray(size)
            for (i in 0 until minOf(size, raw.size)) out[i] = raw[raw.size - 1 - i]
            return out
        }
        val buf = ByteBuffer.allocate(4 + 4 + len + len + 4).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(len)
        buf.putInt(n0inv.toInt())
        buf.put(leBytes(n, len))
        buf.put(leBytes(rr, len))
        buf.putInt(pub.publicExponent.toInt())
        val b64 = android.util.Base64.encodeToString(buf.array(), android.util.Base64.NO_WRAP)
        return ("$b64 AIO-P661N@host\u0000").toByteArray(Charsets.US_ASCII)
    }

    private fun signToken(privateKey: PrivateKey, token: ByteArray): ByteArray? {
        return try {
            val sig = Signature.getInstance("SHA1withRSA")
            sig.initSign(privateKey)
            sig.update(token)
            sig.sign()
        } catch (e: Exception) {
            log("Gagal menandatangani token ADB: ${e.message}")
            null
        }
    }

    // ---------- alur sideload ----------

    /** Handshake CNXN, termasuk menjawab AUTH bila perangkat memintanya.
     *  [authHint] dipakai hanya bila autentikasi akhirnya tetap gagal. */
    fun connect(authHint: String? = null): Boolean {
        if (!sendMessage(A_CNXN, VERSION, MAX_PAYLOAD, "host::\u0000".toByteArray(Charsets.US_ASCII))) {
            log("Gagal mengirim CNXN ADB.")
            return false
        }
        val keyPair = loadOrCreateKey()
        var signatureSent = false
        var publicKeySent = false
        // Batas total 70 detik: sesudah kunci publik dikirim, user butuh
        // waktu menemukan pop-up di layar target dan menekan Izinkan.
        val deadline = System.currentTimeMillis() + 70_000
        while (System.currentTimeMillis() < deadline) {
            val remaining = (deadline - System.currentTimeMillis()).toInt()
            val msg = readMessage(minOf(10_000, remaining)) ?: run {
                log("Perangkat tidak menjawab CNXN ADB.")
                return false
            }
            when (msg.command) {
                A_CNXN -> {
                    val banner = String(msg.data, Charsets.US_ASCII).trim { it <= ' ' || it == '\u0000' }
                    log("ADB terhubung: $banner")
                    return true
                }
                A_AUTH -> {
                    if (msg.arg0 != 1) {
                        log("Jawaban AUTH tidak terduga (arg0=${msg.arg0}).")
                        return false
                    }
                    if (keyPair == null) {
                        log(authHint ?: "Perangkat meminta autentikasi ADB (AUTH), tapi aplikasi tidak punya kunci RSA untuk menjawabnya.")
                        return false
                    }
                    if (!signatureSent) {
                        signatureSent = true
                        val sig = signToken(keyPair.private, msg.data) ?: return false
                        if (!sendMessage(A_AUTH, 2, 0, sig)) {
                            log("Gagal mengirim tanda tangan ADB.")
                            return false
                        }
                        log("Mengirim tanda tangan ADB...")
                    } else if (!publicKeySent) {
                        publicKeySent = true
                        val pub = keyPair.public as? RSAPublicKey ?: run {
                            log("Kunci publik ADB bukan RSA.")
                            return false
                        }
                        if (!sendMessage(A_AUTH, 3, 0, adbPublicKeyPayload(pub))) {
                            log("Gagal mengirim kunci ADB.")
                            return false
                        }
                        log("Kunci ADB dikirim. Cek layar TARGET — pop-up \"Izinkan debugging USB?\" akan muncul. Tekan Izinkan, lalu tunggu.")
                    } else {
                        log("Menunggu persetujuan di layar target...")
                    }
                }
                A_CLSE -> {
                    log("Perangkat menutup koneksi ADB (CLSE).")
                    return false
                }
                else -> {
                    log("Jawaban CNXN tidak terduga: 0x%08X".format(msg.command))
                    return false
                }
            }
        }
        log("Waktu habis menunggu persetujuan ADB di layar target.")
        return false
    }

    /**
     * Meminta perangkat reboot lewat layanan ADB "reboot[:tujuan]".
     * Dipakai dari HP yang masih menyala normal (USB debugging aktif) —
     * tanpa perlu masuk fastboot dulu. Tujuan: "reboot" (sistem),
     * "reboot:bootloader", atau "reboot:recovery".
     * OKAY = perangkat menerima perintah. CLSE langsung sesudah OPEN juga
     * dihitung berhasil — adbd menutup stream saat perangkat mulai reboot.
     */
    fun reboot(service: String): Boolean {
        if (!sendMessage(A_OPEN, localId, 0, "$service\u0000".toByteArray(Charsets.US_ASCII))) {
            log("Gagal mengirim OPEN $service.")
            return false
        }
        val msg = readMessage(8000) ?: run {
            log("Perangkat tidak menjawab OPEN $service.")
            return false
        }
        return when (msg.command) {
            A_OKAY -> {
                remoteId = msg.arg0
                log("Perangkat menerima perintah $service.")
                true
            }
            A_CLSE -> {
                log("Perangkat menutup koneksi — kemungkinan sudah mulai reboot. Periksa layar target.")
                true
            }
            A_AUTH -> {
                log("Perangkat meminta autentikasi ADB (AUTH). Cek layar target dan izinkan perangkat ini, lalu tekan tombol lagi.")
                false
            }
            else -> {
                log("Jawaban OPEN $service tidak terduga: 0x%08X".format(msg.command))
                false
            }
        }
    }

    private fun openSideloadStream(): Boolean {
        if (!sendMessage(A_OPEN, localId, 0, "sideload\u0000".toByteArray(Charsets.US_ASCII))) {
            log("Gagal mengirim OPEN sideload.")
            return false
        }
        val msg = readMessage(8000) ?: run {
            log("Perangkat tidak menjawab OPEN sideload.")
            return false
        }
        return when (msg.command) {
            A_OKAY -> {
                remoteId = msg.arg0
                log("Stream sideload terbuka (id perangkat $remoteId).")
                true
            }
            A_CLSE -> {
                log("Perangkat menolak stream sideload (CLSE). Pastikan target sudah masuk menu 'Apply update from ADB'.")
                false
            }
            else -> {
                log("Jawaban OPEN tidak terduga: 0x%08X".format(msg.command))
                false
            }
        }
    }

    /** Menunggu OKAY untuk satu WRTE; pesan lain ditangani/diabaikan dengan batas waktu. */
    private fun waitOkay(timeoutMs: Int): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val msg = readMessage(5000) ?: return false
            when (msg.command) {
                A_OKAY -> return true
                A_CLSE -> {
                    log("Perangkat menutup stream di tengah pengiriman (CLSE).")
                    return false
                }
                A_WRTE -> {
                    // Perangkat mengirim teks status; balas OKAY dan terus menunggu.
                    val text = String(msg.data, Charsets.US_ASCII).trim()
                    if (text.isNotEmpty()) log("  perangkat: $text")
                    sendMessage(A_OKAY, localId, remoteId, ByteArray(0))
                }
                else -> Unit
            }
        }
        return false
    }

    /**
     * Mengirim paket zip lewat sideload. Mengembalikan teks status akhir
     * perangkat (mis. "OKAY" / pesan gagal), atau null bila gagal di jalan.
     */
    fun sideload(size: Long, openStream: () -> InputStream?, onProgress: (Long) -> Unit, onDeviceProgress: ((Int) -> Unit)? = null): String? {
        if (!openSideloadStream()) return null
        val stream = openStream() ?: run {
            log("File zip tidak bisa dibuka.")
            return null
        }
        // Stream sideload dibingkai per blok: [4 byte LE panjang][data]... [0]
        val pending = ArrayDeque<Byte>()
        fun enqueue(bytes: ByteArray) {
            for (b in bytes) pending.addLast(b)
        }
        fun flush(final: Boolean): Boolean {
            while (pending.size >= MAX_PAYLOAD || (final && pending.isNotEmpty())) {
                val n = minOf(MAX_PAYLOAD, pending.size)
                val chunk = ByteArray(n)
                for (i in 0 until n) chunk[i] = pending.removeFirst()
                if (!sendMessage(A_WRTE, localId, remoteId, chunk)) {
                    log("Gagal mengirim data sideload.")
                    return false
                }
                if (!waitOkay(30000)) {
                    log("Perangkat tidak mengonfirmasi data (OKAY tidak datang).")
                    return false
                }
            }
            return true
        }
        var sentFileBytes = 0L
        val block = ByteArray(32 * 1024)
        stream.use { input ->
            while (true) {
                val read = input.read(block)
                if (read < 0) break
                if (read == 0) continue
                val lenBytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(read).array()
                enqueue(lenBytes)
                enqueue(block.copyOf(read))
                if (!flush(false)) return null
                sentFileBytes += read
                onProgress(sentFileBytes)
            }
        }
        // v1.4.10 (audit #5): verifikasi byte terkirim vs ukuran file
        // yang dinyatakan pemanggil. File yang berubah/terpotong di
        // tengah baca (penyimpanan dicabut, ditimpa aplikasi lain)
        // TIDAK boleh dilaporkan "semua paket terkirim" — gagal
        // jujur di sini, blok penutup tidak dikirim.
        if (size > 0 && sentFileBytes != size) {
            log("SIDELOAD DIBATALKAN: byte terkirim $sentFileBytes tidak sama dengan ukuran file yang dinyatakan $size — file berubah/terpotong di tengah baca. Blok penutup TIDAK dikirim.")
            return null
        }
        enqueue(byteArrayOf(0, 0, 0, 0)) // blok penutup panjang 0
        if (!flush(true)) return null
        log("Semua paket terkirim ($sentFileBytes byte). Menunggu hasil dari perangkat (verifikasi signature + install)...")
        // Baca sampai CLSE: perangkat mengirim teks status lalu menutup stream.
        // v1.3.0 (audit PB-2): satu bacaan kosong (timeout 30 dtk)
        // BUKAN akhir stream — recovery yang memasang zip besar bisa
        // diam > 30 detik di tengah install, dan vonis fallback
        // "stream ditutup" dulu dikembalikan padahal perangkat masih
        // bekerja. Sekarang: diam ditoleransi sampai 3 bacaan kosong
        // berurutan (±90 detik) atau batas total 600 detik; hanya
        // CLSE yang menutup stream lebih awal.
        var verdict: String? = null
        var silentReads = 0
        var streamEnded = false
        val deadline = System.currentTimeMillis() + 600_000
        while (System.currentTimeMillis() < deadline && !streamEnded) {
            val msg = readMessage(30000)
            if (msg == null) {
                silentReads++
                if (silentReads >= 3) {
                    log("Perangkat diam 3x30 detik tanpa kabar — pembacaan hasil dihentikan.")
                    streamEnded = true
                } else {
                    log("Belum ada kabar dari perangkat — tetap menunggu hasil install...")
                }
            } else {
                silentReads = 0
                when (msg.command) {
                    A_WRTE -> {
                        val text = String(msg.data, Charsets.US_ASCII).trim()
                        if (text.isNotEmpty()) {
                            log("  perangkat: $text")
                            verdict = text
                            // v1.4.3: persen pemasangan dari
                            // perangkat (bila teks statusnya
                            // menyertakan persen) diteruskan ke
                            // UI — parser murni SideloadDeviceLogic;
                            // teks tanpa persen tidak menghasilkan
                            // angka apa pun.
                            if (onDeviceProgress != null) {
                                SideloadDeviceLogic.parseDevicePercent(text)?.let { onDeviceProgress(it) }
                            }
                        }
                        sendMessage(A_OKAY, localId, remoteId, ByteArray(0))
                    }
                    A_CLSE -> {
                        sendMessage(A_CLSE, localId, remoteId, ByteArray(0))
                        streamEnded = true
                    }
                    A_OKAY -> Unit
                    else -> Unit
                }
            }
        }
        return verdict ?: "Stream ditutup tanpa teks status terbaca — periksa layar target untuk hasil akhirnya."
    }

    private fun bulkEndpoint(iface: UsbInterface, direction: Int): UsbEndpoint? {
        for (i in 0 until iface.endpointCount) {
            val ep = iface.getEndpoint(i)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == direction) return ep
        }
        return null
    }
}
