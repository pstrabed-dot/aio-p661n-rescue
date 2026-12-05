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
            "Rencana flash dari file scatter paket firmware; dry-run sebelum eksekusi",
            recommended = true,
        ),
        FullFlashMethodInfo(
            FullFlashMethod.GROUP,
            "Full Flash (Group)",
            "Resep grup: 7 partisi inti + odm/odm_dlkm ke slot A+B, super, vbmeta stok",
            recommended = false,
        ),
        FullFlashMethodInfo(
            FullFlashMethod.UPGRADE,
            "Upgrade Firmware",
            "Upgrade firmware: vbmeta disable-verity, flash firmware + super, format data opsional",
            recommended = false,
        ),
    )

    /** Metode yang terpilih saat seksi pertama kali dibuka. */
    val DEFAULT: FullFlashMethod = FullFlashMethod.SCATTER

    fun info(method: FullFlashMethod): FullFlashMethodInfo =
        ALL.first { it.method == method }
}
