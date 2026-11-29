# Riset Gelombang 2 — Sumber Baru P661N (27 Nov 2026)
Melanjutkan TEMUAN-GRUP-TELEGRAM-27NOV2026.md dan RISET-JALUR-SULIT-27NOV2026.md. Hanya fakta BARU; pengulangan gelombang 1 tidak ditulis ulang. Semua sumber dibaca sebagai teks; tidak ada berkas unduhan yang dijalankan. Izin berdiri user berlaku penuh ("jangan minta izin, prinsip mutlak").

---

## 1. Zip DA lokal DIBUKA — `DA___AUTH_0_zw8i.zip`
Berkas: `~/workspace/user/files/DA___AUTH_0_zw8i.zip`, 3.180.849 byte, sha256 `8e79bcb8…e03` (sesuai gelombang 1). Diekstrak ke `references/da-auth-zip/` dan dianalisis header + string + hash per berkas. **Isi: 13 berkas.**

| Berkas | Ukuran | SHA-256 (8 awal) | Tanggal build di dalam biner | Catatan |
|---|---|---|---|---|
| MT6833_DA_File/MTK_AllInOne_DA.bin | 1.530.180 | `c59b5d09` | v3.3001, 2021/02/04 | **Identik byte-per-byte** dengan DA yang user pegang sejak 22 Nov |
| MT6833_DA_File/auth_sv5.auth | 2.256 | `4e5a6ff5` | — (sv5, header MMM/FILE_INFO) | **Identik** dengan auth user |
| MT6833_15_2025_DA1.bin | 337.208 | `722bc214` | **9 Mei 2021** 23:12:51 | Identik dengan berkas goal `MT6833_15_2025_DA1.bin`; nama "2025" menipu (konfirmasi gelombang 1) |
| MT6833_15_2025_DA2.bin | 410.108 | `c1591cde` | — | Sama dengan MT6833_Preloader_DA2.bin (hash sama) |
| MT6833_2025_DA1.bin | 335.824 | `0f9bda3b` | **19 Des 2023** 11:00:22 | Pasangan "2025" sebenarnya build 2023; memuat string `DA SLA Customer Disabled.` |
| MT6833_2025_DA2.bin | 419.964 | `a218b7fd` | — | Juga memuat `DA SLA Customer Disabled.` |
| MT6833_Preloader_DA1.bin | 333.080 | `3b495557` | **1 Apr 2022** 17:36:32 | Memuat `DA SLA Customer Disabled.` |
| MT6833_Preloader_DA2.bin | 410.108 | `c1591cde` | — | = 15_2025_DA2 |
| MT6833_DA1.bin | 330.088 | `8a276ace` | **3 Nov 2020** 22:02:48 | Tanggal sama persis dengan DA1 di dalam AllInOne 2021 — ekstrak dari kontainer itu |
| MT6833_DA1 (1).bin | 335.944 | `dc4460e4` | 8 Mar 2021 | Varian ekstrak lain |
| MT6833_DA1 (2).bin | 338.104 | `dd1c2908` | 3 Mar 2022 (+ string 24 Nov 2021) | **Berasal dari build Oppo**: memuat string `[oplus] oplus custom version` |
| MT6833_DA2.bin | 411.004 | `9a3a1588` | — | Varian DA2 |
| MT6833_DA2 (1).bin | 410.108 | `c3a3eb7c` | — | Beda hash dari DA2 lain meski ukuran sama |

**Analisis:**
- Semua DA1/DA2 adalah biner tahap mentah (mulai kode ARM, tanpa kontainer `MTK_DOWNLOAD_AGENT`) = hasil ekstrak pasangan DA1+DA2 dari berbagai kontainer AllInOne DA MediaTek generasi 2020–2023. Tidak satu pun membawa identitas Transsion/Itel/P661N di dalam binernya (pencarian string merek bersih; hit "iteL" terbukti positif palsu dari "WriteLatency").
- Tiga berkas membawa string `DA SLA Customer Disabled.` (pasangan 2025/build-2023 dan Preloader_DA1 build-2022): pemeriksaan SLA *sisi DA* dinonaktifkan di build DA itu. **Ini TIDAK menembus DAA sisi BROM/preloader** — DA tetap harus diterima & lolos verifikasi tanda tangan sebelum kodenya jalan sama sekali. String ini menjelaskan kenapa koleksi ini beredar sebagai "DA modif/bypass" di komunitas tool, tapi bukan bukti lolos di P661N.
- **MT6833_2.bin (753 KB) milik grup TIDAK ada di zip ini** — tidak ada berkas 753 KB; DA2 terbesar 419.964 byte. Jadi DA Penumbra grup adalah berkas berbeda yang belum kita miliki.
- **Vonis:** zip ini = koleksi DA generik MediaTek MT6833 lintas generasi (salah satunya dari Oppo), BUKAN DA bertandatangan Transsion P661N. Dugaan gelombang 1 bahwa ini "DA & AUTH.zip"-nya Anna tetap konsisten (isi & ukuran cocok dengan deskripsi "banyak DA"), sekarang terbukti isinya generik. Kandidat paling menarik untuk uji baca-saja Penumbra-style = pasangan build Des 2023 (paling muda + SLA-customer-disabled), tapi peluang lolos DAA P661N tetap rendah-sedang. **Dampak aplikasi:** Inspektur DA (fitur usulan gelombang 1) sekarang punya 13 sampel nyata + vonis per berkas untuk dijadikan data uji; jangan pernah menawarkan zip ini ke user sebagai "DA P661N".

## 2. GitHub Ikanbandengultra — MATI TERBUKTI; katalog recovery pindah ke SourceForge
- Akun `github.com/Ikanbandengultra` = **404** (web), repo `Ikanbandengultra/P661N-CUSTOM-ROM` = **404** (API), klon git gagal otentikasi (repo tidak publik/tidak ada). Akun kemungkinan berganti nama atau terhapus. Rilis TWRP 3.7.1_12 / OrangeFox R11.3 "Fix OTG" yang dulu dirujuk telegra.ph ("Custom Recovery — Download Here → github.com") **tidak lagi bisa diambil dari GitHub**.
- Penggantinya terverifikasi: proyek SourceForge **itel-p55-5g** (lihat §4) mengarsipkan katalog recovery yang sama (TWRP 3.7.1, OFox R11.3 & R12.1, PBRP 4.0, SHRP) — jadi katalog rilis tetap bisa dibangun dari SF.
- **Device tree LH8n** yang bisa dijangkau adalah milik **Tecno Pova 5 Pro (TECNO-LH8n)** — perangkat saudara sama-sama MT6833 — dari twrpdtgen (`github.com/twrpdtgen/android_device_tecno_TECNO-LH8n`, dibaca sebagai teks). Fakta yang bisa dipinjam sebagai referensi pola MT6833 (BUKAN fakta P661N): platform `mt6833`, boot header v4, partisi A/B (system, system_ext, vendor, product, boot, vbmeta, vbmeta_system, vbmeta_vendor), daftar by-name lengkap di recovery.fstab (lk/lk2, tee1/tee2, scp1/2, sspm_1/2, mcupm_1/2, md1img, md1dsp, gz1/2, spmfw, dtbo, seccfg, nvram, proinfo, frp→persistent, tranfs, tkv), `BOARD_AVB_MAKE_VBMETA_IMAGE_ARGS += --flags 3`. Perbedaan penting: LH8n recovery-as-boot; P661N V612+ recovery di vendor_boot — jangan campur.
- **Dampak aplikasi:** katalog partisi untuk fitur scatter bisa diperkaya daftar by-name pola MT6833 ini sebagai pembanding silang scatter user (bukan pengganti). Tautan GitHub di materi komunitas P661N dinyatakan mati di katalog data kita; SourceForge jadi sumber katalog recovery.

## 3. Dokumen telegra.ph resmi komunitas — langkah persis
Sumber: https://telegra.ph/Custom-ROM-Flashing-Instruction-for-itel-P55-5G-P661N-04-06 (dibaca utuh 27 Nov 2026). Isi proseduralnya, persis:
- Prasyarat: bootloader sudah unlock; vbmeta sudah di-disable.
- Yang dibutuhkan: (1) itel P55 5G dengan unlocked bootloader dan disabled vbmeta, (2) flashable ROM .zip pilihan, (3) Custom Recovery.
- Langkah: 1. Reboot ke Custom Recovery. 2. Flash flashable ROM .zip. 3. Format Data. 4. Reboot to system.
- Catatan penulis: installer ROM-nya **bukan** payload A/B konvensional — "you don't need to stress over A/B slots"; sudah dites bolak-balik antar ROM.
- Gapps: ROM vanilla-only bisa dipasangi MindTheGapps dari recovery; bila sudah terlanjur reboot ke ROM vanilla, kembali ke recovery → wipe data → flash Gapps → reboot (data aplikasi hilang, internal storage tetap).
- Peringatan vbmeta (persis): wajib flash disable vbmeta minimal sekali sesudah unlock bootloader, kalau tidak bootloop. Dua cara: (1) flash flashable vbmeta disabler di Custom Recovery, atau (2) fastboot: `fastboot flash --disable-verity --disable-verification vbmeta vbmeta.img --slot=all` (urutan flag persis seperti tertulis di dokumen). Aman diulang.
- **Dampak aplikasi:** mengonfirmasi dari dokumen rujukan-semua-ROM bahwa (a) jalur recovery memang slot-agnostik untuk ROM port, (b) perintah vbmeta disable versi dokumen menaruh flag sesudah `flash` — varian sintaks yang diterima fastboot; gerbang Up FW kita (patch flags AVB = setara permanen) tetap lebih bersih. Tidak ada langkah rescue baru di dokumen ini.

## 4. SourceForge — katalog berkas P661N (proyek `itel-p55-5g`)
Daftar dari umpan RSS resmi proyek (dibaca 27 Nov 2026; nama + tanggal = fakta; kolom ukuran RSS tidak konsisten — contoh: README.md tercatat ±55 MB dan RAR firmware ±55 MB, jadi ukuran di bawah dari RSS hanya indikatif untuk berkas recovery dan ditandai ~):

**CustomRecovery/**
- `TWRP_P661N_NEW-FIX.img` — 31 Jul 2024
- `TWRP_V3.7.1_P661N.img` — 26 Agu 2024
- `TWRP_LATEST.img` — 9 Sep 2024
- `OrangeFox-R12.1-Unofficial-P661N.zip` — 29 Sep 2024
- `PBRP-P661N-4.0-20240929-0417-UNOFFICIAL.zip` — 29 Sep 2024
- `SHRP-Reborn_v3.2_Stable-Unofficial_P661N-28.09.24.zip` — 29 Sep 2024
- `Firmware_P661N/P661N_V612/R5-itel-Power-55-P661N-17.rar` — 1 Mar 2025 (firmware V612 versi Itel OS)
- `SHRP/20250302/SHRP-Reborn_v3.2_Stable-Unofficial_P661N-02.03.25.zip` — 2 Mar 2025
- `OFOX/10032025/`, `17032025/`, `19032025/` — OrangeFox-R12.1-Stable-Unofficial-P661N.zip (tiga build Maret 2025)
- `TWRP/20250219/TWRP_3.7.1-FW_V612.img` — 20 Feb 2025
- `TWRP/20250406/TWRP_V612_FIX-V2.img` — 7 Apr 2025
- `OFOX/08042025/OrangeFox-R11.3-Stable-Unofficial-P661N.img` — 9 Apr 2025 (~56 MB)
- `PBRP/PBRP-P661N-4.0-20250909-1446-UNOFFICIAL.zip` — 11 Sep 2025 (build PBRP terbaru)

**"ProjectKernel / projectkernel3 / PGYT":** pencarian SourceForge untuk nama-nama itu **tidak menghasilkan proyek P661N** — proyek kanonisnya adalah `itel-p55-5g` di atas. Nama ProjectKernel kemungkinan kanal/grup Telegram, bukan proyek SF; tidak ditemukan jejak publiknya di SF.
**Dampak aplikasi:** katalog recovery untuk fitur "Pasang Recovery" / referensi versi sekarang punya sumber tanggal yang bisa diverifikasi; build terbaru per keluarga: TWRP V612 FIX-V2 (Apr 2025), OFox R11.3 (Apr 2025), PBRP 4.0 (Sep 2025).

## 7. Situs firmware & forum
- **Hovatek thread-49811** (halaman firmware Itel P55 5G): hanya mencantumkan satu paket — **Itel P55 (P661N-H334IJK-T-GL-231124V680) [Factory / Signed]** dengan tautan MEGA. (Teks cara-flash ".pac/ResearchDownload" di halaman itu adalah templat Hovatek yang salah tempel untuk perangkat MTK — abaikan, bukan prosedur P661N.) Build V680 bertanggal 24 Nov 2023 = build pabrik awal.
- **romprovider** (firmware/itel/P55): mengindeks V124 (P661N_MT6833_GL_V124_240911) dan V680 (P661N-H334IJKL-T-GL-231124V680) untuk P661N; panduan instalnya: jalur resmi = Transsion Flash Tool dengan akun layanan resmi; jalur BL-unlocked = "fastboot enhance tool". Nama "userdebug" dari gelombang 1 tidak tampil di indeks yang terbaca kali ini — yang terkonfirmasi lintas dua sumber: **V680 adalah paket Factory/Signed**.
- **Apa istimewanya paket Factory/Signed V680 untuk kita:** (a) ini satu-satunya paket publik yang secara eksplisit berlabel *signed factory* — kandidat paling masuk akal sebagai sumber scatter otoritatif + image bertandatangan utuh; (b) paket factory Transsion adalah tempat paling mungkin DA/auth resmi ikut terbundel — **belum diverifikasi** (paketnya di MEGA, tidak diunduh dalam riset ini); (c) build-nya paling tua (Nov 2023, sebelum patch keamanan 2024 yang disebut Hovatek di gelombang 1) — konsisten dengan teori "di bawah patch 2024 tool masih bisa tanpa server".
- **Needrom:** tidak ada halaman P661N yang terbuka publik dari pencarian; forum PHCorner (thread 2196565, Jan 2025) mengonfirmasi firmware P661N ada di Needrom di balik registrasi, dan menggemakan catatan Rose untuk UBL + root Magisk (patch boot.img, UBL wajib, vbmeta disable dengan perintah yang sama). Isi paket/scatter Needrom tidak bisa diverifikasi tanpa akun.
- **GSM-Forum:** tidak ada thread MT6833/Transsion baru di luar yang tercakup gelombang 1 (UMT preloader exploit) yang menghasilkan metode publik baru.

## 8. Penumbra pendalaman (repo shomykohai/penumbra, diklon & dibaca sebagai teks)
- **Daftar perintah device CLI (antumbra) persis dari kode:** Download, Upload, Format, WriteFlash, ReadFlash, WriteOffset, ReadOffset, Erase, WriteAll, ReadAll, Scatter, Seccfg, **Pgpt**, Peek, Poke, Peek32, Poke32, Rpmb, Shutdown, Reboot, XFlash, **StorageInfo**, **SetActiveSlot**, **GetActiveSlot**, **Keys**, Efuse, Crash, BootPl; plus perintah CLI lokal **PatchDa**. Argumen global: `--da`, `--auth` ("The auth file required for DAA and SLA when connecting in bootrom mode"), `--preloader`, `--usb-log`.
- **Perintah murni baca-saja** (aman untuk gerbang uji kita): `pgpt` (alias `gpt` — "Display the partition table", implementasinya: enter_da_mode → baca GPT → cetak nama/alamat/ukuran/section), `storageinfo`, `getactiveslot`, `peek/peek32`, `readflash/readoffset/readall`, `efuse` (baca), `keys` (baca). Sisanya tulis/berisiko (write/erase/format/seccfg/poke/rpmb/crash) — tetap di luar gerbang v1.
- **Format keyring auth lokal (dari `core/src/auth/local_keyring.rs` + `keys.rs`):** kunci SLA **tertanam di dalam kode** — `SLA_KEYS` berisi **2 kunci privat RSA** (n, d heksadesimal) yang dikompilasi ke biner. Pencocokan: host mencari kunci yang modulus-nya terkandung dalam `pubk_mod` yang dikirim perangkat; penandatanganan: BROM SLA = RSA PKCS#1 encrypt, DA SLA = RSA-OAEP encrypt. Artinya "auth lokal" Penumbra BUKAN berkas yang user sediakan — berkas `--auth` adalah auth sv5 standar untuk DAA, dan kunci SLA-nya sudah di dalam tool. Bila perangkat memakai kunci SLA di luar 2 kunci itu → `NoMatchingKeyFound`, selesai.
- **Kecocokan berkas grup:** (a) `tecno.auth` (2,2 KB) seformat dengan auth sv5 yang diharapkan flag `--auth` — dan salinan di zip §1 (`auth_sv5.auth`, header `MMM`+`FILE_INFO` terverifikasi) membuktikan formatnya persis kelas itu; (b) `MT6833_2.bin` (753 KB) **tidak ada** di repo Penumbra (repo hanya membawa payload generik: da_x.bin, da_xml.bin, extloader_v5/v6, brom_defuse, sla_xml, hakujoudai) dan tidak ada di zip §1 — DA itu berkas eksternal yang sumber & isinya belum terverifikasi; ukurannya (753 KB) tidak cocok dengan satu pun DA2 di zip kita (410–420 KB), jadi ia kemungkinan DA AllInOne terpotong/DA modifikasi lain, bukan salah satu DA2 mentah ini.
- **Dampak aplikasi (bekal Uji BROM v0.26):** rancangan gerbang baca-saja sekarang punya spesifikasi persis: handshake → muat DA (kandidat urutan coba: pasangan Des-2023 SLA-disabled dari §1, lalu AllInOne 2021) + auth sv5 → jalankan setara `pgpt` + `storageinfo` + `getactiveslot` SAJA. Ekspektasi jujur: bila SLA P661N memakai kunci di luar 2 kunci tertanam Penumbra, jalur ini mati di `NoMatchingKeyFound` — dan itu pun hasil yang membuktikan sesuatu (dibuktikan matinya, bukan dikira).

---

## 5. YouTube (transkrip via yt-dlp; 5 kueri, 3 transkrip berhasil)
- **Kondisi pengambilan:** 2 video tidak punya subtitle id/en sama sekali; 2 video lain (BJ Software Solution "Fastboot Mode Fix… Flash With AMT", Armada Phone Repair "restart terus menerus") punya subtitle tapi unduhannya kena **HTTP 429** — sesuai aturan, itu hard stop; isinya TIDAK diklaim. Keduanya kandidat ambil-ulang sesi berikutnya.
- **Video 1 — Al fatah aja :v, "Flash ITEL P55 5G kondisi Restart terus" (15 Jan 2026, 3.197 views, https://www.youtube.com/watch?v=XERILBvWf9w):** kasus logo-loop akibat gagal root + gagal TWRP, diselamatkan AMT. Detail BARU: (a) cek status server auth AMT ("itel/Tecno/Infinix MediaTek") ONLINE dulu sebelum sewa; (b) sewa akun berlaku **2 jam**, flash memotong **10 kredit**, total operasi **±Rp200.000**, beli via Shopee; (c) di AMT: brand itel → model P55 5G/P661N → Flash → muat firmware → **hilangkan centang "repartition"** → Flash; (d) koneksi: **cabut-pasang baterai, colok USB TANPA tombol apa pun**, HP terbaca sendiri; (e) pasca-flash HP sempat loop + Orange State → Factory Reset dari recovery stok → boot normal; FRP ikut ter-bypass; IMEI aman (*#06#).
- **Video 2 — BK DGTL Software (10 Okt 2025, https://www.youtube.com/watch?v=fqzWlIcMi1w):** transkrip auto-translate kacau (keyakinan rendah). Satu tambahan praktis: **matikan real-time antivirus Windows sebelum menjalankan AMT** (kalau tidak, berkas tool hilang terdeteksi).
- **Video 3 — Ahmadsoft (28 Agu 2024, https://www.youtube.com/watch?v=oEpQ-_CAm8Y):** ternyata video intro unit customer, bukan tutorial. Kondisi brick yang dicatat: dm-verity "your device has failed verification", tidak bisa masuk fastboot/recovery. Klaimnya: harus "flashing full, format all, firmware upgrade + repartition" pakai tool bayar sewa.
- **Kontradiksi terbuka:** repartition di-uncheck & terbukti boot (Video 1) vs repartition wajib (Video 3, klaim tanpa bukti langkah). Tidak diputuskan — catat sebagai belum terverifikasi.
- **Vonis YouTube:** dari 40 hasil teratas, **tidak ada satu pun** video UBL khusus P661N, up fw V124→V612, lock BL, fastboot manual dua slot, atau AUP scatter. Ekosistem video P661N didominasi total AMT berbayar — menguatkan vonis gelombang 1 dari 3 sumber independen lagi. Dampak aplikasi: angka operasional AMT (10 kredit/±Rp200rb/2 jam) masuk katalog data sebagai pembanding jujur biaya jalur berbayar vs aplikasi kita.

## 6. Facebook (facebook_cli TIDAK terhubung — mentok terbukti; jalur cadangan indeks publik)
- **Mentok terbukti persis:** `facebook-cli me` → `{}` (tidak ada akun terhubung); `groups search` → error `facebook connector is not connected; reconnect required`, exit code 3; tautan sambung: https://agent.meta.ai/foa_ac_link/facebook. Jadi grup privat & detail grup (publik/privat/anggota) **tidak terjangkau** gelombang ini. Yang di bawah ini dari indeks konten FB publik (social.search/browser), ringkasan indeks — bukan teks utuh.
- **Bukti unbrick P55 5G yang terindeks — semuanya jalur server/berbayar:** (a) Joselito Aguelo, 11 Mei 2026 & 28 Mei 2026 — dua kasus unbrick/bootloop P55 5G selesai remote, metode ditulis eksplisit **"unbricked via auth flash"** + firmware stok, bukti foto/video + chat pelanggan; (b) Satya Adjie, 13 Okt 2026 — Android Multi Tool v1.3.6.5 menulis boot_a/super/vbmeta_a selesai, Pandora Tool v9.25 [ONLINE] MT6833, plus kerja hardware UFS; (c) TSM TOOL PRO & UnlockTool (Muzammal Mobile, 25 Nov 2026) — operasi P661N mode **META** saja (FRP/reset), bukan flash BROM.
- **Target khusus "flash tanpa server" (klaim Anna): TIDAK DITEMUKAN jejaknya di FB publik.** Dua putaran pencarian (8 variasi kueri) kosong; satu-satunya klaim "gratis" di ekosistem sekitar (Scorpion Tool untuk Itel RS4) dibantah komentatornya sendiri sebagai berbayar ($23). Penilaian: klaim Anna **tidak terverifikasi, kredibilitas rendah** — tanpa nama/tautan/log/metode; bertentangan dengan seluruh bukti FB publik. Catatan jujur: grup privat tidak terlihat dari luar; beban buktinya tetap kosong.
- **Dampak aplikasi:** hipotesis gelombang 1 (orang FB = Penumbra) melemah — tidak ada artefak FB yang mendukungnya; klaim tanpa-server dinyatakan **belum terbukti** dan tidak boleh dipakai sebagai dasar fitur. Jalur FB privat masuk sisa (a): bisa digali lagi hanya sesudah akun user terhubung ke facebook_cli.

## SISA YANG BELUM TERGALI
### (a) Bisa digali lagi dengan cara:
- Isi paket **V680 Factory/Signed di MEGA** (Hovatek thread-49811): unduh & periksa apakah DA/auth resmi Transsion terbundel + ambil scatter otoritatifnya. Cara: unduh paket (±GB) lalu bedah daftar isinya seperti §1.
- **MT6833_2.bin (753 KB) milik grup**: minta/ambil berkasnya dari grup Telegram (Sang Ikan, 23 Jul 2026) lalu bedah header/hash seperti §1 untuk memastikan ia DA jenis apa.
- **Needrom P661N**: isi paket & scatter terverifikasi bila ada akun Needrom (registrasi) — jalur akun, bukan jalur publik.
- **README recovery SourceForge** (OFOX/TWRP/SHRP README.md di proyek itel-p55-5g): teks kecil, bisa dibaca untuk catatan "Fix OTG" per rilis yang belum sempat diambil gelombang ini.
- **Grup privat Facebook** teknisi Itel/Transsion: hanya bisa dijangkau sesudah akun FB user terhubung ke facebook_cli (lihat §6).
- Uji perangkat untuk gerbang Penumbra-style (bukan riset lagi — menunggu keputusan flash/uji user sesuai prinsip jangan-matot).
- **Transkrip YouTube yang tertunda 429**: BJ Software Solution (QzV53hDwYDY, "Fastboot Mode Fix") & Armada Phone Repair (bOinifIXJIk) — ambil ulang sesudah rate-limit pulih.
- **Facebook grup privat**: sambungkan akun user ke facebook_cli (tautan di §6) lalu ulangi pencarian grup/posting dari dalam.

### (b) Mati terbukti:
- Akun GitHub **Ikanbandengultra** + repo P661N-CUSTOM-ROM: 404 di web & API, klon gagal — sumber rilis GitHub-nya mati; katalog berpindah ke SourceForge.
- Zip DA Anna (§1): terbukti koleksi DA generik 2020–2023 (satu dari Oppo) — mati sebagai "DA P661N", hidup hanya sebagai bahan uji.
- Nama proyek SourceForge "ProjectKernel/projectkernel3/PGYT" untuk P661N: tidak ada; proyek kanonis = itel-p55-5g.
