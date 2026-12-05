package com.khajat.p661nrescue.usb

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Riwayat aksi nyata ke perangkat target (fitur 24 Nov 2026): setiap
 * flash / hapus / perintah / sideload / reboot yang selesai dicatat
 * ke satu file JSONL di penyimpanan privat aplikasi (maks 50 entri).
 * Format per baris: epochMs|aksi|detail|1/0. Bukan log tampilan —
 * ini catatan permanen yang tetap ada sesudah aplikasi ditutup.
 */
data class HistoryEntry(val time: Long, val action: String, val detail: String, val ok: Boolean)

object History {
    private const val FILE = "history.jsonl"
    private const val MAX_ENTRIES = 50

    fun record(context: Context, action: String, detail: String, ok: Boolean) {
        try {
            val file = File(context.filesDir, FILE)
            val clean = { s: String -> s.replace("|", " ").replace("\n", " ").take(120) }
            file.appendText("${System.currentTimeMillis()}|${clean(action)}|${clean(detail)}|${if (ok) 1 else 0}\n")
            val lines = file.readLines()
            if (lines.size > MAX_ENTRIES) {
                file.writeText(lines.takeLast(MAX_ENTRIES).joinToString("\n") + "\n")
            }
        } catch (_: Exception) {
        }
    }

    fun read(context: Context): List<HistoryEntry> {
        return try {
            val file = File(context.filesDir, FILE)
            if (!file.exists()) return emptyList()
            file.readLines().mapNotNull { line ->
                val p = line.split("|")
                if (p.size < 4) null
                else HistoryEntry(
                    p[0].toLongOrNull() ?: return@mapNotNull null,
                    p[1], p[2], p[3] == "1",
                )
            }.reversed()
        } catch (_: Exception) {
            emptyList()
        }
    }

    // v1.4.10 (audit #6): label waktu menyertakan TANGGAL — entri
    // lintas hari (History menyimpan 50 entri) tidak lagi terlihat
    // seperti kejadian hari ini hanya karena jamnya sama.
    fun timeLabel(time: Long): String =
        SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID")).format(Date(time))
}
