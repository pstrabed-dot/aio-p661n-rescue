package com.khajat.p661nrescue.usb

/**
 * Logika murni urutan switch fastboot (banner READY) — integrasi
 * v1.4.1 ke PreloaderBurst (dibangun & diuji offline lebih dulu di
 * hidden_files/aup-switch-draft/, harness integrasi v142-test).
 *
 * Sumber mekanisme: bedah read-only AUP v165, fungsi
 * PreloaderCmd::CMD_BootAsFASTBOOT VA 0x013B3110–0x013B3F40
 * (laporan: rea-cases/aup-v165/RE-AUP-V165-FULL.md §1 + verifikasi
 * disassembly ulang 2 Des 2026). Rantai preloader yang terbukti
 * dari disassembly:
 *   tunggu banner "READY" (baca 5 byte, retry) → kirim token
 *   ASCII "FASTBOOT" → kirim payload biner P1, P2, P3 (dari
 *   string hex di .rdata, dikonversi hex→biner sebelum kirim) →
 *   baca respons sampai 13 byte (timeout port disetel 1000 ms) →
 *   kirim P1 lagi → baca respons 13 byte lagi → kirim ASCII
 *   "DISCONNECT".
 * Fungsi itu TIDAK mengunduh DA, TIDAK mengirim file auth, dan
 * TIDAK bernegosiasi SLA (negatif berbukti dari xref). Makna
 * semantik dword payload: keyakinan RENDAH (parameter generik
 * BootMode Switch Request, sama di keluarga BootAs*) — karena
 * itu urutan ini di aplikasi hanya boleh jalan bila banner
 * READY benar-benar tertangkap (gerbang panel 2 Des 2026:
 * Gemini/Groq/OpenRouter kompak — payload tidak ditembak buta),
 * dan keberhasilan hanya divonis dari perangkat yang muncul
 * kembali sebagai fastboot, bukan dari terkirimnya urutan.
 *
 * Tanpa dependensi Android: semua keputusan diuji offline.
 */
object AupSwitchLogic {

    /** Jendela berburu banner READY per siklus preloader sebelum
     *  jatuh ke burst lama di siklus yang sama. */
    const val READY_WINDOW_MS = 600L

    /** Timeout per potong baca saat berburu READY / membaca
     *  respons — potongan pendek supaya jendela preloader yang
     *  singkat tidak habis di satu baca yang menggantung. */
    const val READ_CHUNK_TIMEOUT_MS = 50

    /** Panjang respons yang dibaca AUP sesudah P3 dan sesudah
     *  P1-ulang (argumen 0x0D pada kedua titik baca itu). */
    const val RESPONSE_LEN = 13

    /** Timeout baca respons pertama (field port disetel 0x3E8 =
     *  1000 ms tepat sebelum baca pertama di disassembly). */
    const val RESPONSE_TIMEOUT_MS = 1000L

    val READY_BANNER: ByteArray = "READY".toByteArray(Charsets.US_ASCII)
    val TOKEN_FASTBOOT: ByteArray = "FASTBOOT".toByteArray(Charsets.US_ASCII)
    val TOKEN_DISCONNECT: ByteArray = "DISCONNECT".toByteArray(Charsets.US_ASCII)

    /** String hex persis di .rdata AUP (offset file 0x16B2D71,
     *  0x16B2D8A, 0x16B2DA4) — payload dibangun dari hex ini
     *  supaya byte-nya tidak bisa meleset oleh pengetikan ulang
     *  tabel dword. */
    const val PAYLOAD_1_HEX = "040000000100000001000000"
    const val PAYLOAD_2_HEX = "0400000001000000010000C0"
    const val PAYLOAD_3_HEX = "0600000001000000010000C000800000"

    val PAYLOAD_1: ByteArray = decodeHex(PAYLOAD_1_HEX)
    val PAYLOAD_2: ByteArray = decodeHex(PAYLOAD_2_HEX)
    val PAYLOAD_3: ByteArray = decodeHex(PAYLOAD_3_HEX)

    fun decodeHex(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "odd-length hex" }
        return ByteArray(hex.length / 2) { i ->
            hex.substring(2 * i, 2 * i + 2).toInt(16).toByte()
        }
    }

    /** Satu langkah urutan switch. */
    sealed interface Step {
        data class Write(val label: String, val data: ByteArray) : Step
        data class ReadResponse(val maxBytes: Int, val timeoutMs: Long) : Step
    }

    /**
     * Urutan kirim persis disassembly (label untuk log):
     * FASTBOOT → P1 → P2 → P3 → baca 13 → P1 → baca 13 →
     * DISCONNECT. Total 8 langkah, 6 tulisan, 70 byte tulisan.
     */
    fun sequence(): List<Step> = listOf(
        Step.Write("FASTBOOT", TOKEN_FASTBOOT),
        Step.Write("P1", PAYLOAD_1),
        Step.Write("P2", PAYLOAD_2),
        Step.Write("P3", PAYLOAD_3),
        Step.ReadResponse(RESPONSE_LEN, RESPONSE_TIMEOUT_MS),
        Step.Write("P1-repeat", PAYLOAD_1),
        Step.ReadResponse(RESPONSE_LEN, RESPONSE_TIMEOUT_MS),
        Step.Write("DISCONNECT", TOKEN_DISCONNECT),
    )

    /** Indeks awal "READY" di buffer, atau -1. Pencarian byte
     *  mentah (banner preloader memang ASCII polos). */
    fun readyIndexIn(buffer: ByteArray, length: Int): Int {
        if (length < READY_BANNER.size) return -1
        val last = length - READY_BANNER.size
        for (i in 0..last) {
            var ok = true
            for (j in READY_BANNER.indices) {
                if (buffer[i + j] != READY_BANNER[j]) { ok = false; break }
            }
            if (ok) return i
        }
        return -1
    }

    /**
     * Pemindai READY aliran: potongan baca boleh memotong banner
     * di tengah ("RE" + "ADY"), jadi sisa ekor (panjang banner-1)
     * selalu dibawa ke potongan berikutnya. Sekali ketemu, latch
     * menyala dan feed berikutnya tidak mengubah vonis.
     * Mengembalikan true tepat pada potongan yang melengkapi
     * banner. Byte sesudah banner tidak dikonsumsi pemindai —
     * pemanggil yang memutuskan langkah berikutnya.
     */
    class ReadyScanner {
        private var tail = ByteArray(0)
        var found: Boolean = false
            private set
        var totalBytes: Int = 0
            private set

        fun feed(chunk: ByteArray, length: Int): Boolean {
            if (found) return true
            totalBytes += length
            val joined = ByteArray(tail.size + length)
            tail.copyInto(joined, 0)
            chunk.copyInto(joined, tail.size, 0, length)
            if (readyIndexIn(joined, joined.size) >= 0) {
                found = true
                return true
            }
            val keep = minOf(READY_BANNER.size - 1, joined.size)
            tail = joined.copyOfRange(joined.size - keep, joined.size)
            return false
        }
    }
}
