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
            log("ADB interface (FF/42/01) not found on this device.")
            return false
        }
        inEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_IN)
        outEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_OUT)
        if (inEndpoint == null || outEndpoint == null) {
            log("ADB endpoints incomplete.")
            return false
        }
        if (!connection.claimInterface(iface, true)) {
            log("Failed to claim the ADB interface.")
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
            log("Corrupt ADB message (magic mismatch).")
            return null
        }
        if (length < 0 || length > 1024 * 1024) {
            log("Implausible ADB message (length $length).")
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
            log("Old ADB key corrupt, creating a new one.")
        }
        return try {
            val gen = KeyPairGenerator.getInstance("RSA")
            gen.initialize(2048)
            val kp = gen.generateKeyPair()
            privFile.writeBytes(kp.private.encoded)
            pubFile.writeBytes(kp.public.encoded)
            kp
        } catch (e: Exception) {
            log("Failed to create the RSA ADB key: ${e.message}")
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
            log("Failed to sign the ADB token: ${e.message}")
            null
        }
    }

    // ---------- alur sideload ----------

    /** Handshake CNXN, termasuk menjawab AUTH bila perangkat memintanya.
     *  [authHint] dipakai hanya bila autentikasi akhirnya tetap gagal. */
    fun connect(authHint: String? = null): Boolean {
        if (!sendMessage(A_CNXN, VERSION, MAX_PAYLOAD, "host::\u0000".toByteArray(Charsets.US_ASCII))) {
            log("Failed to send ADB CNXN.")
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
                log("Device did not answer ADB CNXN.")
                return false
            }
            when (msg.command) {
                A_CNXN -> {
                    val banner = String(msg.data, Charsets.US_ASCII).trim { it <= ' ' || it == '\u0000' }
                    log("ADB connected: $banner")
                    return true
                }
                A_AUTH -> {
                    if (msg.arg0 != 1) {
                        log("Unexpected AUTH response (arg0=${msg.arg0}).")
                        return false
                    }
                    if (keyPair == null) {
                        log(authHint ?: "The device requests ADB authentication (AUTH), but the app has no RSA key to answer it.")
                        return false
                    }
                    if (!signatureSent) {
                        signatureSent = true
                        val sig = signToken(keyPair.private, msg.data) ?: return false
                        if (!sendMessage(A_AUTH, 2, 0, sig)) {
                            log("Failed to send the ADB signature.")
                            return false
                        }
                        log("Sending ADB signature...")
                    } else if (!publicKeySent) {
                        publicKeySent = true
                        val pub = keyPair.public as? RSAPublicKey ?: run {
                            log("ADB public key is not RSA.")
                            return false
                        }
                        if (!sendMessage(A_AUTH, 3, 0, adbPublicKeyPayload(pub))) {
                            log("Failed to send the ADB key.")
                            return false
                        }
                        log("ADB key sent. Check the TARGET screen — an \"Allow USB debugging?\" pop-up will appear. Tap Allow, then wait.")
                    } else {
                        log("Waiting for approval on the target screen...")
                    }
                }
                A_CLSE -> {
                    log("Device closed the ADB connection (CLSE).")
                    return false
                }
                else -> {
                    log("Unexpected CNXN response: 0x%08X".format(msg.command))
                    return false
                }
            }
        }
        log("Timed out waiting for ADB approval on the target screen.")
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
            log("Failed to send OPEN $service.")
            return false
        }
        val msg = readMessage(8000) ?: run {
            log("Device did not answer OPEN $service.")
            return false
        }
        return when (msg.command) {
            A_OKAY -> {
                remoteId = msg.arg0
                log("Device accepted the $service command.")
                true
            }
            A_CLSE -> {
                log("Device closed the connection — it has probably started rebooting. Check the target screen.")
                true
            }
            A_AUTH -> {
                log("The device requests ADB authentication (AUTH). Check the target screen and allow this device, then press the button again.")
                false
            }
            else -> {
                log("Unexpected OPEN $service response: 0x%08X".format(msg.command))
                false
            }
        }
    }

    private fun openSideloadStream(): Boolean {
        if (!sendMessage(A_OPEN, localId, 0, "sideload\u0000".toByteArray(Charsets.US_ASCII))) {
            log("Failed to send OPEN sideload.")
            return false
        }
        val msg = readMessage(8000) ?: run {
            log("Device did not answer OPEN sideload.")
            return false
        }
        return when (msg.command) {
            A_OKAY -> {
                remoteId = msg.arg0
                log("Sideload stream open (device id $remoteId).")
                true
            }
            A_CLSE -> {
                log("Device rejected the sideload stream (CLSE). Make sure the target has entered the 'Apply update from ADB' menu.")
                false
            }
            else -> {
                log("Unexpected OPEN response: 0x%08X".format(msg.command))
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
                    log("Device closed the stream mid-send (CLSE).")
                    return false
                }
                A_WRTE -> {
                    // Perangkat mengirim teks status; balas OKAY dan terus menunggu.
                    val text = String(msg.data, Charsets.US_ASCII).trim()
                    if (text.isNotEmpty()) log("  device: $text")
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
            log("Zip file could not be opened.")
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
                    log("Failed to send sideload data.")
                    return false
                }
                if (!waitOkay(30000)) {
                    log("Device did not confirm the data (no OKAY arrived).")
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
            log("SIDELOAD CANCELLED: bytes sent $sentFileBytes do not match the declared file size $size — the file changed/was truncated mid-read. The closing block was NOT sent.")
            return null
        }
        enqueue(byteArrayOf(0, 0, 0, 0)) // blok penutup panjang 0
        if (!flush(true)) return null
        log("All packets sent ($sentFileBytes bytes). Waiting for the result from the device (signature verification + install)...")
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
                    log("Device silent for 3x30 seconds with no word — result reading stopped.")
                    streamEnded = true
                } else {
                    log("No word from the device yet — still waiting for the install result...")
                }
            } else {
                silentReads = 0
                when (msg.command) {
                    A_WRTE -> {
                        val text = String(msg.data, Charsets.US_ASCII).trim()
                        if (text.isNotEmpty()) {
                            log("  device: $text")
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
        return verdict ?: "Stream closed with no readable status text — check the target screen for the final result."
    }

    private fun bulkEndpoint(iface: UsbInterface, direction: Int): UsbEndpoint? {
        for (i in 0 until iface.endpointCount) {
            val ep = iface.getEndpoint(i)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == direction) return ep
        }
        return null
    }
}
