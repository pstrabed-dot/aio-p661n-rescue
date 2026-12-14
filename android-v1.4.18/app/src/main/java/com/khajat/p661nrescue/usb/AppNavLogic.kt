package com.khajat.p661nrescue.usb

/**
 * Logika murni arsitektur informasi aplikasi: destinasi
 * navigasi bawah, alat yang tinggal di Beranda, dan mode tema.
 * Tanpa dependensi Android/Compose — bisa diuji offline
 * (harness v130+) dan dipakai UI apa adanya.
 *
 * v1.3.4 — destinasi CARI DIHAPUS (perintah user 29 Nov 2026:
 * "hilangkan navigasi search, atau ganti aja dengan yang
 * lain"; diputuskan lewat panel AI dua ronde — diskusi +
 * debat, Prinsip AI: usulan mengganti Cari dengan destinasi
 * Log atau ikon+sheet pencarian sama-sama MATI dalam debat;
 * yang selamat adalah nav DUA tombol paling simple). Indeks
 * fitur + deep link pencarian pensiun bersama destinasinya:
 * alat dibuka dari kartu Beranda, seksi di dalamnya dibuka
 * manual (pengungkapan bertahap tetap utuh).
 *
 * Aturan bahasa user berlaku di semua string di sini: nama
 * fitur polos, istilah teknis bahasa Inggris aslinya, kredit
 * hanya di seksi "Sources & Credits".
 *
 * v1.3.6 (E — aturan bahasa user 29 Nov 2026, menggantikan
 * keputusan "bahasa tetap" 28 Nov): NAMA fitur/tombol/seksi
 * semua bahasa Inggris polos; penjelasan singkat, subtitle, dan
 * status tetap bahasa Indonesia. Label destinasi & opsi tema
 * ikut aturan ini; tagline kartu alat dipangkas jadi beberapa
 * kata (Hukum Teks v1.3.6 C).
 */
object AppNavLogic {

    /** Destinasi bar navigasi bawah mengambang (urut tampil). */
    enum class Destination(val label: String) {
        BERANDA("Home"),
        TENTANG("About"),
    }

    /** Alat yang dibuka dari kartu di Beranda. */
    enum class Tool(val title: String, val tagline: String) {
        FORCE(
            "Force Fastboot",
            "Spam the FASTBOOT token to the preloader over USB",
        ),
        FLASHER(
            "Flasher",
            "Flash partitions/firmware via fastboot, Full Flash, UBL & Lock BL, ADB sideload",
        ),
        BROM(
            "BROM",
            "BROM/preloader handshake, Send DA, XFlash DA session, Brick Diagnosis",
        ),
    }

    /** Mode tema dari Pengaturan di Tentang. */
    enum class ThemeMode(val stored: String, val label: String) {
        SISTEM("sistem", "System"),
        TERANG("terang", "Light"),
        GELAP("gelap", "Dark"),
    }

    /**
     * Mode dari nilai tersimpan. v1.4.1 (spec user, menggantikan
     * bawaan v1.3.1): bawaan = SISTEM — nilai kosong ATAU tidak
     * dikenal berarti belum ada pilihan tersimpan, jadi tema
     * mengikuti sistem. Pilihan eksplisit user di Tentang
     * (sistem/terang/gelap) selalu dihormati seperti sebelumnya.
     * Navigasi tetap charcoal di kedua mode (tidak berubah).
     */
    fun themeModeFromStored(value: String?): ThemeMode =
        ThemeMode.values().firstOrNull { it.stored == value } ?: ThemeMode.SISTEM

    /** Keputusan gelap/terang final dari mode + keadaan sistem. */
    fun isDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
        ThemeMode.SISTEM -> systemDark
        ThemeMode.TERANG -> false
        ThemeMode.GELAP -> true
    }

    /** Aksi tombol Back sistem (v1.3.1). */
    enum class BackAction {
        /** Panel log yang sedang terbuka dilipat dulu. */
        COLLAPSE_LOG,
        /** Alat yang terbuka ditutup — kembali ke daftar Beranda. */
        CLOSE_TOOL,
        /** Dari destinasi atas (Tentang) kembali ke Beranda. */
        GO_BERANDA,
        /** Akar Beranda: Back diserahkan ke sistem (keluar). */
        EXIT,
    }

    /**
     * v1.3.1 — Keputusan Back sistem sebagai fungsi murni
     * (perbaikan bug v1.3.0: Back keluar aplikasi dari mana pun
     * karena tidak ada BackHandler). Urutan = lapisan paling
     * atas dulu, meniru panah kembali TopAppBar untuk alat:
     * panel log terbuka (lapisan penutup konten) dilipat dulu,
     * lalu alat ditutup ke Beranda, lalu destinasi atas kembali
     * ke Beranda; di akar Beranda Back keluar seperti biasa.
     * Dialog/sheet menangani Back-nya sendiri (konvensi Android)
     * dan tidak dimodelkan di sini.
     */
    fun backAction(destination: Destination, toolOpen: Boolean, logExpanded: Boolean): BackAction = when {
        logExpanded -> BackAction.COLLAPSE_LOG
        toolOpen -> BackAction.CLOSE_TOOL
        destination != Destination.BERANDA -> BackAction.GO_BERANDA
        else -> BackAction.EXIT
    }
}
