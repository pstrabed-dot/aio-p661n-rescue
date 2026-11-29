# Gelombang 5 — Bagian D: ENG Firmware, Peta Kelas Brick, Verifikasi Klaim Unbrick Gratis P661N

- **Tanggal riset:** 27 November 2026 (WIB), baca-saja, tanpa login/bayar/unduh berbayar apa pun.
- **Perangkat:** Itel P55 5G — P661N, MediaTek MT6833 (Dimensity 6080 / MT6833GP), Transsion (itel/Tecno/Infinix satu grup).
- **Metode:** pencarian web multi-sumber (HalabTech, HiUnlock, Hovatek, XDA, Martview-Forum, ROMProvider, PHCorner, GetDroidTips, Facebook teknisi, YouTube via hasil pencarian), dibuka halaman HalabTech ENG secara langsung untuk verifikasi metadata.
- **Skala status bukti yang dipakai di seluruh dokumen:**
  - **Terbukti P661N** = ada laporan kasus/sukses spesifik P661N dari sumber yang bisa dibuka.
  - **Terbukti MT6833-Transsion lain** = terbukti di perangkat MT6833 Transsion lain (mis. Infinix Note 30 5G X6711) atau MT6833 non-Transsion dengan mekanisme identik.
  - **Generik MTK** = panduan/mekanisme MediaTek umum (Hovatek dll.), belum ada kasus P661N-nya.
  - **Tak terverifikasi** = klaim tanpa bukti hasil yang bisa diperiksa.

> **Peringatan sumber:** Halaman Hovatek untuk P55 5G (`thread-49811`) menulis firmware P661N sebagai ".pac / Research Download / Spreadtrum" — itu **template Unisoc yang salah tempel**: P661N adalah MT6833 scatter, bukan .pac. Jangan kutip bagian format/tool dari halaman itu. Isi lain halaman itu (tautan firmware signed V680) tetap berguna.

---

## 1. ENG FIRMWARE P661N

### 1.1 Yang terverifikasi tentang listing-nya

| Item | Fakta | Sumber |
|---|---|---|
| HalabTech | `Itel P661N ENG Firmware (Engineering Rom).zip`, tanggal **2024-04-07 19:27:12**, ukuran **2.00 GB**, Visits ±401–402, Downloads **21**, kategori Itel P661N. Halaman dibuka langsung 27 Nov 2026: **tidak ada daftar isi, tidak ada deskripsi isi, tidak ada screenshot, tidak ada review**. Unduh di balik akun/berbayar. | https://support.halabtech.com/index.php?a=downloads&b=file&id=847520 |
| HiUnlock | `Itel P661N Engineering ROM HiUnlockSupport.zip`, tanggal **2024-03-16 20:13:48**, ukuran **2.00 GB** (identik), Visits 272, Downloads **5**. Juga tanpa daftar isi. | https://support.hiunlock.com/index.php?a=downloads&b=file&id=16266 |
| Kesimpulan listing | Dua listing, ukuran persis sama (2.00 GB) dan tanggal berdekatan (Mar–Apr 2024) → sangat mungkin **satu paket yang sama** yang beredar di jaringan support berbayar, bukan dua ENG berbeda. | Inferensi dari dua sumber di atas |

### 1.2 Sapuan mirror / daftar isi — hasil negatif

| Situs yang disapu | Hasil untuk ENG P661N |
|---|---|
| Needrom | Tidak ditemukan listing ENG P661N. Needrom hanya dirujuk (oleh thread PHCorner P661N) sebagai tempat mengambil **stock ROM** P661N untuk mengambil `boot.img`. |
| firmwarefile.com / filefirmware.com / flash-files.net / mobifirmware.com | Hanya **stock ROM** P661N (mis. `Itel_P55_5G_P661N_MT6833_GL_V124_240911.zip`, 5.24 GB, SP Flash Tool). Mobifirmware menandai semua build P661N "PREMIUM" tapi tetap stock, bukan ENG. Tidak ada ENG. |
| GSMHosting / Martview-Forum | Tidak ada thread isi ENG P661N. Martview hanya mencatat update HalabTech (stock V53, 4.95 GB, Apr 2024) dan thread IMEI P661N (lihat §2j). |
| androidmtk.com | Katalog generik DA/Auth/preloader/FRP per merek; tidak ada halaman isi ENG P661N. |
| getdroidtips.com | Hanya panduan generik state warning MTK; tidak ada ENG P661N. |
| Forum teknisi Indonesia (pencarian ID) | Tidak ditemukan posting yang membuka/membahas isi ENG P661N. Temuan teknisi ID untuk P661N justru jalur lain: Alifa Flasher = chip-off UFS, DroidFix ID = jasa setup/FRP. |
| Hovatek | Koleksi stock ROM P661N + thread permintaan DA; tidak ada ENG. |

**Vonis 1.2: TIDAK ADA satu pun halaman publik yang menyebut isi paket ENG P661N secara spesifik.** Tidak ada daftar file, tidak ada scatter ENG yang bocor, tidak ada yang mengaku sudah membukanya di forum terbuka yang terindeks. Isi paket = **belum terjangkau / tak terverifikasi** (berbayar, tidak dibeli sesuai batas tugas).

### 1.3 Isi paket ENG Transsion *umumnya* — dari pola ENG/engineering build yang terdokumentasi

Tidak ada bocoran isi ENG Transsion model lain yang terdaftar file-per-file di sumber terbuka yang disapu; yang terdokumentasi adalah **sifat build `eng` di AOSP** dan **sifat Engineering ROM secara umum**, plus konteks tool Transsion. Pisahkan tegas mana fakta umum dan mana dugaan:

**Fakta umum (sumber terbuka, bukan P661N-spesifik):**
- Build varian `eng` di AOSP: `ro.secure=0`, `ro.debuggable=1`, `checkjni=1`, adb aktif secara bawaan, memasang modul bertag `eng/debug/development`, optimasi user dimatikan. `userdebug` berada di tengah (debuggable, tanpa root bawaan secara default di penjelasan AOSP; beberapa ringkasan menyebut eng = root bawaan). Sumber: dokumentasi build variant AOSP yang dikutip ExchangeTuts/Packt.
- Engineering ROM secara umum (penjelasan Xiaomiui, berlaku lintas merek sebagai konsep): ROM pabrik untuk verifikasi hardware — berisi aplikasi uji hardware (layar, kamera, sensor, Bluetooth, Wi‑Fi, speaker, vibrator, kecepatan RAM/storage), berbasis Android versi rilis perangkat, dipakai pabrik/teknisi servis, bukan untuk pemakaian harian.
- Firmware Transsion format MTK umumnya: paket scatter (`MTxxxx_Android_scatter.txt`) + image per partisi (preloader, boot, lk, vbmeta, super, dll.) — pola yang sama terlihat di daftar komponen Hovatek untuk model Infinix (boot/recovery/dtb/lk/logo/MD/scatter/preloader/APDB terdaftar terpisah). Sumber: Hovatek Infinix X688C component list.
- Tool resmi Transsion (Software Download / SWD / Aftersale Tool) memang dirancang untuk perangkat Transsion secure-boot dan memuat rutinitas autentikasi internal, berbeda dari SP Flash Tool polos yang berhenti di `STATUS_SEC_AUTH_FILE_NEEDED`. Sumber: Hovatek tutorial SoftwareDownload; FlashGuideHub Transsion SWD guide. **Ini fakta tentang tool-nya, bukan bukti isi ENG.**

**Dugaan yang SERING diklaim di komunitas tapi TIDAK terbukti untuk paket ini (jangan dijadikan fakta):**
- "ENG memuat DA berbeda / DA engineering" — **tak terverifikasi** untuk P661N maupun ENG Transsion lain di sumber terbuka yang disapu. DA adalah komponen tool/SPFT, bukan komponen ROM pada umumnya; tidak ada bukti ENG ROM membawa DA khusus.
- "Preloader engineering tidak memeriksa tanda tangan" — **tak terverifikasi, dan secara konsep meragukan**: pemeriksaan tanda tangan preloader dilakukan BROM terhadap preloader; ENG yang lolos di perangkat retail justru lebih mungkin karena preloader ENG-nya **tetap factory-signed** (ditandatangani kunci OEM) — analogi terdokumentasi di dunia Samsung: *engboot* adalah bootloader engineering **resmi** yang lolos pemeriksaan justru karena resmi/ditandatangani, bukan karena pemeriksaan dimatikan (XDA, diskusi engboot). Untuk P661N: belum ada bukti mana pun.
- "Scatter berbeda" — masuk akal sebagian (paket 2.00 GB vs stock ±5 GB menunjukkan ENG **lebih kecil** → kemungkinan besar bukan full stock image set; bisa jadi subset partisi / build eng tanpa super penuh), tapi susunan scatter-nya **tidak diketahui**. Perbedaan ukuran adalah satu-satunya petunjuk keras yang ada.
- "Tool internal ikut di dalam paket" — tak terverifikasi; tidak ada listing yang menyebut tool pendamping.

**Vonis Bagian 1:** ENG P661N = paket nyata (dua listing berbayar independen, metadata konsisten), isi **tidak diketahui dan belum terjangkau**. Nilai strategisnya untuk proyek AIO **tidak bisa dinilai** sampai ada yang membukanya; klaim apa pun bahwa ENG = "kunci BROM gratis" adalah spekulasi tanpa bukti per 27 Nov 2026. Keyakinan: tinggi untuk keberadaan listing; **rendah/tidak ada** untuk semua klaim isi.

---

## 2. PETA KELAS BRICK P661N / MT6833 TRANSSION

### Tabel ringkas

| # | Kelas | Gejala kunci | Mode yang masih hidup | Solusi terbukti (jalur) | Status bukti |
|---|---|---|---|---|---|
| a | dm-verity corruption / "Your device is corrupt" | Layar peringatan corrupt, tekan power untuk lanjut / mati 5 dtk, bootloop | Fastboot (bila lk utuh), kadang hanya BROM | Flash vbmeta stok / vbmeta dengan `--disable-verity --disable-verification` di fastboot; bila fastboot hilang → full flash signed via tool auth | Terbukti MT6833 (kasus Hovatek P661N untuk gejalanya; fix generik MT6833) |
| b | "The system has been destroyed" | Teks destroyed, bootloop ke fastboot | Fastboot | Flash vbmeta disable-verity + image stok yang cocok; di Xiaomi-MTK: unlock ulang + clean flash | Generik MTK (istilah khas Xiaomi; **tidak ditemukan kasus P661N dengan teks persis ini**) |
| c | Orange State | "unlocked and can't be trusted… boot in 5 seconds", **tetap boot normal** | Semua | Bukan brick: biarkan, atau sembunyikan teks via edit lk (kosmetik, berisiko), atau lock ulang dengan syarat stok penuh | Terbukti P661N (komunitas: Orange = tanda UBL normal) |
| d | Red State | "failed verification… reboot in 5 seconds", bootloop, tidak masuk sistem | Fastboot kadang ada tapi **tidak bisa unlock bila sudah locked**; BROM ditolak DA | Flash firmware **factory-signed penuh** via tool ber-auth (AMT berbayar pada kasus terbukti); gratis (SPFT/mtkclient) gagal di MT6833 aman | **Terbukti P661N** (kasus XDA Harold M. Serrano + kasus kembar X6711 MT6833) |
| e | Yellow State | Boot image terverifikasi kunci alternatif (custom keystore), biasanya tetap boot | Semua | Flash kembali boot/vbmeta stok bertanda tangan OEM, atau terima sebagai efek custom kernel/recovery bertanda tangan non-OEM | Generik MTK (tidak ada kasus P661N terindeks) |
| f | Bootloop sesudah flashing lock | Habis lock → bootloop fastboot, `flashing unlock` ditolak | Fastboot (terbatas) | Pencegahan = protokol lock aman komunitas; pemulihan terbukti hanya tool ber-auth (AMT) / jalur servis; **kasus Alif: tindak lanjut publik tidak ditemukan** | Terbukti P661N sebagai kejadian; solusi gratis **tak terverifikasi** |
| g | Hanya fastbootd, fastboot (bootloader) mati | `adb reboot fastboot` masuk, `reboot bootloader` gagal/loop | fastbootd (userspace) | Flash partisi logis (super dkk.) via fastbootd; pulihkan boot/vendor_boot/lk dari stok agar bootloader fastboot kembali; bila lk rusak → BROM/auth | Generik MTK/Android (tidak ada kasus P661N spesifik terindeks) |
| h | Hanya recovery | Selalu masuk recovery, sistem tidak pernah boot | Recovery (stok/custom), sering juga fastboot | Wipe data; sideload/flash super stok; dari recovery custom flash full fw; komunitas P661N: boot ke fastboot → erase userdata → flash super → `-w` | Terbukti P661N sebagian (resep komunitas Telegram, diringkas di riset gelombang sebelumnya) + generik |
| i | Mati sesudah salah flash preloader | Total mati: tidak charge, tidak getar, PC kadang hanya port BROM sesaat / tidak detek sama sekali | BROM (bila masih muncul) / test-point | Flash preloader **yang benar untuk model/build itu** dulu via SPFT/tool auth, lalu full firmware signed; bila PC tidak detek sama sekali → solder/test-point force BROM (Hovatek) / chip-off (kasus teknisi ID) | Generik MTK (mekanisme Hovatek) + Terbukti P661N untuk chip-off sebagai jalan terakhir berbayar/teknisi |
| j | NVRAM/IMEI hilang sesudah format | IMEI null/invalid, `*#06#` kosong/FFFF, baseband unknown, SIM tak terdeteksi | Sistem boot normal | Pulihkan **backup NVRAM/NVDATA milik perangkat itu sendiri**; baseband unknown → flash stok (secro) dulu; tulis ulang **IMEI asli milik sendiri** via Modem META / SN Writer / Android Utility (kasus P661N: Android Utility v168 + UAT Pro berbayar) | **Terbukti P661N** (Martview: IMEI repair P661N "Successfully Done", IMEI terbaca `FFFFFFFFFFFFFFF`) |
| k | FRP sesudah reset tanpa akun | Wizard berhenti di verifikasi akun Google lama | Recovery/wizard; META/BROM untuk tool | Sah: masuk dengan akun Google pemilik sendiri / bukti kepemilikan ke servis resmi. Teknisi: Remove FRP via tool (TSM berbayar terbukti log P661N; HalabTech menjual "FRP Unlock Android 15 Free 2025 Solution" 339.87 KB — isi tak terverifikasi) | Terbukti P661N untuk jalur tool berbayar (log TSM); jalur "gratis" HalabTech **tak terverifikasi** |

### Detail per kelas

**(a) dm-verity corruption / "Your device is corrupt"**
- Gejala persis (kasus P661N, Hovatek thread-46669, user firdaussimbolon): flash vbmeta salah → bootloop + teks "dm-verity corruption", tidak bisa masuk fastboot/bootloader lagi, SP Flash Tool berhenti `0xC0060003 STATUS_BROM_SEND_DA_FAIL`, mtkclient sulit masuk Preloader/BROM. Thread itu **tidak mencatat penyelesaian sukses** — update terakhir (Feb 2026) masih menanyakan kabar. Ini bukti penting: varian (a) yang sudah kehilangan fastboot di P661N **belum ada solusi gratis terdokumentasi**.
- Bila fastboot masih ada: fix generik terbukti di MT6833 lain (Hovatek thread-31664, laporan sukses di MT6833 Revvl 6 5G): `fastboot oem cdms`, dan/atau `fastboot --disable-verity --disable-verification flash vbmeta vbmeta.img` dari ROM stok, lalu reboot.
- Penyebab: vbmeta/boot tidak cocok dengan rantai AVB (vbmeta rusak/salah/setengah tertulis — pola yang sama terdokumentasi rinci di kasus MT6765 Rabbit R1: vbmeta tertulis parsial + relock = penolakan total).

**(b) "The system has been destroyed"**
- Ini **terminologi Xiaomi** (muncul sebagai error fastboot/AVB di Redmi/Mi). Di MT6833 Xiaomi (Redmi 10 5G, SoC sama): penyebab = flash_all_lock pada firmware beda region / signature vbmeta gagal; solusi = paksa fastboot (Vol Down+Power), unlock ulang, clean flash. Untuk **P661N/Transsion tidak ditemukan satu pun laporan dengan teks persis ini** — padanan Transsion-nya adalah Red State (d) dan dm-verity corruption (a). Status: Generik MTK, **jangan dipetakan 1:1 ke P661N**.

**(c) Orange State**
- Definisi Hovatek/GetDroidTips: perangkat unlocked, verifikasi dilewati, teks "Your device has been unlocked and can't be trusted… Your device will boot in 5 seconds" — **perangkat tetap boot normal; ini bukan brick.**
- Di komunitas P661N, Orange State adalah penanda normal sesudah UBL. "Menghilangkan" teksnya (hex-edit lk.bin, nol-kan string, patch delay 5 detik) bersifat kosmetik dan dilaporkan bisa gagal hash/gagal boot bila di-flash via tool tertentu — tidak direkomendasikan sebagai "solusi".

**(d) Red State — kelas paling terdokumentasi di P661N**
- Definisi: perangkat dalam keadaan locked/verified tetapi boot image gagal verifikasi → "Your device has failed verification and may not work properly… Please download image with correct signature or disable verified boot… Your device will reboot in 5 seconds", bootloop.
- Kasus P661N (XDA, Harold M. Serrano): sesudah mengutak-atik OEM unlocking, restart → Red State; mencoba MTK Auth Bypass, SP Flash Tool, MTK Bypass Utility, mtkclient — **semuanya gagal**, berminggu-minggu tak teratasi di thread itu.
- Kasus kembar MT6833 Transsion (Infinix Note 30 5G X6711, thread XDA yang sama): root → flash boot/super via fastboot → **relock** → Red State + bootloop, fastboot ada tapi tidak bisa unlock (sudah locked). **Teratasi dengan AMT tool (berbayar)** dibantu teknisi (@TechySkills). Error gratis yang tercatat: `STATUS_BROM_CMD_SEND_DA_FAIL (0xC0060003)`; catatan thread: Dimensity 6080/MT6833 "doesn't have a DA file" publik (mengacu isu mtkclient #1224), DA/auth hanya tersedia di AMT/UnlockTool dkk.
- Panduan Hovatek sejalan: Red State → flash **factory-signed firmware** (mtkclient+SPFT disebut untuk model yang DA-nya tersedia — syarat itu yang gugur di P661N).
- Komunitas Telegram P661N (riset gelombang sebelumnya): Red State → "use AUP, and SPAM reboot to fastboot" — AUP di sini bekerja karena fastboot masih bisa dipancing, bukan karena BROM gratis.

**(e) Yellow State**
- Definisi Hovatek/GetDroidTips: boot image diverifikasi dengan **keystore alternatif** (kunci non-OEM, mis. kunci custom/AVB custom). Biasanya perangkat tetap boot dengan peringatan. Tidak ada kasus P661N terindeks di web terbuka; di P661N kelas ini secara praktis jarang karena ekosistem custom kernel/recovery-nya memakai jalur disable-verification (→ Orange/dm-verity), bukan custom keystore. Solusi generik: kembalikan boot/vbmeta stok OEM-signed, atau pertahankan bila disengaja. Status: Generik MTK.

**(f) Bootloop sesudah flashing lock — kasus Alif (Mar 2025)**
- Kejadian (dari catatan komunitas Telegram yang sudah diriset gelombang sebelumnya, bukan web terbuka): Alif downgrade via AUP → bootloader **langsung terkunci (auto-lock)** → bootloop fastboot → **tidak bisa unlock lagi**. Dugaan grup: lk kena / ada partisi non-stok saat lock. Audit kode AUP v165 (riset internal proyek ini) membuktikan AUP **tidak punya** fitur auto-lock di jalur flash-nya; perbedaan nasib Rabbids (sukses) vs Alif (brick) = **kondisi perangkat saat lock manual dilakukan** (semua slot stok + boot test dulu vs belum bersih).
- Protokol lock aman yang diterbitkan komunitas (Your My, 24 Mar 2026, "tested"): reset di custom recovery → flash full fw (AUP) → **boot ke sistem dulu dan pastikan stok normal** → factory reset dari Pengaturan → masuk fastboot → cek `current-slot` harus `a` → `fastboot flashing lock` → wipe otomatis → setup awal; tanda sukses = tanpa Orange/Red State.
- **Tindak lanjut kasus Alif: TIDAK DITEMUKAN di web terbuka** (XDA/GSMHosting/Hovatek/Facebook terindeks tidak memuat kelanjutannya). Apakah HP Alif akhirnya hidup dan bagaimana = **tidak diketahui dari sumber publik per 27 Nov 2026** — jangan mengarang. Yang terbukti dari kasus sejajar (X6711 di XDA): brick pasca-relock sejenis **hidup kembali lewat AMT berbayar**. Untuk Alif sendiri statusnya: **tak terverifikasi / tanpa tindak lanjut publik**.

**(g) Hanya bisa fastbootd, fastboot bootloader mati**
- Mekanisme generik: fastbootd berjalan dari recovery/userspace (bisa flash partisi logis di dalam super), fastboot bootloader berjalan dari lk. Bila lk/boot/vendor_boot rusak, perangkat bisa hanya mencapai fastbootd. Fastbootd **tidak bisa** flash partisi fisik boot-critical (lk, preloader, vbmeta di luar logis tertentu, dll.) dan tidak bisa unlock.
- Penanganan generik: pakai fastbootd untuk memulihkan super + boot + vendor_boot stok satu build utuh, reboot, lalu coba masuk fastboot bootloader; bila lk yang rusak, fastbootd tidak cukup → jalur BROM/auth.
- **Tidak ada kasus P661N spesifik terindeks** untuk pola persis ini. Status: Generik MTK/Android. (Catatan proyek: inilah celah desain penting untuk AIO — fastbootd hidup ≠ perangkat bisa diselamatkan penuh dari HP-ke-HP.)

**(h) Hanya recovery**
- Gejala: tiap nyala masuk recovery (stok/custom), sistem tak pernah boot — umumnya sesudah wipe/gagal flash super/userdata korup.
- Resep komunitas P661N (Telegram, gelombang sebelumnya): dari fastboot erase userdata → flash super → `fastboot -w` → reboot; varian Hovatek thread-49411 (kasus P661N nyata, diskusi 2026): "boot to fastboot and flash only super inside Global using fastboot" atau TWRP v612 yang bisa dekripsi data untuk flash super.img. Struktur firmware P661N memang dua scatter (luar + di dalam folder Global, super ada di Global) — kebingungan soal ini terdokumentasi di thread yang sama.
- Dari recovery stok saja (tanpa fastboot/custom): pilihan sah hanya wipe data/factory reset; sideload OTA resmi Transsion tidak dipublikasikan untuk P661N. Status: Terbukti P661N sebagian (resep komunitas + diskusi Hovatek), bukan satu laporan kasus tuntas bernama.

**(i) Mati sesudah salah flash preloader**
- Mekanisme Hovatek (panduan "revive a totally dead Mediatek device"): preloader korup/salah = perangkat mati total (tidak boot, tidak charge, power tak bereaksi). Perangkat aman (secure boot) juga bisa mati bila di-flash file **unsigned** — bahkan backup dari unit model sama — dan hanya pulih dengan firmware **factory-signed**.
- Tangga solusi generik MTK: (1) baterai habis palsu → charge lama; (2) flash preloader yang benar dulu via SPFT, perangkat harusnya minimal bergetar, lalu flash sisanya; (3) flash terinterupsi = stuck flash mode, ada prosedur lepas-baterai/tekan tombol; (4) **dead boot ekstrem** (PC sama sekali tidak detek) → solder/test-point untuk memaksa deteksi BROM.
- Di P661N, tangga (2) terhalang DA/auth yang sama seperti kelas (d): preloader benar saja tidak cukup tanpa DA yang diterima BROM. Jalan terakhir yang **terbukti di P661N**: chip-off — Alifa Flasher (FB, teknisi ID) menghidupkan P55 5G bootloop dengan membongkar & mem-flash chip UFS langsung, perangkat tampil hidup normal di video (About phone P55 5G/Android 13/Dimensity 6080). Itu jasa teknisi berbayar + alat UFS, bukan jalur software gratis.

**(j) NVRAM / IMEI hilang sesudah format**
- Gejala & penyebab (Hovatek thread-116 + thread-49301): `Format All + Download`/format partisi NV menghapus Secro/NVRAM/NVDATA → IMEI null/invalid, baseband unknown, SIM/jaringan mati. Hovatek 2026 menegaskan ulang: hindari format all, backup NVRAM/NVDATA dulu, pakai firmware build yang tepat.
- Kasus P661N terbukti (Martview-Forum, "Solved — Tecno P55 5G (P661N) Imei Repair Successfully Done by Android-utility-v168.00.6688"): log membaca P661N MT6833 dengan **IMEI1 `FFFFFFFFFFFFFFF`** (IMEI hilang), repair dinyatakan sukses dengan Android Utility v168; diskusi lanjutannya: flashing stok memakai **UAT Pro (berbayar)**; Android Utility **tidak bisa** untuk flash stok P661N; pertanyaan "free tool untuk flash P661N?" dijawab hanya "Try [SP Flash Tool]" tanpa laporan sukses.
- Tangga sah: (1) baseband unknown → flash stok (secro) untuk memulihkan baseband; (2) restore **backup nvram.bin/nvdata.img milik perangkat itu sendiri** (Hovatek thread-23412 pattern); (3) tulis ulang **IMEI asli perangkat itu** via Modem META / SN Writer / tool resmi.
- **Batas hukum/etika (dicatat sesuai tugas):** yang sah hanyalah memulihkan identitas **milik perangkat itu sendiri** (IMEI yang tercetak di unit/dus-nya). Mengganti, mengarang, atau mengkloning IMEI perangkat lain adalah perbuatan terlarang di banyak yurisdiksi (termasuk Indonesia) dan **tidak** dibahas sebagai solusi di sini. Backup NVRAM donor dari unit lain juga berisiko menimpa kalibrasi/identitas unik — jangan dipakai sebagai "file fix" generik.

**(k) FRP sesudah reset tanpa akun**
- Gejala: sesudah factory reset (recovery/Pengaturan), wizard setup berhenti di "Verify your account" — wajib akun Google yang sebelumnya tersinkron.
- Jalur sah (satu-satunya yang direkomendasikan untuk pemilik): masuk dengan akun Google pemilik sendiri; bila lupa, pulihkan akun lewat Google Account Recovery; bila gagal, servis resmi Transsion/itel dengan bukti kepemilikan.
- Bukti jalur teknisi di P661N: log TSM Tool Pro (FB resmi TSM) menampilkan P661N Android 13 terdeteksi via MediaTek USB VCOM dan **`Removing frp lock [META-TRN] : OK`** + factory reset META OK — **terbukti untuk tool berbayar (TSM)** dalam mode META, bukan BROM. Octoplus FRP Tool v3.0.0 (Mar 2026) juga menambahkan dukungan Reset FRP Itel P55 5G (P661N) — dongle berbayar.
- Klaim "gratis": HalabTech menjual listing `Itel P661N FRP Unlock Android 15 Free 2025 Solution` (339.87 KB, 26 Okt 2025, visits 58) — kata "Free" ada di judul file di situs **berbayar**, isi tidak bisa diperiksa → **tak terverifikasi**. Video/FB bypass wizard Android 13 (jalur Quick Share → Settings → Accessibility, 17 Apr 2025) menampilkan proses sampai home screen untuk **Android 13**; keberlakuannya di patch keamanan/Android 15 terbaru tidak terbukti (umumnya celah wizard tertutup per patch). Dokumen ini tidak memuat langkah bypass-nya — hanya vonis buktinya.

---

## 3. KLAIM UNBRICK GRATIS — SAPUAN & VERIFIKASI

### 3.1 Daftar klaim yang ditemukan

| # | Klaim / sumber | Isi klaim | Bukti hasil? | Vonis |
|---|---|---|---|---|
| 1 | **XDA — kasus X6711 (MT6833 Transsion) + komentar P661N** | Penanya mencari cara gratis; jawaban komunitas: perlu "professional paid tool (rent tool… under $5)"; pengguna P661N (Harold) melaporkan semua tool gratis gagal berminggu-minggu | Bukti justru **negatif**: gratis gagal, berbayar (AMT) yang menuntaskan (untuk X6711) | **Klaim gratis: TERBANTAH untuk Red State MT6833 aman.** Ini sumber anti-clickbait paling kuat. |
| 2 | **Hovatek thread-46669 (P661N, dm-verity)** | Saran "Use MTK Utility to crash preloader to BROM" | Pelapor menjawab tetap gagal ("USB not recognized", BROM error tetap); thread menggantung tanpa sukses (update Feb 2026 menanyakan kabar) | **Tak terverifikasi** (saran tidak pernah terbukti di kasus itu) |
| 3 | **Hovatek thread-49411 (P661N, flashing stok)** | Diskusi flash via fastboot/super Global; peringatan member: di atas patch keamanan 2024 "even unlock tool will not be able to flash… you will need auth from server… tool with credit like TSM or TFM" | Ini diskusi perangkat **masih hidup/UBL**, bukan hardbrick; dan isinya justru menegaskan auth server untuk build baru | **Bukan bukti unbrick hardbrick gratis.** Bukti pendukung bahwa build ≥2025 makin tertutup |
| 4 | **YouTube "iTEL P55 P661N Flash File … flashing AMT Tool hang on logo fixed"** (Ck mobile care) & **"P661N Fastboot Mode Fix, Hang on Logo Fix, Flash With AMT Tool"** (BJ Software) | Flash P661N sukses | Tool yang dipakai **AMT (berbayar)** sesuai judul sendiri | **Terbukti — tapi BERBAYAR.** Bukan klaim gratis; menguatkan jalur AMT |
| 5 | **YouTube "ITEL P55 5G ARRIVAL UNBRICK …"** (Ahmadsoft, jasa root/flashing online) | Judul memakai kata "UNBRICK" | Kanal **jasa berbayar** (JASA ROOT/FLASHING ONLINE); tidak ada file gratis dibagikan di deskripsi yang terindeks; "arrival unbrick" = iklan jasa | **Tak terverifikasi sebagai gratis** — iklan jasa, bukan tutorial gratis |
| 6 | **YouTube Phoenix Service Tool V7.0.5 (2025)** | "Now supports Itel P55 5G (P661N)… All Features Are Currently FREE, No credits required", link via bit.ly, password RAR "watch in the video" | Klaim dukungan model + gratis **dari video promosi tool**; tidak ada demonstrasi tuntas hardbrick P661N hidup lagi yang bisa diverifikasi independen; pola distribusi (shortlink + password di video) khas monetisasi unduhan | **Tak terverifikasi.** "Free" di sini = klaim pemasaran tool pihak ketiga, bukan bukti unbrick P661N |
| 7 | **YouTube "Infinix \| Tecno \| Itel MTK Flashing By Phoenix Service Tool"** | Flashing Preloader/BROM Transsion "safely", MTK V5/V6, Android 12–15 | Umum Transsion, **bukan demonstrasi P661N hardbrick** | **Tak terverifikasi untuk P661N** |
| 8 | **YouTube hard-reset/FRP P661N** (Jahid Frp Unlock, JAVED-MOBILE, dll.) | "Hard reset" / "FRP bypass" P661N | Ini **bukan unbrick** — perangkat hidup yang direset / wizard FRP. Sering muncul di pencarian "hard brick" karena SEO | **Bukan klaim unbrick** (salah kategori, jangan dikutip sebagai bukti) |
| 9 | **ISP/UFI/EasyJTAG "Dead Boot Repair" P55 5G** (Hardware ISP Solution BD, GSM Sanjoy, dll.) | Dead boot repair via ISP pinout | Jalur **hardware berbayar** (box UFI/JTAG, bongkar perangkat); sebagian video bahkan salah label model ("P611N") dan hanya menampilkan pinout/schematic, bukan unit hidup | **Berbayar/hardware; bukti hasil lemah** (mayoritas konten skematik) |
| 10 | **Alifa Flasher (FB, teknisi ID)** | Bootloop P55 5G "done flashing congkel UFS" | **Ada bukti hasil**: video menampilkan unit hidup normal (About phone + app drawer) sesudah chip-off UFS | **Terbukti — tapi jasa teknisi berbayar (chip-off)**, bukan software gratis |
| 11 | **HardReset.info / Dr.Fone-style "unbrick" pages** | "How to unbrick ITEL P55 5G" generik: charge, wipe cache, hard reset, restore Nandroid | Konten template generik; tidak menyentuh hardbrick/BROM sama sekali | **Clickbait kategori** — bukan solusi hardbrick, **tak terverifikasi** untuk brick apa pun di luar soft-brick ringan |
| 12 | **ROMProvider / filefirmware dll. "unbrick" stock ROM pages** | Stock ROM "can be used to cleanly unbrick" | Halaman yang sama jujur memilah: bootloader-unlocked → fastboot; locked/BROM → **official service account** / third-party tool. File stoknya gratis, **jalur flash hardbrick-nya tidak gratis** | **Sebagian benar (soft-brick/UBL), menyesatkan bila dibaca sebagai hardbrick gratis** |
| 13 | **Anna (Facebook) — "flash without server, 2 orang, bantuan AI"** | Klaim lisan/komunitas dari konteks tugas | Sapuan web gelombang ini **tidak menemukan jejak apa pun**: tidak ada posting, file, video, atau thread yang cocok | **Tak terverifikasi, kredibilitas rendah** — konsisten dengan penilaian awal; jangan diulang sebagai fakta |
| 14 | **4PDA / GSMHosting** | — | Pencarian terindeks tidak memunculkan thread unbrick P661N di kedua situs (GSMHosting praktis tanpa hasil P661N; 4PDA tanpa thread model ini yang terindeks) | **Hasil negatif** — tidak ada klaim untuk diverifikasi di sana |

### 3.2 Pola yang konsisten lintas sumber (keyakinan tinggi)

1. **Tidak ditemukan satu pun** kasus hardbrick P661N (Red State / mati total / BROM) yang **terbukti** pulih dengan jalur gratis (SP Flash Tool polos / mtkclient / MTK Bypass) — nol, dari XDA + Hovatek + YouTube + Facebook digabung.
2. Kegagalan gratis selalu berhenti di titik yang sama: DA ditolak / `STATUS_BROM_CMD_SEND_DA_FAIL (0xC0060003)` / tidak ada DA publik untuk Dimensity 6080 (isu mtkclient #1224 dirujuk di XDA).
3. Yang **terbukti** menuntaskan, semuanya berbayar atau fisik: **AMT** (XDA X6711; video P661N hang-logo/fastboot fix), **TSM** (FRP META, log P661N), **UAT Pro / UnlockTool** (flashing/IMEI, Martview), **servis server-auth** (peringatan Hovatek untuk build patch ≥2025), **chip-off UFS** (Alifa, bukti video unit hidup).
4. Jalur **gratis yang benar-benar terbukti di P661N hanya berlaku selama fastboot masih hidup dan bootloader unlocked**: full flash fastboot dua slot / AUP pola scatter (komunitas Telegram, gelombang sebelumnya) dan flash super Global via fastboot (Hovatek thread-49411). Begitu fastboot mati atau bootloader terkunci dalam keadaan korup, pintu gratis tertutup menurut semua bukti yang ada.
5. Kata "FREE" pada judul video/listing (Phoenix, HalabTech FRP) **tidak pernah** disertai bukti independen perangkat P661N hardbrick hidup kembali.

### 3.3 Catatan metode YouTube

Sapuan YouTube dilakukan dua jalur: (1) hasil pencarian web (judul/deskripsi/channel terindeks), dan (2) **yt-dlp langsung** (`ytsearch8:` per kueri, 27 Nov 2026) untuk kueri `itel p55 5g hard brick`, `p55 5g matot`, `p661n unbrick`, `itel p55 5g dead boot flash` — 32 video teratas diperiksa judul/channel/view-nya:

- `hard brick`: Gadget Lover (hard reset, 43 rb view), Jahid/JAVED (FRP), NC TECH (restart problem), Technobuzznet (unbrick MTK **generik**, bukan P661N) — tidak ada tutorial BROM P661N.
- `matot`: hasil Indonesia justru hardware — display, restart terus (Armada Phone Repair, 3,6 rb view), "Itel phone completely dead, brought back to life" (TEKNISI NDESO, 12 rb view — **generik Itel, bukan P55 5G**), Minang Flasher (P55 NFC mati total tercebur sungai = kerusakan air/hardware). Tidak ada flash software matot P661N.
- `p661n unbrick`: dua video AMT (Ck mobile care 5,4 rb view; BJ Software) — berbayar sesuai judul; Ahmadsoft "ARRIVAL UNBRICK" (jasa online); Al fatah aja "Flash ITEL P55 5G kondisi Restart terus" (3,1 rb view — kasus restart/soft-brick, bukan hardbrick BROM).
- `dead boot flash`: seluruhnya ISP pinout/UFI/EasyJTAG hardware (beberapa salah label "P611N"), tanpa demonstrasi software.

Kesimpulan yt-dlp **menguatkan** pencarian web: didominasi hard-reset, FRP, AMT berbayar, ISP hardware, dan promosi tool — **tidak ada** video tutorial BROM gratis P661N dengan demonstrasi unit mati → hidup. Transkrip tidak diunduh karena tidak ada kandidat klaim gratis spesifik yang lolos saringan judul untuk diperiksa lebih dalam; bila kelak muncul kandidat (ID video), verifikasi transkrip tetap wajib sebelum dikutip.

---

## 4. IMPLIKASI UNTUK APLIKASI AIO (ringkas)

- Peta kelas di atas menegaskan batas jujur aplikasi: kelas (c) bukan brick; (a)/(h) bisa dibantu **bila fastboot hidup**; (g) fastbootd saja = bantuan parsial (partisi logis); (d)/(f)/(i) tanpa fastboot = **di luar jangkauan terbukti** aplikasi mana pun yang gratis hari ini — jawaban terbukti pasar adalah AMT/servis/chip-off.
- ENG firmware **bukan** jalan pintas yang bisa dijanjikan: isi tak diketahui, dan tidak ada bukti ia membawa DA/preloader longgar.
- Setiap klaim "unbrick gratis" baru untuk P661N wajib melewati uji yang sama: bukti unit hidup + file yang dibagikan + reproduksi independen. Sampai itu ada, statusnya "tak terverifikasi".

## 5. SUMBER UTAMA

- HalabTech ENG P661N: https://support.halabtech.com/index.php?a=downloads&b=file&id=847520
- HiUnlock ENG P661N: https://support.hiunlock.com/index.php?a=downloads&b=file&id=16266
- HalabTech FRP P661N: https://support.halabtech.com/index.php?a=downloads&b=file&id=1010510
- Hovatek state warnings (Orange/Yellow/Red, dm-verity): https://www.hovatek.com/forum/thread-31664.html
- Hovatek DA request P661N / dm-verity corruption: https://www.hovatek.com/forum/thread-46669-post-241437.html
- Hovatek flashing stock ROM P55 5G (diskusi 2026, dua scatter, auth server): https://www.hovatek.com/forum/thread-49411.html
- Hovatek stock ROM P55 5G: https://www.hovatek.com/forum/thread-49811.html
- Hovatek revive dead MTK / preloader: https://www.hovatek.com/forum/thread-286-post-592.html
- Hovatek IMEI repair MTK: https://www.hovatek.com/forum/thread-116.html
- XDA relock → Red State, AMT fix (X6711) + kasus P661N Harold: https://xdaforums.com/t/it-is-my-phone-brick-after-relock-bootloader.4694239/post-89728233
- Martview IMEI repair P661N (Android Utility v168, UAT Pro): https://www.martview-forum.com/threads/tecno-p55-5g-p661n-imei-repair-successfully-done-by-android-utility-v168-00.6688.132280/
- GetDroidTips state warnings MTK: https://www.getdroidtips.com/orange-yellow-red-state-warnings-mediatek/
- ROMProvider P661N (pembagian jalur service-account vs fastboot): https://romprovider.com/firmware/itel/P661N/
- PHCorner P661N (UBL, vbmeta disable-verity, Needrom untuk stok): https://phcorner.org/threads/2196565/
- YouTube Phoenix "free" P661N: https://www.youtube.com/watch?v=udbR-kZXrAs
- YouTube AMT P661N: https://www.youtube.com/watch?v=30EEi376j24 dan https://www.youtube.com/watch?v=QzV53hDwYDY

*Catatan kejujuran: beberapa tanggal crawl mesin pencari menampilkan tahun 2026 (artefak indeks); tanggal yang dikutip di badan dokumen adalah tanggal yang tercantum pada halaman/thread itu sendiri bila tersedia. Kasus Alif dan protokol lock aman berasal dari riset komunitas Telegram proyek ini (gelombang sebelumnya), bukan web terbuka — ditandai sebagai demikian di tempatnya.*
