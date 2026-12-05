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
 * - pop / boing: ketukan gerak banner animasi pembuka (v1.4.5).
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
 *
 * v1.4.5 (perintah user 2 Des 19:48: di v1.4.4 terpasang suara
 * ketukan "belum ada" — tidak terdengar sama sekali di HP user).
 * DIAGNOSIS dari kode v1.4.4, tiga sebab senyap:
 *  1. AudioAttributes memakai USAGE_ASSISTANCE_SONIFICATION —
 *     jalur sonification di banyak ROM (termasuk MTK) volumenya
 *     teredam jauh / mengikuti kanal aksesibilitas, bukan kanal
 *     media yang diatur tombol volume harian user. Ini sebab
 *     sistematisnya: semua bunyi lemah sejak awal.
 *  2. pool.load() itu ASINKRON dan v1.4.4 TIDAK memasang
 *     OnLoadCompleteListener dan TIDAK menjaga status muat:
 *     play() yang dipanggil sebelum muat selesai gagal diam-diam
 *     (mengembalikan 0, tanpa bunyi, tanpa galat).
 *  3. Volume putar tap 0,9 / success-error 0,75 di atas stream
 *     yang sudah teredam — tidak cukup mengangkat bunyi.
 * PERBAIKAN v1.4.5:
 *  - Usage diganti USAGE_MEDIA (stream media, volume penuh yang
 *    dikendalikan tombol volume perangkat), content type tetap
 *    SONIFICATION.
 *  - OnLoadCompleteListener dipasang SEBELUM load: status muat
 *    tiap sampel dicatat; play() hanya memutar bila sampel sudah
 *    termuat — bila belum, permintaan DICATAT sebagai pending
 *    dan diputar SEKALI begitu muat selesai (tidak hilang).
 *  - Volume efektif penuh: tap 1,0; success/error 0,9; pop 1,0;
 *    boing 0,95.
 *  - Aset baru pop.ogg & boing.ogg (sintesis ffmpeg sendiri,
 *    gaya Material: pop = chirp naik 520→890 Hz 140 ms; boing =
 *    sapuan turun 260→120 Hz 350 ms) untuk ketukan gerak banner
 *    animasi pembuka; coreLoaded() membuka gerbang mulai animasi
 *    supaya tidak ada bunyi yang jatuh ke jalur belum-muat.
 * Aset tap.ogg TIDAK diganti (hash tetap 31fbed00…): yang salah
 * di v1.4.4 adalah jalur putarnya, bukan asetnya.
 */
class Sfx(context: Context) {
    private val appContext = context.applicationContext

    /** Selalu aktif — tidak ada saklar. */
    val enabled: Boolean = true

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(5)
        .setAudioAttributes(
            AudioAttributes.Builder()
                // v1.4.5: stream MEDIA (bukan ASSISTANCE_SONIFICATION
                // yang teredam di ROM MTK — diagnosis senyap v1.4.4).
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    // v1.4.5: status muat per sampel + antrean pending. load()
    // SoundPool asinkron; tanpa ini play() awal gagal diam-diam.
    private val loadedIds = mutableSetOf<Int>()
    private val pendingVol = mutableMapOf<Int, Float>()

    private var tapId = 0
    private var successId = 0
    private var errorId = 0
    private var popId = 0
    private var boingId = 0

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
        tapId = pool.load(appContext, R.raw.tap, 1)
        successId = pool.load(appContext, R.raw.success, 1)
        errorId = pool.load(appContext, R.raw.error, 1)
        popId = pool.load(appContext, R.raw.pop, 1)
        boingId = pool.load(appContext, R.raw.boing, 1)
    }

    /** v1.4.5: true bila SEMUA sampel sudah termuat — gerbang
     *  mulai banner animasi (perintah user 19:56: animasi tidak
     *  boleh bisu; bunyi pertamanya tidak boleh jatuh sebelum
     *  load selesai). */
    fun coreLoaded(): Boolean = synchronized(loadedIds) {
        loadedIds.containsAll(listOf(tapId, successId, errorId, popId, boingId))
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

    fun tap() {
        play(tapId, 1f)
    }

    fun success() {
        play(successId, 0.9f)
    }

    fun error() {
        play(errorId, 0.9f)
    }

    /** v1.4.5: ketukan naik pendek — lingkaran masuk, baris teks
     *  muncul (banner animasi pembuka). */
    fun pop() {
        play(popId, 1f)
    }

    /** v1.4.5: sapuan pegas turun — tumpukan lingkaran bermuka
     *  memenuhi layar (banner animasi pembuka). */
    fun boing() {
        play(boingId, 0.95f)
    }
}
