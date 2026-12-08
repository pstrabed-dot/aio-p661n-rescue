// ui/StatusText.kt — bagian dari aplikasi AIO P661N Rescue.
// Hasil pemecahan MainActivity.kt (refactor arsitektur); isi deklarasi tidak diubah.

package com.khajat.p661nrescue.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.khajat.p661nrescue.MainActivity
import com.khajat.p661nrescue.usb.LogSeverityLogic
import com.khajat.p661nrescue.usb.MtkDevices

// Warna semantik. v1.3.6 (H — monokrom charcoal): yang berwarna
// tinggal dua makna yang disetujui user — hijau = berhasil,
// merah = gagal akhir (Hukum Warna D). Amber lama PENSIUN:
// "peringatan / proses" kini abu terang monokrom (StatusWarn
// dipertahankan namanya supaya semua titik pakai tidak berubah,
// nilainya yang diganti).
internal val StatusOk = Color(0xFF66BB6A)

internal val StatusBad = Color(0xFFE57373)

internal val StatusWarn = Color(0xFFC6C6C6)

// v1.4.4 (poin 8 — audit kontras dua tema, komplain screenshot
// mode terang user 19:07): tiga nilai di atas disetel untuk
// latar GELAP — di latar terang abu C6C6C6 & merah muda E57373
// tenggelam total. Akses TEKS bertema ini memilih pasangan
// dua tema dari luminansi skema aktif: tema gelap = nilai
// lama persis (semantik Hukum Warna v1.3.6 utuh), tema terang
// = varian terbaca (hijau 2E7D32; merah BA1A1A = error skema
// terang; abu 5C5C5C = tertiary skema terang). Dipakai semua
// teks status di permukaan yang diaudit: panel log, kartu
// status & stepper Force, checklist langkah, baris Flasher.
@Composable
internal fun statusOkText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) StatusOk else Color(0xFF2E7D32)

@Composable
internal fun statusBadText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) StatusBad else Color(0xFFBA1A1A)

@Composable
internal fun statusWarnText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) StatusWarn else Color(0xFF5C5C5C)

// v1.4.4 (poin 8): modeColor jadi komposabel bertema — dulu
// StatusWarn/A6A6A6 hardcode latar-gelap untuk teks chip mode.
@Composable
internal fun modeColor(mode: MtkDevices.Mode): Color = when (mode) {
    MtkDevices.Mode.FASTBOOT -> statusOkText()
    MtkDevices.Mode.PRELOADER -> statusWarnText()
    MtkDevices.Mode.BROM -> statusBadText()
    MtkDevices.Mode.DA_MODE -> statusWarnText()
    MtkDevices.Mode.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Warna satu baris log. v1.3.6 (D — Hukum Warna user): klasifikasi
 *  diserahkan ke tabel aturan murni [LogSeverityLogic] — MERAH
 *  hanya vonis akhir GAGAL sesudah percobaan ulang habis; kata
 *  kegagalan generik di tengah alur yang berlanjut tampil netral.
 *  [defaultColor] mengikuti tema untuk baris netral. */
internal fun logLineColor(line: String, defaultColor: Color = Color(0xFFD8D8DC)): Color {
    return when (LogSeverityLogic.classify(line)) {
        LogSeverityLogic.Level.ERROR -> StatusBad
        LogSeverityLogic.Level.OK -> StatusOk
        LogSeverityLogic.Level.WARN -> StatusWarn
        // v1.4.13: baris tahap & progres = biru lembut.
        LogSeverityLogic.Level.STAGE -> Color(0xFF8AB4F8)
        LogSeverityLogic.Level.NEUTRAL -> defaultColor
    }
}

// v1.4.6 (perintah user 20:45 — pengecualian baru dari kunci
// "log jangan diubah"): teks baris log BERWARNA sesuai jenisnya
// (bukan hitam-putih polos), tapi warnanya LEMBUT — "kalo merah
// itu merahnya jangan merah banget". Pasangan dua tema di bawah
// ini HANYA dipakai panel log (statusOkText/statusBadText/
// statusWarnText untuk elemen UI lain tidak berubah):
//   gelap : sukses #81C784 (hijau 300 pastel), peringatan
//           #FFD54F (amber 300 lembut), error #E57373 (merah 300
//           muda-terang, nilai lama yang memang sudah lembut).
//   terang: sukses #43A047 (hijau medium lembut), peringatan
//           #B26A00 (amber terbaca di latar terang), error
//           #EF5350 (merah 400 koral lembut — menggantikan
//           BA1A1A yang terlalu tua/jenuh).
// Baris netral/info tetap onSurface skema. Keterbacaan utama:
// semua nilai terang dipilih tetap terbaca di permukaan terang.
@Composable
internal fun logOkText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF81C784) else Color(0xFF43A047)

// v1.4.13: biru lembut baris tahap & progres panel log — gelap
// #8AB4F8 (biru 300 pastel), terang #3367D6 (terbaca di latar
// terang). Font panel TIDAK berubah (perintah user).
@Composable
internal fun logStageText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF8AB4F8) else Color(0xFF3367D6)

@Composable
internal fun logBadText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFE57373) else Color(0xFFEF5350)

@Composable
internal fun logWarnText(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFFFD54F) else Color(0xFFB26A00)

/** v1.4.4 (poin 8): varian logLineColor yang DIPAKAI panel log —
 *  klasifikasi sama persis (LogSeverityLogic), warna severity =
 *  pasangan dua tema dan baris netral = onSurface skema, jadi
 *  kontrasnya benar di mode terang maupun gelap.
 *  v1.4.6: warna severity diganti pasangan LEMBUT khusus log
 *  (logOkText/logBadText/logWarnText, perintah user 20:45). */
@Composable
internal fun logLineColorThemed(line: String): Color {
    return when (LogSeverityLogic.classify(line)) {
        LogSeverityLogic.Level.ERROR -> logBadText()
        LogSeverityLogic.Level.OK -> logOkText()
        LogSeverityLogic.Level.WARN -> logWarnText()
        // v1.4.13: baris tahap & progres = biru lembut dua tema.
        LogSeverityLogic.Level.STAGE -> logStageText()
        LogSeverityLogic.Level.NEUTRAL -> MaterialTheme.colorScheme.onSurface
    }
}

