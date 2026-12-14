package com.khajat.p661nrescue.usb

/**
 * Logika murni CDC ACM untuk jalur Force Fastboot (burst "FASTBOOT" ke port
 * serial preloader MediaTek). File ini sengaja bebas dari dependensi Android
 * supaya bisa diuji offline di JVM.
 *
 * Kredit & lisensi: mekanisme force-fastboot — mengirim string "FASTBOOT"
 * ke port serial CDC ACM preloader sampai perangkat beralih ke fastboot —
 * berasal dari R0rt1z2. Penanganan serial di sini ditulis mengikuti perilaku
 * implementasi referensi sumber-terbuka
 * https://github.com/ardiandideyashidiq/force-fastboot-android (GPL-3.0):
 * port dibuka sebagai CDC ACM, line coding diset 115200 8N1 lewat
 * SET_LINE_CODING, DTR dinaikkan lewat SET_CONTROL_LINE_STATE, dan string
 * ditembak tiap 50 ms. Kode ini adalah tulisan sendiri yang mengikuti
 * perilaku tersebut, bukan salinan file referensi.
 */
object CdcAcm {
    // --- Permintaan kontrol kelas CDC (USB CDC spec, PSTN subclass) ---
    /** bRequest SET_LINE_CODING: mengirim 7 byte format line coding. */
    const val REQUEST_SET_LINE_CODING = 0x20

    /** bRequest SET_CONTROL_LINE_STATE: wValue bit0 = DTR, bit1 = RTS. */
    const val REQUEST_SET_CONTROL_LINE_STATE = 0x22

    /** bmRequestType untuk permintaan kelas yang ditujukan ke interface. */
    const val REQUEST_TYPE_CLASS_INTERFACE = 0x21

    const val CONTROL_DTR = 0x01
    const val CONTROL_RTS = 0x02

    /** Jeda antar tembakan "FASTBOOT" — sama dengan referensi (50 ms). */
    const val BURST_INTERVAL_MS = 50L

    // --- Kelas interface USB (nilai sama dengan UsbConstants) ---
    const val CLASS_COMM = 0x02
    const val CLASS_CDC_DATA = 0x0A
    const val CLASS_VENDOR_SPEC = 0xFF

    /** Subkelas ACM pada interface komunikasi CDC. */
    const val SUBCLASS_ACM = 0x02

    /**
     * Potret satu interface USB, cukup untuk keputusan pemilihan secara
     * murni (tanpa objek Android) sehingga bisa diuji dengan data sintetis.
     */
    data class IfaceDesc(
        val id: Int,
        val interfaceClass: Int,
        val interfaceSubclass: Int,
        val interfaceProtocol: Int,
        val hasBulkOut: Boolean,
        val hasBulkIn: Boolean,
    )

    /**
     * Paket SET_LINE_CODING 7 byte: dwDTERate (little-endian), bCharFormat
     * (0 = 1 stop bit), bParityType (0 = none), bDataBits.
     * Untuk 115200 8N1 hasilnya: 00 C2 01 00 00 00 08.
     */
    fun buildLineCoding(baudRate: Int, dataBits: Int = 8, stopBits: Int = 0, parity: Int = 0): ByteArray =
        byteArrayOf(
            (baudRate and 0xFF).toByte(),
            ((baudRate shr 8) and 0xFF).toByte(),
            ((baudRate shr 16) and 0xFF).toByte(),
            ((baudRate shr 24) and 0xFF).toByte(),
            stopBits.toByte(),
            parity.toByte(),
            dataBits.toByte(),
        )

    /** Line coding standar preloader MTK: 115200 baud, 8 data bit, tanpa paritas, 1 stop bit. */
    fun lineCoding1152008N1(): ByteArray = buildLineCoding(115200, 8, 0, 0)

    /**
     * Interface komunikasi CDC (kelas COMM), lebih memilih subkelas ACM.
     * Null bila perangkat tidak mengekspos interface komunikasi sama sekali.
     */
    fun selectCommInterface(descs: List<IfaceDesc>): IfaceDesc? {
        val comm = descs.filter { it.interfaceClass == CLASS_COMM }
        return comm.firstOrNull { it.interfaceSubclass == SUBCLASS_ACM } ?: comm.firstOrNull()
    }

    /**
     * Interface data untuk burst: yang punya endpoint bulk OUT, dengan
     * urutan pilihan kelas data CDC dulu, lalu vendor-specific, lalu apa
     * pun yang bisa ditulisi. Null bila tidak ada yang bisa ditulisi.
     */
    fun selectDataInterface(descs: List<IfaceDesc>): IfaceDesc? {
        val writable = descs.filter { it.hasBulkOut }
        if (writable.isEmpty()) return null
        return writable.firstOrNull { it.interfaceClass == CLASS_CDC_DATA }
            ?: writable.firstOrNull { it.interfaceClass == CLASS_VENDOR_SPEC }
            ?: writable.first()
    }
}
