# Prompt riset — rantai BROM kamakiri2 untuk Itel P55 5G (P661N, MT6833)

Salin seluruh teks di dalam blok kode ke AI lain. Prompt ini menggantikan prompt lama soal SLA DA2 — keadaan sudah berubah.

```text
Kamu adalah peneliti keamanan firmware MediaTek. Aku sedang membangun aplikasi rescue Android-ke-Android (tanpa PC) untuk Itel P55 5G (P661N, Dimensity 6080 / MT6833, HW code 0x989), firmware V660, untuk menyelamatkan unit yang hard brick (layar mati, preloader mati, perangkat parkir di BROM). Perlakukan semua hasil di bawah sebagai FAKTA yang sudah dibuktikan di perangkat produksi dan dari bedah binary — jangan diagnosis ulang, jangan sarankan jalur yang sudah terbukti mati.

KEADAAN TERBUKTI:
- Target config unit: 0x00000005 (SBC aktif, SLA nonaktif di BROM, DAA aktif).
- DA Transsion MT6833_2.bin (AllInOne, build 2025-02-11, protokol XFlash V5) LOLOS DAA dan berjalan di unit ini. DA1 tersinkron penuh; info storage UFS terbaca.
- Gerbangnya ada di DA2: perintah storage (UPLOAD, READ_DATA, GET_PARTITION_TBL_CATA) menjawab 0xC0010003 karena perintah terlindungi BELUM TERDAFTAR sebelum autentikasi SLA berhasil (model registrasi, terbukti dari dekompilasi DA2).
- Verifikasi SLA DA2 dua tahap: RSA-OAEP-SHA256 + tahap hash khas Transsion yang mengikat hrid/chipid. Kunci privatnya per-DA, tidak ada di keyring publik mana pun (47 modulus diuji × 140 pola, nol cocok), tidak ada di file auth mana pun (tecno.auth / auth_sv5.auth tidak memuat material privat — terbukti uji RSA).
- Titik patch DA2 sudah diketahui persis dari dekompilasi: memaksa fungsi verifikasi SLA kembali 0 (4 byte). Pasangan DA terpatch (DA2 dipatch + hash-nya disambung ke slot hash DA1) sudah dibangun dan terverifikasi konsisten secara offline.

JALUR YANG SUDAH TERBUKTI MATI (jangan sarankan lagi):
- Dummy auth 256 byte nol → 0xC002004A RsaOaepFailed (RSA-nya benar-benar jalan).
- Keyring publik mtkclient/Penumbra; DA OEM lain (ditolak DAA); DA dari paket firmware (paket firmware Transsion terbukti TIDAK memuat DA — DA hidup di tool servis/dongle).
- Carbonara / CVE-2023-32871: MATI terbukti dari kode — boot_to di DA1 (build 2025 DAN build 2023) membuang alamat host dan memaksa 0x40000000.
- Baca storage di tahap DA1 sebelum BOOT_TO: mati terbukti di perangkat (11/11 percobaan 0xC0010003).
- Sinkronisasi ulang ala DA1 di DA2; keluarga perintah alternatif (tabel perintah identik di semua acuan); string "DA.SLA" (tidak ada di binary ini); HeapB8/heapbait (V6/XML saja, DA ini V5); permukaan preloader di luar protokol standar (terbukti standar-only dari binary preloader asli P661N).
- CVE-2025-20653, CVE-2025-20656, CVE-2025-20658: MT6833 tidak tercantum di daftar terdampak.
- Tool berbayar / dongle / server signing (AMT, UnlockTool, Chimera): di luar cakupan, titik. Jangan bahas cara mengekstrak apa pun dari tool berbayar.

RANTAI YANG SEDANG DIBUKTIKAN — kamakiri2 (payload BROM):
- Payload kamakiri2 untuk MT6833 ADA di mtkclient (mt6833_payload.bin) dan Penumbra (tabel kamakiri hw 0x989). Mekanismenya terbukti dari source payload: payload berjalan di konteks BROM dan memindahkan pointer buffer konfigurasi keamanan BROM ke buffer SRAM miliknya, sehingga uji DAA/SBC untuk SEND_DA berikutnya membaca buffer penyerang; DA1 terpatch (dengan hash DA2 terpatch tersambung) diterima, dan DA2 terpatch kami bisa dimuat.
- Ada bukti publik rantai kelas ini berjalan di unit MT6833 produksi lain (REVVL 6 Pro 5G: baca partisi penuh, unlock seccfg, masuk BROM via Vol+/Vol−) — TAPI nilai target config unit itu tidak pernah kami temukan tercantum.
- Yang belum ada: bukti produksi rantai ini di unit TRANSSION dengan config persis 0x00000005 (SBC on, DAA on, SLA off).

PERTANYAANKU — jawab hanya dengan sumber yang bisa dicek (tautan bulletin/repo/thread/log), pisahkan TERBUKTI DI PERANGKAT / TERBUKTI DI PLATFORM LAIN / TEORI:

1. Adakah laporan publik (XDA, GitHub issue/discussion, forum, blog) tentang kamakiri/kamakiri2 yang BERHASIL atau GAGAL di unit Transsion MT6833 mana pun (Itel/Tecno/Infinix)? Terutama yang menyebut target config, status SBC/DAA, atau error spesifik seperti 0x1A1D ("Kamakiri2 failed, cache issue"). Config berapa yang tercatat?
2. Adakah sumber publik yang mencantumkan target config unit REVVL 6 Pro 5G (MT6833) pada log mtkclient kamakiri2/xflashext yang beredar? Kalau ada, apakah config-nya sama dengan 0x00000005?
3. Adakah laporan bahwa payload kamakiri2 MT6833 GAGAL di unit produksi ber-DAA aktif karena alasan selain cache issue — misalnya BROM revision berbeda, atau patch ROM? Bedakan kegagalan payload (tahap BROM) dari kegagalan tahap DA.
4. CVE-2025-20696 (out-of-bounds write di DA, MT6833 tercantum, bulletin MediaTek Agustus 2025, ALPS09915215): adakah writeup, patch diff, atau penyebutan handler/fungsi DA yang terkena di sumber publik mana pun sesudah bulletin itu terbit?
5. Keluarga CVE Preloader MT6833 (CVE-2022-20056, CVE-2022-20059, CVE-2022-20060, CVE-2022-20073, CVE-2022-20074, CVE-2023-20725, CVE-2024-20056): adakah bukti publik soal versi/BSP preloader mana yang sudah membawa patch-nya — cukup untuk menilai preloader build 2024–2025 dari firmware Transsion masih rentan atau tidak?

BATASAN: jangan mengarang urutan perintah atau klaim bypass yang tidak teruji; kalau bukti publik untuk suatu pertanyaan tidak ada, katakan persis itu. Jawab dalam Bahasa Indonesia, istilah teknis tetap bahasa Inggris.
```
