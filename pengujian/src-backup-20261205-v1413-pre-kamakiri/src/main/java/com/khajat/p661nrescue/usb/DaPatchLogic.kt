package com.khajat.p661nrescue.usb

import java.security.MessageDigest

/**
 * Patch DA untuk Tahap 3 Linecode (v1.0) — logika murni, mengikuti
 * SPEC-LINECODE-IMPLEMENTASI.md §4 pada berkas MT6833_2.bin
 * (AllInOne V5, build 2025/02/11, SHA-256 fd05df0a…):
 *
 *  1. Anti-rollback: konstanta LE 0xC0020053 ditimpa 0 di DA2 —
 *     dengan PENYIMPANGAN SADAR TERUKUR dari mtkclient: mtkclient
 *     menambal kemunculan PERTAMA saja, padahal konstanta muncul
 *     2x di DA2 berkas ini (kasus #1001 Pova 5 Pro gagal persis di
 *     error ini). Di sini SEMUA kemunculan di DA2 ditambal; DA1
 *     TIDAK disentuh patch ini (satu variabel berubah per percobaan,
 *     sesuai perintah spec §4.4).
 *  2. Ikat hash DA1<->DA2 (spec §4.3, semantik mtkclient
 *     compute_hash_pos + fix_hash di mtk_daloader.py:90-161):
 *     hash DA2 ter-patch (terpotong sig) ditulis menimpa slot hash
 *     di DA1, supaya DA1 menerima DA2 ter-patch (tanpa ini:
 *     DA_HASH_MISMATCH 0xC0070004). CATATAN penyimpangan kedua:
 *     penulisan mengikuti fix_hash (timpa tepat sepanjang digest),
 *     BUKAN splice kamakiri2.py:265 yang memakai hashlen sebagai
 *     panjang splice (terbaca sebagai bug hulu — akan merusak DA1).
 *
 * Status: [K] teruji offline terhadap berkas nyata (slot hash DA1
 * terbukti memuat hash DA2 asli). Belum teruji di perangkat.
 */
object DaPatchLogic {

    const val ANTI_ROLLBACK_CONST: Long = 0xC0020053L
    const val DA2_LOAD_ADDR: Long = 0x40000000L
    const val EXPECTED_CONTAINER_SHA256 =
        "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02"

    data class Da2Extraction(
        val entryHwCode: Int,
        val region: DaInspectorLogic.DaRegion,
        val bytes: ByteArray,
    )

    /** Region DA2 = region beralamat muat 0x40000000 pada entri yang punya DA1 (0x200000). */
    fun extractDa2(container: ByteArray): Da2Extraction? {
        if (!container.startsWithMagic()) return null
        val (_, _, entries) = DaInspectorLogic.parseContainer(container) ?: return null
        for (entry in entries) {
            if (entry.regions.none { it.addr == 0x200000L }) continue
            for (region in entry.regions) {
                if (region.addr != DA2_LOAD_ADDR) continue
                if (region.length <= 0 || region.length > Int.MAX_VALUE) return null
                if (region.offset < 0 || region.offset + region.length > container.size) return null
                return Da2Extraction(
                    entry.hwCode, region,
                    container.copyOfRange(region.offset.toInt(), (region.offset + region.length).toInt()),
                )
            }
        }
        return null
    }

    private fun ByteArray.startsWithMagic(): Boolean {
        // Magic kontainer sama dengan yang dipakai DaInspectorLogic.extractDa1:
        // parseContainer sendiri yang memvalidasi struktur; di sini cukup
        // cek ukuran minimal header supaya parse tidak membaca liar.
        return size >= 0x6C + 0xD8
    }

    /** Semua offset kemunculan pola byte (tumpang-tindih tidak dihitung ganda per langkah 1). */
    fun findAllOccurrences(data: ByteArray, pattern: ByteArray): List<Int> {
        if (pattern.isEmpty() || data.size < pattern.size) return emptyList()
        val out = mutableListOf<Int>()
        var i = 0
        val last = data.size - pattern.size
        while (i <= last) {
            var match = true
            for (j in pattern.indices) {
                if (data[i + j] != pattern[j]) { match = false; break }
            }
            if (match) {
                out += i
                i += pattern.size
            } else {
                i++
            }
        }
        return out
    }

    fun le32Bytes(value: Long): ByteArray = byteArrayOf(
        value.toByte(), (value ushr 8).toByte(), (value ushr 16).toByte(), (value ushr 24).toByte(),
    )

    fun countAntiRollback(data: ByteArray): Int =
        findAllOccurrences(data, le32Bytes(ANTI_ROLLBACK_CONST)).size

    /** Timpa SEMUA kemunculan konstanta anti-rollback dengan 0. Mengembalikan (hasil, jumlah ditambal). */
    fun patchAntiRollbackAll(da2: ByteArray): Pair<ByteArray, Int> {
        val pattern = le32Bytes(ANTI_ROLLBACK_CONST)
        val hits = findAllOccurrences(da2, pattern)
        if (hits.isEmpty()) return da2 to 0
        val out = da2.copyOf()
        for (off in hits) {
            for (j in pattern.indices) out[off + j] = 0
        }
        return out to hits.size
    }

    // ------------------------------------------------------------------
    // Ikat hash DA1 <-> DA2 (mtkclient compute_hash_pos + fix_hash)
    // ------------------------------------------------------------------

    /** Mode hash mtkclient: 0=MD5, 1=SHA1, 2=SHA256. */
    data class HashBinding(val pos: Int, val mode: Int, val hashLenInput: Int)

    fun digest(mode: Int, data: ByteArray, length: Int): ByteArray {
        val algo = when (mode) { 0 -> "MD5"; 1 -> "SHA-1"; else -> "SHA-256" }
        return MessageDigest.getInstance(algo).digest(data.copyOf(length))
    }

    fun digestSize(mode: Int): Int = when (mode) { 0 -> 16; 1 -> 20; else -> 32 }

    /**
     * Cari posisi + mode hash DA2 di dalam DA1, persis urutan
     * mtkclient compute_hash_pos:
     *  1. calc_da_hash atas DA2 terpotong sig (len - sigLen): cari
     *     digest MD5/SHA1/SHA256-nya di dalam DA1.
     *  2. Bila tidak ketemu: ulangi atas DA2 utuh.
     *  3. Bila tetap tidak ketemu: find_da_hash_v5 — slot 0x30 byte
     *     sebelum string "MMU MAP: VA"; 4 byte terakhir slot == 0 ->
     *     SHA256 di awal slot; selain itu SHA1 di 0x14 byte ekor slot.
     * [hashLenInput] = panjang DA2 yang di-hash pada mode temuan itu.
     */
    fun computeHashBinding(da1: ByteArray, da2: ByteArray, da2SigLen: Int): HashBinding? {
        val truncated = (da2.size - da2SigLen).coerceIn(0, da2.size)
        calcDaHash(da1, da2, truncated)?.let { (mode, idx) -> return HashBinding(idx, mode, truncated) }
        if (truncated != da2.size) {
            calcDaHash(da1, da2, da2.size)?.let { (mode, idx) -> return HashBinding(idx, mode, da2.size) }
        }
        // find_da_hash_v5
        val marker = "MMU MAP: VA".toByteArray(Charsets.US_ASCII)
        val idx1 = indexOf(da1, marker)
        if (idx1 >= 0x30) {
            val slotStart = idx1 - 0x30
            val lastFourZero = (0..3).all { da1[idx1 - 4 + it] == 0.toByte() }
            return if (lastFourZero) {
                HashBinding(slotStart, 2, truncated)
            } else {
                HashBinding(idx1 - 0x14, 1, truncated)
            }
        }
        return null
    }

    /** calc_da_hash mtkclient: cari digest DA2 (sepanjang [inputLen]) di DA1. (mode, posisi). */
    fun calcDaHash(da1: ByteArray, da2: ByteArray, inputLen: Int): Pair<Int, Int>? {
        for (mode in 0..2) {
            val d = digest(mode, da2, inputLen)
            val idx = indexOf(da1, d)
            if (idx >= 0) return mode to idx
        }
        return null
    }

    fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        val last = haystack.size - needle.size
        var i = 0
        while (i <= last) {
            var match = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) { match = false; break }
            }
            if (match) return i
            i++
        }
        return -1
    }

    // ------------------------------------------------------------------
    // Pasangan ter-patch utuh
    // ------------------------------------------------------------------

    data class PatchedPair(
        /** DA1 dengan slot hash sudah diikat ke DA2 ter-patch (panjang sama dengan DA1 asli). */
        val da1Patched: ByteArray,
        /** DA2 ter-patch anti-rollback, sig ekor SUDAH dipotong (siap BootTo). */
        val da2PatchedNoSig: ByteArray,
        /** Alamat muat DA2 untuk BootTo. */
        val da2Addr: Long,
        /** Panjang sig DA1 (untuk SEND_DA). */
        val da1SigLen: Long,
        val antiRollbackPatched: Int,
        val hashMode: Int,
        val hashPos: Int,
    )

    /** SHA-256 hex kecil dari [data] (dipakai gerbang identitas tangga). */
    fun sha256Hex(data: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(data)
            .joinToString("") { "%02x".format(it) }

    /** True hanya bila SHA-256 kontainer PERSIS nilai spec §6 (MT6833_2.bin terverifikasi). */
    fun containerMatchesSpec(container: ByteArray): Boolean =
        sha256Hex(container) == EXPECTED_CONTAINER_SHA256

    /**
     * Hasil gerbang pasangan tangga (audit total #2 lubang #1,
     * v1.0.1): tangga Linecode TIDAK boleh menyusun pasangan
     * ter-patch dari kontainer mana pun selain MT6833_2.bin yang
     * hash-nya terverifikasi spec §6.
     */
    sealed class LadderPairResult {
        /** Hash cocok & pasangan tersusun — tangga boleh memakai pasangan ini. */
        data class Ready(val pair: PatchedPair) : LadderPairResult()

        /** Hash kontainer TIDAK cocok dengan syarat spec §6 — pasangan DITOLAK untuk tangga. */
        data class HashRejected(val actualSha256: String) : LadderPairResult()

        /** Hash cocok tetapi struktur/hash internal tidak bisa disusun (kasus tepi). */
        object StructureInvalid : LadderPairResult()
    }

    /**
     * Gerbang pasangan tangga: verifikasi SHA-256 kontainer ke
     * [EXPECTED_CONTAINER_SHA256] DULU; hanya bila cocok pasangan
     * disusun via [preparePatchedPair]. Penolakan bersifat bernama
     * (bukan null diam-diam) supaya UI bisa menyatakan hash terbaca
     * vs hash yang disyaratkan spec.
     *
     * Ini HANYA mengikat jalur ter-patch tangga. Kirim DA klasik
     * (di luar tangga) tidak lewat sini dan tidak berubah.
     */
    fun prepareLadderPair(container: ByteArray): LadderPairResult {
        val actual = sha256Hex(container)
        if (actual != EXPECTED_CONTAINER_SHA256) return LadderPairResult.HashRejected(actual)
        val pair = preparePatchedPair(container) ?: return LadderPairResult.StructureInvalid
        return LadderPairResult.Ready(pair)
    }

    /** Pesan penolakan eksplisit: hash terbaca vs hash yang disyaratkan spec §6. */
    fun ladderHashRejectionMessage(actualSha256: String): String =
        "File DA DITOLAK untuk tangga Linecode. SHA-256 file ini: $actualSha256. " +
            "Yang disyaratkan spec §6: MT6833_2.bin dengan SHA-256 $EXPECTED_CONTAINER_SHA256. " +
            "Pasangan ter-patch TIDAK disusun dari file ini dan Tahap 3b tidak bisa jalan dari file ini — " +
            "pilih MT6833_2.bin yang terverifikasi. (Kirim DA klasik di luar tangga tidak terpengaruh.)"

    /**
     * Susun pasangan (DA1 ter-ikat, DA2 ter-patch) dari kontainer
     * AllInOne. Null bila struktur/hash tidak ketemu — pemanggil
     * WAJIB jatuh ke perilaku klasik (kirim DA1 apa adanya) dan
     * menyatakan itu, bukan memaksa.
     *
     * CATATAN v1.0.1: fungsi ini sendiri tidak memeriksa identitas
     * file; jalur tangga WAJIB lewat [prepareLadderPair] yang
     * mengikat hash spec dulu.
     */
    fun preparePatchedPair(container: ByteArray): PatchedPair? {
        val da1Ext = DaInspectorLogic.extractDa1(container) ?: return null
        val da2Ext = extractDa2(container) ?: return null
        val da1 = da1Ext.bytes
        val da2 = da2Ext.bytes
        val da2SigLen = da2Ext.region.sigLen.toInt()
        val binding = computeHashBinding(da1, da2, da2SigLen) ?: return null
        val (da2PatchedFull, count) = patchAntiRollbackAll(da2)
        val da2NoSig = da2PatchedFull.copyOf((da2.size - da2SigLen).coerceIn(0, da2.size))
        // Hash dihitung atas da2 ter-patch sepanjang hashLenInput relatif
        // ke DA2 ASLI; da2NoSig panjangnya = len-sig, jadi untuk mode
        // hash atas DA2 utuh (hashLenInput == da2.size) data sig sudah
        // tidak ada — kasus itu tidak bisa diikat dengan benar; nyatakan
        // gagal daripada mengikat hash yang salah.
        if (binding.hashLenInput > da2NoSig.size) return null
        val newHash = digest(binding.mode, da2NoSig, binding.hashLenInput)
        if (binding.pos < 0 || binding.pos + newHash.size > da1.size) return null
        val da1Patched = da1.copyOf()
        System.arraycopy(newHash, 0, da1Patched, binding.pos, newHash.size)
        return PatchedPair(
            da1Patched = da1Patched,
            da2PatchedNoSig = da2NoSig,
            da2Addr = da2Ext.region.addr,
            da1SigLen = da1Ext.region.sigLen,
            antiRollbackPatched = count,
            hashMode = binding.mode,
            hashPos = binding.pos,
        )
    }

    // ------------------------------------------------------------------
    // v1.3.7: DA2 untuk sesi DA1 STOK (bedah DA_HASH_MISMATCH)
    // ------------------------------------------------------------------

    /**
     * DA2 STOK terpotong sig — byte yang di-upload BOOT_TO bila DA1
     * yang sedang jalan di perangkat adalah DA1 STOK (jalur klasik).
     * Bukti berkas MT6833_2.bin (SHA-256 fd05df0a…, terverifikasi
     * ulang 29 Nov 2026): slot hash di DA1 offset 243520 memuat
     * SHA-256 atas DA2 SEPANJANG INI PERSIS (421.724 byte = region
     * 421.980 − sig 256), mode SHA-256 (4 byte ekor slot nol;
     * penanda "MMU MAP: VA" di offset 243568 = slot + 0x30, aturan
     * find_da_hash_v5 mtkclient). Acuan sepakat: mtkclient
     * xflash_lib.py upload_da1 — cabang stok + SBC menetapkan
     * `daconfig.da2 = da2[:-da2sig_len]` TANPA patch; Penumbra
     * da/xflash/protocol.rs upload_da mengirim da2_code()
     * (code-only, tanpa sig).
     */
    fun stockDa2NoSig(container: ByteArray): ByteArray? {
        val ext = extractDa2(container) ?: return null
        val sig = ext.region.sigLen.toInt()
        if (sig < 0 || sig > ext.bytes.size) return null
        return ext.bytes.copyOf(ext.bytes.size - sig)
    }

    /**
     * Pemilihan byte upload 3b menurut DA1 yang BENAR-BENAR dikirim
     * sesi ini: DA1 ter-patch (tangga) -> DA2 ter-patch terpotong
     * sig (pasangan konsisten-diri; slot DA1 sudah diikat ulang);
     * DA1 stok (klasik) -> DA2 stok terpotong sig. Mencampur
     * keduanya = DA_HASH_MISMATCH deterministik — bukti perangkat
     * v1.3.6 (29 Nov 10:36 & 10:38): DA1 stok menerima DA2
     * ter-patch; digest DA2 ter-patch (e936c67a…) TIDAK termuat di
     * DA1 stok, digest DA2 stok terpotong (d9556aff…) termuat di
     * slot 243520.
     */
    fun da2UploadFor(container: ByteArray, pair: PatchedPair?, residentDa1Patched: Boolean): ByteArray? =
        if (residentDa1Patched) pair?.da2PatchedNoSig else stockDa2NoSig(container)

    /** Verifikasi ikatan: hash DA2 (pada binding) memang termuat di DA1 pada posisi binding. */
    fun verifyBinding(da1: ByteArray, da2: ByteArray, binding: HashBinding): Boolean {
        val d = digest(binding.mode, da2, binding.hashLenInput)
        if (binding.pos < 0 || binding.pos + d.size > da1.size) return false
        for (i in d.indices) if (da1[binding.pos + i] != d[i]) return false
        return true
    }
}
