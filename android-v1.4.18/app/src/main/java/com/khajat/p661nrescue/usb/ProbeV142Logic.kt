package com.khajat.p661nrescue.usb

/**
 * v1.4.2 — Logika murni bundel probe read-only yang belum pernah
 * dicoba / salah alamat sebelumnya (sumber vonis: STATUS.md audit
 * penutup DA1/DA2 + bedah pasca-v1.3.9; opcode diverifikasi ke
 * dua clone acuan di ~/workspace/rea-cases):
 *
 * 1. CATA tahap DA1 sebagai perintah MAYOR 0x00040009 — audit
 *    penutup membuktikan CATA terdaftar di tabel perintah statis
 *    DA1 sebagai command word PENUH 0x00040009 (handler
 *    @0x002026B4), sedangkan probe v1.3.10 mengalamatkannya
 *    sebagai SUB-perintah DEVICE_CTRL dan dijawab 0xC0010003.
 *    Handler membaca SATU nilai selektor tetap 4 byte dari host;
 *    nilai 0 diganti DA dengan default 0x0E8D2001.
 * 2. Probe devinfo DA1: devctrl GET yang belum pernah dipakai
 *    aplikasi — GET_RAM_INFO 0x04000C, GET_USB_SPEED 0x04000B,
 *    GET_CHIP_ID 0x04000D, GET_RANDOM_ID 0x040008, GET_HRID
 *    0x040014, DA_STOR_LIFE_CYCLE_CHECK 0x080007 (semua lewat
 *    send_devctrl di acuan: mtkclient xflash_param.py:48-69 +
 *    xflash_lib.py:421/580/588/607/647; Penumbra cmd.rs:65-93 —
 *    kode identik di kedua acuan). get_chip_baseband SENGAJA
 *    tidak dimasukkan: tidak ada opcod-nya di satu pun clone
 *    acuan (hanya string biner DA) — tidak ditebak.
 * 3. Set baca reinit DA2 (mtkclient xflash_lib.py:1002-1024):
 *    ram_info, emmc_info, ufs_info, chip_id, da_version,
 *    random_id, usb_speed (+ connection_agent yang sudah ada).
 *    Murni GET; tanpa SLA auth baru, tanpa probe sinkron.
 * 4. Pemindai file DA offline: 5 pola marker Carbonara persis
 *    mtkclient carbonara.py:14-38 check_for_carbonara_patched.
 *    PERINGATAN STATUS.md: pola ARM64 069b4ff0804002a9 adalah
 *    POSITIF-PALSU yang terkonfirmasi di DA ARM32 ini (idiom
 *    codebase bersama) — hasil pindai dilaporkan sebagai
 *    "marker saja", BUKAN vonis boot_to.
 * 5. READ32 (0xD1) whitelist BROM: alamat watchdog MT6833
 *    (hwcode 0x989) = 0x10007000 persis brom_config.py:1665-1667
 *    mtkclient; protokol baca persis mtk_preloader.py:388-405.
 */
object ProbeV142Logic {

    // ---------- 1. CATA mayor tahap DA1 ----------

    const val CATA_MAJOR_CODE: Long = 0x00040009L
    /** Selektor 0 = DA memakai default-nya 0x0E8D2001 (audit handler @0x002026B4). */
    const val CATA_SELECTOR_DEFAULT: Long = 0L

    enum class CataMajorVerdict { READ, CATEGORY_NOT_GPT, REJECTED, TRANSPORT_FAILED }

    fun cataMajorVerdict(statusAfterCmd: Long, cata: Long?, blockRead: Boolean, unsupportedSeen: Boolean): CataMajorVerdict = when {
        cata != null && cata != DaSessionLogic.PARTITION_TBL_CATA_GPT -> CataMajorVerdict.CATEGORY_NOT_GPT
        blockRead -> CataMajorVerdict.READ
        unsupportedSeen || statusAfterCmd == DaSessionLogic.UNSUPPORTED_COMMAND -> CataMajorVerdict.REJECTED
        else -> CataMajorVerdict.TRANSPORT_FAILED
    }

    val DA1_PROBE_V2_STEPS: List<String> = listOf(
        "CATA_MAJOR",
        "UPLOAD_PGPT",
        "READ_DATA_FALLBACK",
    )

    // ---------- 2. Probe devinfo DA1 ----------

    data class DevinfoStep(val label: String, val code: Long)

    val DA1_DEVINFO_STEPS: List<DevinfoStep> = listOf(
        DevinfoStep("GET_RAM_INFO", 0x04000CL),
        DevinfoStep("GET_USB_SPEED", 0x04000BL),
        DevinfoStep("GET_CHIP_ID", 0x04000DL),
        DevinfoStep("GET_RANDOM_ID", 0x040008L),
        DevinfoStep("GET_HRID", 0x040014L),
        DevinfoStep("DA_STOR_LIFE_CYCLE_CHECK", 0x080007L),
    )

    /** Keputusan toleransi: kegagalan satu item tidak menghentikan probe. */
    fun devinfoContinues(failedSoFar: Int, totalSteps: Int): Boolean = failedSoFar < totalSteps

    fun devinfoSummary(results: List<Pair<String, Boolean>>): String {
        val ok = results.count { it.second }
        return "DA1 devinfo probe: $ok/${results.size} items read (" +
            results.joinToString(", ") { "${it.first}=${if (it.second) "OK" else "failed"}" } + ")."
    }

    // ---------- 3. Set baca reinit DA2 ----------

    val DA2_REINIT_STEPS: List<DevinfoStep> = listOf(
        DevinfoStep("GET_RAM_INFO", 0x04000CL),
        DevinfoStep("GET_EMMC_INFO", 0x040001L),
        DevinfoStep("GET_UFS_INFO", 0x040004L),
        DevinfoStep("GET_CHIP_ID", 0x04000DL),
        DevinfoStep("GET_DA_VERSION", 0x040005L),
        DevinfoStep("GET_RANDOM_ID", 0x040008L),
        DevinfoStep("GET_USB_SPEED", 0x04000BL),
        DevinfoStep("GET_CONNECTION_AGENT", 0x04000AL),
    )

    // ---------- 4. Pemindai file DA offline ----------

    /** 5 pola marker persis carbonara.py check_for_carbonara_patched (urutan sama). */
    val CARBONARA_MARKERS: List<Pair<String, ByteArray>> = listOf(
        "P1 movw/movt (010154E3 0114A0E3)" to byteArrayOf(0x01, 0x01, 0x54, 0xE3.toByte(), 0x01, 0x14, 0xA0.toByte(), 0xE3.toByte()),
        "P2 ARM64 (0800A852 FF0208EB)" to byteArrayOf(0x08, 0x00, 0xA8.toByte(), 0x52, 0xFF.toByte(), 0x02, 0x08, 0xEB.toByte()),
        "P1b (010150E3 0114A0E3)" to byteArrayOf(0x01, 0x01, 0x50, 0xE3.toByte(), 0x01, 0x14, 0xA0.toByte(), 0xE3.toByte()),
        "STR '2nd DA address is invalid'" to "2nd DA address is invalid".toByteArray(Charsets.US_ASCII),
        "P3 ARM64 (069B4FF0 804002A9) — known FALSE-POSITIVE on this ARM32 DA" to byteArrayOf(0x06, 0x9B.toByte(), 0x4F, 0xF0.toByte(), 0x80.toByte(), 0x40, 0x02, 0xA9.toByte()),
    )

    const val CARBONARA_CAVEAT: String =
        "This result is MARKERS ONLY, not a boot_to verdict: the ARM64 P3 pattern is a confirmed false positive on this ARM32 DA (STATUS.md); a Carbonara verdict comes only from reading the boot_to handler code."

    fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }

    fun scanCarbonaraMarkers(da1Region: ByteArray): List<Pair<String, Int>> =
        CARBONARA_MARKERS.map { (label, pat) -> label to indexOfBytes(da1Region, pat) }

    fun hexToBytes(hex: String): ByteArray {
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) out[i] = hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        return out
    }

    /** Modulus RSA tecno.auth (offset 0x2B8 di berkas auth, 256 byte) — pasangan DA ini menurut STATUS.md. */
    val TECNO_AUTH_MODULUS_HEX: String =
        "bf41bf60d3b614ae9d4224ead18131a8e7f36920f1e274fcaa25b075203d40afb4d8306ae4dcc290778cbf5af29a6ba1" +
        "25691209e6bcbf9463b93b4a0fcef2738cd379449c3aa2bed68a4b3e6be751dc6f715959a5ff3b2d0747c82bf6322133" +
        "981d3c1f880c0b796b449c6573168bc211d8e8181b107489b6b98047356fb1a66641702b47808e7000002f919843bd6d" +
        "6c735ccb797fe338f32f31c4d89d2da55654e4c48ceed084dbc8cef498eef203110721dae4c957b5dfba70b5bb16eb05" +
        "41e4126fa38848f491f55d05fe12f0d5a00cba54fce399986ac2527ce7ac7eb2513b567ad83dc7286f8305602ead7ed6" +
        "4e119c0af38f255eec4484e1f87e45fb" 

    /** Blob modulus SLA DA2 asli @ offset region DA2 0x4FF38 (sha256 4f1ef5b4d4009da1...). */
    val DA2_SLA_MODULUS_HEX: String =
        "b4a6f836fd2ffcea1e4efd0c0916e3128941ce64db1f04ca6eaddcbdc81cf66ca2dcdf860a7f6d67c8bdb04a28a64f61" +
        "60780e74ec25cd90b8de6af25f06f142cbd727bfb4bf8ba85cad6ea9563fb7093467397868578da4fe0f465e43a1d77f" +
        "f4ffa18d0d2f7f260ceb693bf0c267132bce48796cb72d355e79904b0862f8b3693b0325f53d8a2a2a647849a913d4cf" +
        "f21d7c099c2aa55adae6c8d86c36f0f6a8b95da0bbc601acfe89e98f405dac39a210bd1c8509c8d4b2ff45f8a90e5395" +
        "947a22804c5014f7d3539df9e145fb815d96b38157256df0b3c0c3918c4c125607d09137efb78cbb70fdd079a83d9f94" +
        "8cffbb588b143e3e3ca139ec8f8b7967" 

    fun tecnoModulusPresent(container: ByteArray): Boolean =
        indexOfBytes(container, hexToBytes(TECNO_AUTH_MODULUS_HEX)) >= 0

    fun slaModulusPresent(container: ByteArray): Boolean =
        indexOfBytes(container, hexToBytes(DA2_SLA_MODULUS_HEX)) >= 0

    fun scannerReportLines(markerHits: List<Pair<String, Int>>, tecnoPresent: Boolean, slaPresent: Boolean): List<String> {
        val lines = mutableListOf<String>()
        lines += "Offline DA scanner (v1.4.2):"
        for ((label, off) in markerHits) {
            lines += "  marker $label: ${if (off >= 0) "PRESENT @0x%X".format(off) else "absent"}"
        }
        lines += "  tecno.auth modulus in container: ${if (tecnoPresent) "PRESENT" else "absent"}"
        lines += "  DA2 SLA modulus blob (4f1ef5b4…) in container: ${if (slaPresent) "PRESENT" else "absent"}"
        lines += "  $CARBONARA_CAVEAT"
        return lines
    }

    // ---------- 5. READ32 whitelist BROM ----------

    const val READ32_CMD: Int = 0xD1
    /** Watchdog MT6833 (hwcode 0x989) — brom_config.py:1667 mtkclient. */
    const val WATCHDOG_ADDR_MT6833: Long = 0x10007000L
    /** Hanya hwcode ini yang alamat whitelist-nya bersumber; hwcode lain = probe dilewati. */
    const val READ32_SUPPORTED_HWCODE: Int = 0x0989

    fun read32Applies(hwCode: Int?): Boolean = hwCode == READ32_SUPPORTED_HWCODE

    /** Status READ32 sah bila terbaca dan <= 0xFF (mtk_preloader.py read). */
    fun read32StatusOk(status: Int): Boolean = status in 0..0xFF
}
