import com.khajat.p661nrescue.usb.*
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random

var failures = 0
fun check(name: String, cond: Boolean, detail: String = "") {
    println((if (cond) "PASS" else "FAIL") + "  " + name + if (detail.isNotEmpty()) "  [$detail]" else "")
    if (!cond) failures++
}

fun leBB(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

fun main() {
    // ---------- (a) patch vbmeta pada header AVB sintetis ----------
    val rnd = Random(42)
    val header = ByteArray(256) { rnd.nextInt(256).toByte() }
    System.arraycopy("AVB0".toByteArray(), 0, header, 0, 4)
    // flags awal = 0 (big-endian di offset 120)
    for (i in 120..123) header[i] = 0
    val original = header.copyOf()
    val patched = VbmetaPatch.patchHeader(header)!!
    check("vbmeta: patchHeader tidak null untuk AVB", true)
    check(
        "vbmeta: flags menjadi 3 (BE di offset 120)",
        patched[120].toInt() == 0 && patched[121].toInt() == 0 && patched[122].toInt() == 0 && patched[123].toInt() == 3,
        "bytes=${patched.slice(120..123).map { it.toInt() and 0xFF }}",
    )
    var diffCount = 0
    for (i in header.indices) if (patched[i] != original[i]) diffCount++
    check("vbmeta: tepat 1 byte berubah (byte ke-123: 0->3), byte lain identik", diffCount == 1, "diff=$diffCount")
    check("vbmeta: header asli tidak ikut berubah", header.contentEquals(original))
    val notAvb = ByteArray(256) { 7 }
    check("vbmeta: non-AVB ditolak (null)", VbmetaPatch.patchHeader(notAvb) == null)
    check("vbmeta: readFlags membaca flags lama=0", VbmetaPatch.readFlags(original) == 0)
    check("vbmeta: readFlags membaca flags baru=3", VbmetaPatch.readFlags(patched) == 3)

    // Stream patcher pada file vbmeta sintetis 1000 byte
    val img = ByteArray(1000) { rnd.nextInt(256).toByte() }
    System.arraycopy("AVB0".toByteArray(), 0, img, 0, 4)
    for (i in 120..123) img[i] = 0
    val imgOrig = img.copyOf()
    val outBytes = VbmetaPatchingInputStream(ByteArrayInputStream(img)).readAllBytes()
    check("vbmeta stream: ukuran output sama", outBytes.size == img.size)
    check(
        "vbmeta stream: flags terpatch=3, byte lain identik",
        outBytes[123].toInt() == 3 && outBytes.indices.all { i -> i == 123 || outBytes[i] == imgOrig[i] },
    )
    check("vbmeta stream: file sumber tidak berubah", img.contentEquals(imgOrig))

    // ---------- (b) sparse sintetis: parse + resparse + ekspansi ----------
    val blkSz = 4096
    val raw1 = ByteArray(3 * blkSz) { (it % 251).toByte() }
    val raw2 = ByteArray(2 * blkSz) { (255 - it % 253).toByte() }
    val fillValue = 0xAABBCCDD.toInt()
    // chunk: RAW 3, FILL 2, DONT_CARE 1, RAW 2, CRC32 0  => total 8 blok
    val totalBlks = 8
    val chunksBytes = mutableListOf<ByteArray>()
    fun chunkHdr(type: Int, blocks: Int, totalSz: Int): ByteArray {
        val b = leBB(12); b.putShort(type.toShort()); b.putShort(0); b.putInt(blocks); b.putInt(totalSz); return b.array()
    }
    chunksBytes.add(chunkHdr(0xCAC1, 3, 12 + raw1.size)); chunksBytes.add(raw1)
    val fv = leBB(4); fv.putInt(fillValue)
    chunksBytes.add(chunkHdr(0xCAC2, 2, 16)); chunksBytes.add(fv.array())
    chunksBytes.add(chunkHdr(0xCAC3, 1, 12))
    chunksBytes.add(chunkHdr(0xCAC1, 2, 12 + raw2.size)); chunksBytes.add(raw2)
    chunksBytes.add(chunkHdr(0xCAC4, 0, 16)); chunksBytes.add(byteArrayOf(1, 2, 3, 4))
    val hdr = leBB(28)
    hdr.putInt(0xED26FF3A.toInt()); hdr.putShort(1); hdr.putShort(0)
    hdr.putShort(28); hdr.putShort(12); hdr.putInt(blkSz); hdr.putInt(totalBlks)
    hdr.putInt(5); hdr.putInt(0)
    val sparseFile = File("/tmp/upfw-test/super-synth.img")
    sparseFile.outputStream().use { o ->
        o.write(hdr.array()); chunksBytes.forEach { o.write(it) }
    }
    // Ekspansi yang diharapkan (dihitung independen dari konstruksi di atas)
    val expected = ByteArray(totalBlks * blkSz)
    System.arraycopy(raw1, 0, expected, 0, raw1.size)
    val fillBytes = fv.array()
    for (blk in 3 until 5) for (i in 0 until blkSz) expected[blk * blkSz + i] = fillBytes[i % 4]
    // blok 5 = DONT_CARE -> nol
    System.arraycopy(raw2, 0, expected, 6 * blkSz, raw2.size)

    check("sparse: peekIsSparse true", peekIsSparse { FileInputStream(sparseFile) })
    val info = parseSparse { FileInputStream(sparseFile) }
    check("sparse: parseSparse tidak null", info != null)
    info!!
    check("sparse: blkSz/totalBlks benar", info.blkSz == blkSz.toLong() && info.totalBlks == totalBlks.toLong())
    check("sparse: 4 chunk data (CRC dibuang)", info.chunks.size == 4, "chunks=${info.chunks.size}")
    check("sparse: expandedSize benar", info.expandedSize == (totalBlks * blkSz).toLong())

    val maxDl = 15000L
    val pieces = planSparsePieces(info, maxDl)
    check("sparse: rencana potongan tidak null", pieces != null)
    pieces!!
    check("sparse: jumlah potongan > 1", pieces.size > 1, "pieces=${pieces.size}")
    check("sparse: semua potongan <= maxDl (rencana)", pieces.all { it.serializedSize <= maxDl }, pieces.map { it.serializedSize }.toString())
    check("sparse: total blok potongan = totalBlks", pieces.sumOf { it.blocks } == totalBlks.toLong())
    var expectStart = 0L
    var startOk = true
    for (p in pieces) { if (p.startBlock != expectStart) startOk = false; expectStart += p.blocks }
    check("sparse: startBlock potongan berurutan tanpa celah", startOk, pieces.map { it.startBlock }.toString())

    // Serialkan tiap potongan, terapkan ke cakram virtual, bandingkan.
    val disk = ByteArray(totalBlks * blkSz)
    var serialSizesOk = true
    for (piece in pieces) {
        val bytes = SparsePieceInputStream(info, piece) { FileInputStream(sparseFile) }.readAllBytes()
        if (bytes.size.toLong() != piece.serializedSize) serialSizesOk = false
        // parse manual potongan (header total_blks asli; blok dicakup = startBlock+blocks)
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magicOk = bb.getInt(0) == 0xED26FF3A.toInt()
        if (!magicOk) { check("sparse: magic potongan sah", false); break }
        val pBlkSz = bb.getInt(12); val pTotalChunks = bb.getInt(20)
        var pos = 28; var blockPos = 0L
        for (c in 0 until pTotalChunks) {
            val type = bb.getShort(pos).toInt() and 0xFFFF
            val blocks = bb.getInt(pos + 4).toLong()
            val totalSz = bb.getInt(pos + 8)
            when (type) {
                0xCAC1 -> System.arraycopy(bytes, pos + 12, disk, (blockPos * pBlkSz).toInt(), (blocks * pBlkSz).toInt())
                0xCAC2 -> {
                    val v = bytes.copyOfRange(pos + 12, pos + 16)
                    for (blk in 0 until blocks) for (i in 0 until pBlkSz) disk[((blockPos + blk) * pBlkSz + i).toInt()] = v[i % 4]
                }
                0xCAC3 -> { /* lewati */ }
                else -> check("sparse: tipe chunk potongan dikenal ($type)", false)
            }
            if (type != 0xCAC4) blockPos += blocks
            pos += totalSz
        }
        if (pos != bytes.size) check("sparse: panjang serial potongan konsisten", false, "pos=$pos size=${bytes.size}")
    }
    check("sparse: ukuran serial aktual = rencana untuk semua potongan", serialSizesOk)
    check("sparse: ekspansi gabungan semua potongan == ekspansi asli", disk.contentEquals(expected))

    // Kasus tepi: maxDl terlalu kecil untuk satu blok RAW -> null (jujur gagal)
    check("sparse: maxDl < 1 blok RAW -> rencana null", planSparsePieces(info, 1000) == null)
    // Kasus raw besar ditangani UI (bukan di sini) — parser menolak non-sparse:
    val notSparse = File("/tmp/upfw-test/raw.img"); notSparse.writeBytes(ByteArray(8192) { 9 })
    check("sparse: file raw ditolak parser (null)", parseSparse { FileInputStream(notSparse) } == null)
    check("sparse: peekIsSparse false untuk raw", !peekIsSparse { FileInputStream(notSparse) })

    println(if (failures == 0) "\nSEMUA UJI LULUS" else "\n$failures UJI GAGAL")
    if (failures > 0) kotlin.system.exitProcess(1)
}
