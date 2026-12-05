package com.khajat.p661nrescue.usb

/**
 * Masking identitas untuk Ekspor Log Sesi (v1.0, konversi riset
 * gelombang 6 §5: "MEID/identitas di-mask"). Logika murni.
 *
 * Yang di-mask:
 *  - Deretan byte hex terpisah spasi (>= 8 pasangan, format yang
 *    dipakai BromReadOnlyLogic.hex() untuk SOC ID / ME ID di log):
 *    semua diganti '*' kecuali 4 karakter terakhir. (v1.3.0: celah
 *    audit — format terpisah spasi ini sebelumnya TIDAK ter-mask
 *    sama sekali karena tidak cocok pola digit/hex menyatu.)
 *  - Token heksadesimal menyatu (>= 14 karakter hex yang memuat
 *    huruf a-f DAN digit, mis. SOC ID / MEID / HRID): sama, sisa 4
 *    terakhir. Ambang 14 menangkap MEID 14 karakter.
 *  - Token hex berawalan 0x dengan >= 12 digit hex (di atas kode
 *    status 8 digit yang memang dibagikan): sama.
 *  - Deretan digit panjang (>= 10 digit, mis. IMEI 15 digit,
 *    nomor seri numerik): sama, sisa 4 terakhir.
 * Urutan lintasan penting: hex menyatu SEBELUM digit, supaya token
 * campuran seperti "1234567890123abcdef" ter-mask utuh, bukan
 * menyisakan ekor hex sesudah lintasan digit.
 *
 * Yang TIDAK disentuh (disengaja — ini data teknis yang memang
 * dibagikan saat minta bantuan di grup): kode status pendek
 * (0xC0020053 = 8 hex, di bawah ambang), ukuran, nama partisi,
 * versi firmware.
 */
object LogMaskLogic {

    private val SPACED_HEX = Regex("(?i)(?:\\b[0-9a-f]{2}[ ]+){7,}[0-9a-f]{2}\\b")
    private val HEX_TOKEN = Regex("(?i)\\b[0-9a-f]{14,}\\b")
    private val PREFIXED_HEX = Regex("(?i)0x[0-9a-f]{12,}")
    private val DIGIT_RUN = Regex("\\d{10,}")

    private fun maskTail(v: String): String = "*".repeat(v.length - 4) + v.takeLast(4)

    private fun hasLetterAndDigit(v: String): Boolean =
        v.any { it in 'a'..'f' || it in 'A'..'F' } && v.any { it.isDigit() }

    fun mask(text: String): String {
        var out = SPACED_HEX.replace(text) { m -> maskTail(m.value) }
        out = HEX_TOKEN.replace(out) { m ->
            if (hasLetterAndDigit(m.value)) maskTail(m.value) else m.value
        }
        out = PREFIXED_HEX.replace(out) { m ->
            if (hasLetterAndDigit(m.value)) maskTail(m.value) else m.value
        }
        out = DIGIT_RUN.replace(out) { m -> maskTail(m.value) }
        return out
    }

    /** Susun berkas ekspor utuh: sesi flash persisten + log panel, semuanya ter-mask. */
    fun buildExport(header: String, sessionJsonl: String?, panelLines: List<String>): String {
        val sb = StringBuilder()
        sb.append(header).append("\n\n")
        sb.append("=== SESI FLASH (flash-session.jsonl) ===\n")
        sb.append(sessionJsonl?.takeIf { it.isNotBlank() } ?: "(tidak ada sesi flash tercatat)\n")
        if (!sb.endsWith("\n")) sb.append("\n")
        sb.append("\n=== LOG PANEL ===\n")
        if (panelLines.isEmpty()) {
            sb.append("(log panel kosong)\n")
        } else {
            panelLines.forEach { sb.append(it).append("\n") }
        }
        return mask(sb.toString())
    }
}
