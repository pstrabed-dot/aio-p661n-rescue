package com.khajat.p661nrescue.usb

/**
 * Antrian byte penerima persisten (v1.2.2, bedah JUMP_DA J3) —
 * logika murni tanpa dependensi Android, teruji offline.
 *
 * Menggantikan pola lama BromClient.read() yang membaca ke
 * scratch 4096 byte lalu MEMBUANG kelebihan byte dari transfer
 * itu: status ekor JUMP_DA dan byte sinkron DA (0xC0) bisa ikut
 * terbuang/tertinggal tanpa jejak (bedah §3). Dengan FIFO ini,
 * satu-satunya penarik bulkTransfer memasukkan SEMUA byte ke
 * antrian dan read(n) melayani tepat n byte dari antrian — tidak
 * ada byte yang hilang di antara dua bacaan logis.
 *
 * [take] yang gagal (byte kurang) TIDAK mengonsumsi apa pun:
 * byte parsial tetap antre untuk bacaan berikutnya.
 */
class RxFifo {
    private val queue = ArrayDeque<Byte>()

    /** Jumlah byte yang sedang antre. */
    val size: Int get() = queue.size

    /** Masukkan byte ke ekor antrian. */
    fun offer(data: ByteArray, offset: Int = 0, length: Int = data.size - offset) {
        require(offset >= 0 && length >= 0 && offset + length <= data.size) {
            "offer di luar batas: offset=$offset length=$length size=${data.size}"
        }
        for (i in offset until offset + length) queue.addLast(data[i])
    }

    /**
     * Ambil tepat [count] byte dari kepala antrian. Null bila
     * byte yang antre kurang dari [count] — dalam hal itu antrian
     * TIDAK berubah sama sekali (tanpa konsumsi parsial).
     */
    fun take(count: Int): ByteArray? {
        if (count < 0) return null
        if (queue.size < count) return null
        val out = ByteArray(count)
        for (i in 0 until count) out[i] = queue.removeFirst()
        return out
    }

    /** Salinan isi antrian saat ini TANPA mengonsumsi. */
    fun snapshot(): ByteArray = queue.toByteArray()

    /** Ambil SEMUA byte yang antre dan kosongkan antrian. */
    fun drain(): ByteArray {
        val out = queue.toByteArray()
        queue.clear()
        return out
    }

    /** Buang semua byte yang antre. */
    fun clear() = queue.clear()

    private fun ArrayDeque<Byte>.toByteArray(): ByteArray {
        val out = ByteArray(size)
        for ((i, b) in this.withIndex()) out[i] = b
        return out
    }
}
