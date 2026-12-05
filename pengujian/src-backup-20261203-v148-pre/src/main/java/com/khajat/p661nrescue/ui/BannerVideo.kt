package com.khajat.p661nrescue.ui

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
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
 * audio ikut stream media perangkat. Selesai -> onFinished()
 * (pemanggil memudarkannya ke foto statis di bawahnya);
 * error apa pun -> onFinished() juga (banner jatuh ke foto,
 * tidak pernah layar hitam menggantung). Player dilepas saat
 * composable keluar dari komposisi.
 */
@Composable
fun BannerVideo(
    modifier: Modifier = Modifier,
    onStarted: () -> Unit = {},
    onFinished: () -> Unit = {},
) {
    val context = LocalContext.current
    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) {
        onDispose {
            try { player.release() } catch (e: Exception) { /* sudah dilepas */ }
        }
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
                                onStarted()
                            }
                            player.setOnCompletionListener { onFinished() }
                            player.setOnErrorListener { _, _, _ -> onFinished(); true }
                            player.prepareAsync()
                        } catch (e: Exception) {
                            onFinished()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                        if (player.videoWidth > 0) {
                            applyCenterCrop(this@apply, player.videoWidth, player.videoHeight)
                        }
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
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
