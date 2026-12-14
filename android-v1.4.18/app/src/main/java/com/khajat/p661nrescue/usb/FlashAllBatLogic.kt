package com.khajat.p661nrescue.usb

/**
 * Logika murni parser flash_all.bat (v1.4.16) — TANPA dependensi
 * Android supaya bisa diuji offline di JVM, mengikuti pola
 * ScatterLogic / UpFwLogic.
 *
 * Sumber acuan: bedah AUP v165 (RE-AUP-V165.md Q1) — parser
 * Firmware Update (Fastboot) AUP, SAMPIT::ParseXMFBTFW, menerima
 * flash_all.bat SELAIN scatter. Format baris yang dikenali di sini
 * persis kata kerja yang didukung AUP di jalur itu:
 *   fastboot %* flash <partisi> <path-file>
 *   fastboot %* erase <partisi>
 *   fastboot %* set_active <slot>
 * Baris lain (echo, rem, if, goto, pause, baris fastboot dengan
 * kata kerja lain seperti reboot / getvar / -w) DIABAIKAN — bukan
 * ditebak. Token "%*" (dan varian flag fastboot seperti "-w" di
 * posisi kata kerja) membuat baris tidak dikenali kecuali kata
 * kerja persis flash/erase/set_active yang muncul sesudah token
 * fastboot.
 *
 * Path file dinormalkan relatif terhadap lokasi bat/paket: pemisah
 * Windows "\" → "/", awalan "./" dibuang, jalur absolut Windows
 * (C:\...) dipotong dari segmen "images/" bila ada (selain itu
 * nama daunnya). Nama partisi disimpan VERBATIM dari bat — bat
 * sudah menulis sasarannya sendiri (mis. boot_a), jadi TIDAK ada
 * sintesis slot di jalur ini (beda dari jalur scatter).
 *
 * Preloader: baris flash preloader tampil di daftar tapi TERKUNCI
 * mati — pola yang sama dengan jalur scatter (fastboot tidak bisa
 * menulis preloader; mencentangnya terbukti hardbrick di grup).
 */

enum class BatAction { FLASH, ERASE, SET_ACTIVE }

data class BatLine(
    /** Nomor baris 1-based di file bat (untuk label & urutan). */
    val lineNo: Int,
    val action: BatAction,
    /** Partisi tujuan VERBATIM (flash/erase); null untuk set_active. */
    val partition: String?,
    /** Slot verbatim (set_active); null selain itu. */
    val slot: String?,
    /** Path file mentah seperti tertulis di bat; null selain flash. */
    val rawPath: String?,
    /** Path ternormalkan relatif paket; null selain flash. */
    val fileRelPath: String?,
)

private val BAT_VERBS = setOf("flash", "erase", "set_active")

/** Normalisasi path dari bat menjadi relPath paket (lihat header). */
fun normalizeBatPath(raw: String): String {
    var p = raw.trim().trim('"', '\'').replace('\\', '/')
    while (p.startsWith("./")) p = p.removePrefix("./")
    // Jalur absolut Windows / absolut POSIX: potong dari segmen
    // images/ bila ada; selain itu ambil nama daunnya.
    if (p.contains(":/") || p.startsWith("/")) {
        val idx = p.lowercase().indexOf("/images/")
        p = if (idx >= 0) p.substring(idx + 1) else p.substringAfterLast('/')
    }
    return p
}

private fun batTokens(line: String): List<String> =
    line.trim().split(Regex("\\s+")).map { it.trim('"', '\'') }.filter { it.isNotEmpty() }

/**
 * Parse teks flash_all.bat → daftar [BatLine] yang dikenali, urutan
 * file dipertahankan. Baris tanpa token fastboot / tanpa kata kerja
 * yang didukung diabaikan.
 */
fun parseFlashAllBat(text: String): List<BatLine> {
    val out = mutableListOf<BatLine>()
    val lines = text.replace("\r\n", "\n").replace('\r', '\n').lines()
    for ((i, rawLine) in lines.withIndex()) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue
        val lower = line.lowercase()
        if (lower.startsWith("rem ") || lower == "rem" || lower.startsWith("::") ||
            lower.startsWith("echo") || lower.startsWith("@echo")
        ) continue
        val tokens = batTokens(line)
        val fbIdx = tokens.indexOfFirst {
            val t = it.lowercase()
            t == "fastboot" || t == "fastboot.exe" || t.endsWith("/fastboot") ||
                t.endsWith("/fastboot.exe") || t == "%fastboot%"
        }
        if (fbIdx < 0) continue
        var j = fbIdx + 1
        // Lewati token "%*" (placeholder argumen gaya AUP/Xiaomi).
        while (j < tokens.size && tokens[j] == "%*") j++
        if (j >= tokens.size) continue
        val verb = tokens[j].lowercase()
        if (verb !in BAT_VERBS) continue
        when (verb) {
            "flash" -> {
                if (j + 2 >= tokens.size) continue
                val partition = tokens[j + 1]
                val rawPath = tokens[j + 2]
                out.add(
                    BatLine(
                        lineNo = i + 1, action = BatAction.FLASH,
                        partition = partition, slot = null,
                        rawPath = rawPath, fileRelPath = normalizeBatPath(rawPath),
                    )
                )
            }
            "erase" -> {
                if (j + 1 >= tokens.size) continue
                out.add(
                    BatLine(
                        lineNo = i + 1, action = BatAction.ERASE,
                        partition = tokens[j + 1], slot = null,
                        rawPath = null, fileRelPath = null,
                    )
                )
            }
            "set_active" -> {
                if (j + 1 >= tokens.size) continue
                out.add(
                    BatLine(
                        lineNo = i + 1, action = BatAction.SET_ACTIVE,
                        partition = null, slot = tokens[j + 1],
                        rawPath = null, fileRelPath = null,
                    )
                )
            }
        }
    }
    return out
}

// ---------------------------------------------------------------------------
// Daftar centang + langkah eksekusi flash_all.bat
// ---------------------------------------------------------------------------

enum class BatRowKind {
    /** Baris flash yang file-nya ada — centang bisa digerakkan. */
    FLASHABLE,

    /** Baris erase / set_active — selalu bisa dicentang. */
    ACTION,

    /** Baris flash preloader — tampil, TERKUNCI mati. */
    PRELOADER_LOCKED,

    /** Baris flash yang file-nya tidak ketemu di folder paket. */
    FILE_MISSING,
}

data class BatChecklistRow(
    /** Kunci stabil: nomor baris bat. */
    val key: String,
    val line: BatLine,
    val kind: BatRowKind,
    /** File ketemu di folder paket (hanya untuk flash). */
    val filePresent: Boolean,
    val fileSize: Long,
    /** relPath file yang benar-benar ketemu (bisa beda dari
     *  fileRelPath baris bila ketemu lewat nama daun). */
    val matchedRelPath: String?,
) {
    val selectable: Boolean get() = kind == BatRowKind.FLASHABLE || kind == BatRowKind.ACTION
    val defaultChecked: Boolean get() = selectable

    /** Label baris persis pengalaman AUP. */
    val label: String
        get() = when (line.action) {
            BatAction.FLASH -> line.partition ?: ""
            BatAction.ERASE -> "erase ${line.partition}"
            BatAction.SET_ACTIVE -> "set_active ${line.slot}"
        }
}

fun buildBatChecklist(
    lines: List<BatLine>,
    filesByRelPath: Map<String, FolderEntry>,
    filesByName: Map<String, FolderEntry>,
): List<BatChecklistRow> {
    return lines.map { line ->
        when (line.action) {
            BatAction.ERASE, BatAction.SET_ACTIVE -> BatChecklistRow(
                key = "bat:${line.lineNo}", line = line, kind = BatRowKind.ACTION,
                filePresent = false, fileSize = 0L, matchedRelPath = null,
            )
            BatAction.FLASH -> {
                val rel = line.fileRelPath
                val file = rel?.let { filesByRelPath[it.lowercase()] }
                    ?: rel?.let { filesByName[it.substringAfterLast('/').lowercase()] }
                val kind = when {
                    line.partition?.lowercase() == "preloader" -> BatRowKind.PRELOADER_LOCKED
                    file == null -> BatRowKind.FILE_MISSING
                    else -> BatRowKind.FLASHABLE
                }
                BatChecklistRow(
                    key = "bat:${line.lineNo}", line = line, kind = kind,
                    filePresent = file != null, fileSize = file?.size ?: 0L,
                    matchedRelPath = file?.relPath,
                )
            }
        }
    }
}

fun defaultBatSelection(rows: List<BatChecklistRow>): Set<String> =
    rows.filter { it.defaultChecked }.map { it.key }.toSet()

data class BatStep(
    /** Posisi dalam daftar langkah (0-based) — kunci status UI. */
    val index: Int,
    val action: BatAction,
    /** Partisi/slot tujuan VERBATIM dari bat. */
    val target: String,
    /** relPath file yang ketemu; null untuk erase/set_active. */
    val fileRelPath: String?,
    val size: Long,
    val label: String,
) {
    val isSuper: Boolean get() = action == BatAction.FLASH && target.lowercase() == "super"
}

/** Susun langkah eksekusi dari baris tercenang, urutan bat. */
fun buildBatSteps(rows: List<BatChecklistRow>, selectedKeys: Set<String>): List<BatStep> {
    val out = mutableListOf<BatStep>()
    for (row in rows) {
        if (row.key !in selectedKeys || !row.selectable) continue
        val line = row.line
        when (line.action) {
            BatAction.FLASH -> out.add(
                BatStep(
                    out.size, BatAction.FLASH, line.partition ?: continue,
                    row.matchedRelPath, row.fileSize, line.partition ?: "",
                )
            )
            BatAction.ERASE -> out.add(
                BatStep(out.size, BatAction.ERASE, line.partition ?: continue, null, 0L, "erase ${line.partition}")
            )
            BatAction.SET_ACTIVE -> out.add(
                BatStep(out.size, BatAction.SET_ACTIVE, line.slot ?: continue, null, 0L, "set_active ${line.slot}")
            )
        }
    }
    return out
}
