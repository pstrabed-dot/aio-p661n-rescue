package com.khajat.p661nrescue.usb

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface

/**
 * Klien protokol BROM MediaTek — jalur untuk HP yang mati total (matot),
 * mengikuti protokol publik yang didokumentasikan proyek open-source
 * mtkclient. Status: EKSPERIMENTAL — kode ini belum pernah dijalankan
 * melawan perangkat P661N sungguhan; setiap langkahnya dicatat ke log
 * apa adanya supaya hasil uji pertama bisa dinilai jujur.
 *
 * Urutan protokol BROM:
 *  1. Handshake: host mengirim 0xA0 0x0A 0x50 0x05 satu per satu,
 *     perangkat menggemakan setiap byte dalam bentuk INVERT
 *     (A0->5F, 0A->F5, 50->AF, 05->FA — mtkclient Port.py
 *     expected_echo; perbaikan v1.1.1, lihat BromReadOnlyLogic).
 *  2. Setiap perintah 1 byte digemakan IDENTIK (aturan berbeda dari
 *     handshake!), parameter dikirim big-endian, dan banyak perintah
 *     diakhiri status 2 byte (0x0000 = OK).
 *
 * Yang diimplementasikan:
 *  - handshake()
 *  - getHwCodeFull()       0xFD — identitas chip (read-only)
 *  - getTargetConfigFull() 0xD8 — bit SBC/SLA/DAA: penentu gerbang DA (read-only)
 *  - getSocId()            0xE7 — SOC ID perangkat (read-only, v0.26)
 *  - getMeId()             0xE1 — ME ID perangkat (read-only, v0.26)
 *  - sendDa() + jumpDa()   0xD7/0xD5 — unggah Download Agent (EKSPERIMENTAL)
 *
 * v0.27 (perbaikan audit total): sendDa mengekstrak region DA1 dari
 * kontainer AllInOne (DaInspectorLogic.extractDa1) alih-alih mengirim
 * file mentah, meneruskan sig_len region sebagai parameter ketiga
 * SEND_DA, dan memeriksa status akhir BROM — true hanya bila status
 * akhir 0x0000. Pembungkus yatim getHwCode()/getTargetConfig() dan
 * read32() (0 pemanggil) dihapus.
 *
 * Parser respons perintah read-only hidup di BromReadOnlyLogic
 * (logika murni, teruji offline) — kelas ini hanya menggerakkan
 * byte di kabel USB.
 */
class BromClient(
    private val connection: UsbDeviceConnection,
    private val log: (String) -> Unit,
    // v1.3.5: saluran log PROGRES (baris per-percobaan yang saling
    // menggantikan di panel, tidak membanjiri log permanen) —
    // lihat handshake(). Pemanggil lama tanpa argumen ini tetap
    // sah: progres dibuang.
    private val progressLog: (key: String, message: String) -> Unit = { _, _ -> },
) {
    /**
     * v1.3.5: true bila handshake() terakhir berhenti karena tanda
     * tangan gema-tidak-terbalik di percobaan pertama
     * (BromReadOnlyLogic.isUninvertedEcho) — pemanggil
     * (CatchLogic.shouldRetryCatchAfterFailure) memakai ini untuk
     * TIDAK mengulang tangkapan di jendela yang sama.
     */
    var lastHandshakeUninvertedEcho: Boolean = false
        private set
    private var inEndpoint: UsbEndpoint? = null
    private var outEndpoint: UsbEndpoint? = null
    private var claimed: UsbInterface? = null
    private var claimedIndex: Int = 0

    // v1.1.1: index interface tujuan permintaan kontrol CDC
    // (SET_LINE_CODING / SET_CONTROL_LINE_STATE sebelum handshake,
    // meniru urutan mtkclient Port.py). Dipilih saat open(): interface
    // komunikasi CDC (kelas 0x02) bila perangkat memaparkannya, kalau
    // tidak id interface yang diklaim.
    private var controlIndex: Int = 0

    companion object {
        // Byte handshake hidup di BromReadOnlyLogic.HANDSHAKE_BYTES
        // (rencana per varian: BromReadOnlyLogic.handshakePlan).
        private const val CMD_JUMP_DA: Byte = 0xD5.toByte()
        private const val CMD_SEND_DA: Byte = 0xD7.toByte()
        private const val CMD_GET_TARGET_CONFIG: Byte = 0xD8.toByte()
        private const val CMD_GET_ME_ID: Byte = 0xE1.toByte()
        private const val CMD_GET_SOC_ID: Byte = 0xE7.toByte()
        private const val CMD_GET_HW_CODE: Byte = 0xFD.toByte()
        private const val CMD_READ32: Byte = 0xD1.toByte()
        private const val CMD_BROM_REGISTER_ACCESS: Byte = 0xDA.toByte()

        /** Alamat muat DA yang dipakai mtkclient untuk keluarga MT6833 (SRAM). */
        const val DA_LOAD_ADDR = 0x00200000
    }

    fun open(device: UsbDevice): Boolean {
        var fallback: UsbInterface? = null
        var chosen: UsbInterface? = null
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            val hasIn = bulkEndpoint(iface, UsbConstants.USB_DIR_IN) != null
            val hasOut = bulkEndpoint(iface, UsbConstants.USB_DIR_OUT) != null
            if (!hasIn || !hasOut) continue
            // BROM muncul sebagai CDC-ACM: interface data-nya kelas 0x0A;
            // sebagian build preloader memaparkannya sebagai vendor (0xFF).
            if (iface.interfaceClass == 0x0A || iface.interfaceClass == 0xFF) {
                chosen = iface
                claimedIndex = i
                break
            }
            if (fallback == null) {
                fallback = iface
                claimedIndex = i
            }
        }
        val iface = chosen ?: fallback ?: run {
            log("BROM interface (bulk IN+OUT) not found.")
            return false
        }
        // v1.1.1: catat interface komunikasi CDC (kelas 0x02) sebagai
        // tujuan permintaan kontrol; fallback = interface terpilih.
        controlIndex = iface.id
        for (i in 0 until device.interfaceCount) {
            val cand = device.getInterface(i)
            if (cand.interfaceClass == CdcAcm.CLASS_COMM) {
                controlIndex = cand.id
                break
            }
        }
        inEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_IN)
        outEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_OUT)
        if (!connection.claimInterface(iface, true)) {
            log("Failed to claim the BROM interface.")
            return false
        }
        claimed = iface
        setDtrBestEffort(iface)
        return true
    }

    fun close() {
        claimed?.let { connection.releaseInterface(it) }
        claimed = null
    }

    private fun setDtrBestEffort(iface: UsbInterface) {
        // SET_CONTROL_LINE_STATE (CDC): DTR + RTS aktif, seperti mtkclient.
        try {
            connection.controlTransfer(0x21, 0x22, 0x03, iface.id, null, 0, 250)
        } catch (e: Exception) {
            log("Set DTR/RTS skipped: ${e.message}")
        }
    }

    /**
     * v1.1.1 — Persiapan CDC sebelum byte handshake, meniru urutan
     * mtkclient Port.py run_handshake: SET_LINE_CODING (921600 baud
     * 8N1, payload 7 byte dari mesin CdcAcm) lalu SET_CONTROL_LINE_STATE
     * (DTR + RTS), ditujukan ke interface komunikasi CDC (kelas 0x02)
     * bila ada, kalau tidak ke interface yang diklaim. BEST-EFFORT:
     * kegagalan transfer kontrol dicatat ke log tapi TIDAK membatalkan
     * handshake — perbaikan gema terbalik adalah perubahan kritisnya;
     * line coding hanya paritas dengan referensi.
     */
    /**
     * v1.2.4 — [setupLineCoding] dengan watchdog
     * ([CatchLogic.SETUP_WATCHDOG_MS]). Bukti perangkat
     * 28 Nov 14:39:50: controlTransfer SET_LINE_CODING memblokir
     * ±3 detik (timeout parameter 250 ms tidak dihormati untuk
     * transfer kontrol ke perangkat yang sedang lepas) dan
     * tangkapannya mati sebelum byte handshake pertama sempat
     * ditulis. Persiapan CDC adalah best-effort menurut
     * definisinya — ia tidak boleh lagi menahan byte handshake:
     * persiapan jalan di thread pekerja daemon; handshake
     * menunggu paling lama watchdog, lalu lanjut. Transfer yang
     * masih berjalan menempati endpoint KONTROL, terpisah dari
     * endpoint bulk tempat byte handshake lewat, dan hasil
     * akhirnya tetap tercatat ke log oleh setupLineCoding
     * sendiri. Urutan proven tetap utuh di tangkapan normal:
     * persiapan selesai (cepat, seperti 7 tangkapan sukses)
     * SEBELUM byte pertama — watchdog hanya memangkas kasus
     * blokir patologis.
     */
    private fun setupLineCodingBounded() {
        val worker = Thread { setupLineCoding() }
        worker.isDaemon = true
        worker.name = "cdc-setup"
        worker.start()
        try {
            worker.join(CatchLogic.SETUP_WATCHDOG_MS)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            return
        }
        if (worker.isAlive) {
            log("CDC preparation not finished within ${CatchLogic.SETUP_WATCHDOG_MS} ms — continuing handshake without it (best-effort; its control transfers keep running in the background). Holding the handshake for it once killed the 14:39:50 catch.")
        }
    }

    private fun setupLineCoding() {
        try {
            val coding = CdcAcm.buildLineCoding(921600)
            val n = connection.controlTransfer(
                CdcAcm.REQUEST_TYPE_CLASS_INTERFACE, CdcAcm.REQUEST_SET_LINE_CODING,
                0, controlIndex, coding, coding.size, 250,
            )
            if (n < 0) log("SET_LINE_CODING 921600 8N1 rejected by the device (code $n) — continuing handshake.")
        } catch (e: Exception) {
            log("SET_LINE_CODING skipped: ${e.message} — continuing handshake.")
        }
        try {
            val n = connection.controlTransfer(
                CdcAcm.REQUEST_TYPE_CLASS_INTERFACE, CdcAcm.REQUEST_SET_CONTROL_LINE_STATE,
                CdcAcm.CONTROL_DTR or CdcAcm.CONTROL_RTS, controlIndex, null, 0, 250,
            )
            if (n < 0) log("SET_CONTROL_LINE_STATE rejected by the device (code $n) — continuing handshake.")
        } catch (e: Exception) {
            log("SET_CONTROL_LINE_STATE skipped: ${e.message} — continuing handshake.")
        }
    }

    // ---------- lapisan byte ----------

    /**
     * v1.2.2 (bedah JUMP_DA, J3): antrian penerima persisten.
     * Satu-satunya penarik bulkTransfer memasukkan SEMUA byte ke
     * FIFO ini; read(n) melayani tepat n byte dari FIFO. Pola lama
     * (scratch 4096 + buang kelebihan per transfer) bisa membuang
     * status ekor JUMP_DA / byte sinkron DA tanpa jejak.
     */
    private val rx = RxFifo()

    private fun write(bytes: ByteArray, timeoutMs: Int = 1000): Boolean {
        val out = outEndpoint ?: return false
        var sent = 0
        while (sent < bytes.size) {
            val n = connection.bulkTransfer(out, bytes, sent, bytes.size - sent, timeoutMs)
            if (n < 0) return false
            sent += n
        }
        return true
    }

    /**
     * Membaca tepat [count] byte dari FIFO penerima (menarik
     * transfer baru hanya bila antrian kurang). Null bila habis
     * waktu — byte parsial yang sudah antre TIDAK hilang, tetap
     * menunggu bacaan berikutnya (perilaku J3; versi lama
     * membuangnya).
     */
    private fun read(count: Int, timeoutMs: Int = 2000): ByteArray? {
        val inn = inEndpoint ?: return null
        val deadline = System.currentTimeMillis() + timeoutMs
        val scratch = ByteArray(4096)
        while (rx.size < count) {
            val remaining = deadline - System.currentTimeMillis()
            if (remaining <= 0) break
            val n = try {
                connection.bulkTransfer(inn, scratch, scratch.size, minOf(500L, remaining).toInt().coerceAtLeast(1))
            } catch (e: Exception) {
                -1
            }
            if (n > 0) rx.offer(scratch, 0, n)
        }
        return rx.take(count)
    }

    /**
     * v1.2.3 — Kuras byte basi dari FIFO penerima (obat regresi
     * handshake v1.2.2). Meniru langkah eksplisit acuan Port.py
     * run_handshake sesudah percobaan gagal: "Discard any stale
     * data" (ep_in(maxinsize, timeout=50)). Menarik transfer yang
     * sudah menunggu (timeout pendek per tarikan, jendela total
     * terbatas) ke FIFO lalu MEMBUANG seluruh isi antrian —
     * termasuk banner "READY" tak diminta dari preloader yang di
     * v1.2.2 menggerogoti lima percobaan handshake huruf demi
     * huruf (log perangkat 28 Nov 14:01: gema terbaca 0x52 0x45
     * 0x41 0x44 0x59). HANYA dipakai fase handshake; fase DA
     * (SEND_DA/JUMP/sinkron) tidak pernah memanggil ini —
     * semantik antre FIFO J3 di sana tidak berubah. Byte yang
     * dibuang dicatat hex-nya sebagai bukti di log. Mengembalikan
     * jumlah byte yang dibuang.
     */
    private fun flushRxStale(): Int {
        val inn = inEndpoint ?: return 0
        val deadline = System.currentTimeMillis() + 250
        val scratch = ByteArray(4096)
        while (System.currentTimeMillis() < deadline) {
            val n = try {
                connection.bulkTransfer(inn, scratch, scratch.size, 50)
            } catch (e: Exception) {
                -1
            }
            if (n > 0) rx.offer(scratch, 0, n) else break
        }
        val stale = rx.drain()
        if (stale.isNotEmpty()) {
            log("Handshake: discarding ${stale.size} stale bytes from the receiver: ${stale.joinToString(" ") { "%02X".format(it) }}.")
        }
        return stale.size
    }

    private fun sendCmd(cmd: Byte): Boolean {
        if (!write(byteArrayOf(cmd))) {
            log("Failed to send command 0x%02X.".format(cmd))
            return false
        }
        val echo = read(1) ?: run {
            log("Command 0x%02X not echoed by BROM.".format(cmd))
            return false
        }
        if (echo[0] != cmd) {
            log("Wrong command echo: sent 0x%02X, received 0x%02X.".format(cmd, echo[0]))
            return false
        }
        return true
    }

    /** Status BROM: 2 byte little-endian, 0x0000 = OK. -1 bila tidak terbaca. */
    private fun readStatus(): Int {
        val s = read(2) ?: return -1
        return (s[0].toInt() and 0xFF) or ((s[1].toInt() and 0xFF) shl 8)
    }

    /**
     * Status u16 BIG-endian — HANYA untuk status ekor JUMP_DA
     * (v1.2.2, bedah JUMP_DA J2): acuan mtkclient jump_da membaca
     * status itu dengan rword BE. readStatus() LE perintah lain
     * SENGAJA tidak diubah (bedah §3 butir 3). -1 bila tidak
     * terbaca.
     *
     * v1.2.4: batas waktu bisa ditentukan pemanggil — status ekor
     * JUMP_DA dibaca dengan batas sabar
     * [BromReadOnlyLogic.JUMP_TRAILING_STATUS_TIMEOUT_MS] karena
     * di perangkat (28 Nov 14:41, larian 1) ia tiba >2 detik
     * sesudah gema alamat dan batas lama 2000 ms memalsukan
     * lompatan yang sah menjadi gagal. Bacaan tetap dari FIFO
     * persisten: byte terlambat tidak hilang.
     */
    private fun readWordBE(timeoutMs: Int = 2000): Int {
        val s = read(2, timeoutMs) ?: return -1
        return BromReadOnlyLogic.parseStatusBE(s) ?: -1
    }

    // ---------- handoff sesi DA (v1.2.2, bedah JUMP_DA J4/J5) ----------

    /**
     * Konsumsi byte sinkron DA di koneksi ini — dipanggil SEGERA
     * sesudah jumpDa() berhasil, tanpa menunggu ketukan user
     * (DA1 hanya hidup ±20 detik sesudah lompatan). Kedua keluarga
     * DA acuan (legacy & xflash mtkclient) mengirim tepat 1 byte
     * sinkron 0xC0 di port yang sama. Mengembalikan nilai byte
     * yang tiba (apa pun itu — vonisnya urusan pemanggil lewat
     * DaSessionLogic.isDaSyncByte), atau null bila tidak ada byte
     * dalam batas waktu. Byte yang tiba SELALU dicatat nilainya.
     */
    fun consumeDaSyncByte(timeoutMs: Int = 4000): Int? {
        val b = read(1, timeoutMs) ?: run {
            log("DA sync: no sync byte read within ${timeoutMs} ms after JUMP_DA.")
            return null
        }
        val value = b[0].toInt() and 0xFF
        log("DA sync: byte 0x%02X read on the same connection after JUMP_DA.".format(value))
        return value
    }

    /**
     * Intip byte yang tiba di FIFO selama [windowMs] (diagnostik
     * J5: byte mentah sesudah byte sinkron memutuskan keluarga DA
     * legacy vs xflash di log uji berikutnya). Mengembalikan
     * SALINAN isi antrian — byte TIDAK dikonsumsi, jadi sesi DA
     * yang menempel sesudahnya tetap menerima byte yang sama dari
     * kepala antrian (lewat drainRx saat attach).
     */
    fun peekRx(windowMs: Int = 1500): ByteArray {
        val inn = inEndpoint ?: return rx.snapshot()
        val deadline = System.currentTimeMillis() + windowMs
        val scratch = ByteArray(4096)
        while (System.currentTimeMillis() < deadline) {
            val n = try {
                connection.bulkTransfer(inn, scratch, scratch.size, 150)
            } catch (e: Exception) {
                -1
            }
            if (n > 0) rx.offer(scratch, 0, n)
        }
        return rx.snapshot()
    }

    /** Kosongkan FIFO penerima dan kembalikan isinya (dipakai saat handoff transport sesi DA). */
    fun drainRx(): ByteArray = rx.drain()

    /** Koneksi USB sesi ini — untuk handoff transport sesi DA (J5); kepemilikannya tetap di BromClient. */
    fun daConnection(): UsbDeviceConnection = connection

    /**
     * v1.2.5: interface yang sedang diklaim koneksi BROM ini —
     * diserahkan ke DaSessionClient.attach supaya pembersihan
     * endpoint sesi DA bisa menyertakan SET_INTERFACE alt=0
     * (meniru FastbootClient.resetEndpointsAfterForceFastboot).
     */
    fun daInterface(): UsbInterface? = claimed

    /** Endpoint IN sesi ini — untuk handoff transport sesi DA (J5). */
    fun daInEndpoint(): UsbEndpoint? = inEndpoint

    /** Endpoint OUT sesi ini — untuk handoff transport sesi DA (J5). */
    fun daOutEndpoint(): UsbEndpoint? = outEndpoint

    private fun be32(value: Int): ByteArray = byteArrayOf(
        (value ushr 24).toByte(), (value ushr 16).toByte(),
        (value ushr 8).toByte(), value.toByte(),
    )

    // ---------- perintah publik ----------

    /**
     * Handshake sesi. [variant] dipilih dari PID perangkat oleh
     * BromReadOnlyLogic.handshakeVariantForPid dan rencana byte-nya
     * dari BromReadOnlyLogic.handshakePlan (data murni, teruji
     * offline) — fungsi ini hanya menggerakkan rencana itu:
     *  - Persiapan: SET_LINE_CODING 921600 8N1 + SET_CONTROL_LINE_STATE
     *    (best-effort, urutan Port.py).
     *  - Langkah tanpa gema (byte 0xA0 terpisah varian PRELOADER)
     *    dikirim SEKALI, di luar loop retry.
     *  - v1.2.3: byte basi di penerima (banner "READY" preloader)
     *    dikuras via flushRxStale() sebelum percobaan pertama dan
     *    di sela percobaan — langkah "Discard any stale data"
     *    Port.py yang di v1.2.2 hilang ketika read() berpindah ke
     *    RxFifo (regresi: banner menggerogoti retry huruf demi
     *    huruf sampai 5/5 gagal).
     *  - Urutan bergema dicoba sampai
     *    [BromReadOnlyLogic.HANDSHAKE_MAX_ATTEMPTS] kali; tiap byte
     *    yang dikirim wajib digemakan dalam bentuk INVERT
     *    (step.expectedEcho — A0->5F, 0A->F5, 50->AF, 05->FA, aturan
     *    Port.py; perbaikan v1.1.1 — v1.1.0 keliru menuntut gema
     *    identik sehingga handshake mustahil berhasil di perangkat).
     *    Tiap percobaan gagal dicatat alasannya (byte ke berapa, apa
     *    yang diterima vs diharapkan).
     *  - v1.3.5: alasan per percobaan kini lewat progressLog (satu
     *    baris yang diperbarui, bukan banjir baris merah); vonis
     *    akhir membawa alasan percobaan terakhir. Gema TIDAK
     *    terbalik di byte pertama percobaan pertama menghentikan
     *    handshake seketika (lastHandshakeUninvertedEcho) — pola
     *    log 29 Nov 07:43 yang persisten di seluruh jendela.
     */
    fun handshake(variant: BromReadOnlyLogic.HandshakeVariant = BromReadOnlyLogic.HandshakeVariant.BROM): Boolean {
        lastHandshakeUninvertedEcho = false
        val plan = BromReadOnlyLogic.handshakePlan(variant)
        setupLineCodingBounded()
        val preSteps = plan.takeWhile { !it.expectEcho }
        val echoedSteps = plan.drop(preSteps.size)
        if (variant == BromReadOnlyLogic.HandshakeVariant.PRELOADER) {
            log("PRELOADER-variant handshake (non-BROM PID): byte 0xA0 sent separately first, following mtkclient Port.py.")
        }
        for (step in preSteps) {
            if (!write(byteArrayOf(step.byte))) {
                log("Handshake: failed to write preparation byte 0x%02X.".format(step.byte))
                return false
            }
        }
        // v1.2.3: kuras byte basi (banner "READY" preloader) SEBELUM
        // percobaan pertama — belum ada langkah bergema yang dikirim,
        // jadi tidak ada gema sah yang bisa ikut terbuang.
        flushRxStale()
        val maxAttempts = BromReadOnlyLogic.HANDSHAKE_MAX_ATTEMPTS
        // v1.3.5: alasan kegagalan percobaan terakhir — vonis akhir
        // handshake membawanya, supaya detail teknis tetap tercatat
        // di log permanen walau baris per-percobaan kini progres.
        var lastFailReason = ""
        for (attempt in 1..maxAttempts) {
            var attemptOk = true
            for ((stepIdx, step) in echoedSteps.withIndex()) {
                if (!write(byteArrayOf(step.byte))) {
                    lastFailReason = "write of byte 0x%02X rejected by USB transport".format(step.byte)
                    progressLog("handshake",  "Handshake: attempt $attempt/$maxAttempts — write of byte 0x%02X has not got through yet, retrying…".format(step.byte))
                    attemptOk = false
                    break
                }
                val echo = read(1)
                if (echo == null) {
                    lastFailReason = "device did not answer byte 0x%02X (expected echo 0x%02X)".format(step.byte, step.expectedEcho)
                    progressLog("handshake",  "Handshake: attempt $attempt/$maxAttempts — device has not answered byte 0x%02X yet, retrying…".format(step.byte))
                    attemptOk = false
                    break
                }
                if (echo[0] != step.expectedEcho) {
                    // v1.3.5 (log 29 Nov 07:43): gema TIDAK terbalik
                    // di byte pertama percobaan pertama = tanda
                    // tangan persisten satu jendela penuh — berhenti
                    // SEKARANG, jangan habiskan sisa percobaan.
                    if (attempt == 1 && stepIdx == 0 && BromReadOnlyLogic.isUninvertedEcho(step.byte, echo[0])) {
                        lastHandshakeUninvertedEcho = true
                        log("Handshake: echo NOT inverted on the first attempt (sent 0x%02X, received 0x%02X, expected 0x%02X) — the failure signature of the 29 Nov 07:43 log; stopping early, the rest of this window's attempts are not used up.".format(step.byte, echo[0], step.expectedEcho))
                        return false
                    }
                    lastFailReason = "wrong echo for 0x%02X — received 0x%02X, expected 0x%02X (MediaTek inverted echo)".format(step.byte, echo[0], step.expectedEcho)
                    progressLog("handshake",  "Handshake: attempt $attempt/$maxAttempts — echo for 0x%02X does not match yet (received 0x%02X, expected 0x%02X), retrying…".format(step.byte, echo[0], step.expectedEcho))
                    attemptOk = false
                    break
                }
            }
            if (attemptOk) {
                log(
                    if (variant == BromReadOnlyLogic.HandshakeVariant.PRELOADER) {
                        "PRELOADER handshake succeeded (attempt $attempt/$maxAttempts) — preloader session held, device ready to receive read-only commands."
                    } else {
                        "BROM handshake succeeded (attempt $attempt/$maxAttempts) — device ready to receive BROM commands."
                    }
                )
                return true
            }
            if (attempt < maxAttempts) {
                // v1.2.3: flush byte basi di sela percobaan — persis
                // langkah "Discard any stale data" Port.py
                // run_handshake; tanpa ini sisa banner/gema basi
                // menggerogoti percobaan berikutnya lewat FIFO.
                flushRxStale()
                try {
                    Thread.sleep(BromReadOnlyLogic.HANDSHAKE_RETRY_PAUSE_MS)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return false
                }
            }
        }
        log("Handshake failed after $maxAttempts attempts — last reason: $lastFailReason.")
        return false
    }

    /**
     * GET_HW_CODE lengkap dengan status & byte mentah (v0.26):
     * respons 4 byte (u16 BE hw code + u16 BE status) diurai
     * BromReadOnlyLogic — parser yang sama yang diuji offline.
     */
    fun getHwCodeFull(): BromReadOnlyLogic.HwCodeResult? {
        if (!sendCmd(CMD_GET_HW_CODE)) return null
        val data = read(4) ?: run {
            log("GET_HW_CODE: response could not be read.")
            return null
        }
        val result = BromReadOnlyLogic.parseHwCodeResponse(data) ?: return null
        log("GET_HW_CODE raw: ${result.rawHex} (hw=0x%04X, status=0x%04X${BromReadOnlyLogic.statusName(result.status)?.let { " — $it" } ?: ""})".format(result.hwCode, result.status))
        return result
    }

    /**
     * GET_TARGET_CONFIG lengkap (v0.26): respons 6 byte (u32 BE
     * config + u16 BE status) diurai BromReadOnlyLogic.
     */
    fun getTargetConfigFull(): BromReadOnlyLogic.TargetConfigResult? {
        if (!sendCmd(CMD_GET_TARGET_CONFIG)) return null
        val data = read(6) ?: run {
            log("GET_TARGET_CONFIG: response could not be read.")
            return null
        }
        val result = BromReadOnlyLogic.parseTargetConfigResponse(data) ?: return null
        log("GET_TARGET_CONFIG raw: ${result.rawHex} (config=0x%08X, status=0x%04X)".format(result.config.raw, result.status))
        return result
    }

    /**
     * v1.4.2 (item 5): probe READ32 (0xD1) whitelist — SATU alamat
     * bersumber persis untuk MT6833 (hwcode 0x989): watchdog
     * 0x10007000 (mtkclient brom_config.py:1667). Protokol persis
     * mtk_preloader.py read(): perintah digemakan, alamat + jumlah
     * dword digemakan (u32 BE), status u16 BE harus <= 0xFF, data
     * dword BE, status ekor u16 BE harus <= 0xFF. Penolakan di
     * luar whitelist adalah TEMUAN yang dicatat, bukan kegagalan
     * tes. Alamat lain TIDAK dicoba — tidak ditebak.
     */
    fun read32WatchdogProbe(): Int? {
        val addr = ProbeV142Logic.WATCHDOG_ADDR_MT6833.toInt()
        if (!sendCmd(CMD_READ32)) {
            log("READ32 probe: command 0xD1 not echoed — probe stops (a finding, not a test failure).")
            return null
        }
        if (!writeEcho32(addr)) { log("READ32 probe: watchdog address echo mismatch."); return null }
        if (!writeEcho32(1)) { log("READ32 probe: dword count echo mismatch."); return null }
        val status = readWordBE()
        if (!ProbeV142Logic.read32StatusOk(status)) {
            log("READ32 probe: status 0x%04X for watchdog 0x%08X — outside the whitelist / rejected by BROM (finding).".format(status, addr))
            return null
        }
        val raw = read(4) ?: run { log("READ32 probe: watchdog data could not be read."); return null }
        val value = ((raw[0].toInt() and 0xFF) shl 24) or ((raw[1].toInt() and 0xFF) shl 16) or
            ((raw[2].toInt() and 0xFF) shl 8) or (raw[3].toInt() and 0xFF)
        val status2 = readWordBE()
        if (!ProbeV142Logic.read32StatusOk(status2)) {
            log("READ32 probe: tail status 0x%04X — watchdog read not trusted.".format(status2))
            return null
        }
        log("READ32 probe: watchdog @0x%08X = 0x%08X.".format(addr, value))
        return value
    }

    /** SOC ID perangkat (0xE7, read-only). Null bila perintah gagal di kabel. */
    fun getSocId(): BromReadOnlyLogic.IdResult? = getId(CMD_GET_SOC_ID, "GET_SOC_ID")

    /** ME ID perangkat (0xE1, read-only; di sebagian perangkat tidak tersedia). */
    fun getMeId(): BromReadOnlyLogic.IdResult? = getId(CMD_GET_ME_ID, "GET_ME_ID")

    /**
     * Perintah identitas berawalan panjang ala mtkclient
     * get_socid/get_meid: perintah digemakan, lalu u32 BE panjang,
     * data sepanjang itu, lalu status u16 LE. Panjang di luar akal
     * (>64) tidak diikuti — sesi dihentikan di langkah ini.
     */
    private fun getId(cmd: Byte, label: String): BromReadOnlyLogic.IdResult? {
        if (!sendCmd(cmd)) return null
        val lenBytes = read(4) ?: run {
            log("$label: response length could not be read.")
            return null
        }
        val len = ((lenBytes[0].toInt() and 0xFF) shl 24) or ((lenBytes[1].toInt() and 0xFF) shl 16) or
            ((lenBytes[2].toInt() and 0xFF) shl 8) or (lenBytes[3].toInt() and 0xFF)
        if (len < 0 || len > 64) {
            log("$label: implausible response length ($len) — step stopped.")
            return BromReadOnlyLogic.parseIdResponse(lenBytes, 64)
        }
        val payload = read(len) ?: run {
            log("$label: data could not be read.")
            return null
        }
        val statusBytes = read(2) ?: run {
            log("$label: status could not be read.")
            return null
        }
        val result = BromReadOnlyLogic.parseIdResponse(lenBytes + payload + statusBytes, 64) ?: return null
        log("$label raw: ${result.rawHex} (status=0x%04X)".format(result.status))
        return result
    }

    /**
     * Unggah Download Agent ke SRAM (lompatnya terpisah: [jumpDa]).
     * EKSPERIMENTAL: diterima atau tidaknya DA ditentukan gerbang tanda tangan
     * MediaTek di perangkat (lihat hasil GET_TARGET_CONFIG).
     *
     * v0.27 — tiga perbaikan dari audit total (lubang #1):
     *  1. Bila [daBytes] adalah kontainer AllInOne, yang dikirim adalah
     *     region DA1-nya saja (diekstrak DaInspectorLogic.extractDa1),
     *     BUKAN file mentah — BROM mengharapkan image DA1 di alamat
     *     muatnya, bukan seluruh kontainer multi-SoC.
     *  2. Parameter ketiga SEND_DA adalah sig_len region itu (mengikuti
     *     mtkclient send_da: data region dikirim utuh termasuk byte
     *     tanda tangan di ekornya; panjang tanda tangan dinyatakan
     *     terpisah) — bukan lagi dipatok 0.
     *  3. Status akhir BROM (2 byte ekor sesudah checksum) DIPERIKSA:
     *     fungsi ini mengembalikan true HANYA bila status akhir
     *     terbaca dan bernilai 0x0000. Jawaban akhir yang tidak
     *     terbaca = TIDAK dianggap berhasil.
     */
    fun sendDa(daBytes: ByteArray, loadAddress: Int = DA_LOAD_ADDR): Boolean {
        val extraction = DaInspectorLogic.extractDa1(daBytes, loadAddress.toLong())
        val payload: ByteArray
        val sigLen: Int
        val sendAddr: Int
        if (extraction != null) {
            payload = extraction.bytes
            sigLen = extraction.region.sigLen.toInt()
            sendAddr = extraction.region.addr.toInt()
            // v1.2.1 (bedah SEND_DA, F2): SATU literal format utuh —
            // versi lama menempel dua literal dengan "+" sehingga
            // .format hanya mengikat literal kedua: %04X pertama tidak
            // pernah disubstitusi dan semua nilai bergeser satu.
            log(
                "SEND_DA: AllInOne container detected — DA1 region of HW entry 0x%04X extracted: %d bytes @0x%08X (sig %d bytes) from a %d-byte file."
                    .format(extraction.entryHwCode, payload.size, sendAddr, sigLen, daBytes.size)
            )
        } else {
            payload = daBytes
            sigLen = 0
            sendAddr = loadAddress
            log("SEND_DA: file is not a recognized AllInOne container — sent as-is as a raw DA image (${payload.size} bytes, sig 0).")
        }
        return sendDaImage(payload, sigLen, sendAddr)
    }

    /**
     * JUMP_DA (0xD5) — urutan baca meniru mtkclient jump_da
     * (mtk_preloader.py:708) PERSIS (v1.2.2, bedah JUMP_DA J1/J2):
     * perintah digemakan, alamat ditulis BE, perangkat membalas
     * gema alamat 4 byte BIG-endian (rdword BE harus == alamat),
     * lalu status ekor u16 BIG-endian (rword BE) yang harus 0.
     *
     * Status ekor SELALU dikonsumsi — juga bila gema alamat tidak
     * cocok — supaya aliran byte tidak desinkron dan vonisnya utuh.
     *
     * v1.3.6 (B1): nilai kembali kini [BromReadOnlyLogic.JumpOutcome]
     * bertingkat, bukan Boolean. Gema cocok + status ekor 0 =
     * PROVEN. Gema cocok + status ekor tak terbaca/bukan 0 =
     * STATUS_UNPROVEN — pemanggil melanjutkan ke tunggu byte
     * sinkron 0xC0 (bukti DA1 sendiri, lebih kuat dari laporan
     * preloader); hanya 0xC0 yang tak kunjung datang yang
     * menggagalkan percobaan. Gema tak cocok = ECHO_MISMATCH.
     *
     * Riwayat bug: v1.0.1–v1.2.1 mem-parse gema sebagai dword LE
     * (gema benar 00 20 00 00 terbaca 0x00002000) dan berhenti
     * sebelum status ekor — lompatan yang sebenarnya berhasil di
     * perangkat 28 Nov dinyatakan gagal oleh aplikasi.
     */
    fun jumpDa(loadAddress: Int = DA_LOAD_ADDR): BromReadOnlyLogic.JumpOutcome {
        if (!sendCmd(CMD_JUMP_DA)) return BromReadOnlyLogic.JumpOutcome.ECHO_MISMATCH
        if (!write(be32(loadAddress))) return BromReadOnlyLogic.JumpOutcome.ECHO_MISMATCH
        val raw = read(4)
        if (raw == null) {
            log("JUMP_DA to 0x%08X: 4-byte reply not read in full — the jump is NOT counted as successful.".format(loadAddress))
            return BromReadOnlyLogic.JumpOutcome.ECHO_MISMATCH
        }
        // J6: byte mentah balasan dicatat sebelum parse apa pun.
        log(
            "JUMP_DA to 0x%08X: raw reply bytes: %s".format(
                loadAddress, raw.joinToString(" ") { "%02X".format(it) },
            )
        )
        val reply = BromReadOnlyLogic.parseJumpDaReply(raw, loadAddress)
        if (reply != null) {
            log(
                "JUMP_DA to 0x%08X: address echo (BE) = 0x%08X — %s.".format(
                    loadAddress, reply.dword,
                    if (reply.matchesAddress) "matches the target address" else "does NOT match the target address",
                )
            )
        }
        // J2: status ekor u16 BE selalu dibaca (acuan rword BE),
        // tanpa digerbang hasil parse gema.
        // v1.2.4: batas sabar — status ekor pernah tiba >2 dtk di
        // perangkat; memalsukannya jadi gagal meracuni seluruh
        // rantai pasca-lompatan.
        val jumpStatus = readWordBE(BromReadOnlyLogic.JUMP_TRAILING_STATUS_TIMEOUT_MS)
        val jumpStatusLabel = BromReadOnlyLogic.statusName(jumpStatus)?.let { " — $it" } ?: ""
        log("JUMP_DA to 0x%08X: tail status (BE) = 0x%04X%s.".format(loadAddress, jumpStatus, jumpStatusLabel))
        // v1.3.6 (B1): vonis bertingkat lewat keputusan murni.
        // readWordBE mengembalikan -1 bila tak terbaca (tampil
        // 0xFFFFFFFF di log) — diterjemahkan ke null di sini;
        // status terbaca apa pun selain 0 juga STATUS_UNPROVEN.
        val outcome = BromReadOnlyLogic.jumpOutcome(
            echoMatches = reply?.matchesAddress == true,
            trailingStatus = if (jumpStatus < 0) null else jumpStatus,
        )
        when (outcome) {
            BromReadOnlyLogic.JumpOutcome.PROVEN ->
                log("JUMP_DA to 0x%08X: echo matches & tail status 0 — jump proven.".format(loadAddress))
            BromReadOnlyLogic.JumpOutcome.STATUS_UNPROVEN ->
                log("JUMP_DA to 0x%08X: echo matches, tail status inconclusive — continuing to wait for sync byte 0xC0 as the decider (v1.3.6 B1).".format(loadAddress))
            BromReadOnlyLogic.JumpOutcome.ECHO_MISMATCH ->
                log("JUMP_DA to 0x%08X: address echo mismatch — the jump is NOT counted as successful.".format(loadAddress))
        }
        return outcome
    }

    /**
     * Kirim image DA mentah yang SUDAH diekstrak/diolah pemanggil
     * (v1.0: DA1 ter-ikat-hash dari DaPatchLogic untuk pasangan
     * Tahap 3b) dengan sig_len eksplisit. Inti kabelnya sama persis
     * dengan [sendDa] — [sendDa] sendiri sekarang lewat sini, jadi
     * perilaku v0.27 tidak berubah.
     */
    fun sendDaImage(payload: ByteArray, sigLen: Int, sendAddr: Int): Boolean {
        if (!sendCmd(CMD_SEND_DA)) return false
        // v1.2.1 (bedah SEND_DA, F1): protokol MTK menggemakan SETIAP
        // parameter — ketiga parameter WAJIB ditulis dengan
        // writeEcho32 supaya gemanya dikonsumsi. Versi lama menulis
        // polos lalu readStatus() membaca 2 byte pertama gema alamat
        // muat (be32(0x00200000) = 00 20 00 00) sebagai "status"
        // 0x2000 palsu dan membatalkan sendiri sebelum data terkirim.
        if (!writeEcho32(sendAddr)) { log("SEND_DA: load address echo mismatch — cancelled."); return false }
        if (!writeEcho32(payload.size)) { log("SEND_DA: length echo mismatch — cancelled."); return false }
        if (!writeEcho32(sigLen)) { log("SEND_DA: sig_len echo mismatch — cancelled."); return false }
        val statusAfterParams = readStatus()
        val paramStatusLabel = BromReadOnlyLogic.statusName(statusAfterParams)?.let { " — $it" } ?: ""
        log("SEND_DA: parameters sent, status=0x%04X%s".format(statusAfterParams, paramStatusLabel))
        if (statusAfterParams != 0) {
            log("SEND_DA rejected by BROM at the parameter stage — the DA gate is probably closed.")
            return false
        }
        var sent = 0
        val chunkSize = 1024
        while (sent < payload.size) {
            val n = minOf(chunkSize, payload.size - sent)
            if (!write(payload.copyOfRange(sent, sent + n), 2000)) {
                log("SEND_DA: data transfer failed at byte $sent.")
                return false
            }
            sent += n
        }
        val tail = read(4, 3000)
        if (tail == null) {
            log("SEND_DA: no final answer read after the data was sent — the send is NOT counted as successful.")
            return false
        }
        val checksum = (tail[0].toInt() and 0xFF) or ((tail[1].toInt() and 0xFF) shl 8)
        val finalStatus = (tail[2].toInt() and 0xFF) or ((tail[3].toInt() and 0xFF) shl 8)
        val statusLabel = BromReadOnlyLogic.statusName(finalStatus)?.let { " — $it" } ?: ""
        log("SEND_DA: BROM final answer: checksum=0x%04X, status=0x%04X%s".format(checksum, finalStatus, statusLabel))
        if (finalStatus != 0) {
            log("SEND_DA REJECTED by BROM at the final stage (status 0x%04X%s) — DA not accepted, not running.".format(finalStatus, statusLabel))
            return false
        }
        log("SEND_DA: BROM final status OK — DA accepted in SRAM.")
        return true
    }

    // ==================================================================
    // Linecode / Kamakiri2 (v1.0) — dari SPEC-LINECODE-IMPLEMENTASI.
    // Primitif register access 0xDA + urutan line-coding CDC.
    // Tahap 1 di jalur ini TIDAK memanggil daWrite sama sekali.
    // ==================================================================

    /** Hasil primitif 0xDA: status u16 LE (0 = OK) + data untuk mode baca. */
    data class RegAccessResult(val status: Int, val data: ByteArray?)

    private var linecodeCache: ByteArray? = null

    /** Transfer kontrol mentah ke koneksi BROM (dipakai urutan Linecode). */
    fun ctrl(requestType: Int, request: Int, value: Int, index: Int, buffer: ByteArray?, length: Int, timeoutMs: Int = 1000): Int {
        return try {
            connection.controlTransfer(requestType, request, value, index, buffer, length, timeoutMs)
        } catch (e: Exception) {
            log("Control transfer 0x%02X/0x%02X failed: %s".format(requestType, request, e.message))
            -1
        }
    }

    /**
     * Ambil line-coding awal sesi (spec §2.2 langkah 1, jalur
     * exploit() mtkclient): GET_LINE_CODING 0xA1/0x21 len 7 + satu
     * byte 0x00 -> buffer 8 byte. Di-cache per sesi BROM.
     */
    fun fetchLineCoding(): ByteArray? {
        linecodeCache?.let { return it }
        val buf = ByteArray(7)
        val n = ctrl(0xA1, 0x21, 0, 0, buf, 7, 1000)
        if (n < 0) {
            log("Linecode: GET_LINE_CODING failed — the primitive cannot run.")
            return null
        }
        val lc = buf.copyOf(minOf(n, 7)) + byteArrayOf(0)
        val padded = if (lc.size == 8) lc else lc.copyOf(8)
        linecodeCache = padded
        return padded
    }

    /**
     * Satu ctrl_sequence(val) — jantung bug CDC (spec §2.2):
     * SET_LINE_CODING dengan data = line-coding 8 byte + val u32 LE
     * (12 byte), lalu GET_DESCRIPTOR pemicu. Hasil kedua transfer
     * SENGAJA ditelan (kedua tool referensi memakai try/except pass)
     * — vonis datang dari primitif 0xDA sesudahnya.
     */
    fun ctrlSequence(value: Int, wValue: Int) {
        val lc = fetchLineCoding() ?: return
        val data = lc + byteArrayOf(
            value.toByte(), (value ushr 8).toByte(), (value ushr 16).toByte(), (value ushr 24).toByte(),
        )
        ctrl(0x21, 0x20, 0, 0, data, data.size, 500)
        val scratch = ByteArray(9)
        ctrl(0x80, 0x06, wValue, 0, scratch, 9, 500)
    }

    /** Tulis u32 BE + baca gema-nya (protokol parameter BROM: semua parameter digemakan). */
    private fun writeEcho32(value: Int): Boolean {
        if (!write(be32(value))) return false
        val echo = read(4) ?: return false
        return echo.contentEquals(be32(value))
    }

    /**
     * Primitif register access 0xDA (spec §2.3; mtk_preloader.py
     * brom_register_access): echo perintah, echo mode/alamat/panjang
     * (u32 BE), status u16 LE, data (baca: masuk; tulis: keluar),
     * status akhir u16 LE. mode 0 = baca, 1 = tulis.
     */
    fun bromRegisterAccess(mode: Int, address: Int, length: Int, data: ByteArray?, checkStatus: Boolean = true): RegAccessResult? {
        if (!sendCmd(CMD_BROM_REGISTER_ACCESS)) return null
        if (!writeEcho32(mode)) { log("0xDA: mode echo failed."); return null }
        if (!writeEcho32(address)) { log("0xDA: address echo failed."); return null }
        if (!writeEcho32(length)) { log("0xDA: length echo failed."); return null }
        val status = readStatus()
        if (status != 0) {
            if (status == LinecodeLogic.STATUS_CACHE_ISSUE) {
                log("0xDA: status 0x1A1D — Kamakiri2 failed, cache issue (spec: repeat from a fresh BROM session).")
            } else {
                log("0xDA: status 0x%04X at address 0x%08X.".format(status, address))
            }
            return RegAccessResult(status, null)
        }
        var readData: ByteArray? = null
        if (mode == 0 || mode == 2) {
            readData = read(length, 3000)
            if (readData == null) {
                log("0xDA: read data of %d bytes could not be read.".format(length))
                return null
            }
        } else {
            val payload = data ?: return null
            if (!write(payload.copyOf(length))) {
                log("0xDA: failed to write data.")
                return null
            }
        }
        var finalStatus = 0
        if (checkStatus) {
            finalStatus = readStatus()
            if (finalStatus != 0) {
                log("0xDA: final status 0x%04X.".format(finalStatus))
                return RegAccessResult(finalStatus, readData)
            }
        }
        return RegAccessResult(0, readData)
    }

    /**
     * Satu operasi da_read/da_write lengkap dengan tarian geser
     * pointer (spec §2.4): priming (ditelan bila gagal), urutan
     * ctrl_sequence dari LinecodeLogic, lalu primitif 0xDA pada
     * alamat efektif. Urutan ini TIDAK di-cache antar operasi.
     */
    fun daReadWrite(address: Int, length: Int, data: ByteArray?, checkStatus: Boolean, wValue: Int): RegAccessResult? {
        // Priming — kedua tool menelan kegagalannya.
        try { bromRegisterAccess(0, 0, 1, null) } catch (_: Exception) { }
        try { bromRegisterAccess(0, LinecodeLogic.WDT + 0x50, 4, null) } catch (_: Exception) { }
        for (v in LinecodeLogic.ctrlValsForOp(address)) {
            ctrlSequence(v, wValue)
        }
        val mode = if (data == null) 0 else 1
        return bromRegisterAccess(mode, LinecodeLogic.effectiveAddress(address), length, data, checkStatus)
    }

    fun daRead(address: Int, length: Int, wValue: Int): RegAccessResult? =
        daReadWrite(address, length, null, true, wValue)

    fun daWrite(address: Int, data: ByteArray, checkStatus: Boolean, wValue: Int): RegAccessResult? =
        daReadWrite(address, data.size, data, checkStatus, wValue)

    private fun leU32(data: ByteArray): Int =
        (data[0].toInt() and 0xFF) or ((data[1].toInt() and 0xFF) shl 8) or
            ((data[2].toInt() and 0xFF) shl 16) or ((data[3].toInt() and 0xFF) shl 24)

    /**
     * Tahap 1 Linecode: HANYA baca — dua kali da_read(PTR_USBDL, 4).
     * Kode tahap ini secara fisik tidak memanggil daWrite.
     * Mengembalikan (vonis, nilai-nilai terbaca).
     */
    fun linecodeT1(wValue: Int): Pair<LinecodeLogic.T1Verdict, List<Int?>> {
        val values = mutableListOf<Int?>()
        repeat(2) {
            val r = daRead(LinecodeLogic.PTR_USBDL, 4, wValue)
            val v = if (r != null && r.status == 0 && r.data != null && r.data.size == 4) leU32(r.data) else null
            values += v
            log("Linecode T1: bacaan 0xDFE0 #${it + 1} = ${v?.let { v2 -> "0x%08X".format(v2) } ?: "failed"}")
        }
        val verdict = LinecodeLogic.verdictT1(values[0], values[1])
        log("Linecode T1: ${LinecodeLogic.verdictT1Label(verdict)}")
        return verdict to values
    }

    /**
     * Tahap 2 Linecode — trigger penuh (spec §3): baca ptr_send,
     * tulis payload ke CERT_ADDR, tulis ptr_send (status akhir
     * sengaja tidak diperiksa — BROM melompat ke payload), lalu
     * bukti objektif: tulis-baca pola uji di SRAM bebas sesudah
     * payload (CERT_ADDR+0x300, payload hanya 0x264 byte).
     * Mengembalikan true hanya bila pola terbaca kembali sama.
     */
    fun linecodeT2(payload: ByteArray, wValue: Int): Boolean {
        fetchLineCoding() ?: return false
        val ptrRead = daRead(LinecodeLogic.PTR_USBDL, 4, wValue)
        if (ptrRead == null || ptrRead.status != 0 || ptrRead.data == null) {
            log("Linecode T2: ptr_send could not be read — trigger cancelled.")
            return false
        }
        val ptrSend = leU32(ptrRead.data) + 8
        log("Linecode T2: ptr_send = 0x%08X (+8).".format(ptrSend))
        val w = daWrite(LinecodeLogic.CERT_ADDR, payload, true, wValue)
        if (w == null || w.status != 0) {
            log("Linecode T2: payload write to 0x100A00 failed (status ${w?.status}).")
            return false
        }
        log("Linecode T2: payload of ${payload.size} bytes written at 0x100A00.")
        val addrBytes = byteArrayOf(
            LinecodeLogic.CERT_ADDR.toByte(), (LinecodeLogic.CERT_ADDR ushr 8).toByte(),
            (LinecodeLogic.CERT_ADDR ushr 16).toByte(), (LinecodeLogic.CERT_ADDR ushr 24).toByte(),
        )
        daWrite(ptrSend, addrBytes, false, wValue)
        log("Linecode T2: ptr_send written — BROM should now jump to the payload (defuse).")
        // Bukti objektif: tulis-baca SRAM.
        val scratchAddr = LinecodeLogic.CERT_ADDR + 0x300
        val pattern = byteArrayOf(0xA5.toByte(), 0x5A, 0xA5.toByte(), 0x5A)
        val sw = daWrite(scratchAddr, pattern, true, wValue)
        if (sw == null || sw.status != 0) {
            log("Linecode T2: SRAM write test failed (status ${sw?.status}) — defuse not yet proven.")
            return false
        }
        val sr = daRead(scratchAddr, 4, wValue)
        val ok = sr != null && sr.status == 0 && sr.data != null && sr.data.contentEquals(pattern)
        log(
            if (ok) "Linecode T2: SRAM write-read test PASSED — BROM defused, register access fully alive."
            else "Linecode T2: SRAM write-read test FAILED — trigger not yet proven; the device may be hung (power cycle) or defuse is not active."
        )
        return ok
    }

    /**
     * v1.4.14 — "BROM Patch (Kamakiri2)": muat payload 612 byte ke
     * SRAM lewat primitif 0xDA yang sudah ada, arahkan ptr_send+8,
     * lalu verifikasi handshake payload + ACK di kabel.
     *
     * Urutan ini TIDAK memakai SEND_DA untuk payload (payload bukan
     * DA) dan TIDAK menambal apa pun. Vonis per langkah murni:
     * OK / GAGAL / TRANSPORT (lihat Kamakiri2Logic).
     */
    data class KamakiriResult(
        val verdict: Kamakiri2Logic.StepVerdict,
        val detail: String,
    )

    fun kamakiri(payload: ByteArray, wValue: Int): KamakiriResult {
        val sha = DaInspectorLogic.sha256Hex(payload)
        val payloadVerdict = Kamakiri2Logic.payloadVerdict(payload.size, sha)
        if (payloadVerdict != Kamakiri2Logic.StepVerdict.OK) {
            val detail = "payload of ${payload.size} bytes with SHA-256 $sha is not the pin ${Kamakiri2Logic.PAYLOAD_SHA256}"
            log("Kamakiri2 FAILED: $detail.")
            return KamakiriResult(Kamakiri2Logic.StepVerdict.GAGAL, detail)
        }
        log("Kamakiri2: progress — payload verified (${payload.size} bytes), loading to 0x%08X.".format(Kamakiri2Logic.PAYLOAD_ADDR))
        if (fetchLineCoding() == null) {
            log("Kamakiri2 FAILED: line coding could not be read — transport not ready.")
            return KamakiriResult(Kamakiri2Logic.StepVerdict.TRANSPORT, "line coding could not be read")
        }
        val ptrRead = daRead(LinecodeLogic.PTR_USBDL, 4, wValue)
        if (ptrRead == null || ptrRead.status != 0 || ptrRead.data == null || ptrRead.data.size != 4) {
            log("Kamakiri2 FAILED: ptr_send (0xDFE0) could not be read — transport not answering.")
            return KamakiriResult(Kamakiri2Logic.StepVerdict.TRANSPORT, "ptr_send could not be read")
        }
        val ptrSend = leU32(ptrRead.data) + 8
        log("Kamakiri2: progress — ptr_send = 0x%08X (+8).".format(ptrSend))
        val w = daWrite(Kamakiri2Logic.PAYLOAD_ADDR, payload, true, wValue)
        if (w == null || w.status != 0) {
            log("Kamakiri2 FAILED: payload write to 0x%08X status ${w?.status}.".format(Kamakiri2Logic.PAYLOAD_ADDR))
            return KamakiriResult(Kamakiri2Logic.StepVerdict.GAGAL, "payload write status ${w?.status}")
        }
        log("Kamakiri2: progress — payload written, pointing ptr_send.")
        val addrBytes = byteArrayOf(
            Kamakiri2Logic.PAYLOAD_ADDR.toByte(),
            (Kamakiri2Logic.PAYLOAD_ADDR ushr 8).toByte(),
            (Kamakiri2Logic.PAYLOAD_ADDR ushr 16).toByte(),
            (Kamakiri2Logic.PAYLOAD_ADDR ushr 24).toByte(),
        )
        // Status akhir sengaja tidak diperiksa (sama seperti T2): BROM
        // melompat ke payload sesudah pointer ditulis.
        daWrite(ptrSend, addrBytes, false, wValue)
        if (!write(Kamakiri2Logic.HANDSHAKE_SEND, 2000)) {
            log("Kamakiri2 FAILED: payload handshake could not be sent (transport).")
            return KamakiriResult(Kamakiri2Logic.StepVerdict.TRANSPORT, "handshake not sent")
        }
        val echo = read(4, 3000)
        val echoVerdict = Kamakiri2Logic.handshakeEchoVerdict(echo)
        log(
            "Kamakiri2: progress — handshake echo %s (verdict %s).".format(
                echo?.joinToString(" ") { "%02X".format(it) } ?: "could not be read", echoVerdict,
            )
        )
        val ack = if (echoVerdict == Kamakiri2Logic.StepVerdict.OK) read(4, 3000) else null
        val ackVerdict = Kamakiri2Logic.ackVerdict(ack)
        if (ack != null) {
            log(
                "Kamakiri2: progress — payload ACK %s (verdict %s).".format(
                    ack.joinToString(" ") { "%02X".format(it) }, ackVerdict,
                )
            )
        }
        val combined = Kamakiri2Logic.combine(echoVerdict, ackVerdict)
        val detail = when (combined) {
            Kamakiri2Logic.StepVerdict.OK -> "handshake + payload ACK match"
            Kamakiri2Logic.StepVerdict.GAGAL -> "payload answered but the handshake/ACK bytes do not match"
            Kamakiri2Logic.StepVerdict.TRANSPORT -> "payload did not answer (transport)"
        }
        return KamakiriResult(combined, detail)
    }

    /**
     * v1.4.14 — SEND_DA untuk region DA1 yang SUDAH diekstrak dan
     * SUDAH ter-patch (kontainer pasangan Kamakiri2). Tidak mengekstrak
     * ulang dan tidak menambal: byte yang dikirim persis [da1].
     */
    fun sendDa(da1: ByteArray, sigLen: Int, sendAddr: Int): Boolean {
        log(
            "SEND_DA (Kamakiri2 pair): DA1 region of %d bytes @0x%08X, sig %d bytes — sent as-is (no re-patching)."
                .format(da1.size, sendAddr, sigLen)
        )
        return sendDaImage(da1, sigLen, sendAddr)
    }

    /**
     * Setelah lompat, DA yang hidup mengirim byte sinkronisasi.
     * v1.2.2 (J3): dibangun ulang di atas FIFO — konsumsi TEPAT
     * 1 byte (byte sinkron), bukan potongan transfer mentah yang
     * bisa menelan byte info DA sesudahnya. Pemanggil baru memakai
     * [consumeDaSyncByte] langsung; fungsi ini dipertahankan
     * sebagai pembungkus byte-nya.
     */
    fun probeDaSync(timeoutMs: Int = 4000): ByteArray? =
        consumeDaSyncByte(timeoutMs)?.let { byteArrayOf(it.toByte()) }

    private fun bulkEndpoint(iface: UsbInterface, direction: Int): UsbEndpoint? {
        for (i in 0 until iface.endpointCount) {
            val ep = iface.getEndpoint(i)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == direction) return ep
        }
        return null
    }
}
