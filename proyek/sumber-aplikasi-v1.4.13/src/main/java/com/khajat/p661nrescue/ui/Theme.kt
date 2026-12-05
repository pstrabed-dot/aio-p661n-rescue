package com.khajat.p661nrescue.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// v1.3.6 (H — perintah user 29 Nov 2026): skema warna DIGANTI TOTAL
// menjadi MONOKROM CHARCOAL meniru rasa tiga screenshot referensi
// user (KernelSU-Next, Bolt Kernel Flasher, Quick Settings-nya):
// background nyaris hitam, kartu abu gelap, tombol & elemen aktif
// putih/abu terang, teks utama putih, teks sekunder abu. Palet
// diturunkan dari sampling piksel aktual ketiga screenshot itu
// (histogram kuantisasi — semua kanal R=G=B, nol warna):
//   KernelSU-Next : #353535 43,7% (kartu), #131313 17,3% (latar),
//                   #FFFFFF 8,4%, #474747 6,7%, #212121 5,9%
//   Bolt Flasher  : #131313 42,2% (latar), #353535 24,3% (kartu),
//                   #1F1F1F 8,1%, #1D1D1D 6,1%, #2F2F2F 2,6%
//   Quick Settings: #000000 61,9%, #303030 19,1% (tile),
//                   #E3E3E3 4,6%, #282828 1,9%, #AAAAAA 1,9%
// Konsekuensi yang disengaja:
// - Dynamic color (Material You) MATI — satu skema tetap untuk
//   semua perangkat & wallpaper (perintah user: "copy the palette").
// - Biru tonal v1.3.0 hilang seluruhnya (konstanta sumbernya tidak ada lagi di file ini).
// - Yang berwarna tinggal makna semantik yang disetujui user:
//   error tema = merah yang sama dengan StatusBad log (#E57373
//   gelap / #BA1A1A terang); hijau sukses hidup di konstanta
//   StatusOk MainActivity, bukan di tema.
// - Mode Terang = cermin monokrom (latar nyaris putih, tombol
//   nyaris hitam) — tetap tanpa warna.
// - Tipografi: skala Material 3 bawaan. Bentuk: token M3.

private val LightColors = lightColorScheme(
    primary = Color(0xFF131313),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3E3E3),
    onPrimaryContainer = Color(0xFF131313),
    secondary = Color(0xFF5C5C5C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8E8E8),
    onSecondaryContainer = Color(0xFF131313),
    tertiary = Color(0xFF5C5C5C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE8E8E8),
    onTertiaryContainer = Color(0xFF131313),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7F7F7),
    onBackground = Color(0xFF131313),
    surface = Color(0xFFF7F7F7),
    onSurface = Color(0xFF131313),
    surfaceVariant = Color(0xFFE3E3E3),
    onSurfaceVariant = Color(0xFF5C5C5C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F2F2),
    surfaceContainer = Color(0xFFECECEC),
    surfaceContainerHigh = Color(0xFFE4E4E4),
    surfaceContainerHighest = Color(0xFFDBDBDB),
    outline = Color(0xFF747474),
    outlineVariant = Color(0xFFC6C6C6),
    inverseSurface = Color(0xFF131313),
    inverseOnSurface = Color(0xFFF2F2F2),
    inversePrimary = Color(0xFFE3E3E3),
    scrim = Color(0xFF000000),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF131313),
    primaryContainer = Color(0xFF353535),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFC6C6C6),
    onSecondary = Color(0xFF131313),
    secondaryContainer = Color(0xFF2F2F2F),
    onSecondaryContainer = Color(0xFFE3E3E3),
    tertiary = Color(0xFFC6C6C6),
    onTertiary = Color(0xFF131313),
    tertiaryContainer = Color(0xFF353535),
    onTertiaryContainer = Color(0xFFFFFFFF),
    error = Color(0xFFE57373),
    onError = Color(0xFF3B0A0A),
    errorContainer = Color(0xFF5C2121),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF131313),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF131313),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF353535),
    onSurfaceVariant = Color(0xFFAAAAAA),
    surfaceContainerLowest = Color(0xFF0D0D0D),
    surfaceContainerLow = Color(0xFF1D1D1D),
    surfaceContainer = Color(0xFF212121),
    surfaceContainerHigh = Color(0xFF282828),
    surfaceContainerHighest = Color(0xFF353535),
    outline = Color(0xFF474747),
    outlineVariant = Color(0xFF353535),
    inverseSurface = Color(0xFFE3E3E3),
    inverseOnSurface = Color(0xFF131313),
    inversePrimary = Color(0xFF131313),
    scrim = Color(0xFF000000),
)

/**
 * Token jarak Material 3 (grid 8dp) — v1.4.3.
 * Semua padding/spacing baru di layar Force & Flasher memakai
 * token ini, bukan angka acak: kelipatan 4/8dp, padding layar
 * 16dp, dalam kartu 16dp, antar kelompok tugas 24dp (hukum
 * kedekatan Gestalt: satu tugas rapat 8dp, antar kelompok
 * berjauhan jelas), antar kartu 12dp.
 */
object Spacing {
    val XS = 4.dp
    val SM = 8.dp
    val MD = 12.dp
    val LG = 16.dp
    val XL = 24.dp
    val XXL = 32.dp
    /** Padding tepi layar. */
    val SCREEN = 16.dp
    /** Jarak antar seksi / kelompok tugas. */
    val SECTION = 24.dp
    /** Padding dalam kartu. */
    val CARD_INNER = 16.dp
    /** Jarak antar kartu dalam satu kelompok. */
    val CARD_GAP = 12.dp
}

// Token bentuk Material 3.
// v1.4.7 (full Material 3 upgrade): radius kartu aplikasi 20 dp
// kini TOKEN RESMI shapes.large — semua Card di MainActivity
// merujuk MaterialTheme.shapes.large, tidak ada lagi literal
// RoundedCornerShape(20.dp) tersebar. Nilai visual TIDAK berubah
// (kartu memang 20 dp sejak v1.3.4); yang berubah hanya bahwa
// radius itu sekarang satu token skema, bukan angka liar per
// situs. large aman digeser 16 -> 20: tidak ada komponen M3
// terpakai yang mengambil defaults dari shapes.large di aplikasi
// ini (tombol = CornerFull, dialog/sheet = extraLarge, chip =
// small, kartu = dirujuk eksplisit).
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

// Skala tipografi Material 3 bawaan.
private val AppTypography = Typography()

@Composable
fun AioP661NTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    // v1.3.6 (H): TIDAK ada dynamic color lagi — skema tetap
    // monokrom charcoal di semua perangkat (lihat header file).
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
