package com.khajat.p661nrescue.usb

import android.content.Context
import java.io.File

/**
 * v1.1.1 — Penyimpanan persisten log tab BROM.
 *
 * Latar: pada tes perangkat v1.1.0 (28 Nov 2026) bukti sesi hilang
 * karena aplikasi ditutup user sebelum log sempat di-screenshot.
 * Sekarang setiap baris log tab BROM juga ditambahkan (append) ke
 * berkas di penyimpanan internal aplikasi, dan saat tab BROM dibuka
 * isi berkas dimuat sekali ke panel log — bukti sesi bertahan walau
 * aplikasi ditutup.
 *
 * Sederhana & tahan banting sesuai desainnya: append-only, semua
 * kesalahan IO ditelan diam-diam (log persisten tidak boleh pernah
 * menjatuhkan alur USB). Bendera [preloaded] hidup di memori proses:
 * pemuatan awal terjadi sekali per proses aplikasi, bukan tiap
 * tab BROM tersusun ulang.
 */
object BromLogStore {
    const val FILE_NAME = "brom-log.txt"

    @Volatile
    var preloaded: Boolean = false
        private set

    private fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    /**
     * v1.3.0 (audit H-5): berkas log dulu tumbuh tanpa batas. Batas
     * 512 KiB; sekali melewati batas, baris tertua dibuang sampai
     * tersisa ±75% — bukti sesi terbaru (yang paling penting untuk
     * vonis) selalu bertahan.
     */
    private const val MAX_BYTES = 512 * 1024

    /** Tambahkan satu baris ke berkas log. Kegagalan IO diabaikan diam-diam. */
    fun append(context: Context, line: String) {
        try {
            val f = file(context)
            f.appendText(line + "\n")
            if (f.length() > MAX_BYTES) {
                val lines = f.readLines()
                val kept = mutableListOf<String>()
                var size = 0
                for (l in lines.asReversed()) {
                    size += l.length + 1
                    if (size > MAX_BYTES * 3 / 4) break
                    kept.add(l)
                }
                f.writeText(kept.asReversed().joinToString("\n") + "\n")
            }
        } catch (e: Exception) {
            // Diam: jalur log utama (panel) tetap jalan tanpa berkas.
        }
    }

    /** Seluruh isi berkas sebagai daftar baris (kosong bila belum ada / gagal baca). */
    fun readLines(context: Context): List<String> = try {
        val f = file(context)
        if (f.exists()) f.readLines().filter { it.isNotBlank() } else emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    /**
     * Muat isi berkas ke [sink] SEKALI per proses (panggilan berikutnya
     * tidak melakukan apa-apa). Mengembalikan jumlah baris yang dimuat.
     */
    fun preloadOnce(context: Context, sink: (String) -> Unit): Int {
        if (preloaded) return 0
        preloaded = true
        val lines = readLines(context)
        lines.forEach(sink)
        return lines.size
    }

    /** Kosongkan berkas (tombol Bersihkan di panel log) + izinkan pemuatan ulang. */
    fun clear(context: Context) {
        try {
            file(context).delete()
        } catch (e: Exception) {
            // Diam.
        }
        preloaded = false
    }
}
