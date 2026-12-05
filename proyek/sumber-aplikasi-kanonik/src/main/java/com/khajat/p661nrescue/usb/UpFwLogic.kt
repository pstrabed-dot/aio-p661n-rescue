package com.khajat.p661nrescue.usb

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Logika murni fitur Up FW (v0.20) — sengaja TANPA dependensi Android
 * supaya bisa diuji offline di JVM biasa:
 *  1. Patch flags vbmeta (AVB) untuk menonaktifkan verity+verification.
 *  2. Parser + perencana potongan (resparse) image sparse Android untuk
 *     flash super.img yang ukurannya melebihi max-download-size.
 *
 * BELUM PERNAH DIUJI DI HP: logika ini baru terbukti lewat uji offline
 * (header sintetis), bukan lewat flash fisik ke P661N.
 */

// ---------------------------------------------------------------------------
// vbmeta (AVB)
// ---------------------------------------------------------------------------

object VbmetaPatch {
    /** Offset field flags (uint32 big-endian) di header vbmeta AVB. */
    const val FLAGS_OFFSET = 120

    /** Nilai flags 3 = HASHTREE_DISABLED (1) | VERIFICATION_DISABLED (2). */
    const val FLAGS_DISABLED: Int = 3

    const val HEADER_MIN = 128

    fun isAvb(header: ByteArray): Boolean =
        header.size >= 4 &&
            header[0] == 'A'.code.toByte() &&
            header[1] == 'V'.code.toByte() &&
            header[2] == 'B'.code.toByte() &&
            header[3] == '0'.code.toByte()

    fun readFlags(header: ByteArray): Int? {
        if (header.size < FLAGS_OFFSET + 4) return null
        return ByteBuffer.wrap(header, FLAGS_OFFSET, 4).order(ByteOrder.BIG_ENDIAN).int
    }

    /**
     * Mengembalikan SALINAN header dengan flags diset [FLAGS_DISABLED].
     * Byte lain tidak berubah. Null bila bukan AVB / header terlalu pendek.
     * File asli user tidak pernah disentuh — patch hanya di salinan ini.
     */
    fun patchHeader(header: ByteArray): ByteArray? {
        if (!isAvb(header) || header.size < FLAGS_OFFSET + 4) return null
        val copy = header.copyOf()
        ByteBuffer.wrap(copy, FLAGS_OFFSET, 4).order(ByteOrder.BIG_ENDIAN)
            .putInt(FLAGS_DISABLED)
        return copy
    }
}

/**
 * Stream pembungkus: 128 byte pertama dilewatkan lewat [VbmetaPatch]
 * (flags -> 3), sisanya mengalir apa adanya. Dipakai saat mengirim
 * vbmeta ke perangkat; file sumber tidak diubah.
 */
class VbmetaPatchingInputStream(private val delegate: InputStream) : InputStream() {
    private var head: ByteArrayInputStream? = null

    private fun ensureHead() {
        if (head != null) return
        val buf = ByteArray(VbmetaPatch.HEADER_MIN)
        var got = 0
        while (got < buf.size) {
            val n = delegate.read(buf, got, buf.size - got)
            if (n < 0) break
            got += n
        }
        val raw = buf.copyOf(got)
        head = ByteArrayInputStream(VbmetaPatch.patchHeader(raw) ?: raw)
    }

    override fun read(): Int {
        ensureHead()
        val h = head!!
        return if (h.available() > 0) h.read() else delegate.read()
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        ensureHead()
        val h = head!!
        if (h.available() > 0) return h.read(b, off, len)
        return delegate.read(b, off, len)
    }

    override fun close() {
        head?.close()
        delegate.close()
    }
}

// ---------------------------------------------------------------------------
// Sparse Android (untuk super.img)
// ---------------------------------------------------------------------------

object SparseFormat {
    const val MAGIC: Int = 0xED26FF3A.toInt()
    const val CHUNK_RAW: Int = 0xCAC1
    const val CHUNK_FILL: Int = 0xCAC2
    const val CHUNK_DONT_CARE: Int = 0xCAC3
    const val CHUNK_CRC32: Int = 0xCAC4
    const val FILE_HDR_SIZE = 28
    const val CHUNK_HDR_SIZE = 12
}

data class SparseChunkDesc(
    val type: Int,
    val blocks: Long,
    /** Offset byte data mentah chunk ini di file sumber (untuk RAW). */
    val dataOffset: Long,
    /** Nilai pengisi 4 byte untuk FILL. */
    val fillValue: Int = 0,
)

data class SparseInfo(
    val blkSz: Long,
    val totalBlks: Long,
    val chunks: List<SparseChunkDesc>,
) {
    val expandedSize: Long get() = blkSz * totalBlks
}

/** Membaca tepat [len] byte (atau kurang bila stream habis). */
private fun readFully(input: InputStream, len: Int): ByteArray {
    val buf = ByteArray(len)
    var got = 0
    while (got < len) {
        val n = input.read(buf, got, len - got)
        if (n < 0) break
        got += n
    }
    return buf.copyOf(got)
}

private fun skipFully(input: InputStream, count: Long): Boolean {
    var left = count
    while (left > 0) {
        val skipped = input.skip(left)
        if (skipped > 0) {
            left -= skipped
        } else {
            // skip() boleh mengembalikan 0; paksa maju dengan membaca.
            if (input.read() < 0) return false
            left -= 1
        }
    }
    return true
}

private fun le16(b: ByteArray, off: Int): Int =
    (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

private fun le32(b: ByteArray, off: Int): Long =
    (b[off].toLong() and 0xFF) or
        ((b[off + 1].toLong() and 0xFF) shl 8) or
        ((b[off + 2].toLong() and 0xFF) shl 16) or
        ((b[off + 3].toLong() and 0xFF) shl 24)

/** Cek cepat 4 byte pertama: apakah stream ini image sparse? */
fun peekIsSparse(openStream: () -> InputStream?): Boolean {
    val input = openStream() ?: return false
    return input.use {
        val magic = readFully(it, 4)
        magic.size == 4 && le32(magic, 0) == (SparseFormat.MAGIC.toLong() and 0xFFFFFFFFL)
    }
}

/**
 * Parse header + tabel chunk image sparse dari stream yang baru dibuka.
 * Data RAW tidak dibaca ke RAM — hanya offset-nya yang dicatat.
 * Mengembalikan null bila bukan sparse / format tidak masuk akal.
 */
fun parseSparse(openStream: () -> InputStream?): SparseInfo? {
    val input = openStream() ?: return null
    return input.use {
        var pos = 0L
        val hdr = readFully(it, SparseFormat.FILE_HDR_SIZE)
        pos += hdr.size
        if (hdr.size < SparseFormat.FILE_HDR_SIZE) return null
        if (le32(hdr, 0) != (SparseFormat.MAGIC.toLong() and 0xFFFFFFFFL)) return null
        val fileHdrSz = le16(hdr, 8)
        val chunkHdrSz = le16(hdr, 10)
        val blkSz = le32(hdr, 12)
        val totalBlks = le32(hdr, 16)
        val totalChunks = le32(hdr, 20)
        if (blkSz <= 0 || totalBlks <= 0 || totalChunks <= 0 || totalChunks > 1_000_000) return null
        if (fileHdrSz < SparseFormat.FILE_HDR_SIZE || chunkHdrSz < SparseFormat.CHUNK_HDR_SIZE) return null
        if (fileHdrSz > SparseFormat.FILE_HDR_SIZE) {
            if (!skipFully(it, (fileHdrSz - SparseFormat.FILE_HDR_SIZE).toLong())) return null
            pos += fileHdrSz - SparseFormat.FILE_HDR_SIZE
        }
        val chunks = ArrayList<SparseChunkDesc>()
        var blockSum = 0L
        for (i in 0 until totalChunks) {
            val chdr = readFully(it, SparseFormat.CHUNK_HDR_SIZE)
            pos += chdr.size
            if (chdr.size < SparseFormat.CHUNK_HDR_SIZE) return null
            val type = le16(chdr, 0)
            val blocks = le32(chdr, 4)
            val totalSz = le32(chdr, 8)
            if (chunkHdrSz > SparseFormat.CHUNK_HDR_SIZE) {
                if (!skipFully(it, (chunkHdrSz - SparseFormat.CHUNK_HDR_SIZE).toLong())) return null
                pos += chunkHdrSz - SparseFormat.CHUNK_HDR_SIZE
            }
            val dataLen = totalSz - chunkHdrSz
            if (dataLen < 0) return null
            when (type) {
                SparseFormat.CHUNK_RAW -> {
                    if (dataLen != blocks * blkSz) return null
                    chunks.add(SparseChunkDesc(type, blocks, pos))
                    if (!skipFully(it, dataLen)) return null
                }
                SparseFormat.CHUNK_FILL -> {
                    if (dataLen != 4L) return null
                    val fv = readFully(it, 4)
                    if (fv.size < 4) return null
                    chunks.add(
                        SparseChunkDesc(
                            type, blocks, pos,
                            ByteBuffer.wrap(fv).order(ByteOrder.LITTLE_ENDIAN).int,
                        )
                    )
                }
                SparseFormat.CHUNK_DONT_CARE -> {
                    if (dataLen != 0L) return null
                    chunks.add(SparseChunkDesc(type, blocks, pos))
                }
                SparseFormat.CHUNK_CRC32 -> {
                    // Chunk CRC32 (blocks harus 0) dibuang dari potongan
                    // hasil resparse — CRC-nya berlaku untuk image utuh,
                    // bukan untuk potongan. Checksum header potongan = 0.
                    if (dataLen != 4L) return null
                    if (!skipFully(it, dataLen)) return null
                }
                else -> return null
            }
            if (type != SparseFormat.CHUNK_CRC32) {
                blockSum += blocks
                pos += dataLen
            } else {
                pos += dataLen
            }
        }
        if (blockSum != totalBlks) return null
        SparseInfo(blkSz, totalBlks, chunks)
    }
}

/**
 * v1.4.13: baca [maxBytes] pertama HASIL EKSPANSI image sparse
 * (untuk pemeriksaan magic isi dua lapis di ImageMagicLogic).
 * Berjalan di atas tabel chunk parseSparse — RAW dibaca dari
 * offset file-nya, FILL diulang dari nilai pengisinya,
 * DONT_CARE dianggap nol. Mengembalikan null bila stream bukan
 * sparse yang sah / gagal dibaca; byte yang terkumpul kurang
 * dari maxBytes dikembalikan apa adanya.
 */
fun readSparseExpandedHead(openStream: () -> InputStream?, maxBytes: Int): ByteArray? {
    val info = parseSparse(openStream) ?: return null
    val out = java.io.ByteArrayOutputStream()
    for (chunk in info.chunks) {
        if (out.size() >= maxBytes) break
        val chunkBytes = chunk.blocks * info.blkSz
        val take = minOf(chunkBytes, (maxBytes - out.size()).toLong())
        if (take <= 0) continue
        when (chunk.type) {
            SparseFormat.CHUNK_RAW -> {
                // Stream SEGAR per chunk RAW: dataOffset bersifat
                // absolut dari awal file.
                val input = openStream() ?: return out.toByteArray()
                input.use {
                    var toSkip = chunk.dataOffset
                    while (toSkip > 0) {
                        val skipped = it.skip(toSkip)
                        if (skipped <= 0) break
                        toSkip -= skipped
                    }
                    var remaining = take
                    val buf = ByteArray(8192)
                    while (remaining > 0) {
                        val n = it.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                        if (n < 0) break
                        out.write(buf, 0, n)
                        remaining -= n
                    }
                }
            }
                SparseFormat.CHUNK_FILL -> {
                    val fv = chunk.fillValue
                    val fill = byteArrayOf(
                        (fv and 0xFF).toByte(), ((fv shr 8) and 0xFF).toByte(),
                        ((fv shr 16) and 0xFF).toByte(), ((fv shr 24) and 0xFF).toByte(),
                    )
                    var remaining = take
                    while (remaining > 0) {
                        val n = minOf(4, remaining.toInt())
                        out.write(fill, 0, n)
                        remaining -= n
                    }
                }
            else -> {
                // DONT_CARE / CRC32: nol.
                var remaining = take
                val zeros = ByteArray(8192)
                while (remaining > 0) {
                    val n = minOf(zeros.size.toLong(), remaining).toInt()
                    out.write(zeros, 0, n)
                    remaining -= n
                }
            }
        }
    }
    return out.toByteArray()
}

// ---------------------------------------------------------------------------
// Resparse: memotong image sparse menjadi potongan sparse yang sah,
// masing-masing <= maxDownloadSize, untuk dikirim download+flash berulang.
// Setiap potongan mempertahankan total_blks ASLI dan diawali chunk
// DONT_CARE sebesar blok yang sudah terkirim — itulah mekanisme
// fastboot (resparse di AOSP) supaya potongan ke-2 dst. menulis di
// offset yang benar, bukan menimpa dari blok 0 lagi.
// ---------------------------------------------------------------------------

data class OutChunk(
    val type: Int,
    val blocks: Long,
    /** Indeks chunk sumber (untuk RAW/FILL/DONT_CARE). */
    val srcIndex: Int,
    /** Offset blok di dalam chunk sumber tempat potongan ini mulai. */
    val srcBlockOffset: Long,
    val fillValue: Int = 0,
)

data class SparsePiece(
    /** Blok pertama (di image penuh) yang dicakup potongan ini. */
    val startBlock: Long,
    val chunks: List<OutChunk>,
    /** Ukuran serial persis potongan ini dalam byte (yang dikirim ke download:). */
    val serializedSize: Long,
    /** Total blok data yang dicakup potongan ini. */
    val blocks: Long,
)

private fun outChunkCost(type: Int, blocks: Long, blkSz: Long): Long =
    SparseFormat.CHUNK_HDR_SIZE + when (type) {
        SparseFormat.CHUNK_RAW -> blocks * blkSz
        SparseFormat.CHUNK_FILL -> 4L
        else -> 0L
    }

/**
 * Menyusun rencana potongan. Null bila tidak mungkin (satu blok RAW
 * saja sudah melebihi batas unduh, atau batas tidak masuk akal).
 */
fun planSparsePieces(info: SparseInfo, maxDownloadSize: Long): List<SparsePiece>? {
    if (maxDownloadSize < SparseFormat.FILE_HDR_SIZE + SparseFormat.CHUNK_HDR_SIZE + info.blkSz) {
        return null
    }
    val pieces = mutableListOf<SparsePiece>()
    var curChunks = mutableListOf<OutChunk>()
    var curStartBlock = 0L
    var curBlocks = 0L
    var curSize = 0L // dihitung ulang oleh pieceSize()
    var expandedPos = 0L // blok berikutnya yang belum masuk potongan

    fun pieceSize(startBlock: Long, chunks: List<OutChunk>): Long {
        var s = SparseFormat.FILE_HDR_SIZE.toLong()
        if (startBlock > 0) s += SparseFormat.CHUNK_HDR_SIZE
        for (c in chunks) s += outChunkCost(c.type, c.blocks, info.blkSz)
        return s
    }

    fun flush() {
        if (curChunks.isEmpty()) return
        pieces.add(SparsePiece(curStartBlock, curChunks.toList(), pieceSize(curStartBlock, curChunks), curBlocks))
        curChunks = mutableListOf()
        curBlocks = 0
        curSize = 0
    }

    for ((idx, chunk) in info.chunks.withIndex()) {
        var remaining = chunk.blocks
        var offsetInChunk = 0L
        while (remaining > 0) {
            if (curChunks.isEmpty()) curStartBlock = expandedPos
            val base = pieceSize(curStartBlock, curChunks)
            val budget = maxDownloadSize - base - SparseFormat.CHUNK_HDR_SIZE
            val take: Long = when (chunk.type) {
                SparseFormat.CHUNK_RAW -> {
                    val afford = budget / info.blkSz
                    if (afford <= 0) {
                        if (curChunks.isEmpty()) return null
                        flush()
                        continue
                    }
                    minOf(remaining, afford)
                }
                SparseFormat.CHUNK_FILL -> {
                    if (budget < 4) {
                        if (curChunks.isEmpty()) return null
                        flush()
                        continue
                    }
                    remaining
                }
                else -> {
                    // DONT_CARE: data 0 byte, TAPI header chunk-nya
                    // tetap 12 byte. v1.3.0 (audit): budget sudah
                    // dikurangi CHUNK_HDR_SIZE oleh pemanggil; bila
                    // budget negatif (potongan sebelumnya pas penuh),
                    // chunk ini WAJIB membuka potongan baru — dulu ia
                    // ditambahkan tanpa cek sehingga serializedSize
                    // bisa maxDownloadSize + 12.
                    if (budget < 0) {
                        if (curChunks.isEmpty()) return null
                        flush()
                        continue
                    }
                    remaining
                }
            }
            curChunks.add(OutChunk(chunk.type, take, idx, offsetInChunk, chunk.fillValue))
            curBlocks += take
            curSize = pieceSize(curStartBlock, curChunks)
            remaining -= take
            offsetInChunk += take
            expandedPos += take
            if (take == 0L) return null // pengaman anti loop tak berujung
        }
    }
    flush()
    return pieces
}

/** Header sparse (28 byte, little-endian) untuk satu potongan. */
private fun pieceHeader(info: SparseInfo, piece: SparsePiece): ByteArray {
    val totalChunks = piece.chunks.size + if (piece.startBlock > 0) 1 else 0
    val buf = ByteBuffer.allocate(SparseFormat.FILE_HDR_SIZE).order(ByteOrder.LITTLE_ENDIAN)
    buf.putInt(SparseFormat.MAGIC)
    buf.putShort(1) // major
    buf.putShort(0) // minor
    buf.putShort(SparseFormat.FILE_HDR_SIZE.toShort())
    buf.putShort(SparseFormat.CHUNK_HDR_SIZE.toShort())
    buf.putInt(info.blkSz.toInt())
    buf.putInt(info.totalBlks.toInt()) // total_blks ASLI dipertahankan
    buf.putInt(totalChunks)
    buf.putInt(0) // checksum: 0 = tidak diverifikasi
    return buf.array()
}

private fun chunkHeader(type: Int, blocks: Long, totalSz: Long): ByteArray {
    val buf = ByteBuffer.allocate(SparseFormat.CHUNK_HDR_SIZE).order(ByteOrder.LITTLE_ENDIAN)
    buf.putShort(type.toShort())
    buf.putShort(0)
    buf.putInt(blocks.toInt())
    buf.putInt(totalSz.toInt())
    return buf.array()
}

/**
 * Stream yang menserialkan SATU potongan sparse dari file sumber.
 * Data RAW dibaca malas (lazy) dari sumber lewat offset — file GB-an
 * tidak pernah dimuat utuh ke RAM.
 */
class SparsePieceInputStream(
    private val info: SparseInfo,
    private val piece: SparsePiece,
    private val openSource: () -> InputStream?,
) : InputStream() {

    private sealed interface Seg {
        class Bytes(val data: ByteArray) : Seg
        class Raw(val dataOffset: Long, val length: Long) : Seg
    }

    private val segments: List<Seg> by lazy { buildSegments() }
    private var segIndex = 0
    private var segPos = 0L
    private var rawStream: InputStream? = null

    private fun buildSegments(): List<Seg> {
        val segs = mutableListOf<Seg>()
        segs.add(Seg.Bytes(pieceHeader(info, piece)))
        if (piece.startBlock > 0) {
            segs.add(
                Seg.Bytes(
                    chunkHeader(
                        SparseFormat.CHUNK_DONT_CARE, piece.startBlock,
                        SparseFormat.CHUNK_HDR_SIZE.toLong(),
                    )
                )
            )
        }
        for (out in piece.chunks) {
            val src = info.chunks[out.srcIndex]
            when (out.type) {
                SparseFormat.CHUNK_RAW -> {
                    val bytes = out.blocks * info.blkSz
                    segs.add(
                        Seg.Bytes(
                            chunkHeader(
                                SparseFormat.CHUNK_RAW, out.blocks,
                                SparseFormat.CHUNK_HDR_SIZE + bytes,
                            )
                        )
                    )
                    segs.add(
                        Seg.Raw(
                            src.dataOffset + out.srcBlockOffset * info.blkSz,
                            bytes,
                        )
                    )
                }
                SparseFormat.CHUNK_FILL -> {
                    segs.add(
                        Seg.Bytes(
                            chunkHeader(
                                SparseFormat.CHUNK_FILL, out.blocks,
                                SparseFormat.CHUNK_HDR_SIZE + 4L,
                            )
                        )
                    )
                    val fv = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
                        .putInt(out.fillValue).array()
                    segs.add(Seg.Bytes(fv))
                }
                else -> { // DONT_CARE
                    segs.add(
                        Seg.Bytes(
                            chunkHeader(
                                SparseFormat.CHUNK_DONT_CARE, out.blocks,
                                SparseFormat.CHUNK_HDR_SIZE.toLong(),
                            )
                        )
                    )
                }
            }
        }
        return segs
    }

    private fun segLength(seg: Seg): Long = when (seg) {
        is Seg.Bytes -> seg.data.size.toLong()
        is Seg.Raw -> seg.length
    }

    private fun ensureRaw(seg: Seg.Raw): InputStream? {
        if (rawStream == null) {
            val input = openSource() ?: return null
            if (!skipFully(input, seg.dataOffset)) {
                input.close()
                return null
            }
            rawStream = input
        }
        return rawStream
    }

    override fun read(): Int {
        val one = ByteArray(1)
        val n = read(one, 0, 1)
        return if (n < 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        while (segIndex < segments.size) {
            val seg = segments[segIndex]
            val segLen = segLength(seg)
            if (segPos >= segLen) {
                segIndex++
                segPos = 0
                rawStream?.close()
                rawStream = null
                continue
            }
            val want = minOf(len.toLong(), segLen - segPos).toInt()
            return when (seg) {
                is Seg.Bytes -> {
                    System.arraycopy(seg.data, segPos.toInt(), b, off, want)
                    segPos += want
                    want
                }
                is Seg.Raw -> {
                    val input = ensureRaw(seg) ?: return -1
                    val n = input.read(b, off, want)
                    if (n < 0) return -1
                    segPos += n
                    n
                }
            }
        }
        return -1
    }

    override fun close() {
        rawStream?.close()
        rawStream = null
    }
}
