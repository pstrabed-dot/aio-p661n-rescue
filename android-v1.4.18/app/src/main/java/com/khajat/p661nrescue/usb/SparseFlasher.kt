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
            log("super.img could not be parsed as a sparse image.")
            return false
        }
        log(
             "Sparse: block ${info.blkSz} bytes x ${info.totalBlks} = ${info.expandedSize} bytes expanded, " +
                "${info.chunks.size} source chunks."
        )
        val maxDl = client.maxDownloadSize() ?: run {
            log("max-download-size could not be read — using the conservative fallback of ${FALLBACK_MAX_DOWNLOAD} bytes.")
            FALLBACK_MAX_DOWNLOAD
        }
        log("max-download-size in use: $maxDl bytes.")
        val pieces = planSparsePieces(info, maxDl) ?: run {
            log("CANCELLED: could not split the sparse image — a single block alone exceeds the device download limit.")
            return false
        }
        log("Sparse split into ${pieces.size} pieces (each <= max-download-size).")
        var doneExpanded = 0L
        for ((i, piece) in pieces.withIndex()) {
            log(
                 "Piece ${i + 1}/${pieces.size}: ${piece.serializedSize} bytes, " +
                    "starting at block ${piece.startBlock}, ${piece.blocks} blocks."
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
                log("Piece ${i + 1}/${pieces.size} FAILED — super flash stopped. Earlier pieces are already written; repeat the super step from the start after fixing the problem.")
                return false
            }
            doneExpanded += pieceExpanded
            onProgress(doneExpanded, info.expandedSize)
        }
        log("All ${pieces.size} sparse pieces were sent and answered OKAY.")
        return true
    }
}
