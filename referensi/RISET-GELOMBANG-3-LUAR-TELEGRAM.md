# RISET GELOMBANG 3 — SUMBER LUAR TELEGRAM
### Itel P55 5G (P661N, MT6833 / Dimensity 6080) — untuk AIO P661N Brick Rescue App
Tanggal riset: 27 November 2026 · Baca-saja · Tidak ada berkas unduhan yang dijalankan · Tidak ada kode aplikasi yang diubah

Dokumen ini melengkapi `TEMUAN-GRUP-TELEGRAM-27NOV2026.md` (gelombang grup) dan `RISET-JALUR-SULIT-27NOV2026.md` (gelombang 1). Wilayah gelombang 3 = semua sumber publik di luar Telegram yang belum tersentuh: GitHub menyeluruh, forum RU/EN, situs firmware/teknisi, arsip web, sumber resmi, varian multibahasa, dan perangkat saudara MT6833. Setiap entri: fakta BARU, bukti (tautan), vonis, dampak ke aplikasi. Tingkat keyakinan dinyatakan per klaim.

---

## 1. GitHub — pencarian kode menyeluruh

### 1.1 `ramabondanp/transsion-ota-prober` — SUMBER FIRMWARE RESMI BARU (HIDUP)
- **Fakta baru:** Ada tool open-source yang secara aktif melacak **itel P55 5G P661N** lewat `configs/config-P661N.yml`. Tool ini menarik tautan OTA resmi dari server Google memakai *device fingerprint* stok (mekanisme checkin GOTA). Fork lamanya (`transsion-ota-prober-old`) memiliki **572 rilis** — artinya riwayat OTA P661N terekam panjang. Keterbatasan yang diakui README: umumnya hanya OTA *incremental*, kecuali lompatan versi besar (major upgrade) yang bisa berupa paket penuh.
- **Bukti:** https://github.com/ramabondanp/transsion-ota-prober-old (halaman repo dibaca langsung; DeepWiki mengonfirmasi config P661N).
- **Vonis:** HIDUP, sumber firmware resmi paling bersih yang ditemukan di semua gelombang (keyakinan tinggi bahwa repo & config P661N ada; isi persis `config-P661N.yml` belum dibaca baris-per-baris — lihat SISA).
- **Dampak ke aplikasi:** Kandidat fitur "Sumber Firmware Resmi": aplikasi bisa menyarankan/memverifikasi versi firmware dari fingerprint perangkat (`getprop`) dan mengarahkan user ke paket OTA resmi, bukan mirror acak. OTA incremental ≠ paket full-flash, jadi ini pelengkap kurasi firmware, bukan pengganti paket stok lengkap.

### 1.2 Device tree / kernel / recovery P661N di GitHub — TIDAK ADA yang baru
- Pencarian `site:github.com P661N` menghasilkan kebanyakan derau (port game, issue tak terkait). Satu-satunya repo dev yang relevan selain yang sudah dikenal (Ikanbandengultra — wilayah gelombang 2) adalah OTA prober di atas.
- Org **Transsion-Dev** di GitHub hanya berisi repo Tecno/Infinix (CK8n, X6739, KJ7) — **tidak ada satu pun repo Itel/P661N**.
- Saudara jauh: `Star-caorui/lineageos-gold` (Xiaomi "gold", MT6833) — installer-nya menulis tee/modem + 7 partisi lain dan tidak menyentuh preloader/lk. Hanya referensi pola, bukan untuk P661N.
- **Vonis:** MATI untuk harapan "device tree P661N resmi/komunitas di GitHub di luar yang sudah dikenal" (keyakinan tinggi).

---

## 2. Forum RU/EN

### 2.1 4PDA — TIDAK ADA thread P55 5G (MATI untuk perangkat ini)
- Tiga pencarian berbahasa Rusia (`прошивка`, `разблокировка`, query situs) hanya menemukan thread **itel P55 (4G, Unisoc T606)** dan **itel P55+** di 4PDA — perangkat berbeda total.
- **Bukti:** https://4pda.to/forum/index.php?showtopic=1083563 (P55 4G), https://4pda.to/forum/index.php?showtopic=1083565 (P55+).
- **Vonis:** MATI. Komunitas RU tidak membahas P661N; tidak ada test point / DA / scatter versi RU yang bisa dipanen.

### 2.2 Hovatek thread-49811 — firmware FACTORY/SIGNED V680, tapi instruksinya SALAH TEMPLATE
- **Fakta baru:** Hovatek menghosting tautan MEGA untuk **`P661N-H334IJK-T-GL-231124V680 [Factory / Signed]`** — paket pabrik bertanda tangan, kandidat paket stok paling otoritatif untuk jalur Full Flash.
- **Peringatan misinformasi:** Halaman yang sama berisi instruksi flash template **Unisoc** (".pac format", Spreadtrum Research Download) yang bertentangan dengan tabel speknya sendiri (Dimensity 6080). Instruksi itu sampah template — jangan pernah dikutip ke user.
- **Bukti:** https://www.hovatek.com/forum/thread-49811.html (dibaca langsung); juga terdaftar di peta firmware Itel Hovatek (thread-20114).
- **Vonis:** HIDUP sebagai sumber paket V680 factory/signed (keyakinan sedang-tinggi; isi MEGA tidak dibuka). Instruksinya MATI/sesat.
- **Dampak ke aplikasi:** V680 factory/signed = kandidat paket referensi untuk validasi Full Flash Scatter (daftar partisi otoritatif), melengkapi paket yang sudah dimiliki user.

### 2.3 Hovatek — daftar DA aman-boot & spekulasi lama
- Thread DA Tecno Hovatek mencantumkan paket **"Tecno Infinix Sec 2024 DA"** (MEGA), tetapi **tidak ada DA khusus Itel P661N** di daftar DA aman-boot mana pun yang terindeks.
- Thread-46238 (Okt 2023): staf Hovatek berspekulasi flashing MTK "seharusnya bisa bila masuk BROM" — **tidak pernah terkonfirmasi** oleh siapa pun sampai hari ini.
- **Bukti:** https://www.hovatek.com/forum/thread-23243.html
- **Vonis:** Konsisten dengan gelombang 1: DA publik yang lolos auth P661N = MATI (keyakinan tinggi).

### 2.4 Martview-Forum — log META-mode P661N asli (NUANSA BARU: META ≠ BROM)
- **Fakta baru dari log perangkat nyata** (Android Utility v168, thread "IMEI Repair Successfully Done", 11 Mar 2025):
  - Perangkat terbaca di META mode: Build ID `P661N-H334IJKLN-T-BASE-250106V1597`, patch keamanan 2025-01-05, `VerifiedBootState orange`, `Flash_locked 0`.
  - Baris kunci: **`META_CMD_NOT_ALLOWED … since SLA is not verified`** — perintah META ditolak karena SLA belum terverifikasi; tool lalu melakukan "Auth disable" dalam konteks META dan penulisan IMEI dilaporkan selesai.
  - Peserta lain: downgrade memakai `P661N-H334IJKL-T-GL-240716V87.zip` dari **HalabTech**; setelah IMEI ditulis, panggilan/USSD gagal sampai firmware diperbarui ke versi terbaru.
  - Forum juga menegaskan: Android Utility gratis **tidak bisa** flash stok P661N; jalur stok tetap tool berbayar (UAT Pro / UnlockTool).
- **Bukti:** https://www.martview-forum.com/threads/tecno-p55-5g-p661n-imei-repair-successfully-done-by-android-utility-v168-00-6688.132280/
- **Vonis:** HIDUP sebagian — permukaan META mode nyata dan sebagian perintahnya bisa dibuka tool tertentu, tetapi ini **bukan** jalur flash/BROM dan tidak menembus SLA untuk flashing. Jangan dicampuradukkan.
- **Dampak ke aplikasi:** Mode META layak dicatat sebagai permukaan diagnostik baca-info di masa depan (read info terbukti jalan), tetapi perintah tulisnya ter-SLA — di luar jangkauan aplikasi tanpa auth server.

### 2.5 XDA — satu thread tambahan, tidak ada metode baru
- Thread `i-want-a-vbmeta-img-and-boot-img-for-itel-p55-5g.4737042`: user di build V124 meminta boot/vbmeta untuk root; balasan mengklaim punya file + "English preloader". Tidak ada DA/auth/test point.
- **Vonis:** NIHIL metode baru. XDA untuk P661N tetap tipis (thread brick berminggu-minggu tanpa solusi dari gelombang 1 tetap gambaran paling jujur).

### 2.6 PHCorner (Filipina) — gaung lintas komunitas
- Thread PHCorner (17 Jan 2025) menerbitkan ulang langkah UBL + disable vbmeta yang identik dengan catatan Rose di grup Telegram. **Konfirmasi independen bahwa metode grup adalah metode yang beredar global** — bukan metode kedua yang berbeda.

### 2.7 GSM-Hosting / Reddit / unrom — NIHIL
- Pencarian langsung `forum.gsmhosting.com P661N`: tidak ada thread P661N yang muncul (hasil didominasi situs lain). GSM-Forum dari gelombang 1 (pengumuman eksploit preloader MT6833 di dalam UMT berbayar) tetap satu-satunya sinyal GSM-*.
- Reddit: tidak ada konten komunitas bootloader/unbrick P661N yang terindeks.
- unrom.com: itel P55 5G (itel-P661N) tercatat dengan **0 ROM** — basis data kompatibilitas ROM kosong untuk perangkat ini.

---

## 3. Situs firmware & teknisi — verifikasi klaim DA/auth

### 3.1 Semua situs firmware besar menjual paket yang sama, NOL DA/auth
Dibaca/diperiksa: filefirmware.com, en.flash-files.net, firmwarefile.com, flashfilefirmware.com, mobifirmware, shakeelfile.com, RepairMyMobile (premium), romprovider.com.
- Paket yang beredar identik: V124 (5,24 GB), V437, V612, V660; flash-files.net juga mendaftar build V446, V614, V641, V675, V677, V680, V714.
- Semua menulis boilerplate generik "flash dengan SP Flash Tool" — **klaim yang sudah terbukti salah untuk P661N** (gelombang grup: SP Flash mati; gelombang 1: auth wajib). Tidak satu pun situs ini menyediakan atau membuktikan DA/auth P661N.
- **Vonis:** Klaim implisit "SP Flash Tool bisa" = KLAIM TAK TERBUKTI yang bertentangan dengan bukti kuat. Situs-situs ini hanya berguna sebagai mirror paket stok.
- romprovider menyatakan terus terang: flashing resmi butuh **Official Service Account + Transsion Flash Tool**; perangkat UBL bisa memakai fastboot enhance. Ini pengakuan pihak ketiga yang sejalan dengan semua temuan.

### 3.2 Paket DA "All in One" publik berhenti di model lama
- GSM-Tutors "All in One MTK Secure Boot DA & Auth Pack v1.0": daftar Itel-nya hanya model tua (A15, A45, A62, P13, P32…). **Tidak ada P661N.**
- androidmtk.com katalog files (DA/Auth/CERT/preloader/FRP): tidak ada entri DA khusus P661N yang ditemukan.
- **Bukti:** https://forum.gsmtutors.com/viewtopic.php?t=973 · https://androidmtk.com/category/files
- **Vonis:** Menguatkan gelombang 1 — rantai pasok DA publik tidak pernah mencapai generasi P661N (keyakinan tinggi).

### 3.3 Tool berbayar menambah dukungan P661N — tetap berbayar, tetap server/dongle
- **Octoplus FRP Tool v3.0.0** (sumber berbahasa Spanyol, gsmserver.es): menambahkan **FRP removal untuk Itel P55 5G (P661N)**. Dongle berbayar, cakupan FRP saja.
  Bukti: https://gsmserver.es/updates/octoplus-frp-tool-v-3-0-0-is-out/
- **TSM Tool Pro**: log FB resmi menunjukkan P661N (patch 2024-09-05) sukses `Removing frp lock [META-TRN] : OK` + factory reset via META. Berbayar.
- **GetDroidTips** "Unbrick Any MediaTek Without Auth File": panduan generik berbasis bypass kamakiri lama; daftar SoC yang didukung berhenti di generasi sebelum MT6833 — **tidak berlaku untuk P661N** (dicatat agar tidak dikutip sebagai harapan).
- **Vonis:** Ekosistem berbayar hidup dan bertambah, tetapi tidak ada satu pun yang berubah jadi jalur gratis/aplikasi. Pola konsisten: META/FRP bisa, flash BROM penuh tetap server-auth.

### 3.4 Jalur perangkat keras terakhir: chip-off UFS ("congkel UFS")
- Teknisi FB **Alifa Flasher** memperbaiki bootloop P55 5G dengan **membongkar & mem-flash chip UFS langsung** (chip-off). Hazetech membongkar unit P661N untuk servis TSM.
- Sebuah foto Instagram (Des 2024) menunjukkan P55 5G tertahan di layar **"Download error"** (DL image error) — mode gagal unduh yang nyata di perangkat ini.
- **Vonis:** HIDUP sebagai jalan terakhir teknisi (perangkat keras, di luar jangkauan aplikasi Android mana pun). Layak disebut jujur di aplikasi/dokumentasi sebagai "batas mutlak jalur software".

### 3.5 HalabTech — katalog teknisi berbayar
- Menghosting `P661N-H334IJKL-T-GL-230911V446.zip` (4,61 GB, Okt 2023) dan menjadi sumber firmware V87 yang dipakai di kasus Martview. Katalog berbayar; tidak ada DA publik.

---

## 4. Arsip web (Wayback Machine / archive.org)

- Pencarian snapshot untuk tautan **Terabox flashable v80** (dari grup Telegram) dan MediaFire lama (R4 V53 / R5 V612): **tidak ada snapshot yang terindeks/tertemukan lewat pencarian web** pada gelombang ini.
- **Vonis:** BELUM TERBUKTI ada/tidak — bukan "mati". Jalur penggalian lanjutan (query CDX API langsung per-URL) dicatat di SISA (a); URL Terabox aslinya sendiri berada di dokumen grup dan tidak boleh ditebak/direkonstruksi.

---

## 5. Sumber resmi — ketiadaan yang terdokumentasi

### 5.1 Source kernel P661N resmi: TIDAK PERNAH DIRILIS (MATI, bersumber kuat)
- DeepWiki "Bootloader Unlock Wall of Shame" (zenfyrdev) mendokumentasikan: unlock Itel mensyaratkan **Itel ID + masa tunggu ±2 minggu**; Itel dulu mengizinkan unlock tanpa verifikasi online; dan **seluruh merek Transsion gagal merilis source kernel (pelanggaran GPL)** — Itel disebut eksplisit. Sebuah pos LKML (Jun 2026) membahas pelanggaran GPL Transsion dan penolakan Google menegakkannya.
- **Vonis:** MATI (keyakinan tinggi). Tidak ada situs open-source Transsion/Itel yang menyediakan source P661N. Ini juga menutup harapan "bangun recovery/kernel dari source resmi".

### 5.2 CarlCare / Itel resmi
- Halaman resmi CarlCare ("How to flash or root itel phone", carlcare.com): posisi resmi = flashing adalah pekerjaan service center resmi (gratis bila garansi, berbayar bila tidak); user **tidak** diberi firmware/DA/tool unduhan publik.
  Bukti: https://carlcare.com/gh/tips-detail/how-to-flash-itel-phone/
- **Vonis:** Jalur resmi publik untuk unbrick mandiri = MATI secara kebijakan. CarlCare berbayar (sudah tercatat di grup) adalah satu-satunya wajah resmi jalur BROM.

---

## 6. Perangkat saudara MT6833 — bukti yang mengeraskan vonis mtkclient

### 6.1 Tecno Pova 5 Pro (MT6833) di mtkclient — mati di DAA, dengan kode error persis
- Diskusi GitHub bkerler/mtkclient #1001: Pova 5 Pro hard-brick terdeteksi BROM oleh mtkclient; target config terbaca **SBC=True, SLA=False, DAA=True**; menulis preloader gagal: **`DA version Anti-Rollback error (0xc0020053)`**.
- Kasus Hovatek Pova 5 Pro: `python mtk.py payload` (crash DA ala kamakiri) berakhir **`DAA_SIG_VERIFY_FAILED (0x7024)`**.
- **Bukti:** https://github.com/bkerler/mtkclient/discussions/1001 · https://www.hovatek.com/forum/thread-47392-post-243986.html
- **Vonis:** Pada SoC yang sama dan merek saudara yang sama, jalur DA mtkclient klasik mati di verifikasi tanda tangan DAA — bukan di handshake awal. Ini **mengeraskan** vonis gelombang 1 (mtkclient klasik MATI untuk P661N, keyakinan tinggi).
- **Catatan jujur:** flag konfigurasi berbeda antar-merek (Tecno terbaca SLA=False; grup P661N melaporkan tantangan SLA sejak update v80). Jadi angka flag P661N sendiri hanya bisa dipastikan oleh **uji BROM baca-saja di perangkat** yang memang sudah direncanakan (fitur v0.26) — kode error yang diharapkan bila gagal: 0x7024 / 0xc0020053.

---

## 7. Ringkasan vonis gelombang 3

| Jalur / sumber | Vonis | Keyakinan |
|---|---|---|
| transsion-ota-prober (OTA resmi via fingerprint) | HIDUP — sumber kurasi firmware baru | Tinggi (isi config belum dibaca) |
| DA/auth publik lolos P661N (semua situs & paket DA) | MATI | Tinggi |
| mtkclient klasik di MT6833 Transsion | MATI di DAA (0x7024 / 0xc0020053) | Tinggi |
| 4PDA untuk P55 5G | MATI (hanya P55 4G Unisoc) | Tinggi |
| Source kernel resmi P661N | MATI (GPL tak dipenuhi, terdokumentasi) | Tinggi |
| CarlCare publik (unduh firmware/DA) | MATI secara kebijakan | Tinggi |
| Hovatek V680 factory/signed (MEGA) | HIDUP sebagai sumber paket | Sedang–tinggi |
| META mode (read info; sebagian perintah) | HIDUP sebagian, tulis ter-SLA | Sedang–tinggi |
| Tool berbayar (Octoplus FRP, TSM META, UMT, AMT) | HIDUP tapi berbayar/server | Tinggi |
| Chip-off UFS | HIDUP, perangkat keras, di luar aplikasi | Sedang |
| Instruksi "SP Flash Tool" di situs firmware | KLAIM SESAT (template generik) | Tinggi |
| Wayback untuk Terabox v80 | BELUM TERBUKTI | — |

**Dampak bersih ke aplikasi:** tidak ada jalur BROM gratis baru yang ditemukan di seluruh web publik di luar Telegram — yang berubah adalah (1) bertambahnya satu sumber firmware resmi (OTA prober), (2) satu paket factory/signed V680 untuk referensi scatter, (3) kode error DAA yang kini diketahui persis untuk dibaca oleh Uji BROM Baca-Saja v0.26, dan (4) kepastian bahwa permukaan META hanya baca-info. Prioritas fitur dari gelombang 1 **tidak berubah**: Full Flash Scatter (v0.25) dan Uji BROM Baca-Saja + Inspektur DA/Auth (v0.26) tetap antrean yang benar.

---

## SISA YANG BELUM TERGALI

### (a) Masih bisa digali — dengan cara persis ini
1. **Isi `configs/config-P661N.yml`** di repo transsion-ota-prober (fingerprint + riwayat versi yang dilacak) — buka halaman file-nya di GitHub; lalu **jalankan prober dengan fingerprint dari HP user** (`adb getprop ro.build.fingerprint`, baca-saja) untuk memanen URL OTA resmi yang benar-benar berlaku untuk unit user.
2. **Wayback CDX API per-URL persis**: query `web.archive.org/cdx/search/cdx?url=<URL Terabox v80 dari dokumen grup>&output=json` dan hal yang sama untuk tautan MediaFire R4/R5 — URL harus disalin dari dokumen grup, bukan ditebak. Membutuhkan sesi browser/API langsung.
3. **Isi MEGA Hovatek V680 factory/signed** (thread-49811) dan thread tetangga **49816** dari peta firmware Itel Hovatek yang belum dibuka — verifikasi daftar isi paketnya (scatter? preloader? DA?) lewat halaman unduh MEGA di browser.
4. **Isi MEGA "Tecno Infinix Sec 2024 DA"** (Hovatek thread-23243) — pastikan dengan mata sendiri tidak ada entri Itel/P661N di dalamnya sebelum vonis "tidak ada" dinaikkan dari keyakinan tinggi menjadi mutlak.
5. **Discord** — komunitas Transsion/Itel di Discord tidak terindeks mesin pencari web; penggalian butuh pencarian di dalam aplikasi Discord (browser task, gabung server publik bertema MTK/Transsion). WhatsApp publik: sama, hanya tautan undangan yang beredar di grup Telegram (wilayah gelombang Telegram).
6. **Katalog HalabTech & firmwareworld versi lengkap** (berbayar/premium): daftar build P661N lengkapnya belum dipanen; hanya memastikan tidak ada build engineering/userdebug selain V680 userdebug yang sudah tercatat gelombang 1 (romprovider).
7. **Permukaan META baca-info**: apakah perintah read-info META yang terbukti jalan di Martview/TSM bisa direplikasi aplikasi via USB serial (tanpa perintah tulis ter-SLA) — riset protokol, belum diuji.

### (b) Mati terbukti — jangan digali ulang
1. DA publik yang lolos auth P661N — nihil di Hovatek, GSM-Tutors, androidmtk, semua situs firmware, dan paket DA all-in-one; konsisten dengan XDA & grup.
2. mtkclient/kamakiri klasik di MT6833 Transsion — mati di DAA (`0x7024`, `0xc0020053`) pada perangkat saudara SoC-sama.
3. SP Flash Tool untuk P661N — dibantah grup, teknisi, dan romprovider; boilerplate situs firmware adalah template generik yang salah.
4. Source kernel resmi P661N dari Transsion/Itel — tidak pernah dirilis; pelanggaran GPL terdokumentasi.
5. Thread 4PDA untuk P55 5G — tidak ada; yang ada hanya P55 4G (Unisoc).
6. Unduhan firmware/DA resmi publik dari Itel/CarlCare — kebijakan resmi mengarahkan ke service center.
7. Test point P661N yang dipublikasikan — tetap tidak ditemukan di satu pun sumber gelombang 3 (web, forum RU/EN, situs teknisi); statusnya "tidak pernah dipublikasikan di tempat yang terjangkau publik", bukan "tidak ada secara fisik".
