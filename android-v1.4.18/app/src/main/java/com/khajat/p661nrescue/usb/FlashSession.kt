package com.khajat.p661nrescue.usb

import java.io.File

/**
 * Persistensi sesi flash (v0.27, perbaikan audit total F5 /
 * lubang #5) — SENGAJA murni java.io (tanpa dependensi Android)
 * supaya logika baca/tulisnya bisa diuji offline di JVM.
 *
 * Latar: sampai v0.26 seluruh state wizard hanya hidup di memori
 * proses (remember). Bila aplikasi mati di tengah full flash
 * (OOM, host reboot, dsb.), tidak ada resume dan TIDAK ADA catatan
 * langkah mana yang sudah tertulis — perangkat tertinggal setengah
 * ter-flash tanpa peta.
 *
 * Yang disediakan kelas ini BUKAN resume otomatis: hanya catatan
 * tahan-proses. Setiap langkah wizard yang selesai/gagal ditulis
 * ke flash-session.jsonl di filesDir aplikasi; saat aplikasi
 * dibuka dan sesi terakhir tidak punya baris END, Home menampilkan
 * kartu "Sesi flash terputus" berisi langkah terakhir yang tercatat
 * + peringatan untuk tidak mengulang buta.
 *
 * Format per baris (dipisah '|', bidang dibersihkan dari '|' &
 * newline, selaras gaya History):
 *   START|<epochMs>|<nama wizard>
 *   STEP|<epochMs>|<nama langkah>|<target>|<1/0>
 *   END|<epochMs>|<1/0>
 * Hanya SATU sesi yang disimpan: start() menimpa file.
 */
data class FlashSessionStep(val time: Long, val step: String, val target: String, val ok: Boolean)

data class FlashSessionInfo(
    val wizard: String,
    val startedAt: Long,
    val steps: List<FlashSessionStep>,
    /** True bila sesi punya baris END (selesai normal atau berhenti
     *  di kegagalan yang tercatat) — sesi seperti ini TIDAK dianggap
     *  terputus. */
    val finished: Boolean,
    val finishedOk: Boolean,
)

object FlashSession {
    const val FILE_NAME = "flash-session.jsonl"

    private fun clean(s: String): String = s.replace("|", " ").replace("\n", " ").take(120)

    /** Mulai sesi baru: file ditimpa dengan satu baris START. */
    fun start(file: File, wizard: String) {
        try {
            file.writeText("START|${System.currentTimeMillis()}|${clean(wizard)}\n")
        } catch (_: Exception) {
        }
    }

    /** Catat satu langkah yang baru selesai (atau baru gagal). */
    fun step(file: File, step: String, target: String, ok: Boolean) {
        try {
            file.appendText(
                "STEP|${System.currentTimeMillis()}|${clean(step)}|${clean(target)}|${if (ok) 1 else 0}\n"
            )
        } catch (_: Exception) {
        }
    }

    /** Tutup sesi: wizard selesai penuh atau berhenti tercatat. */
    fun end(file: File, ok: Boolean) {
        try {
            file.appendText("END|${System.currentTimeMillis()}|${if (ok) 1 else 0}\n")
        } catch (_: Exception) {
        }
    }

    /** Hapus catatan sesi (dipakai tombol "sudah diperiksa" di Home). */
    fun clear(file: File) {
        try {
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }

    /**
     * Baca sesi dari file. Null bila tidak ada file / tidak ada
     * baris START yang sah. Baris rusak dilewati apa adanya — catatan
     * yang selamat sebagian tetap lebih berguna daripada tidak ada.
     */
    fun read(file: File): FlashSessionInfo? {
        return try {
            if (!file.exists()) return null
            parse(file.readLines())
        } catch (_: Exception) {
            null
        }
    }

    /** Inti parser (murni, teruji offline). */
    fun parse(lines: List<String>): FlashSessionInfo? {
        var wizard: String? = null
        var startedAt = 0L
        val steps = mutableListOf<FlashSessionStep>()
        var finished = false
        var finishedOk = false
        for (line in lines) {
            val p = line.split("|")
            when (p.getOrNull(0)) {
                "START" -> {
                    if (p.size >= 3) {
                        startedAt = p[1].toLongOrNull() ?: 0L
                        wizard = p[2]
                        steps.clear()
                        finished = false
                        finishedOk = false
                    }
                }
                "STEP" -> {
                    if (wizard != null && p.size >= 5) {
                        steps.add(
                            FlashSessionStep(
                                p[1].toLongOrNull() ?: 0L, p[2], p[3], p[4] == "1",
                            )
                        )
                    }
                }
                "END" -> {
                    if (wizard != null && p.size >= 3) {
                        finished = true
                        finishedOk = p[2] == "1"
                    }
                }
            }
        }
        val w = wizard ?: return null
        return FlashSessionInfo(w, startedAt, steps, finished, finishedOk)
    }
}
