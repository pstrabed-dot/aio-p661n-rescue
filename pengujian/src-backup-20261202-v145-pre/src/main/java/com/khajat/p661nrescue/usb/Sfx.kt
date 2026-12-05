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
 * v1.3.6 (F — perintah user 29 Nov 2026): tap.ogg diganti "tok"
 * dalam 185 Hz (4.772 byte, sha256 acc319be…).
 *
 * v1.4.4 (poin 4 — perintah user 2 Des 19:02: tok 185 Hz itu
 * "ga kedengeran, dan ga enak"): aset tap.ogg DIGANTI LAGI dan
 * volume putar dinaikkan. Pilihan (b) dari dua opsi yang
 * ditawarkan: aset disintesis gaya Material — klik pendek
 * lembut 55 ms: ledakan noise peluruhan tau 4 ms + ping sinus
 * 1900 Hz (tau 9 ms) + badan 950 Hz (tau 14 ms), ramp serangan
 * 1,5 ms, puncak ternormalisasi 0,9, Vorbis q5. Hasil: 4.670
 * byte, sha256
 * 31fbed00f21cd987d0097f205e5297880658506f67254ee1664829544e2d1624
 * (durasi 55 ms terverifikasi ffprobe). Opsi (a) efek sistem
 * SoundEffectConstants.CLICK DITOLAK: sfx.tap() dipanggil dari
 * banyak titik tanpa View, menggantinya berarti mengubah
 * arsitektur satu-pintu SoundPool di semua pemanggil.
 * Volume: tap 0,35 → 0,9; success/error 0,45 → 0,75 (seimbang
 * di bawah tap, tidak lebih mengganggu). Mekanisme putar TIDAK
 * berubah: SoundPool yang sama, R.raw.tap yang sama, satu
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
        if (enabled) pool.play(tapId, 0.9f, 0.9f, 1, 0, 1f)
    }

    fun success() {
        if (enabled) pool.play(successId, 0.75f, 0.75f, 1, 0, 1f)
    }

    fun error() {
        if (enabled) pool.play(errorId, 0.75f, 0.75f, 1, 0, 1f)
    }
}
