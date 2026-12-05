package com.khajat.p661nrescue.usb

import java.io.InputStream

/**
 * Pengirim super.img sparse (Up FW langkah 3, v0.20).
 *
 * super.img stok umumnya sparse dan berukuran GB-an — jauh di atas
 * max-download-size perangkat, jadi flash() biasa menolaknya. Kelas
 * ini memotongnya menjadi potongan sparse yang sah (lihat
 * [planSparsePieces]) lalu mengirim download+flash:super berulang,
 * berhenti pada kegagalan pertama.
 *
 * BELUM PERNAH DIUJI DI HP: mekanisme ini mengikuti cara resparse
 * fastboot AOSP dan terbukti hanya lewat uji parser offline.
 */
class SparseFlasher(
    private val client: FastbootClient,
    private val log: (String) -> Unit,
) {
    companion object {
        /** Cadangan konservatif bila getvar max-download-size gagal dibaca. */
        const val FALLBACK_MAX_DOWNLOAD: Long = 64L * 1024 * 1024
    }

    /**
     * Flash [partition] dari image sparse yang dibuka lewat [openStream].
     * [onProgress] menerima (byte ekspansi terkirim, total byte ekspansi).
     * Mengembalikan true hanya bila SEMUA potongan dijawab OKAY.
     */
    fun flashSparse(
        partition: String,
        openStream: () -> InputStream?,
        onProgress: (sentExpanded: Long, totalExpanded: Long) -> Unit,
    ): Boolean {
        val info = parseSparse(openStream) ?: run {
            log("super.img tidak bisa di-parse sebagai image sparse.")
            return false
        }
        log(
            "Sparse: blok ${info.blkSz} byte x ${info.totalBlks} = ${info.expandedSize} byte ekspansi, " +
                "${info.chunks.size} chunk sumber."
        )
        val maxDl = client.maxDownloadSize() ?: run {
            log("max-download-size tidak terbaca — memakai cadangan konservatif ${FALLBACK_MAX_DOWNLOAD} byte.")
            FALLBACK_MAX_DOWNLOAD
        }
        log("max-download-size dipakai: $maxDl byte.")
        val pieces = planSparsePieces(info, maxDl) ?: run {
            log("DIBATALKAN: tidak bisa memotong sparse — satu blok saja melebihi batas unduh perangkat.")
            return false
        }
        log("Sparse dipotong menjadi ${pieces.size} potongan (masing-masing <= max-download-size).")
        var doneExpanded = 0L
        for ((i, piece) in pieces.withIndex()) {
            log(
                "Potongan ${i + 1}/${pieces.size}: ${piece.serializedSize} byte, " +
                    "mulai blok ${piece.startBlock}, ${piece.blocks} blok."
            )
            val pieceExpanded = piece.blocks * info.blkSz
            val ok = client.flash(
                partition, piece.serializedSize,
                { SparsePieceInputStream(info, piece, openStream) },
            ) { sent ->
                // Kemajuan di dalam potongan diskalakan ke byte ekspansi
                // potongan ini (pendekatan — ukuran serial != ekspansi).
                val frac = if (piece.serializedSize > 0) sent.toDouble() / piece.serializedSize else 0.0
                onProgress(doneExpanded + (pieceExpanded * frac).toLong(), info.expandedSize)
            }
            if (!ok) {
                log("Potongan ${i + 1}/${pieces.size} GAGAL — flash super berhenti. Potongan sebelumnya sudah tertulis; ulangi langkah super dari awal sesudah masalah diperbaiki.")
                return false
            }
            doneExpanded += pieceExpanded
            onProgress(doneExpanded, info.expandedSize)
        }
        log("Semua ${pieces.size} potongan sparse terkirim dan dijawab OKAY.")
        return true
    }
}
