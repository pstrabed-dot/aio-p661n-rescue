import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.DaPatchLogic
import com.khajat.p661nrescue.usb.DaSessionLogic
import com.khajat.p661nrescue.usb.FlashSession
import com.khajat.p661nrescue.usb.LinecodeLogic
import java.io.File

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS  $name") }
    else { fail++; println("FAIL  $name  $extra") }
}

fun le32(v: Long): ByteArray = byteArrayOf(
    v.toByte(), (v ushr 8).toByte(), (v ushr 16).toByte(), (v ushr 24).toByte(),
)

fun main(args: Array<String>) {
    // args[0] = MT6833_2.bin nyata (hash spec fd05df0a…)
    // args[1] = MT6833_1.bin nyata (hash 3d3b463e…)
    val mt2 = File(args[0]).readBytes()
    val mt1 = File(args[1]).readBytes()

    // ------------------------------------------------------------------
    // Perbaikan 1 — ikat hash tangga (DaPatchLogic.prepareLadderPair)
    // ------------------------------------------------------------------
    check("ikat: sha256 MT6833_2 = nilai spec", DaPatchLogic.sha256Hex(mt2) == DaPatchLogic.EXPECTED_CONTAINER_SHA256)
    check("ikat: containerMatchesSpec(MT6833_2) = true", DaPatchLogic.containerMatchesSpec(mt2))
    check("ikat: containerMatchesSpec(MT6833_1) = false", !DaPatchLogic.containerMatchesSpec(mt1))

    val ready = DaPatchLogic.prepareLadderPair(mt2)
    check("ikat: MT6833_2 -> Ready", ready is DaPatchLogic.LadderPairResult.Ready)
    check(
        "ikat: Ready membawa pasangan non-null",
        (ready as? DaPatchLogic.LadderPairResult.Ready)?.pair != null,
    )

    val rejected = DaPatchLogic.prepareLadderPair(mt1)
    check("ikat: MT6833_1 -> HashRejected", rejected is DaPatchLogic.LadderPairResult.HashRejected)
    check(
        "ikat: HashRejected menyebut hash terbaca 3d3b463e…",
        (rejected as? DaPatchLogic.LadderPairResult.HashRejected)?.actualSha256 ==
            "3d3b463eba3a01d7e97d674c9c5ba25aeebc0331d0d5e65db2a42e4d9e23ad91",
        "actual=${(rejected as? DaPatchLogic.LadderPairResult.HashRejected)?.actualSha256}",
    )

    val random = ByteArray(4096) { (it * 31 + 7).toByte() }
    val rejRandom = DaPatchLogic.prepareLadderPair(random)
    check("ikat: file acak -> HashRejected", rejRandom is DaPatchLogic.LadderPairResult.HashRejected)
    check(
        "ikat: hash file acak = sha256 isinya",
        (rejRandom as? DaPatchLogic.LadderPairResult.HashRejected)?.actualSha256 == DaPatchLogic.sha256Hex(random),
    )

    val msg = DaPatchLogic.ladderHashRejectionMessage("3d3b463eba3a01d7e97d674c9c5ba25aeebc0331d0d5e65db2a42e4d9e23ad91")
    check("ikat: pesan penolakan menyebut hash terbaca", msg.contains("3d3b463eba3a01d7e97d674c9c5ba25aeebc0331d0d5e65db2a42e4d9e23ad91"))
    check("ikat: pesan penolakan menyebut hash syarat spec", msg.contains(DaPatchLogic.EXPECTED_CONTAINER_SHA256))
    check("ikat: pesan penolakan menyebut spec", msg.contains("spec"))

    // Jalur klasik TIDAK berubah: preparePatchedPair struktural tetap
    // menyusun pasangan dari MT6833_1 (yang menolaknya untuk tangga
    // hanya gerbang hash prepareLadderPair).
    check(
        "ikat: preparePatchedPair(MT6833_1) tetap menyusun (klasik tak terpengaruh)",
        DaPatchLogic.preparePatchedPair(mt1) != null,
    )

    // ------------------------------------------------------------------
    // Perbaikan 2 — putus sesi DA menggugurkan tahap sesi DA
    // ------------------------------------------------------------------
    val full = LinecodeLogic.LadderState(
        t1Passed = true, t2Passed = true, daJumped = true, t3aPassed = true, t3bPassed = true,
    )
    check("sesiDA: sebelum putus, backup terbuka", LinecodeLogic.canBackup(full))
    val afterDa = LinecodeLogic.onDaSessionDisconnect(full)
    check("sesiDA: t3bPassed gugur", !afterDa.t3bPassed)
    check("sesiDA: t3aPassed gugur", !afterDa.t3aPassed)
    check("sesiDA: backup terkunci lagi", !LinecodeLogic.canBackup(afterDa))
    check("sesiDA: T1 tetap lolos (milik sesi BROM)", afterDa.t1Passed)
    check("sesiDA: T2 tetap lolos (milik sesi BROM)", afterDa.t2Passed)
    check("sesiDA: daJumped tetap (milik sesi BROM)", afterDa.daJumped)
    check("sesiDA: T3a bisa diulang di sesi DA baru", LinecodeLogic.canRunT3a(afterDa))
    check("sesiDA: T3b belum bisa sebelum T3a ulang", !LinecodeLogic.canRunT3b(afterDa))
    val reClimbed = LinecodeLogic.onT3bPassed(LinecodeLogic.onT3aPassed(afterDa))
    check("sesiDA: sesudah T3a+T3b ulang, backup terbuka lagi", LinecodeLogic.canBackup(reClimbed))
    check(
        "sesiDA: putus dari state kosong tetap kosong",
        LinecodeLogic.onDaSessionDisconnect(LinecodeLogic.LadderState()) == LinecodeLogic.LadderState(),
    )

    // ------------------------------------------------------------------
    // Perbaikan 4 — langkah tangga tercatat di FlashSession "Linecode"
    // ------------------------------------------------------------------
    val tmp = File.createTempFile("flash-session-v101", ".jsonl")
    try {
        FlashSession.start(tmp, "Linecode")
        FlashSession.step(tmp, "Tahap 1 primitif read-only", "wValue 0x02FF — vonis ALIVE", true)
        FlashSession.step(tmp, "Tahap 2 trigger payload", "SRAM 0x100A00", true)
        FlashSession.step(tmp, "Kirim DA (tangga)", "MT6833_2.bin", true)
        FlashSession.step(tmp, "Tahap 3a sinkron + info storage", "UFS", true)
        val mid = FlashSession.read(tmp)
        check("sesi: wizard terbaca 'Linecode'", mid?.wizard == "Linecode")
        check("sesi: 4 langkah tercatat", mid?.steps?.size == 4, "steps=${mid?.steps?.size}")
        check("sesi: tanpa END = terputus (kartu Home muncul)", mid?.finished == false)
        check(
            "sesi: langkah terakhir = Tahap 3a",
            mid?.steps?.lastOrNull()?.step == "Tahap 3a sinkron + info storage",
        )
        FlashSession.step(tmp, "Tahap 3b upload DA2 + baca PGPT", "PGPT terbaca", true)
        FlashSession.end(tmp, true)
        val done = FlashSession.read(tmp)
        check("sesi: sesudah END ok, finished=true & finishedOk=true", done?.finished == true && done.finishedOk)
        check("sesi: 5 langkah tercatat penuh", done?.steps?.size == 5)

        // Skenario gagal tercatat: langkah gagal tanpa END tetap terbaca.
        FlashSession.start(tmp, "Linecode")
        FlashSession.step(tmp, "Tahap 1 primitif read-only", "wValue 0x02FF — vonis DEAD", false)
        val dead = FlashSession.read(tmp)
        check(
            "sesi: vonis gagal tercatat sebagai langkah ok=false",
            dead?.steps?.singleOrNull()?.ok == false,
        )
    } finally {
        tmp.delete()
    }

    // ------------------------------------------------------------------
    // Perbaikan 5a — cocok-silang nama backup ke PGPT terbaca
    // ------------------------------------------------------------------
    val entries = listOf(
        DaSessionLogic.GptPartition("boot", 0x1000, 0x2000),
        DaSessionLogic.GptPartition("nvram", 0x3000, 0x4000),
        DaSessionLogic.GptPartition("nvdata", 0x7000, 0x8000),
        DaSessionLogic.GptPartition("misc", 0xF000, 0x1000),
    )
    check("pgpt: 'nvram' ada", DaSessionLogic.pgptHasPartition(entries, "nvram"))
    check("pgpt: 'nvdata' ada", DaSessionLogic.pgptHasPartition(entries, "nvdata"))
    check("pgpt: tidak peka huruf ('NVRAM')", DaSessionLogic.pgptHasPartition(entries, "NVRAM"))
    check("pgpt: 'userdata' tidak ada -> ditolak", !DaSessionLogic.pgptHasPartition(entries, "userdata"))
    check("pgpt: daftar kosong -> ditolak", !DaSessionLogic.pgptHasPartition(emptyList(), "nvram"))
    check("pgpt: nama mirip 'nvram2' tidak lolos", !DaSessionLogic.pgptHasPartition(entries, "nvram2"))

    // ------------------------------------------------------------------
    // Perbaikan 5b — parse balasan JUMP_DA (BIG-endian)
    // v1.2.2 (bedah JUMP_DA, J1): asersi seksi ini DIBALIK dari
    // tafsir LE ke BE — tafsir LE terbukti salah di perangkat
    // 28 Nov (gema benar 00 20 00 00 dinyatakan gagal oleh
    // aplikasi). Kebijakan yang sengaja dibalik; preseden yang
    // sama dengan asersi basi v028 yang diperbarui di v1.1.1.
    // ------------------------------------------------------------------
    fun be32(v: Long): ByteArray = byteArrayOf(
        (v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte(),
    )
    val addr = 0x200000
    val okReply = BromReadOnlyLogic.parseJumpDaReply(be32(addr.toLong()), addr)
    check("jump: balasan BE = alamat -> matchesAddress", okReply?.matchesAddress == true)
    check("jump: dword BE terbaca penuh", okReply?.dword == addr.toLong())

    // Bukti regresi: byte perangkat yang tercatat (00 20 00 00)
    // dirakit dengan algoritma LAMA (LE, per byte shl 8*i)
    // menghasilkan 0x00002000 — angka persis di log perangkat
    // 28 Nov 12:44 yang dulu dibaca sebagai kegagalan.
    val devBytes = byteArrayOf(0x00, 0x20, 0x00, 0x00)
    var legacyDword = 0L
    for (i in 0..3) legacyDword = legacyDword or ((devBytes[i].toLong() and 0xFF) shl (8 * i))
    check("jump: rakitan LE lama atas byte perangkat = 0x00002000 (angka log)", legacyDword == 0x00002000L)
    check(
        "jump: byte perangkat yang sama lolos parse BE",
        BromReadOnlyLogic.parseJumpDaReply(devBytes, addr)?.matchesAddress == true,
    )

    // Balasan nol: gema 0 != alamat -> GAGAL.
    val divergent = BromReadOnlyLogic.parseJumpDaReply(byteArrayOf(0, 0, 0, 0), addr)
    check("jump: balasan nol -> vonis GAGAL", divergent?.matchesAddress == false)
    check("jump: balasan nol -> dword 0", divergent?.dword == 0L)

    val errReply = BromReadOnlyLogic.parseJumpDaReply(be32(0xC0060003L), addr)
    check("jump: balasan error 0xC0060003 -> tidak cocok alamat", errReply?.matchesAddress == false)
    check("jump: dword BE error terbaca utuh", errReply?.dword == 0xC0060003L)

    check(
        "jump: balasan pendek (<4 byte) -> null (tak ada vonis)",
        BromReadOnlyLogic.parseJumpDaReply(byteArrayOf(0, 0), addr) == null,
    )
    val otherAddr = BromReadOnlyLogic.parseJumpDaReply(be32(0x40000000L), 0x40000000)
    check("jump: alamat lain (0x40000000) cocok dengan balasannya", otherAddr?.matchesAddress == true)

    println("== v101-test: $pass PASS, $fail FAIL ==")
    if (fail > 0) kotlin.system.exitProcess(1)
}
