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
                5 -> "TOOL_AUTH (kunci publik SLA)"
                else -> "tipe $type"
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
                if (s.contains("[oplus]")) add("[oplus] — penanda build Oppo/OnePlus (oplus)")
                if (s.contains("[OPPO]")) add("[OPPO] — penanda build Oppo")
                if (s.contains("oppo_custom")) add("oppo_custom — penanda build Oppo")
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
        if (hasDaStrings) evidence += "Ada string khas program DA (\"DA build time\" / \"DA version is\")."
        if (buildDates.isNotEmpty()) evidence += "Tanggal build tertanam (mentah): ${buildDates.joinToString(", ")}."
        if (mentionedChips.isNotEmpty()) evidence += "String nama SoC yang disebut: ${mentionedChips.joinToString(", ")}."
        if (originMarkers.isNotEmpty()) evidence += "Penanda asal: ${originMarkers.joinToString("; ")}."
        if (notableStrings.isNotEmpty()) evidence += "String penting: ${notableStrings.joinToString("; ")}."
        if (!complete) evidence += "File besar: hanya sebagian yang dipindai (${sample.size} byte dari $fileSize) — kesimpulan terbatas ke sampel itu."

        // --- 1. Kontainer DA multi-entri ---
        if (startsWith(sample, 0, DA_HEADER_MAGIC)) {
            val parsed = parseContainer(sample)
            if (parsed != null) {
                val (version, name, entries) = parsed
                evidence += "Header \"MTK_DOWNLOAD_AGENT\" terbaca; versi kontainer $version; ${entries.size} entri SoC."
                val hwList = entries.joinToString(", ") { "0x%04X".format(it.hwCode) }
                evidence += "HW code entri: $hwList."
                val genericReasons = mutableListOf<String>()
                if (name != null && name.contains("AllInOne")) {
                    genericReasons += "nama kontainernya sendiri \"AllInOne\" (paket multi-SoC generik MediaTek)"
                }
                if (entries.map { it.hwCode }.distinct().size > 1) {
                    genericReasons += "berisi ${entries.size} entri SoC berbeda ($hwList), bukan satu file khusus satu perangkat"
                }
                val verdict: String
                val verdictKind: VerdictKind
                if (genericReasons.isNotEmpty()) {
                    verdictKind = VerdictKind.GENERIC_INDICATED
                    verdict = "Kemungkinan besar DA GENERIK (bukan khusus P661N): " + genericReasons.joinToString("; ") +
                        ". Cocok dengan hasil bedah zip DA grup (koleksi generik 2020-2023)."
                } else {
                    verdictKind = VerdictKind.NO_EVIDENCE
                    verdict = "Struktur kontainer DA valid, tapi bukti belum cukup untuk bilang ini khusus P661N atau generik."
                }
                return Inspection(
                    fileName, fileSize, sample.size, complete,
                    FileKind.DA_CONTAINER, "Kontainer DA multi-entri (MTK_DOWNLOAD_AGENT)",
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
                evidence += "Header GFH \"MMM\" + FILE_INFO terbaca; ${blocks.size} blok GFH: " +
                    blocks.joinToString(", ") { "${it.typeName} (${it.size} byte)" } + "."
                val declared = gfhDeclaredFileSize(sample)
                if (declared != null) evidence += "FILE_INFO menyebut ukuran file $declared byte."
                return if (toolAuth != null) {
                    Inspection(
                        fileName, fileSize, sample.size, complete,
                        FileKind.AUTH_SV5, "File auth format sv5 (GFH + TOOL_AUTH)",
                        null, null, emptyList(), blocks, declared,
                        buildDates, mentionedChips, originMarkers, notableStrings,
                        evidence, VerdictKind.INFO,
                        "Strukturnya format auth sv5 yang valid: GFH FILE_INFO + blok TOOL_AUTH berisi kunci PUBLIK SLA. " +
                            "File auth tidak membawa kunci privat — " +
                            "lolos atau tidaknya di P661N cuma bisa dibuktikan lewat uji di HP, bukan dari file ini.",
                    )
                } else {
                    Inspection(
                        fileName, fileSize, sample.size, complete,
                        FileKind.GFH_FILE, "File GFH (tanpa blok TOOL_AUTH)",
                        null, null, emptyList(), blocks, declared,
                        buildDates, mentionedChips, originMarkers, notableStrings,
                        evidence, VerdictKind.NO_EVIDENCE,
                        "Struktur GFH terbaca, tapi tidak ada blok TOOL_AUTH — bukti belum cukup untuk menyebutnya file auth sv5.",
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
                verdict = "BUKAN DA khusus P661N: image DA mentah ini memuat penanda asal Oppo/oplus " +
                    "(${originMarkers.joinToString("; ")}) — build untuk HP lain, walau SoC-nya sama-sama MT6833."
            } else {
                verdictKind = VerdictKind.NO_EVIDENCE
                verdict = "Image DA mentah terdeteksi, tapi bukti belum cukup untuk vonis khusus P661N atau generik — " +
                    "yang terbaca cuma: string DA, tanggal build, dan nama SoC di atas. Vonis asal-usul butuh pembanding dari kontainer/sumbernya."
            }
            return Inspection(
                fileName, fileSize, sample.size, complete,
                FileKind.DA_RAW_IMAGE, "Image DA mentah (satu region, tanpa header kontainer)",
                null, null, emptyList(), emptyList(), null,
                buildDates, mentionedChips, originMarkers, notableStrings,
                evidence, verdictKind, verdict,
            )
        }

        // --- 4. Tidak dikenali ---
        return Inspection(
            fileName, fileSize, sample.size, complete,
            FileKind.UNKNOWN, "Tidak dikenali",
            null, null, emptyList(), emptyList(), null,
            buildDates, mentionedChips, originMarkers, notableStrings,
            evidence, VerdictKind.NO_EVIDENCE,
            "Tidak cukup bukti: awal file tidak cocok dengan header kontainer DA (MTK_DOWNLOAD_AGENT), " +
                "header GFH/auth sv5 (MMM + FILE_INFO), dan tidak ditemukan string khas DA. File ini tidak divonis apa pun.",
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
            identity = "DA AllInOne 'Transsion Customized. 2025-01-16', build 2025/02/11 — DA Transsion MT6833 publik TERBARU yang terverifikasi (mirror diablosat/mtkescape, indeks proyeknya memasangkan file ini ke entri 'P55 5G - AUTH'). Ini pasangan kandidat uji untuk P661N; lolos-tidaknya tetap ditentukan gerbang SLA/DAA unit.",
            kind = KnownKind.P661N_CANDIDATE,
        ),
        KnownFile(
            sha256 = "3d3b463eba3a01d7e97d674c9c5ba25aeebc0331d0d5e65db2a42e4d9e23ad91",
            displayName = "MT6833_1.bin",
            identity = "DA AllInOne 'Transsion Customized. 2023-12-11', build 2023/12/19 — pasangan Transsion yang lebih tua dari MT6833_2.bin, dari sumber mirror yang sama.",
            kind = KnownKind.P661N_CANDIDATE,
        ),
        KnownFile(
            sha256 = "29ecf8e115cf0984e8b363b9b7418b7d0d089cbfc44d4999f19ddded1a985f5a",
            displayName = "tecno.auth",
            identity = "File auth sv5 Transsion (GFH FILE_INFO + TOOL_AUTH, 2.256 byte) — pasangan auth yang beredar bersama DA Transsion di mirror diablosat. Auth hanya membawa kunci PUBLIK; lolosnya di P661N tetap urusan uji di HP.",
            kind = KnownKind.P661N_CANDIDATE,
        ),
        KnownFile(
            sha256 = "c59b5d096ffc5465ab092ca58574836a126dd0dc23444c104c102f5871be6f28",
            displayName = "MTK_AllInOne_DA_1_33jr.bin",
            identity = "DA AllInOne GENERIK MediaTek build 2021 (banyak SoC, termasuk entri MT6833) — file koleksi generik, BUKAN khusus Transsion/P661N. Sama byte-per-byte dengan salinan di zip DA grup.",
            kind = KnownKind.KNOWN_GENERIC,
        ),
        KnownFile(
            sha256 = "4e5a6ff51d131ab7cf1020751633b77d964110179fcba8b1f36703b5618356e6",
            displayName = "auth_sv5_0_m4wa.auth",
            identity = "File auth sv5 GENERIK (2.256 byte) dari koleksi grup — formatnya benar sv5, tapi tidak ada bukti ia pasangan resmi DA Transsion mana pun.",
            kind = KnownKind.KNOWN_GENERIC,
        ),
        KnownFile(
            sha256 = "722bc21475bca1a6794ae0a703808d148b457768ee1258ca3532a758408b61b9",
            displayName = "MT6833_15_2025_DA1.bin (nama file menipu)",
            identity = "PERINGATAN LABEL BOHONG: nama file-nya mengesankan '2025', tetapi isinya TERBUKTI DA milik Oppo/Realme/OnePlus (build 9 Mei 2021) — identik byte-per-byte dengan file 'Oppo_Realme_Oneplus_DA_MT6833_15_2025_DA1.bin' dari mirror DA. JANGAN pakai untuk P661N.",
            kind = KnownKind.WRONG_VENDOR,
        ),
        KnownFile(
            sha256 = "2e6baf9685be3a5a57075cccc835f0ab6c27d3a3d3afcb55452be10de450231c",
            displayName = "DA_PL_M6833_HONOR.bin",
            identity = "DA AllInOne build 2025/01/01 untuk HP Huawei/Honor (11 model) — TANPA string Transsion sama sekali. Bukti pembanding bahwa label 'Transsion Customized' di MT6833_1/2.bin adalah kustomisasi vendor yang nyata. Bukan untuk P661N.",
            kind = KnownKind.WRONG_VENDOR,
        ),
        KnownFile(
            sha256 = "21ef28d3e389bee8458d2a744c3507618e31ddd08e00d1991cf2e535c6f40e0e",
            displayName = "MT6833_DA2.bin (payload saja)",
            identity = "Payload DA2 generik MENTAH (416.092 byte) tanpa header kontainer, tanpa tanggal build asli (dummy 2099.12.30), tanpa penanda Transsion. Cuma potongan tahap-2 — bukan file DA utuh yang bisa dikirim sendiri.",
            kind = KnownKind.KNOWN_GENERIC,
        ),
    )

    private val byHash: Map<String, KnownFile> = files.associateBy { it.sha256 }

    /** Cocokkan hash heksadesimal (huruf besar/kecil diterima); null = tidak ada di basis. */
    fun lookup(sha256Hex: String): KnownFile? = byHash[sha256Hex.trim().lowercase()]
}
