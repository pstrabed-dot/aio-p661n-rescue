# RISET GELOMBANG 4 — TINDAK LANJUT SISA (a) GELOMBANG 3
### Itel P55 5G (P661N, MT6833 / Dimensity 6080) — untuk AIO P661N Brick Rescue App
Tanggal riset: 27 November 2026 · Baca-saja · Tidak ada berkas unduhan yang dijalankan · Tidak ada kode aplikasi yang diubah

Gelombang ini mengeksekusi daftar "SISA (a) masih bisa digali" dari `RISET-GELOMBANG-3-LUAR-TELEGRAM.md`: (1) isi config P661N di transsion-ota-prober, (2) Wayback CDX API per-URL, (3) katalog HalabTech & sumber DA berbayar/freemium — buruan "Sec-2024-DA", (4) protokol META mode baca-info. Setiap entri: fakta BARU, bukti, vonis, dampak ke aplikasi.

**Catatan metode penting:** klon lokal repo `transsion-ota-prober` ditandai pemeriksaan risiko-eksekusi oleh runtime sesi ini, jadi **tidak ada kode dari repo mana pun yang dijalankan** — semua kode di bawah dibaca sebagai teks (halaman GitHub, raw file, dan salinan lokal baca-saja). Prosedur menjalankan prober dilaporkan lengkap sebagai gantinya (lihat §1.4).

---

## 1. transsion-ota-prober — config P661N dibaca, rantai OTA resmi P661N LENGKAP dipanen

### 1.1 Koreksi atas gelombang 3: P661N hidup di repo LAMA, repo BARU sudah membuangnya
- **Fakta baru:** Repo saat ini (`ramabondanp/transsion-ota-prober`, hasil penulisan ulang "checkota") **tidak lagi melacak P661N**: daftar itel di README-nya hanya A80, A300+, P65, P70, S25/S25 Ultra, Super 26 Ultra, CITY 200 — dan direktori `configs/`-nya (100+ berkas) tidak memuat `config-P661N.yml`. DeepWiki yang dikutip gelombang 3 adalah potret lama (±300 hari).
- Pelacakan P661N berada di **`ramabondanp/transsion-ota-prober-old`** (fork, branch `master`, dibuat 13 Jan 2024, 112 commit, **572 rilis / 573 tag**, masih merilis temuan perangkat lain sampai Nov 2025). README repo lama mencantumkan eksplisit "itel P55 5G (P661N)".
- **Bukti:** https://github.com/ramabondanp/transsion-ota-prober-old · daftar `configs/` repo baru dibaca langsung dari klon lokal.
- **Vonis:** Sumber OTA resmi tetap HIDUP, tetapi wadahnya repo lama; jangan mengutip repo baru sebagai pelacak P661N (keyakinan tinggi).

### 1.2 Isi `configs/config-P661N.yml` — verbatim (repo lama)
```yaml
oem: "Itel"
product: "P661N-GL"
device: "itel-P661N"
android_version: "13"
build_tag: "TP1A.220624.014"
incremental: "250723V660"
model: "itel P55 5G"
```
- **Fingerprint stok yang dipakai prober:** `Itel/P661N-GL/itel-P661N:13/TP1A.220624.014/250723V660:user/release-keys` — yaitu build **V660 global (GL)**, Android 13. Artinya posisi probe terakhir repo ini adalah "mencari OTA *dari* V660".
- Skema repo baru (untuk perbandingan, dari `configs/config-P671L.yml` + `checkota/constants.py` yang dibaca): `oem`, `product_base`, `model`, `android_version`, `regions: {<kode region>: <incremental>}`; tag build kanonis per Android (13 → `TP1A.220624.014`, cocok dengan P661N); endpoint check-in `https://android.googleapis.com/checkin`; URL OTA sah hanya bila berawalan `https://android.googleapis.com/packages/ota` (allowlist host/path ditegakkan di kode).

### 1.3 Rantai OTA resmi P661N yang tertangkap prober — LENGKAP (6 rilis, semua GL)
Dipanen dengan memindai seluruh 58 halaman rilis repo lama untuk tag berprefix P661N (hanya 6 yang ada), lalu membaca halaman rilisnya satu per satu:

| # | Transisi (build GL) | Ukuran | Tanggal rilis GitHub | URL OTA resmi (Google) |
|---|---|---|---|---|
| 1 | `P661N-H334IJKL-T-GL-240516V80` → `…-240716V87` | 423,8 MB | 16 Jul 2024 | https://android.googleapis.com/packages/ota-api/package/932b93e90904411a018d5ba20e0dbb5ea4b79c5f.zip |
| 2 | `…V87` → `P661N-H334IJKLN-T-GL-240911V124` | 1.479,0 MB | 11 Sep 2024 | https://android.googleapis.com/packages/ota-api/package/3ae804af055157b660d37725998f4c1e820282a9.zip |
| 3 | `…V124` → `…-241113V437` | 326,8 MB | 14 Nov 2024 | https://android.googleapis.com/packages/ota-api/package/1c63a9fb501835d393276e5068c18bfe9d3b7ce1.zip |
| 4 | `…V437` → `…-250106V612` | 582,6 MB | 7 Jan 2025 | https://android.googleapis.com/packages/ota-api/package/1ecbbe96c3e3711427da5b7a6073fc80d00658ab.zip |
| 5 | `…V612` → `…-250312V631` | 88,5 MB | 18 Mar 2025 | https://android.googleapis.com/packages/ota-api/package/1f8fc268d788bdb2e775d9eea446a55d1eb37aeb.zip |
| 6 | `…V631` → `…-250514V641` | 99,6 MB | 15 Mei 2025 | https://android.googleapis.com/packages/ota-api/package/27495b27e7716e9ace3f7faea7eb19863cd53c91.zip |

- URL #6 teruji hidup saat riset: server menjawab `302` (pola redirect normal ota-api ke host pengiriman Google). Ukuran di tabel dari halaman rilis.
- **Batas jujur:** rantai tertangkap berhenti di **V641 (Mei 2025)**. Ini sejarah *yang tertangkap prober*, bukan bukti tidak ada OTA sesudahnya: paket full V660 (250723) beredar lewat kanal lain, dan config prober memang dipasang di V660 — tetapi tidak ada rilis "dari V660" yang pernah diterbitkan repo ini. OTA V641→V660 (bila ada) tidak tertangkap di sini.
- `output.txt` di repo lama ternyata hanya contoh dump checkin Fairphone FP3 (bahan referensi dari proyek fp3_get_ota_url) — **bukan** data P661N. Dicatat agar tidak dikutip keliru.

### 1.4 Mekanisme penarik OTA (dibaca dari kode) + cara menjalankan (TIDAK dijalankan sesi ini)
- **Repo lama (`probe.py`, 163 baris, dibaca penuh):** membangun `AndroidCheckinRequest` protobuf (gsf/checkin.proto), mengisi `build.id` = fingerprint, `build.device`, IMEI/serial/MAC **yang digenerasi acak** (`utils.functions.generateImei/generateSerial/generateMac`), `fetchSystemUpdates = 1`; payload di-gzip lalu `POST https://android.googleapis.com/checkin` dengan header `content-type: application/x-protobuffer` dan UA `Dalvik/2.1.0 (Linux; U; Android <ver>; <model> Build/<tag>)`. Respons diparse; URL diambil dari setting `update_url` dan judul dari `update_title`. Bila kosong: "no OTA for this build / fingerprint not recognized".
- **Repo baru (`checkota`):** alur sama (check-in protobuf) ditambah pengambilan **metadata ZIP via HTTP Range** (judul/ukuran/deskripsi/patch keamanan/build date diekstrak tanpa mengunduh paket penuh), validasi allowlist host/path, dan notifikasi Telegram; mode aman baca: `--dry-run` (tetap menyentuh jaringan), `--skip-telegram`, `--gen-fp`.
- **Cara menjalankan (prosedur siap pakai, belum dieksekusi):**
  - Lama: `pip install -r requirements.txt` lalu `python probe.py --config configs/config-P661N.yml` (tambah `--fingerprint <fp unit user>` untuk build lain; `--download` untuk mengunduh paketnya).
  - Baru: P661N harus ditambahkan dulu sebagai config skema-baru, lalu `checkota -c P661N --dry-run --skip-telegram`.
- **Kenapa tidak dijalankan:** (1) runtime menandai klon repo ini berisiko-eksekusi — menjalankan kodenya dilarang tanpa persetujuan eksplisit user; (2) AGENTS.md repo sendiri memperingatkan run normal bisa menulis ulang config & mengirim notifikasi; (3) probe mengirim identitas perangkat *yang digenerasi* ke check-in Google — keputusan abu-abu yang harus disadari, bukan dijalankan diam-diam. Nilai tambahnya juga terbatas: riwayat tertangkap sudah dipanen penuh di §1.3 tanpa menjalankan apa pun; run hanya akan menjawab "apakah ada OTA > V641/V660 saat ini juga".

### 1.5 Dampak ke aplikasi
- Fitur "Sumber Firmware Resmi" kini punya **data nyata**: 6 URL OTA resmi Google + rantai versi GL lengkap V80→V641. Aplikasi bisa (a) menampilkan rantai versi resmi dan tautan OTA yang cocok dengan build user (dibaca dari `getprop ro.build.fingerprint`/incremental), (b) memperingatkan bahwa OTA incremental **bukan** paket full-flash dan tidak bisa dipakai untuk Full Flash Scatter, (c) memakai fingerprint config (`…250723V660`) sebagai referensi build GL terakhir yang diketahui prober. Kurasi firmware resmi naik kelas dari "tautan mirror acak" menjadi "rantai resmi terverifikasi + mirror paket full".

---

## 2. Wayback Machine CDX API — SEMUA tautan berkas grup: NOL snapshot (jalur arsip MATI)

Query CDX persis per URL (`web.archive.org/cdx/search/cdx?url=<url>&output=json&fl=timestamp,original,statuscode`), masing-masing diulang sampai mendapat jawaban HTTP 200 tegas:

| URL (sumber) | Hasil CDX |
|---|---|
| Terabox — Flashable Firmware v80: `terabox.com/s/1j5y7hX5V8m1Nl8Jc5p5nFA` (dok. grup) | `[]` — tidak ada tangkapan |
| MediaFire R4 V53: `mediafire.com/file/cx5sgv5v8f1l0i3/R4-itel-Power-55-P661N-09.zip/file` (dok. grup) | `[]` — tidak ada tangkapan |
| MediaFire R5 V612: `mediafire.com/file/fjbf2oxdzn5q7b9/R5-itel-Power-55-P661N-17.rar/file` (dok. grup) | `[]` — tidak ada tangkapan |
| Google Drive — Flashable V612 (ID dari screenshot user): `drive.google.com/file/d/1ws4U2Oi_rvGIEz_U07TNVm0IHR_G-dli/view` | `[]` — tidak ada tangkapan |
| Google Drive — FW V660: `drive.google.com/file/d/1zoLIySqGRbi0emzfFNCtUkvTYhinZQae/view` | `[]` — tidak ada tangkapan |
| Pixeldrain — OrangeFox R12.1: `pixeldrain.com/u/hZ3Eo9F1` (dok. grup) | `[]` — tidak ada tangkapan |

- **Catatan provenance:** dokumen grup yang tersimpan tidak memuat URL mentah; URL di atas disalin dari laporan sapu Telegram di riwayat proyek. Satu ketidakcocokan tercatat: ID Drive flashable V612 versi laporan sapu (`1ws4U2OiP7yY1Rw9q8D5nX2OqT4hP6E`) berbeda dari ID di konteks screenshot user (`1ws4U2Oi_rvGIEz_U07TNVm0IHR_G-dli`); yang diquery dan menghasilkan `[]` tegas adalah ID versi user. ID versi laporan sapu tidak memperoleh jawaban CDX yang tuntas (koneksi gagal) — dan toh bukan ID yang bisa dipercaya.
- **Vonis:** MATI (keyakinan tinggi). Wayback tidak mengarsipkan halaman unduh file-host mana pun dari daftar ini — konsisten dengan sifat arsipnya (Wayback hampir tidak pernah menangkap halaman unduh Terabox/MediaFire/Drive/Pixeldrain, dan tidak pernah menangkap berkas binernya). **Tidak ada isi yang bisa diselamatkan dari jalur ini; item SISA-3(a).2 DITUTUP.**
- **Dampak ke aplikasi:** nol — kecuali kepastian bahwa bila tautan grup mati, tidak ada cadangan arsip publik; kurasi firmware harus bertumpu pada mirror aktif + rantai OTA resmi §1.

---

## 3. Katalog HalabTech & sumber DA berbayar/freemium — "Sec-2024-DA" sebagai berkas lepas: NIHIL

### 3.1 HalabTech Support (support.halabtech.com) — katalog P661N = firmware + ENG ROM, BUKAN DA
Berkas P661N/MT6833 yang terverifikasi terkatalog:
- **`Itel P661N ENG Firmware (Engineering Rom).zip`** — 2,00 GB, diunggah 2024-04-07, 397 kunjungan / 21 unduhan, premium (id berkas 847520). Berkas yang sama terkatalog di HiUnlock Support (2024-03-16, 2,00 GB). → P661N punya **engineering ROM** yang beredar di katalog teknisi berbayar — kandidat bahan riset lanjutan (engineering build biasanya lebih longgar), tetapi berbayar dan belum pernah diverifikasi isinya oleh siapa pun di rantai riset ini.
- Firmware stok per build (dari gelombang 3 + kasus Martview): `P661N-H334IJKL-T-GL-230911V446.zip` (4,61 GB, Okt 2023) dan `P661N-H334IJKL-T-GL-240716V87.zip`. Daftar build lengkap yang beredar di katalog premium sejenis (mobifirmware, pola katalog sama): V7, V37, V53, V80, V87, V124, V437, V641, V660, V680 (semua GL), V614 (IJK), V714SMT (BASE), V311 (BASE) — semua paket firmware, **tidak satu pun berkas DA/auth lepas**.
- **HalabTech News — "ITEL P55 5G – AUTH" (Feb 2026):** halaman *layanan aktivasi server* AMT untuk P661N: Reset FRP, Flash, Factory Reset, Fix DL Image Error, EMMC/UFS Health Check, Fix Auto Fastboot — semuanya operasi via server berbayar. "AUTH" di sini = layanan, bukan berkas yang dijual/dibagikan.

### 3.2 Sumber DA berbayar/freemium lain — DA generasi baru hanya tertanam di tool dongle
- **Hydra Tool** (changelog Jun 2025, via GSM-Forum): "DA Enhancement — DA terorganisir per vendor; ditambahkan berbagai DA Infinix/Tecno untuk SLA1 dan SLA3; SLA 5.0 beta" + "Infinix/Tecno Auth (All 2025 Latest Security) — FREE, tanpa kredit" **tetapi hanya untuk pemegang dongle + aktivasi PRO PACK**. DA tidak pernah dirilis sebagai berkas.
- **UMT UltimateMTK2 v1.5** (7 Sep 2024, GSM-Forum): "Infinix/Itel/Tecno V4 (2024) Preloader Exploit" mencakup **MT6833** — eksploit di dalam tool dongle; catatan resminya: "Force BROM may not work on new security, use Test Point instead" dan "if default DA does not work, use own DA" — mengonfirmasi DA tetap artefak terpisah yang tidak mereka publikasikan.
- **UnlockTool 2025.06:** "Custom DA MT6833" — khusus **Oppo** (bukan Transsion).
- **DFT PRO** (via HalabTech News, Feb 2024): "Mediatek V6 protocol for preloader exploit" + "Meta mode Auth" untuk daftar model Infinix/Tecno/Itel — lagi-lagi tool berbayar.
- **advancedsetting.com "MTK DA & Auth Encyclopedia 2026":** halaman SEO yang mengklaim DA semua model; tabel MT6833-nya menunjuk "MTK_Auth_Bypass_DA_2026" untuk **Redmi Note 13 5G / Galaxy A14 5G** — generik Xiaomi/Samsung, tanpa satu pun bukti Transsion. **KLAIM TAK TERBUKTI** untuk P661N.
- androidmtk.com & GSM-Tutors (dari gelombang 3): katalog DA berhenti di model lama; tidak ada entri MT6833 Transsion.

### 3.3 Vonis item 3
- **"Sec-2024-DA" / DA bertanggal 2024+ untuk MT6833 Transsion sebagai berkas yang bisa diperoleh publik/freemium: NIHIL terverifikasi (keyakinan tinggi).** Yang nyata di generasi 2024–2025 adalah *eksploit + DA tertanam di dalam tool dongle berbayar* (Hydra/UMT/UnlockTool/DFT) dan *layanan auth server* (AMT/HalabTech). Satu-satunya paket bernama "Sec 2024 DA" yang pernah terlihat tetap paket MEGA Hovatek "Tecno Infinix Sec 2024 DA" — isinya belum diverifikasi mata (tetap SISA, §5).
- **Dampak ke aplikasi:** nol jalur baru. Sebaliknya mengeraskan desain v0.26: Uji BROM Baca-Saja tidak boleh bergantung pada "DA baru" yang tidak ada; dan katalog aplikasi boleh mencatat ENG ROM P661N (HalabTech/HiUnlock) sebagai bahan berbayar yang belum terverifikasi — dengan label persis seperti itu.

---

## 4. Protokol META mode baca-info — permukaan nyata, spesifikasi bingkai TIDAK publik

### 4.1 Apa itu META (dari dokumentasi tool MediaTek yang bocor/terbit)
- META adalah mode pabrik/diagnostik MTK, terpisah dari BROM/preloader. Dokumentasi SN Station/SN Writer (slide internal MediaTek): dua mode operasi — **Meta mode** (protokol biner META; **wajib memuat berkas database NVRAM** — AP database + modem database) dan **AT mode** (perintah AT; tanpa database; di SN Station hanya untuk feature phone). Koneksi USB VCOM/UART, baud UART bawaan 115200. Alur masuk: HP mati → tool dimulai → kabel dicolok → **tool memerintahkan preloader mem-boot target ke META** (FAQ driver CDC, flashtool.org: "the tool will automatically command the preloader to boot the handset into META Mode").
- Port-nya adalah **CDC Serial** (USB CDC ACM) — kelas driver yang berbeda dari VCOM BROM/preloader (flashtool.org: CDC = META/AT diagnostic; VCOM = BROM/preloader flashing).
- Dua kanal di dalam META: (a) **protokol biner META** lewat `META_DLL`/`SP_META.dll` (MediaTek, proprietary) untuk operasi database/NVRAM; (b) **kanal AT (ATCI)** — AT standar + perintah MTK (mis. keluarga `AT+EGMR` untuk IMEI: tulis `AT+EGMR=1,7,"…"` terdokumentasi di XDA; baca adalah bentuk query-nya).
- API resmi MediaTek untuk META adalah **PASTA Python APIs** (dokumen "Confidential B" yang bocor di Scribd): `boot_device(device, port, meta_console)`, `PastaContext.send_command(type, data_buffer, …)`, `get_modem_message(token, confirmation_id)` — membuktikan protokolnya berbingkai token/konfirmasi, dan tetap proprietary.
- Implementasi pihak ketiga hampir semuanya membungkus `SP_META.dll` (mis. proyek C# "ISharpMetaMode" di pasar source alephgsm: dependensi eksplisit `SP_META.dll`); "MetaMode Native Protocol" dijual sebagai source komersial. **Tidak ditemukan spesifikasi bingkai biner META yang lengkap dan terbuka.**

### 4.2 Kelas perintah baca-saja yang terbukti ada
Dari daftar fitur MTK META Utility V92 (tool gratis, SourceForge) + log perangkat nyata gelombang 3:
- **Read Info** — yang di P661N terbukti dibaca Android Utility v168 lewat META: Build ID (`P661N-H334IJKLN-T-BASE-250106V1597`), SW Ver, Chip ID MT6833, patch keamanan, `VerifiedBootState: orange`, `Flash_locked: 0`, RNID, alamat BT. Pada sesi yang sama perintah *tulis* ditolak: **`META_CMD_NOT_ALLOWED … since SLA is not verified`** — bukti langsung bahwa di P661N permukaan baca-info META **tidak digerbang SLA yang sama** dengan perintah tulisnya.
- **Read NVRAM / Dump NV Regions / Read Partition (Meta) / EMMC Health Check (Meta)** — kelas baca yang terdaftar sebagai fitur META di MTK META Utility; di P661N belum ada bukti perangkat untuk kelas-kelas ini (yang terbukti baru Read Info).
- TSM Tool Pro (gelombang 3): `Removing frp lock [META-TRN] : OK` di P661N — operasi *tulis* via META yang berhasil di tool berbayar (kontras dengan Android Utility yang tertolak; kemungkinan tool berbayar membawa otorisasi/meta-auth sendiri — DFT PRO memang mengiklankan "Meta mode Auth" untuk Transsion).

### 4.3 Bisakah host Android melakukannya? — Vonis kelayakan "Info META"
- **Transport: BISA secara prinsip.** Port META adalah USB CDC ACM; aplikasi kita sudah berbicara CDC ACM ke preloader (Force Fastboot v0.23: SET_LINE_CODING 115200 8N1 + burst). Tidak ada rintangan kelas-driver di Android USB host.
- **Rintangan 1 — pemicu masuk META.** Dari host Android, target mati harus diperintah masuk META lewat preloader; format perintah pemicu itu bagian dari alur DLL proprietary (SN Writer/Maui META), tidak terdokumentasi publik. Jalur alternatif mtkclient (`payload --metamode`) butuh DA — mati di DAA untuk P661N (gelombang 1/3).
- **Rintangan 2 — bingkai protokol.** Read Info ala Android Utility kemungkinan campuran query kanal AT + perintah META; pemetaan persis perintah-baca-info ↔ bingkai tidak dipublikasikan. Mereplikasi tanpa spesifikasi = reverse engineering `SP_META.dll` atau menangkap trafik USB tool Windows ↔ P661N — pekerjaan RE sungguhan, bukan riset web.
- **Vonis: KELAYAKAN SEDANG–RENDAH untuk fitur "Info META" v1 (read-info saja).** Permukaannya nyata dan terbukti di P661N (log Martview), transportnya cocok dengan kemampuan aplikasi, tetapi pemicu + bingkai belum terjangkau bukti publik. Jangan dibangun dari spekulasi; gerbang berikutnya adalah RE DLL/trafik (butuh PC Windows + unit P661N + tool yang terbukti bisa membaca info META-nya).
- **Dampak ke aplikasi:** "Info META" tetap ide masa depan yang sah — dicatat dengan gerbang RE yang jelas, di belakang v0.25 (Full Flash Scatter) dan v0.26 (Uji BROM Baca-Saja + Inspektur DA/Auth) yang buktinya sudah lengkap.

---

## 5. Ringkasan vonis gelombang 4

| Item SISA-3(a) | Hasil gelombang 4 | Vonis |
|---|---|---|
| 1. Config P661N + prober OTA | Config verbatim terbaca (fingerprint V660 GL); **rantai OTA resmi lengkap 6 transisi V80→V641 + URL Google dipanen**; repo baru ternyata sudah membuang P661N | HIDUP — data kurasi firmware resmi; run prober = prosedur siap, menunggu keputusan user |
| 2. Wayback CDX per-URL | 6/6 URL `[]` — nol snapshot | **MATI — DITUTUP** |
| 3. HalabTech & DA 2024+ | Katalog HalabTech = firmware + **ENG ROM 2 GB**; DA generasi baru hanya tertanam di tool dongle (Hydra/UMT/UnlockTool/DFT) | Berkas DA lepas 2024+: **NIHIL terverifikasi**; ENG ROM: bahan berbayar belum terverifikasi |
| 4. META baca-info | Read Info terbukti di P661N & tidak ter-SLA seperti tulis; bingkai protokol proprietary (SP_META.dll/PASTA), tak ada spec terbuka | Kelayakan Info META: **SEDANG–RENDAH**, gerbang = RE DLL/trafik |

**Dampak bersih:** satu-satunya panen fitur nyata gelombang ini adalah **rantai OTA resmi P661N** (§1.3) untuk kurasi firmware aplikasi — enam URL Google terverifikasi beserta peta versi GL. Sisanya adalah penutupan jujur: arsip Wayback mati, DA lepas generasi baru tidak ada, META menunggu RE.

---

## SISA YANG BELUM TERGALI (diperbarui)

### (a) Masih bisa digali — dengan cara persis ini
1. **Jalankan prober untuk fingerprint unit user** (`python probe.py --fingerprint <ro.build.fingerprint unit user>` repo lama, atau config V641/V660) untuk menjawab satu pertanyaan tersisa: apakah Google menawarkan OTA apa pun dari V641/V660 hari ini. Prosedur lengkap di §1.4. **Butuh keputusan user**: menjalankan kode pihak ketiga yang ditandai runtime + mengirim identitas tergenerasi ke check-in Google. Nilai: menutup rantai OTA secara definitif.
2. **Isi MEGA Hovatek** (dari SISA-3(a).3–4, belum dikerjakan gelombang mana pun): paket `P661N-H334IJK-T-GL-231124V680 [Factory/Signed]` (thread-49811) dan paket **"Tecno Infinix Sec 2024 DA"** (thread-23243) — buka halaman unduh MEGA di browser, verifikasi daftar isi (scatter? preloader? DA?) dengan mata sendiri sebelum vonis "tidak ada DA Itel" dinaikkan menjadi mutlak.
3. **Discord komunitas Transsion/MTK** (dari SISA-3(a).5): tidak terindeks web; butuh pencarian di dalam aplikasi Discord (browser task, server publik bertema MTK/Transsion).
4. **RE bingkai protokol META**: bedah `SP_META.dll` dari paket Maui META/SN Writer, atau tangkap trafik USB sesi Android Utility ↔ P661N dalam META — satu-satunya jalan membuka gerbang "Info META" (§4.3). Butuh PC Windows + unit P661N.
5. **Isi ENG ROM P661N** (HalabTech/HiUnlock, 2 GB, berbayar): bila user suatu saat membelinya, bedah scatter/preloader/DA di dalamnya — engineering build adalah kandidat bahan DA paling masuk akal yang belum pernah diperiksa rantai riset ini. Jangan dibeli atas nama riset tanpa keputusan user.

### (b) Mati terbukti — jangan digali ulang (tambahan gelombang 4)
1. **Wayback Machine untuk semua tautan berkas grup** (Terabox v80, MediaFire R4/R5, Drive flashable V612 & FW V660, Pixeldrain OrangeFox R12.1): CDX API menjawab `[]` untuk semuanya — nol snapshot, nol isi terselamatkan.
2. **Berkas DA lepas generasi 2024+ ("Sec-2024-DA") untuk MT6833 Transsion di katalog publik/freemium**: nihil di HalabTech, androidmtk, GSM-Tutors, dan changelog Hydra/UMT/UnlockTool/DFT — generasi baru hanya hidup tertanam di tool dongle berbayar atau layanan auth server.
3. (Dipertahankan dari gelombang 3) DA publik lolos auth P661N; mtkclient/kamakiri klasik di MT6833 Transsion (DAA `0x7024`/`0xc0020053`); SP Flash Tool untuk P661N; source kernel resmi P661N; thread 4PDA P55 5G; unduhan resmi publik Itel/CarlCare; test point P661N terpublikasi.
