# Draft Postingan Grup — DA MT6833_2.bin Terbukti Lolos di P55 5G
Status: DRAFT untuk nanti (dibuat 28 Nov 2026). Bukti yang sudah di tangan: DA diterima perangkat
(SEND_DA status akhir 0x0000, DAA lolos, log 12:44). Yang BELUM terbukti: sesi DA lanjutan (T3a,
menunggu uji v1.2.2) dan penyelamatan unit matot beneran. Sesuaikan klaim saat posting dengan
gerbang yang sudah lulus waktu itu.

## Versi sederhana

🔥 DA MT6833_2.bin TERBUKTI LOLOS di Itel P55 5G 🔥

File DA yang dulu pernah dishare di grup ini dan belum ada yang berhasil ngebuktiin,
sekarang TERBUKTI DITERIMA HP beneran.

✅ DA diterima perangkat — verifikasi DAA lolos
✅ Tanpa PC — dari HP ke HP pakai OTG
✅ Lolos di firmware V660 (versi terakhir) — yang selama ini dibilang grup sudah tidak bisa untuk DA gratis
✅ Tanpa server auth, tanpa tool berbayar

Dikirim pakai aplikasi yang lagi kubangun: AIO P661N Rescue.
Status: masih tahap pengujian, belum rilis.

By @Evenimaycry7

## Versi bukti

BUKTI LOG (uji di unit asli, 28 Nov 2026):

SEND_DA: parameter terkirim, status=0x0000 — OK
SEND_DA: jawaban akhir: checksum=0xBD76, status=0x0000 — OK
SEND_DA: status akhir BROM OK — DA diterima di SRAM

File: MT6833_2.bin — 771.152 byte
SHA-256: fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02
Firmware unit uji: V660 (ujung rantai OTA resmi)
Target config unit uji: SBC AKTIF, SLA nonaktif, DAA AKTIF
Host: HP Android kedua via OTG, aplikasi AIO P661N Rescue v1.2.1

Yang terbukti: DA diterima perangkat termasuk verifikasi tanda tangan DAA-nya.
Yang belum diuji: menyelamatkan unit matot beneran (belum ada unit brick untuk dites).

## Versi teknis

TEKNIS — jalur DA klasik via sesi preloader di Itel P55 5G (P661N, MT6833), firmware unit uji V660:

- Sesi: preloader (USB 0x0E8D:0x2000) ditahan dari HP host Android (USB host API, OTG).
- Handshake MediaTek lolos (gema terbalik), GET_HW_CODE = 0x0989 (MT6833),
  GET_TARGET_CONFIG = 0x00000005 → SBC on, SLA off, DAA on.
- Kontainer AllInOne MT6833_2.bin (Transsion Customized, build 2025-02-11) diparsing:
  region DA1 entri HW 0x6833 = 334.360 byte @ 0x00200000, sig_len 256 byte
  (SHA-256 region: df4640211d9212131a7fce484c7eb7a4eccbb3c12444b01889e0e34c9e4749c8).
- SEND_DA: parameter terverifikasi gema, transfer penuh, status akhir 0x0000 +
  checksum perangkat 0xBD76 → verifikasi tanda tangan DAA LOLOS.
- JUMP_DA: gema alamat big-endian sesuai acuan; DA1 TIDAK re-enumerasi ke PID 0x2001 —
  ia tetap di koneksi yang sama dan mengirim byte sinkron 0xC0 (topologi sama seperti
  kedua keluarga DA di mtkclient).
- Aplikasi mengunci file DA by hash (SHA-256 terpin) — file lain otomatis ditolak.

Kredit: DA adalah berkas bertanda tangan Transsion (terindeks diablosat/mtkescape sebagai
"P55 5G - AUTH"), bukan buatan saya. Acuan protokol: mtkclient (open source).
Aplikasi AIO P661N Rescue & pembuktian di perangkat: @Evenimaycry7.
Status: sesi DA lanjutan (baca info storage) tahap pengembangan; klaim unbrick unit matot
menunggu unit brick beneran untuk diuji.
