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
        "DA file REJECTED for the Linecode ladder. This file's SHA-256: $actualSha256. " +
            "Required by spec §6: MT6833_2.bin with SHA-256 $EXPECTED_CONTAINER_SHA256. " +
            "The patched pair is NOT built from this file and Stage 3b cannot run from this file — " +
            "select the verified MT6833_2.bin. (Classic Send DA outside the ladder is unaffected.)"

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

    // ------------------------------------------------------------------
    // v1.4.14 — verifikasi kontainer pasangan Kamakiri2
    // ------------------------------------------------------------------

    /** Bukti yang dicetak apa adanya di laporan rilis (bukan tebakan). */
    data class PairEvidence(
        val containerSha256: String,
        val da1Sha256: String,
        val da2NoSigSha256: String,
        val patchAt10A4C: String,
        val bindingOk: Boolean,
        val antiRollbackZeroed: Boolean,
        val da2Addr: Long,
        val da1SigLen: Int,
        val hashMode: Int,
        val hashPos: Int,
    )

    sealed class PairVerdict {
        data class Ok(val pair: PatchedPair, val evidence: PairEvidence) : PairVerdict()
        data class Rejected(val reasons: List<String>) : PairVerdict()
    }

    /**
     * v1.4.14: gerbang kontainer pasangan "BROM Patch (Kamakiri2)".
     *
     * Kontainer ini SUDAH ter-patch di luar aplikasi: DA1 sudah
     * ter-ikat hash ke DA2, DA2 sudah ditambal anti-rollback dan
     * dipotong sig-nya. Karena itu fungsi ini TIDAK menambal ulang
     * — ia hanya MEMBUKTIKAN identitas dan geometri:
     *
     *  1. ukuran + SHA-256 kontainer == pin,
     *  2. header AllInOne terparse,
     *  3. region DA1 == DA1-spliced (offset/panjang/SHA-256),
     *  4. region DA2 dipotong sig == DA2-patched-nosig (panjang/SHA-256),
     *  5. 4 byte di region DA2 offset 0x10A4C == 00 20 70 47,
     *  6. dua konstanta anti-rollback == 0,
     *  7. verifyBinding DA1<->DA2 == true.
     *
     * Setiap kegagalan menjadi alasan bernama; pemanggil WAJIB
     * menolak mode ini bila hasilnya bukan [PairVerdict.Ok].
     */
    fun verifyPair(container: ByteArray): PairVerdict {
        val reasons = mutableListOf<String>()
        val containerSha = sha256Hex(container)
        if (container.size != Kamakiri2Logic.PAIR_SIZE) {
            reasons += "Container size ${container.size} bytes, not ${Kamakiri2Logic.PAIR_SIZE} bytes."
        }
        if (containerSha != Kamakiri2Logic.PAIR_SHA256) {
            reasons += "Container SHA-256 $containerSha is not the pin ${Kamakiri2Logic.PAIR_SHA256}."
        }
        if (DaInspectorLogic.parseContainer(container) == null) {
            reasons += "MTK_DOWNLOAD_AGENT header did not parse — not an AllInOne container."
            return PairVerdict.Rejected(reasons)
        }
        val da1Ext = DaInspectorLogic.extractDa1(container)
        if (da1Ext == null) {
            reasons += "DA1 region (addr 0x200000) not found in the container."
        }
        val da2Ext = extractDa2(container)
        if (da2Ext == null) {
            reasons += "DA2 region (addr 0x40000000) not found in the container."
        }
        if (da1Ext == null || da2Ext == null) return PairVerdict.Rejected(reasons)

        val da1 = da1Ext.bytes
        val da2 = da2Ext.bytes
        val sigLen = da2Ext.region.sigLen.toInt()
        val da1Sha = sha256Hex(da1)
        if (da1Sha != Kamakiri2Logic.DA1_SHA256) {
            reasons += "DA1 region SHA-256 $da1Sha is not the pin ${Kamakiri2Logic.DA1_SHA256}."
        }
        if (sigLen != Kamakiri2Logic.DA2_SIG_LEN) {
            reasons += "DA2 sig_len $sigLen bytes, not ${Kamakiri2Logic.DA2_SIG_LEN} bytes."
        }
        val nosig = if (sigLen in 0..da2.size) da2.copyOf(da2.size - sigLen) else null
        val nosigSha = nosig?.let { sha256Hex(it) } ?: ""
        if (nosig == null || nosig.size != Kamakiri2Logic.DA2_NOSIG_LENGTH) {
            reasons += "DA2 length without sig ${nosig?.size ?: 0} bytes, not ${Kamakiri2Logic.DA2_NOSIG_LENGTH} bytes."
        } else if (nosigSha != Kamakiri2Logic.DA2_NOSIG_SHA256) {
            reasons += "DA2-patched-nosig SHA-256 $nosigSha is not the pin ${Kamakiri2Logic.DA2_NOSIG_SHA256}."
        }

        val marker = nosig?.let { Kamakiri2Logic.patchMarkerIn(it) }
        val markerHex = marker?.let { Kamakiri2Logic.patchBytesHex(it) } ?: "could not be read"
        if (marker == null || !Kamakiri2Logic.isPatchMarker(marker)) {
            reasons += "Patch marker in DA2 at 0x10A4C = $markerHex, must be 00 20 70 47."
        }

        val antiRollbackZeroed = nosig != null &&
            nosig.size > Kamakiri2Logic.ANTI_ROLLBACK_OFF_2 + 4 &&
            (0..3).all { nosig[Kamakiri2Logic.ANTI_ROLLBACK_OFF_1 + it] == 0.toByte() } &&
            (0..3).all { nosig[Kamakiri2Logic.ANTI_ROLLBACK_OFF_2 + it] == 0.toByte() }
        if (!antiRollbackZeroed) {
            reasons += "Anti-rollback constants in DA2 (0x9394 / 0x48EBC) are not zero yet."
        }

        val binding = computeHashBinding(da1, da2, sigLen)
        val bindingOk = binding != null && verifyBinding(da1, da2, binding)
        if (!bindingOk) {
            reasons += "DA1<->DA2 hash binding not verified (verifyBinding failed)."
        }

        if (reasons.isNotEmpty() || binding == null || nosig == null) {
            return PairVerdict.Rejected(reasons)
        }

        val pair = PatchedPair(
            da1Patched = da1,
            da2PatchedNoSig = nosig,
            da2Addr = da2Ext.region.addr,
            da1SigLen = da1Ext.region.sigLen,
            antiRollbackPatched = 0,
            hashMode = binding.mode,
            hashPos = binding.pos,
        )
        return PairVerdict.Ok(
            pair,
            PairEvidence(
                containerSha256 = containerSha,
                da1Sha256 = da1Sha,
                da2NoSigSha256 = nosigSha,
                patchAt10A4C = markerHex,
                bindingOk = true,
                antiRollbackZeroed = true,
                da2Addr = da2Ext.region.addr,
                da1SigLen = da1Ext.region.sigLen.toInt(),
                hashMode = binding.mode,
                hashPos = binding.pos,
            ),
        )
    }

    /** Verifikasi ikatan: hash DA2 (pada binding) memang termuat di DA1 pada posisi binding. */
    fun verifyBinding(da1: ByteArray, da2: ByteArray, binding: HashBinding): Boolean {
        val d = digest(binding.mode, da2, binding.hashLenInput)
        if (binding.pos < 0 || binding.pos + d.size > da1.size) return false
        for (i in d.indices) if (da1[binding.pos + i] != d[i]) return false
        return true
    }
}
