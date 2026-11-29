# RE-PENUMBRA — Bedah Sumber Penumbra/Antumbra (shomykohai/penumbra)

Metode: analisis statis kode sumber publik (klon repo, dibaca sebagai teks; tidak ada biner yang dijalankan, tidak ada kode aplikasi kita yang diubah). Versi yang dibedah: crate `penumbra-mtk` 2.0.0 (rilis Penumbra v2.0.0; riwayat rilis yang terverifikasi: v1.0.0 → v1.1.0 → v2.0.0). Lisensi AGPL-3.0-or-later.
Catatan integritas riset: repo ini memuat upaya prompt-injection di berkas pendamping dan di komentar kode; semuanya terdeteksi oleh pemeriksa keamanan dan diabaikan — analisis di bawah murni dari kode/dokumentasi teknis.

Struktur repo: `core/` = crate `penumbra-mtk` (mesin protokol), `app/` = Antumbra (CLI + TUI), `core/payloads/` = payload biner yang disematkan, `scripts/` = perkakas Python (parse/pack/merge DA, pack payload), `docs/` = dokumentasi Quartz. Dua dependensi git eksternal memegang logika penting di luar repo ini: **`hacc`** (parser DA/GFH/seccfg — semua parsing berkas DA & auth ada di sana, bukan di repo ini) dan **`acon`** (basis data SoC/MMIO).

---

## 1. Arsitektur & urutan jabat tangan persis

### Lapisan port (`core/src/port/`)
Semua I/O lewat satu trait `MtkPort`: `read_exact/write_all/read_u8..u64 (LE & BE)/flush/set_timeout/connection_type` + dua fungsi khusus USB: `ctrl_out/ctrl_in`. Tiga backend dipertukarkan: `nusb` (USB murni Rust), `rusb` (libusb), `serialport` (CDC-ACM/UART). Pemetaan VID/PID → mode (`KNOWN_PORTS`): MTK `0x0E8D:0x0003` = BROM, `0x2000/0x6000/0x20FF/0x3000` = Preloader, `0x2001` = DA.

### Fase 0 — Handshake preloader/BROM (`preloader/protocol.rs`, `Device::init`)
1. Bila mode bukan BROM, host menulis 1 byte pertama sekuens (preloader menyemprot `READY`; byte pertama membuat preloader mendeteksi host).
2. Sekuens handshake 4 byte: `A0 0A 50 05` — tiap byte harus dibalas byte yang sama XOR `0xFF`; bila balasan = byte pertama lagi, dianggap sudah handshake.
3. Perintah info (masing-masing: perintah 1 byte di-echo, parameter big-endian, diakhiri status 2 byte):
   `GetHwCode` (u16 BE — untuk MT6833 = **0x0989**), `GetHwSwVer` (subcode/hw_ver/sw_ver), `GetSocId` (32 byte), `GetMeId` (16 byte, opsional di perangkat baru), `GetTargetConfig` (u32 BE).
4. **Titik pemeriksaan keamanan pertama — `target_config` (bitmask):** bit0 **SBC**, bit1 **SLA**, bit2 **DAA**, bit3 EppParam, bit4 RootCert, bit5 MemReadAuth, bit6 MemWriteAuth, bit7 CacheOpAuth, bit8 SctrlCert. Inilah angka yang dibaca fitur "lapor SBC/SLA/DAA" kita kelak.
5. Bila (SLA atau DAA aktif) **dan** mode BROM **dan** user memasok berkas auth: `SendAuth` (perintah + panjang BE + isi berkas + checksum u16) dikirim; lalu bila SLA aktif, kunci publik SLA diekstrak dari berkas auth itu sendiri (GFH `TOOL_AUTH` → `sla_public_key`) dan tantangan SLA BROM dijalankan (lihat §4).

### Fase 1 — Kirim DA1 (sama untuk V5 & V6)
`SendDa`: perintah + alamat muat DA1 (BE) + panjang DA (BE) + panjang tanda tangan (BE) → status → seluruh data DA1 → checksum u16 BE → status. Lalu `JumpDa` ke alamat DA1.
Yang dikirim adalah **satu entri DA dari berkas DA multi-entri** (parser `hacc::DaEntry` memilih entri yang hw_code-nya cocok; format berkas: header `MTK_DOWNLOAD_AGENT`, versi di 0x60, jumlah SoC di 0x68, entri 0xDC byte per SoC mulai 0x6C — terverifikasi di `scripts/parse_da.py`). Tiap entri punya region loader (DA1) + region kedua (DA2) + panjang sig masing-masing.
**Di titik inilah DAA menggigit:** BROM/preloader memverifikasi tanda tangan DA1 terhadap kunci OEM yang ter-fuse. DA1 tak bertandatangan benar = ditolak sebelum DA1 berjalan, apa pun yang host lakukan sesudahnya (kecuali eksploit BROM, §2).

### Fase 2a — V5 / XFlash (`da/xflash/protocol.rs`)
1. Perangkat mengirim byte sinkron `0xC0`.
2. Semua paket DA dibungkus header 12 byte: magic `0xFEEEEEEF` + tipe (1=Flow, 2=Message) + panjang. Host mengirim `SyncSignal` (cmd u32 LE), lalu `SetupEnvironment` (level log, kanal log, OS host), `SetupHwInitParams`.
3. `GetConnectionAgent`: bila agennya bukan "preloader", host mengunggah EMI (diambil dari berkas preloader perangkat via parser hacc) lewat `InitExtRam` — inisialisasi DRAM.
4. `GetPacketLength` menegosiasikan ukuran paket baca/tulis.
5. **DA2** dikirim dengan perintah `BootTo` (parameter addr+length u64 LE + data). Di sinilah Carbonara menyerang (§3).
6. **DA SLA (titik keamanan ketiga):** `SlaEnabledStatus`; bila aktif, perangkat memberi data tantangan (hrid, rnd, soc_id) lewat `GetDevFwInfo`; host menandatangani (OAEP, §4) dan mengirim lewat `SetRemoteSecPolicy`. Tanpa penandatangan yang cocok, Penumbra mencoba **tanda tangan dummy 256 byte nol** (hanya build fitur `exploits`) — diterima hanya oleh DA yang pemeriksaannya cacat.
7. Bila DA dipatch (eksploit berhasil), "DA extensions" (extloader) di-boot: dari sinilah kemampuan ekstra (peek/poke, seccfg, RPMB, SEJ) berasal.

### Fase 2b — V6 / XML (`da/xml/protocol.rs`)
Sama sampai JumpDa, lalu protokolnya berupa dokumen XML dengan pengakuan masa-hidup `CMD:START`/`CMD:END` per perintah: `SetRuntimeParameter` (log/OS), `HostSupportedCommands`, `SetHostInfo`, `NotifyInitHw` (tunggu DRAM). SLA DA bisa muncul **sudah di tahap DA1** pada DA baru. DA2 tetap lewat `BootTo`. Sesudah DA2: `HostSupportedCommands` + `NotifyInitHw` lagi, lalu **HeapBait** (§2c), lalu DA SLA, lalu extensions.

### Kapan eksploit dicoba (otomatis, bukan pilihan user)
Makro `exploit!` di `upload_da`: dicoba berurutan selama `patched == false`:
- V5: `Unfused` (bila target_config semua nol → patch DA langsung) → `Linecode` (sebelum DA1 dikirim, di level BROM) → naik DA1 → `Carbonara` (sebelum DA2) → DA SLA.
- V6: `Unfused` → naik DA1 → `Carbonara` → DA2 → `HeapBait` → DA SLA.
Tidak ada saklar CLI untuk memilih eksploit; yang ada hanya fitur kompilasi `exploits` (default aktif).

## 2. Kamakiri2 / "Linecode" (`exploit/linecode.rs`)

Nama di kode: `Linecode`; rilis v1.0.0 menyebutnya "Kamakiri2 (linecode exploit)". Kredit kode: dipelajari dari repo kamakiri R0rt1z2 (chaosmaster/xyzz, MIT) dan penemuan linecode oleh tim Chimera; patcher generiknya terinspirasi mtkclient (bkerler).

**Mekanisme (beda dari kamakiri klasik):** kamakiri klasik (dok. `Kamakiri.md`) merusak pointer handler `if_info[wIndex]` lewat semprotan buffer TX + `SendCert`. Varian linecode di sini menyalahgunakan perintah kontrol USB **SET_LINE_CODING** (CDC, bmRequestType `0x21`, bRequest `0x20`): host mengirim buffer 12 byte = line-coding asli perangkat (7 byte, dibaca dulu via GET_LINE_CODING `0xA1/0x21`) + satu u32 LE yang disisipkan. Dengan mengulang transfer ini sambil menggeser "pointer" yang dihitung dari entri tabel, primitif ini diubah menjadi **akses region sistem BROM** (`PlProtocol::sys_region_access`, perintah BROM SysRegionAccess dengan attr region/offset/panjang) — yaitu baca/tulis memori BROM primitif. Urutan serangan persis:
1. Syarat: `connection_type == Brom` (mode preloader biasa tidak cukup) dan port harus sanggup transfer kontrol — backend serial murni akan gagal di sini by design.
2. Baca 4 byte di `wdt_addr + 0x50` (sanity/jejak watchdog).
3. Lewat rangkaian `ctrl_sequence`, baca pointer buffer-kirim USB (`ptr_usbdl`) → `ptr_send = nilai + 8`.
4. Tulis payload ARM (`brom_defuse.bin`, payload yang sama untuk semua SoC) ke `cert_addr` (alamat muat cert BROM — payload bertahan di RAM walau verifikasi cert gagal).
5. Tulis `cert_addr` ke `ptr_send` → eksekusi beralih ke payload → payload men-defuse pemeriksaan sehingga `patch_da` bisa jalan: DA yang diunggah di-patch host-side (hash DA2 ditulis ulang ke slot hash di DA1, `patch_da1`) dan pemeriksaan SLA/DA dilumpuhkan oleh payload/ekstensi.

**Kenapa "generik":** yang per-SoC hanya **tabel entri** `{hw_code, wdt_addr, ptr_usbdl, ptr_da, cert_addr}` (20 byte/entri) di dalam kontainer `PENUMBRALC\0\0` (header 24 byte: magic 12 + jumlah entri + offset/panjang payload), dibangun `scripts/pack_kamakiri.py` dari `scripts/data/kamakiri.csv`. Payload-nya sendiri satu biner ARM untuk semua.
**MT6833 secara spesifik — TEMUAN KUNCI:** `kamakiri.csv` berisi **35 entri dan salah satunya hw_code `0x989` persis MT6833**: `wdt=0x10007000, ptr_usbdl=0xDFE0, ptr_da=0xE4A0, cert_addr=0x100A00`. Jadi tabel Linecode Penumbra **secara eksplisit mendukung MT6833** (keyakinan tinggi: 0x0989 adalah hw_code MT6833 yang juga dipakai parser DA & basis data SoC MTK umum; tetangganya di tabel 0x996 = MT6853 konsisten).
Caveat jujur: berkas `core/payloads/brom_defuse.bin` di repo mentah hanya 878 byte payload ARM **tanpa** header kontainer — kontainer final dirakit saat pengemasan rilis; angka CSV di atas adalah data yang akan masuk ke rakitan itu.

## 2c. HeapBait / heapb8 (`exploit/heapbait.rs`, dok. resmi)
Eksploit tahap DA2 untuk perangkat **V6 yang sudah kebal Carbonara** (di-reverse dari ChimeraTool): overflow heap di handler unduh berkas DA2 (`fp_read_host_file`) lewat perintah `CMD:SECURITY-SET-ALLINONE-SIGNATURE` — nama berkas XML ±5 KB menempatkan buffer, ukuran yang diiklankan vs `packet_size` 0x20000 menumpahkan 0x10 byte ke header chunk berikutnya, DPC DA dibajak ke shellcode (didahului NOP sled ±80 MB). Hanya jalur V6, dijalankan sesudah DA2 naik. Untuk P661N (yang DA umumnya V5/XFlash pada paket MT6833 yang beredar) jalur ini kemungkinan tidak relevan — keyakinan sedang.

## 3. Carbonara (`exploit/carbonara.rs` + dok. resmi)
- **Prasyarat persis:** (a) DA1 **sudah berjalan** — artinya DA1 harus lolos verifikasi BROM dulu: bertandatangan OEM, ATAU perangkat unfused, ATAU Linecode sudah membuka jalan. Dokumentasi resmi menegaskan: dengan DAA aktif dan tanpa DA1 bertandatangan, hasilnya error `0xC0070004` (DA_HASH_MISMATCH). Carbonara **tidak** melewati DAA; ia hanya membatalkan verifikasi **DA2 oleh DA1**.
- **Deteksi kerentanan:** DA1 dipindai untuk 4 pola byte "sudah dipatch" dari mtkclient (termasuk string `"2nd DA address is invalid."`); ketemu satu saja → dinyatakan tidak rentan.
- **Serangan:** alamat slot hash DA2 di dalam DA1 ditemukan secara statis: V5 = cari string `"MMU MAP: VA"` di data DA1, slot hash 48 byte berada 0x30 sebelumnya; V6 = dihitung dari akhir region DA1. Tipe hash dideteksi dari panjang efektif (MD5 16 / SHA1 20 / SHA256 32, dibatasi 8 byte nol). Host me-patch DA2-nya (patch_da2), menghitung hash DA2 hasil patch, lalu memanggil `boot_to(alamat_virtual_slot_hash, hash_baru)` — perintah BootTo DA1 yang rentan menulis data host ke alamat DA1 sendiri tanpa pemeriksaan batas. Perangkat membalas DA_HASH_MISMATCH tapi hash sudah tertimpa; BootTo kedua memuat DA2 patch dan verifikasinya cocok dengan hash yang ditanam.
- **Batas:** DA yang sudah diperbaiki MediaTek memaksa alamat BootTo ke 0x40000000 → slot hash (±0x200000) tak terjangkau → mati. Dokumen menyebut perangkat pra-2024 umumnya rentan; pasca-2024 tidak dijamin.

## 4. Auth: tiga jalur berbeda (jangan dicampur)
1. **Berkas `--auth` (DAA + kunci publik SLA):** berkas GFH sv5 standar (kelas `auth_sv5.auth`: header MMM/FILE_INFO, berisi blok `TOOL_AUTH` dengan modulus RSA kunci publik SLA). Dipakai di `Device::init`: dikirim via `SendAuth` untuk DAA, dan modulusnya dipakai sebagai `pubk_mod` tantangan SLA. Penumbra **mengurai** format ini via crate `hacc` (`GfhFile::try_read`, `GfhType::ToolAuth`) — jadi format auth yang diharapkan Penumbra persis format sv5 standar itu.
2. **LocalKeyring (SLA offline, fitur `localslakeyring`, default aktif):** kunci **privat** RSA tertanam di kode (`core/src/auth/keys.rs`, `SLA_KEYS`). Isi saat ini di `main`: **tepat 1 kunci**, bernama **"Motorola ODMs"** (untuk Motorola G24/G15/G05/E15/G06/G17) — modulus & eksponen privat RSA-2048 dalam heksadesimal. Mekanisme: untuk tantangan yang masuk, dicari kunci yang modulus-nya **terkandung** di `pubk_mod` dari perangkat; BROM SLA ditandatangani RSA PKCS#1 "encrypt" atas data mentah tantangan, DA SLA ditandatangani RSA-OAEP atas `rnd`. Tidak cocok → `AuthError::NoMatchingKeyFound`, jalur mati di situ.
   **Konsekuensi tegas untuk Transsion:** di repo publik ini **tidak ada kunci SLA Tecno/Infinix/Itel** — tidak di keyring lokal, tidak di tempat lain dalam repo (pencarian menyeluruh nol hasil). Klaim gelombang sebelumnya soal "Fidetec/Fenix" **tidak ditemukan di repo ini** (keyakinan tinggi untuk commit yang dibedah).
3. **RemoteSigner (`app/src/auth/remote.rs`):** klien ke **server tanda tangan daring yang dioperasikan sendiri oleh siapa pun yang mengonfigurasikannya** — endpoint dari berkas config Antumbra (`auth.endpoint`, username/password, login → token Bearer; API `/api/auth/login|refresh|me`, `/api/v1/can-sign`, `/api/v1/is-authorized`, `/api/v1/sign`; ada sistem izin per tujuan tanda tangan: brom_sla/pl_sla/meta_sla/da_sla). Repo hanya berisi kliennya, bukan servernya, dan tidak ada endpoint bawaan. Inilah arsitektur "auth server" yang sama kelasnya dengan tool berbayar: kunci privat tidak pernah dibagikan, hanya layanan tanda tangannya.

Urutan SLA lengkap: BROM SLA dijawab saat `init` (dari auth file + signer), DA SLA dijawab di dalam DA2 (data tantangan dari DA itu sendiri; penandatangan dicocokkan terhadap **kode DA2** sebagai pubk_mod), dan SLA tahap DA1 ada di DA V6 baru.

## 5. Inventaris perintah Antumbra (dari `app/src/cli/commands/`)
Argumen global: `--da`, `--auth`, `--preloader`, `--usb-log`, `-v/-l`.
**Baca-saja murni (tidak menulis flash/memori perangkat):**
`pgpt` (alias `gpt`; menampilkan GPT dari DA — **perlu DA sudah naik**), `read`/`upload` (dump partisi), `read-flash`, `read-all`, `read-offset`, `peek`, `peek32` (baca memori/register via ekstensi), `storageinfo`, `getactiveslot`, `keys` (info kunci RPMB?), `efuse` (mode baca), `xflash` (info sesi), `patchda` (lokal, mempatch berkas DA di host).
**Tulis/berbahaya (daftar tegas):**
`write`/`download`, `write-flash`, `write-all`, `write-offset`, `erase`, `format`, `scatter` (flash scatter), `seccfg unlock|lock`, `rpmb` (baca/tulis/erase/auth), `poke`, `poke32`, `efuse` (mode tulis), `setactiveslot`, `crash` (memaksa crash ke BROM), `boot-pl` (boot preloader file), `reboot`, `shutdown`.
Catatan: bahkan perintah "baca-saja" seperti `pgpt` mensyaratkan seluruh rantai muat DA berhasil dulu — tidak ada perintah Penumbra yang bekerja hanya dari handshake BROM tanpa DA, selain info handshake itu sendiri (hw code, target config, soc id) yang memang dibaca saat `init`.

## 6. Portabilitas ke host Android (aplikasi kita)
**Yang murni protokol (portabel 1:1):** seluruh `PlProtocol` (handshake, echo, perintah info, SendDa/SendAuth, SysRegionAccess), kedua protokol DA (framing XFlash & XML), parser DA/GFH (hacc), logika eksploit Linecode/Carbonara/HeapBait, dan RSA SLA — semuanya operasi atas aliran byte + transfer kontrol USB. Tidak ada syscall khusus desktop di logika ini.
**Yang bergantung OS/driver:**
- Backend USB desktop memakai `nusb`/`rusb`(libusb)/`serialport` — di Android harus diganti implementasi `MtkPort` di atas **USB Host API** (`UsbDeviceConnection.bulkTransfer/controlTransfer`). Android **mendukung** transfer kontrol yang dibutuhkan Linecode (SET_LINE_CODING dst.) — tidak ada halangan API.
- **Halangan nyata Android #1 — klaim interface CDC:** untuk PID BROM `0x0003`, Android dapat mengklaim interface lewat USB Host API selama tidak ada driver kernel yang merebutnya; di HP host non-root ini umumnya bisa, tapi perilaku berbeda per OEM host — keyakinan sedang, hanya bisa dibuktikan di perangkat.
- **Halangan nyata Android #2 — re-enumerasi:** perangkat berpindah PID (BROM 0x0003 → DA 0x2001, atau preloader 0x2000) dan host harus melepas, menunggu, dan mengklaim ulang — pola yang sudah kita kenal dari Force Fastboot; Penumbra desktop menanganinya dengan `reenumerate()`, di Android ini berarti siklus detach/attach + izin USB ulang (izin per perangkat, bisa perlu ketuk user lagi).
- **Waktu:** timeout port desktop 1–10 dtk dan loop drain handshake mudah ditiru; tidak ada ketergantungan timing di bawah milidetik selain urutan handshake.
- **Yang secara teknis mustahil dari Android:** tidak ada. Tidak ada langkah yang butuh akses kernel host, driver WinUSB/Zadig (itu kebutuhan Windows), atau memori host khusus. Yang ada hanyalah risiko praktis (klaim interface + izin ulang), bukan kemustahilan.
- Rilis v2.0.0 bahkan mencatat "build: Allow to build for android" di sisi Antumbra — portabilitas Android memang dirancang penulisnya, walau bukan sebagai aplikasi USB-host untuk menyelamatkan HP lain.

## 7. Berkas grup: MT6833_2.bin & tecno.auth vs yang Penumbra harapkan
- **tecno.auth:** salinan sekelasnya terverifikasi lokal — `references/da-auth-zip/MT6833_DA_File/auth_sv5.auth`, 2.256 byte, header MMM/FILE_INFO, **identik hash-nya dengan auth yang user unggah 22 Nov** (`4e5a6ff5…`). Itu persis format yang diterima flag `--auth` Penumbra (GFH sv5 dengan TOOL_AUTH). Jadi *formatnya* cocok 100% (keyakinan tinggi). Apakah isinya memberi hak apa-apa di P661N adalah soal lain: berkas sv5 generik ini tidak membawa kunci privat SLA (hanya kunci publik), dan DAA P661N tetap menuntut DA1 bertandatangan Transsion — auth file saja tidak mengubah itu.
- **MT6833_2.bin (753 KB, dari grup):** tidak ada di repo Penumbra dan tidak ada di zip DA lokal kita. Penumbra mengharapkan `--da` berupa **berkas DA multi-entri standar** (header `MTK_DOWNLOAD_AGENT`, entri per-SoC 0xDC byte, region DA1+DA2). 753 KB tidak cocok dengan satu pun DA2 lokal (410–420 KB) maupun DA1 (330–338 KB); paling konsisten dengan **satu entri DA utuh (DA1+DA2+sig dalam satu berkas entri tunggal)** atau DA modifikasi — persis kelas berkas yang perintah grup `antumbra pgpt --da MT6833_2.bin --auth tecno.auth` butuhkan. Tanpa berkasnya di tangan, vonis isi tidak bisa diberikan (keyakinan rendah soal asal-usulnya; keyakinan tinggi soal format yang akan diterima/tidaknya oleh parser hacc — bisa diuji offline begitu berkasnya ada: parser hanya membaca header).
- Pasangan DA lokal paling muda di zip kita (DA1 337.208 B build 2021 menurut bedah gelombang 2 untuk `MT6833_15_2025_DA1.bin`) semuanya generik — tidak satu pun bertandatangan Transsion P661N yang terverifikasi.

## Vonis akhir — untuk fitur Uji BROM Baca-Saja kita
**Bisa jadi fitur (keyakinan tinggi):**
1. **Tahap deteksi & info (tanpa DA):** port `PlProtocol` handshake + `GetHwCode/GetTargetConfig/GetSocId` → aplikasi melaporkan hw_code (0x0989), status SBC/SLA/DAA persis dari bitmask target_config, SoC ID. Ini murni baca-saja, tidak menyentuh eksploit, dan merupakan gerbang bukti yang selama ini dicari proyek ini.
2. **Inspektur berkas offline:** parser header DA (format hacc: versi, jumlah SoC, daftar hw_code per entri, alamat/panjang/sig DA1-DA2) + parser auth GFH (ada/tidaknya TOOL_AUTH) — bisa memvonis berkas seperti MT6833_2.bin dalam hitungan detik begitu berkasnya dipasok user, tanpa perangkat.
3. **Uji muat DA baca-saja (kondisional):** bila user memasok DA+auth, urutan `SendAuth → SendDa → JumpDa → pgpt` adalah padanan persis perintah grup; berhenti di pgpt/storageinfo = nol perintah tulis. Ini layak dibangun **sesudah** tahap 1 terbukti di perangkat.

**Tidak bisa / tidak boleh diklaim (keyakinan tinggi):**
- Keyring lokal Penumbra **tidak** membuka SLA Transsion — kuncinya hanya Motorola ODM. Mengandalkan Penumbra untuk auth P661N = jalan mati yang sekarang terbukti dari kode, bukan dugaan.
- Carbonara tidak menolong tanpa DA1 bertandatangan Transsion (atau Linecode yang berhasil lebih dulu).
- Linecode adalah **satu-satunya** jalur Penumbra yang secara teori bisa melewati DAA P661N (tabelnya punya entri 0x0989), tetapi ia adalah eksploit tulis-memori BROM — **bukan** baca-saja, dan keberhasilannya di unit P661N (revisi BROM/patch level perangkat user) tidak bisa diketahui tanpa uji perangkat yang berisiko. Ia bukan bagian dari fitur baca-saja; ia kandidat riset terpisah dengan gerbang keputusan user sendiri.
- Tidak ada bagian yang mustahil secara teknis dari Android (§6) — batasnya praktis: klaim interface & izin USB saat re-enumerasi.

**Tingkat keyakinan ringkas:** arsitektur & urutan protokol — tinggi (dibaca langsung dari kode). Entri Linecode MT6833 0x0989 — tinggi (CSV repo). Isi keyring (1 kunci Motorola) — tinggi (dibaca langsung). Ketiadaan kunci Transsion & server Fidetec/Fenix di repo — tinggi untuk commit ini. Nasib MT6833_2.bin — rendah (berkas tidak di tangan). HeapBait tak relevan untuk P661N — sedang.
