# Perburuan Kandidat DA Alternatif (Langkah L3) — Verifikasi Ulang Independen

Tanggal: 5 Des 2026. Jenis: **100% offline / baca-saja**. Tidak ada kirim ke perangkat, tidak ada build, tidak ada edit source/STATUS.md/MEMORY.md, dan laporan ini **tidak merancang bypass/patch DA/SLA apa pun** — cakupannya hanya DA bertanda tangan resmi.

## Metode (persis STATUS.md seksi BEDAH PEMBUKA DA2 / BEDAH PASCA-v1.3.9 / PERBURUAN KUNCI INVERS)

- Keyring diekstrak ulang dari source: 46 modulus mtkclient `Library/Auth/sla_keys.py` + 1 modulus Penumbra `src/core/src/auth/keys.rs` ("Motorola ODMs") = **47 modulus** (skrip menegaskan hitungan ini; gagal bila ≠47).
- Uji per kandidat = kriteria mtkclient sendiri: modulus keyring (enkoding **BE / LE / word-swap**, pola penuh ≥100 byte) dicari di dalam biner kandidat. Kontainer AllInOne di-parse (parser proyek `test_da.py` di `rea-cases/firmware-da-hunt/`, format daconfig mtkclient) supaya hit dipetakan ke region-nya (DA2 = region alamat 0x40000000).
- Kontrol metode terreproduksi sesi ini: kontrol negatif `MT6833_2.bin` (fd05df0a…) = NOL cocok; modulus tertanam DA kita (pasangan tecno.auth) hanya muncul di DA kita sendiri + artefak turunannya.
- Cakupan sesi ini: **77 berkas → 42 isi unik (sha256)** dari `user/files`, `your_files`, `rea-cases/` (da-diablosat, da-gelombang5, da-auth-2, authzip-tools, da2-sla-re, mtkclient Loader, penumbra payloads), goal `files/` + `hidden_files/authzip-work` + `references/da-auth-zip`, dan ZIP unduhan browser `MT6833_DA_File.zip`. Ini **lebih luas** dari perburuan 29 Nov (26 isi unik): tambahan utamanya set SPFT hasil bedah `authzip-tools` (DA_PL/DA_SWSEC + ekstraksi MT6833-nya) yang belum tercakup waktu itu.
- Catatan jujur soal "modulus SLA per kandidat": untuk kandidat tanpa hit keyring, modulus SLA-nya sendiri tidak selalu bisa ditunjuk satu offset pasti tanpa RE per berkas (offset 0x4FF38 / 0x646C4 itu spesifik DA2 kita). Yang diuji — sesuai metode proyek — adalah kehadiran/ketidakhadiran modulus keyring di seluruh biner, yang memang kriteria penentu handle_sla kedua acuan.

## Tabel kandidat MT6833 (isi unik yang relevan)

| # | Kandidat (rep. path) | Ukuran | sha256 (awalan) | Identitas | Modulus keyring? | Plausibel lolos DAA unit Transsion? |
|---|---|---|---|---|---|---|
| 1 | `MT6833_2.bin` (kontrol; goal files/your_files/da-diablosat) | 771.152 | fd05df0a… | "Transsion Customized. 2025-01-16" | **TIDAK** (kontrol negatif) | **TERBUKTI di perangkat** (satu-satunya) |
| 2 | `MT6833_1.bin` (da-diablosat) | 765.552 | 3d3b463e… | "Transsion Customized. 2023-12-11"; entri MT6833: DA2 @ berkas 348.372, 417.180 byte | **TIDAK** (DA2-nya aa612896… juga NO MATCH; modulus tertanam DA-2025 juga absen di DA2 2023) | Plausibel (bertanda tangan Transsion, keluarga sama) — **belum teruji**; catatan STATUS: anti-rollback/ARB belum divonis untuk DA 2023 di unit V660 |
| 3 | `MTK_AllInOne_DA_1_33jr.bin` = `MTK_AllInOne_DA.bin` paket DA___AUTH (user/files; +4 dup) | 1.530.180 | c59b5d09… | AllInOne generik 2023; entri MT6833: DA1 330.088 @14.812, DA2 407.964 @344.900 | **TIDAK** | Tidak (generik MediaTek, bukan kustomisasi Transsion) |
| 4 | DA2 paket Oppo (`MT6833_15_2025_DA2.bin` = Preloader_DA2; da-auth-2 dkk.) | 410.108 | c1591cde… | Pasangan DA1 build Oppo 2021 (722bc214… terbukti STATUS) | **COCOK — "KaiOS" BE @ berkas 0x62124** | Tidak (tanda tangan OEM Oppo; DAA Transsion menolak DA non-Transsion — cf. bukti Hovatek 0x7024 di STATUS) |
| 5 | DA2 (1) ZIP (`MT6833_DA2 (1).bin`) | 410.108 | c3a3eb7c… | Keluarga Oppo, tanpa string merek | **COCOK — "KaiOS" BE @ 0x62124** | Tidak (sda.) |
| 6 | DA2 Vivo 2025 (`MT6833_2025_DA2.bin` = Vivo_Loader_MT6833_2025_DA2) | 419.964 | a218b7fd… | Vivo ("VIVO", "DA SLA Customer Disabled.") | **COCOK — "Generic" (oemkey.h V6) BE @ 0x4FA7D** | Tidak (OEM Vivo) |
| 7 | DA2 Vivo lain (`MT6833_DA2.bin` da-auth-2) | 411.004 | 9a3a1588… | Vivo_Loader_MT6833_DA2 | **TIDAK** | Tidak (OEM Vivo) |
| 8 | DA2 Common/saidanimelek26 (`MT6833_DA2_from-saidanimelek26.bin` = Common_MT6833_DA2) | 416.092 | 21ef28d3… | Common/generik | **COCOK ×2 — "KaiOS" BE @ 0x63774 + "Generic" BE @ 0x4F185** | Tidak (generik) |
| 9 | `DA_PL_M6833_HONOR.bin` (da-diablosat) | 763.968 | 2e6baf96… | AllInOne v3.3001 2025/01/01, Honor; DA2 region @347.892, 416.076 byte; string "DA SLA Customer Disabled." | **COCOK — "Generic" BE @ berkas 0xA4031 (di dalam region DA2-nya)** | Tidak (OEM Honor) |
| 10 | **BARU — DA2 MT6833 dari SPFT** (`authzip-tools/extracted-da/DA_PL_MT6833_DA2.bin`, isi sama di DA_PL_CRYPTO20_ & MTK_AllInOne_DA_ ekstraksi) | 407.644 | eb228146… / 25ce482f… / 3beba4cf… (3 salinan ekstraksi, isi DA2 sama) | Ekstraksi region MT6833 dari DA_PL generik SP Flash Tool (paket "Modified With Auth Bypass"); tertanam juga sebagai region e29r2 di kontainer SPFT faa046b6… | **COCOK — "KaiOS" BE @ 0x61680** | Tidak (generik MediaTek PL) |
| 11 | Kontainer SPFT besar (`DA_PL.bin` b0671c48…, `DA_PL_CRYPTO20.bin` 0cc3236b…, `MTK_AllInOne_DA.bin` faa046b6…) | 18.207.900 / 18.273.732 | — | Multi-SoC; 28–32 hit KaiOS/Rowan di region DA2 banyak SoC (termasuk MT6833 = isi #10) | COCOK (banyak region, bukan Transsion) | Tidak (generik) |
| 12 | Loader generik mtkclient (`MTK_DA_V5` aef23419…, `MTK_DA_V6` c4052322…, `MTK_AllInOne_DA_mt6590` 49a14137…) | 22,5 jt / 13,5 jt / 7,6 jt | — | Generik MediaTek; hit KaiOS/Rowan berulang (pola pustaka platform) | COCOK (bukan MT6833-Transsion) | Tidak |
| 13 | Semua DA1 standalone (722bc214… Oppo, 0f9bda3b…, dc4460e4…, dd1c2908…, 8a276ace…, 3b495557…, ead5d16b…, 61fd500e…, a89152d0…) + region DA1 (df464021… = DA1 kita) | 330–338 rb | — | Campuran OEM/generik | TIDAK (wajar: modulus SLA hidup di DA2) | — |
| 14 | Artefak turunan proyek — **bukan kandidat resmi, dicatat demi kelengkapan**: `DA1-spliced.bin` 2e6406aa…, `DA2-patched-nosig.bin` c2d31685…, pasangan di your_files/goal files | 334.360 / 421.724 | — | Turunan ter-patch dari fd05df0a…; modulus tertanam stok tetap ada @ DA2-rel 0x646C4 | TIDAK (isi stoknya memang tidak cocok) | Bukan DA bertanda tangan resmi — di luar kriteria tugas |
| 15 | Non-MT6833 / tak bisa diparse sbg kandidat: `DA_BR.bin` c4201a85…, `da_xml.bin` 38c1a93c…, carved AUP d60103a5…, DA_SWSEC ×2, Loader 2625/7687/iot | — | — | Bukan MT6833 / bukan kontainer DA XFlash | TIDAK | — |

## Vonis

1. **Nol kandidat Transsion yang cocok keyring.** Hanya 2 DA Transsion yang eksis di mesin (2025 fd05df0a… dan 2023 3d3b463e…) — keduanya NO MATCH, terreproduksi independen sesi ini. Premis L3 ("kandidat Transsion lain mungkin menanam kunci platform") tetap **tidak didukung sampel mana pun**: 2/2 DA Transsion memakai modulus per-DA.
2. **Semua yang COCOK keyring adalah non-Transsion** (Oppo ×2 isi, Vivo, Common, Honor, generik SPFT/mtkclient). Modulus cocok membuka handle_sla *di dalam DA2 itu*, tetapi DA1-nya tidak akan lolos DAA BROM unit Transsion (DAA aktif terbukti perangkat; satu-satunya yang pernah lolos = DA Transsion). **Tidak ada kandidat yang memenuhi dua syarat sekaligus.**
3. **Satu-satunya temuan baru sesi ini** = isi DA2 #10 (407.644 byte, SPFT): cocok "KaiOS" — tetapi generik, jadi tidak mengubah peta; ia hanya menutup celah cakupan authzip-tools yang belum diuji perburuan 29 Nov.

## Peringkat kelayakan uji perangkat di masa depan (keputusan kirim = tangan user)

- **Peringkat #1 — MT6833_1.bin (3d3b463e…, Transsion 2023):** satu-satunya kandidat yang *mungkin* lolos DAA (bertanda tangan Transsion). Tetapi jujur: modulusnya TIDAK cocok keyring, jadi gerbang SLA DA2-nya diperkirakan sama persis — uji perangkatnya hanya akan memvonis DAA + anti-rollback DA 2023 di unit V660, **bukan** membuka SLA. Nilai informasinya nyata tapi terbatas.
- **Tidak direkomendasikan:** semua kandidat cocok-keyring non-Transsion (#4–#12) — vonis DAA-nya sudah bisa diprediksi dari bukti yang ada; mengirimnya ke HP user tidak menambah bukti yang sepadan dengan risikonya.

## Sumber DA yang BELUM ada di mesin (dari catatan proyek; TIDAK diunduh sesi ini)

- **Paket firmware per model — TIDAK layak dicari lagi untuk tujuan DA:** perburuan firmware 29 Nov membuktikan dari listing langsung bahwa paket Tecno Pova 5 Pro LH8n GL V2760 (zip 5,7 GB) dan paket factory Itel P661N V680 (7z 4,4 GB) **tidak memuat DA/auth sama sekali** (DA hidup di sisi tool, bukan firmware). Sisa paket sejenis yang belum terjangkau fetch (P661N V124/V437/V612/V660 di romprovider/filefirmware/firmwarebd; LH8n V1721/V2130 Drive = 404; mobifirmware = premium) diharapkan berlayout sama — nilai informasinya rendah.
- **Paket gabungan "Tecno Infinix Sec 2024 DA"** (thread DA Tecno Hovatek thread-23243) — tautan Mega-nya mati (API −9) waktu disapu; itu satu-satunya paket DA Transsion publik yang belum pernah teruji isinya. Bila user suatu hari memperolehnya dari sumbernya sendiri, metode uji sesi ini tinggal dijalankan atas isinya.
- **Bundel tool resmi Transsion (SWD)** dan **paket DA tool dongle berbayar (UMT/Infinity)** — biner tertutup / di luar cakupan sumber publik proyek; dicatat sebagai eksis, bukan antrean unduhan.
- **Infinix Hot 20 5G X666B V1348 "Pure"** — firmware di dalam RAR bersandi penjual; tidak bisa dibuka dan (per temuan struktural) hampir pasti tanpa DA juga.

## Ringkasan satu baris

42 isi unik diperiksa ulang dengan metode proyek: **tidak ada DA Transsion alternatif yang modulus SLA-nya cocok dengan 47 modulus keyring publik** — yang cocok semuanya DA OEM lain/generik yang tidak akan lolos DAA unit user; kandidat peringkat #1 untuk uji masa depan adalah MT6833_1 (Transsion 2023) dengan catatan ia tidak mengubah peta SLA.
