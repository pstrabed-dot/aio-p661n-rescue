package com.khajat.p661nrescue.usb

/**
 * Logika murni fitur "Full Flash Scatter" (v0.25) —
 * TANPA dependensi Android supaya bisa diuji offline di JVM,
 * mengikuti pola UpFwLogic / GroupMethodLogic.
 *
 * Fitur ini mereplikasi perilaku fastboot-flasher / pawflash
 * (github.com/transsion-graveyard/fastboot-flasher, dibaca langsung
 * dari pawflash/src/plan.rs + mtk-scatter-parser): daftar partisi
 * TIDAK lagi daftar tetap seperti wizard Cara Grup, melainkan
 * dibaca dari file scatter paket firmware user sendiri
 * (MT6833_Android_scatter.txt) — persis cara AUP (Android Utility
 * Pro) dan pawflash menyusun rencana flash-nya:
 *  - Rencana dibangun OFFLINE dari scatter (dry-run) dan ditampilkan
 *    utuh sebelum satu byte pun dikirim.
 *  - Hanya entri is_download=true dengan file_name bukan "NONE"
 *    yang bisa masuk rencana.
 *  - Preloader dikecualikan & TERKUNCI (pawflash: include_preloader
 *    default mati; di sini bahkan tidak ada sakelar untuknya —
 *    bootloader fastboot memang tidak bisa menulis preloader, dan
 *    grup membuktikan mencentang preloader = hardbrick).
 *  - Paket tidak lengkap DITOLAK (pawflash: allow_incomplete_slots
 *    = false; catatan grup: "flash SEMUA, kalau tidak bootloop").
 *
 * Aturan khas P661N dari riset grup + Hovatek/XDA:
 *  - tkv & tranfs SELALU error verified-boot saat di-flash kecuali
 *    vbmeta sudah di-disable; HP boot normal tanpa keduanya; efek
 *    samping satu-satunya OTA gagal. Jadi keduanya bawaan MATI di
 *    rencana (bisa dinyalakan per item oleh user dengan peringatan).
 *  - persist (v1.4.0, F6 — Persist Partition Guard, usul panel):
 *    isinya data kalibrasi UNIK perangkat ini (sensor & sidik
 *    jari); image persist dari paket firmware bersifat generik,
 *    menimpanya bisa mematikan kalibrasi permanen. Ikut bawaan
 *    MATI dengan sakelar per item seperti tkv/tranfs.
 *  - Paket stok punya DUA scatter: root (utama) dan di subfolder
 *    Global. Pola grup (VendoraTools): tulis scatter root dulu,
 *    lalu scatter Global — partisi Global menimpa hasil tahap root
 *    untuk varian global/TGL. Tahap Global di sini hanya memakai
 *    entri yang file-nya benar-benar ada di subfolder Global; entri
 *    Global yang file-nya tidak ada TIDAK menggagalkan rencana
 *    (folder Global paket stok memang hanya membawa subset),
 *    melainkan dicatat sebagai globalMissing.
 *  - super di-flash lewat SparseFlasher (fastbootd), sama seperti
 *    wizard Up FW / Full Flash (Cara Grup).
 *
 * BELUM PERNAH DIUJI DI HP: yang terbukti hanya parser + rencana
 * lewat uji offline. Kesetaraan dengan AUP = kesetaraan daftar
 * partisi & urutan berdasarkan scatter yang sama, BUKAN jaminan
 * hasil di hardware.
 */

// ---------------------------------------------------------------------------
// Parser scatter MTK (format teks V1.1.2, gaya YAML longgar)
// ---------------------------------------------------------------------------

/**
 * Satu entri partisi dari file scatter. Nama & nilai disimpan apa
 * adanya dari file (kecuali [fileName]: "NONE"/kosong -> null).
 */
data class ScatterEntry(
    /** Nilai partition_index, mis. "SYS0" (boleh null). */
    val index: String?,
    /** partition_name persis seperti tertulis, mis. "boot", "tee1". */
    val name: String,
    /** file_name; null bila "NONE" atau kosong. */
    val fileName: String?,
    val isDownload: Boolean,
    /** Kolom "type" scatter (mis. "NORMAL_ROM"), boleh null. */
    val type: String?,
    /** Kolom "region" (mis. "EMMC_USER"), boleh null. */
    val region: String?,
    /** Kolom "operation_type" (mis. "UPDATE"), boleh null. */
    val operationType: String?,
    val linearStart: Long,
    val partitionSize: Long,
    val isReserved: Boolean,
) {
    /** Nama dasar huruf kecil tanpa akhiran slot _a/_b. */
    val baseName: String get() = scatterBaseName(name)

    /** "a"/"b" bila nama berakhiran _a/_b, selain itu null. */
    val slotSuffix: String? get() = scatterSlotSuffix(name)
}

/** Nama dasar: huruf kecil, akhiran _a/_b dibuang (selaras
 *  split_base_slot di mtk-scatter-parser). */
fun scatterBaseName(name: String): String {
    val lower = name.trim().lowercase()
    for (suffix in listOf("_a", "_b")) {
        if (lower.endsWith(suffix) && lower.length > suffix.length) {
            return lower.dropLast(suffix.length)
        }
    }
    return lower
}

/** Akhiran slot eksplisit pada nama scatter ("a"/"b"), atau null. */
fun scatterSlotSuffix(name: String): String? {
    val lower = name.trim().lowercase()
    return when {
        lower.endsWith("_a") && lower.length > 2 -> "a"
        lower.endsWith("_b") && lower.length > 2 -> "b"
        else -> null
    }
}

private fun scatterBool(raw: String?): Boolean =
    raw?.trim()?.lowercase() == "true"

private fun scatterNumber(raw: String?): Long {
    val s = raw?.trim()?.trim('"', '\'') ?: return 0L
    if (s.isEmpty()) return 0L
    return try {
        if (s.startsWith("0x") || s.startsWith("0X")) {
            s.substring(2).toLongOrNull(16) ?: 0L
        } else {
            s.toLongOrNull() ?: 0L
        }
    } catch (_: Exception) {
        0L
    }
}

private fun scatterFileName(raw: String?): String? {
    val s = raw?.trim()?.trim('"', '\'') ?: return null
    if (s.isEmpty() || s.equals("NONE", ignoreCase = true)) return null
    return s
}

/**
 * Parse teks scatter MTK menjadi daftar [ScatterEntry] sesuai urutan
 * file. Mengikuti parser longgar pawflash: catatan dimulai pada
 * baris yang diawali "-", pasangan "kunci: nilai" berikutnya masuk
 * ke catatan yang sama; baris sebelum catatan pertama (komentar #,
 * blok jangkar, dll) diabaikan. Hanya catatan yang punya
 * partition_name yang menjadi entri — blok "general" (platform,
 * project, config_version) dilewati sebagai partisi.
 *
 * Nilai file_name bisa mengandung karakter ":" di jalur Windows?
 * Tidak untuk scatter stok (nama file polos) — pemisahan memakai
 * ":" PERTAMA, sama seperti parser referensi.
 */
fun parseScatter(text: String): List<ScatterEntry> {
    val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
    val records = mutableListOf<MutableMap<String, String>>()
    var current: MutableMap<String, String>? = null

    fun putPair(map: MutableMap<String, String>, pair: String) {
        val idx = pair.indexOf(':')
        if (idx <= 0) return
        val key = pair.substring(0, idx).trim().lowercase()
        val value = pair.substring(idx + 1).trim()
        if (key.isNotEmpty()) map.putIfAbsent(key, value)
    }

    for (rawLine in normalized.lines()) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("#")) continue
        if (line == "-" || line.startsWith("- ")) {
            val rec = mutableMapOf<String, String>()
            records.add(rec)
            current = rec
            val rest = line.removePrefix("-").trim()
            if (rest.isNotEmpty()) putPair(rec, rest)
            continue
        }
        val rec = current ?: continue
        putPair(rec, line)
    }

    val out = mutableListOf<ScatterEntry>()
    for (rec in records) {
        val name = rec["partition_name"]?.trim()?.trim('"', '\'')?.takeIf { it.isNotEmpty() }
            ?: continue
        out.add(
            ScatterEntry(
                index = rec["partition_index"]?.trim()?.trim('"', '\'')?.takeIf { it.isNotEmpty() },
                name = name,
                fileName = scatterFileName(rec["file_name"]),
                isDownload = scatterBool(rec["is_download"]),
                type = rec["type"]?.trim()?.takeIf { it.isNotEmpty() },
                region = rec["region"]?.trim()?.takeIf { it.isNotEmpty() },
                operationType = rec["operation_type"]?.trim()?.takeIf { it.isNotEmpty() },
                linearStart = scatterNumber(rec["linear_start_addr"]),
                partitionSize = scatterNumber(rec["partition_size"]),
                isReserved = scatterBool(rec["is_reserved"]),
            )
        )
    }
    return out
}

// ---------------------------------------------------------------------------
// Rencana flash dari scatter (padanan PreviewPlan pawflash)
// ---------------------------------------------------------------------------

/** Partisi yang secara bawaan di-flash ke KEDUA slot pada fitur ini:
 *  tujuh partisi cara grup yang terbukti di P661N. Partisi scatter
 *  lain ikut kedua slot HANYA bila perangkat melaporkannya berslot
 *  (getvar has-slot) — pemanggil menggabungkan keduanya ke
 *  [buildScatterPlan] lewat parameter slottedBases. */
val SCATTER_DEFAULT_SLOTTED: Set<String> = setOf(
    "boot", "vendor_boot", "vbmeta", "vbmeta_system", "vbmeta_vendor", "lk", "dtbo",
)

/** Partisi opsional yang bawaan mati (lihat header file). */
val SCATTER_OPTIONAL_OFF: Set<String> = setOf("tkv", "tranfs", "persist")

/** Alasan baku tkv/tranfs dilewati — temuan Hovatek/XDA. */
const val SCATTER_TKV_TRANFS_REASON: String =
    "always fails verified-boot unless vbmeta has been disabled; the phone boots normally without it; the only side effect is OTA failure"

/** Alasan baku persist dilewati (v1.4.0 F6) — data kalibrasi unik
 *  perangkat; alasan tampil di rencana sebagai
 *  "persist dilewati (bawaan mati): <teks ini>". */
const val SCATTER_PERSIST_REASON: String =
    "it holds this device's unique calibration data (sensors & fingerprint) — the persist image from a package is generic and overwriting it can permanently kill the calibration"

enum class ScatterSkipKind {
    /** Preloader: dikecualikan permanen, tidak ada sakelar. */
    PRELOADER_LOCKED,

    /** Mode seleksi AUP (v1.4.15): entri yang centangnya dilepas
     *  user di daftar centang — keputusan user, bukan gerbang. */
    USER_OFF,

    /** tkv/tranfs/persist yang sakelarnya sedang mati. */
    OPTIONAL_OFF,

    /** Punya file_name tapi is_download=false di scatter. */
    NOT_DOWNLOAD,

    /** is_download=true tapi file_name NONE/kosong. */
    NO_IMAGE,
}

data class ScatterSkipped(
    /** Nama partisi seperti di scatter. */
    val name: String,
    val fileName: String?,
    val kind: ScatterSkipKind,
    /** Penjelasan manusiawi untuk layar rencana & log. */
    val reason: String,
    /** Tahap asal: 1 = scatter root, 2 = scatter Global. */
    val stage: Int,
)

data class ScatterStep(
    /** Posisi dalam daftar langkah (0-based) — kunci status UI. */
    val index: Int,
    /** Partisi tujuan fastboot persis, mis. "boot_a", "super". */
    val target: String,
    /** Nama dasar partisi, mis. "boot". */
    val base: String,
    val kind: FullFlashStepKind,
    /** relPath file sumber di folder user; null untuk langkah erase. */
    val fileRelPath: String?,
    /** Nama file seperti dirujuk scatter; null untuk erase. */
    val fileName: String?,
    /** Ukuran file sumber dalam byte; 0 untuk erase. */
    val size: Long,
    /** 1 = scatter root, 2 = scatter Global, 3 = penutup (erase). */
    val stage: Int,
    val label: String,
)

// ----------------------------------------------------------------------
// Pemeriksa kecocokan paket (v1.0, konversi riset gelombang 6 §5):
// dry-run memeriksa petunjuk model yang BENAR-BENAR bisa dibaca dari
// paket (teks scatter + nama file) sebelum user menekan flash.
// Hanya dua petunjuk yang dianggap terbaca:
//  1. token "p661n" di teks scatter / nama file -> cocok P661N.
//  2. pola nama preloader_<kode>_... dengan kode BUKAN p661n ->
//     petunjuk model LAIN (paket untuk perangkat lain).
// Di luar itu: TIDAK ADA petunjuk terbaca — fungsi menyatakan itu
// apa adanya ("versi paket tidak terbaca"), bukan mengarang vonis.
// ----------------------------------------------------------------------

enum class PackageModelVerdict { MATCH_P661N, MISMATCH_OTHER, UNREADABLE }

data class PackageCheck(
    val verdict: PackageModelVerdict,
    /** Baris yang ditampilkan di dry-run. */
    val line: String,
)

/** Pola nama file preloader MTK: preloader_<kodeperangkat>_....bin */
private val PRELOADER_NAME_PATTERN = Regex("(?i)preloader_([a-z0-9]+)_")

fun packageModelCheck(scatterText: String?, fileNames: List<String>): PackageCheck {
    val namesJoined = fileNames.joinToString(" ")
    val haystack = ((scatterText ?: "") + "\n" + namesJoined).lowercase()
    if (haystack.contains("p661n")) {
        return PackageCheck(
            PackageModelVerdict.MATCH_P661N,
            "Package match: model hint read = P661N (the 'p661n' token is present in the scatter / package file names).",
        )
    }
    val preloaderToken = PRELOADER_NAME_PATTERN.find(namesJoined)?.groupValues?.get(1)
        ?: PRELOADER_NAME_PATTERN.find(scatterText ?: "")?.groupValues?.get(1)
    if (preloaderToken != null) {
        return PackageCheck(
            PackageModelVerdict.MISMATCH_OTHER,
            "PACKAGE MATCH WARNING: this package's preloader name points to code '$preloaderToken', NOT p661n — " +
                "this package appears to be for another device. DO NOT flash it to a P661N.",
        )
    }
    return PackageCheck(
        PackageModelVerdict.UNREADABLE,
        "Package match: package version/model could not be read from the scatter or the file names — make sure yourself that this package really is for the P661N before flashing.",
    )
}

data class ScatterPlan(
    val steps: List<ScatterStep>,
    val skipped: List<ScatterSkipped>,
    /** "nama (file)" entri TAHAP ROOT yang ikut rencana tapi file-nya
     *  tidak ada di folder. Tidak kosong = rencana DITOLAK. */
    val missingFiles: List<String>,
    /** Base dengan entri slot eksplisit (_a/_b) yang pasangannya
     *  tidak lengkap di antara entri yang ikut. Tidak kosong =
     *  rencana DITOLAK (allow_incomplete_slots=false). */
    val incompleteSlots: List<String>,
    /** Entri tahap Global yang file-nya tidak ada di subfolder
     *  Global. Dicatat & dilewati, TIDAK menggagalkan rencana. */
    val globalMissing: List<String>,
    /** Entri scatter tanpa file & tanpa is_download (noise paket:
     *  partisi kalibrasi/sistem yang memang tidak di-flash). */
    val ignoredCount: Int,
    /** Total byte data file yang akan dikirim (langkah berslot
     *  dihitung per target — file-nya memang dikirim dua kali). */
    val totalBytes: Long,
    val rootScatterFound: Boolean,
    val globalScatterFound: Boolean,
) {
    val fileStepCount: Int
        get() = steps.count { it.kind == FullFlashStepKind.IMAGE || it.kind == FullFlashStepKind.SUPER }

    /** Rencana boleh dijalankan hanya bila scatter root ada, tidak
     *  ada file tahap-root yang hilang, tidak ada slot eksplisit
     *  yang pincang, dan ada minimal satu langkah file. */
    val valid: Boolean
        get() = rootScatterFound && missingFiles.isEmpty() &&
            incompleteSlots.isEmpty() && fileStepCount > 0
}

/** Nama file untuk pencarian di folder: scatter kadang menulis
 *  file_name dengan pemisah jalur — yang dicari nama daunnya. */
private fun scatterBasename(fileName: String): String =
    fileName.replace('\\', '/').substringAfterLast('/').trim()

// ---------------------------------------------------------------------------
// Daftar centang ala AUP (v1.4.15, keputusan user 6 Des 2026:
// "Full Flash jadi 1, kayak AUP 99%, kecuali preloader")
// ---------------------------------------------------------------------------
// Pengalaman AUP: scatter dimuat -> SEMUA entri tampil sebagai daftar
// baris bercentang; user bebas centang/lepas centang; yang dieksekusi
// hanya yang tercenang. Model murni di bawah ini yang memberi makan
// daftar itu di UI, dan [buildScatterPlan] mode seleksi
// (parameter selectedKeys) yang menyusun langkah dari centang user.
// Satu-satunya pengecualian dari AUP: preloader — barisnya tampil,
// tapi TIDAK bisa dicentang (fastboot tidak bisa menulis preloader;
// mencentangnya di AUP terbukti hardbrick di grup P661N).

/** Kunci stabil satu baris centang: "<tahap>:<nama entri huruf kecil>".
 *  Tahap 1 = scatter root, 2 = scatter Global. */
fun scatterChecklistKey(stage: Int, entryName: String): String =
    "$stage:${entryName.trim().lowercase()}"

/** Klasifikasi satu baris daftar centang. */
enum class ScatterRowKind {
    /** Bisa dicentang; file ada; is_download=true. */
    FLASHABLE,

    /** Preloader: tampil, terkunci mati selamanya. */
    PRELOADER_LOCKED,

    /** is_download=false di scatter — tidak bisa dicentang. */
    NOT_DOWNLOAD,

    /** is_download=true tapi file_name NONE — tidak ada image. */
    NO_IMAGE,

    /** File yang dirujuk scatter tidak ada di folder — baris
     *  nonaktif sendiri, TIDAK menggagalkan baris lain. */
    FILE_MISSING,
}

data class ScatterChecklistRow(
    /** Kunci untuk set seleksi UI (lihat [scatterChecklistKey]). */
    val key: String,
    /** Nama partisi persis seperti di scatter. */
    val name: String,
    /** Nama dasar huruf kecil (tanpa _a/_b). */
    val base: String,
    val fileName: String?,
    /** File ketemu di folder tahapnya (root / Global). */
    val filePresent: Boolean,
    /** Ukuran file di folder; 0 bila tidak ada. */
    val fileSize: Long,
    /** 1 = scatter root, 2 = scatter Global. */
    val stage: Int,
    /** Kolom tabel AUP (v1.4.16, dari screenshot AUP asli):
     *  linear_start_addr scatter (Offset) & partition_size
     *  (Length) & type (mis. NORMAL_ROM) — ditampilkan di baris. */
    val linearStart: Long = 0,
    val partitionSize: Long = 0,
    val scatterType: String? = null,
    val kind: ScatterRowKind,
    /** Teks info kecil di baris (alasan kunci / peringatan) — murni
     *  informasi; TIDAK mengubah centang dan TIDAK memblokir. */
    val note: String?,
) {
    /** Hanya baris FLASHABLE yang centangnya bisa digerakkan user. */
    val selectable: Boolean get() = kind == ScatterRowKind.FLASHABLE

    /** Centang bawaan saat scatter baru dimuat: semua FLASHABLE
     *  tercenang (persis daftar AUP) — preloader tidak pernah. */
    val defaultChecked: Boolean get() = kind == ScatterRowKind.FLASHABLE
}

/**
 * Menyusun daftar centang dari scatter root (+ Global) dan peta file
 * folder — parameter peta file sama seperti [buildScatterPlan].
 * Entri tanpa file_name dan tanpa is_download (noise paket) tidak
 * jadi baris (sama seperti ignoredCount di rencana lama).
 * Peringatan tkv/tranfs/persist hanya jadi [ScatterChecklistRow.note]
 * — barisnya tetap FLASHABLE dan tercenang bawaan (keputusan user:
 * user sendiri yang melepas centangnya bila tidak mau).
 */
fun buildScatterChecklist(
    rootScatter: List<ScatterEntry>?,
    globalScatter: List<ScatterEntry>?,
    rootFiles: Map<String, FolderEntry>,
    globalFiles: Map<String, FolderEntry>,
): List<ScatterChecklistRow> {
    val rows = mutableListOf<ScatterChecklistRow>()
    fun process(entries: List<ScatterEntry>, files: Map<String, FolderEntry>, stage: Int) {
        for (entry in entries) {
            val base = entry.baseName
            val file = entry.fileName?.let { files[scatterBasename(it).lowercase()] }
            val kind = when {
                base == "preloader" -> ScatterRowKind.PRELOADER_LOCKED
                !entry.isDownload && entry.fileName == null -> continue // noise: bukan baris
                !entry.isDownload -> ScatterRowKind.NOT_DOWNLOAD
                entry.fileName == null -> ScatterRowKind.NO_IMAGE
                file == null -> ScatterRowKind.FILE_MISSING
                else -> ScatterRowKind.FLASHABLE
            }
            val note = when {
                // v1.4.16 (perintah user 6 Des 2026 dari screenshot
                // perangkat v1.4.15): baris preloader TANPA teks
                // penjelasan apa pun — tampil polos seperti baris
                // lain, bedanya hanya checkbox nonaktif. Teks
                // "TERKUNCI — … grup" yang dulu tampil di baris ini
                // DIHAPUS total atas perintah user.
                kind == ScatterRowKind.PRELOADER_LOCKED -> null
                kind == ScatterRowKind.NOT_DOWNLOAD ->
                    "is_download=false in the scatter — not marked for writing"
                kind == ScatterRowKind.NO_IMAGE ->
                    "file_name NONE in the scatter — no image"
                kind == ScatterRowKind.FILE_MISSING ->
                    "file not present in this folder — row inactive, other rows can still run"
                base == "persist" -> "info: $SCATTER_PERSIST_REASON"
                base == "tkv" || base == "tranfs" -> "info: $SCATTER_TKV_TRANFS_REASON"
                else -> null
            }
            rows.add(
                ScatterChecklistRow(
                    key = scatterChecklistKey(stage, entry.name),
                    name = entry.name,
                    base = base,
                    fileName = entry.fileName,
                    filePresent = file != null,
                    fileSize = file?.size ?: 0L,
                    stage = stage,
                    linearStart = entry.linearStart,
                    partitionSize = entry.partitionSize,
                    scatterType = entry.type,
                    kind = kind,
                    note = note,
                )
            )
        }
    }
    if (rootScatter != null) process(rootScatter, rootFiles, 1)
    if (globalScatter != null) process(globalScatter, globalFiles, 2)
    return rows
}

/**
 * Format Length kolom AUP (v1.4.16): >= 1 GB → "8,63GB", >= 1 MB →
 * "40,00MB" (koma desimal, 2 angka, pola tabel AUP dari
 * screenshot); di bawah 1 MB tampil wajar (KB / byte).
 */
fun formatAupSize(bytes: Long): String = when {
    bytes < 0 -> "?"
    bytes >= 1024L * 1024 * 1024 -> "%.2f GB".format(bytes / 1073741824.0)
    bytes >= 1024L * 1024 -> "%.2f MB".format(bytes / 1048576.0)
    bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes byte"
}

/** Format Offset kolom AUP: hex tanpa nol di depan, mis. 0x2700000. */
fun formatScatterOffset(addr: Long): String = "0x%X".format(addr)

/** Set seleksi bawaan dari daftar centang: kunci semua baris yang
 *  [ScatterChecklistRow.defaultChecked]. */
fun defaultScatterSelection(rows: List<ScatterChecklistRow>): Set<String> =
    rows.filter { it.defaultChecked }.map { it.key }.toSet()

/**
 * Menyusun rencana flash dari scatter root (+ scatter Global bila
 * ada) dan peta file folder.
 *
 * @param rootScatter hasil parse scatter root; null bila file
 *  scatter root tidak ditemukan di folder.
 * @param globalScatter hasil parse scatter subfolder Global; null
 *  bila tidak ada.
 * @param rootFiles file di ROOT folder, kunci = nama file huruf
 *  kecil (basename), nilai = FolderEntry (relPath-nya nama itu
 *  sendiri).
 * @param globalFiles file di subfolder Global, kunci sama.
 * @param slottedBases base huruf kecil yang di-flash ke kedua slot
 *  (gabungan [SCATTER_DEFAULT_SLOTTED] + jawaban has-slot perangkat).
 * @param includeTkv / includeTranfs / includePersist sakelar per
 *  item dari UI (semua bawaan mati). Hanya berlaku mode lama
 *  (selectedKeys == null).
 * @param formatData bila true, rencana ditutup erase userdata +
 *  metadata (= `fastboot -w`).
 * @param selectedKeys (v1.4.15, mode seleksi AUP): bila diisi, rencana
 *  disusun HANYA dari entri yang kuncinya ada di set ini
 *  ([scatterChecklistKey]); gerbang OPTIONAL_OFF untuk
 *  tkv/tranfs/persist MATI di mode ini (centang user yang memutuskan),
 *  slot pincang TIDAK menolak rencana, dan file hilang hanya bisa
 *  muncul untuk entri tercenang (UI menonaktifkan baris tanpa file).
 *  Gerbang preloader tetap paling mutlak di kedua mode: preloader
 *  tidak pernah masuk langkah walau kuncinya dipaksa ada di set.
 *  Bila null, perilaku persis versi lama (gerbang lengkap).
 */
fun buildScatterPlan(
    rootScatter: List<ScatterEntry>?,
    globalScatter: List<ScatterEntry>?,
    rootFiles: Map<String, FolderEntry>,
    globalFiles: Map<String, FolderEntry>,
    slottedBases: Set<String>,
    includeTkv: Boolean,
    includeTranfs: Boolean,
    formatData: Boolean,
    includePersist: Boolean = false,
    selectedKeys: Set<String>? = null,
): ScatterPlan {
    val steps = mutableListOf<ScatterStep>()
    val skipped = mutableListOf<ScatterSkipped>()
    val missingFiles = mutableListOf<String>()
    val globalMissing = mutableListOf<String>()
    var ignoredCount = 0

    fun processStage(
        entries: List<ScatterEntry>,
        files: Map<String, FolderEntry>,
        stage: Int,
        missingOut: MutableList<String>,
    ): Set<String> {
        // Base yang entri slot eksplisitnya ikut tahap ini — untuk
        // pemeriksaan pasangan lengkap sesudah tahap diproses.
        val explicitBases = mutableMapOf<String, MutableSet<String>>()
        for (entry in entries) {
            val base = entry.baseName
            // --- gerbang klasifikasi, urut dari yang paling mutlak ---
            if (base == "preloader") {
                skipped.add(
                    ScatterSkipped(
                        entry.name, entry.fileName, ScatterSkipKind.PRELOADER_LOCKED,
                        "preloader skipped & locked — fastboot cannot write the preloader, and checking it in the scatter = hard brick (proven in the group)",
                        stage,
                    )
                )
                continue
            }
            if (!entry.isDownload) {
                if (entry.fileName != null) {
                    skipped.add(
                        ScatterSkipped(
                            entry.name, entry.fileName, ScatterSkipKind.NOT_DOWNLOAD,
                            "is_download=false in the scatter — the scatter itself does not mark it for writing",
                            stage,
                        )
                    )
                } else {
                    ignoredCount++
                }
                continue
            }
            if (entry.fileName == null) {
                skipped.add(
                    ScatterSkipped(
                        entry.name, null, ScatterSkipKind.NO_IMAGE,
                        "is_download=true but file_name NONE — no image to write",
                        stage,
                    )
                )
                continue
            }
            // Mode seleksi AUP (v1.4.15): sesudah gerbang mutlak di
            // atas (preloader / is_download / file_name), centang
            // user yang memutuskan — entri tak tercenang dilewati
            // sebagai USER_OFF dan gerbang OPTIONAL_OFF di bawah
            // tidak berlaku di mode ini.
            if (selectedKeys != null &&
                scatterChecklistKey(stage, entry.name) !in selectedKeys
            ) {
                skipped.add(
                    ScatterSkipped(
                        entry.name, entry.fileName, ScatterSkipKind.USER_OFF,
                        "not checked by the user in the Full Flash list",
                        stage,
                    )
                )
                continue
            }
            if (selectedKeys == null && base in SCATTER_OPTIONAL_OFF) {
                val on = when (base) {
                    "tkv" -> includeTkv
                    "persist" -> includePersist
                    else -> includeTranfs
                }
                if (!on) {
                    // v1.4.0 (F6): persist punya alasan sendiri
                    // (kalibrasi unik); tkv/tranfs tidak berubah.
                    val reason =
                        if (base == "persist") SCATTER_PERSIST_REASON else SCATTER_TKV_TRANFS_REASON
                    skipped.add(
                        ScatterSkipped(
                            entry.name, entry.fileName, ScatterSkipKind.OPTIONAL_OFF,
                            "$base skipped (off by default): $reason",
                            stage,
                        )
                    )
                    continue
                }
            }
            // --- entri ikut rencana: file-nya wajib ada ---
            val file = files[scatterBasename(entry.fileName).lowercase()]
            if (file == null) {
                missingOut.add("${entry.name} (${entry.fileName})")
                continue
            }
            val stageTag = if (stage == 2) "Global: " else ""
            when {
                base == "super" -> steps.add(
                    ScatterStep(
                        steps.size, "super", base, FullFlashStepKind.SUPER,
                        file.relPath, entry.fileName, file.size, stage,
                        "${stageTag}super (sparse, fastbootd)",
                    )
                )
                entry.slotSuffix != null -> {
                    explicitBases.getOrPut(base) { mutableSetOf() }.add(entry.slotSuffix!!)
                    steps.add(
                        ScatterStep(
                            steps.size, entry.name.lowercase(), base, FullFlashStepKind.IMAGE,
                            file.relPath, entry.fileName, file.size, stage,
                            "$stageTag${entry.name.lowercase()}",
                        )
                    )
                }
                base in slottedBases && base != "userdata" -> {
                    for (slot in listOf("a", "b")) {
                        steps.add(
                            ScatterStep(
                                steps.size, "${base}_$slot", base, FullFlashStepKind.IMAGE,
                                file.relPath, entry.fileName, file.size, stage,
                                "$stageTag$base slot ${slot.uppercase()}",
                            )
                        )
                    }
                }
                else -> steps.add(
                    ScatterStep(
                        steps.size, entry.name.lowercase(), base, FullFlashStepKind.IMAGE,
                        file.relPath, entry.fileName, file.size, stage,
                        "$stageTag${entry.name.lowercase()}",
                    )
                )
            }
        }
        return explicitBases.filterValues { it != setOf("a", "b") }.keys
    }

    var incompleteSlots: Set<String> = emptySet()
    if (rootScatter != null) {
        val inc = processStage(rootScatter, rootFiles, 1, missingFiles)
        // Mode seleksi AUP: slot pincang BUKAN penolak rencana —
        // user memutuskan sendiri lewat centangnya (keputusan
        // 6 Des 2026). Mode lama tetap menegakkannya.
        incompleteSlots = if (selectedKeys != null) emptySet() else inc
    }
    if (globalScatter != null) {
        // Pasangan slot eksplisit tahap Global tidak menggagalkan
        // rencana (folder Global memang subset) — cukup tahap root
        // yang ditegakkan; hasil tahap Global dibuang di sini.
        processStage(globalScatter, globalFiles, 2, globalMissing)
    }
    if (formatData) {
        steps.add(
            ScatterStep(
                steps.size, "userdata", "userdata", FullFlashStepKind.ERASE_USERDATA,
                null, null, 0L, 3, "erase userdata (= fastboot -w)",
            )
        )
        steps.add(
            ScatterStep(
                steps.size, "metadata", "metadata", FullFlashStepKind.ERASE_METADATA,
                null, null, 0L, 3, "erase metadata (= fastboot -w)",
            )
        )
    }
    return ScatterPlan(
        steps = steps,
        skipped = skipped,
        missingFiles = missingFiles,
        incompleteSlots = incompleteSlots.sorted(),
        globalMissing = globalMissing,
        ignoredCount = ignoredCount,
        totalBytes = steps.sumOf { it.size },
        rootScatterFound = rootScatter != null,
        globalScatterFound = globalScatter != null,
    )
}
