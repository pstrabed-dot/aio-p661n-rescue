# Gelombang 5 — Bagian A: Cara Masuk BROM + Test Point Itel P55 5G (P661N, MT6833)

Tanggal riset: 27 Nov 2026 (WIB) — baca-saja, semua klaim ber-URL. Klaim tanpa sumber primer diberi label jujur.
Konteks yang TIDAK diulang sebagai temuan baru: Vol Up+Down sambil colok GAGAL 2× di unit user (boot normal); UMT UltimateMTK2 v1.5 menulis "Force BROM may not work on new security, use Test Point instead" untuk MT6833.

Skala penilaian: **Terbukti di P661N** / **Terbukti di MT6833 lain** / **Klaim tanpa bukti (untuk P661N)** / **Mati-dibuktikan (di konteks yang diuji)**.

> Koreksi cakupan saudara: Tecno Spark 20 Pro+ (4G) = Helio G99 (MT6789), BUKAN MT6833 — yang MT6833 adalah Tecno Spark 20 Pro **5G** (Dimensity 6080). Infinix Note 40 (dasar) = Helio G99, bukan MT6833. Keduanya dikeluarkan dari bukti saudara MT6833. Saudara MT6833 Transsion yang sah dipakai di bawah: Tecno Pova 5 Pro (LH8n), Tecno Camon 20 Pro 5G (CK8n), Tecno Spark 10 5G (KI8), Tecno Spark 20 Pro 5G, Infinix Note 30 5G (X6711), Infinix Hot 30 5G (X6832), Infinix GT 10 Pro (X6739).

---

## 1. METODE MASUK BROM — terurut peluang untuk P661N

### #1 — Hapus / korupkan preloader → BROM jatuh sendiri (mekanisme di balik klaim AMT) — PELUANG TERTINGGI, tapi destruktif
- **Mekanisme (terkonfirmasi generik, dua sumber independen):** Boot ROM selalu jalan pertama; ia masuk mode dengar USB (BROM, VID:PID `0E8D:0003`) bila preloader **tidak ditemukan / gagal validasi**, selain bila tombol hardware terdeteksi atau baterai absen. Jadi "hapus preloader" BUKAN menulis preloader dummy — ia mengosongkan/merusak partisi preloader sehingga BROM tidak punya yang bisa dilompat, lalu berhenti mendengarkan di USB. Pemulihan = flash ulang preloader backup dari BROM itu sendiri.
  - Sumber mekanisme: https://deepwiki.com/arzam16/empty-sixty-five/5.5-entering-brom-mode — "Method 1: Corrupting the Preloader — This is the most reliable method that works on all MediaTek devices. When the Boot ROM cannot find or validate the Preloader, it enters listening mode on USB." Tekniknya: `dd` dari Android root, Write Memory SP Flash Tool, atau tulis via mtkclient. Peringatannya sendiri: wajib backup penuh dulu.
  - Sumber Transsion-spesifik: https://www.hovatek.com/forum/thread-49725.html — anggota Hovatek (28-05-2026): *"if u have unlock bootloader u can erase preloader with that u can be able to use brom mode and spflash and bypass utility"* (konteks: Transsion patch 2025+, AMT pun butuh 5 kredit + server online).
- **Relevansi P661N:** unit user bootloader-unlocked + root (KernelSU Next) → jalur hapus preloader secara teknis TERBUKA dari dalam Android (`dd`/fastboot erase) tanpa perlu tombol/PC. Inilah satu-satunya metode yang tidak bergantung pada boot key yang sudah terbukti gagal.
- **Penilaian: Terbukti di MT6833 lain / mekanisme generik terbukti; BELUM terbukti di P661N.** Keyakinan masuk BROM-nya tinggi (±80% — ini perilaku Boot ROM, bukan exploit), TAPI gerbang berikutnya belum lolos: BROM P661N tetap menuntut DA/auth — lihat Hovatek P661N di #4 yang mentok `STATUS_BROM_SEND_DA_FAIL (0xC0060003)`. Masuk BROM ≠ bisa flash. **Jangan eksekusi sebelum backup preloader + DA lolos uji baca-saja.**
- Catatan AMT: tidak ditemukan dokumentasi publik AMT yang menjelaskan mekanismenya langkah-demi-langkah; penjelasan "hapus preloader → BROM" di atas adalah koroborasi independen dari Hovatek + DeepWiki, bukan bocoran AMT. Klaim detail internal AMT = **tak-terverifikasi**.

### #2 — Vol Down SAJA (atau Vol Down + Power), tahan lalu colok — satu-satunya combo dengan laporan orang P661N beneran
- Sumber P661N langsung: https://www.hovatek.com/forum/thread-46669-post-241437.html — pemilik iTel P55 5G (P661, MT6833), bootloop dm-verity: *"I use Volume down + Power / Volume down only to access BROM. It shows 'Preloader x' in COM4… The SPFlash Tool detect it for a second"* lalu error `0xC0060003 STATUS_BROM_SEND_DA_FAIL`.
- Sumber panduan flash P661N lain yang searah: https://www.filefirmware.com/file/itel-p55-5g-p661n-34157 — langkah 6: *"power the phone off, then connect it (hold Volume Up or Down if it is not detected)"* — tunggal, bukan keduanya.
- **Interpretasi jujur:** yang terdeteksi pemilik itu adalah **Preloader** (`0E8D:2000`), bukan BROM murni (`0E8D:0003`) — ia sendiri ragu ("I think it should accessing BROM"). Tapi untuk alur AIO/mtkclient, deteksi preloader sesaat itulah bahan mentah jalur crash (#4) dan jalur PL-exploit UMT/Infinity. Di unit user, varian ini **belum pernah dicoba terpisah dari combo dua-tombol** — beda penting: press-then-colok dengan Vol Down saja, tool sudah dalam keadaan menunggu.
- **Penilaian: Terbukti di P661N — untuk mencapai Preloader, BUKAN BROM. Klaim tanpa bukti untuk BROM murni.** Murah dicoba, risiko nol.

### #3 — Vol Up+Down, press-then-colok (boot key "resmi" P661N) — terdokumentasi, tapi mati di unit user
- Sumber P661N: https://romprovider.com/itel-power-55-p661n-firmware-flash-file-stock-rom/ — *"turn Phone OFF, Now together Press Volume up + down key & Insert USB, Once Phone detected Immediate Release key"*.
- Sumber kedua: https://repairmymobile.co/page/148/?s=sp+flash+tool — listing flash file P661N: *"Boot Key: Volume UP + Down"*; *"Switch off your Mobile and Connect it to PC by pressing Volume down and Volume up key."*
- Sumber generik MTK: https://droidwin.com/how-to-boot-any-mediatek-device-to-brom-mode/ (Method 1 = combo ini) dan hint bawaan mtkclient yang dikutip di thread Pova: *"For brom mode, press and hold vol up, vol dwn, or all hw buttons and connect usb."* (https://www.hovatek.com/forum/thread-47392.html)
- **Penilaian: Mati-dibuktikan DI UNIT USER lewat OTG 2 HP (2× boot normal).** Belum mati di PC Windows dengan tool yang sudah menahan port (SP Flash Tool/UMT dalam status Download-menunggu) — konteks penangkapnya beda: di PC, preloader/BROM yang muncul sesaat ditahan tool; di OTG-AIO, jendela deteksinya bisa lewat sebelum handshake. Jadi vonis presisi: *combo-nya sah menurut dua panduan P661N, implementasi tangkapnya yang belum terbukti — bukan combo-nya yang bohong.*

### #4 — Crash preloader → BROM via software (mtkclient `payload`/`crash`, MTK Utility/AUP "Crash Preloader", UMT/Infinity PL Exploit)
- Bukti MT6833 Transsion (Pova 5 Pro): https://www.hovatek.com/forum/thread-47392.html — log mtkclient asli di MT6833: *"We're not in bootrom, trying to crash da…"* → *"upload_data failed with error: DAA_SIG_VERIFY_FAILED (0x7024)"*. Hovatek menyarankan *"Try force BROM using Android Utility PRO (AUP)"* — pengguna menjawab sudah force BROM via AUP, tetap mentok (di kasusnya flash SWD stuck 0%).
- Bukti negatif kedua (Note 30 5G X6711, MT6833): https://xdaforums.com/t/bricked-infinix-note-30-5g-after-flashing-twrp-and-gsi-cant-install-mtk-drivers.4718286/ — *"If your device was updated after 2023 then it's transsion patched device… Brom mode lock… your device stuck at preloader mode! MTK Client exploitation method fails… even crashing the preloader to brom didn't work."*
- Bukti P661N: thread Hovatek yang sama dengan #2 — admin menyarankan *"Use MTK Utility to crash preloader to BROM"*; pemilik mencoba: *"it always show USB not recognized and BROM Error still occur. changing cable data and move to other USB port can't fix this."* Tidak ada laporan sukses lanjutan (thread ditanya ulang Feb 2026, tanpa jawaban sukses).
- Jalur saudara yang masih hidup di level chipset: UMT v1.5 "Infinix/Itel/Tecno V4 (2024) Preloader Exploit" mendukung MT6833 + daftar model (GT 10 Pro, Note 30 5G, Camon 20 Pro 5G, Spark 10 5G…) — **P661N tidak ada di daftar model yang disebut**; Infinity CM2MT2 v2.44 mengklaim Infinix/Tecno MT6833 "without test-point/disassembly" via fitur BROM On|Off (https://infinity-box.com/news/?r=4309); UMT v0.7 PL Exploit: *"Connect device in preloader mode (without pressing any key)"* untuk MT6833 Infinix/Tecno/iTel (https://www.gem-flash.com/vb/printthread.php?s=f1d285087e10573d889454c21f782858&t=886607&pp=10&page=1). Semua ini tool berbayar/dongle, dan polanya sama: masuk lewat **preloader**, bukan BROM tombol.
- Panduan metode generik: https://www.hovatek.com/blog/how-to-force-a-mediatek-device-into-brom-mode/comment-page-1/ — Method 1: sengaja buat SP Flash Tool gagal saat device tersambung di preloader sambil tahan combo → device nyangkut sebagai MediaTek USB Port; Method 2: MTKClient / Android Utility PRO crash preloader. Penutupnya: *"Some require Test Points to get them into BROM."*
- **Penilaian: Klaim tanpa bukti untuk P661N; di MT6833 Transsion 2023+ ada bukti GAGAL (DAA_SIG_VERIFY_FAILED) untuk varian mtkclient bebas.** Varian dongle berbayar = tak-terverifikasi untuk P661N (tidak ada log P661N yang bisa dibuka).

### #5 — Colok TANPA tombol apa pun (preloader murni) + tool menunggu — pintu masuk resmi jalur PL-exploit
- Sumber: hint mtkclient di https://www.hovatek.com/forum/thread-47392.html — *"For preloader mode, don't press any hw button and connect usb."* XDA (mtkclient, tombol rusak): *"Power off the phone completely, then connect USB. It will enter preloader mode but mtkclient will automatically crash it into BROM"* — https://xdaforums.com/t/how-to-use-mtkclient-with-a-broken-volume-down-button.4694617/post-89727704 (generik MTK, bukan Transsion).
- **Penilaian: Terbukti di MT6833 lain sebagai PRELOADER** (log Pova di atas memang mulai dari preloader tanpa klaim tombol); nilai BROM-nya bergantung penuh pada #4 yang sedang sekarat di patch Transsion baru. Untuk AIO: ini mode deteksi paling stabil untuk *uji baca-saja* (handshake preloader), bukan untuk BROM.

### #6 — Putus baterai via konektor (bongkar), lalu colok USB tanpa baterai
- Sumber generik: https://deepwiki.com/arzam16/empty-sixty-five/5.5-entering-brom-mode — Method 3 "Battery Removal" + diagram boot: BROM masuk dengar bila *"missing battery"*; prosedur: matikan → lepas baterai → colok USB → device *mungkin* enumerate di BROM. Batasnya diakui sendiri: tidak universal, sebagian device butuh baterai untuk boot apa pun.
- Untuk P661N: baterai tidak bisa dilepas tanpa bongkar (non-removable, 5000 mAh); yang setara adalah lepas konektor baterai di board. **Tidak ada satu pun laporan P661N/MT6833-Transsion yang menguji ini.**
- **Penilaian: Klaim tanpa bukti (untuk P661N).** Masuk akal secara prinsip Boot ROM, nol bukti perangkat. Biaya: bongkar HP satu-satunya user — jangan jadikan langkah awal.

### #7 — Semua tombol sekaligus (Vol Up + Vol Down + Power)
- Sumber: Hovatek force-BROM guide (daftar combo yang patut dicoba: kedua volume; kedua volume + power; Vol Down saja) https://www.hovatek.com/blog/how-to-force-a-mediatek-device-into-brom-mode/comment-page-1/ dan hint mtkclient *"or all hw buttons"*.
- **Penilaian: Klaim tanpa bukti untuk P661N** (tidak ada laporan perangkat apa pun di riset ini yang sukses khusus dengan varian +Power di MT6833). Risiko nol untuk dicoba bersama #2 dalam satu sesi uji.

### #8 — Urutan dari fastboot / reboot software (`adb reboot …`, `fastboot oem …`, Meta-mode reboot, `adb reboot edl`)
- Yang ditemukan: ringkasan README mtkclient menyebut pada *sebagian* device preloader yang nonaktif bisa diaktifkan lagi dengan `adb reboot edl` (https://hysenlabs.com/projects/bkerler-mtkclient) — itu menghidupkan **preloader**, bukan perintah masuk BROM, dan bukan laporan Transsion.
- **Tidak ditemukan:** perintah `adb reboot brom`, `fastboot oem brom`, atau reboot-dari-Meta-mode yang dilaporkan bekerja di MTK Transsion mana pun. Meta mode di MTK adalah mode modem/diagnostik yang dicapai dari preloader/DA, bukan pintu ke BROM.
- **Penilaian: Klaim tanpa bukti — arah ini kosong di literatur.** Jangan bangun fitur AIO di atasnya.

### #9 — Kabel khusus MTK ("BROM cable" / deep-flash cable / boot-key cable)
- Sumber: https://androidmobiles.org/ultimate-guide-how-to-trigger-mediatek-brom-mode-bypass-sla-da-for-bootrom-access/ — *"Some devices might require a 'BROM cable,' which is a USB cable modified to short specific data lines or introduce resistance. These are less common for modern devices but can be found for older models."*
- Konteks EDL-cable (Qualcomm) yang sering dicampur: XDA https://xdaforums.com/t/how-to-enter-into-brom-mode.4462757/ — *"You might be able to use an EDL USB cable (although I've never had any success)."*
- **Tidak ada padanan EDL-cable yang terstandar untuk MTK**, dan nol laporan kabel modifikasi bekerja di Transsion/MT6833. Mekanisme MTK boot-key ada di tombol/board (KCOL), bukan di resistor ID pin USB-C seperti EDL cable Qualcomm lama.
- **Penilaian: Klaim tanpa bukti; untuk P661N anggap mati sampai ada laporan bernama.** Jangan beli.

### #10 — Baterai habis total (deep discharge) lalu colok
- **Tidak ditemukan satu pun sumber** (EN/ID, forum GSM, Hovatek, XDA) yang melaporkan deep discharge sebagai metode masuk BROM di MTK/Transsion. Ini berbeda dari #6: BROM mendengar bila baterai *absen secara elektrik saat power-on*; baterai kosong yang masih tersambung tetap terdeteksi PMIC dan perangkat cenderung masuk charging mode / preloader charging, bukan BROM.
- **Penilaian: Tak-terverifikasi — nol bukti, jangan dikutip sebagai metode.** (Dicatat karena diminta dicari; hasil pencariannya kosong.)

### #11 — Hard-brick otomatis jatuh ke BROM
- Sumber generik: https://droidwin.com/how-to-boot-any-mediatek-device-to-brom-mode/ — Method 4: device hard-bricked *"in most cases, it will automatically fall back to the BROM Mode."* Ini konsisten dengan mekanisme #1 (preloader tidak bisa jalan → BROM mendengar).
- **Penilaian: Terbukti sebagai prinsip generik; untuk P661N ini adalah *konsekuensi* dari #1, bukan metode mandiri yang aman dicari.**

### Ringkasan urutan coba yang disarankan (tanpa bongkar dulu)
1. Sesi uji tombol sistematis dengan tool PC yang *sudah menunggu*: Vol Down saja → Vol Up saja → Vol Up+Down+Power → tanpa tombol (preloader). Bedakan di log: `0E8D:2000` (preloader) vs `0E8D:0003` (BROM).
2. Bila hanya preloader yang pernah muncul: terima bahwa pintu BROM P661N kemungkinan besar adalah #1 (hapus preloader dari dalam Android root/BL-unlock) — dengan gerbang backup + DA baca-saja SEBELUM eksekusi.
3. Dongle berbayar (UMT V4 PL Exploit / Infinity BROM On|Off) mengklaim MT6833 tanpa TP, tapi P661N tak terdaftar dan tak ada log publik — perlakukan sebagai klaim vendor.

---

## 2. TEST POINT — hasil perburuan keras

### Vonis utama: TIDAK DITEMUKAN. Tidak ada foto/diagram test point P661N (nama pad, posisi, atau label KCOL0) di sumber publik mana pun yang diperiksa gelombang ini — menguatkan hasil gelombang sebelumnya, sekarang dengan jalur skematik berbayar teridentifikasi (lihat 2.3).

### 2.1 FCC — jalur mati untuk model ini (dengan alasan)
- Grantee itel di FCC adalah **ITEL MOBILE LIMITED**, awalan FCC ID `2AJMN-` (contoh terverifikasi dari hasil cari: `2AJMN-S661LP`, `2AJMN-C681LN` di fccid.io).
- Pencarian `P661N` / P55 5G di fccid.io dan FCC OET **tidak menghasilkan grant apa pun** — hasil "P55" di fccid.io adalah kamera keamanan pihak lain (`2BQD5-P55`). Penjelasan paling masuk akal: P661N dipasarkan di India/Indonesia (sertifikasi BIS/TKDN-SDPPI), bukan AS, sehingga **tidak ada Internal Photos FCC untuk dibuka**. Jalur FCC = mati untuk P661N, bukan "belum ketemu ID-nya".
  - https://fccid.io/2BQD5P55/Internal-Photos/Internal-Photos-8819981 (bukan HP itel — jebakan nama)
  - https://fccid.io/2AJMNC681LN (contoh pola grantee itel, model lain)

### 2.2 Database test point publik — eksplisit kosong untuk saudara MT6833
- GsmMeta, Tecno Pova 5 Pro (MT6833): *"Testpoint / BootKey — No testpoint information available for this device."* https://gsmmeta.com/devices/tecno-pova-5-pro
- GsmMeta, Infinix Note 30 5G X6711 (MT6833): kalimat identik, tidak ada info test point. https://gsmmeta.com/devices/infinix-note-30-5g
- XDA, Note 30 5G hard-brick: penulisnya berburu test point dan menyimpulkan *"I tried to search for test points to flash! … No guides for this on entire internet."* https://xdaforums.com/t/bricked-infinix-note-30-5g-after-flashing-twrp-and-gsi-cant-install-mtk-drivers.4718286/
- Pencarian forum (gsmhosting/martview/gsmforum) untuk "P661N test point" / "itel p55 5g test point" / "KCOL0" + MT6833: **nol thread berisi titik bernama**. Thread Martview P661N yang ada hanya soal IMEI repair via Android Utility (https://www.martview-forum.com/threads/tecno-p55-5g-p661n-imei-repair-successfully-done-by-android-utility-v168-00-6688.132280/page-2), tanpa TP.

### 2.3 Skematik / bitmap — ADA untuk P661N, tapi berbayar dan belum membuktikan label BROM TP
Ini temuan baru gelombang ini:
- **Borneo Schematics** menambahkan **"ITEL P55 5G (P661N) MAIN BITMAP"** pada update 18 Okt 2026, dan data tegangan IC P661N pada 11 Jun 2026:
  - https://www.borneoschematics.org/daily-updates/borneo-schematics-daily-update-october-18-2026
  - https://s7off.com/en/blog/borneo-schematics-daily-update-june-11-2026
  - Bitmap Borneo menampilkan foto board dua sisi + nilai komponen; apakah pad KCOL0/TP_BOOT terlabel di dalamnya **tidak bisa diverifikasi tanpa lisensi berbayar** — labeli **tak-terverifikasi**, tapi ini satu-satunya dokumen board-level P661N yang terbukti ADA.
- **Orion Schematics** memasarkan guideline Itel P55 5G (17 Okt 2025) dengan overlay jalur berwarna di foto motherboard (LCD, volume, kamera, audio, SIM, PMIC, chipset MediaTek):
  - https://www.facebook.com/estechschematicsofficials/posts/pfbid0WQC5cDnNveCT8bMbrFiqoA9xzd97AK6iUDHFtzV5KPTN9yqgZtFJbTkvLTTVouFwl
  - ⚠️ Jebakan: postingan Orion "ITEL P55" Feb 2025 (https://www.facebook.com/estechschematicsofficials/posts/pfbid08zh5KXbX4R8YSwpPw3ZjZTFrAPi2gvync8Ja6UWGjfB2W9i428AJC3RVh5LAee3fl) menampilkan SoC **UNISOC UMS9230** — itu P55 **4G (A666LN)**, BUKAN P661N. Jangan pakai foto board itu untuk P661N.

### 2.4 Foto board P661N yang bisa dibuka (titik belum teridentifikasi)
- Teardown/repair Facebook "Wen Dell" (31 Des 2025): 3 foto close-up interior P661N — mainboard dekat konektor baterai, shielding tembaga, pad kontak, komponen bertanda "L6" — lalu foto HP menyala terkonfirmasi P661N. Ini foto board P661N asli yang paling jelas terindeks: https://www.facebook.com/aims22/posts/pfbid0f2w98DMNCqqxB1k8bTC5nwfLQvfRzey9cBo4bT7DuZ5aHdiauhaeJCYtcCejszR1l
- Video bongkar P55 5G (baterai/back glass) memperlihatkan mainboard hijau + shielding tembaga, resolusi tidak cukup untuk membaca pad TP:
  - https://www.facebook.com/reel/3466822706818153/ (baterai dibuka, board terlihat)
  - https://www.facebook.com/reel/4526485464262989/ (back glass dibuka)
- Listing mainboard: https://mobileandaccessories.shop/product/itel-p55-5g-unlocked-motherboard-mainboard-new/ — **foto produknya generik/stok** (bukan foto board P661N; URL gambarnya foto sparepart campuran iPhone/Samsung/dll). Nilai listing ini untuk foto board = nol. Harga mainboard resmi (bukan foto): Carlcare via https://itel-parts.trackit.co.in/india/mobile/p55-5gp661n (Mainboard 128+6 ₹4.117–4.248).
- AliExpress: tidak ditemukan listing mainboard P661N dengan foto board asli pada pencarian ini (hasilnya LCD/CC-board saja).

### 2.5 Kandidat dari saudara / chipset lain — konsepnya sah, posisinya TIDAK bisa dipindah
- **Oppo A79 5G (CPH2557) & A59 5G — MT6833 (bukan Transsion):** foto test point beranotasi beredar dari AMT Tool: pad kecil di dekat SoC MT6833V dilabeli "Test Point", di-short ke GND. Satu komentar melaporkan titik A79 itu *tidak* berhasil FRP di unitnya — bukti pun campur.
  - https://www.facebook.com/androidmultitoolss/posts/pfbid02kS9W71PjVkVWY9yoMM4JyDCP5Y2K6bRGzgEt1gMd2LBdjk4F3fNHoGP4PbuK1RBCl
  - https://www.instagram.com/p/DcI7t7fgFXw/ (A59 5G: kabel TP tersolder di board MT6833V → log UMT BROM exploit sukses, FRP OK)
- **Passware test-point gallery (forensik, MT6833):** bagian MT6833-nya hanya berisi Samsung Galaxy A13 5G / A14 5G / A22 5G; metodenya: bila combo gagal, tahan kontak **DAT0 atau CLK** (jalur storage) saat colok — yaitu menahan storage agar BROM menyerah menunggu preloader, BUKAN pad KCOL0 khusus. https://support.passware.com/hc/en-us/articles/7121135326999-MediaTek-test-point-gallery
- **Aturan pakai TP dari UMT** (berlaku umum, penting bila suatu hari titik P661N ketemu): *"Make sure to leave TP as soon as BROM detected. Make sure TP is not left shorted with GND to avoid Flash Detection issue."* https://www.tuserhp.com/2026/03/umtpro-ultimatemtk.html
- **Keyakinan transfer:** posisi pad TP adalah properti *layout board per model*, bukan properti SoC. Foto Oppo/Samsung MT6833 membuktikan MT6833 *punya* mekanisme TP-ke-GND, tetapi **tidak memberi koordinat apa pun untuk board P661N**. Kandidat P661N = tidak ada. Satu-satunya jalan jujur menuju titik P661N: (a) bitmap Borneo P661N (berbayar, belum terverifikasi isinya), atau (b) identifikasi manual dari foto board resolusi tinggi + skematik jalur KCOL0 di bitmap itu — keduanya di luar riset web baca-saja ini.

### 2.6 Mekanisme MTK di balik TP (agar tidak salah istilah)
Di MTK, "test point" BROM umumnya pad **KCOL0** (baris keypad matrix yang di-sample Boot ROM saat power-on; KCOL0 ke GND = boot key paksa) ATAU penahanan jalur storage (CLK/DAT0/CMD ke GND) yang membuat BROM gagal memuat preloader — dua mekanisme berbeda yang sama-sama berakhir di `0E8D:0003`. Riset ini tidak menemukan dokumen yang menyatakan mekanisme mana yang diekspos sebagai pad terlabel di board P661N.

---

## 3. Kesimpulan operasional untuk AIO P661N
1. Jangan bangun fitur di atas: kabel BROM, deep discharge, `adb/fastboot reboot brom`, Meta-mode — semuanya nol bukti.
2. Fitur deteksi yang sah dibangun di atas preloader (`0E8D:2000`, tanpa tombol / Vol Down saja) + BROM (`0E8D:0003`) sebagai target; combo Vol Up+Down tetap disertakan sebagai salah satu varian tangkap, bukan satu-satunya.
3. Hipotesis BROM terkuat untuk unit user (BL unlock + root) tetap **hapus preloader** — destruktif, gerbangnya: backup preloader terverifikasi + DA lolos baca-saja + rescue terbukti. Belum ada bukti P661N bahwa setelah BROM terbuka, DA bisa lewat (bukti Hovatek justru `STATUS_BROM_SEND_DA_FAIL`).
4. Test point P661N: **tidak ada di publik**. Dokumen board satu-satunya yang terbukti ada = Borneo MAIN BITMAP P661N (berbayar). Vonis TP tidak berubah dari gelombang sebelumnya, tetapi sekarang jalur matinya terdokumentasi (FCC tidak ada karena pasar non-AS; GsmMeta eksplisit kosong di dua saudara MT6833; XDA Note 30 5G menyimpulkan hal yang sama).
