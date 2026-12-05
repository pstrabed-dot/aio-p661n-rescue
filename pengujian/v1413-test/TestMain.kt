import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import com.khajat.p661nrescue.usb.ImageMagicLogic
import com.khajat.p661nrescue.usb.LogSeverityLogic
import com.khajat.p661nrescue.usb.FullFlashMethods
import com.khajat.p661nrescue.usb.FullFlashMethod
import com.khajat.p661nrescue.usb.readSparseExpandedHead

// Uji offline v1.4.13 — paket PLANNING hasil ronde inspeksi
// 3 Des 2026 sore (semua planning, dibangun atas perintah user
// 17:49 "Build dulu aplikasi nya, untuk di tes ke ddani"):
//   M: peringatan ISI file Flash Partition (ImageMagicLogic) —
//      magic byte isi, dua lapis untuk sparse, PERINGATAN SAJA
//      (wording Inggris persis persetujuan user 16:36).
//   D: dialog bahaya lk + hitungan mundur 5 detik
//      (DangerCountdownButton) di dialog flash lk & Lock BL.
//   F: Full Flash Opsi A — label "Lock BL Prep" & "Vbmeta Off".
//   B: Bootloader — jembatan sesudah UBL, hitungan mundur Lock
//      BL, urutan lock TANPA erase (panduan relock grup teruji).
//   W: warna status Force (Memantau kuning, kirim switch biru).
//   L: warna log — level STAGE biru untuk penanda tahap &
//      progres persen; Hukum Warna lama tidak berubah.
// args: [0]=MainActivity.kt [1]=build.gradle.kts

var pass = 0
var fail = 0
fun check(name: String, cond: Boolean) {
    if (cond) { pass++; println("PASS: $name") } else { fail++; println("FAIL: $name") }
}

fun headOf(size: Int = 2048, fill: (ByteArray) -> Unit): ByteArray {
    val b = ByteArray(size)
    fill(b)
    return b
}

fun main(args: Array<String>) {
    val mainSrc = File(args[0]).readText()
    val gradleSrc = File(args[1]).readText()

    check("V1 versi aplikasi 1.4.13 / versionCode 134",
        gradleSrc.contains("versionName = \"1.4.13\"") && gradleSrc.contains("versionCode = 134"))

    // ---- M: ImageMagicLogic ----
    val bootHead = headOf { b -> "ANDROID!".toByteArray().copyInto(b) }
    val dtboHead = headOf { b -> b[0] = 0xD7.toByte(); b[1] = 0xB7.toByte(); b[2] = 0xAB.toByte(); b[3] = 0x1E.toByte() }
    val vbmetaHead = headOf { b -> "AVB0".toByteArray().copyInto(b) }
    val ext4Head = headOf { b -> b[1080] = 0x53.toByte(); b[1081] = 0xEF.toByte() }
    val erofsHead = headOf { b -> b[1024] = 0xE2.toByte(); b[1025] = 0xE1.toByte(); b[1026] = 0xF5.toByte(); b[1027] = 0xE0.toByte() }
    val zeroHead = headOf { }

    check("M1 magic ANDROID! = BOOT", ImageMagicLogic.detect(bootHead, false) == ImageMagicLogic.Family.BOOT)
    check("M2 magic DTBO = DTBO", ImageMagicLogic.detect(dtboHead, false) == ImageMagicLogic.Family.DTBO)
    check("M3 magic AVB0 = VBMETA", ImageMagicLogic.detect(vbmetaHead, false) == ImageMagicLogic.Family.VBMETA)
    check("M4 ext4 (offset 1080) = FILESYSTEM", ImageMagicLogic.detect(ext4Head, false) == ImageMagicLogic.Family.FILESYSTEM)
    check("M5 erofs (offset 1024) = FILESYSTEM", ImageMagicLogic.detect(erofsHead, false) == ImageMagicLogic.Family.FILESYSTEM)
    check("M6 kepala nol = UNKNOWN", ImageMagicLogic.detect(zeroHead, false) == ImageMagicLogic.Family.UNKNOWN)
    check("M7 sparse isi boot = BOOT (dua lapis)", ImageMagicLogic.detect(bootHead, true) == ImageMagicLogic.Family.BOOT)
    check("M8 sparse isi tak dikenal = SPARSE_UNKNOWN", ImageMagicLogic.detect(zeroHead, true) == ImageMagicLogic.Family.SPARSE_UNKNOWN)

    check("M9 boot -> boot DIAM", ImageMagicLogic.warningFor(ImageMagicLogic.Family.BOOT, "boot") == null)
    check("M10 boot -> vendor_boot DIAM", ImageMagicLogic.warningFor(ImageMagicLogic.Family.BOOT, "vendor_boot") == null)
    check("M11 vbmeta -> vbmeta_system DIAM", ImageMagicLogic.warningFor(ImageMagicLogic.Family.VBMETA, "vbmeta_system") == null)
    check("M12 filesystem -> super DIAM", ImageMagicLogic.warningFor(ImageMagicLogic.Family.FILESYSTEM, "super") == null)
    check("M13 filesystem -> vendor DIAM", ImageMagicLogic.warningFor(ImageMagicLogic.Family.FILESYSTEM, "vendor") == null)
    check("M14 dtbo -> dtbo DIAM", ImageMagicLogic.warningFor(ImageMagicLogic.Family.DTBO, "dtbo") == null)
    check("M15 boot -> dtbo PERINGATAN wording persis",
        ImageMagicLogic.warningFor(ImageMagicLogic.Family.BOOT, "dtbo") ==
            "Warning: this file looks like a boot image, but the target partition is dtbo. Double-check the file before flashing.")
    check("M16 vbmeta -> boot PERINGATAN wording persis",
        ImageMagicLogic.warningFor(ImageMagicLogic.Family.VBMETA, "boot") ==
            "Warning: this file looks like a vbmeta image, but the target partition is boot. Double-check the file before flashing.")
    check("M17 UNKNOWN -> boot PERINGATAN tak dikenal persis",
        ImageMagicLogic.warningFor(ImageMagicLogic.Family.UNKNOWN, "boot") ==
            "Warning: file type not recognized. Double-check the file before flashing.")
    check("M18 SPARSE_UNKNOWN -> super PERINGATAN tak dikenal",
        ImageMagicLogic.warningFor(ImageMagicLogic.Family.SPARSE_UNKNOWN, "super") ==
            "Warning: file type not recognized. Double-check the file before flashing.")
    check("M19 boot -> lk SELALU peringatan (lk tanpa magic baku)",
        ImageMagicLogic.warningFor(ImageMagicLogic.Family.BOOT, "lk") != null)
    check("M20 UNKNOWN -> logo SELALU peringatan",
        ImageMagicLogic.warningFor(ImageMagicLogic.Family.UNKNOWN, "logo") != null)
    check("M21 filesystem -> boot PERINGATAN (bukan diam)",
        ImageMagicLogic.warningFor(ImageMagicLogic.Family.FILESYSTEM, "boot") != null)

    // Sparse expanded head: bangun sparse mini (header 28B +
    // 1 chunk RAW 1 blok 4096 berisi ANDROID! di awal).
    val blk = 4096
    val raw = ByteArray(blk)
    "ANDROID!".toByteArray().copyInto(raw)
    val sparseBytes = ByteBuffer.allocate(28 + 12 + blk).order(ByteOrder.LITTLE_ENDIAN).apply {
        putInt(0xED26FF3A.toInt()); putShort(1.toShort()); putShort(0.toShort())
        putShort(28.toShort()); putShort(12.toShort()); putInt(blk); putInt(1); putInt(1); putInt(0)
        putShort(0xCAC1.toShort()); putShort(0.toShort()); putInt(1); putInt(12 + blk)
        put(raw)
    }.array()
    val expandedHead = readSparseExpandedHead({ ByteArrayInputStream(sparseBytes) }, ImageMagicLogic.HEAD_BYTES)
    check("M22 kepala ekspansi sparse terbaca & = BOOT",
        expandedHead != null && expandedHead.size == ImageMagicLogic.HEAD_BYTES &&
            ImageMagicLogic.detect(expandedHead, true) == ImageMagicLogic.Family.BOOT)
    check("M23 stream bukan sparse = null",
        readSparseExpandedHead({ ByteArrayInputStream(ByteArray(64)) }, 2048) == null)

    // ---- L: LogSeverityLogic STAGE ----
    val sev = LogSeverityLogic
    check("L1 penanda tahap === = STAGE", sev.classify("=== Sesi Flasher dimulai ===") == LogSeverityLogic.Level.STAGE)
    check("L2 progres Mengirim data = STAGE", sev.classify("Mengirim data: 62%") == LogSeverityLogic.Level.STAGE)
    check("L3 progres Mengirim paket = STAGE", sev.classify("Mengirim paket: 3%") == LogSeverityLogic.Level.STAGE)
    check("L4 regresi: mengirim generik tetap WARN",
        sev.classify("Sesi DA2: mengirim otentikasi SLA dummy acuan — SET_REMOTE_SEC_POLICY dengan tanda tangan nol 256 byte (tidak ada kunci SLA untuk DA ini di acuan publik).") == LogSeverityLogic.Level.WARN)
    check("L5 regresi: GAGAL tetap ERROR", sev.classify("FLASH GAGAL: vendor_boot (lihat log di atas).") == LogSeverityLogic.Level.ERROR)
    check("L6 regresi: BERHASIL tetap OK", sev.classify("FLASH BERHASIL: vendor_boot") == LogSeverityLogic.Level.OK)
    check("L7 regresi: baris info tetap NEUTRAL", sev.classify("Target terdeteksi: 0e8d:201c (fastboot)") == LogSeverityLogic.Level.NEUTRAL)
    check("L8 regresi: penimpa netral tetap menang", sev.classify("Tidak terhubung ke fastboot") == LogSeverityLogic.Level.NEUTRAL)

    // ---- F: label Full Flash ----
    check("F1 judul GROUP = Lock BL Prep", FullFlashMethods.info(FullFlashMethod.GROUP).title == "Lock BL Prep")
    check("F2 judul UPGRADE = Vbmeta Off", FullFlashMethods.info(FullFlashMethod.UPGRADE).title == "Vbmeta Off")
    check("F3 Scatter tetap RECOMMENDED", FullFlashMethods.info(FullFlashMethod.SCATTER).recommended)
    check("F4 label segmented Lock BL Prep di UI", mainSrc.contains("FullFlashMethod.GROUP to \"Lock BL Prep\""))
    check("F5 label segmented Vbmeta Off di UI", mainSrc.contains("FullFlashMethod.UPGRADE to \"Vbmeta Off\""))
    check("F6 tombol Start Lock BL Prep", mainSrc.contains("Text(\"Start Lock BL Prep\")"))
    check("F7 tombol Start Vbmeta Off", mainSrc.contains("Text(\"Start Vbmeta Off\")"))
    check("F8 label lama Start Upgrade ABSEN", !mainSrc.contains("Text(\"Start Upgrade\")"))
    check("F9 label lama (Group) di tombol ABSEN", !mainSrc.contains("Start Full Flash (Group)"))

    // ---- D: dialog bahaya + hitungan mundur ----
    check("D1 DangerCountdownButton terdefinisi", mainSrc.contains("private fun DangerCountdownButton("))
    check("D2 label hitungan Wait Ns", mainSrc.contains("\"Wait \${remaining}s…\""))
    check("D3 dialog flash lk memakai hitungan mundur",
        mainSrc.contains("if (partition == \"lk\") {\n                    DangerCountdownButton(\"Yes, Flash\")"))
    check("D4 dialog Lock BL memakai hitungan mundur",
        mainSrc.contains("DangerCountdownButton(\"Yes, Lock Bootloader\")"))
    check("D5 badan dialog lk menyebut akibat fastboot mati",
        mainSrc.contains("lk berisi fastboot itu sendiri"))
    check("D6 flashAction bersama dipakai dua cabang dialog",
        mainSrc.contains("val flashAction: () -> Unit = flashAction@{") &&
            mainSrc.contains("Button(onClick = { flashAction() })"))
    check("D7 kartu file memuat baris peringatan magic",
        mainSrc.contains("ImageMagicLogic.warningFor(fam, partition)"))

    // ---- B: Bootloader ----
    val lockStart = mainSrc.indexOf("fun executeLock()")
    val lockEnd = mainSrc.indexOf("// Status koneksi (bukan menu)", lockStart)
    val lockBody = if (lockStart >= 0 && lockEnd > lockStart) mainSrc.substring(lockStart, lockEnd) else ""
    check("B1 executeLock ditemukan", lockBody.isNotEmpty())
    check("B2 executeLock TANPA erase (urutan baru)", !lockBody.contains("fb.erase("))
    check("B3 executeLock tetap verifikasi segar unlocked+slot",
        lockBody.contains("LOCK DIBATALKAN: verifikasi akhir gagal"))
    check("B4 jembatan UBL: tombol Lanjut vbmeta tampil bersyarat ublDone",
        mainSrc.contains("if (ublDone) {") && mainSrc.contains("Text(\"Lanjut: Flash vbmeta (disable verity)\")"))
    check("B5 ublDone diset saat UBL berhasil", mainSrc.contains("ublDone = true"))
    check("B6 jembatan memilih metode UPGRADE + membuka Full Flash",
        mainSrc.contains("fullFlashMethod = FullFlashMethod.UPGRADE") && mainSrc.contains("openSection = \"fullflash\""))
    check("B7 teks dialog Lock BL tanpa langkah erase",
        !mainSrc.contains("2. Erase userdata + metadata (semua data terhapus)."))

    // ---- W: warna status Force ----
    check("W1 LISTENING kuning (StatusWarn) sendiri",
        mainSrc.contains("SessionState.LISTENING -> StatusWarn"))
    check("W2 BURSTING/WAITING biru aksen primary",
        mainSrc.contains("SessionState.BURSTING, SessionState.WAITING_FASTBOOT -> MaterialTheme.colorScheme.primary"))
    check("W3 logStageText biru lembut dua tema",
        mainSrc.contains("Color(0xFF8AB4F8)") && mainSrc.contains("Color(0xFF3367D6)"))
    check("W4 panel log memetakan STAGE ke logStageText",
        mainSrc.contains("LogSeverityLogic.Level.STAGE -> logStageText()"))

    println("TOTAL: $pass PASS, $fail FAIL")
    if (fail > 0) kotlin.system.exitProcess(1)
}
