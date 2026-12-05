package com.khajat.p661nrescue.usb

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import kotlinx.coroutines.delay

/**
 * Mesin burst "FASTBOOT" untuk preloader MediaTek.
 *
 * Preloader MTK membuka jendela USB singkat di setiap awal boot. Kalau dalam
 * jendela itu dia menerima string ASCII "FASTBOOT", boot dialihkan ke mode
 * fastboot alih-alih boot normal. Pada HP yang bootloop, jendela ini muncul
 * berulang di setiap siklus — jadi strategi alat ini adalah menembak string
 * itu berulang-ulang (burst) sampai satu tembakan mendarat tepat waktu.
 *
 * Port preloader adalah serial CDC ACM. Mengikuti implementasi referensi
 * sumber-terbuka ardiandideyashidiq/force-fastboot-android (mekanisme dari
 * R0rt1z2, GPL-3.0), sebelum burst port disiapkan dulu dengan benar:
 * interface komunikasi CDC diklaim, SET_LINE_CODING 115200 8N1 dikirim,
 * lalu SET_CONTROL_LINE_STATE menaikkan DTR — sebagian port ACM baru mau
 * mengalirkan data setelah urutan itu. Tembakan berjalan tiap 50 ms.
 * Bila interface CDC tidak ditemukan, perilaku lama (burst ke endpoint
 * bulk OUT mentah + DTR usaha-terbaik) tetap dipakai sebagai fallback.
 *
 * Fungsi ini hanya MENULIS string itu. Keberhasilan tidak diputuskan di sini,
 * melainkan dari perangkat yang muncul kembali sebagai perangkat fastboot.
 *
 * v1.4.1: di awal burst, pada interface pertama yang berhasil diklaim &
 * disiapkan, dilakukan SATU percobaan switch terstruktur (AupSwitchLogic,
 * dari bedah CMD_BootAsFASTBOOT di rea-cases/aup-v165): berburu banner
 * "READY" di endpoint IN, dan HANYA bila tertangkap, kirim urutan switch
 * lengkapnya sekali. Bila READY tidak tertangkap atau satu tulisan gagal,
 * burst lama di bawah berjalan persis seperti sebelumnya untuk sisa sesi.
 * Sukses percobaan itu dipetakan ke Result.DeviceGone — vonis akhirnya
 * tetap re-enumerasi fastboot + getvar di ForceScreen, bukan terkirimnya
 * urutan.
 *
 * v1.4.3 (Switch READY v2, SwitchReadyV2Logic): percobaan switch
 * tidak lagi sekali per burst() — ia boleh SATU kali per interface
 * yang diklaim di burst() ini (burst baru = siklus baru = daftar
 * direset), dengan jendela berburu ADAPTIF (tumbuh per percobaan,
 * dibatasi). Gerbang mutlak tetap: urutan hanya jalan bila READY
 * tertangkap di percobaan itu; fallback burst lama tetap persis
 * berjalan sesudah percobaan yang gagal.
 */
class PreloaderBurst(
    private val log: (String) -> Unit,
) {
    sealed interface Result {
        /** Burst berhenti karena perangkat lepas dari USB (indikasi kuat ia me-reboot dirinya). */
        data class DeviceGone(val sentCount: Int) : Result
        /** Burst dihentikan dari luar (tombol berhenti / sesi selesai). */
        data class Cancelled(val sentCount: Int) : Result
        /** Tidak ada interface yang bisa ditulisi. */
        data class NoWritableInterface(val reason: String) : Result
    }

    suspend fun burst(
        connection: UsbDeviceConnection,
        device: UsbDevice,
        shouldContinue: () -> Boolean,
    ): Result {
        val candidates = writableInterfaces(device)
        if (candidates.isEmpty()) {
            return Result.NoWritableInterface("Tidak ada endpoint bulk OUT di perangkat ini.")
        }
        log("Interface kandidat untuk burst: ${candidates.size}")

        // Potret deskriptor untuk pemilihan CDC secara murni (CdcAcm).
        val descs = (0 until device.interfaceCount).map { i ->
            val iface = device.getInterface(i)
            CdcAcm.IfaceDesc(
                id = iface.id,
                interfaceClass = iface.interfaceClass,
                interfaceSubclass = iface.interfaceSubclass,
                interfaceProtocol = iface.interfaceProtocol,
                hasBulkOut = bulkEndpoint(iface, UsbConstants.USB_DIR_OUT) != null,
                hasBulkIn = bulkEndpoint(iface, UsbConstants.USB_DIR_IN) != null,
            )
        }
        val commDesc = CdcAcm.selectCommInterface(descs)
        val cdcDataId = CdcAcm.selectDataInterface(descs)
            ?.takeIf { it.interfaceClass == CdcAcm.CLASS_CDC_DATA }?.id

        var sent = 0
        val payload = "FASTBOOT".toByteArray(Charsets.US_ASCII)
        // v1.4.3 (Switch READY v2): daftar interface yang sudah
        // dicoba switch-nya di burst() ini — percobaan boleh satu
        // kali PER INTERFACE (keputusan SwitchReadyV2Logic.
        // shouldAttemptOnInterface); burst() baru mereset daftar
        // ini, jadi tiap siklus preloader dapat percobaannya lagi.
        // (v1.4.1: maksimal sekali per burst(), interface pertama.)
        val switchAttemptedIfaces = mutableSetOf<Int>()

        // v1.4.0: ROTASI INTERFACE round-robin (ForceFastbootLogic.
        // burstAction). Dulu burst menempel di interface PERTAMA yang
        // bisa diklaim sampai perangkat lepas / sesi habis — interface
        // yang menulis OK tapi tidak didengar preloader membuang
        // seluruh sesi. Kini tiap interface dapat irisan
        // BURST_SLICE_MS, lalu burst pindah ke kandidat berikutnya
        // dan berputar lagi dari pertama selama shouldContinue().
        // Kegagalan beruntun >= FAILURE_THRESHOLD hanya jadi vonis
        // DEVICE_GONE di interface TERAKHIR; di interface lain ia
        // berarti pindah (bisa jadi interface-nya yang mati).
        var round = 0
        roundRobin@ while (shouldContinue()) {
            val pos = round % candidates.size
            val isLastInterface = pos == candidates.size - 1
            round++
            val iface = candidates[pos]
            if (!connection.claimInterface(iface, true)) {
                log("Gagal klaim interface ${iface.id}, coba berikutnya.")
                delay(CdcAcm.BURST_INTERVAL_MS)
                continue@roundRobin
            }
            // Siapkan port: jalur CDC ACM penuh bila interface ini adalah
            // data CDC dan ada interface komunikasinya; selain itu fallback
            // DTR usaha-terbaik seperti versi sebelumnya.
            var claimedComm: UsbInterface? = null
            if (cdcDataId != null && iface.id == cdcDataId && commDesc != null) {
                claimedComm = prepareCdcPort(connection, device, commDesc.id)
            }
            if (claimedComm == null) {
                setDtrBestEffort(connection, device)
            }
            val outEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_OUT)
            if (outEndpoint == null) {
                claimedComm?.let { connection.releaseInterface(it) }
                connection.releaseInterface(iface)
                continue@roundRobin
            }
            // v1.4.0: bersihkan halt endpoint SEBELUM burst di
            // interface ini (best-effort, pola FastbootClient.
            // resetEndpointsAfterForceFastboot) — endpoint yang
            // stall dari siklus bootloop sebelumnya membuat semua
            // tulisan gagal diam-diam.
            clearEndpointHalts(
                connection,
                outEndpoint,
                bulkEndpoint(iface, UsbConstants.USB_DIR_IN),
            )
            log("Burst dimulai di interface ${iface.id} (endpoint 0x${Integer.toHexString(outEndpoint.address)}).")

            // v1.4.3 (Switch READY v2): percobaan switch READY
            // SATU kali di interface ini (bila interface ini belum
            // dicoba di burst ini), sebelum burst buta berjalan di
            // irisan ini. Sukses = perangkat diharapkan lepas
            // menuju fastboot (Result.DeviceGone, semantik yang
            // sama dengan burst yang berhenti dijawab). Gagal /
            // READY tidak ada = null, burst lama lanjut untuk
            // sisa irisan & interface berikutnya dapat giliran
            // percobaannya sendiri.
            if (SwitchReadyV2Logic.shouldAttemptOnInterface(switchAttemptedIfaces, iface.id)) {
                val attemptIndex = SwitchReadyV2Logic.nextAttemptIndex(switchAttemptedIfaces)
                switchAttemptedIfaces.add(iface.id)
                val inEndpoint = bulkEndpoint(iface, UsbConstants.USB_DIR_IN)
                if (inEndpoint == null) {
                    log("Switch READY: tidak ada endpoint IN di interface ini; lewati, lanjut burst.")
                } else {
                    val aupWrites = tryAupSwitch(connection, outEndpoint, inEndpoint, shouldContinue, attemptIndex)
                    if (aupWrites != null) {
                        claimedComm?.let { connection.releaseInterface(it) }
                        connection.releaseInterface(iface)
                        return Result.DeviceGone(aupWrites)
                    }
                }
            }

            val ifaceStartMs = System.currentTimeMillis()
            var consecutiveFailures = 0
            var action = ForceFastbootLogic.BurstAction.CONTINUE
            while (shouldContinue()) {
                val written = connection.bulkTransfer(outEndpoint, payload, payload.size, 120)
                // v1.3.0 (audit H-4): tulisan SEBAGIAN (>= 0 tapi kurang
                // dari 8 byte) dulu dihitung sebagai tembakan penuh —
                // string "FASTBOOT" yang terpotong tidak membuka
                // jendela fastboot apa pun. Hanya tulisan utuh yang
                // dihitung terkirim; sebagian = gagal.
                if (written == payload.size) {
                    sent++
                    consecutiveFailures = 0
                    if (sent % 25 == 0) log("FASTBOOT terkirim x$sent ...")
                } else {
                    consecutiveFailures++
                }
                action = ForceFastbootLogic.burstAction(
                    System.currentTimeMillis() - ifaceStartMs,
                    consecutiveFailures,
                    isLastInterface,
                )
                if (action != ForceFastbootLogic.BurstAction.CONTINUE) break
                delay(CdcAcm.BURST_INTERVAL_MS)
            }
            claimedComm?.let { connection.releaseInterface(it) }
            connection.releaseInterface(iface)
            when {
                !shouldContinue() -> break@roundRobin
                action == ForceFastbootLogic.BurstAction.DEVICE_GONE -> {
                    // Perangkat berhenti menjawab di interface terakhir:
                    // hampir pasti ia sudah lepas dari mode preloader
                    // (reboot menuju fastboot atau siklus berikut).
                    return Result.DeviceGone(sent)
                }
                action == ForceFastbootLogic.BurstAction.NEXT_INTERFACE ->
                    log("Burst pindah interface (rotasi; tembakan sejauh ini $sent).")
            }
        }
        return Result.Cancelled(sent)
    }

    /**
     * v1.4.1 (v2 di v1.4.3): satu percobaan urutan switch
     * terstruktur (AupSwitchLogic.sequence()) di satu interface.
     * Mengembalikan jumlah tulisan
     * utuh bila SELURUH urutan terkirim, atau null bila percobaan
     * tidak berlaku / gagal di tengah (pemanggil lalu menjalankan
     * burst lama). Langkah ReadResponse best-effort: byte yang
     * datang dicatat hex-nya, kosong pun tidak menggagalkan.
     * Langkah Write WAJIB utuh — tulisan sebagian membatalkan
     * urutan, karena payload terpotong bukan perintah apa pun.
     */
    private fun tryAupSwitch(
        connection: UsbDeviceConnection,
        outEndpoint: UsbEndpoint,
        inEndpoint: UsbEndpoint,
        shouldContinue: () -> Boolean,
        attemptIndex: Int = 0,
    ): Int? {
        // (a) Berburu banner READY dalam jendela ADAPTIF v1.4.3
        // (SwitchReadyV2Logic.huntWindowMs: basis
        // AupSwitchLogic.READY_WINDOW_MS, tumbuh per percobaan,
        // dibatasi), potongan kecil — banner boleh terpotong di
        // tengah antar-baca (ReadyScanner membawa ekornya).
        // Timing tertangkapnya READY dicatat dalam ms.
        val scanner = AupSwitchLogic.ReadyScanner()
        val huntWindowMs = maxOf(AupSwitchLogic.READY_WINDOW_MS, SwitchReadyV2Logic.huntWindowMs(attemptIndex))
        val huntStartMs = System.currentTimeMillis()
        val huntDeadline = huntStartMs + huntWindowMs
        val chunk = ByteArray(512)
        while (shouldContinue() && System.currentTimeMillis() < huntDeadline && !scanner.found) {
            val n = try {
                connection.bulkTransfer(
                    inEndpoint, chunk, chunk.size,
                    AupSwitchLogic.READ_CHUNK_TIMEOUT_MS.toInt(),
                )
            } catch (_: Exception) {
                -1
            }
            if (n > 0) scanner.feed(chunk, n)
        }
        val huntElapsedMs = System.currentTimeMillis() - huntStartMs
        log(
            "Switch READY: ${scanner.totalBytes} byte terlihat dalam jendela ${huntWindowMs} ms (percobaan interface ke-${attemptIndex + 1}); " +
                if (scanner.found) "READY tertangkap pada +${huntElapsedMs} ms." else "READY tidak tertangkap."
        )
        // (b) Urutan HANYA jalan di cabang READY tertangkap.
        if (!scanner.found) return null

        var writes = 0
        for (step in AupSwitchLogic.sequence()) {
            if (!shouldContinue()) return null
            when (step) {
                is AupSwitchLogic.Step.Write -> {
                    val written = try {
                        connection.bulkTransfer(outEndpoint, step.data, step.data.size, 500)
                    } catch (_: Exception) {
                        -1
                    }
                    if (written != step.data.size) {
                        log("Switch READY: langkah ${step.label} tertulis $written/${step.data.size} — urutan dibatalkan, lanjut burst.")
                        return null
                    }
                    writes++
                    log("Switch READY: ${step.label} terkirim.")
                }
                is AupSwitchLogic.Step.ReadResponse -> {
                    val resp = readSwitchResponse(connection, inEndpoint, step)
                    log(
                        if (resp.isEmpty()) "Switch READY: respons kosong."
                        else "Switch READY: respons ${resp.size} byte: ${toHex(resp)}"
                    )
                }
            }
        }
        // (c) Semua tulisan utuh: perangkat diharapkan lepas
        // menuju fastboot; vonis tetap di re-enumerasi + getvar.
        log("Switch READY: urutan switch lengkap terkirim ($writes tulisan).")
        return writes
    }

    /** Baca respons switch sampai maxBytes atau timeout total
     *  langkah habis (potongan pendek, best-effort). */
    private fun readSwitchResponse(
        connection: UsbDeviceConnection,
        inEndpoint: UsbEndpoint,
        step: AupSwitchLogic.Step.ReadResponse,
    ): ByteArray {
        val collected = mutableListOf<Byte>()
        val deadline = System.currentTimeMillis() + step.timeoutMs
        val tmp = ByteArray(step.maxBytes)
        while (collected.size < step.maxBytes && System.currentTimeMillis() < deadline) {
            val want = minOf(step.maxBytes - collected.size, tmp.size)
            val n = try {
                connection.bulkTransfer(
                    inEndpoint, tmp, want,
                    AupSwitchLogic.READ_CHUNK_TIMEOUT_MS.toInt(),
                )
            } catch (_: Exception) {
                -1
            }
            if (n > 0) for (i in 0 until n) collected.add(tmp[i])
        }
        return ByteArray(collected.size) { collected[it] }
    }

    private fun toHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    /**
     * v1.4.0: CLEAR_FEATURE(ENDPOINT_HALT) best-effort ke endpoint
     * OUT dan IN interface yang akan di-burst — bmRequestType 0x02
     * (standard, recipient endpoint), bRequest 0x01, wValue 0,
     * wIndex = alamat endpoint; persis pola FastbootClient.
     * resetEndpointsAfterForceFastboot. Kegagalan dicatat lalu
     * diabaikan: pembersihan ini tidak pernah menggagalkan burst.
     */
    private fun clearEndpointHalts(
        connection: UsbDeviceConnection,
        outEndpoint: UsbEndpoint,
        inEndpoint: UsbEndpoint?,
    ) {
        for (ep in listOfNotNull(outEndpoint, inEndpoint)) {
            try {
                val r = connection.controlTransfer(0x02, 0x01, 0, ep.address, null, 0, 1000)
                log("Burst: CLEAR_FEATURE(ENDPOINT_HALT) 0x${Integer.toHexString(ep.address)} -> $r.")
            } catch (e: Exception) {
                log("Burst: CLEAR_FEATURE 0x${Integer.toHexString(ep.address)} dilewati (${e.message}).")
            }
        }
    }

    /**
     * Persiapan port CDC ACM mengikuti referensi: klaim interface
     * komunikasi, kirim SET_LINE_CODING 115200 8N1, lalu
     * SET_CONTROL_LINE_STATE dengan DTR aktif. Mengembalikan interface
     * komunikasi yang berhasil diklaim (untuk dilepas nanti), atau null
     * bila jalur CDC tidak bisa dipakai — pemanggil lalu jatuh ke
     * fallback. Kegagalan di sini tidak pernah menggagalkan burst.
     */
    private fun prepareCdcPort(
        connection: UsbDeviceConnection,
        device: UsbDevice,
        commId: Int,
    ): UsbInterface? {
        val comm = (0 until device.interfaceCount)
            .map { device.getInterface(it) }
            .firstOrNull { it.id == commId }
            ?: return null
        try {
            if (!connection.claimInterface(comm, true)) {
                log("Interface komunikasi CDC ${comm.id} tidak bisa diklaim; pakai jalur fallback.")
                return null
            }
            val coding = CdcAcm.lineCoding1152008N1()
            val lc = connection.controlTransfer(
                CdcAcm.REQUEST_TYPE_CLASS_INTERFACE,
                CdcAcm.REQUEST_SET_LINE_CODING,
                0,
                comm.id,
                coding,
                coding.size,
                500,
            )
            if (lc >= 0) {
                log("CDC ACM: line coding 115200 8N1 terpasang di interface ${comm.id}.")
            } else {
                log("CDC ACM: SET_LINE_CODING dijawab $lc (diabaikan, burst tetap jalan).")
            }
            val cls = connection.controlTransfer(
                CdcAcm.REQUEST_TYPE_CLASS_INTERFACE,
                CdcAcm.REQUEST_SET_CONTROL_LINE_STATE,
                CdcAcm.CONTROL_DTR,
                comm.id,
                null,
                0,
                500,
            )
            if (cls >= 0) log("CDC ACM: DTR aktif.")
            return comm
        } catch (e: Exception) {
            log("CDC ACM: persiapan port gagal (${e.message}); pakai jalur fallback.")
            try {
                connection.releaseInterface(comm)
            } catch (_: Exception) {
            }
            return null
        }
    }

    /** Interface yang punya endpoint bulk OUT: data CDC paling depan, lalu vendor, lalu sisanya. */
    private fun writableInterfaces(device: UsbDevice): List<UsbInterface> {
        val all = (0 until device.interfaceCount).map { device.getInterface(it) }
        val writable = all.filter { bulkEndpoint(it, UsbConstants.USB_DIR_OUT) != null }
        val descs = writable.map { iface ->
            CdcAcm.IfaceDesc(
                id = iface.id,
                interfaceClass = iface.interfaceClass,
                interfaceSubclass = iface.interfaceSubclass,
                interfaceProtocol = iface.interfaceProtocol,
                hasBulkOut = true,
                hasBulkIn = bulkEndpoint(iface, UsbConstants.USB_DIR_IN) != null,
            )
        }
        val preferred = CdcAcm.selectDataInterface(descs)
        return writable.sortedByDescending { iface ->
            when {
                preferred != null && iface.id == preferred.id -> 3
                iface.interfaceClass == UsbConstants.USB_CLASS_CDC_DATA -> 2
                iface.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC -> 1
                else -> 0
            }
        }
    }

    private fun bulkEndpoint(iface: UsbInterface, direction: Int): UsbEndpoint? {
        for (i in 0 until iface.endpointCount) {
            val ep = iface.getEndpoint(i)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == direction) return ep
        }
        return null
    }

    /**
     * Sebagian interface CDC-ACM baru mau mengalirkan data setelah DTR dinaikkan.
     * Ini usaha terbaik saja — kegagalannya tidak menggagalkan burst.
     * Dipakai sebagai fallback bila jalur CDC penuh tidak tersedia.
     */
    private fun setDtrBestEffort(connection: UsbDeviceConnection, device: UsbDevice) {
        try {
            val comm = (0 until device.interfaceCount)
                .map { device.getInterface(it) }
                .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_COMM }
                ?: return
            // SET_CONTROL_LINE_STATE (0x22), DTR=1, requestType kelas-interface.
            connection.controlTransfer(0x21, 0x22, 0x0001, comm.id, null, 0, 100)
        } catch (_: Exception) {
            // abaikan
        }
    }
}
