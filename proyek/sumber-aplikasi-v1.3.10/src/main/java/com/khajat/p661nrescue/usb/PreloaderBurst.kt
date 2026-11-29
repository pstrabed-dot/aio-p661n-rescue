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
        var consecutiveFailures = 0
        val payload = "FASTBOOT".toByteArray(Charsets.US_ASCII)

        outer@ for (iface in candidates) {
            if (!connection.claimInterface(iface, true)) {
                log("Gagal klaim interface ${iface.id}, coba berikutnya.")
                continue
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
                continue
            }
            log("Burst dimulai di interface ${iface.id} (endpoint 0x${Integer.toHexString(outEndpoint.address)}).")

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
                    if (consecutiveFailures >= 6) {
                        // Perangkat berhenti menjawab: hampir pasti ia sudah lepas
                        // dari mode preloader (reboot menuju fastboot atau siklus berikut).
                        claimedComm?.let { connection.releaseInterface(it) }
                        connection.releaseInterface(iface)
                        return Result.DeviceGone(sent)
                    }
                }
                delay(CdcAcm.BURST_INTERVAL_MS)
            }
            claimedComm?.let { connection.releaseInterface(it) }
            connection.releaseInterface(iface)
            break@outer
        }
        return Result.Cancelled(sent)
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
