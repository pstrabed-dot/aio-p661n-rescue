package com.khajat.p661nrescue.usb

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.khajat.p661nrescue.R

/**
 * Efek suara antarmuka (permintaan user 24 Nov 2026):
 * - tap: bunyi klik lembut tiap pencet tombol/tab.
 * - success: nada berhasil (dua not naik) tiap proses selesai dengan baik.
 * - error: nada rendah tiap proses gagal.
 * Bunyi disintesis sendiri (ffmpeg, sine + envelope), file .ogg kecil
 * di res/raw — tanpa aset unduhan, tanpa dependensi baru.
 * SoundPool = API 21+, latensi rendah, cocok untuk bunyi UI.
 * Suara SELALU aktif (permintaan user 24 Nov 2026): tombol ♪ dihapus,
 * tidak ada cara mematikannya.
 */
class Sfx(context: Context) {
    private val appContext = context.applicationContext

    /** Selalu aktif — tidak ada saklar. */
    val enabled: Boolean = true

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(3)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val tapId = pool.load(appContext, R.raw.tap, 1)
    private val successId = pool.load(appContext, R.raw.success, 1)
    private val errorId = pool.load(appContext, R.raw.error, 1)

    fun tap() {
        if (enabled) pool.play(tapId, 0.35f, 0.35f, 1, 0, 1f)
    }

    fun success() {
        if (enabled) pool.play(successId, 0.45f, 0.45f, 1, 0, 1f)
    }

    fun error() {
        if (enabled) pool.play(errorId, 0.45f, 0.45f, 1, 0, 1f)
    }
}
