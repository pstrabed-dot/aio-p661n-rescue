package com.khajat.p661nrescue.usb

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import java.io.ByteArrayOutputStream

/**
 * Klien sesi DA XFlash/V5 (v1.0, Tahap 3 Linecode) — mengikuti
 * spesifikasi gel6-da-session-readonly.md §2A/§2C persis seperti
 * implementasi Penumbra `xflash/protocol.rs`:
 * paket Flow header 12 byte, status = paket data berisi u32 LE,
 * devctrl = DEVICE_CTRL + sub-perintah + data + status.
 *
 * PAGAR ALLOWLIST (tugas v1.0 butir D; rumusan diluruskan audit
 * total #2 §2.1, v1.0.1): satu-satunya TRANSPORT keluar adalah
 * [sendData]/writePacket/writeRaw yang semuanya private, dan
 * semua opcode yang bisa terkirim adalah konstanta enum
 * [DaSessionLogic.Cmd] yang tertulis di kode — tidak ada input
 * pengguna yang dapat menjadi opcode. [sendCmd] adalah jalur
 * perintah yang tervalidasi: ia memeriksa kodenya ke
 * DaSessionLogic.validateCommand sebelum mengirim. Pengecualian
 * bernama: dua perintah setup di [syncSession]
 * (SETUP_ENVIRONMENT & SETUP_HW_INIT_PARAMS) harus terkirim
 * menyatu dengan paket parameternya dalam satu sendData, jadi
 * keduanya tidak lewat [sendCmd] — sebagai gantinya keduanya
 * divalidasi eksplisit ke validateCommand yang sama tepat
 * sebelum dikirim. Tidak ada perintah tulis DA, tidak ada
 * keys/key-derive, tidak ada peek/peek32 di kelas ini.
 *
 * Transport: dua mode. Mode klasik [open] membuka perangkat DA
 * yang re-enumerasi (PID 0x2001). Mode [attach] (v1.2.2, bedah
 * JUMP_DA J5) menempel ke koneksi BromClient yang sama — DA1
 * keluarga DA ini TIDAK re-enumerasi; ia mengirim byte sinkron
 * 0xC0 di port lama dan menunggu di sana. Protokol sesinya sama
 * di kedua mode; yang berbeda hanya kepemilikan transportnya.
 *
 * Keluarga protokol TUNTAS (bedah v1.2.4, bukti perangkat +
 * source): DA MT6833_2.bin berbicara XFlash. (Field versi
 * header kontainernya terbaca 4 oleh parser aplikasi — itu
 * versi FORMAT AllInOne, bukan penentu keluarga; di mtkclient
 * mode dipilih dari plcap/chipconfig, mtk_daloader.set_da.)
 * Sesudah byte sinkron 0xC0, DA1 DIAM menunggu SYNC_SIGNAL
 * dari host (xflash_lib.py upload_da1: sync() -> setup_env() ->
 * setup_hw_init() -> xread menuntut SYNC_SIGNAL) — terbukti di
 * perangkat 28 Nov: jendela intip 1,5 dtk sesudah 0xC0 KOSONG.
 * Keluarga legacy pasti sudah memancarkan info NAND/eMMC tanpa
 * diminta (dalegacy_lib.py upload_da1 membaca info itu tanpa
 * satu pun tulisan host di antaranya). DA2 BUKAN langkah segera
 * sesudah 0xC0 di keluarga mana pun: di XFlash ia di-upload
 * DA1 tersinkron lewat boot_to di upload_da (itu Tahap 3b di
 * aplikasi ini); di legacy lewat brom_send sesudah info flash +
 * config tahap 2. Jadi urutan syncSession di bawah (SYNC_SIGNAL
 * -> SETUP_ENVIRONMENT -> SETUP_HW_INIT_PARAMS -> devctrl info
 * storage) adalah urutan acuan yang benar untuk bicara dengan
 * DA1 file ini.
 *
 * v1.2.5 — BEDAH PERCAKAPAN XFLASH (log perangkat 155055,
 * dua larian identik): rantai otomatis v1.2.4 jalan dengan sesi
 * attach SEGAR, jadi sesi basi bukan lagi penyebab. Bentuk
 * gagalnya persis: sesudah "lanjut SYNC_SIGNAL" ada stall
 * ±5 detik lalu tulisan gagal. Stall itu BUKAN bacaan (semua
 * bacaan fase ini beranggaran 10 detik — bacaan mati akan
 * muncul di +10 detik sebagai status -1); 5 detik persis =
 * timeout bulkTransfer writeRaw. Rekonstruksi byte: SYNC
 * terkirim, SETUP_ENVIRONMENT terkirim DAN statusnya terbaca
 * diterima, lalu tulisan SETUP_HW_INIT_PARAMS memblokir penuh
 * 5 detik — DA berhenti mengalirkan endpoint OUT tepat sesudah
 * memproses SETUP_ENVIRONMENT. Tabel divergensi vs acuan
 * (mtkclient xflash_lib.py + mtk_config.py; Penumbra
 * protocol.rs): header MAGIC/type/length, kode perintah,
 * ukuran param, urutan, dan pola baca status SEMUA identik —
 * kecuali SATU byte nilai: EnvParams log_channel aplikasi=2
 * (USB) vs acuan=1 (UART, default kedua implementasi). Dengan
 * channel USB, DA mengalihkan log-nya ke tautan USB pada
 * setup environment — titik persis aliran OUT berhenti.
 * Perbaikan v1.2.5: (1) log_channel=1 (lihat
 * DaSessionLogic.buildEnvParams); (2) paket SYNC lewat
 * writePacket (header & payload dua transfer, persis acuan;
 * v1.2.4 satu transfer menyatu); (3) pembersihan endpoint
 * (CLEAR_FEATURE(ENDPOINT_HALT) + SET_INTERFACE) di awal sesi
 * meniru jalur fastboot, dan pemulihan halt + coba-lagi-sekali
 * di writeRaw — tulisan yang stall tidak lagi langsung
 * mematikan sesi; (4) timeout fase sinkron dipersempit
 * (SYNC_WRITE/READ_TIMEOUT_MS) supaya seluruh percakapan muat
 * di masa hidup DA ±20 detik; (5) ringkasan TX/RX paket selama
 * fase sinkron dicatat ke log.
 *
 * Status: BELUM TERUJI DI PERANGKAT. Setiap langkah dicatat ke log
 * apa adanya; kegagalan di anak tangga mana pun dilaporkan persis
 * di situ, bukan ditutup-tutupi.
 */
class DaSessionClient(
    private val connection: UsbDeviceConnection,
    private val log: (String) -> Unit,
) {
    private var inEndpoint: UsbEndpoint? = null
    private var outEndpoint: UsbEndpoint? = null
    private var claimed: UsbInterface? = null
    private var writePktLen = 0x8000
    private var readPktLen = 0x8000

    // v1.2.2 (bedah JUMP_DA, J5): mode ATTACH — sesi menempel ke
    // koneksi BromClient yang sudah mengklaim interface (DA1
    // tinggal di koneksi yang sama sesudah JUMP_DA; ia tidak
    // re-enumerasi ke PID 0x2001). Dalam mode ini klien TIDAK
    // membuka koneksi / mengklaim interface sendiri.
    private var attached = false

    /**
     * v1.2.4: true bila sesi ini mode ATTACH (menempel ke koneksi
     * BromClient). Dipakai MainActivity untuk menilai kebasian
     * sesi (DaSessionLogic.attachSessionIsStale): sesi attach
     * yang pemilik BromClient-nya sudah bukan koneksi aktif wajib
     * dibuang — menulis lewat koneksi mati adalah kegagalan
     * SYNC_SIGNAL di log perangkat 28 Nov 14:42:59.
     */
    val isAttachedToBrom: Boolean get() = attached

    /**
     * True bila byte sinkron 0xC0 SUDAH dikonsumsi di koneksi
     * BROM oleh BromClient.consumeDaSyncByte tepat sesudah
     * lompatan (J4) — syncSession() lalu melewati bacaan byte
     * sinkronnya sendiri dan langsung ke SYNC_SIGNAL.
     */
    private var syncBytePreConsumed = false

    /**
     * Byte yang sudah terlanjur ditarik dari kabel oleh FIFO
     * BromClient sebelum handoff (byte pasca-sinkron) — dilayani
     * lebih dulu oleh readExact supaya tidak ada byte DA yang
     * hilang di perbatasan transport.
     */
    private var pendingBytes = ByteArray(0)
    private var pendingPos = 0

    var storageInfo: DaSessionLogic.StorageInfo? = null
        private set
    var connectionAgent: String? = null
        private set
    var sessionSynced: Boolean = false
        private set

    /**
     * v1.3.0: true hanya sesudah bootToDa2() tuntas di sesi ini.
     * Gerbang tahap untuk metode tulis DA (writeData/formatFlash):
     * kedua acuan hanya menulis/menghapus sesudah DA2 — metode
     * tulis menolak jalan di tahap DA1.
     */
    var da2Stage: Boolean = false
        private set

    /**
     * v1.3.7: true sesudah bootToDa2() DITOLAK perangkat di sesi
     * ini (mis. DA_HASH_MISMATCH 0xC0070004). Penolakan BOOT_TO
     * meracuni sesi: bukti perangkat v1.3.6 (29 Nov 10:36–10:38)
     * menunjukkan tekanan 3b berikutnya hanya menjawab 0xC0010001
     * (ERROR) generik, dan kedua acuan mengakhiri sesi sesudah
     * boot_to gagal (mtkclient upload_da mengembalikan False;
     * Penumbra upload_da me-reboot target lalu Err). Bendera ini
     * lengket seumur instans (= seumur sesi; sesi baru = instans
     * baru) dan UI memakainya untuk menghentikan spam ERROR serta
     * menggugurkan tombol 3b sampai sesi dibangun ulang.
     */
    var bootToRejected: Boolean = false
        private set

    /**
     * Status terakhir yang dibaca sendData di sesi ini
     * (-1 = belum ada / tidak terbaca). Setter privat; pembaca
     * luar hanya MENYAMPEL nilainya — v1.3.10: handler probe
     * tahap DA1 menyampelnya sesudah tiap percobaan baca untuk
     * membedakan penolakan UNSUPPORTED_COMMAND dari kegagalan
     * transport (vonis murni DaSessionLogic.da1ProbeVerdict).
     * Semantik penulisannya tidak berubah sejak v1.3.7.
     */
    var lastSendStatus: Long = -1
        private set

    fun open(device: UsbDevice): Boolean {
        var fallback: UsbInterface? = null
        var chosen: UsbInterface? = null
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            val hasIn = bulkEndpoint(iface, UsbConstants.USB_DIR_IN) != null
            val hasOut = bulkEndpoint(iface, UsbConstants.USB_DIR_OUT) != null
            if (!hasIn || !hasOut) continue
            if (iface.interfaceClass == 0x0A || iface.interfaceClass == 0xFF) {
                chosen = iface
                break
            }
            if (fallback == null) {
                fallback = iface
            }
        }
        val iface = chosen ?: fallback ?: run {
            log("DA Session: bulk IN+OUT interface not found on the DA device.")
            return false
        }
        inEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_IN)
        outEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_OUT)
        if (!connection.claimInterface(iface, true)) {
            log("DA Session: failed to claim interface.")
            return false
        }
        claimed = iface
        try {
            // v1.3.0 (audit H-1): wIndex transfer kontrol CDC adalah
            // bInterfaceNumber interface itu sendiri (iface.id),
            // bukan indeks enumerasinya (chosenIndex) — keduanya
            // hanya kebetulan sama bila interface tersusun rapat.
            connection.controlTransfer(0x21, 0x22, 0x03, iface.id, null, 0, 250)
        } catch (_: Exception) { }
        // v1.2.5: samakan titik awal transport dengan jalur
        // fastboot — bersihkan halt/toggle endpoint sebelum
        // percakapan pertama.
        clearEndpointHalts(iface)
        return true
    }

    /**
     * Tempel ke transport yang SUDAH hidup milik BromClient
     * (v1.2.2, J5 — handoff transport): endpoint dipakai apa
     * adanya dari koneksi BROM; tidak ada openDevice / klaim
     * interface baru (dua klaim atas satu interface dari dua
     * koneksi tidak sah di Android). [initialBytes] adalah sisa
     * FIFO BromClient saat handoff — dilayani readExact lebih
     * dulu. [syncBytePreConsumed] menandai byte sinkron 0xC0
     * sudah terbaca BromClient di koneksi ini (J4).
     * Kepemilikan koneksi tetap di BromClient: close() klien ini
     * dalam mode attach TIDAK melepaskan interface dan TIDAK
     * menutup koneksi.
     */
    fun attach(inEp: UsbEndpoint, outEp: UsbEndpoint, initialBytes: ByteArray, syncBytePreConsumed: Boolean, iface: UsbInterface? = null): Boolean {
        inEndpoint = inEp
        outEndpoint = outEp
        claimed = null
        attached = true
        this.syncBytePreConsumed = syncBytePreConsumed
        pendingBytes = initialBytes
        pendingPos = 0
        // v1.3.5 (bedah T3a 29 Nov + vonis panel 4/4): pembersihan
        // endpoint v1.2.5 (clearEndpointHalts) DIHAPUS dari jalur
        // attach. Bukti perangkat: kegagalan T3a BERGESER satu paket
        // lebih awal tepat sesudah v1.2.5 menambahkannya (v1.2.4
        // tanpa pembersihan lolos satu paket lebih jauh), dan kedua
        // acuan (mtkclient xsend, Penumbra send_data) melakukan NOL
        // transfer kontrol antara byte 0xC0 dan SYNC_SIGNAL — host
        // menulis paket pertama apa adanya di toggle kelanjutan.
        // Parameter iface kini tidak dipakai di jalur ini (tetap
        // diterima demi kompatibilitas pemanggil); jalur open()
        // (koneksi segar ke perangkat 0x2001) TIDAK diubah —
        // statusnya UNSETTLED, belum pernah jalan di perangkat.
        log(
            "DA Session: attaching to the same BROM connection (transport handoff)" +
                (if (syncBytePreConsumed) "; sync byte 0xC0 already read on this connection" else "") +
                (if (initialBytes.isNotEmpty()) "; ${initialBytes.size} post-sync bytes from the BROM FIFO served first" else "") +
                "."
        )
        return true
    }

    fun close() {
        claimed?.let { connection.releaseInterface(it) }
        claimed = null
        attached = false
        syncBytePreConsumed = false
        pendingBytes = ByteArray(0)
        pendingPos = 0
        sessionSynced = false
        da2Stage = false
    }

    // ---------- lapisan byte ----------

    /**
     * v1.2.5: CLEAR_FEATURE(ENDPOINT_HALT) untuk satu endpoint —
     * mereset data toggle ke DATA0 (USB 2.0 §9.4.1). Persis
     * langkah 2 pembersihan endpoint jalur fastboot aplikasi
     * (FastbootClient.resetEndpointsAfterForceFastboot), yang
     * terbukti ditoleransi keluarga perangkat ini. Usaha-terbaik:
     * hasil dicatat, kegagalan tidak menggagalkan sesi.
     */
    private fun clearEndpointHalt(ep: UsbEndpoint, label: String) {
        try {
            val r = connection.controlTransfer(0x02, 0x01, 0, ep.address, null, 0, 1000)
            log("DA Session: CLEAR_FEATURE(ENDPOINT_HALT) $label 0x${Integer.toHexString(ep.address)} -> $r.")
        } catch (e: Exception) {
            log("DA Session: CLEAR_FEATURE $label skipped (${e.message}).")
        }
    }

    /**
     * v1.2.5: pembersihan endpoint di awal sesi DA — endpoint
     * yang diwarisi dari fase BROM (mode attach) membawa state
     * data-toggle dari kepribadian USB sebelumnya (DA1 baru
     * menginisialisasi tumpukan USB-nya sendiri saat JUMP_DA);
     * jalur DA tidak pernah membersihkannya sebelum v1.2.5,
     * sementara jalur fastboot aplikasi selalu membersihkan
     * pada situasi analog (perangkat baru beralih dari
     * preloader). Urutan mengikuti FastbootClient: CLEAR_FEATURE
     * OUT lalu IN, lalu SET_INTERFACE alt=0 bila interface
     * dikenal. Drain IN SENGAJA tidak dilakukan di sini: byte
     * DA di perbatasan transport dipertanggungjawabkan oleh
     * pendingBytes/FIFO, bukan dibuang.
     *
     * v1.3.5: fungsi ini kini HANYA dipakai jalur open() (koneksi
     * segar) — jalur attach() tidak lagi memanggilnya (vonis
     * panel, lihat attach). Status jalur open(): UNSETTLED,
     * belum pernah jalan di perangkat.
     */
    private fun clearEndpointHalts(iface: UsbInterface?) {
        val out = outEndpoint ?: return
        val inn = inEndpoint ?: return
        clearEndpointHalt(out, "OUT")
        clearEndpointHalt(inn, "IN")
        if (iface != null) {
            try {
                val r = connection.controlTransfer(0x01, 0x0B, 0, iface.id, null, 0, 1000)
                log("DA Session: SET_INTERFACE alt=0 -> $r.")
            } catch (e: Exception) {
                log("DA Session: SET_INTERFACE skipped (${e.message}).")
            }
        }
    }

    /**
     * Tulis mentah ke endpoint OUT. [label] menamai transfer
     * ("header"/"payload") untuk log kegagalan fase sinkron.
     *
     * v1.3.5 (bedah T3a 29 Nov + vonis panel 4/4): pemulihan
     * CLEAR_FEATURE v1.2.5 DIHAPUS — di run perangkat 29 Nov
     * pemulihan itu sendiri mengembalikan -1 (EP0 ikut mati) dan
     * transfer kontrol di tengah percakapan adalah tersangka utama
     * pengganggu DA1 (kedua acuan tidak pernah melakukannya).
     * Penggantinya: jeda 100 ms lalu SATU percobaan ulang polos
     * atas potongan yang sama, tanpa transfer kontrol apa pun.
     * Gagal kedua = sesi berhenti jujur. Kegagalan dicatat dengan
     * durasi terukur + nama transfer + posisi byte (F4 panel):
     * log perangkat berikutnya harus bisa membedakan DA yang
     * menolak seketika vs DA yang menggantung sampai timeout.
     */
    private fun writeRaw(bytes: ByteArray, timeoutMs: Int = 5000, label: String = "data"): Boolean {
        val out = outEndpoint ?: return false
        var sent = 0
        var retried = false
        while (sent < bytes.size) {
            val startedAt = System.currentTimeMillis()
            var n = connection.bulkTransfer(out, bytes, sent, bytes.size - sent, timeoutMs)
            if (n < 0) {
                val elapsed = System.currentTimeMillis() - startedAt
                if (retried) {
                    log("DA Session: USB write '$label' failed again at byte $sent/${bytes.size} after $elapsed ms — session stops here.")
                    return false
                }
                retried = true
                log("DA Session: USB write '$label' failed at byte $sent/${bytes.size} after $elapsed ms — 100 ms pause, one plain retry (no control transfers).")
                try { Thread.sleep(100) } catch (_: InterruptedException) { }
                n = connection.bulkTransfer(out, bytes, sent, bytes.size - sent, timeoutMs)
                if (n < 0) {
                    log("DA Session: USB write '$label' failed again at byte $sent/${bytes.size} — session stops here.")
                    return false
                }
            }
            sent += n
        }
        return true
    }

    private fun readExact(count: Int, timeoutMs: Int = 10000): ByteArray? {
        val inn = inEndpoint ?: return null
        val result = ByteArray(count)
        var got = 0
        // v1.2.2 (J5): sisa FIFO BROM dari handoff dilayani lebih
        // dulu — byte itu lebih tua dari apa pun yang masih di
        // kabel, jadi urutan aliran tetap utuh.
        if (pendingPos < pendingBytes.size) {
            val take = minOf(pendingBytes.size - pendingPos, count)
            System.arraycopy(pendingBytes, pendingPos, result, 0, take)
            pendingPos += take
            got += take
            if (pendingPos >= pendingBytes.size) {
                pendingBytes = ByteArray(0)
                pendingPos = 0
            }
        }
        val deadline = System.currentTimeMillis() + timeoutMs
        val scratch = ByteArray(128 * 1024)
        while (got < count && System.currentTimeMillis() < deadline) {
            val want = minOf(scratch.size, count - got)
            val n = connection.bulkTransfer(inn, scratch, want, 1000)
            if (n < 0) continue
            System.arraycopy(scratch, 0, result, got, n)
            got += n
        }
        return if (got == count) result else null
    }

    /** Baca satu paket Flow; paket Message (log DA) dilewati & dicatat. Null bila gagal. */
    private fun readPacket(timeoutMs: Int = 10000): ByteArray? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val header = readExact(12, (deadline - System.currentTimeMillis()).toInt().coerceAtLeast(1)) ?: return null
            val (type, length) = DaSessionLogic.parsePacketHeader(header) ?: run {
                log("DA Session: invalid packet header (wrong magic) — session considered corrupt.")
                return null
            }
            // v1.3.0 (audit H-6): batas kewarasan diturunkan dari
            // 64 MiB ke 4 MiB — paket sah terbesar adalah potongan
            // upload sebesar readPktLen (dibatasi 1 MiB di
            // GET_PACKET_LENGTH); header rusak tidak lagi bisa
            // memicu alokasi raksasa di HP host low-end.
            if (length < 0 || length > 4 * 1024 * 1024) {
                log("DA Session: implausible packet length ($length).")
                return null
            }
            val payload = if (length == 0) ByteArray(0) else readExact(length, (deadline - System.currentTimeMillis()).toInt().coerceAtLeast(1)) ?: return null
            // v1.2.5: ringkasan paket selama fase sinkron — log
            // perangkat berikutnya harus bisa memvonis percakapan
            // byte-per-byte, bukan menebak dari pesan gagal saja.
            if (!sessionSynced) {
                val first = if (payload.size >= 4) " prefix=0x%08X".format(DaSessionLogic.u32le(payload, 0)) else ""
                log("DA Session: RX packet type=$type length=${payload.size}$first.")
            }
            if (type == DaSessionLogic.DATA_TYPE_MESSAGE) {
                val text = if (payload.size > 4) String(payload, 4, payload.size - 4, Charsets.UTF_8).trim() else ""
                if (text.isNotEmpty()) log("DA Log: $text")
                continue
            }
            return payload
        }
        return null
    }

    /** Paket status: payload >= 4 byte, u32 LE pertama. -1 bila tidak terbaca. */
    private fun readStatusPacket(timeoutMs: Int = 10000): Long {
        val payload = readPacket(timeoutMs) ?: return -1
        if (payload.size < 4) return -1
        return DaSessionLogic.u32le(payload, 0)
    }

    private fun statusText(status: Long): String =
        "0x%08X".format(status) + (DaSessionLogic.statusName(status)?.let { " ($it)" } ?: "")

    /** Tulis satu paket Flow (header + payload, payload dipecah per writePktLen). */
    private fun writePacket(payload: ByteArray, timeoutMs: Int = 5000): Boolean {
        val header = DaSessionLogic.buildPacket(ByteArray(0)).copyOf(12)
        // Header membawa panjang payload penuh; payload ditulis per potong.
        DaSessionLogic.putU32le(header, 8, payload.size.toLong())
        // v1.3.5 (F4 panel): durasi tulis paket fase sinkron diukur
        // dan dicatat — paket yang gagal tidak punya baris "selesai"
        // ini, dan baris kegagalan writeRaw menamai transfernya.
        val txStartedAt = System.currentTimeMillis()
        if (!sessionSynced) {
            val first = if (payload.size >= 4) " prefix=0x%08X".format(DaSessionLogic.u32le(payload, 0)) else ""
            log("DA Session: TX packet length=${payload.size}$first.")
        }
        if (!writeRaw(header, timeoutMs, "header")) return false
        var pos = 0
        while (pos < payload.size) {
            val end = minOf(payload.size, pos + writePktLen)
            if (!writeRaw(payload.copyOfRange(pos, end), timeoutMs, "payload")) return false
            pos = end
        }
        if (!sessionSynced) {
            log("DA Session: TX packet finished in ${System.currentTimeMillis() - txStartedAt} ms.")
        }
        return true
    }

    /**
     * send_data Penumbra: tulis semua bagian sebagai paket terpisah,
     * lalu baca SATU paket status; sukses = 0 atau SYNC_SIGNAL.
     * [timeoutMs] mengatur bacaan status; [writeTimeoutMs] mengatur
     * tiap tulisan USB (v1.2.5: fase sinkron memakai timeout
     * sempit DaSessionLogic.SYNC_*_TIMEOUT_MS).
     */
    private fun sendData(parts: List<ByteArray>, timeoutMs: Int = 10000, writeTimeoutMs: Int = 5000): Boolean {
        for (part in parts) {
            if (!writePacket(part, writeTimeoutMs)) {
                log("DA Session: failed to write packet.")
                return false
            }
        }
        val status = readStatusPacket(timeoutMs)
        lastSendStatus = status
        if (status != 0L && status != DaSessionLogic.SYNC_SIGNAL) {
            // v1.3.6 (D): status yang ditoleransi protokol disebut
            // apa adanya di titik emisi — BUKAN kegagalan; sesi
            // berlanjut (pemanggil memutuskan dari nilai kembali).
            if (DaSessionLogic.isToleratedStatus(status)) {
                log("DA Session: status ${statusText(status)} — tolerated, session continues.")
            } else {
                log("DA Session: status ${statusText(status)}.")
            }
            return false
        }
        return true
    }

    /**
     * Jalan mengirim perintah DA yang tervalidasi di jalur
     * Linecode. Menerima enum allowlist; kode divalidasi ulang —
     * perintah di luar allowlist (semua perintah tulis, keys,
     * peek) mustahil terkirim dari sini. (Dua perintah setup di
     * [syncSession] adalah pengecualian bernama — lihat doc kelas;
     * keduanya divalidasi eksplisit sebelum sendData langsung.)
     */
    fun sendCmd(cmd: DaSessionLogic.Cmd, timeoutMs: Int = 10000): Boolean {
        if (!DaSessionLogic.validateCommand(cmd.code)) {
            log("DA Session: command 0x%06X REJECTED by allowlist — not sent.".format(cmd.code))
            return false
        }
        return sendData(listOf(DaSessionLogic.le32(cmd.code)), timeoutMs)
    }

    /** Pola devctrl tanpa param: DEVICE_CTRL + sub, lalu paket data, lalu status. */
    private fun devctrlGet(sub: DaSessionLogic.Cmd): ByteArray? {
        if (!sendCmd(DaSessionLogic.Cmd.DEVICE_CTRL)) return null
        if (!sendCmd(sub)) return null
        val data = readPacket() ?: run {
            log("DA Session: data ${sub.name} could not be read.")
            return null
        }
        val status = readStatusPacket()
        if (status != 0L) {
            log("DA Session: ${sub.name} status ${statusText(status)}.")
            return null
        }
        return data
    }

    /** Pola devctrl dengan param (mesin sesi): DEVICE_CTRL + sub + send_data(param). */
    private fun devctrlSet(sub: DaSessionLogic.Cmd, param: ByteArray): Boolean {
        if (!sendCmd(DaSessionLogic.Cmd.DEVICE_CTRL)) return false
        if (!sendCmd(sub)) return false
        return sendData(listOf(param))
    }

    // ---------- urutan sesi (spec sesi §2A) ----------

    /**
     * Sinkronisasi DA1: byte 0xC0 -> SYNC_SIGNAL -> SETUP_ENVIRONMENT
     * -> SETUP_HW_INIT_PARAMS -> status SYNC -> GET_CONNECTION_AGENT
     * -> SET_CHECKSUM_LEVEL=0 -> GET_PACKET_LENGTH.
     * Penyimpangan tercatat: bila agent = "brom", Penumbra menuntut
     * EMI dari file preloader (INIT_EXT_RAM) dan berhenti; aplikasi
     * ini TIDAK punya blob EMI, jadi langkah itu dicatat jujur dan
     * sesi DILANJUTKAN ke info storage — jawaban DA atas perintah
     * berikutnya adalah vonis objektifnya.
     */
    fun syncSession(): Boolean {
        if (syncBytePreConsumed) {
            // v1.2.2 (J4/J5): byte sinkron 0xC0 sudah dikonsumsi
            // BromClient di koneksi yang sama tepat sesudah
            // JUMP_DA — jangan dibaca ulang (DA tidak mengirimnya
            // dua kali); langsung lanjut ke SYNC_SIGNAL.
            log("DA Session: sync byte 0xC0 already read on the BROM connection (attach) — continuing to SYNC_SIGNAL.")
        } else {
            val syncByte = readExact(1, 8000)
            if (syncByte == null || (syncByte[0].toInt() and 0xFF) != DaSessionLogic.SYNC_BYTE) {
                log("DA Session: sync byte is not 0xC0 (${syncByte?.let { "0x%02X".format(it[0]) } ?: "could not be read"}) — this is not a live XFlash DA1, or the session is past the sync point.")
                return false
            }
        }
        // v1.3.5 (F3 panel): deadline keras seluruh percakapan
        // sinkron, dicek antar anak tangga — lihat
        // DaSessionLogic.SYNC_CONVERSATION_DEADLINE_MS.
        val syncStartedAt = System.currentTimeMillis()
        fun syncDeadlineHit(step: String): Boolean {
            if (System.currentTimeMillis() - syncStartedAt <= DaSessionLogic.SYNC_CONVERSATION_DEADLINE_MS) return false
            log("DA Session: sync conversation deadline of ${DaSessionLogic.SYNC_CONVERSATION_DEADLINE_MS} ms exceeded before $step — stopping honestly (DA only lives ±20 seconds after the jump).")
            return true
        }
        // SYNC_SIGNAL dikirim sebagai paket Flow (header lalu
        // payload, dua transfer — persis xsend mtkclient &
        // write_all Penumbra), tanpa baca status. v1.2.5: lewat
        // writePacket (v1.2.4 mengirim 16 byte menyatu dalam satu
        // writeRaw — byte sama, pola transfer beda dari acuan)
        // dan dengan timeout fase sinkron.
        if (!writePacket(DaSessionLogic.le32(DaSessionLogic.SYNC_SIGNAL), DaSessionLogic.SYNC_WRITE_TIMEOUT_MS)) {
            log("DA Session: failed to send SYNC_SIGNAL.")
            return false
        }
        // Dua perintah setup ini terkirim menyatu dengan paket
        // parameternya (satu sendData, satu bacaan status) sehingga
        // tidak lewat sendCmd — pengecualian bernama di doc kelas.
        // Sebagai gantinya keduanya divalidasi eksplisit ke
        // validateCommand yang sama sebelum dikirim (v1.0.1).
        if (!DaSessionLogic.validateCommand(DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code) ||
            !DaSessionLogic.validateCommand(DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code)
        ) {
            log("DA Session: setup opcode REJECTED by allowlist — synchronization cancelled.")
            return false
        }
        if (syncDeadlineHit("SETUP_ENVIRONMENT")) return false
        if (!sendData(listOf(DaSessionLogic.le32(DaSessionLogic.Cmd.SETUP_ENVIRONMENT.code), DaSessionLogic.buildEnvParams()), DaSessionLogic.SYNC_READ_TIMEOUT_MS, DaSessionLogic.SYNC_WRITE_TIMEOUT_MS)) {
            log("DA Session: SETUP_ENVIRONMENT failed.")
            return false
        }
        if (syncDeadlineHit("SETUP_HW_INIT_PARAMS")) return false
        if (!sendData(listOf(DaSessionLogic.le32(DaSessionLogic.Cmd.SETUP_HW_INIT_PARAMS.code), ByteArray(4)), DaSessionLogic.SYNC_READ_TIMEOUT_MS, DaSessionLogic.SYNC_WRITE_TIMEOUT_MS)) {
            log("DA Session: SETUP_HW_INIT_PARAMS failed.")
            return false
        }
        if (syncDeadlineHit("final setup status read")) return false
        val syncStatus = readStatusPacket(DaSessionLogic.SYNC_READ_TIMEOUT_MS)
        if (syncStatus != DaSessionLogic.SYNC_SIGNAL) {
            log("DA Session: status after setup is not SYNC_SIGNAL (${statusText(syncStatus)}).")
            return false
        }
        if (syncDeadlineHit("GET_CONNECTION_AGENT")) return false
        val agentBytes = devctrlGet(DaSessionLogic.Cmd.GET_CONNECTION_AGENT)
        connectionAgent = agentBytes?.let { String(it, Charsets.UTF_8).trim() }
        log("DA Session: connection agent = ${connectionAgent ?: "could not be read"}.")
        if (connectionAgent == "brom") {
            log("DA Session: agent=brom — DRAM may not be initialized (EMI from the preloader is not available in the app; the INIT_EXT_RAM step is skipped deliberately). Storage info is still attempted; the DA's answer decides.")
        }
        if (!devctrlSet(DaSessionLogic.Cmd.SET_CHECKSUM_LEVEL, DaSessionLogic.le32(0))) {
            log("DA Session: SET_CHECKSUM_LEVEL=0 failed.")
            return false
        }
        val pktLen = devctrlGet(DaSessionLogic.Cmd.GET_PACKET_LENGTH)
        if (pktLen != null && pktLen.size >= 8) {
            writePktLen = DaSessionLogic.u32le(pktLen, 0).toInt().coerceIn(0x400, 0x100000)
            readPktLen = DaSessionLogic.u32le(pktLen, 4).toInt().coerceIn(0x400, 0x100000)
            log("DA Session: packet length write=$writePktLen read=$readPktLen.")
        }
        sessionSynced = true
        log("DA Session: DA1 synchronization complete.")
        return true
    }

    /** Info storage dari DA1 (Tahap 3a): eMMC dulu, lalu UFS (spec sesi §3.2). */
    fun readStorageInfo(): DaSessionLogic.StorageInfo? {
        val emmcData = devctrlGet(DaSessionLogic.Cmd.GET_EMMC_INFO)
        val emmc = emmcData?.let { DaSessionLogic.parseEmmcInfo(it) }
        if (emmc != null) {
            storageInfo = emmc
            logStorage(emmc)
            return emmc
        }
        val ufsData = devctrlGet(DaSessionLogic.Cmd.GET_UFS_INFO)
        val ufs = ufsData?.let { DaSessionLogic.parseUfsInfo(it) }
        if (ufs != null) {
            storageInfo = ufs
            logStorage(ufs)
            return ufs
        }
        log("DA Session: storage info could not be read (eMMC & UFS failed to parse / rejected by DA).")
        return null
    }

    private fun logStorage(info: DaSessionLogic.StorageInfo) {
        log("Storage: ${info.kindLabel}, block ${info.blockSize} bytes, total ${info.totalSize} bytes.")
        info.sections.forEach { (label, size) -> log("  $label = $size bytes") }
        log("  CID = ${info.cidHex}, fwver = ${info.fwverHex}")
        if (info.kindLabel == "UFS") {
            log("  Note: LU order follows Penumbra; mtkclient reads it reversed (HOLE-4 of the session spec) — not yet verified on the P661N.")
        }
    }

    fun readExpireDate(): String? {
        val data = devctrlGet(DaSessionLogic.Cmd.GET_EXPIRE_DATE) ?: return null
        val hex = data.joinToString("") { "%02X".format(it) }
        log("DA Session: expire date (raw) = $hex")
        return hex
    }

    fun readDaVersion(): String? {
        val data = devctrlGet(DaSessionLogic.Cmd.GET_DA_VERSION) ?: return null
        val text = String(data, Charsets.UTF_8).trim()
        log("DA Session: DA version = $text")
        return text
    }

    // ---------- Tahap 3b: DA2 + PGPT + slot ----------

    /**
     * BOOT_TO DA2 (mesin sesi): kirim perintah, lalu param
     * AddressLengthParams 16 byte + data DA2 sebagai dua bagian
     * send_data; status yang diterima 0 atau SYNC_SIGNAL
     * (Penumbra boot_to: status_any!(0, SyncSignal)).
     *
     * v1.3.0 (audit byte sesi DA — divergensi TERBUKTI vs kedua
     * acuan): sesudah transfer data, kedua acuan membaca status
     * DUA kali — satu di dalam send_data, lalu satu bacaan
     * eksplisit status_any(0, SYNC_SIGNAL) (Penumbra boot_to;
     * mtkclient boot_to: status() lalu status() lagi menerima
     * 0x434E5953/0). v1.2.x hanya membaca satu: status kedua
     * tertinggal di buffer dan akan terbaca sebagai "status"
     * perintah berikutnya — akuntansi paket meleset satu paket
     * dari kedua acuan. Bacaan kedua kini dilakukan di sini.
     */
    fun bootToDa2(addr: Long, data: ByteArray): Boolean {
        if (!sendCmd(DaSessionLogic.Cmd.BOOT_TO, 30000)) {
            bootToRejected = true
            return false
        }
        val param = ByteArray(16)
        DaSessionLogic.putU64le(param, 0, addr)
        DaSessionLogic.putU64le(param, 8, data.size.toLong())
        if (!sendData(listOf(param, data), 60000)) {
            // v1.3.7: status penolakan disebut maknanya yang SUDAH
            // terbukti, bukan tebakan — DA_HASH_MISMATCH berarti
            // hash DA2 yang di-upload tidak cocok dengan hash DA2
            // yang disimpan DA1 yang sedang jalan (bedah berkas di
            // DaPatchLogic.stockDa2NoSig/da2UploadFor).
            if (lastSendStatus == 0xC0070004L) {
                log("DA Session: BOOT_TO rejected with DA_HASH_MISMATCH — the uploaded DA2 does not match the DA2 hash stored by the running DA1.")
            }
            log("DA Session: BOOT_TO DA2 failed in transfer/status.")
            bootToRejected = true
            return false
        }
        val tailStatus = readStatusPacket(60000)
        if (tailStatus != 0L && tailStatus != DaSessionLogic.SYNC_SIGNAL) {
            if (tailStatus == 0xC0070004L) {
                log("DA Session: BOOT_TO rejected with DA_HASH_MISMATCH — the uploaded DA2 does not match the DA2 hash stored by the running DA1.")
            }
            log("DA Session: BOOT_TO DA2 tail status ${statusText(tailStatus)} — DA2 considered not booted.")
            bootToRejected = true
            return false
        }
        // v1.3.8: nilai status ekor DICATAT nilainya (di v1.3.7
        // diterima diam-diam) — diskriminator bedah DA2: 0 berarti
        // DA2 diam sesudah boot; SYNC_SIGNAL berarti DA2 menutup
        // BOOT_TO dengan semantik sinkron (mtkclient boot_to
        // menerima persis dua nilai ini, xflash_lib.py:318).
        log("DA Session: BOOT_TO tail status = ${statusText(tailStatus)}.")
        da2Stage = true
        log("DA Session: DA2 uploaded (${data.size} bytes @0x%08X) and booted.".format(addr))
        val pktLen = devctrlGet(DaSessionLogic.Cmd.GET_PACKET_LENGTH)
        if (pktLen != null && pktLen.size >= 8) {
            writePktLen = DaSessionLogic.u32le(pktLen, 0).toInt().coerceIn(0x400, 0x100000)
            readPktLen = DaSessionLogic.u32le(pktLen, 4).toInt().coerceIn(0x400, 0x100000)
        }
        return true
    }

    // ---------- v1.4.2: probe read-only baru ----------

    private fun cmdForCode(code: Long): DaSessionLogic.Cmd? =
        DaSessionLogic.Cmd.values().firstOrNull { it.code == code }

    /**
     * v1.4.2 (item 1): CATA tahap DA1 sebagai perintah MAYOR
     * 0x00040009 — BUKAN sub-perintah DEVICE_CTRL. Audit penutup
     * STATUS.md: CATA terdaftar di tabel perintah statis DA1
     * sebagai command word penuh; handler @0x002026B4 membaca
     * SATU nilai selektor tetap 4 byte (0 = default DA
     * 0x0E8D2001), menulis status, lalu memicu baca tabel
     * partisi sisi storage. Framing mengikuti pola mayor yang
     * sudah terbukti di klien ini (perintah -> status, param ->
     * status, data -> status, pola UPLOAD/devctrl). Mengembalikan
     * nilai kategori (0x64 = GPT) atau null; status mentah
     * terakhir tetap tersampel di [lastSendStatus].
     */
    fun readPartitionTblCataMajor(): Long? {
        if (!sendData(listOf(DaSessionLogic.le32(ProbeV142Logic.CATA_MAJOR_CODE)))) {
            log("DA Session: major CATA 0x00040009 answered with status ${statusText(lastSendStatus)}.")
            return null
        }
        if (!sendData(listOf(DaSessionLogic.le32(ProbeV142Logic.CATA_SELECTOR_DEFAULT)))) {
            log("DA Session: major CATA — selector answered with status ${statusText(lastSendStatus)}.")
            return null
        }
        val data = readPacket() ?: run {
            log("DA Session: major CATA — category data could not be read.")
            return null
        }
        val status = readStatusPacket()
        lastSendStatus = status
        if (status != 0L) {
            log("DA Session: major CATA final status ${statusText(status)}.")
            return null
        }
        if (data.size < 4) return null
        val value = DaSessionLogic.u32le(data, 0)
        log("DA Session: major CATA (full command 0x00040009) = 0x%02X.".format(value))
        return value
    }

    /**
     * v1.4.2 (item 2): probe devinfo DA1 — devctrl GET berurutan
     * dari ProbeV142Logic.DA1_DEVINFO_STEPS, toleran per item:
     * kegagalan satu item dicatat statusnya dan probe LANJUT.
     * Tanpa perintah SET apa pun.
     */
    fun runDa1DevinfoProbe(): List<Pair<String, Boolean>> {
        val results = mutableListOf<Pair<String, Boolean>>()
        for (step in ProbeV142Logic.DA1_DEVINFO_STEPS) {
            val cmd = cmdForCode(step.code)
            if (cmd == null) {
                log("DA1 devinfo probe: ${step.label} is not in the allowlist — skipped.")
                results += step.label to false
                continue
            }
            val data = devctrlGet(cmd)
            if (data == null) {
                log("DA1 devinfo probe: ${step.label} failed/rejected (last status ${statusText(lastSendStatus)}) — continuing to the next item.")
                results += step.label to false
            } else {
                val preview = data.take(32).joinToString(" ") { "%02X".format(it) }
                log("DA1 devinfo probe: ${step.label} read ${data.size} bytes: $preview")
                results += step.label to true
            }
        }
        log("DA Session: ${ProbeV142Logic.devinfoSummary(results)}")
        return results
    }

    /**
     * v1.4.2 (item 3): set baca reinit tahap DA2 ala mtkclient
     * reinit (xflash_lib.py:1002-1024) — murni devctrl GET,
     * toleran per item, dijalankan handler 3b sesudah BOOT_TO
     * sebelum bacaan partisi. TANPA otentikasi SLA baru dan
     * TANPA probe sinkron (keduanya sudah divonis STATUS.md).
     */
    fun runDa2ReinitReads(): List<Pair<String, Boolean>> {
        val results = mutableListOf<Pair<String, Boolean>>()
        for (step in ProbeV142Logic.DA2_REINIT_STEPS) {
            val cmd = cmdForCode(step.code)
            if (cmd == null) {
                results += step.label to false
                continue
            }
            val data = devctrlGet(cmd)
            if (data == null) {
                log("DA2 reinit: ${step.label} failed/rejected (last status ${statusText(lastSendStatus)}) — tolerated, continuing.")
                results += step.label to false
            } else {
                val preview = data.take(32).joinToString(" ") { "%02X".format(it) }
                log("DA2 reinit: ${step.label} read ${data.size} bytes: $preview")
                results += step.label to true
            }
        }
        val ok = results.count { it.second }
        log("DA Session (DA2): reinit read set complete — $ok/${results.size} items read.")
        return results
    }

    /** Kategori tabel partisi: 0x64 = GPT, 0x65 = PMT. */
    fun readPartitionTblCata(): Long? {
        val data = devctrlGet(DaSessionLogic.Cmd.GET_PARTITION_TBL_CATA) ?: return null
        if (data.size < 4) return null
        return DaSessionLogic.u32le(data, 0)
    }

    /** Pola upload_data Penumbra: baca paket data sampai [size] byte, ack u32 0 per paket. */
    private fun uploadData(size: Long, sink: ByteArrayOutputStream): Boolean {
        var read = 0L
        val deadline = System.currentTimeMillis() + 120000
        while (read < size && System.currentTimeMillis() < deadline) {
            val chunk = readPacket((deadline - System.currentTimeMillis()).toInt().coerceAtLeast(1)) ?: return false
            if (chunk.isEmpty()) break
            sink.write(chunk)
            read += chunk.size
            if (!sendData(listOf(ByteArray(4)))) {
                log("DA Session: upload ack failed at byte $read.")
                return false
            }
        }
        return read >= size
    }

    /**
     * UPLOAD: baca partisi per nama (spec sesi §3.5). Mengembalikan
     * isi utuh partisi; untuk partisi besar ini memakan RAM sebesar
     * partisi — pemanggil membatasi ke partisi kecil (PGPT, misc,
     * nvram, nvdata).
     */
    fun uploadPartition(name: String): ByteArray? {
        if (!sendCmd(DaSessionLogic.Cmd.UPLOAD)) return null
        if (!sendData(listOf(name.toByteArray(Charsets.US_ASCII)))) return null
        val sizeData = readPacket() ?: run {
            log("DA Session: partition size of '$name' could not be read.")
            return null
        }
        val status = readStatusPacket()
        if (status != 0L) {
            log("DA Session: UPLOAD '$name' status ${statusText(status)}.")
            return null
        }
        if (sizeData.size < 8) {
            log("DA Session: size answer for '$name' too short.")
            return null
        }
        val size = DaSessionLogic.u64le(sizeData, 0)
        if (size < 0 || size > 512L * 1024 * 1024) {
            log("DA Session: size of '$name' implausible ($size) — cancelled.")
            return null
        }
        log("DA Session: reading '$name' ($size bytes)...")
        val sink = ByteArrayOutputStream()
        if (!uploadData(size, sink)) {
            log("DA Session: read of '$name' cut off at ${sink.size()}/$size bytes.")
            return null
        }
        log("DA Session: '$name' fully read (${sink.size()} bytes).")
        return sink.toByteArray()
    }

    /**
     * READ_DATA: baca flash per alamat (spec sesi §3.4) — cadangan
     * untuk membaca PGPT langsung dari awal section user.
     */
    fun readData(addr: Long, size: Long): ByteArray? {
        val info = storageInfo ?: run {
            log("DA Session: READ_DATA needs storage info first (storage type unknown yet).")
            return null
        }
        if (!sendCmd(DaSessionLogic.Cmd.READ_DATA)) return null
        val params = DaSessionLogic.buildFlashOpParams(info.storageTypeCode, info.userSectionCode, addr, size)
        if (!sendData(listOf(params))) return null
        val status = readStatusPacket()
        if (status != 0L) {
            log("DA Session: READ_DATA status ${statusText(status)}.")
            return null
        }
        val sink = ByteArrayOutputStream()
        if (!uploadData(size, sink)) return null
        return sink.toByteArray()
    }

    // ---------- v1.3.9: percakapan DA2 sesudah BOOT_TO ----------
    //
    // Bedah lengkap + sitasi di STATUS.md v1.3.9 dan di
    // DaSessionLogic (blok DA2_POST_BOOT_STEPS). Ringkasnya:
    // probe sinkronisasi v1.3.8 sudah divonis perangkat — DA2
    // menolak percakapan sinkron gaya DA1 (log 20261129-131527)
    // — jadi probe DICABUT. Alur kini urutan acuan murni:
    // status SLA -> (bila SLA aktif) otentikasi SLA -> packet
    // length -> bacaan partisi. Otentikasinya adalah jalur
    // dummy kedua acuan, karena kunci SLA untuk DA2 ini tidak
    // ada di acuan publik mana pun (pencarian modulus 46 kunci
    // mtkclient + kunci Penumbra di seluruh kontainer: nol).

    /**
     * Pembuka tahap DA2 kedua acuan: status SLA lewat devctrl
     * GET SLA_ENABLED_STATUS (0x040016) — mtkclient get_sla_status
     * (xflash_lib.py:638) adalah panggilan pertama sesudah
     * boot_to; Penumbra handle_sla (protocol.rs:845) membuka
     * dengan devctrl yang sama dan menoleransi kegagalannya.
     * Di sini pun kegagalan ditoleransi & dicatat netral: vonis
     * SLA tidak menghalangi bacaan partisi read-only.
     */
    fun readSlaEnabledStatus(): Long? {
        val data = devctrlGet(DaSessionLogic.Cmd.SLA_ENABLED_STATUS) ?: run {
            log("DA Session (DA2): SLA status could not be read (devctrl failed/rejected) — continuing without an SLA verdict.")
            return null
        }
        if (data.size < 4) {
            log("DA Session (DA2): SLA status answer too short (${data.size} bytes) — continuing without an SLA verdict.")
            return null
        }
        val value = DaSessionLogic.u32le(data, 0)
        log("DA Session (DA2): SLA_ENABLED_STATUS = $value (0 = SLA inactive in DA2).")
        return value
    }

    /**
     * v1.3.9 — Otentikasi SLA tahap DA2, jalur DUMMY kedua acuan.
     * Dipanggil handler 3b HANYA bila [readSlaEnabledStatus]
     * mengembalikan nilai bukan-nol (pola handle_sla mtkclient
     * xflash_lib.py:1040-1095 & Penumbra protocol.rs:845-897:
     * status tidak terbaca / nol = tidak ada otentikasi).
     * Kunci RSA yang modulusnya termuat di DA2 ini tidak ada di
     * acuan publik mana pun (bedah v1.3.9: 46 kunci mtkclient +
     * kunci Penumbra, dicari di seluruh kontainer — nol), jadi
     * kedua acuan mengambil jalur yang sama persis: tanda tangan
     * dummy 256 byte nol lewat devctrl SET_REMOTE_SEC_POLICY
     * (0x02000B) — mtkclient xflash_lib.py:1089-1095 ("Dummy
     * auth" + set_remote_sec_policy), Penumbra
     * protocol.rs:866-876 (dummy [0u8; 256]).
     * Hasilnya TIDAK menghentikan sesi (mtkclient pun lanjut ke
     * reinit sesudah handle_sla gugur): vonis akhirnya adalah
     * status bacaan partisi sesudah ini — tiga kombinasi
     * (diterima/ditolak x bacaan lolos/gugur) memvonis
     * UNSETTLED-3 dari satu run perangkat.
     */
    fun attemptDa2SlaDummyAuth(): DaSessionLogic.SlaAuthOutcome {
        log("DA Session (DA2): sending the reference dummy SLA authentication — SET_REMOTE_SEC_POLICY with a 256-byte zero signature (there is no SLA key for this DA in the public references).")
        val ok = devctrlSet(
            DaSessionLogic.Cmd.SET_REMOTE_SEC_POLICY,
            ByteArray(DaSessionLogic.SLA_DUMMY_SIGNATURE_SIZE),
        )
        val outcome = DaSessionLogic.slaAuthOutcome(ok, lastSendStatus)
        when (outcome) {
            DaSessionLogic.SlaAuthOutcome.ACCEPTED ->
                log("DA Session (DA2): dummy authentication PASSED — the device accepted SET_REMOTE_SEC_POLICY, status ${statusText(lastSendStatus)}.")
            DaSessionLogic.SlaAuthOutcome.REJECTED ->
                log("DA Session (DA2): dummy authentication answered with status ${statusText(lastSendStatus)} — continuing to the partition reads; the verdict is in the read statuses.")
            DaSessionLogic.SlaAuthOutcome.TRANSPORT_FAILED ->
                log("DA Session (DA2): dummy authentication status could not be read (transport) — continuing to the partition reads.")
        }
        return outcome
    }

    /**
     * GET_PACKET_LENGTH tahap DA2 (langkah reinit kedua acuan:
     * mtkclient reinit xflash_lib.py:1002; Penumbra upload_da
     * memanggil get_packet_length tepat sesudah handle_sla).
     * Nilai yang diterapkan dicatat; kegagalan ditoleransi —
     * packet length sesi DA1 dipertahankan dan dicatat juga.
     */
    fun refreshPacketLength(): Boolean {
        val pktLen = devctrlGet(DaSessionLogic.Cmd.GET_PACKET_LENGTH) ?: run {
            log("DA Session (DA2): DA2 GET_PACKET_LENGTH could not be read — DA1 session packet length kept (write=$writePktLen read=$readPktLen).")
            return false
        }
        if (pktLen.size < 8) {
            log("DA Session (DA2): DA2 GET_PACKET_LENGTH answer too short (${pktLen.size} bytes) — DA1 session packet length kept.")
            return false
        }
        writePktLen = DaSessionLogic.u32le(pktLen, 0).toInt().coerceIn(0x400, 0x100000)
        readPktLen = DaSessionLogic.u32le(pktLen, 4).toInt().coerceIn(0x400, 0x100000)
        log("DA Session (DA2): DA2 packet length write=$writePktLen read=$readPktLen.")
        return true
    }

    // ---------- v1.3.0: operasi TULIS DA (lapisan protokol) ----------
    //
    // Status: BUILT-UNPROVEN (perangkat) / PROVEN-OFFLINE (byte
    // stream vs fixture acuan, harness v130). SENGAJA belum ada
    // tombol UI yang memanggil dua metode ini di rilis v1.3.0 —
    // sesi DA2 (Tahap 3b) sendiri belum pernah berjalan di
    // perangkat; membuka tulis DA di atas sesi yang belum terbukti
    // melanggar disiplin gerbang proyek. Kedua metode menolak
    // jalan kecuali sesi ini sudah tersinkron DAN bootToDa2()
    // tuntas (gerbang tahap kedua acuan).

    /**
     * Jalan khusus perintah tulis: divalidasi ke
     * DaSessionLogic.validateWriteCommand (WRITE_DATA/FORMAT
     * saja) — TIDAK lewat sendCmd/allowlist umum, yang tetap
     * menolak opcode ini (pagar v1.0 utuh).
     */
    private fun sendWriteCmd(cmd: DaSessionLogic.WriteCmd, timeoutMs: Int = 30000): Boolean {
        if (!DaSessionLogic.validateWriteCommand(cmd.code)) {
            log("DA Session: write command 0x%06X REJECTED — not sent.".format(cmd.code))
            return false
        }
        return sendData(listOf(DaSessionLogic.le32(cmd.code)), timeoutMs)
    }

    private fun writeGateOrLog(op: String): Boolean {
        if (!sessionSynced || !da2Stage) {
            log("DA Session: $op REJECTED — a DA write command is only valid after the session is synced AND DA2 is booted in this session (current stage: synced=$sessionSynced, da2=$da2Stage).")
            return false
        }
        val info = storageInfo
        if (info == null) {
            log("DA Session: $op REJECTED — this session's storage info has not been read yet.")
            return false
        }
        return true
    }

    /**
     * WRITE_DATA (0x010004): tulis flash per alamat di section
     * user. Alur persis kedua acuan (mtkclient cmd_write_data +
     * writeflash; Penumbra write_flash + download_data): perintah
     * -> status, FlashOpParams 56 byte -> status, lalu per potongan
     * sebesar writePktLen: tiga paket {u32 0, u32 checksum aditif
     * 16-bit, data} -> satu status; potongan terakhir di-nol-kan
     * sampai kelipatan 512 (mtkclient); satu status akhir.
     * Trailer devctrl CC_OPTIONAL_DOWNLOAD_ACT ala mtkclient
     * TIDAK dikirim (Penumbra tidak mengirimnya; kebutuhan DA ini
     * UNSETTLED — tercatat di STATUS.md).
     */
    fun writeData(addr: Long, data: ByteArray): Boolean {
        if (!writeGateOrLog("WRITE_DATA")) return false
        val info = storageInfo!!
        if (addr < 0 || data.isEmpty()) {
            log("DA Session: WRITE_DATA REJECTED — invalid address/data.")
            return false
        }
        if (!sendWriteCmd(DaSessionLogic.WriteCmd.WRITE_DATA)) return false
        val params = DaSessionLogic.buildFlashOpParams(info.storageTypeCode, info.userSectionCode, addr, data.size.toLong())
        if (!sendData(listOf(params))) {
            log("DA Session: WRITE_DATA parameters rejected by DA.")
            return false
        }
        var pos = 0
        while (pos < data.size) {
            val end = minOf(data.size, pos + writePktLen)
            var chunk = data.copyOfRange(pos, end)
            if (end == data.size && chunk.size % 512 != 0) {
                chunk = chunk.copyOf(((chunk.size + 511) / 512) * 512)
            }
            if (!sendData(DaSessionLogic.buildWriteChunkParts(chunk), 60000)) {
                log("DA Session: WRITE_DATA failed at chunk byte $pos/${data.size}.")
                return false
            }
            pos = end
        }
        val finalStatus = readStatusPacket(60000)
        if (finalStatus != 0L) {
            log("DA Session: WRITE_DATA final status ${statusText(finalStatus)}.")
            return false
        }
        log("DA Session: WRITE_DATA complete (${data.size} bytes @0x%08X, user section).".format(addr))
        return true
    }

    /**
     * FORMAT (0x010003): hapus rentang [addr, addr+length) di
     * section user. Alur mtkclient formatflash: perintah ->
     * status, FlashOpParams 56 byte -> status, lalu loop progres:
     * status PROGRESS_TICK (0x40040004) diikuti satu paket status
     * berisi nilai jeda (ms) dan ack host u32 0, sampai
     * PROGRESS_DONE (0x40040005). UNSETTLED: Penumbra membaca
     * paket sesudah tick sebagai PERSEN, mtkclient sebagai jeda
     * ms — keduanya meng-ack dengan u32 0 yang sama, dan nilai
     * itu di sini hanya dicatat, tidak dipakai untuk keputusan;
     * yang memutuskan selesai/gagal hanya kode progresnya.
     */
    fun formatFlash(addr: Long, length: Long): Boolean {
        if (!writeGateOrLog("FORMAT")) return false
        val info = storageInfo!!
        if (addr < 0 || length <= 0) {
            log("DA Session: FORMAT REJECTED — invalid address/length.")
            return false
        }
        if (!sendWriteCmd(DaSessionLogic.WriteCmd.FORMAT)) return false
        val params = DaSessionLogic.buildFlashOpParams(info.storageTypeCode, info.userSectionCode, addr, length)
        if (!sendData(listOf(params))) {
            log("DA Session: FORMAT parameters rejected by DA.")
            return false
        }
        val deadline = System.currentTimeMillis() + 300000
        while (System.currentTimeMillis() < deadline) {
            val status = readStatusPacket((deadline - System.currentTimeMillis()).toInt().coerceAtLeast(1))
            when (status) {
                0x40040005L -> {
                    log("DA Session: FORMAT complete (0x%08X + %d bytes, user section).".format(addr, length))
                    return true
                }
                0x40040004L -> {
                    val tickValue = readStatusPacket((deadline - System.currentTimeMillis()).toInt().coerceAtLeast(1))
                    log("DA Session: FORMAT progress (raw tick value=$tickValue — ms/percent interpretation UNSETTLED between references).")
                    if (!writePacket(DaSessionLogic.le32(0))) {
                        log("DA Session: FORMAT progress ack failed to write.")
                        return false
                    }
                }
                else -> {
                    log("DA Session: FORMAT stopped with status ${statusText(status)}.")
                    return false
                }
            }
        }
        log("DA Session: FORMAT exceeded the 300-second time limit.")
        return false
    }

    private fun bulkEndpoint(iface: UsbInterface, direction: Int): UsbEndpoint? {
        for (i in 0 until iface.endpointCount) {
            val ep = iface.getEndpoint(i)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == direction) return ep
        }
        return null
    }
}
