package com.khajat.p661nrescue.usb

/**
 * Logika murni fitur "Cek DA & Auth" (v0.26) — TANPA dependensi
 * Android supaya bisa diuji offline di JVM dengan file sungguhan.
 *
 * Cek DA ini membaca file yang dipilih user (DA .bin / auth
 * .auth / apa pun) sebagai DATA: header diurai, string ASCII
 * dipindai terbatas, lalu kartu hasil menyatakan jenis file
 * BERDASARKAN BUKTI yang terbaca — bukan nama file. Bila bukti
 * tidak cukup, vonisnya memang "tidak cukup bukti", dengan daftar
 * yang terbaca ditampilkan apa adanya.
 *
 * Format yang dikenali (semua diverifikasi terhadap file nyata
 * di references/da-auth-zip/ + unggahan user 22 Nov):
 *  1. Kontainer DA multi-entri: diawali "MTK_DOWNLOAD_AGENT"
 *     (header 0x6C byte; versi u32 LE @0x60; jumlah SoC u32 LE
 *     @0x68; entri mulai @0x6C, 0xDC byte/entri — 0xD8 untuk
 *     format legacy yang ditandai 0xDADA di ekor entri pertama;
 *     entri: magic u16 LE (0xDADA), hw_code u16 LE @2, hw_sub_code
 *     u16 LE @4, jumlah region u16 LE @0x12, region @0x14 masing-
 *     masing 20 byte: offset/length/addr/cadangan/sig_len u32 LE).
 *     Persis parser Penumbra scripts/parse_da.py (crate hacc).
 *  2. File GFH: diawali "MMM" + versi 0x01; blok-blok GFH
 *     berurutan, tiap blok: magic(4) + ukuran u16 LE + tipe u16 LE.
 *     Tipe 0 = FILE_INFO (badannya diawali teks "FILE_INFO"),
 *     tipe 5 = TOOL_AUTH (blok kunci publik SLA pada auth sv5 —
 *     diverifikasi pada auth_sv5.auth nyata: blok kedua @0x38,
 *     ukuran 0x798, tipe 5, berisi modulus RSA-2048).
 *     FILE_INFO + TOOL_AUTH = file auth format sv5.
 *  3. Image DA mentah (satu region, hasil ekstrak dari kontainer):
 *     tidak ada header kontainer/GFH di awal, tetapi memuat string
 *     khas DA ("DA build time", "***DA version is", "DA version is
 *     invalid.") dan/atau string nama SoC "MTxxxx".
 *
 * Yang dilaporkan dari string: tanggal build MENTAH persis seperti
 * tertanam (pola __DATE__ "Nov  3 2020" / "Dec 19 2023" dan pola
 * "2021/02/04" pada nama kontainer), token SoC MTxxxx yang disebut,
 * penanda asal yang terlihat ("[oplus]", "[OPPO]", "oppo_custom"),
 * dan string penting seperti "DA SLA Customer Disabled.".
 */
object DaInspectorLogic {

    enum class FileKind { DA_CONTAINER, AUTH_SV5, GFH_FILE, DA_RAW_IMAGE, UNKNOWN }

    enum class VerdictKind { GENERIC_INDICATED, INFO, NO_EVIDENCE }

    data class DaRegion(val offset: Long, val length: Long, val addr: Long, val sigLen: Long)

    data class DaEntry(val hwCode: Int, val hwSubCode: Int, val regions: List<DaRegion>)

    /** Hasil ekstraksi region DA1 dari kontainer AllInOne (v0.27). */
    data class Da1Extraction(
        val entryHwCode: Int,
        val region: DaRegion,
        /** Byte region DA1: irisan file kontainer pada offset..offset+length region. */
        val bytes: ByteArray,
    )

    data class GfhBlock(val offset: Int, val size: Int, val type: Int) {
        val typeName: String
            get() = when (type) {
                0 -> "FILE_INFO"
                5 -> "TOOL_AUTH (SLA public key)"
                else -> "type $type"
            }
    }

    data class Inspection(
        val fileName: String,
        val fileSize: Long,
        val sampledBytes: Int,
        val complete: Boolean,
        val kind: FileKind,
        val kindLabel: String,
        val containerVersion: Int?,
        val containerName: String?,
        val entries: List<DaEntry>,
        val gfhBlocks: List<GfhBlock>,
        val gfhDeclaredFileSize: Long?,
        val buildDates: List<String>,
        val mentionedChips: List<String>,
        val originMarkers: List<String>,
        val notableStrings: List<String>,
        val evidence: List<String>,
        val verdictKind: VerdictKind,
        val verdict: String,
    )

    // ------------------------------------------------------------------
    // Util byte (little-endian untuk format file MTK)
    // ------------------------------------------------------------------

    private fun u16le(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

    private fun u32le(b: ByteArray, off: Int): Long =
        (b[off].toLong() and 0xFF) or ((b[off + 1].toLong() and 0xFF) shl 8) or
            ((b[off + 2].toLong() and 0xFF) shl 16) or ((b[off + 3].toLong() and 0xFF) shl 24)

    private fun startsWith(b: ByteArray, off: Int, magic: ByteArray): Boolean {
        if (b.size < off + magic.size) return false
        for (i in magic.indices) if (b[off + i] != magic[i]) return false
        return true
    }

    private fun indexOf(b: ByteArray, needle: ByteArray, from: Int = 0, until: Int = b.size): Int {
        if (needle.isEmpty() || b.size < needle.size) return -1
        val last = minOf(until, b.size) - needle.size
        var i = from
        while (i <= last) {
            var j = 0
            while (j < needle.size && b[i + j] == needle[j]) j++
            if (j == needle.size) return i
            i++
        }
        return -1
    }

    // ------------------------------------------------------------------
    // Pemindaian string ASCII terbatas
    // ------------------------------------------------------------------

    private val DATE_MONTH_REGEX =
        Regex("""(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\s+\d{1,2}\s+(19|20)\d{2}""")
    private val DATE_SLASH_REGEX = Regex("""(19|20)\d{2}/\d{2}/\d{2}""")
    private val CHIP_REGEX = Regex("""MT\d{4}""")

    /** Semua run ASCII tercetak (panjang >= [minLen]) dari sampel. */
    fun extractStrings(sample: ByteArray, minLen: Int = 5): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        for (byte in sample) {
            val c = byte.toInt() and 0xFF
            if (c in 0x20..0x7E) {
                sb.append(c.toChar())
            } else {
                if (sb.length >= minLen) out += sb.toString()
                sb.setLength(0)
            }
        }
        if (sb.length >= minLen) out += sb.toString()
        return out
    }

    // ------------------------------------------------------------------
    // Inspeksi utama
    // ------------------------------------------------------------------

    private val DA_HEADER_MAGIC = "MTK_DOWNLOAD_AGENT".toByteArray(Charsets.US_ASCII)
    private val GFH_MAGIC = byteArrayOf(0x4D, 0x4D, 0x4D, 0x01) // "MMM" + versi 1

    fun inspect(fileName: String, fileSize: Long, sample: ByteArray, complete: Boolean): Inspection {
        val evidence = mutableListOf<String>()
        val strings = extractStrings(sample)
        val buildDates = LinkedHashSet<String>().apply {
            for (s in strings) {
                DATE_MONTH_REGEX.findAll(s).forEach { add(it.value) }
                DATE_SLASH_REGEX.findAll(s).forEach { add(it.value) }
            }
        }.toList()
        val mentionedChips = LinkedHashSet<String>().apply {
            for (s in strings) CHIP_REGEX.findAll(s).forEach { add(it.value) }
        }.toList()
        val originMarkers = LinkedHashSet<String>().apply {
            for (s in strings) {
                if (s.contains("[oplus]")) add("[oplus] — Oppo/OnePlus build marker (oplus)")
                if (s.contains("[OPPO]")) add("[OPPO] — Oppo build marker")
                if (s.contains("oppo_custom")) add("oppo_custom — Oppo build marker")
            }
        }.toList()
        val notableStrings = LinkedHashSet<String>().apply {
            for (s in strings) {
                if (s.contains("DA SLA Customer Disabled")) add("DA SLA Customer Disabled.")
                if (s.contains("MTK_AllInOne_DA_v")) add(s.substring(s.indexOf("MTK_AllInOne_DA_v")).take(48))
            }
        }.toList()
        val hasDaStrings = strings.any {
            it.contains("DA build time") || it.contains("DA version is") || it.contains("DA version is invalid")
        }
        if (hasDaStrings) evidence += "Contains characteristic DA program strings (\"DA build time\" / \"DA version is\")."
        if (buildDates.isNotEmpty()) evidence += "Embedded build date (raw): ${buildDates.joinToString(", ")}."
        if (mentionedChips.isNotEmpty()) evidence += "SoC name strings mentioned: ${mentionedChips.joinToString(", ")}."
        if (originMarkers.isNotEmpty()) evidence += "Origin markers: ${originMarkers.joinToString("; ")}."
        if (notableStrings.isNotEmpty()) evidence += "Notable strings: ${notableStrings.joinToString("; ")}."
        if (!complete) evidence += "Large file: only part was scanned (${sample.size} bytes of $fileSize) — conclusions are limited to that sample."

        // --- 1. Kontainer DA multi-entri ---
        if (startsWith(sample, 0, DA_HEADER_MAGIC)) {
            val parsed = parseContainer(sample)
            if (parsed != null) {
                val (version, name, entries) = parsed
                evidence += "\"MTK_DOWNLOAD_AGENT\" header read; container version $version; ${entries.size} SoC entries."
                val hwList = entries.joinToString(", ") { "0x%04X".format(it.hwCode) }
                evidence += "Entry HW codes: $hwList."
                val genericReasons = mutableListOf<String>()
                if (name != null && name.contains("AllInOne")) {
                    genericReasons += "the container's own name is \"AllInOne\" (a generic multi-SoC MediaTek package)"
                }
                if (entries.map { it.hwCode }.distinct().size > 1) {
                    genericReasons += "contains ${entries.size} different SoC entries ($hwList), not a file specific to one device"
                }
                val verdict: String
                val verdictKind: VerdictKind
                if (genericReasons.isNotEmpty()) {
                    verdictKind = VerdictKind.GENERIC_INDICATED
                    verdict =  "Very likely a GENERIC DA (not P661N-specific): " + genericReasons.joinToString("; ") +
                        ". Matches the dissection of the group DA zip (generic collection 2020-2023)."
                } else {
                    verdictKind = VerdictKind.NO_EVIDENCE
                    verdict = "DA container structure is valid, but there is not enough evidence to call it P661N-specific or generic."
                }
                return Inspection(
                    fileName, fileSize, sample.size, complete,
                    FileKind.DA_CONTAINER, "Multi-entry DA container (MTK_DOWNLOAD_AGENT)",
                    version, name, entries, emptyList(), null,
                    buildDates, mentionedChips, originMarkers, notableStrings,
                    evidence, verdictKind, verdict,
                )
            }
        }

        // --- 2. File GFH (auth sv5 & keluarga GFH) ---
        if (startsWith(sample, 0, GFH_MAGIC)) {
            val blocks = parseGfhBlocks(sample)
            val hasFileInfo = blocks.any { it.type == 0 } &&
                indexOf(sample, "FILE_INFO".toByteArray(Charsets.US_ASCII), 0, minOf(sample.size, 64)) >= 0
            val toolAuth = blocks.firstOrNull { it.type == 5 }
            if (hasFileInfo) {
                evidence += "GFH header \"MMM\" + FILE_INFO read; ${blocks.size} GFH blocks: " +
                    blocks.joinToString(", ") { "${it.typeName} (${it.size} bytes)" } + "."
                val declared = gfhDeclaredFileSize(sample)
                if (declared != null) evidence += "FILE_INFO states a file size of $declared bytes."
                return if (toolAuth != null) {
                    Inspection(
                        fileName, fileSize, sample.size, complete,
                        FileKind.AUTH_SV5, "sv5-format auth file (GFH + TOOL_AUTH)",
                        null, null, emptyList(), blocks, declared,
                        buildDates, mentionedChips, originMarkers, notableStrings,
                        evidence, VerdictKind.INFO,
                        "Its structure is a valid sv5 auth format: GFH FILE_INFO + a TOOL_AUTH block holding the SLA PUBLIC key. " +
                             "An auth file carries no private key — " +
                            "whether it passes on the P661N can only be proven by testing on the phone, not from this file.",
                    )
                } else {
                    Inspection(
                        fileName, fileSize, sample.size, complete,
                        FileKind.GFH_FILE, "GFH file (no TOOL_AUTH block)",
                        null, null, emptyList(), blocks, declared,
                        buildDates, mentionedChips, originMarkers, notableStrings,
                        evidence, VerdictKind.NO_EVIDENCE,
                        "GFH structure read, but there is no TOOL_AUTH block — not enough evidence to call it an sv5 auth file.",
                    )
                }
            }
        }

        // --- 3. Image DA mentah satu region ---
        if (hasDaStrings) {
            val verdict: String
            val verdictKind: VerdictKind
            if (originMarkers.isNotEmpty()) {
                verdictKind = VerdictKind.GENERIC_INDICATED
                verdict = "NOT a P661N-specific DA: this raw DA image carries Oppo/oplus origin markers " +
                    "(${originMarkers.joinToString("; ")}) — a build for another phone, even though the SoC is also MT6833."
            } else {
                verdictKind = VerdictKind.NO_EVIDENCE
                verdict = "Raw DA image detected, but not enough evidence for a P661N-specific or generic verdict — " +
                    "all that could be read: DA strings, build date, and the SoC names above. An origin verdict needs a comparison against its container/source."
            }
            return Inspection(
                fileName, fileSize, sample.size, complete,
                FileKind.DA_RAW_IMAGE, "Raw DA image (single region, no container header)",
                null, null, emptyList(), emptyList(), null,
                buildDates, mentionedChips, originMarkers, notableStrings,
                evidence, verdictKind, verdict,
            )
        }

        // --- 4. Tidak dikenali ---
        return Inspection(
            fileName, fileSize, sample.size, complete,
            FileKind.UNKNOWN, "Not recognized",
            null, null, emptyList(), emptyList(), null,
            buildDates, mentionedChips, originMarkers, notableStrings,
            evidence, VerdictKind.NO_EVIDENCE,
            "Not enough evidence: the file start matches neither the DA container header (MTK_DOWNLOAD_AGENT), " +
                "the GFH/sv5 auth header (MMM + FILE_INFO), and no characteristic DA strings were found. No verdict is given for this file.",
        )
    }

    // ------------------------------------------------------------------
    // Parser kontainer DA (mengikuti Penumbra scripts/parse_da.py)
    // ------------------------------------------------------------------

    /** Mengembalikan (versi, nama kontainer, entri) atau null bila struktur tidak masuk akal. */
    fun parseContainer(sample: ByteArray): Triple<Int, String?, List<DaEntry>>? {
        if (sample.size < 0x6C + 0xD8) return null
        val version = u32le(sample, 0x60).toInt()
        val socCount = u32le(sample, 0x68).toInt()
        if (socCount <= 0 || socCount > 64) return null
        // Nama kontainer: string ASCII tercetak pertama sesudah magic (mis. "MTK_AllInOne_DA_v3.3001...").
        val headerStrings = extractStrings(sample.copyOf(minOf(sample.size, 0x6C)), 4)
        val name = headerStrings.firstOrNull { it != "MTK_DOWNLOAD_AGENT" }
        val legacy = sample.size >= 0x6C + 0xD8 + 2 &&
            sample[0x6C + 0xD8] == 0xDA.toByte() && sample[0x6C + 0xD8 + 1] == 0xDA.toByte()
        val entrySize = if (legacy) 0xD8 else 0xDC
        val entries = mutableListOf<DaEntry>()
        for (i in 0 until socCount) {
            val off = 0x6C + i * entrySize
            if (off + entrySize > sample.size) break
            val magic = u16le(sample, off)
            if (magic != 0xDADA) break
            val hwCode = u16le(sample, off + 2)
            val hwSubCode = u16le(sample, off + 4)
            val regionCount = u16le(sample, off + 0x12)
            val regions = mutableListOf<DaRegion>()
            var ro = off + 0x14
            for (r in 0 until minOf(regionCount, 8)) {
                if (ro + 20 > sample.size) break
                regions += DaRegion(
                    offset = u32le(sample, ro),
                    length = u32le(sample, ro + 4),
                    addr = u32le(sample, ro + 8),
                    sigLen = u32le(sample, ro + 16),
                )
                ro += 20
            }
            entries += DaEntry(hwCode, hwSubCode, regions)
        }
        if (entries.isEmpty()) return null
        return Triple(version, name, entries)
    }

    /**
     * Ekstrak region DA1 dari kontainer AllInOne (v0.27, perbaikan
     * audit total lubang #1). DA1 adalah region yang alamat muatnya
     * == [da1LoadAddr] (bawaan 0x00200000, SRAM — alamat yang sama
     * dengan BromClient.DA_LOAD_ADDR) pada entri pertama yang
     * memilikinya; region lain di alamat berbeda adalah DA2 (DRAM)
     * atau loader tahap lain, BUKAN yang dikirim perintah SEND_DA.
     *
     * Mengembalikan null bila: file bukan kontainer
     * MTK_DOWNLOAD_AGENT, tidak ada region di alamat itu, atau
     * region menunjuk keluar batas file. Pemanggil yang menerima
     * null memperlakukan file sebagai image DA mentah apa adanya.
     *
     * Terverifikasi offline terhadap file nyata MT6833_2.bin
     * (diablosat): 1 entri HW 0x6833, DA1 = region offset 14812,
     * panjang 334360, addr 0x200000, sig 256.
     */
    fun extractDa1(container: ByteArray, da1LoadAddr: Long = 0x00200000L): Da1Extraction? {
        if (!startsWith(container, 0, DA_HEADER_MAGIC)) return null
        val (_, _, entries) = parseContainer(container) ?: return null
        for (entry in entries) {
            for (region in entry.regions) {
                if (region.addr != da1LoadAddr) continue
                if (region.length <= 0 || region.length > Int.MAX_VALUE) return null
                if (region.offset < 0 || region.offset + region.length > container.size) return null
                val bytes = container.copyOfRange(
                    region.offset.toInt(),
                    (region.offset + region.length).toInt(),
                )
                return Da1Extraction(entry.hwCode, region, bytes)
            }
        }
        return null
    }

    // ------------------------------------------------------------------
    // Parser blok GFH
    // ------------------------------------------------------------------

    /** Berjalan menyusuri blok GFH dari offset 0 selama magic "MMM\x01" cocok. */
    fun parseGfhBlocks(sample: ByteArray): List<GfhBlock> {
        val blocks = mutableListOf<GfhBlock>()
        var off = 0
        while (off + 8 <= sample.size && startsWith(sample, off, GFH_MAGIC)) {
            val size = u16le(sample, off + 4)
            val type = u16le(sample, off + 6)
            if (size < 8) break
            blocks += GfhBlock(off, size, type)
            off += size
            if (blocks.size > 32) break
        }
        return blocks
    }

    /**
     * Ukuran file yang dinyatakan FILE_INFO: pada auth sv5 nyata,
     * badan FILE_INFO (mulai offset 8) memuat u32 LE ukuran file
     * total di badan+0x18 (offset file 0x20) — diverifikasi pada
     * auth_sv5.auth (2256 byte, cocok dengan ukuran sebenarnya).
     */
    fun gfhDeclaredFileSize(sample: ByteArray): Long? {
        if (sample.size < 0x24) return null
        val v = u32le(sample, 0x20)
        return if (v > 0) v else null
    }

    /** SHA-256 heksadesimal (huruf kecil) dari byte utuh — pasangan [KnownDaDatabase.lookup]. */
    fun sha256Hex(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Basis hash DA/auth yang dikenal (v0.28, fitur 4 konversi Riset
 * Gelombang 5 §5 F4) — hash SHA-256 PENUH yang diverifikasi dari
 * file nyata hasil bedah gelombang 2/4/5 (mirror diablosat,
 * unggahan user 22 Nov, unduhan pembanding gelombang 5). Cek DA
 * mencocokkan hash file pilihan user ke tabel ini: cocok =
 * identitas terverifikasi ditampilkan di atas hasil parse biasa;
 * tidak cocok = "tidak ada di basis dikenal" (BUKAN vonis buruk —
 * basis ini kecil dan hanya memuat file yang sudah dibedah).
 */
object KnownDaDatabase {

    enum class KnownKind {
        /** Kandidat pasangan uji P661N (DA Transsion khusus). */
        P661N_CANDIDATE,
        /** Dikenal & terverifikasi, tetapi generik — bukan khusus P661N. */
        KNOWN_GENERIC,
        /** Terbukti milik vendor lain — jangan dipakai untuk P661N. */
        WRONG_VENDOR,
    }

    data class KnownFile(
        val sha256: String,
        val displayName: String,
        val identity: String,
        val kind: KnownKind,
    )

    val files: List<KnownFile> = listOf(
        KnownFile(
            sha256 = "fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02",
            displayName = "MT6833_2.bin",
            identity = "DA AllInOne 'Transsion Customized. 2025-01-16', build 2025/02/11 — the NEWEST verified public Transsion MT6833 DA (diablosat/mtkescape mirror; its project index pairs this file with the 'P55 5G - AUTH' entry). This is the candidate test pair for the P661N; whether it passes is still decided by the unit's SLA/DAA gate.",
            kind = KnownKind.P661N_CANDIDATE,
        ),
        KnownFile(
            sha256 = "3d3b463eba3a01d7e97d674c9c5ba25aeebc0331d0d5e65db2a42e4d9e23ad91",
            displayName = "MT6833_1.bin",
            identity = "DA AllInOne 'Transsion Customized. 2023-12-11', build 2023/12/19 — an older Transsion pair than MT6833_2.bin, from the same mirror source.",
            kind = KnownKind.P661N_CANDIDATE,
        ),
        KnownFile(
            sha256 = "29ecf8e115cf0984e8b363b9b7418b7d0d089cbfc44d4999f19ddded1a985f5a",
            displayName = "tecno.auth",
            identity = "Transsion sv5 auth file (GFH FILE_INFO + TOOL_AUTH, 2,256 bytes) — the auth pair circulating with the Transsion DA on the diablosat mirror. Auth carries only the PUBLIC key; whether it passes on the P661N is still a matter of testing on the phone.",
            kind = KnownKind.P661N_CANDIDATE,
        ),
        KnownFile(
            sha256 = "c59b5d096ffc5465ab092ca58574836a126dd0dc23444c104c102f5871be6f28",
            displayName = "MTK_AllInOne_DA_1_33jr.bin",
            identity = "GENERIC MediaTek DA AllInOne, build 2021 (many SoCs, including an MT6833 entry) — a generic collection file, NOT Transsion/P661N-specific. Byte-for-byte identical to the copy in the group DA zip.",
            kind = KnownKind.KNOWN_GENERIC,
        ),
        KnownFile(
            sha256 = "4e5a6ff51d131ab7cf1020751633b77d964110179fcba8b1f36703b5618356e6",
            displayName = "auth_sv5_0_m4wa.auth",
            identity = "GENERIC sv5 auth file (2,256 bytes) from the group collection — its format is genuinely sv5, but there is no evidence it is an official pair for any Transsion DA.",
            kind = KnownKind.KNOWN_GENERIC,
        ),
        KnownFile(
            sha256 = "722bc21475bca1a6794ae0a703808d148b457768ee1258ca3532a758408b61b9",
            displayName = "MT6833_15_2025_DA1.bin (misleading file name)",
            identity = "LYING LABEL WARNING: its file name suggests '2025', but its contents are PROVEN to be an Oppo/Realme/OnePlus DA (build 9 May 2021) — byte-for-byte identical to the file 'Oppo_Realme_Oneplus_DA_MT6833_15_2025_DA1.bin' from the DA mirror. DO NOT use it for the P661N.",
            kind = KnownKind.WRONG_VENDOR,
        ),
        KnownFile(
            sha256 = "2e6baf9685be3a5a57075cccc835f0ab6c27d3a3d3afcb55452be10de450231c",
            displayName = "DA_PL_M6833_HONOR.bin",
            identity = "DA AllInOne build 2025/01/01 for Huawei/Honor phones (11 models) — with NO Transsion strings at all. Comparison evidence that the 'Transsion Customized' label in MT6833_1/2.bin is a real vendor customization. Not for the P661N.",
            kind = KnownKind.WRONG_VENDOR,
        ),
        KnownFile(
            sha256 = "21ef28d3e389bee8458d2a744c3507618e31ddd08e00d1991cf2e535c6f40e0e",
            displayName = "MT6833_DA2.bin (payload only)",
            identity = "RAW generic DA2 payload (416,092 bytes) with no container header, no real build date (dummy 2099.12.30), no Transsion markers. Just a stage-2 fragment — not a complete DA file that can be sent on its own.",
            kind = KnownKind.KNOWN_GENERIC,
        ),
    )

    private val byHash: Map<String, KnownFile> = files.associateBy { it.sha256 }

    /** Cocokkan hash heksadesimal (huruf besar/kecil diterima); null = tidak ada di basis. */
    fun lookup(sha256Hex: String): KnownFile? = byHash[sha256Hex.trim().lowercase()]
}
