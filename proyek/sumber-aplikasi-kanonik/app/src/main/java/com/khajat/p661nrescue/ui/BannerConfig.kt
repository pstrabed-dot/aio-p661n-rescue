// ui/BannerConfig.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui

import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.unit.dp
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.R

// v1.4.8: batas putaran banner TERPUTUS sebelum banner
// menyerah ke foto statis — angka FINAL dari user (04:42).
internal const val BANNER_VIDEO_MAX_INTERRUPTIONS = 2

// v1.3.6 (G): banner Home = 3 foto statis PILIHAN USER (perintah
// 29 Nov 2026: semua GIF dihapus, "3 foto itu aja"). Aset di
// drawable-nodpi, diturunkan ke lebar 1280 px (kotak banner
// 170 dp penuh lebar) — total 437.739 byte menggantikan
// 9.655.937 byte GIF. Rotasi cold-start yang sama seperti dulu.
internal val BANNER_PHOTOS = listOf(
    R.drawable.banner_photo_1, R.drawable.banner_photo_2, R.drawable.banner_photo_3,
)

