import com.khajat.p661nrescue.usb.BromReadOnlyLogic
import com.khajat.p661nrescue.usb.LinecodeLogic

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) { pass++; println("PASS  $name") }
    else { fail++; println("FAIL  $name  $extra") }
}

fun main() {
    val L = BromReadOnlyLogic

    // ------------------------------------------------------------------
    // Perubahan 1a — pilihan varian handshake menurut PID (Port.py)
    // ------------------------------------------------------------------
    check(
        "varian: daftar BROM_PIDS persis Port.py",
        L.BROM_PIDS == setOf(0x0003, 0xF200, 0xD1E9, 0xD1E2, 0xD1EC, 0xD1DD),
        "actual=${L.BROM_PIDS}",
    )
    check("varian: PID 0x0003 (BROM) -> BROM", L.handshakeVariantForPid(0x0003) == BromReadOnlyLogic.HandshakeVariant.BROM)
    check("varian: PID 0x2000 (preloader) -> PRELOADER", L.handshakeVariantForPid(0x2000) == BromReadOnlyLogic.HandshakeVariant.PRELOADER)
    check("varian: PID 0xF200 (BROM alt Port.py) -> BROM", L.handshakeVariantForPid(0xF200) == BromReadOnlyLogic.HandshakeVariant.BROM)
    check("varian: PID 0xD1E9 (BROM alt Port.py) -> BROM", L.handshakeVariantForPid(0xD1E9) == BromReadOnlyLogic.HandshakeVariant.BROM)
    check("varian: PID 0x2001 (DA mode) -> PRELOADER (bukan daftar BROM)", L.handshakeVariantForPid(0x2001) == BromReadOnlyLogic.HandshakeVariant.PRELOADER)
    check("varian: PID asing 0x1234 -> PRELOADER", L.handshakeVariantForPid(0x1234) == BromReadOnlyLogic.HandshakeVariant.PRELOADER)

    // ------------------------------------------------------------------
    // Perubahan 1b — rencana byte handshake per varian
    // ------------------------------------------------------------------
    val bromPlan = L.handshakePlan(BromReadOnlyLogic.HandshakeVariant.BROM)
    check(
        "rencana BROM: A0 0A 50 05 semua bergema (perilaku lama persis)",
        bromPlan.map { it.byte } == listOf(0xA0.toByte(), 0x0A, 0x50, 0x05) && bromPlan.all { it.expectEcho },
        "actual=$bromPlan",
    )
    val prePlan = L.handshakePlan(BromReadOnlyLogic.HandshakeVariant.PRELOADER)
    check("rencana PRELOADER: 5 langkah (1 terpisah + 4 bergema)", prePlan.size == 5, "actual=${prePlan.size}")
    check(
        "rencana PRELOADER: langkah pertama 0xA0 TANPA gema",
        prePlan[0].byte == 0xA0.toByte() && !prePlan[0].expectEcho,
    )
    check(
        "rencana PRELOADER: sesudahnya A0 0A 50 05 semua bergema",
        prePlan.drop(1).map { it.byte } == listOf(0xA0.toByte(), 0x0A, 0x50, 0x05) && prePlan.drop(1).all { it.expectEcho },
        "actual=$prePlan",
    )
    check(
        "rencana PRELOADER: byte di kabel = A0 A0 0A 50 05 (urutan Port.py)",
        prePlan.map { it.byte } == listOf(0xA0.toByte(), 0xA0.toByte(), 0x0A, 0x50, 0x05),
    )

    // ------------------------------------------------------------------
    // Perubahan 1c — gerbang tahap: connect & tes read-only
    // ------------------------------------------------------------------
    check("gerbang: connectAllowed(BROM)", L.connectAllowed(BromReadOnlyLogic.MtkStage.BROM))
    check("gerbang: connectAllowed(PRELOADER)", L.connectAllowed(BromReadOnlyLogic.MtkStage.PRELOADER))
    check("gerbang: !connectAllowed(DA_MODE)", !L.connectAllowed(BromReadOnlyLogic.MtkStage.DA_MODE))
    check("gerbang: !connectAllowed(MTK_OTHER)", !L.connectAllowed(BromReadOnlyLogic.MtkStage.MTK_OTHER))
    check("gerbang: !connectAllowed(NOT_MTK)", !L.connectAllowed(BromReadOnlyLogic.MtkStage.NOT_MTK))
    check("gerbang: readOnlyTestAllowed(BROM)", L.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.BROM))
    check("gerbang: readOnlyTestAllowed(PRELOADER)", L.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.PRELOADER))
    check("gerbang: !readOnlyTestAllowed(DA_MODE)", !L.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.DA_MODE))
    check("gerbang: !readOnlyTestAllowed(MTK_OTHER)", !L.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.MTK_OTHER))
    check("gerbang: !readOnlyTestAllowed(NOT_MTK)", !L.readOnlyTestAllowed(BromReadOnlyLogic.MtkStage.NOT_MTK))
    check(
        "tahap: detectStage(0x0E8D, 0x2000) = PRELOADER",
        L.detectStage(0x0E8D, 0x2000) == BromReadOnlyLogic.MtkStage.PRELOADER,
    )
    check(
        "tahap: detectStage(0x0E8D, 0x0003) = BROM",
        L.detectStage(0x0E8D, 0x0003) == BromReadOnlyLogic.MtkStage.BROM,
    )

    // ------------------------------------------------------------------
    // Perubahan 2 — sesi preloader TIDAK membuka T1 (struktural)
    // ------------------------------------------------------------------
    check(
        "T1: unlockHwCodeForT1(BROM, 0x989) = 0x989",
        LinecodeLogic.unlockHwCodeForT1(BromReadOnlyLogic.MtkStage.BROM, 0x989) == 0x989,
    )
    check(
        "T1: unlockHwCodeForT1(PRELOADER, 0x989) = null (preloader tidak membuka T1)",
        LinecodeLogic.unlockHwCodeForT1(BromReadOnlyLogic.MtkStage.PRELOADER, 0x989) == null,
    )
    check(
        "T1: unlockHwCodeForT1(DA_MODE, 0x989) = null",
        LinecodeLogic.unlockHwCodeForT1(BromReadOnlyLogic.MtkStage.DA_MODE, 0x989) == null,
    )
    check(
        "T1: unlockHwCodeForT1(BROM, null) = null",
        LinecodeLogic.unlockHwCodeForT1(BromReadOnlyLogic.MtkStage.BROM, null) == null,
    )
    check(
        "T1: canRunT1(handshake, hasil unlock preloader) = false",
        !LinecodeLogic.canRunT1(true, LinecodeLogic.unlockHwCodeForT1(BromReadOnlyLogic.MtkStage.PRELOADER, 0x989)),
    )
    check(
        "T1: canRunT1(handshake, hasil unlock BROM) = true",
        LinecodeLogic.canRunT1(true, LinecodeLogic.unlockHwCodeForT1(BromReadOnlyLogic.MtkStage.BROM, 0x989)),
    )

    // ------------------------------------------------------------------
    // Perubahan 1d — laporan melabeli tahap PRELOADER dengan jujur
    // ------------------------------------------------------------------
    val hwOk = L.parseHwCodeResponse(byteArrayOf(0x09, 0x89.toByte(), 0x00, 0x00))
    val cfgOk = L.parseTargetConfigResponse(byteArrayOf(0x00, 0x00, 0x00, 0x07, 0x00, 0x00))
    val reportPre = L.buildReport(BromReadOnlyLogic.MtkStage.PRELOADER, hwOk, cfgOk, null, null)
    check(
        "laporan preloader: baris tahap menyebut PRELOADER",
        reportPre[0].contains("Preloader (PID 0x2000)"),
        "actual=${reportPre[0]}",
    )
    check(
        "laporan preloader: baris tahap TIDAK mengklaim BROM sebagai tahap sesi",
        !reportPre[0].startsWith("Tahap USB: BROM"),
        "actual=${reportPre[0]}",
    )
    check(
        "laporan preloader: label tahap menyatakan bukan BROM",
        L.stageLabel(BromReadOnlyLogic.MtkStage.PRELOADER).contains("Bukan BROM"),
        "actual=${L.stageLabel(BromReadOnlyLogic.MtkStage.PRELOADER)}",
    )
    val reportBrom = L.buildReport(BromReadOnlyLogic.MtkStage.BROM, hwOk, cfgOk, null, null)
    check(
        "laporan BROM: baris tahap menyebut BROM (regresi)",
        reportBrom[0].contains("BROM (PID 0x0003)"),
        "actual=${reportBrom[0]}",
    )
    check(
        "laporan preloader: vonis SBC/SLA/DAA tetap tersusun dari bacaan",
        reportPre.any { it.startsWith("Vonis terbaca:") },
    )
    val reportFail = L.buildReport(BromReadOnlyLogic.MtkStage.PRELOADER, null, null, null, null)
    check(
        "laporan preloader gagal baca: HW code dinyatakan TIDAK TERBACA",
        reportFail.any { it.contains("HW code: TIDAK TERBACA") },
    )
    check(
        "laporan preloader gagal baca: vonis keamanan tidak dikarang",
        reportFail.any { it.contains("vonis keamanan tidak bisa diberikan") },
    )

    // ------------------------------------------------------------------
    // Perubahan 3/4 — akumulator penampakan (watch + log Auto-Detect)
    // ------------------------------------------------------------------
    val keyPre = BromReadOnlyLogic.UsbDeviceKey(0x0E8D, 0x2000)
    val keyBrom = BromReadOnlyLogic.UsbDeviceKey(0x0E8D, 0x0003)
    val keyFb = BromReadOnlyLogic.UsbDeviceKey(0x0E8D, 0x201C)

    val acc = BromReadOnlyLogic.SightingAccumulator()
    val ev0 = acc.observe(emptyList(), 0)
    check("akumulator: sampel kosong -> tanpa peristiwa", ev0.isEmpty())
    check("akumulator: snapshot awal kosong", acc.snapshot().isEmpty())

    val ev1 = acc.observe(listOf(keyPre), 1200)
    check(
        "akumulator: attach pertama -> 1 peristiwa Attached pada cap sampel",
        ev1 == listOf(BromReadOnlyLogic.SightingEvent.Attached(keyPre, 1200)),
        "actual=$ev1",
    )
    var snap = acc.snapshot()
    check("akumulator: 1 sighting sesudah attach", snap.size == 1)
    check(
        "akumulator: firstSeen = cap attach, presentNow, attachCount 1",
        snap[0].firstSeenMs == 1200L && snap[0].presentNow && snap[0].attachCount == 1,
        "actual=${snap[0]}",
    )

    val ev2 = acc.observe(listOf(keyPre), 1800)
    check("akumulator: tetap hadir -> tanpa peristiwa baru", ev2.isEmpty())
    snap = acc.snapshot()
    check(
        "akumulator: tetap hadir -> lastSeen diperbarui, firstSeen tetap",
        snap[0].firstSeenMs == 1200L && snap[0].lastSeenMs == 1800L,
        "actual=${snap[0]}",
    )

    val ev3 = acc.observe(listOf(keyPre, keyBrom), 2000)
    check(
        "akumulator: perangkat kedua -> Attached hanya untuk yang baru",
        ev3 == listOf(BromReadOnlyLogic.SightingEvent.Attached(keyBrom, 2000)),
        "actual=$ev3",
    )
    check("akumulator: 2 sighting distinct", acc.snapshot().size == 2)

    val ev4 = acc.observe(listOf(keyBrom), 2600)
    check(
        "akumulator: preloader lepas -> Detached pada cap sampel",
        ev4 == listOf(BromReadOnlyLogic.SightingEvent.Detached(keyPre, 2600)),
        "actual=$ev4",
    )
    snap = acc.snapshot()
    val preSnap = snap.first { it.key == keyPre }
    check(
        "akumulator: sesudah lepas presentNow=false, firstSeen dipertahankan",
        !preSnap.presentNow && preSnap.firstSeenMs == 1200L,
        "actual=$preSnap",
    )

    val ev5 = acc.observe(listOf(keyBrom, keyPre), 3400)
    check(
        "akumulator: muncul lagi -> Attached kedua",
        ev5 == listOf(BromReadOnlyLogic.SightingEvent.Attached(keyPre, 3400)),
        "actual=$ev5",
    )
    snap = acc.snapshot()
    val preSnap2 = snap.first { it.key == keyPre }
    check(
        "akumulator: muncul lagi -> attachCount 2, firstSeen ASLI dipertahankan",
        preSnap2.attachCount == 2 && preSnap2.firstSeenMs == 1200L && preSnap2.presentNow,
        "actual=$preSnap2",
    )
    check(
        "akumulator: snapshot terurut menurut firstSeen",
        snap.map { it.key } == listOf(keyPre, keyBrom),
        "actual=${snap.map { it.key }}",
    )

    // Dua perangkat muncul di sampel yang sama: peristiwa deterministik.
    val acc2 = BromReadOnlyLogic.SightingAccumulator()
    val evBoth = acc2.observe(listOf(keyFb, keyPre), 500)
    check(
        "akumulator: attach serentak terurut menurut VID/PID",
        evBoth == listOf(
            BromReadOnlyLogic.SightingEvent.Attached(keyPre, 500),
            BromReadOnlyLogic.SightingEvent.Attached(keyFb, 500),
        ),
        "actual=$evBoth",
    )
    val evGone = acc2.observe(emptyList(), 900)
    check(
        "akumulator: semua lepas serentak -> 2 Detached",
        evGone.size == 2 && evGone.all { it is BromReadOnlyLogic.SightingEvent.Detached },
        "actual=$evGone",
    )
    check(
        "akumulator: duplikat dalam satu sampel dihitung satu perangkat",
        BromReadOnlyLogic.SightingAccumulator().apply { observe(listOf(keyPre, keyPre), 100) }.snapshot().size == 1,
    )

    acc2.reset()
    check("akumulator: reset mengosongkan snapshot", acc2.snapshot().isEmpty())
    val evAfterReset = acc2.observe(listOf(keyPre), 100)
    check(
        "akumulator: sesudah reset, perangkat yang sama dihitung attach baru",
        evAfterReset == listOf(BromReadOnlyLogic.SightingEvent.Attached(keyPre, 100)),
    )

    // ------------------------------------------------------------------
    // Regresi parser read-only (perilaku lama tidak berubah)
    // ------------------------------------------------------------------
    check("regresi: parseHwCodeResponse pendek -> null", L.parseHwCodeResponse(byteArrayOf(0x01)) == null)
    check(
        "regresi: parseHwCodeResponse MT6833 ok",
        hwOk != null && hwOk.hwCode == 0x0989 && hwOk.ok,
    )
    check(
        "regresi: target config bit SBC/SLA/DAA",
        cfgOk != null && cfgOk.config.sbc && cfgOk.config.sla && cfgOk.config.daa && cfgOk.ok,
    )
    // v1.2.2 (bedah JUMP_DA, J1): byte diperbarui ke susunan
    // BIG-endian (00 20 00 00) — susunan lama di asersi ini
    // (00 00 20 00) adalah byte LE yang mengkodekan tafsir yang
    // terbukti salah di perangkat; kebijakan sengaja dibalik.
    check(
        "regresi: parseJumpDaReply dword BE cocok alamat",
        L.parseJumpDaReply(byteArrayOf(0x00, 0x20, 0x00, 0x00), 0x200000)?.matchesAddress == true,
    )

    println("== v110-test: $pass PASS, $fail FAIL ==")
    if (fail > 0) kotlin.system.exitProcess(1)
}
