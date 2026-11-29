# RE — AndroidUtility PRO (AUP) v165 — Analisis Statis Penuh

Tanggal bedah: 27 Nov 2026. Metode: ekstrak + baca sebagai data/teks + disassembly spot-check (objdump). **Tidak ada biner/skrip dari paket ini yang dijalankan.** Tidak ada kode aplikasi AIO P661N yang diubah.

## Identitas berkas

| Berkas | Ukuran | SHA-256 |
|---|---|---|
| AndroidUtility.v165.zip (dari grup Telegram, pesan 24 Apr 2025, diteruskan dari PGYT PROJECT; password `mfdl`) | 282.438.889 | `4a7a7157ede51ac1295299c5d668419664499bb543b573c7b6b37490bc123b2b` |
| AndroidUtility.exe (biner utama) | 299.560.960 | `27a08bba147d0a0f926f4119eb15b387a5d0a4c2a7e9c7b2c40c01f38765b061` |

- Isi zip: 913 entri / 850 berkas terekstrak (±508 MB). Inventaris hash lengkap: `inventaris-sha256.txt` di folder kasus ini.
- **Zip ini adalah salinan folder instalasi bekas pakai sang pembuat**, bukan paket rilis bersih: ikut terbawa folder `Logs/` (log operasi asli Jan 2025), `NVBackups/` (termasuk backup IMEI sebuah Infinix X657B), `EXTCSD_BACKUP/`, `MTK_LK_BK/`, `XM_LK_BK/`, `SAMEMI/` (puluhan preloader/EMI Samsung), `KIRIN/` (boot image Huawei), dan dua dump preloader di root (`preloader_cereus.bin` = Redmi 6, sha `15dcce8c…`; `preloader_dura64.bin`, sha `18ccd4b7…`). Tidak ada satu pun berkas khusus P661N/Itel di luar biner utama.
- Biner utama: PE32 native **Qt/C++ (MinGW)**, 12 section, tanpa .NET. `.rdata` ±271 MB = gudang payload tertanam (Qt resources): biner lain, DA, preloader, payload eksploit.

### Biner tertanam yang berhasil diukir & diidentifikasi (offset di dalam exe)

| Offset | Ukuran | Identitas | SHA-256 (awal) |
|---|---|---|---|
| 0x27e3dc4 | 6.021.632 | **adb.exe** AOSP ("Android Debug Bridge version") | `405852e9…` |
| 0x956f9a1 | 1.849.856 | **fastboot.exe** AOSP (path debug `system/core/fastboot/fastboot.cpp`, "fastboot version %s-%s", build MinGW) | `bcd4ecaf…` |
| 0x2dc4c4a | 788.992 | Biner varian fastboot kedua (teks usage fastboot; header ukiran tidak sempurna) | `c919ffa7…` |
| 0x18d3521 / 0x191f308 | 59.392 ×2 | libusb0.dll x86 (libusb-win32) | `5810fad2…` |
| 0x18f7491 / 0x19365fd | 68.096 ×2 | libusb0.dll x64 | `70c9875b…` |
| 0x2dace46 | 97.792 | AdbWinApi.dll | — |
| 0x2fa9192 | 62.976 | AdbWinUsbApi.dll | — |
| 0x914b215 | 175.104 | libwinpthread (WinPthreadGC, MinGW-w64) | — |
| 0x98cb749 | 3.792.896 | MediaTek **WMMETA_DLL.dll** (META) | — |
| 0xb832e14 | 14.178.304 | MediaTek **META_DLL.dll** (META) | `338708bf…` |
| 0xc5b88a8 | 5.968.384 | Qualcomm **QMSL** DLL | — |

## Q1 — Mesin flash "Xiaomi → Flasher": fastboot.exe eksternal + parser milik AUP

**Vonis: CAMPURAN, dengan pembagian jelas — parser & daftar perintah = logika AUP sendiri; eksekusi = fastboot.exe terbundel yang diekstrak dan dijalankan sebagai proses eksternal.** Keyakinan: **tinggi** (bukti string + referensi kode + disassembly).

Bukti:

1. Saat start, AUP mengekstrak dari Qt resources ke **`C:\mf_adb\`**: `adb.exe`, `fastboot.exe`, `AdbWinApi.dll`, `AdbWinUsbApi.dll`, `libwinpthread-1.dll` (string resource `://android_res/fastboot.exe` dst. pada offset berkas 0x169e0e7–0x169e158; fungsi inisialisasi sumber daya di kode 0x118ab20 membangun path `C:\mf_adb\` + nama berkas; Qt QProcess terkonfirmasi dari string Qt di biner). Runner perintahnya memakai format `"%1 %2 %3"` + token `flash`/`FAILED` (0x169e1d2 dst.).
2. Parser firmware-nya bernama **`SAMPIT::ParseXMFBTFW`** (string tanda tangan fungsi persis: `static qbool SAMPIT::ParseXMFBTFW(qstr, QVector<xmfbt_entry>&, qfile&, qbool&, qbool)`, direferensikan kode 0x1118796). Ia menerima `*.txt *.bat *.gz *.tgz` dan membaca DUA format:
   - **flash_all.bat**: baris diawali token `fastboot %* ` (4 referensi kode: 0x1118bd7, 0x1118c19, 0x1119736, 0x111977c); kata kerja yang dikenali hanya **`flash`**, **`erase`**, **`set_active`**; path file dinormalkan terhadap `/images/`.
   - **Scatter MTK (.txt)**: membaca `partition_name:`, `file_name:`, `is_download:`, `linear_start_addr:`, `partition_size:`, `region:`, `type:` (referensi kode berurutan 0x111a3ec–0x111a7ec), dan memetakan `region:` ke konstanta `EMMC_BOOT1_BOOT2`, `UFS_LU0`, `EMMC_BOOT1`, `UFS_LU0_LU1`, `EMMC_USER`, `UFS_LU2` (0x111a89b–0x111ada4).
3. Pekerja eksekusinya (kode ±0x12af000–0x12afc00) membangun perintah persis:
   - `flash %0 %1` → `fastboot flash <partisi> <file>`
   - `erase %0` → `fastboot erase <partisi>` (log: `EraseByID [%0]...`)
   - `set_active %0` → `fastboot set_active <slot>` (log: `SetActiveSlot to [%0]...`)
   Urutan eksekusi = **urutan entri hasil parse** (urutan baris .bat / urutan blok scatter). Tidak ada string perintah lain di wilayah pekerja ini — tidak ada `reboot`, tidak ada `lock`, tidak ada `-w` yang disintesis AUP.
4. **Slot:** nama partisi dipakai **apa adanya** dari scatter/bat. Tidak ditemukan pembuatan sufiks `_a`/`_b`/`_ab` oleh AUP di jalur ini. Konsekuensi: cakupan slot sepenuhnya ditentukan isi scatter/bat yang dimuat.
5. **super:** tidak ada logika sparse/resparse/pemotongan milik AUP di jalur fastboot ini — berkas diserahkan utuh ke fastboot.exe, dan fastboot.exe AOSP-lah yang menangani sparse & batas `max-download-size`. (AUP punya kode sparse di modul lain — Huawei/Qualcomm — bukan di jalur ini.)
6. **preloader:** entri preloader dari scatter (region `EMMC_BOOT1_BOOT2`/`UFS_LU0`) masuk daftar sebagai entri biasa yang tampil di tabel UI (baris partisi bisa dicentang/dipilih file-nya — string `click to select local file`). **AUP tidak mengecualikan preloader secara otomatis**; keputusan "preloader tidak dicentang" murni tindakan user di UI — persis seperti instruksi grup. Bila dicentang, ia ter-flash lewat fastboot seperti partisi lain.
7. **vbmeta:** **tidak ada** penambahan flag `--disable-verity`/`--disable-verification` di mana pun dalam string aplikasi utama; vbmeta ter-flash apa adanya sesuai entri scatter/bat.
8. **Erase/format akhir:** hanya bila ada baris `erase` di bat / entri erase hasil parse. Tidak ada format userdata sintetis di akhir oleh pekerja fastboot ini.
9. AUP juga punya **implementasi protokol fastboot internal terpisah** (kelas `mFastboot`, string `FBCMD::`, `execute_cmd::flash`, `download:%0`, `getvar:%1` via AdbWinApi) — dipakai jalur lain (Huawei/HiSilicon `write_fastboot_partition:ALL:` dan operasi generik), **bukan** jalur Xiaomi Flasher di atas.

## Q2 — Klaim grup "AUP cuma membersihkan slot A"

**Vonis: pada dasarnya BENAR sebagai akibat mekanisme, tapi redaksinya menyesatkan.** Keyakinan: **tinggi** untuk mekanismenya, **sedang** untuk penerapannya ke paket P661N spesifik (isi scatter paket stok tidak kubedah dalam tugas ini).

- AUP tidak punya konsep "membersihkan slot": ia mengeksekusi persis daftar entri dari scatter/bat, nama partisi verbatim, tanpa ekspansi slot.
- Scatter stok MTK A/B umumnya mendaftar partisi boot-critical hanya untuk slot aktif (`_a`) ditambah satu baris `set_active a` — maka hasil akhirnya memang hanya slot A yang terisi stok; **slot B tidak disentuh sama sekali** (bukan "dibersihkan", melainkan diabaikan).
- Risiko nyatanya untuk Lock BL: slot B masih berisi image lama (bisa non-stok/patched). Bila suatu saat perangkat berpindah slot aktif (gagal boot beruntun, OTA), ia bisa boot dari slot B yang tidak bersih → red state. Inilah yang membuat aturan grup "lock hanya sesudah full flash + boot test + slot A" masuk akal, dan mengapa desain AIO kita (flash kedua slot) lebih aman daripada metode AUP.

## Q3 — Mekanisme auto-lock bootloader

**Vonis: di dalam jalur flash AUP v165 TIDAK ADA auto-lock.** Keyakinan: **tinggi**.

- Satu-satunya kemunculan `flashing lock` di kode aplikasi utama adalah di modul **Samsung UniSoC** (`unisoc\SamUniSoC.cpp`, string pada 0x16d1404–0x16d1462: "===== Please press volume down to confirm =====", `oem unlock`, `reboot`, `flashing lock`) — rutinitas unlock/relock khusus Samsung A03x, bukan langkah pasca-flash dan bukan untuk MTK/Itel. `flashing unlock` di aplikasi utama juga hanya muncul di wilayah resource Samsung A03s (MTK).
- Pekerja Xiaomi/fastboot flasher (Q1) tidak mereferensikan perintah lock apa pun; parser-nya bahkan tidak mengenali kata kerja `flashing`.
- String `execute <fastboot flashing lock_bootloader> ...` memang ada di dalam exe, tetapi berada di wilayah biner tertanam pihak ketiga (perpustakaan MediaTek/META pada offset ±0xe86…), bukan di kode AUP dan bukan di jalur flasher.
- **Rekonstruksi perbedaan Rabbids vs Alif (inferensi, keyakinan sedang):** karena tool-nya tidak mengunci apa pun, lock yang berhasil (Rabbids) dan lock yang membrick (Alif) sama-sama berasal dari tindakan `flashing lock` di luar langkah flash AUP (manual/terpisah). Bedanya bukan di tool, melainkan di **kondisi perangkat saat dikunci**: kunci aman = semua partisi kedua slot stok + boot test lolos + slot aktif A; kunci brick = masih ada partisi/slot non-stok (kemungkinan besar slot B warisan, lihat Q2, atau vbmeta hasil patch) sehingga verifikasi gagal → fastboot loop tak bisa unlock lagi. Ini konsisten penuh dengan temuan grup sebelumnya (panduan Your My) dan membenarkan gerbang-gate wizard Lock BL kita.

## Q4 — Auth/DA: AUP membawa arsenal BROM sendiri (bukan murni fastboot)

**Vonis: AUP BUKAN tool fastboot murni — ia membawa DA + payload bypass BROM generik MTK, termasuk entri MT6833.** Keyakinan: **tinggi** untuk keberadaan; **rendah** untuk keberhasilannya di P661N (lihat catatan).

Inventaris relevan di dalam exe:
- Resource DA: `://android_res/MTK_DA_V5.bin`, `://android_res/da_x_v5.bin`, `://android_res/MTK_AllInOne_DA.bin` (varian Samsung A037F), DA khusus per-model (Samsung MTK, OPPO MT6771, Vivo), dan **tiga payload DA v6 bertanggal build 2024-08-07, 2024-09-05, 2024-10-08** (string `MTK_DA_v6_...` pada offset 0x1148056c, 0x115de444, 0x1168f00c — konteks resource `v6_res` untuk Samsung A245F/A156U).
- Berkas auth: hanya `auth_sv5.auth` untuk Samsung A245F/A156U (`://v6_res/..._auth_sv5.auth`). **Tidak ada auth file untuk Transsion/Itel.**
- **Tabel payload eksploit BROM gaya mtkclient (bkerler) tertanam utuh**, termasuk entri bernama `MT6833` dengan payload ARM + struktur konfigurasi (string hex raksasa pada 0x16aeb00; teks di dalam payload: "Entered brom patcher / Copyright k47z0z/bkerler 2021 / R:USB S:ACK W:Handshake F:Handshake"). MT6833 juga muncul di tabel codename AUP ("Palmer") dan peta `MTK_BLOADER_INFO`.
- Log asli pembuat yang terbawa di zip membuktikan alur ini hidup: sesi MT6768 — `BRom::SEC:{0xe7}[SBC:ON:SLA:ON:DAA:ON]` → "===== Bypass Authentication =====" → SEC menjadi OFF → DA1/DA2 naik → operasi lanjut. Jadi bypass-nya adalah metode payload mtkclient klasik (patch flag keamanan via BROM), bukan DA bertandatangan Transsion.
- **Catatan keras untuk P661N:** riset gelombang 1–3 sudah membuktikan DA publik gagal DAA di P661N dan tidak ada DA khusus P661N di paket ini. Payload MT6833 ada ≠ lolos di unit P661N (konfigurasi SLA/DAA Transsion + kebutuhan DA signed tetap temboknya). AUP tidak mengubah vonis itu; ia hanya membuktikan dari mana kepercayaan diri grup berasal (tool yang sama berhasil di banyak MTK lain).

## Q5 — Jaringan / telemetri / lisensi

Endpoint yang ditemukan di string aplikasi utama (bukan milik biner tertanam):

| Endpoint | Dugaan fungsi | Keyakinan |
|---|---|---|
| `https://www.mfdl.io` + `https://www.facebook.com/mfdl.io/` | Tautan situs/komunitas pembuat (mfdl = Mofadal) | Tinggi (tautan UI) |
| `https://tools.aimylogic.com/api/now?` | API waktu (cek jam server — lazim untuk validasi masa berlaku/kunci waktu) | Sedang (endpoint nyata; pemicu persisnya tidak dibedah) |
| `https://androidangel.com/api/sprd-blu` | API token unlock bootloader UniSoC (server-side signing) | Tinggi (konteks modul SPRD) |
| `https://i.mi.com/support/anonymous/status?id=` | Cek status akun Mi (modul Xiaomi) | Tinggi |
| `https://support.halabtech.com/index.php?a=downloads&b=folder&id=100700` | Tautan folder unduhan HalabTech | Sedang |

- **Tidak ditemukan** mekanisme aktivasi/lisensi/HWID untuk fungsi inti di string aplikasi utama; v165 beredar sebagai build gratis. Satu string "SmartCard is not activated or expired.!" (0x16a8da8) berada di wilayah komponen eMMC/UFS tertanam dan tidak terbukti terkait lisensi AUP sendiri.
- **Tidak ditemukan** telemetri pengiriman data perangkat ke server pembuat di jalur yang diperiksa; panggilan keluar yang teridentifikasi bersifat fungsional per-modul (token SPRD, status Mi, cek waktu). Ini vonis "tidak ditemukan dalam string statis", bukan jaminan perilaku runtime.
- Berbeda dengan VendoraTools (yang terbukti mengirim telemetri ke Bot Telegram), AUP bersih dari pola semacam itu pada bukti statis yang ada.

## Q6 — Komponen lain yang menyentuh MT6833/fastboot

- Modul MTK BROM/META penuh: handshake BROM, bypass auth (Q4), META via META_DLL/WMMETA_DLL tertanam, operasi RPMB/NV/EMI — semua generik MTK, MT6833 terdaftar di tabel-tabelnya.
- Fungsi khusus per-model yang memakai fastboot: unlock/relock Xiaomi 11T (agate), Redmi Note 11/12 Pro (pissarro/evergo/ruby) dengan preloader tertanam per-model di `android_res` — pola "relock aman" mereka terikat preloader/firmware model itu sendiri, tidak bisa dipindahkan ke P661N.
- Modul Samsung (Odin internal + PIT, `SAMPIT` — parser Q1 tinggal di namespace ini), Huawei (rescue/fastboot internal + UPDATE.APP), Qualcomm (QMSL, rawprogram XML, firehose), UniSoC (PAC + API token di Q5), LG KDZ. Tidak satu pun menambah jalur rescue khusus P661N di luar Q1+Q4.

## Vonis akhir — serap / jangan untuk AIO P661N

**Yang dikonfirmasi untuk v0.25 (Full Flash Scatter):**
1. Model AUP = parse scatter → daftar entri verbatim → eksekusi berurutan `flash/erase/set_active`. Desain kita yang mereplikasi pola ini (dengan dry-run plan) setara secara mekanisme — **dan lebih aman** di tiga titik yang terbukti lemah di AUP: (a) AUP tidak mengecualikan preloader otomatis (kita: terkunci mati), (b) AUP tidak menyentuh slot B (kita: kedua slot), (c) AUP tidak memverifikasi apa pun sebelum lock karena memang tidak punya langkah lock (wizard Lock BL kita dengan 4 gerbangnya tetap desain yang benar — bedah ini membuktikan tidak ada "mekanisme lock pintar AUP" yang perlu ditiru).
2. Klaim grup "AUP cuma slot A" — benar secara efek, dan akar risikonya (slot B kotor saat lock) kini terbukti mekanistis, bukan mitos.

**Yang berbahaya / jangan ditiru:**
1. Preloader sebagai entri bebas-centang: satu kelalaian klik = hardbrick. Desain kita (terkunci) sudah benar.
2. Ketergantungan pada payload bypass BROM generik untuk klaim rescue: di P661N jalur itu belum terbukti dan bukti luar (gelombang 1–3) menentangnya; gerbang Uji BROM Baca-Saja tetap syarat sebelum klaim apa pun.
3. Paket distribusi AUP membocorkan data pribadi pembuatnya sendiri (log berisi identitas perangkat, backup IMEI orang lain) — pengingat kebersihan rilis untuk paket kita: jangan pernah mendistribusikan folder kerja bekas pakai.

**Sisa yang tidak bisa diputus statis:** perilaku runtime panggilan `aimylogic.com/api/now` (kapan persis dipanggil), dan keberhasilan payload MT6833 di unit P661N nyata — keduanya hanya bisa dijawab uji perangkat, sesuai gerbang yang sudah berlaku.
