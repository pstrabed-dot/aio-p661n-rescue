package com.khajat.p661nrescue.usb

/**
 * Logika murni verifikasi identitas target (v0.27, perbaikan audit
 * total A4 / lubang #3) — TANPA dependensi Android supaya bisa
 * diuji offline di JVM, mengikuti pola logika murni lain.
 *
 * Latar: sampai v0.26 aplikasi tidak pernah membaca getvar product
 * — perangkat fastboot MediaTek apa pun yang tercolok diterima apa
 * adanya, jadi image stok P661N bisa terkirim ke perangkat MTK lain
 * tanpa satu pun peringatan identitas.
 *
 * Keputusan perilaku (juga ditulis di titik pemanggilan):
 *  - product terbaca dan mengandung "P661N" -> MATCH, lanjut.
 *  - product terbaca dan TIDAK mengandung "P661N" -> MISMATCH,
 *    sesi flash DIBATALKAN sebelum apa pun ditulis.
 *  - product tidak terbaca / kosong -> UNKNOWN, lanjut TETAPI
 *    dicatat di log sebagai "identitas target tidak terverifikasi".
 *    Tidak diblokir total karena perilaku fastboot MTK tidak
 *    seragam — sebagian build tidak menjawab getvar product.
 */
object TargetCheckLogic {

    enum class Verdict { MATCH, MISMATCH, UNKNOWN }

    fun productVerdict(product: String?): Verdict {
        val p = product?.trim().orEmpty()
        if (p.isEmpty()) return Verdict.UNKNOWN
        return if (p.contains("P661N", ignoreCase = true)) Verdict.MATCH else Verdict.MISMATCH
    }

    /** Satu baris log jujur untuk hasil pemeriksaan identitas. */
    fun productLogLine(product: String?): String = when (productVerdict(product)) {
        Verdict.MATCH ->
            "Target identity verified: getvar product = '${product?.trim()}' (P661N)."
        Verdict.MISMATCH ->
            "STOP: target getvar product = '${product?.trim()}' — NOT a P661N. " +
                "Session cancelled before anything was written. Disconnect it, then connect the correct P661N."
        Verdict.UNKNOWN ->
            "Target identity not verified: getvar product could not be read / was empty — " +
                "continuing with care (MTK fastboot behaviour is not uniform)."
    }
}
