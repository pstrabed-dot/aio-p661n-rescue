package com.khajat.p661nrescue.usb

/**
 * Konsolidasi Full Flash (v0.30, keputusan user 27 Nov 2026):
 * tiga wizard full flash (Scatter, Cara Grup, Upgrade Firmware)
 * tujuannya sama — flash firmware stok utuh — jadi di UI mereka
 * tinggal di SATU seksi "Full Flash" dengan satu pemilih folder
 * bersama dan tiga kartu metode. File ini logika murni daftar
 * metodenya: urutan kartu, label rekomendasi, dan metode bawaan.
 * Mesin tiap metode TIDAK berubah (ScatterLogic, GroupMethodLogic,
 * UpFwLogic) — yang disatukan hanya pintunya.
 */
enum class FullFlashMethod { SCATTER, GROUP, UPGRADE }

data class FullFlashMethodInfo(
    val method: FullFlashMethod,
    val title: String,
    /** Satu baris "pakai ini kalau…" untuk kartu metode. */
    val tagline: String,
    val recommended: Boolean,
)

object FullFlashMethods {
    /** Urutan kartu di UI: rekomendasi pertama. */
    val ALL: List<FullFlashMethodInfo> = listOf(
        FullFlashMethodInfo(
            FullFlashMethod.SCATTER,
            "Full Flash Scatter",
            "Ikut file scatter dari paket firmware. Paling lengkap.",
            recommended = true,
        ),
        FullFlashMethodInfo(
            FullFlashMethod.GROUP,
            "Full Flash (Cara Grup)",
            "Resep grup: 2 slot + 2 super, vbmeta stok. Wajib kalau habis ini mau Lock BL.",
            recommended = false,
        ),
        FullFlashMethodInfo(
            FullFlashMethod.UPGRADE,
            "Upgrade Firmware",
            "Buat naik versi firmware. vbmeta di-patch disable, bisa sekalian format data.",
            recommended = false,
        ),
    )

    /** Metode yang terpilih saat seksi pertama kali dibuka. */
    val DEFAULT: FullFlashMethod = FullFlashMethod.SCATTER

    fun info(method: FullFlashMethod): FullFlashMethodInfo =
        ALL.first { it.method == method }
}
