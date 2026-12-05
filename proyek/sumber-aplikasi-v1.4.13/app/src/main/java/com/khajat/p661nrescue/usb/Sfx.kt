package com.khajat.p661nrescue.usb

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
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
 * v1.4.12 (perintah user 3 Des 15:24–15:31): suara PERISTIWA
 * deteksi USB — BUKAN tap/klik, larangan tap di atas tetap
 * penuh. Bunyi sambung/lepas = "Hardware Insert/Remove"
 * Windows 10 asli (pilihan final user 15:30 dari daftar
 * kandidat; file WAV verbatim di res/raw/usb_connect.wav &
 * usb_disconnect.wav). Diputar lewat SoundPool KEDUA yang
 * khusus: atribut USAGE_ALARM + gain tetap USB_GAIN (0,7 —
 * penajaman user 15:31: statis SEDANG, tidak ikut volume
 * media HP, tidak dimaksimalkan ke 1,0). Pengaturan volume
 * sistem TIDAK pernah disentuh kelas ini — yang statis
 * hanya jalur + gain pemutarannya. Debounce wajib: satu
 * peristiwa attach/detach = satu bunyi (penjaga waktu di
 * usbConnect/usbDisconnect menelan panggilan beruntun dari
 * banyak jalur deteksi dalam jendela USB_DEBOUNCE_MS).
 * success/error tetap di pool pertama (USAGE_MEDIA, 0,9) —
 * perilakunya tidak berubah sama sekali.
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

    // --- Pool kedua: suara deteksi USB (v1.4.12) ---
    // Pool terpisah karena atribut audionya beda stream:
    // USAGE_ALARM (statis, tak ikut volume media) vs pool
    // success/error USAGE_MEDIA. Set muat/pending sendiri —
    // sampleId SoundPool hanya unik di dalam pool-nya.
    private val alarmPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val alarmLoadedIds = mutableSetOf<Int>()
    private val alarmPendingVol = mutableMapOf<Int, Float>()
    private var usbConnectId = 0
    private var usbDisconnectId = 0

    // Debounce bunyi USB: cap waktu putar terakhir per jenis.
    private var lastUsbConnectAt = 0L
    private var lastUsbDisconnectAt = 0L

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

        // Listener pool alarm dipasang SEBELUM load pertamanya
        // (pola yang sama dengan pool media di atas).
        alarmPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                val pending: Float?
                synchronized(alarmLoadedIds) { alarmLoadedIds.add(sampleId) }
                synchronized(alarmPendingVol) { pending = alarmPendingVol.remove(sampleId) }
                if (pending != null) {
                    alarmPool.play(sampleId, pending, pending, 1, 0, 1f)
                }
            }
        }
        usbConnectId = alarmPool.load(appContext, R.raw.usb_connect, 1)
        usbDisconnectId = alarmPool.load(appContext, R.raw.usb_disconnect, 1)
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

    private fun playAlarm(id: Int) {
        if (!enabled || id == 0) return
        val ready = synchronized(alarmLoadedIds) { alarmLoadedIds.contains(id) }
        if (ready) {
            alarmPool.play(id, USB_GAIN, USB_GAIN, 1, 0, 1f)
        } else {
            synchronized(alarmPendingVol) { alarmPendingVol[id] = USB_GAIN }
        }
    }

    /** Bunyi sambung USB (Hardware Insert Win10). Sekali per
     *  peristiwa attach — panggilan beruntun dari jalur deteksi
     *  mana pun dalam USB_DEBOUNCE_MS ditelan penjaga ini. */
    fun usbConnect() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastUsbConnectAt < USB_DEBOUNCE_MS) return
        lastUsbConnectAt = now
        playAlarm(usbConnectId)
    }

    /** Bunyi lepas USB (Hardware Remove Win10). Sekali per
     *  peristiwa detach, penjaga waktu terpisah dari sambung. */
    fun usbDisconnect() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastUsbDisconnectAt < USB_DEBOUNCE_MS) return
        lastUsbDisconnectAt = now
        playAlarm(usbDisconnectId)
    }

    companion object {
        /** Gain tetap suara USB (user 3 Des 15:31: statis
         *  SEDANG — file Win10 level puncaknya ±0,35/±0,26,
         *  jadi 0,7 tetap jelas tanpa mengagetkan; JANGAN
         *  dinaikkan ke 1,0 tanpa vonis user). */
        const val USB_GAIN = 0.7f

        /** Jendela debounce bunyi USB per jenis peristiwa. */
        const val USB_DEBOUNCE_MS = 1500L
    }
}
