// data/Partitions.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.data

import com.khajat.p661nrescue.MainActivity

// Partisi fisik yang benar-benar ada di firmware stok P661N (MT6833) dan bisa
// ditulis bootloader fastboot. Partisi logis di dalam super (system/product)
// tidak dimasukkan: itu wilayah fastbootd, bukan fastboot bootloader —
// memasukkannya ke daftar hanya akan jadi fitur bohong.
internal val FLASH_PARTITIONS = listOf(
    "vendor_boot", "boot", "vendor", "super", "dtbo",
    "vbmeta", "vbmeta_system", "vbmeta_vendor", "logo", "lk",
)

// Partisi berslot A/B. Bukti dari fstab perangkat sendiri
// (fstab.mt6833 di device tree P661N): boot, vbmeta_system, vbmeta_vendor
// berflag slotselect; vendor_boot, dtbo, vbmeta, vendor mengikuti skema A/B
// yang sama. super, logo, lk TIDAK berslot (lk pasangannya lk2, bukan lk_b).
// Daftar ini hanya cadangan: bila perangkat menjawab getvar has-slot,
// jawaban perangkat yang dipakai.
internal val SLOTTED_PARTITIONS = setOf(
    "boot", "vendor_boot", "dtbo", "vbmeta", "vbmeta_system", "vbmeta_vendor", "vendor",
)

internal val ERASE_PARTITIONS = listOf("userdata", "cache", "metadata")

