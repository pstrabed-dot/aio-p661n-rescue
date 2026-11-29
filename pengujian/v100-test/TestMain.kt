import com.khajat.p661nrescue.usb.DaInspectorLogic
import com.khajat.p661nrescue.usb.DaPatchLogic
import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.LinecodeLogic
import com.khajat.p661nrescue.usb.LogMaskLogic
import com.khajat.p661nrescue.usb.PackageModelVerdict
import com.khajat.p661nrescue.usb.packageModelCheck
import java.io.File

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS  $name") }
    else { fail++; println("FAIL  $name  $extra") }
}

fun buildSyntheticGpt(): ByteArray {
    val sector = 512
    val block = ByteArray(32 * 1024)
    val hdr = sector
    val entries = listOf(
        Triple("boot", 100L, 199L),
        Triple("misc", 200L, 231L),
    )
    val entryLba = 2L
    val entrySize = 128
    val arrayOff = (entryLba * sector).toInt()
    entries.forEachIndexed { i, (name, start, end) ->
        val e = arrayOff + i * entrySize
        for (j in 0 until 16) block[e + j] = (j + 1).toByte() // type GUID non-nol
        DaSessionLogic.putU64le(block, e + 32, start)
        DaSessionLogic.putU64le(block, e + 40, end)
        name.forEachIndexed { k, c ->
            block[e + 56 + k * 2] = c.code.toByte()
        }
    }
    val arrayLen = entries.size * entrySize
    // array CRC dihitung atas numEntries*entrySize — parser memakai numEntries dari header.
    // Tulis header dulu dengan numEntries=2.
    "EFI PART".forEachIndexed { i, c -> block[hdr + i] = c.code.toByte() }
    DaSessionLogic.putU32le(block, hdr + 12, 92) // header_size
    DaSessionLogic.putU64le(block, hdr + 72, entryLba)
    DaSessionLogic.putU32le(block, hdr + 80, entries.size.toLong())
    DaSessionLogic.putU32le(block, hdr + 84, entrySize.toLong())
    val arrayCrc = DaSessionLogic.crc32(block, arrayOff, arrayLen)
    DaSessionLogic.putU32le(block, hdr + 88, arrayCrc)
    val hdrCrc = DaSessionLogic.crc32(block, hdr, 92)
    DaSessionLogic.putU32le(block, hdr + 16, hdrCrc)
    return block
}

fun main(args: Array<String>) {
    val daFile = File(args[0]) // MT6833_2.bin nyata
    val payloadFile = File(args[1]) // assets/mt6833_payload.bin
    val container = daFile.readBytes()

    // ---------- LinecodeLogic: urutan primitif (spec §2.4) ----------
    val valsBig = LinecodeLogic.ctrlValsForOp(0xDFE0)
    check("ctrl vals alamat >=0x40 persis spec", valsBig == listOf(0xE4A5, 0xE4A6, 0xE4A7, 0xE49E, 0xE49D, 0xE49C), valsBig.toString())
    check("alamat efektif 0xDFE0 -> 0xDFA0", LinecodeLogic.effectiveAddress(0xDFE0) == 0xDFA0)
    val valsSmall = LinecodeLogic.ctrlValsForOp(0x10)
    check("ctrl vals alamat <0x40: 7 nilai, ekor -2..-5", valsSmall.size == 7 && valsSmall.takeLast(4) == listOf(0xE49E, 0xE49D, 0xE49C, 0xE49B), valsSmall.toString())
    check("alamat efektif <0x40 tetap", LinecodeLogic.effectiveAddress(0x10) == 0x10)
    check("alamat efektif CERT_ADDR", LinecodeLogic.effectiveAddress(LinecodeLogic.CERT_ADDR) == LinecodeLogic.CERT_ADDR - 0x40)

    // ---------- LinecodeLogic: vonis T1 ----------
    check("T1 hidup: konsisten non-nol", LinecodeLogic.verdictT1(0x102884, 0x102884) == LinecodeLogic.T1Verdict.ALIVE)
    check("T1 mati: dua bacaan 0", LinecodeLogic.verdictT1(0, 0) == LinecodeLogic.T1Verdict.DEAD)
    check("T1 tak menentu: tak konsisten", LinecodeLogic.verdictT1(0x1000, 0x2000) == LinecodeLogic.T1Verdict.INCONCLUSIVE)
    check("T1 tak menentu: gagal baca", LinecodeLogic.verdictT1(null, 0x1000) == LinecodeLogic.T1Verdict.INCONCLUSIVE)

    // ---------- LinecodeLogic: gerbang tangga ----------
    var st = LinecodeLogic.LadderState()
    check("gerbang: T1 butuh handshake + hw 0x989", LinecodeLogic.canRunT1(true, 0x989) && !LinecodeLogic.canRunT1(true, 0x1234) && !LinecodeLogic.canRunT1(false, 0x989))
    check("gerbang: T2 terkunci sebelum T1", !LinecodeLogic.canRunT2(st))
    st = LinecodeLogic.onT1Passed(st)
    check("gerbang: T2 terbuka sesudah T1", LinecodeLogic.canRunT2(st))
    check("gerbang: Kirim DA tangga terkunci sebelum T2", !LinecodeLogic.canSendDaInLadder(st))
    st = LinecodeLogic.onT2Passed(st)
    check("gerbang: Kirim DA tangga terbuka sesudah T2", LinecodeLogic.canSendDaInLadder(st))
    check("gerbang: T3a terkunci sebelum DA melompat", !LinecodeLogic.canRunT3a(st))
    st = LinecodeLogic.onDaJumped(st)
    check("gerbang: T3a terbuka sesudah lompat", LinecodeLogic.canRunT3a(st))
    check("gerbang: T3b terkunci sebelum T3a", !LinecodeLogic.canRunT3b(st))
    st = LinecodeLogic.onT3aPassed(st)
    check("gerbang: T3b terbuka sesudah T3a", LinecodeLogic.canRunT3b(st))
    check("gerbang: backup terkunci sebelum T3b", !LinecodeLogic.canBackup(st))
    st = LinecodeLogic.onT3bPassed(st)
    check("gerbang: backup terbuka sesudah T3b", LinecodeLogic.canBackup(st))
    check("gerbang: putus koneksi mereset semua", LinecodeLogic.onDisconnect(st) == LinecodeLogic.LadderState())

    // ---------- Payload aset ----------
    val payload = payloadFile.readBytes()
    check("payload 612 byte", payload.size == LinecodeLogic.PAYLOAD_SIZE, "size=${payload.size}")
    check("payload sha256 cocok spec", DaInspectorLogic.sha256Hex(payload) == LinecodeLogic.PAYLOAD_SHA256)

    // ---------- DaPatchLogic vs berkas nyata ----------
    check("kontainer = MT6833_2.bin (sha256)", DaInspectorLogic.sha256Hex(container) == DaPatchLogic.EXPECTED_CONTAINER_SHA256)
    val da1Ext = DaInspectorLogic.extractDa1(container)
    check("ekstrak DA1: offset/panjang/sig spec", da1Ext != null && da1Ext.region.offset == 14812L && da1Ext.region.length == 334360L && da1Ext.region.sigLen == 256L,
        da1Ext?.region.toString())
    val da2Ext = DaPatchLogic.extractDa2(container)
    check("ekstrak DA2: offset 0x553F4 panjang 0x6705C addr 0x40000000",
        da2Ext != null && da2Ext.region.offset == 0x553F4L && da2Ext.region.length == 0x6705CL && da2Ext.region.addr == 0x40000000L,
        da2Ext?.region.toString())
    val da1 = da1Ext!!.bytes
    val da2 = da2Ext!!.bytes
    check("konstanta anti-rollback: 2x di DA2 (spec §4.4)", DaPatchLogic.countAntiRollback(da2) == 2,
        "count=${DaPatchLogic.countAntiRollback(da2)}")
    check("konstanta anti-rollback: 1x di DA1 (spec §4.4)", DaPatchLogic.countAntiRollback(da1) == 1,
        "count=${DaPatchLogic.countAntiRollback(da1)}")
    val (da2Patched, patchedCount) = DaPatchLogic.patchAntiRollbackAll(da2)
    check("patch semua kemunculan: 2 ditambal", patchedCount == 2)
    check("sesudah patch: 0 kemunculan tersisa", DaPatchLogic.countAntiRollback(da2Patched) == 0)
    check("patch tidak mengubah panjang DA2", da2Patched.size == da2.size)
    val binding = DaPatchLogic.computeHashBinding(da1, da2, da2Ext.region.sigLen.toInt())
    check("binding hash DA1<->DA2 ketemu", binding != null, "null")
    if (binding != null) {
        check("binding TERVERIFIKASI: hash DA2 asli memang di slot DA1",
            DaPatchLogic.verifyBinding(da1, da2, binding),
            "mode=${binding.mode} pos=${binding.pos} len=${binding.hashLenInput}")
    }
    val pair = DaPatchLogic.preparePatchedPair(container)
    check("pasangan ter-patch tersusun", pair != null)
    if (pair != null && binding != null) {
        check("DA1 ter-patch: panjang sama", pair.da1Patched.size == da1.size)
        check("DA2 ter-patch: sig terpotong", pair.da2PatchedNoSig.size == da2.size - da2Ext.region.sigLen.toInt(),
            "size=${pair.da2PatchedNoSig.size}")
        check("DA2 ter-patch: anti-rollback bersih", DaPatchLogic.countAntiRollback(pair.da2PatchedNoSig) == 0)
        check("ikatan baru TERVERIFIKASI: hash DA2 ter-patch ada di DA1 ter-patch",
            DaPatchLogic.verifyBinding(pair.da1Patched, pair.da2PatchedNoSig,
                DaPatchLogic.HashBinding(binding.pos, binding.mode, minOf(binding.hashLenInput, pair.da2PatchedNoSig.size))))
        check("jumlah tambalan dilaporkan = 2", pair.antiRollbackPatched == 2)
    }

    // ---------- DaSessionLogic: allowlist ----------
    check("allowlist: UPLOAD diterima", DaSessionLogic.validateCommand(DaSessionLogic.Cmd.UPLOAD.code))
    check("allowlist: READ_DATA diterima", DaSessionLogic.validateCommand(DaSessionLogic.Cmd.READ_DATA.code))
    check("allowlist: GET_EMMC_INFO diterima", DaSessionLogic.validateCommand(DaSessionLogic.Cmd.GET_EMMC_INFO.code))
    check("allowlist: BOOT_TO (mesin sesi) diterima", DaSessionLogic.validateCommand(DaSessionLogic.Cmd.BOOT_TO.code))
    check("blacklist: DOWNLOAD 0x010001 ditolak", !DaSessionLogic.validateCommand(0x010001))
    check("blacklist: FORMAT 0x010003 ditolak", !DaSessionLogic.validateCommand(0x010003))
    check("blacklist: WRITE_DATA 0x010004 ditolak", !DaSessionLogic.validateCommand(0x010004))
    check("blacklist: FORMAT_PARTITION 0x010006 ditolak", !DaSessionLogic.validateCommand(0x010006))
    check("blacklist: WRITE_EFUSE 0x01000E ditolak", !DaSessionLogic.validateCommand(0x01000E))
    check("blacklist: READ_EFUSE 0x01000F ditolak di v1.0", !DaSessionLogic.validateCommand(0x01000F))
    check("blacklist: peek ExtReadMem 0x0F0002 ditolak", !DaSessionLogic.validateCommand(0x0F0002))
    check("blacklist: peek32 ExtReadRegister 0x0F0004 ditolak", !DaSessionLogic.validateCommand(0x0F0004))
    check("blacklist: keys ExtKeyDerive 0x0F0006 ditolak", !DaSessionLogic.validateCommand(0x0F0006))
    check("blacklist: opcode acak ditolak", !DaSessionLogic.validateCommand(0x099999))
    check("blacklist: SET_REGISTER_VALUE 0x020009 ditolak", !DaSessionLogic.validateCommand(0x020009))

    // ---------- DaSessionLogic: framing ----------
    val pkt = DaSessionLogic.buildPacket(byteArrayOf(1, 2, 3))
    val hdr = DaSessionLogic.parsePacketHeader(pkt)
    check("framing: header magic+panjang", hdr != null && hdr.first == 1 && hdr.second == 3)
    check("framing: payload utuh", pkt.size == 15 && pkt[12] == 1.toByte() && pkt[14] == 3.toByte())
    check("framing: magic salah ditolak", DaSessionLogic.parsePacketHeader(ByteArray(12)) == null)
    check("EnvParams 20 byte", DaSessionLogic.buildEnvParams().size == 20)
    check("FlashOpParams 56 byte", DaSessionLogic.buildFlashOpParams(1, 8, 0, 100).size == 56)
    check("status anti-rollback bernama", DaSessionLogic.statusName(0xC0020053) == "DA_VERSION_ANTI_ROLLBACK_ERROR")
    check("status hash mismatch bernama", DaSessionLogic.statusName(0xC0070004) == "DA_HASH_MISMATCH")

    // ---------- DaSessionLogic: storage info sintetis ----------
    val emmc = ByteArray(96)
    DaSessionLogic.putU32le(emmc, 0, 1)
    DaSessionLogic.putU32le(emmc, 4, 512)
    DaSessionLogic.putU64le(emmc, 0x08, 0x400000)
    DaSessionLogic.putU64le(emmc, 0x40, 0xE90000000)
    val emmcInfo = DaSessionLogic.parseEmmcInfo(emmc)
    check("eMMC sintetis terparse", emmcInfo != null && emmcInfo.kindLabel == "EMMC" && emmcInfo.blockSize == 512L)
    check("eMMC total = jumlah section", emmcInfo != null && emmcInfo.totalSize == 0x400000L + 0xE90000000L)
    check("eMMC kind salah ditolak", DaSessionLogic.parseEmmcInfo(ByteArray(96)) == null)
    val ufs = ByteArray(56)
    DaSessionLogic.putU32le(ufs, 0, 0x30)
    DaSessionLogic.putU32le(ufs, 4, 4096)
    DaSessionLogic.putU64le(ufs, 24, 0xEE5800000)
    val ufsInfo = DaSessionLogic.parseUfsInfo(ufs)
    check("UFS sintetis terparse", ufsInfo != null && ufsInfo.kindLabel == "UFS" && ufsInfo.sections[2].second == 0xEE5800000L)

    // ---------- DaSessionLogic: GPT sintetis ----------
    val gptBlock = buildSyntheticGpt()
    val gpt = DaSessionLogic.parseGpt(gptBlock)
    check("GPT sintetis terparse (CRC lulus)", gpt != null, "null")
    if (gpt != null) {
        check("GPT sektor 512 terdeteksi", gpt.sectorSize == 512)
        check("GPT 2 partisi", gpt.partitions.size == 2, "${gpt.partitions.size}")
        val boot = gpt.partitions.firstOrNull { it.name == "boot" }
        check("GPT boot addr/size benar", boot != null && boot.address == 100L * 512 && boot.size == 100L * 512,
            boot.toString())
        val misc = gpt.partitions.firstOrNull { it.name == "misc" }
        check("GPT misc benar", misc != null && misc.address == 200L * 512 && misc.size == 32L * 512)
    }
    val gptCorrupt = gptBlock.copyOf()
    gptCorrupt[512 + 40] = (gptCorrupt[512 + 40] + 1).toByte() // rusak header tanpa perbaiki CRC
    check("GPT CRC rusak ditolak", DaSessionLogic.parseGpt(gptCorrupt) == null)
    check("blok acak bukan GPT", DaSessionLogic.parseGpt(ByteArray(32 * 1024)) == null)

    // ---------- DaSessionLogic: slot dari misc ----------
    val miscBytes = ByteArray(0x10000)
    miscBytes[0x800] = '_'.code.toByte(); miscBytes[0x801] = 'a'.code.toByte()
    check("slot _a terbaca dari misc@0x800", DaSessionLogic.parseActiveSlot(miscBytes) == "_a")
    val miscB = ByteArray(0x10000)
    miscB[0x800] = '_'.code.toByte(); miscB[0x801] = 'b'.code.toByte()
    check("slot _b terbaca", DaSessionLogic.parseActiveSlot(miscB) == "_b")
    check("misc kosong = tanpa slot", DaSessionLogic.parseActiveSlot(ByteArray(0x10000)) == null)
    check("misc terlalu pendek = null", DaSessionLogic.parseActiveSlot(ByteArray(0x100)) == null)

    // ---------- LogMaskLogic ----------
    val masked = LogMaskLogic.mask("IMEI target 354567890123456 terbaca")
    check("masking: IMEI 15 digit ter-mask sisa 4", masked.contains("***********3456") && !masked.contains("354567890123456"), masked)
    check("masking: kode status 0xC0020053 utuh", LogMaskLogic.mask("status 0xC0020053") == "status 0xC0020053")
    check("masking: angka pendek utuh", LogMaskLogic.mask("partisi 12 ukuran 4096") == "partisi 12 ukuran 4096")
    val socMasked = LogMaskLogic.mask("SOC ID: 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
    check("masking: SOC ID hex 64 ter-mask", !socMasked.contains("0123456789abcdef0123456789abcdef"), socMasked)
    val exported = LogMaskLogic.buildExport("Ekspor uji", "{\"imei\":\"354567890123456\"}", listOf("log biasa"))
    check("ekspor: header + sesi + log hadir & ter-mask",
        exported.contains("Ekspor uji") && exported.contains("log biasa") && !exported.contains("354567890123456"))

    // ---------- packageModelCheck (H): pemeriksa kecocokan paket ----------
    val matchByName = packageModelCheck("konfigurasi umum", listOf("MT6833_Android_scatter.txt", "preloader_p661n.bin", "boot.img"))
    check("paket: token p661n di nama file = MATCH", matchByName.verdict == PackageModelVerdict.MATCH_P661N, matchByName.line)
    val matchByScatter = packageModelCheck("platform: MT6833\nproject: itel_p661n_gl", listOf("boot.img"))
    check("paket: token p661n di teks scatter = MATCH", matchByScatter.verdict == PackageModelVerdict.MATCH_P661N)
    val mismatch = packageModelCheck("platform: MT6885", listOf("preloader_k6885v1_64.bin", "boot.img"))
    check("paket: preloader model lain = MISMATCH + kode disebut",
        mismatch.verdict == PackageModelVerdict.MISMATCH_OTHER && mismatch.line.contains("k6885v1") && mismatch.line.contains("JANGAN flash"),
        mismatch.line)
    val unreadable = packageModelCheck("platform: MT6833", listOf("boot.img", "system.img"))
    check("paket: tanpa petunjuk = UNREADABLE + kalimat jujur",
        unreadable.verdict == PackageModelVerdict.UNREADABLE && unreadable.line.contains("tidak terbaca"),
        unreadable.line)
    val unreadableNull = packageModelCheck(null, emptyList())
    check("paket: scatter null + tanpa file = UNREADABLE", unreadableNull.verdict == PackageModelVerdict.UNREADABLE)

    println("== v100-test: $pass PASS, $fail FAIL ==")
    if (fail > 0) kotlin.system.exitProcess(1)
}
