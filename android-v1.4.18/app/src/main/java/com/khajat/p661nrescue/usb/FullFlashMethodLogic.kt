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
 *
 * v1.4.13 (keputusan user 3 Des 2026 17:10, "Opsi A" hasil riset
 * grup): label tampil dua metode diganti nama sesuai isi
 * sebenarnya — GROUP tampil sebagai "Lock BL Prep" (vbmeta stok,
 * jalur persiapan Lock BL) dan UPGRADE tampil sebagai
 * "Vbmeta Off" (vbmeta disable-verity). "Cara Grup" BUKAN istilah
 * grup (temuan riset: grup punya 4 keluarga resep berbeda) dan
 * kata "Upgrade" melayang maknanya di grup. Mesin, urutan, dan
 * gerbang TIDAK berubah — hanya label + satu baris pembeda.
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
            "Flash plan from the firmware package scatter file; dry-run before execution",
            recommended = true,
        ),
        FullFlashMethodInfo(
            FullFlashMethod.GROUP,
            "Lock BL Prep",
            "Group recipe: 7 core partitions + odm/odm_dlkm to slots A+B, super, STOCK vbmeta — Lock BL preparation",
            recommended = false,
        ),
        FullFlashMethodInfo(
            FullFlashMethod.UPGRADE,
            "Vbmeta Off",
            "vbmeta disable-verity first, then flash firmware + super, optional format data",
            recommended = false,
        ),
    )

    /** Metode yang terpilih saat seksi pertama kali dibuka. */
    val DEFAULT: FullFlashMethod = FullFlashMethod.SCATTER

    fun info(method: FullFlashMethod): FullFlashMethodInfo =
        ALL.first { it.method == method }
}
