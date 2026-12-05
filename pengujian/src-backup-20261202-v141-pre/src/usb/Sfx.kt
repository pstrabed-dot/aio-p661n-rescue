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
 *
 * v1.3.6 (F — perintah user 29 Nov 2026: klik diganti yang lebih
 * deep, gaya Material 3): aset tap.ogg DIGANTI. Lama: tik terang
 * 21 ms, dominan ±5 kHz, 4.480 byte, sha256
 * 09f1515526684383a351d16325a7a0c897012ebdd96ab980c1cd58260af39cd1).
 * Baru: "tok" dalam — badan sinus 185 Hz (peluruhan eksponensial
 * tau 11 ms) + parsial 370 Hz (tau 6 ms) + sub 95 Hz (tau 14 ms)
 * + tik serangan 1,2 ms sangat pelan; total 90 ms, puncak 0,85,
 * disintesis Python lalu di-encode Vorbis q5. Hasil: 4.772 byte,
 * sha256 acc319beb2ce974909f54b9d00ad703fa870a95efde21930dbc2b3fed2611cc5
 * (terverifikasi: durasi 87 ms & frekuensi dominan badan 185 Hz
 * dari dekode balik). Mekanisme putar TIDAK berubah: SoundPool
 * yang sama, R.raw.tap yang sama, volume tap tetap 0,35 — satu
 * bunyi untuk semua elemen interaktif lewat sfx.tap().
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
