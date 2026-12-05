package com.khajat.p661nrescue.usb

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.khajat.p661nrescue.R

/**
 * Efek suara antarmuka:
 * - success: nada berhasil (dua not naik) tiap proses selesai dengan baik.
 * - error: nada rendah tiap proses gagal.
 * Bunyi disintesis sendiri (ffmpeg, sine + envelope), file .ogg kecil
 * di res/raw — tanpa aset unduhan, tanpa dependensi baru.
 * SoundPool = API 21+, latensi rendah, cocok untuk bunyi UI.
 * Suara SELALU aktif (permintaan user 24 Nov 2026): tombol ♪ dihapus,
 * tidak ada cara mematikannya.
 *
 * v1.4.6 (perintah user 2 Des 20:32: "Suaranya klik ketuk nya
 * hapus aja"): suara TAP/KETUKAN DIHAPUS TOTAL dari aplikasi.
 * Tidak ada lagi bunyi apa pun saat tap tombol/kartu/navigasi:
 * fungsi tap() dicabut dari kelas ini, semua titik panggilnya
 * di UI dicabut, dan aset res/raw/tap.ogg dibuang. Yang tersisa
 * hanya success/error — sinyal FUNGSI (proses selesai/gagal),
 * bukan ketukan. Bersamaan: pop()/boing() (ketukan banner
 * animasi prosedural v1.4.5) ikut pensiun — banner v1.4.6
 * memakai audio ORIGINAL dari file videonya, bukan sintesis
 * Sfx; aset pop.ogg/boing.ogg dibuang, coreLoaded() dicabut
 * (tidak ada lagi pemanggilnya).
 *
 * Riwayat jalur putar (tetap berlaku untuk success/error):
 * v1.4.4 tap.ogg gaya Material (sha256 31fbed00…) senyap total
 * di HP user; diagnosis v1.4.5: (1) USAGE_ASSISTANCE_SONIFICATION
 * teredam di ROM MTK, (2) pool.load() asinkron tanpa listener/
 * guard membuat play() awal gagal diam-diam, (3) volume di atas
 * stream teredam. Obat yang DIPERTAHANKAN di sini: usage =
 * USAGE_MEDIA, OnLoadCompleteListener dipasang SEBELUM load,
 * play() yang datang sebelum muat selesai dicatat pending dan
 * diputar sekali saat muat selesai. Volume success/error 0,9.
 */
class Sfx(context: Context) {
    private val appContext = context.applicationContext

    /** Selalu aktif — tidak ada saklar. */
    val enabled: Boolean = true

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(5)
        .setAudioAttributes(
            AudioAttributes.Builder()
                // Stream MEDIA (bukan ASSISTANCE_SONIFICATION
                // yang teredam di ROM MTK — diagnosis senyap v1.4.4).
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    // Status muat per sampel + antrean pending. load()
    // SoundPool asinkron; tanpa ini play() awal gagal diam-diam.
    private val loadedIds = mutableSetOf<Int>()
    private val pendingVol = mutableMapOf<Int, Float>()

    private var successId = 0
    private var errorId = 0

    init {
        // Listener dipasang SEBELUM load pertama dipanggil.
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                val pending: Float?
                synchronized(loadedIds) { loadedIds.add(sampleId) }
                synchronized(pendingVol) { pending = pendingVol.remove(sampleId) }
                // Permintaan yang datang sebelum muat selesai
                // diputar SEKALI di sini — tidak hilang diam-diam.
                if (pending != null) {
                    pool.play(sampleId, pending, pending, 1, 0, 1f)
                }
            }
        }
        successId = pool.load(appContext, R.raw.success, 1)
        errorId = pool.load(appContext, R.raw.error, 1)
    }

    private fun play(id: Int, volume: Float) {
        if (!enabled || id == 0) return
        val ready = synchronized(loadedIds) { loadedIds.contains(id) }
        if (ready) {
            pool.play(id, volume, volume, 1, 0, 1f)
        } else {
            // Belum termuat: catat sebagai pending (volume terbaru
            // yang menang), diputar listener saat muat selesai.
            synchronized(pendingVol) { pendingVol[id] = volume }
        }
    }

    fun success() {
        play(successId, 0.9f)
    }

    fun error() {
        play(errorId, 0.9f)
    }
}
