# Prompt — Cari Solusi Gerbang SLA DA2 (Itel P55 5G / MT6833)

Salin semua teks di dalam kotak ini ke AI mana pun:

---

Kamu adalah peneliti keamanan Android/MediaTek. Aku sedang membangun aplikasi rescue Android-ke-Android (tanpa PC) untuk Itel P55 5G (P661N, SoC MediaTek MT6833 / Dimensity 6080, firmware V660). Semua fakta di bawah ini SUDAH TERBUKTI di perangkat asli lewat log sesi USB — jangan ragukan, dan jangan sarankan ulang jalan yang sudah terbukti mati.

KEADAAN YANG SUDAH LOLOS:
- Konfigurasi keamanan BROM unitku: SBC aktif, SLA NONAKTIF, DAA aktif.
- Download Agent kustomisasi Transsion "MT6833_2.bin" (AllInOne DA, build 2025-02-11, pasangan tecno.auth) LOLOS verifikasi DAA dari sesi preloader. DA1 tersinkron penuh (SYNC_SIGNAL → SETUP_ENVIRONMENT → SETUP_HW_INIT_PARAMS), info storage UFS terbaca.
- DA2 stok (421.724 byte) ter-upload ke 0x40000000 dan BOOT (ikatan hash DA1→DA2 terpenuhi; status ekor BOOT_TO = SYNC_SIGNAL 0x434E5953).

TEMBOKNYA (persis satu titik):
- Di tahap DA2, SLA_ENABLED_STATUS (devctrl GET 0x040016) = 1.
- Perintah flash UPLOAD (0x010002), READ_DATA (0x010005), dan GET_PARTITION_TBL_CATA (0x040009) semuanya dijawab 0xC0010003 UNSUPPORTED_COMMAND sebelum auth.
- SET_REMOTE_SEC_POLICY (0x02000B) dengan tanda tangan dummy 256 byte nol dijawab 0xC002004A (RsaOaepFailed, dari tabel error Penumbra) — DA2 menjalankan verifikasi RSA-OAEP beneran.
- DA2 menanam modulus RSA-2048 di offset relatif 0x646C4 — kandidat kunci verifikasi SLA-nya menurut analisis statis (konsensus panel peninjau, keyakinan ±85%; belum terbukti di perangkat). File tecno.auth hanya memuat sisi publiknya, dan TERBUKTI tidak memuat kunci privat apa pun (uji RSA: setiap field 256 byte gagal sebagai eksponen privat, setiap paruh 128 byte gagal sebagai faktor). Kunci privat pasangannya TIDAK ada di keyring publik mana pun: 46 kunci mtkclient + 1 kunci Penumbra sudah diuji (modulus BE/LE/word-swapped, 140 pola) — nol cocok. Dua sampel DA Transsion yang bisa diuji sama-sama memakai kunci per-DA (ruang DA di dalam zip firmware stok per model belum diuji; ekspektasi per-DA untuk sisanya sedang–tinggi). DA OEM lain memakai kunci platform yang privatnya publik, tapi DA mereka ditolak DAA di unit Transsion.
- DA2 menolak percakapan sinkron ulang ala DA1 (devctrl menjawab, tapi SYNC_SIGNAL + SETUP_ENVIRONMENT ditolak/dijawab UNSUPPORTED_COMMAND atau membuat endpoint macet).

PETUNJUK HIDUP — CARBONARA (eksploit boot_to DA1, terdokumentasi di Penumbra dan mtkclient): boot_to DA1 menerima alamat muat dari host tanpa cek batas → host bisa menulis slot hash referensi DA2 di memori DA1 → DA1 menerima DA2 termodifikasi (mis. verifikasi SLA-nya dipatch) TANPA kunci privat. DA-ku XFlash V5 dan slot hash DA1-ku persis tata letak V5 (slot di offset DA1 243520, string "MMU MAP: VA" di +0x30, berisi SHA-256 DA2 stok terpotong). Yang BELUM terjawab — pertanyaan penentunya: apakah handler boot_to di DA1 ARM 32-bit ini masih memakai alamat host langsung (rentan), atau sudah difix MediaTek (alamat dipaksa 0x40000000)? RE statis handler itu belum dilakukan; skrining penanda patch tidak konklusif.

YANG SUDAH TERBUKTI MATI (jangan sarankan lagi): auth dummy byte nol; semua keyring publik untuk DA ini; perburuan DA OEM lain; sinkron ulang DA2; keluarga perintah alternatif (tabel perintah mtkclient, Penumbra, dan aplikasiku byte-identik); mengekstrak kunci privat dari file auth (sudah diuji RSA — memang tidak ada); jalur tangga Linecode / pasangan DA ter-patch sebagai pintas gerbang (DA2 ter-patch = kode yang sama, handler SLA identik); Kamakiri/Kamakiri2 dan keluarga crash-preloader (hanya menyentuh SLA/DAA tahap BROM yang sudah terbuka di unitku — tidak mengubah verifikasi SLA di dalam DA2; pintu masuk crash-preloader juga tidak kupakai).

PERTANYAANKU — jawab dengan sumber yang bisa kucek (tautan repo/kode/dokumen), pisahkan tegas mana yang terbukti di perangkat MT6833 produksi dan mana teori:
1. Adakah metode yang diketahui untuk membaca/menulis flash lewat DA kustomisasi Transsion ini TANPA kunci privat SLA-nya? Termasuk: celah implementasi DA1 yang bisa dipakai sebelum BOOT_TO (di luar Carbonara di atas — dan nilai juga Carbonara itu sendiri: bukti keterterapannya di DA XFlash V5 ARM 32-bit), permukaan perintah DA1 sebelum BOOT_TO (catatan: UPLOAD/GET_PARTITION_TBL_CATA di sesi DA1 tersinkron sebelum BOOT_TO belum pernah dicoba di perangkatku — statusnya belum teruji, bukan mati), perintah/devctrl DA2 yang tidak menuntut auth SLA, atau perintah/urutan perintah yang mengubah status kebijakan keamanan (ingat status tetangga 0xC0020049 = RemoteSecurityPolicyDisabled).
2. Adakah riset/exploit publik untuk kelas MT6833/Dimensity 6080 yang bekerja pada tahap DA1 (sebelum BOOT_TO) atau di dalam DA2 sesudah boot (bukan bypass SLA/DAA tahap BROM — tahap itu sudah terbuka di unitku)?
3. Adakah temuan publik yang bisa diverifikasi tentang DA Transsion MT6833 lain (model Itel/Tecno/Infinix lain) yang menanam modulus platform (bukan per-DA) DAN lolos DAA di unit Transsion?
4. Adakah analisis tertulis publik (blog/write-up/slide/tesis) tentang internal SLA AllInOne DA (skema tantangan GET_DEV_FW_INFO, isi SlaChallengeData, jalur kondisional verifikasi) di luar kode dan komentar di repo mtkclient dan Penumbra?

BATASAN: tanpa tool berbayar (AMT/UnlockTool), tanpa kredensial bocoran, tanpa menyarankan membrick perangkat uji. Jawab dalam Bahasa Indonesia, istilah teknis tetap Inggris.
