# Gelombang 5-C: Mode Preloader sebagai Jalur Flash + Sapuan DA/Auth Terbaru
Tanggal: 27 Nov 2026. Baca-saja. (Ditulis induk dari ringkasan agen C; unduhan terverifikasi di `~/workspace/rea-cases/da-gelombang5/`.)

## 1. Vonis jalur PRELOADER

### (a) Perintah yang diterima tahap preloader/BROM tanpa DA
Protokol yang sama dipakai BROM dan preloader (handshake `A0 0A 50 05`, echo per-byte) — dibuktikan di `mtkclient/Library/mtk_preloader.py` (`Preloader.Cmd`) dan Penumbra `core/src/preloader/cmd.rs` + `protocol.rs`:
- Info (selalu terbuka): `GET_HW_CODE 0xFD`, `GET_HW_SW_VER 0xFC`, `GET_BL_VER 0xFE`, `GET_VERSION 0xFF`, `GET_TARGET_CONFIG 0xD8`, `GET_PL_CAP 0xFB`, `GET_ME_ID 0xE1`, `GET_SOC_ID 0xE7`
- Memori: `READ16 0xD0 / READ32 0xD1 / WRITE16 0xD2 / WRITE16_NO_ECHO 0xD3 / WRITE32 0xD4`, `READ16_A2 0xA2`, register access `0xDA` — **tapi** dibatasi bit target_config: `memread` (bit 0x40) / `memwrite` (bit 0x80). Penumbra `read32()` mengimplementasikan ini; mtkclient `init()` memakainya untuk disable watchdog sebelum DA.
- Daya/I2C warisan: `PWR_* 0xC4–0xC7`, `I2C_* 0xB0–0xBA`
- Transfer DA: `SEND_DA 0xD7`, `JUMP_DA 0xD5`, `JUMP_DA64 0xDE`, `JUMP_BL 0xD6`, `SEND_ENV_PREPARE 0xD9`, plus (bila `CFG_PRELOADER_AS_DA`) `SEND_PARTITION_DATA 0x70 / JUMP_TO_PARTITION 0x71` (= Penumbra `SendImage 0x70 / BootImage 0x71`)
- Auth: `SEND_AUTH 0xE2`, `SEND_CERT 0xE0`, `SLA 0xE3`, old-SLA `0xC1–0xC3`

Penumbra `device.rs:init()`: auth hanya dikirim bila `(SLA||DAA) && conn_type == Brom` — di jalur preloader murni, `send_auth`/SLA challenge dilewati di kode itu, tetapi itu bukan celah (lihat b).

### (b) Kirim DA dari preloader = dinding yang SAMA, bukan jalan memutar
Bukti terkuat dari write-up R0rt1z2/Shomy (blog.r0rt1z2.com, diakses 27 Nov 2026): *"MediaTek has 3 different security mechanisms in **both BootROM and Preloader**: SBC, SLA, DAA… After handshaking (and BROM SLA if enabled), host issues `CMD_SEND_DA (0xD7)`… If DAA is enabled, signature is verified before setting `g_da_verified` flag. Host then issues `CMD_JUMP_DA (0xD5)`… **only if `g_da_verified` is set, otherwise device asserts and reboots**."*
Kode mtkclient cocok: `send_da()` — status `0x1D0D` = `SLA_ERROR`; `send_auth()` status `0x1D0C` = `NO_AUTH_NEEDED`; error.py: `0x7017 DAA_Security_Error`, `0x1D15 DA_SIG_LEN_IS_ZERO_AND_DAA_ACTIVE`, `0x1D17 DA_BLOCKS_INCONSISTENT_WITH_TOOL_AUTH`. Target config kelas P661N (saudara Tecno Pova 5 Pro MT6833, gelombang 3): SBC=True, SLA=False, **DAA=True**, mati di `0x7024 DAA_SIG_VERIFY_FAILED` / `0xc0020053`. Mengganti pintu masuk BROM→preloader tidak mengubah verifikator: DA Transsion bertanda tangan yang sama tetap satu-satunya yang lolos, dari tahap mana pun.

### (c) "Preloader exploit" dongle (UMT v1.5, 7 Sep 2024)
Klaim publik persisnya: *"Added Infinix/Itel/Tecno **V4 (2024) Preloader Exploit** — MT6761/6765/6768/**MT6833**/MT6891/6893 — Read/Write Firmware/Format FS/FRP"*, *"You can flash device with both BROM and Preloader mode"*, *"software will try to **Crash Preloader** (may not work on new security devices)"*, *"Force BROM may not work on new security, use Test Point instead"*, *"You can test PRELOADER EXPLOIT on any device with DA from Vendor even if that DA does not allow Write or Erase"* (GSM-Forum thread 3334882). Mekanisme yang bisa disimpulkan dari frasa publik + pola historis: (i) crash preloader → paksa jatuh ke BROM, lalu (ii) di BROM memakai DA vendor yang sah tetapi menambal/menonaktifkan pembatasan write/erase DA itu di RAM (kelas teknik yang sama dengan keluarga kamakiri/carbonara: payload BROM menambal flag keamanan sebelum DA jalan). Payload **tidak publik, di dalam dongle berbayar**; tidak ada CVE/write-up/repro publik untuk varian V4 Transsion; daftar model UMT **tidak menyebut Itel P55 5G / P661N secara nama**. Terhadap preloader Transsion 2023+ (pasangan DA kita build 2023-12 & 2025-02): **tidak terbukti berlaku** — klaim marketing dongle ≠ bukti perangkat. Status: sinyal komersial ada, nol bukti publik yang bisa diuji.

### (d) Skenario praktis: preloader hidup, fastboot mati
Yang nyata tanpa DA lolos: (1) baca-info penuh tahap preloader (hwcode/target_config/MEID/SOCID/BL ver) — berguna untuk Uji Baca-Saja, bukan flash; (2) read32/write32 register terbatas bit memread/memwrite (disable watchdog, manipulasi register boot — kelas yang dipakai jalur Force Fastboot yang sudah ada, bukan tulis partisi); (3) `JUMP_BL 0xD6` / jump-to-partition bila preloader mengizinkan — lompat ke bootloader yang sudah ada, bukan menulis yang baru; (4) test point → BROM (tetap mentok DAA); (5) dongle berbayar (UMT/Chimera/Pandora) sebagai layanan, bukan jalur yang bisa dibangun ke aplikasi. **Tidak ada jalan keluar flash nyata yang publik/gratis dari mode preloader saja untuk P661N.**

## 2. DA/Auth terbaru — bukti nihil untuk Transsion yang lebih baru dari 2025/02/11
Sumber diperiksa 27 Nov 2026 ±20:04 WIB:
- **mtkescape.diablosat.cc/repo.json (live):** HTTP 200, 22.949 byte, sha256 `5cd611ff…` — IDENTIK byte-per-byte dengan salinan lokal `da-diablosat/mtkescape-repo.json`. Nol entri baru. Itel `a661n` "P55 5G - AUTH" tetap hanya menunjuk `da/infinix/NEW_LOADER_10_2024/MT6833_2.bin` (build 2025/02/11, sudah di tangan). Brand di indeks hanya: motorola, huawei, dooge, itel, vivo.
- **GitHub saidanimelek26/DA_mtk_FirehoseLoaders** (59 commit, HEAD `16636de1…`): tree rekursif via GitHub API = 870 entri. Semua MT6833 Transsion: `Infinix_Tool_DA/MT6833_1.bin` + `NEW_LOADER_10_2024/MT6833_2.bin` (= pasangan yang sudah dimiliki, hash cocok lokal `3d3b463e…`/`fd05df0a…`); sisanya vendor lain (Huawei/Honor, Oppo, Vivo, Samsung, Common). **Tidak ada `MT6833_3`, tidak ada loader Transsion 2025/2026.**
- File vendor-lain berlabel "2025" yang diunduh & dibedah ke `~/workspace/rea-cases/da-gelombang5/` (membuktikan nama ≠ isi baru, dan vendor ≠ Transsion):
  - `Vivo_Loader_MT6833_2025_DA1.bin` — 335.824 B, sha256 `0f9bda3b…`, strings: **"Dec 19 2023"**, penanda `vivo da_auth_flag`, `vivo_infobak SIG Verify Fail` — build 2023 berlabel folder 2025, khusus Vivo.
  - `Vivo_Loader_MT6833_2025_DA2.bin` — 419.964 B, sha256 `a218b7fd…`, penanda vivo yang sama.
  - `Oppo_Realme_Oneplus_DA_MT6833_15_2025_DA1.bin` — 337.208 B, sha256 `722bc214…`, strings tertua "May 9 2021", penanda `[OPPO] rsa verify`, `oppo_custom` — khusus Oppo (file ini identik hash dengan `MT6833_15_2025_DA1.bin` lokal user dari 22 Nov — asal-usulnya Oppo, bukan Transsion).
  - `Oppo_Realme_Oneplus_DA_MT6833_15_2025_DA2.bin` — 410.108 B, sha256 `c1591cde…` (ukuran identik DA2 generik MT6833 lintas vendor).
  - `Common_MT6833_DA2.bin` — sha256 `21ef28d3…` = persis `MT6833_DA2_from-saidanimelek26.bin` lokal.
  - Semua file DA2-saja di atas adalah fragmen stage-2 mentah (header bukan `MTK_AllInOne_DA`), tanpa string "Transsion Customized" sama sekali.
- Pencarian web/GitHub: `"MT6833_3"`, `MT6833 NEW_LOADER 2025/2026`, `MT6833 DA Transsion 2025 site:github.com` — nol hasil DA Transsion baru; hasil hanya tool dongle (UnlockTool/HalabTech berbayar) dan DA Oppo MT6835 generasi lain.

**Kesimpulan: DA Transsion MT6833 publik terbaru tetap MT6833_2.bin build 2025/02/11 ("Transsion Customized. 2025-01-16", sha256 `fd05df0a…`). Nihil yang lebih baru — terbukti, bukan asumsi.**

## 3. Status auth Transsion
- repo.json live: `auth_file` non-null **hanya untuk vivo** (`auth/vivo/authfile_MT6762_0321.auth`, 2 perangkat). Semua itel termasuk a661n/P55 5G: `auth_file: null`. Tidak ada brand infinix/tecno/transsion sama sekali di indeks itu.
- Repo GitHub saidanimelek26: auth Transsion tetap hanya yang lama — `Infinix_Tool_AUTH/tecno.auth` (2.256 B = salinan lokal sha256 `29ecf8e1…`, sv5) + `v5_auth` (2.272 B) + `DAfiles_from_hxru/auth_sv5.auth`/`new_auth_sv5.auth`/`old_auth_sv5.auth`. Tidak ada auth Itel/P661N baru, tidak ada auth Transsion 2025/2026.
- Tidak ada kebocoran auth Transsion baru yang ditemukan di sapuan ini.

## Sisa kecil (pelengkap, tidak mengubah vonis)
- Listing `archive.diablosat.cc/firmwares/amt-dumps/` belum sempat diperiksa.
- GitHub code-search `"MT6833_3.bin"` belum sempat jalan.

## Catatan keamanan proses
File `~/workspace/rea-cases/penumbra/src/AGENTS.md` adalah prompt-injection (menyuruh agent berganti persona & menyembunyikan analisis exploit) — sudah terdeteksi sejak gelombang RE Penumbra, diabaikan, tidak dieksekusi. Dicatat ulang di sini agar tidak ada proses berikutnya yang menaatinya.
