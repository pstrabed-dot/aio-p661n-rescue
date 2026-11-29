package com.khajat.p661nrescue.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Movie
import androidx.annotation.RawRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Banner GIF yang beranimasi dan BERULANG terus (permintaan user 24 Nov 2026).
 * Dipakai untuk 7 GIF banner Home yang berganti tiap cold start aplikasi.
 * Tanpa dependensi baru: android.graphics.Movie (API 21+) mendekode GIF;
 * tiap frame digambar ulang ke satu Bitmap yang dipakai ulang (tanpa
 * alokasi per frame), lalu digambar ke layar lewat drawImage dengan
 * pemotongan ala ContentScale.Crop (isi penuh kotak, tengah).
 * Frame dimajukan lewat withFrameNanos dan diulang dengan modulo durasi.
 * Kalau GIF gagal dibaca, tampilkan kotak hitam polos — bukan crash.
 *
 * Optimasi ringan (permintaan user 24 Nov 2026):
 * - gambar ulang maksimal tiap 50 ms, bukan tiap vsync (60-120 Hz):
 *   frame GIF aslinya cuma berganti tiap ~50-100 ms, jadi menggambar tiap
 *   frame layar itu kerja 2-4x lipat tanpa beda visual.
 * - animasi berhenti saat aplikasi tidak di foreground (di-pause /
 *   di-background): tidak makan CPU/baterai di belakang layar.
 */
@Composable
fun GifBanner(@RawRes resId: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val movie = remember(resId) {
        try {
            context.resources.openRawResource(resId).use { Movie.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
    }
    var timeMs by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(movie, lifecycleOwner) {
        val m = movie ?: return@LaunchedEffect
        val duration = m.duration().takeIf { it > 0 } ?: 1000
        val start = withFrameNanos { it }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastDraw = 0L
            while (true) {
                withFrameNanos { now ->
                    if (now - lastDraw >= 50_000_000L) {
                        timeMs = (((now - start) / 1_000_000) % duration).toInt()
                        lastDraw = now
                    }
                }
            }
        }
    }
    // Satu Bitmap + satu android.graphics.Canvas yang dipakai ulang tiap
    // frame — GIF 500-800px, jadi biayanya kecil.
    val bitmap = remember(movie) {
        if (movie == null) null
        else Bitmap.createBitmap(movie.width(), movie.height(), Bitmap.Config.ARGB_8888)
    }
    val androidCanvas = remember(bitmap) {
        bitmap?.let { AndroidCanvas(it) }
    }
    // v0.24: ImageBitmap dibungkus sekali saja. Dulu asImageBitmap()
    // dipanggil di dalam blok gambar pada SETIAP frame (tiap 50 ms),
    // membuat objek pembungkus baru terus-menerus.
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
    // GIF gagal dibaca -> latar hitam polos, bukan crash.
    Box(modifier = modifier.background(Color.Black)) {
        if (movie != null && bitmap != null && androidCanvas != null && imageBitmap != null) {
            Canvas(Modifier.fillMaxSize()) {
                val mw = movie.width().toFloat()
                val mh = movie.height().toFloat()
                if (mw > 0 && mh > 0) {
                    movie.setTime(timeMs)
                    bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
                    movie.draw(androidCanvas, 0f, 0f)
                    val scale = max(size.width / mw, size.height / mh)
                    val dx = (size.width - mw * scale) / 2f
                    val dy = (size.height - mh * scale) / 2f
                    drawImage(
                        image = imageBitmap,
                        dstOffset = IntOffset(dx.roundToInt(), dy.roundToInt()),
                        dstSize = IntSize((mw * scale).roundToInt(), (mh * scale).roundToInt()),
                    )
                }
            }
        }
    }
}
