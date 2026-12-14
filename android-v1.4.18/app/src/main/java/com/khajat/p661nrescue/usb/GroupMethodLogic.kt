package com.khajat.p661nrescue.usb

/**
 * Logika murni fitur Full Flash FW + Lock BL "Cara Grup" (v0.22) —
 * sengaja TANPA dependensi Android supaya bisa diuji offline di JVM
 * biasa, mengikuti pola UpFwLogic.
 *
 * Metodenya BUKAN karangan aplikasi ini: disalin dari cara yang
 * dipakai & dilaporkan berhasil oleh grup Telegram ITEL P55 5G
 * INDONESIA (catatan Rose "lock-bootloader", varian --slot=all Neko,
 * panduan aman relock Your My, aturan tes-boot Arthur). Ringkasan
 * risetnya: references/TEMUAN-GRUP-TELEGRAM-27NOV2026.md di workspace
 * goal aplikasi ini.
 *
 * Inti cara grup:
 *  - Full flash manual = flash partisi stok ke KEDUA slot (a DAN b),
 *    lalu userdata, lalu DUA super.img berurutan (luar/root dulu,
 *    lalu yang di dalam folder Global), terakhir = `fastboot -w`
 *    (erase userdata + metadata). Slot B yang kotor = red state.
 *  - v0.27 (perbaikan audit total lubang #2): daftar berslot kini
 *    memuat odm + odm_dlkm — catatan Rose terverifikasi mem-flash
 *    keduanya ke dua slot sebelum lock, tetapi v0.22–v0.26 tidak
 *    memuatnya sama sekali, sehingga gerbang Lock BL bisa lulus
 *    sementara odm masih non-stok. odm/odm_dlkm BERSIFAT OPSIONAL
 *    di paket: paket yang tidak memuatnya TIDAK ditolak Metode
 *    Grup, tetapi dicatat di rencana (missingOdm) dan gerbang
 *    Lock BL tidak lulus otomatis dari sesi seperti itu.
 *  - Preloader TIDAK PERNAH di-flash lewat fastboot; file lain di
 *    paket (tee, tkv, tranfs, dll) tidak termasuk metode manual grup.
 *  - Lock BL aman hanya sesudah full flash stok penuh + HP terbukti
 *    boot normal ke sistem stok + slot aktif A. `flashing lock`
 *    adalah langkah TERAKHIR, bukan tombol bebas.
 *
 * BELUM PERNAH DIUJI DI HP: logika ini baru terbukti lewat uji
 * offline. Lock BL tetap fitur berisiko tertinggi di aplikasi ini —
 * gerbangnya mengurangi risiko, bukan menghilangkannya.
 */

// ---------------------------------------------------------------------------
// Klasifikasi isi folder firmware stok
// ---------------------------------------------------------------------------

/** Satu file di folder firmware. [relPath] relatif terhadap root folder
 *  yang dipilih user, mis. "boot.img" atau "Global/super.img". */
data class FolderEntry(val relPath: String, val name: String, val size: Long)

/** Partisi berslot yang di-flash cara grup, SESUAI URUTAN catatan
 *  Rose + varian Neko (keduanya memakai urutan ini). odm + odm_dlkm
 *  ditambahkan v0.27: catatan Rose terverifikasi memuat keduanya;
 *  lihat [GROUP_ODM_PARTITIONS] untuk perlakuan khususnya. */
val GROUP_SLOTTED_PARTITIONS: List<String> = listOf(
    "boot", "vendor_boot", "vbmeta", "vbmeta_system", "vbmeta_vendor", "lk", "dtbo",
    "odm", "odm_dlkm",
)

/** Pasangan partisi odm dari prosedur Rose (v0.27). Berbeda dari 7
 *  partisi inti: paket stok yang tidak memuat file-nya TIDAK ditolak
 *  Cara Grup — tetapi ketiadaannya dicatat dan menahan gerbang
 *  Lock BL (lihat lockBlockers). */
val GROUP_ODM_PARTITIONS: List<String> = listOf("odm", "odm_dlkm")

/** Nama file image yang dikenali per partisi (nama pertama yang
 *  ditemukan yang dipakai — selaras daftar Flash Full Firmware lama). */
val GROUP_IMAGE_NAMES: Map<String, List<String>> = mapOf(
    "lk" to listOf("lk.img", "lk.bin"),
    "logo" to listOf("logo.img", "logo.bin"),
    "dtbo" to listOf("dtbo.img"),
    "boot" to listOf("boot.img"),
    "vendor_boot" to listOf("vendor_boot.img"),
    "vendor" to listOf("vendor.img"),
    "super" to listOf("super.img"),
    "vbmeta" to listOf("vbmeta.img"),
    "vbmeta_system" to listOf("vbmeta_system.img"),
    "vbmeta_vendor" to listOf("vbmeta_vendor.img"),
    "odm" to listOf("odm.img"),
    "odm_dlkm" to listOf("odm_dlkm.img"),
    "userdata" to listOf("userdata.img"),
)

data class GroupFolderScan(
    /** File untuk 7 partisi berslot cara grup (dari root folder). */
    val slotted: Map<String, FolderEntry>,
    val userdata: FolderEntry?,
    /** super.img di root paket ("luar global", ±4 GB). */
    val superOuter: FolderEntry?,
    /** super.img di dalam subfolder Global ("dalam global", ±1 GB). */
    val superInner: FolderEntry?,
    /** File yang dikenali tapi tidak dipakai cara grup (vendor, logo)
     *  + semua file lain (preloader, tee, tkv, tranfs, scatter, file
     *  Global selain super, ...). TIDAK di-flash; dicatat di log. */
    val skipped: List<FolderEntry>,
) {
    /** Partisi odm (prosedur Rose) yang file-nya TIDAK ada di paket
     *  ini (v0.27). Kosong = paket memuat odm.img + odm_dlkm.img dan
     *  keduanya ikut ter-flash oleh Cara Grup. */
    val missingOdm: List<String>
        get() = GROUP_ODM_PARTITIONS.filter { it !in slotted }

    /** True bila sesi Cara Grup dari paket ini mem-flash odm +
     *  odm_dlkm ke kedua slot (syarat gerbang Lock BL lulus otomatis). */
    val odmComplete: Boolean
        get() = missingOdm.isEmpty()

    val supersFound: Int
        get() = (if (superOuter != null) 1 else 0) + (if (superInner != null) 1 else 0)

    /** Super yang dipakai wizard Up FW: menurut grup, untuk V612 super
     *  DALAM Global adalah yang benar; super luar hanya cadangan bila
     *  paket tidak punya folder Global. */
    val upFwSuper: FolderEntry? get() = superInner ?: superOuter
}

/**
 * Mengklasifikasikan daftar file folder firmware. Aturan:
 *  - File di root dicocokkan namanya (huruf kecil) ke [GROUP_IMAGE_NAMES].
 *  - File di subfolder "Global" (huruf apa pun): hanya super.img yang
 *    dipakai (super dalam); sisanya dilewati.
 *  - File di subfolder lain / lebih dalam: dilewati.
 *  - File root yang tidak cocok / cocok ke partisi di luar cara grup
 *    (vendor, logo): dilewati.
 */
fun classifyFirmwareFolder(entries: List<FolderEntry>): GroupFolderScan {
    val rootByName = mutableMapOf<String, FolderEntry>()
    var superInner: FolderEntry? = null
    val skipped = mutableListOf<FolderEntry>()
    val superNames = GROUP_IMAGE_NAMES.getValue("super").map { it.lowercase() }.toSet()

    for (e in entries) {
        val slash = e.relPath.indexOf('/')
        if (slash < 0) {
            rootByName.putIfAbsent(e.name.lowercase(), e)
        } else {
            val dir = e.relPath.substring(0, slash)
            val leaf = e.relPath.substring(slash + 1)
            val deeper = leaf.contains('/')
            if (!deeper && dir.equals("global", ignoreCase = true) &&
                e.name.lowercase() in superNames && superInner == null
            ) {
                superInner = e
            } else {
                skipped.add(e)
            }
        }
    }

    fun pickRoot(partition: String): FolderEntry? {
        for (n in GROUP_IMAGE_NAMES.getValue(partition)) {
            rootByName[n.lowercase()]?.let { return it }
        }
        return null
    }

    val slotted = linkedMapOf<String, FolderEntry>()
    for (p in GROUP_SLOTTED_PARTITIONS) {
        pickRoot(p)?.let { slotted[p] = it }
    }
    val usedRoot = HashSet<FolderEntry>()
    slotted.values.forEach { usedRoot.add(it) }
    val userdata = pickRoot("userdata")
    if (userdata != null) usedRoot.add(userdata)
    val superOuter = pickRoot("super")
    if (superOuter != null) usedRoot.add(superOuter)
    // Sisa file root (tak dikenal, atau vendor/logo yang memang tidak
    // termasuk metode manual grup) -> dilewati, dicatat apa adanya.
    for (e in entries) {
        if (!e.relPath.contains('/') && e !in usedRoot) skipped.add(e)
    }
    return GroupFolderScan(slotted, userdata, superOuter, superInner, skipped)
}

// ---------------------------------------------------------------------------
// Rencana langkah Full Flash (Cara Grup)
// ---------------------------------------------------------------------------

enum class FullFlashStepKind { IMAGE, SUPER, ERASE_USERDATA, ERASE_METADATA }

data class FullFlashStep(
    /** Partisi tujuan fastboot, mis. "boot_a", "super", "userdata". */
    val target: String,
    val kind: FullFlashStepKind,
    /** relPath file sumber; null untuk langkah erase. */
    val relPath: String?,
    /** Label manusiawi untuk log/UI. */
    val label: String,
)

data class FullFlashPlan(
    val steps: List<FullFlashStep>,
    /** Partisi berslot cara grup yang file-nya TIDAK ada di folder.
     *  Catatan Rose: flash SEMUA — paket tak lengkap berisiko bootloop,
     *  jadi wizard menolak mulai bila daftar ini tidak kosong.
     *  TIDAK memuat odm/odm_dlkm — pasangan itu dicatat terpisah di
     *  [missingOdm] dan tidak menggagalkan rencana (v0.27). */
    val missingSlotted: List<String>,
    /** odm/odm_dlkm yang tidak ada di paket (v0.27): langkahnya tidak
     *  dibuat, rencana tetap jalan, tetapi sesi ini tidak memenuhi
     *  gerbang Lock BL secara otomatis. */
    val missingOdm: List<String>,
    val supersFound: Int,
)

/**
 * Menyusun urutan langkah persis cara grup:
 *  1. Tujuh partisi berslot, masing-masing ke slot _a lalu _b.
 *  2. userdata.img (bila ada; partisi userdata tidak berslot).
 *  3. super luar (root) lalu super dalam (Global) — yang ada saja;
 *     pemanggil mencatat di log bila cuma satu yang ditemukan.
 *  4. Erase userdata + metadata (= `fastboot -w`).
 */
fun planFullFlash(scan: GroupFolderScan): FullFlashPlan {
    val steps = mutableListOf<FullFlashStep>()
    val missing = mutableListOf<String>()
    val missingOdm = mutableListOf<String>()
    for (p in GROUP_SLOTTED_PARTITIONS) {
        val file = scan.slotted[p]
        if (file == null) {
            // odm/odm_dlkm absen TIDAK menggagalkan rencana (v0.27);
            // 7 partisi inti absen tetap menggagalkan.
            if (p in GROUP_ODM_PARTITIONS) missingOdm.add(p) else missing.add(p)
            continue
        }
        steps.add(FullFlashStep("${p}_a", FullFlashStepKind.IMAGE, file.relPath, "$p slot A"))
        steps.add(FullFlashStep("${p}_b", FullFlashStepKind.IMAGE, file.relPath, "$p slot B"))
    }
    scan.userdata?.let {
        steps.add(FullFlashStep("userdata", FullFlashStepKind.IMAGE, it.relPath, "userdata"))
    }
    scan.superOuter?.let {
        steps.add(FullFlashStep("super", FullFlashStepKind.SUPER, it.relPath, "outer super (package root)"))
    }
    scan.superInner?.let {
        steps.add(FullFlashStep("super", FullFlashStepKind.SUPER, it.relPath, "inner super (Global folder)"))
    }
    steps.add(FullFlashStep("userdata", FullFlashStepKind.ERASE_USERDATA, null, "erase userdata (= fastboot -w)"))
    steps.add(FullFlashStep("metadata", FullFlashStepKind.ERASE_METADATA, null, "erase metadata (= fastboot -w)"))
    return FullFlashPlan(steps, missing, missingOdm, scan.supersFound)
}

// ---------------------------------------------------------------------------
// Gerbang Lock BL
// ---------------------------------------------------------------------------

/**
 * Keadaan gerbang wizard Lock BL. Nilai [unlocked] dan [currentSlot]
 * adalah jawaban getvar perangkat apa adanya ("yes"/"no", "a"/"b");
 * null = belum dibaca / perangkat tidak menjawab.
 */
data class LockGateState(
    val connected: Boolean,
    val unlocked: String?,
    val fullFlashDoneThisSession: Boolean,
    /** Pernyataan user bahwa full flash stok kedua slot sudah
     *  dilakukan. Ini PERNYATAAN, bukan verifikasi aplikasi. */
    val userClaimsFullFlash: Boolean,
    /** Centang manual: HP sudah direboot & terbukti boot normal ke
     *  sistem stok (aturan Arthur/Your My dari grup). */
    val bootTestConfirmed: Boolean,
    val currentSlot: String?,
    /** v0.27: true bila sesi Full Flash (Cara Grup) yang memenuhi
     *  gerbang 2 juga mem-flash odm + odm_dlkm (paketnya memuat
     *  keduanya). Bawaan true supaya keadaan tanpa sesi grup (jalur
     *  pernyataan murni) tidak berubah perilakunya. */
    val groupFlashOdmComplete: Boolean = true,
)

enum class LockBlocker {
    NOT_CONNECTED,
    ALREADY_LOCKED,
    UNLOCKED_UNKNOWN,
    NO_FULL_FLASH,
    ODM_UNVERIFIED,
    BOOT_TEST_UNCONFIRMED,
    SLOT_NOT_A,
}

/**
 * Daftar alasan tombol `flashing lock` masih terkunci, urut tetap.
 * Kosong = semua gerbang lulus.
 */
fun lockBlockers(s: LockGateState): List<LockBlocker> {
    if (!s.connected) return listOf(LockBlocker.NOT_CONNECTED)
    val out = mutableListOf<LockBlocker>()
    when (s.unlocked?.trim()?.lowercase()) {
        "no" -> out.add(LockBlocker.ALREADY_LOCKED)
        "yes" -> Unit
        else -> out.add(LockBlocker.UNLOCKED_UNKNOWN)
    }
    if (!s.fullFlashDoneThisSession && !s.userClaimsFullFlash) {
        out.add(LockBlocker.NO_FULL_FLASH)
    }
    // v0.27 (audit lubang #2): sesi Cara Grup selesai TETAPI paketnya
    // tidak memuat odm/odm_dlkm -> keduanya tidak ikut ter-flash,
    // padahal prosedur Rose mem-flash keduanya sebelum lock. Gerbang
    // TIDAK lulus otomatis; hanya jalur pernyataan user (dengan
    // peringatan tertulis di UI) yang bisa melewatinya.
    if (s.fullFlashDoneThisSession && !s.groupFlashOdmComplete && !s.userClaimsFullFlash) {
        out.add(LockBlocker.ODM_UNVERIFIED)
    }
    if (!s.bootTestConfirmed) out.add(LockBlocker.BOOT_TEST_UNCONFIRMED)
    if (s.currentSlot?.trim()?.lowercase() != "a") out.add(LockBlocker.SLOT_NOT_A)
    return out
}

fun lockReady(s: LockGateState): Boolean = lockBlockers(s).isEmpty()

/**
 * v1.4.16: vonis gerbang 2 Lock BL dari sesi Full Flash Scatter —
 * logika murni meniru pola gerbang Cara Grup (gfDoneOk + gfGateKey,
 * audit B3 v1.3.0): sesi hanya dihitung bila selesai sukses ATAS
 * perangkat yang sama dengan yang sedang tersambung (kunci tidak
 * null dan cocok). [scatterGate2Pass] menambahkan syarat odm:
 * gerbang lulus OTOMATIS hanya bila sesi itu juga mem-flash
 * odm + odm_dlkm (syarat v0.27).
 */
fun scatterGate2SessionValid(doneOk: Boolean, gateKey: String?, connectedKey: String?): Boolean =
    doneOk && gateKey != null && gateKey == connectedKey

fun scatterGate2Pass(doneOk: Boolean, gateKey: String?, connectedKey: String?, odmFlashed: Boolean): Boolean =
    scatterGate2SessionValid(doneOk, gateKey, connectedKey) && odmFlashed
