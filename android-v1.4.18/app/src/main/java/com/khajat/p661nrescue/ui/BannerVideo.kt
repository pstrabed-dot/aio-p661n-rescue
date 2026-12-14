package com.khajat.p661nrescue.ui

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.khajat.p661nrescue.R

/**
 * v1.4.6 — lapisan video banner Beranda.
 *
 * Memutar SATU file video lokal (R.raw.banner_intro: video
 * referensi original yang teksnya diganti, audio original —
 * lihat STATUS v1.4.6) lewat MediaPlayer + TextureView.
 * Center-crop ke kotak banner (matriks skala TextureView);
 * audio ikut stream media perangkat.
 *
 * v1.4.8 (aturan putar user 04:40, dilunakkan 04:42): tiga
 * jalur akhir DIBEDAKAN —
 *   onCompleted: video terputar UTUH sampai akhir (listener
 *     penyelesaian MediaPlayer) — menandai "sudah muter".
 *   onFailed: error apa pun (banner jatuh ke foto pada
 *     kunjungan ini, tidak pernah layar hitam menggantung) —
 *     pemanggil TIDAK menandai selesai, jadi kunjungan
 *     berikutnya mencoba lagi dari awal.
 *   onInterrupted: composable dibuang (user meninggalkan
 *     Beranda) SELAGI video sedang muter — bukan selesai,
 *     bukan error. Pemanggil menghitung putaran terputus;
 *     sesudah 2 kali terputus (angka final user 04:42) banner
 *     menyerah ke foto statis.
 * Putaran yang belum sempat mulai (dispose sebelum start)
 * tidak dihitung sebagai terputus.
 */
@Composable
fun BannerVideo(
    modifier: Modifier = Modifier,
    onCompleted: () -> Unit = {},
    onFailed: () -> Unit = {},
    onInterrupted: () -> Unit = {},
    // v1.4.17 (bug kedip foto statis): dipanggil saat frame
    // pertama video BENAR-BENAR ter-render — pemanggil memakai-
    // nya untuk menukar poster frame-pertama dengan video live.
    onFirstFrame: () -> Unit = {},
) {
    val context = LocalContext.current
    val player = remember { MediaPlayer() }
    var started = false
    var completed = false
    var failed = false
    var firstFrameSent = false
    DisposableEffect(Unit) {
        onDispose {
            if (started && !completed && !failed) onInterrupted()
            try { player.release() } catch (e: Exception) { /* sudah dilepas */ }
        }
    }
    // v1.4.17 (bug suara banner — planning user 6 Des 10:16):
    // ikat playback ke lifecycle Activity. Keluar app (Home /
    // pindah app / kunci layar) TIDAK membuang komposisi, jadi
    // onDispose di atas tidak pernah jalan dan audio dulu lanjut
    // sampai video habis. Kini ON_PAUSE menghentikan playback
    // SEKETIKA (pause + stop) dan putaran itu dihitung TERPUTUS
    // lewat jalur onInterrupted yang sama dengan dispose —
    // konsisten aturan user: terputus 2x -> banner menyerah ke
    // foto statis. Balik ke app TIDAK menyambung dari tengah:
    // player sudah di-stop; tidak ada resume di ON_RESUME.
    // Context komposisi di aplikasi ini adalah ComponentActivity
    // itu sendiri (setContent dari MainActivity) — pemilik
    // lifecycle diambil darinya, tanpa dependensi baru.
    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner == null) return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                if (started && !completed && !failed) {
                    try { player.pause() } catch (e: Exception) { /* belum siap */ }
                    try { player.stop() } catch (e: Exception) { /* belum siap */ }
                    onInterrupted()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        try {
                            player.setSurface(Surface(st))
                            val afd = context.resources.openRawResourceFd(R.raw.banner_intro)
                            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                            afd.close()
                            player.setOnPreparedListener { mp ->
                                applyCenterCrop(this@apply, mp.videoWidth, mp.videoHeight)
                                mp.start()
                                started = true
                            }
                            player.setOnCompletionListener { completed = true; onCompleted() }
                            player.setOnErrorListener { _, _, _ -> failed = true; onFailed(); true }
                            player.prepareAsync()
                        } catch (e: Exception) {
                            failed = true
                            onFailed()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                        if (player.videoWidth > 0) {
                            applyCenterCrop(this@apply, player.videoWidth, player.videoHeight)
                        }
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                        // Frame pertama sudah di layar — beri tahu
                        // pemanggil sekali saja per permukaan.
                        if (!firstFrameSent) {
                            firstFrameSent = true
                            onFirstFrame()
                        }
                    }
                }
            }
        },
    )
}

/** Skala center-crop: video memenuhi kotak, proporsi asli dijaga. */
private fun applyCenterCrop(tv: TextureView, videoW: Int, videoH: Int) {
    if (videoW <= 0 || videoH <= 0 || tv.width == 0 || tv.height == 0) return
    val scale = maxOf(tv.width.toFloat() / videoW, tv.height.toFloat() / videoH)
    val m = Matrix()
    m.setScale(
        scale * videoW / tv.width,
        scale * videoH / tv.height,
        tv.width / 2f, tv.height / 2f,
    )
    tv.setTransform(m)
}
