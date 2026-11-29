# Riset Jalur Sulit P661N — BROM/Auth/DA/Eksploit & Sumber Luas
Riset baca-saja 27 Nov 2026 (web, GitHub, XDA, Hovatek, GSM-Forum, situs tool). Melanjutkan TEMUAN-GRUP-TELEGRAM-27NOV2026.md — tidak mengulang isinya, hanya menembus jalur yang di sana mentok. Tidak ada kode unduhan yang dijalankan; semua dibaca sebagai teks.

## Ringkasan vonis (detail per jalur di bawah)
| Jalur | Vonis | Keyakinan |
|---|---|---|
| Penumbra/Antumbra (Kamakiri2 + Carbonara + auth lokal) | **HIDUP — belum terbukti di P661N** | Sedang-tinggi untuk "layak uji baca-saja" |
| DA publik lolos auth P661N | **MATI** (tidak ada di tangan publik) | Tinggi |
| mtkclient klasik di D6080 Transsion | **MATI** untuk P661N (handshake gagal, tak ada DA) | Tinggi |
| fastboot-flasher/pawflash (scatter→fastboot) | **HIDUP — bisa direplikasi penuh** | Tinggi |
| VendoraTools | **HIDUP tapi tertutup** — isinya fastboot+scatter, tak ada sihir BROM | Sedang |
| Test point P661N | **BELUM TERBUKTI** — lokasi tidak pernah dipublikasikan di mana pun yang bisa dijangkau | Tinggi (untuk "tidak ada publikasi") |
| Force fastboot selain burst FASTBOOT | Tidak ada metode lain yang publik untuk preloader MTK; sisanya jalur standar | Tinggi |
| Jalur preloader-exploit tool berbayar (UMT/UnlockTool) di MT6833 | HIDUP di ekosistem (bukan Transsion P661N secara spesifik) — menegaskan eksploit preloader MT6833 itu ADA, tapi dikurung tool berbayar | Sedang |
| Firmware userdebug V680 publik | Fakta baru: paket `P661N-H334IJKL-T-GL-231124V680_useredebug` beredar publik (romprovider) | Sedang |

---

## 1. Penumbra / Antumbra (github.com/shomykohai/penumbra)
**Cara kerja (dari README + dokumentasi resmi penumbra.itssho.my + log commit FrogDepot):**
- Tool Rust (crate `penumbra` + CLI/TUI `antumbra`), AGPL-3.0, rilis v1.1.0. Mendukung perangkat **V5 (protokol XFlash)** dan **V6 (protokol XML)**; flash/readback/erase partisi, scatter flashing, dan di perangkat rentan: unlock/relock bootloader (seccfg), RPMB, baca/tulis memori arbitrer.
- Tiga lapis eksploit di dalamnya:
  1. **Kamakiri2** — eksploit BootROM turunan Kamakiri asli (xyzz/chaosmaster) yang menyalahgunakan eksploit *linecode* yang ditemukan Chimera. Payload-nya ditulis ulang kecil dan **generik lintas SoC lewat pencarian dinamis** (bukan payload per-SoC seperti mtkclient klasik). Di log: "Try Kamakiri for XFlash before Carbonara", "Patch DA with Kamakiri".
  2. **Carbonara** — korupsi memori pada perintah `boot_to` di DA1: host menimpa hash referensi DA2 yang tersimpan di memori DA1 (alamat ditemukan dengan memindai biner DA1), sehingga DA2 modifikasi lolos verifikasi hash. **Syarat keras (dokumentasi resmi):** "Unless the device is unfused, a signed DA1 is required... or you will be met with DA_HASH_MISMATCH because of DAA." Jadi Carbonara TIDAK menembus DAA — DA1 tetap harus yang bertandatangan sah. MediaTek sudah menambal di DA baru (alamat boot_to dipaksa 0x40000000); perangkat rilis sebelum 2024 umumnya rentan kecuali DA-nya diperbarui.
  3. **Manajer auth lokal** (commit Des 2025): "Add support for auth — local keyring... signing DA SLA requests offline with known keys" + utilitas RSA untuk menjawab tantangan SLA DA. Artinya: untuk DA yang tantangan SLA-nya memakai kunci yang sudah bocor/dikenal, Penumbra bisa menjawab **offline tanpa server**.
- Perintah CLI relevan: `antumbra pgpt --da DA.bin` (tampilkan tabel partisi — BACA-SAJA), `read`, `write`, `erase`, `seccfg <unlock|lock>`, `peek`, `reboot <...|fastboot|...>`, `shutdown`.
- Penulisnya sendiri menutup pintu untuk satu hal: **anti-crack Transsion TIDAK akan didukung** (issue #46, Feb 2026: "penumbra doesn't (and most likely will never) support anti crack bypass... flashing full stock firmware would be the only way... I suggest relying on specialized tools such as AMT"). Anti-crack ≠ auth BROM; tapi ini batas resmi proyeknya.

**MT6833 + Transsion V6:** Fidetec (situs teknisi yang mendistribusikan Antumbra) menyatakan eksplisit: "bypass auth on several MTK V6 devices of brands like Infinix / Tecno / Itel / Motorola" dan "Some models require the use of modified DA files, which can also be found on GitHub." Halaman Facebook Fenix Tool (4 Nov 2026) menggemakan: Penumbra bekerja untuk perangkat yang normalnya butuh auth, model yang disebut Tecno Camon 40 & Infinix Hot 60 Pro. **Tidak ditemukan satu pun laporan publik bernama P661N / Itel P55 5G secara spesifik.** Jadi status P661N = kandidat sah, bukan terbukti.

**Apa itu MT6833_2.bin (753,1 KB) & tecno.auth (2,2 KB) yang dipakai grup (Sang Ikan, 23 Jul 2026):**
- Perintah grup: `./antumbra.exe pgpt --da MT6833_2.bin --auth tecno.auth`, HP mati colok tanpa tombol, "aman ga ngefek apa apa kalaupun gagal". `pgpt` = perintah paling aman di Antumbra (murni menampilkan GPT).
- Ukuran tecno.auth 2,2 KB ≈ ukuran auth sv5 generik (auth user 2.256 byte — lihat §6). MT6833_2.bin 753 KB jauh lebih kecil dari AllInOne DA (1,5 MB) — konsisten dengan **DA modifikasi/DA2-saja untuk MT6833** dari kumpulan DA modifikasi yang disebut Fidetec beredar di GitHub. Isi pastinya tidak bisa diverifikasi tanpa berkasnya.
- Hasil uji grup: **GAGAL di langkah deteksi port** (Septian: colok cuma mengisi daya; saran Sang Ikan: ganti driver ke PenumbraDrivers + pakai antumbra-libusb.exe; Septian belum melapor mencoba lagi). Jadi di grup pun jalur ini **belum pernah terbukti jalan** — yang terbukti hanya "belum mati": kegagalannya di lapisan driver USB Windows, bukan penolakan auth.

**Bisa jadi uji baca-saja dari host Android?** Ya secara rancangan: handshake BROM (0x0E8D:0x2000/0x0003) + Kamakiri2 + muat DA + `pgpt` semuanya operasi USB bulk/control yang bisa diimplementasikan di Kotlin mengikuti protokol XFlash/XML Penumbra (AGPL — bila kode diturunkan, aplikasi kita terkena kewajiban AGPL; implementasi bersih dari dokumentasi protokol adalah jalur yang lebih aman secara lisensi, keputusan user). Gerbang amannya persis perintah grup: pgpt saja, tanpa write/erase.
**Vonis: HIDUP, belum terbukti di P661N. Keyakinan "layak jadi fitur uji baca-saja berikutnya": tinggi. Keyakinan "akan lolos di P661N": rendah-sedang** (DAA Transsion + anti-crack adalah dua tembok yang bahkan penulisnya akui).

## 2. fastboot-flasher / pawflash (github.com/transsion-graveyard/fastboot-flasher)
**Cara kerja (README + kode pawflash/src/plan.rs dibaca langsung):**
- Workspace Rust: `mtk-scatter-parser` (parse scatter .txt/.xml → rencana flash *tanpa menyentuh hardware*), `pawflash` (orkestrasi: flash package/partition, format, wipe, vbmeta disable, reboot, force-fastboot), `fastboot-rs` (protokol fastboot + sparse/raw di atas nusb), `force-fastboot` (negosiasi serial preloader → fastboot; kredit R0rt1z2 — mekanisme yang sama dengan yang sudah kita adopsi di v0.23), GUI Tauri.
- Parser membangun **PreviewPlan** dari scatter: mode (DryRun/DirtyFlash/Selective), SlotPolicy (A/B/Active/Inactive/Both/Auto), cek keberadaan image, `--include-preloader` sebagai opsi eksplisit (default TIDAK), `allow_incomplete_slots: false` (paket setengah slot ditolak — sejalan peringatan grup kita).
- Karena rencananya dibangun dari scatter firmware itu sendiri, cakupannya = **semua entri scatter yang punya padanan partisi fastboot**, termasuk yang di luar daftar manual grup: tee, md1img, spmfw, scp, sspm, gz, logo, dan lain-lain khas MT6833 — selama lk/fastbootd menerima nama partisinya. Inilah beda mendasarnya dengan daftar manual A2/A3 grup yang cuma 8–9 partisi.
- **tkv & tranfs — kenapa harus di-uncheck (bukti lintas sumber, bukan dari repo ini):** Hovatek berkali-kali mendokumentasikan tkv/tranfs adalah dua partisi yang **selalu error verified-boot** saat di-flash kecuali vbmeta sudah di-disable; XDA (panduan full flash Infinix Note 7) mewajibkan untick preloader+tkv+dtbo+tranfs di mode standar dan hanya tkv+tranfs di mode pemulihan penuh. Hovatek juga menegaskan HP **boot normal tanpa keduanya**; efek samping satu-satunya: **OTA gagal** sampai keduanya ter-flash dalam keadaan vbmeta disable. Jadi "uncheck tkv/tranfs" = menghindari kegagalan verified-boot pada partisi yang tidak dibutuhkan untuk boot — bukan kerusakan.
**Vonis kelayakan fitur: HIDUP, keyakinan tinggi.** Parser scatter (format teks V1.1.2 yang sederhana) + rencana slot + eksekusi fastboot sparse adalah persis tumpukan yang sudah dimiliki aplikasi kita (FastbootClient + SparseFlasher v0.20+). Ini kandidat fitur "Full Flash setara AUP" yang sah: bedanya dari wizard v0.22 kita = daftar partisi dibaca dari scatter paket user, bukan daftar tetap; gerbang: dry-run plan ditampilkan dulu, preloader default mati & terkunci, tkv/tranfs default mati dengan penjelasan OTA, allow_incomplete_slots=false.

## 3. VendoraTools / vendoratools
- **Tidak ada repo publik** yang bisa ditemukan (pencarian GitHub/web nihil; distribusi lewat Telegram sesuai temuan grup). Yang bisa diverifikasi hanyalah alur yang dilaporkan grup (dokumen grup §A4): flash tee + recovery via fastboot → reboot fastbootd → tulis AndroidScatter lalu GlobalScatter → set_active a → -w → flashing lock.
- Dari alurnya, VendoraTools adalah **pembungkus Python di atas fastboot + scatter** (sepupu dekat pawflash), BUKAN alat BROM: tidak ada handshake DA/auth di langkah mana pun yang dilaporkan. "Di luar fastboot biasa" yang dia punya hanyalah: (a) dua scatter berurutan (luar+global) yang menyelesaikan soal dua super, (b) flash tee yang tidak ada di daftar manual grup.
**Vonis: HIDUP tapi tertutup; tidak ada kemampuan unik yang tidak bisa direplikasi.** Kedua kelebihannya terserap oleh fitur scatter §2 (tee masuk lewat scatter; dua paket = parse scatter luar lalu global). Keyakinan sedang (berbasis laporan grup, bukan kode).

## 4. DA & AUTH — jejak publik
- **XDA, thread relock-brick Infinix Note 30 5G (X6711, MT6833GP — saudara persis SoC P661N):** korban red-state; kutipan kunci dari anggota: "It's there even in the mtkclient issues section (issue #1224). **Dimensity 6080 doesn't have a DA file.** Did you try auth bypass?" — dijawab: "auth bypass doesn't work, it error **Handshake Failed**." Korban P661N sendiri muncul di thread yang sama: berminggu-minggu, MTK Auth Bypass/SP Flash/mtkclient semua gagal, **hanya AMT yang bisa** (menurut penolongnya).
- **Hovatek, thread "Flashing stock rom into ITEL P55 5G" (49411):** fakta baru penting — penasihat Hovatek memperingatkan: jangan naikkan di atas **patch keamanan 2024**, karena sesudah itu "even unlock tool will not be able to flash the firmware and you will need auth from server... tool with credit like TSM or TFM". Implikasinya: pada patch ≤2024, tool berbayar kelas UnlockTool masih bisa flash P661N **tanpa server** — garis batasnya adalah versi keamanan, bukan model. (Tetap jalur PC berbayar; bukan jalur aplikasi kita, tapi menjelaskan kenapa sebagian orang "bisa tanpa server".)
- **GSM-Forum, UMTv2 UltimateMTK2 v1.5 (Sep 2024):** "Added Infinix/Itel/Tecno V4 (2024) **Preloader Exploit** — Supported Chipsets: MT6761, MT6765, MT6768, **MT6833**, MT6891/MT6893 — Read/Write Firmware/Format/FRP", dengan catatan "Force BROM may not work on new security, use Test Point instead" dan "You can flash device with both BROM and Preloader mode. If default DA does not work, use own DA." UMT v2.4 menambah "Infinix New Preloader Exploit" untuk MT6835/MT6855/MT6895/MT6983. **Ini bukti ekosistem bahwa eksploit PRELOADER MT6833 itu ada dan bekerja** — tapi dikurung tool dongle berbayar, tidak pernah dipublikasikan payload-nya.
- **HalabTech (server AMT):** halaman khusus "ITEL P55 5G – AUTH | P661N" mencantumkan operasi AMT yang didukung: Reset FRP, Flash, Factory Reset, Fix DL Image Error, EMMC/UFS Health Check, **Fix Auto Fastboot**, Partition Manager. Menegaskan status quo berbayar + memberi ide fitur turunan (Fix Auto Fastboot = memaksa masuk fastboot — padanan berbayar dari Force Fastboot kita).
- **Hovatek "Tecno/Infinix MTK Secure Boot DA loader files":** koleksi DA secure-boot Hovatek berhenti di generasi lama; tidak ada DA MT6833/P661N di dalamnya (yang ada era MT676x dan sebelumnya).
**Vonis: TIDAK ADA DA yang terbukti lolos auth P661N di tangan publik — MATI, keyakinan tinggi.** Yang beredar: DA generik MediaTek (gagal handshake), DA modifikasi untuk Penumbra (belum terbukti di model ini), dan DA di dalam tool berbayar (AMT/UMT/UnlockTool, tidak diekstrak publik).

## 5. Jalur lain
### 5a. Test point P661N
Pencarian web menyeluruh (Inggris + Indonesia, termasuk situs test-point teknisi): **tidak ada foto/lokasi test point P661N yang dipublikasikan** — sama seperti di grup (8 pertanyaan, 0 jawaban lokasi). UMT hanya menyebut "use Test Point instead" secara generik untuk keamanan baru. Catatan Fantom GSM: untuk Transsion MTK umumnya BROM bisa dimasuki **tanpa bongkar** — tahan kedua tombol volume sambil colok; test point adalah cadangan bila itu ditutup. **Vonis: BELUM TERBUKTI / tidak tersedia publik, keyakinan tinggi.** Satu-satunya jalan membuktikan: foto board P661N dari unit donor — di luar jangkauan riset web.
### 5b. mtkclient terbaru di MT6833
- Untuk **Xiaomi MT6833** (Redmi Note 13 5G "gold"), ada bukti keras pihak ketiga (repo Jz8Root/xiaomi-hyperos-bootloader-unlock, COMPATIBILITY.md, Tier 1 "PROVEN ON HARDWARE", Jun 2026): mtkclient masuk DA mode di MT6833 Dimensity 6080, dan unlock tuntas lewat **erase sektor RPMB 65504 (magic Jz8PNRUF) + seccfg** — sektornya spesifik per keluarga lk (gold=65504, light/Dimensity 700=57344). Ini membuktikan BROM/Kamakiri mtkclient bekerja di silikon MT6833.
- Tapi tembok P661N bukan silikonnya — **SLA/DAA Transsion**-nya: di varian Transsion, handshake berhenti sebelum DA (XDA di atas; riset lama proyek ini pada MT6835: SBC/SLA/DAA semua menyala, jawaban maintainer mtkclient "authentication needed or downgrade to engineering preloader").
**Vonis: mtkclient klasik MATI untuk P661N, keyakinan tinggi; pelajaran yang bisa dipinjam = pola pikir RPMB/seccfg-nya, bukan alatnya.**
### 5c. Eksploit BROM baru lain
- Kamakiri2 & Carbonara & HeapB8 semuanya hidup di dalam Penumbra (§1) — sudah tercakup.
- palera1n-mtk: tidak ditemukan sebagai proyek nyata (palera1n adalah jailbreak iOS/checkm8; tidak ada varian MTK publik). **Mati sebagai nama;** jangan dikejar.
- "Crash preloader" (fitur TSM/AMT): menabrakkan preloader agar jatuh ke BROM — mekanisme masuk BROM, bukan penembus auth. Berguna hanya bila digabung Penumbra.
### 5d. Force fastboot selain burst "FASTBOOT"
Tidak ditemukan metode publik lain untuk preloader MTK selain string FASTBOOT itu sendiri (mekanisme R0rt1z2; juga inti modul `force-fastboot` di pawflash). Sisanya jalur standar yang sudah kita punya: `adb reboot bootloader`, `fastboot reboot-fastboot`, reboot dari recovery, dan kombinasi tombol. **Vonis: burst adalah satu-satunya jalur "paksa" — dan sudah kita miliki (v0.23).**
### 5e. Perburuan khusus (cakupan luas)
- **(a) Orang FB "flash matot tanpa server" (laporan Anna):** tidak ditemukan postingan/nama/metode yang bisa diverifikasi dari web publik. Hipotesis terkuat (keyakinan sedang): metodenya adalah **Penumbra** — satu-satunya alat gratis-tanpa-server yang muncul persis di periode itu, disebut Anna sendiri membagikan "DA & AUTH.zip" (3,0 MB) berisi banyak DA, dan Penumbra memang butuh DA modifikasi + auth file. "Dengan bantuan AI" konsisten dengan orang awam yang dipandu langkah CLI. Tidak bisa dinaikkan jadi fakta tanpa berkas/postingannya.
- **(b) app-release.apk "force bootloader" dari Yoga:** identitas asalnya adalah repo **ardiandideyashidiq/force-fastboot-android** yang sudah diadopsi proyek ini di v0.23 (burst FASTBOOT CDC ACM). Tidak ditemukan kandidat lain.
- **(c) Scatter & daftar partisi lengkap P661N:** isi scatter paket V124 tidak dipublikasikan utuh di web mana pun yang bisa dijangkau (paket 5,24 GB di filefirmware/shakeelfile/Needrom hanya mencantumkan nama berkas). Daftar partisi yang bisa diverifikasi hari ini = gabungan: daftar manual grup (boot, vendor_boot, vbmeta×3, lk, dtbo, super×2, userdata) + partisi yang terbukti ada dari dump perangkat di arsip proyek (preloader, tee, sspm, mcupm, spmfw, dtbo, lk) + pola scatter MT6833 generik (pgpt, seccfg, md1img, scp, gz, logo, vbmeta_system/vendor, cache, tranfs, tkv). **Daftar otoritatif hanya bisa lahir dari paket firmware user sendiri — dan justru itu yang dibaca fitur scatter §2 saat runtime**, jadi ketiadaan publikasi bukan penghalang fitur.

## 6. Berkas yang user miliki — pemeriksaan silang (hash dihitung 27 Nov 2026)
| Berkas | Ukuran | SHA-256 | Isi terverifikasi |
|---|---|---|---|
| `~/workspace/user/files/MTK_AllInOne_DA_1_33jr.bin` | 1.530.180 | `c59b5d09…f28` | Header `MTK_DOWNLOAD_AGENT`, string `MTK_AllInOne_DA_v3.3001.2021/02/04` — DA generik SP Flash Tool 2021, entri pertama MT6833. **Generik, bukan DA Transsion.** |
| `~/workspace/user/files/auth_sv5_0_m4wa.auth` | 2.256 | `4e5a6ff5…6e6` | Auth sv5 generik, tanpa identitas merek/model (analisis 22 Nov). Ukurannya sekelas tecno.auth grup (2,2 KB) tapi **tidak bisa dinyatakan sama** tanpa berkas pembanding. |
| `~/workspace/user/files/DA___AUTH_0_zw8i.zip` (unggahan 24 Nov) | 3.180.849 | `8e79bcb8…e03` | Ukuran 3,03 MiB ≈ "DA & AUTH.zip" 3,0 MB yang dibagikan Anna di grup (19 Okt 2026) — **dugaan kuat berkas yang sama (keyakinan sedang)**. Isinya TIDAK dibuka dalam riset ini (berkas ditandai pemeriksaan risiko eksekusi oleh runtime; membuka arsip asing di luar gerbang user tidak dilakukan). Ini kandidat nomor satu untuk diuji isinya secara aman nanti. |
| `~/workspace/goals/aio-p661n-brick-rescue-app/files/MT6833_15_2025_DA1.bin` | 337.208 | `722bc214…9e61b9` | **Nama berkas menipu:** isinya DA1 tahap-satu (mulai kode ARM, bukan kontainer AllInOne) dengan string "DA build time: May 9 2021" dan keluarga string DA yang sama dengan AllInOne 2021. Jadi ini **DA1 ekstrak generasi 2021**, bukan DA 2025. Nilai plusnya: sebagai DA1 ia adalah persis bahan yang dibutuhkan Carbonara (DA1 sah untuk dipindai hash DA2-nya) — tapi DAA P661N tetap menghadang di depan. |

Kesimpulan §6: tidak ada satu pun berkas milik user yang merupakan DA Transsion P661N. Yang paling menjanjikan justru yang belum dibuka: DA___AUTH zip.

---

## Prioritas fitur yang diusulkan dibangun (urut dampak)
1. **Full Flash Scatter (setara AUP)** — parser scatter paket user → rencana dry-run → eksekusi fastboot dua slot (pawflash-pola). Dampak: menutup selisih terakhir wizard v0.22 vs AUP (tee & partisi firmware lain, daftar dari paket asli). Gerbang: tampilkan rencana + per-partisi bisa dimatikan; preloader terkunci mati; tkv/tranfs default mati + catatan OTA; tolak paket slot-tidak-lengkap.
2. **Uji BROM Baca-Saja "Penumbra-style"** — handshake BROM dari host Android: deteksi 0x0E8D:0x2000/0x0003 → laporkan status SBC/SLA/DAA (getvar BROM murni baca) → bila user memasok DA+auth, coba muat DA dan jalankan setara `pgpt` SAJA. Tidak ada perintah tulis yang dikompilasi masuk di versi pertama. Dampak: satu-satunya jalan membuktikan/mematikan jalur matot secara ilmiah dari aplikasi kita.
3. **Inspektur DA/Auth di aplikasi** — baca header DA (versi, daftar SoC, tanggal build) + deteksi auth sv5, beri vonis generik vs model-spesifik sebelum user mencoba. Murah, mencegah uji coba buta; sekalian alat kurasi isi DA___AUTH.zip.
4. **Mode "Dua Scatter" di Up FW/Full Flash** — parse scatter luar lalu scatter Global berurutan (pola Vendora/AUP) agar dua super tertangani sebagai satu rencana, bukan dua langkah manual.
5. **Diagnostik RPMB/seccfg baca-saja (nanti, hanya bila gerbang 2 lolos)** — pola Xiaomi-gold membuktikan konsepnya di MT6833; untuk P661N ini spekulatif sampai DA bisa dimuat.

## Yang masih gelap (jujur)
- Isi DA___AUTH_0_zw8i.zip belum diperiksa (gerbang keamanan runtime) — perlu izin eksplisit user untuk membuka arsip itu.
- Tidak ada uji perangkat apa pun dalam riset ini; semua vonis "hidup" berarti "layak dibangun + diuji baca-saja", bukan "terbukti di HP user".
- Identitas orang FB tanpa-server tidak terverifikasi; hipotesis Penumbra berkeyakinan sedang.
