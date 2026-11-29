import com.khajat.p661nrescue.usb.DaInspectorLogic
import com.khajat.p661nrescue.usb.DaPatchLogic
import java.io.File
import java.security.MessageDigest

fun sha256(b: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

var fails = 0
fun check(name: String, ok: Boolean, detail: String = "") {
    println((if (ok) "PASS" else "FAIL") + " | " + name + if (detail.isNotEmpty()) " | $detail" else "")
    if (!ok) fails++
}

fun main(args: Array<String>) {
    val stock = File(args[0]).readBytes()
    val pair = File(args[1]).readBytes()
    val da1SplicedFile = File(args[2]).readBytes()
    val da2PatchedFile = File(args[3]).readBytes()

    // ---------- CONTROL: production binding semantics on the ORIGINAL pair ----------
    val sDa1 = DaInspectorLogic.extractDa1(stock)!!.bytes
    val sDa2Ext = DaPatchLogic.extractDa2(stock)!!
    val sDa2 = sDa2Ext.bytes
    val sSig = sDa2Ext.region.sigLen.toInt()
    check("control: stock DA2 region sigLen == 256", sSig == 256, "sigLen=$sSig")
    val sBinding = DaPatchLogic.computeHashBinding(sDa1, sDa2, sSig)
    check("control: computeHashBinding(stock) found", sBinding != null)
    if (sBinding != null) {
        check("control: binding pos == 243520", sBinding.pos == 243520, "pos=${sBinding.pos}")
        check("control: binding mode == 2 (SHA-256)", sBinding.mode == 2, "mode=${sBinding.mode}")
        check("control: binding hashLenInput == 421724", sBinding.hashLenInput == 421724, "len=${sBinding.hashLenInput}")
        check("control: verifyBinding(stock DA1, stock DA2) == true",
            DaPatchLogic.verifyBinding(sDa1, sDa2, sBinding))
    }
    val sNoSig = DaPatchLogic.stockDa2NoSig(stock)!!
    check("control: stockDa2NoSig sha256 == d9556aff...",
        sha256(sNoSig).startsWith("d9556aff"), sha256(sNoSig))

    // ---------- PARSE CHECK: new container under production parser ----------
    val parsed = DaInspectorLogic.parseContainer(pair)
    check("pair: parseContainer(new container) != null", parsed != null)
    val pDa1Ext = DaInspectorLogic.extractDa1(pair)
    check("pair: extractDa1(new) != null", pDa1Ext != null)
    val pDa2Ext = DaPatchLogic.extractDa2(pair)
    check("pair: extractDa2(new) != null", pDa2Ext != null)
    if (pDa1Ext != null && pDa2Ext != null) {
        check("pair: DA1 region offset/length unchanged",
            pDa1Ext.region.offset == 14812L && pDa1Ext.region.length == 334360L,
            "off=${pDa1Ext.region.offset} len=${pDa1Ext.region.length}")
        check("pair: DA2 region offset/length unchanged",
            pDa2Ext.region.offset == 349172L && pDa2Ext.region.length == 421980L,
            "off=${pDa2Ext.region.offset} len=${pDa2Ext.region.length}")
        check("pair: DA2 region sigLen still 256", pDa2Ext.region.sigLen == 256L,
            "sigLen=${pDa2Ext.region.sigLen}")
        check("pair: extracted DA1 == DA1-spliced.bin deliverable",
            pDa1Ext.bytes.contentEquals(da1SplicedFile))
        val expectDa2 = da2PatchedFile + ByteArray(256)
        check("pair: extracted DA2 == DA2-patched-nosig.bin + 256 zero bytes",
            pDa2Ext.bytes.contentEquals(expectDa2))
        check("pair: extracted DA2 tail is all zero",
            pDa2Ext.bytes.copyOfRange(421724, 421980).all { it == 0.toByte() })

        // ---------- PAIR BINDING: production semantics on the NEW pair ----------
        val pBinding = DaPatchLogic.computeHashBinding(pDa1Ext.bytes, pDa2Ext.bytes, 256)
        check("pair: computeHashBinding(new) found", pBinding != null)
        if (pBinding != null) {
            check("pair: binding pos == 243520", pBinding.pos == 243520, "pos=${pBinding.pos}")
            check("pair: binding mode == 2 (SHA-256)", pBinding.mode == 2, "mode=${pBinding.mode}")
            check("pair: binding hashLenInput == 421724", pBinding.hashLenInput == 421724,
                "len=${pBinding.hashLenInput}")
            check("pair: verifyBinding(new DA1, new DA2) == true",
                DaPatchLogic.verifyBinding(pDa1Ext.bytes, pDa2Ext.bytes, pBinding))
        }
        // Cross-check: spliced DA1 must NOT verify against the STOCK DA2 digest slot semantics
        val xBinding = DaPatchLogic.computeHashBinding(pDa1Ext.bytes, sDa2, 256)
        check("pair: spliced DA1 does not bind stock DA2 at slot (expected: binding search finds patched digest only)",
            xBinding == null || xBinding.pos != 243520 || !DaPatchLogic.verifyBinding(pDa1Ext.bytes, sDa2, xBinding),
            "xBinding=$xBinding")
    }

    println(if (fails == 0) "SEMUA UJI LULUS" else "GAGAL: $fails uji")
    if (fails > 0) kotlin.system.exitProcess(1)
}
