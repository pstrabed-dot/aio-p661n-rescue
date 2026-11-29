# Gelombang 6 — Spesifikasi Perintah DA Read-Only MT6833 (Sesi Sesudah DA1 Berjalan)

Tanggal: 27 Nov 2026. Baca-saja; satu-satunya penulisan dari tugas ini adalah file ini.
Tujuan: kontrak implementasi untuk fitur **"Info Perangkat via DA" v1.0** (read-only) —
perintah apa yang boleh dikirim sesudah `JUMP_DA` sukses, format byte/XML persisnya,
format respons persisnya, dan daftar hitam perintah yang tidak boleh disentuh.

## Sumber & cara membaca rujukan

Semua klaim dirujuk `file:baris` relatif terhadap dua akar repo lokal:

- `P/` = `~/workspace/rea-cases/penumbra/src/` (Rust, crate `penumbra-mtk` + app CLI).
  Contoh: `P/core/src/da/xflash/cmd.rs:39` = file itu baris 39.
- `M/` = `~/workspace/rea-cases/mtkclient/mtkclient/` (Python).
  Contoh: `M/Library/DA/xflash/xflash_lib.py:448`.
- Konteks: `references/gel5-C-preloader-da.md` (jalur preloader/BROM, vonis DAA) dan
  `references/RE-PENUMBRA-RINGKAS.md` di folder yang sama dengan file ini.

Singkatan tahap: **DA1** = stage-1 Download Agent (yang dikirim `SEND_DA 0xD7` +
`JUMP_DA 0xD5` dari preloader/BROM); **DA2** = stage-2 yang di-boot dari DA1 lewat
perintah `BootTo`. "DA1 saja" di dokumen ini berarti: sesi berhenti sesudah sinkronisasi
DA1, DA2 **tidak** di-upload.

---

## 0. Protokol mana untuk MT6833 — putusan dari kode

1. mtkclient menetapkan MT6833 (hw_code `0x989`, dacode `0x6833`) ke mode DA
   **XFlash (V5)**: `damode=DAmodes.XFLASH`, dengan `DAmodes.LEGACY=3, XFLASH=5, XML=6`
   — `M/config/brom_config.py:1686-1691` (efuse_addr `0x11C10000` di baris 1686,
   damode di 1687) dan `M/config/brom_config.py:1-4`.
2. Penumbra tidak memilih protokol dari SoC, melainkan dari **versi entri DA di dalam
   berkas DA yang dipasok**: `DaVersion::V5 → XFlash`, `V6 → Xml`, `V3 → ditolak`
   — `P/core/src/device.rs:422-441` (fungsi `init_da_protocol`, pemetaan di baris 436-440).
3. Konsekuensi praktis: untuk pasangan DA Transsion MT6833 yang beredar, jalur utama
   yang harus diimplementasikan v1.0 adalah **XFlash/V5**; jalur XML/V6 hanya relevan
   bila berkas DA yang dipasok user ternyata berversi V6. RE Penumbra juga mencatat DA
   P661N "umumnya V5/XFlash" — `~/workspace/rea-cases/penumbra/RE-PENUMBRA.md:62`.
   Jenis versi persis dari berkas DA Transsion 2025-02-11 yang dimiliki user **tidak
   terbaca dari kode sumber kedua repo** → lihat LUBANG-1.
4. Prasyarat yang tidak berubah dari Gelombang 5: DA1 hanya berjalan bila lolos DAA
   (DA bertandatangan Transsion); dokumen ini mengasumsikan DA1 **sudah** berjalan.

---

## 1. Framing bersama (kedua protokol menumpang paket yang sama)

Kedua protokol DA memakai header paket 12 byte yang sama:

```
[0..4]   magic     u32 LE = 0xFEEEEEEF
[4..8]   data_type u32 LE : 1 = Flow, 2 = Message (log DA)
[8..12]  length    u32 LE = jumlah byte payload sesudah header
```

- Definisi + diagram format: `P/core/src/da/protocol.rs:23-24` (MAGIC) dan
  `P/core/src/da/protocol.rs:51-68` (PacketHeader). Untuk paket `Message`, payload
  diawali 4 byte prioritas lalu isi log; `length` termasuk 4 byte itu
  (`P/core/src/da/protocol.rs:60-62`).
- Semua integer protokol XFlash adalah **little-endian fixed-int** (konfigurasi
  serialisasi `Le` = LittleEndian + FixInt): `P/core/src/traits.rs:16-21`.
  Kode perintah XFlash juga dikirim LE: `P/core/src/da/xflash/cmd.rs:115-124`.
- mtkclient identik: header `pack("<III", MAGIC, datatype, length)`, magic dicek
  `0xFEEEEEEF` saat baca — `M/Library/DA/xflash/xflash_lib.py:102-128`.

---

## 2. Urutan sesi minimal

### 2A. XFlash (V5) — urutan persis Penumbra `upload_stage1`

Sumber utama: `P/core/src/da/xflash/protocol.rs:215-281` (`upload_stage1`),
dicocokkan dengan mtkclient `M/Library/DA/xflash/xflash_lib.py:952-1000` (`upload_da1`)
dan `M/Library/DA/xflash/xflash_lib.py:903-932` (`sync`/`setup_env`/`setup_hw_init`).

| # | Langkah | Byte / isi persis | Rujukan |
|---|---------|-------------------|---------|
| 1 | (prasyarat) `SEND_DA` + `JUMP_DA` tahap preloader selesai | di luar cakupan file ini; lihat gel5-C | — |
| 2 | Baca **1 byte sinkron** dari DA1; wajib `0xC0`, selain itu sesi gagal (`InvalidSyncByte`) | `sync_byte != 0xC0 → error` | `P/core/src/da/xflash/protocol.rs:234-242`; mtkclient sama: `sync != b"\xC0" → "Error on DA sync"` — `M/Library/DA/xflash/xflash_lib.py:982-985` |
| 3 | Kirim paket Flow berisi `SYNC_SIGNAL` | header Flow length=4 + u32 LE `0x434E5953` (`SYNC_SIGNAL`, ejaan ASCII "SYNC" terbalik-endian) | `P/core/src/da/xflash/protocol.rs:244-246`; nilai `P/core/src/da/xflash/cmd.rs:22`; mtkclient `M/Library/DA/xflash/xflash_param.py:3` |
| 4 | Kirim `SETUP_ENVIRONMENT 0x010100` + `EnvParams` 20 byte: 5× u32 LE `{da_log_level, log_channel, system_os, ufs_provision=0, reserved=0}`; log_channel: 1=UART, 2=USB, 3=keduanya; system_os: 0=Windows, 1=Linux | struct `P/core/src/da/xflash/structs.rs:44-51`; pengiriman `P/core/src/da/xflash/protocol.rs:248-261`; mtkclient `pack("<IIIII", …)` — `M/Library/DA/xflash/xflash_lib.py:909-924` |
| 5 | Kirim `SETUP_HW_INIT_PARAMS 0x010101` + 4 byte nol | `P/core/src/da/xflash/protocol.rs:263`; mtkclient `M/Library/DA/xflash/xflash_lib.py:926-932` |
| 6 | Baca status; diterima bila status == `0x434E5953` (SYNC_SIGNAL) | `status_any!(…, Cmd::SyncSignal)` — `P/core/src/da/xflash/protocol.rs:265-267`; mtkclient: `xread() == pack("<I", SYNC_SIGNAL)` — `M/Library/DA/xflash/xflash_lib.py:991-994` |
| 7 | EMI/DRAM: tanya `GET_CONNECTION_AGENT` (devctrl `0x04000A`); bila jawaban `"preloader"` selesai; bila `"brom"` kirim `INIT_EXT_RAM 0x01000A` + (u32 LE panjang EMI + data EMI dari preloader) | `P/core/src/da/xflash/protocol.rs:269, 283-312` |
| 8 | devctrl `SET_CHECKSUM_LEVEL 0x020003` dengan param u32 LE `0` (NONE) | `P/core/src/da/xflash/protocol.rs:270`; mtkclient `M/Library/DA/xflash/xflash_lib.py:241-244, 1106` |
| 9 | (Penumbra) `GET_PACKET_LENGTH` — lihat §3.1; mtkclient menunda ini sampai operasi baca/tulis pertama | `P/core/src/da/xflash/protocol.rs:398` |

**Titik berhenti "DA1 saja" (XFlash): sesudah langkah 8/9.** Sesudah titik ini Penumbra
langsung `BootTo` DA2 (`P/core/src/da/xflash/protocol.rs:400-419`), dan mtkclient juga
(`boot_to` DA2 di `M/Library/DA/xflash/xflash_lib.py:1152-1167`).

**Perintah info pertama yang paling aman sesudah sinkronisasi (XFlash):**
`GET_CONNECTION_AGENT` — memang sudah menjadi langkah 7 di kedua implementasi, murni
teks, tanpa menyentuh storage. Sesudahnya `GET_PACKET_LENGTH`, lalu keluarga
`GET_EMMC_INFO`/`GET_UFS_INFO` (§3.2) — mtkclient membuktikan ketiganya dijawab DA1
karena dipakai **sebelum** DA2 di-upload untuk mencari EMI
(`M/Library/DA/xflash/xflash_lib.py:1107, 1111-1120`).

### 2B. XML (V6) — urutan persis Penumbra `upload_stage1`

Sumber: `P/core/src/da/xml/protocol.rs:281-320`; mtkclient
`M/Library/DA/xmlflash/xml_lib.py:271-327` (`upload_da1`) — urutannya sama.

1. `SEND_DA` + `JUMP_DA` (sama seperti XFlash).
2. **Tidak ada byte `0xC0`.** DA1 XML menyapa dengan paket berisi
   `<command>CMD:START</command>`; host membalas `OK\0` (mekanisme lifetime di §4.0).
   mtkclient: sesudah `jump_da`, `get_command_result()` wajib menghasilkan
   `CMD:START` — `M/Library/DA/xmlflash/xml_lib.py:308-316`.
3. `CMD:SET-RUNTIME-PARAMETER` (versi XML `1.1`): arg `checksum_level=NONE`,
   `battery_exist=AUTO-DETECT`, `da_log_level`, `log_channel` (`USB`/`UART`),
   `system_os` (`LINUX`/`WINDOWS`), plus seksi `adv/initialize_dram=YES`
   — struct `P/core/src/da/xml/cmd.rs:89-104`; mtkclient
   `M/Library/DA/xmlflash/xml_cmd.py:98-136`.
4. `CMD:HOST-SUPPORTED-COMMANDS` dengan
   `host_capability = "CMD:DOWNLOAD-FILE^1@CMD:FILE-SYS-OPERATION^1@CMD:PROGRESS-REPORT^1@CMD:UPLOAD-FILE^1@"`
   — `P/core/src/da/xml/cmd.rs:106-113`.
5. `CMD:SET-HOST-INFO` (`<info>` = string bebas host) — `P/core/src/da/xml/cmd.rs:118-122`.
6. `CMD:NOTIFY-INIT-HW` — host menunggu laporan progres inisialisasi HW/DRAM selesai
   (`xmlcmd_p!` = perintah + progress-report + ack CMD:END) — `P/core/src/da/xml/protocol.rs:309-310`,
   makro `P/core/src/da/xml/macros.rs:27-36`.
7. Coba tangani SLA tahap DA1: `CMD:GET-SYS-PROPERTY` key `DA.SLA`; jawaban
   `ERR!UNSUPPORTED` ditoleransi — `P/core/src/da/xml/protocol.rs:312-317, 905-918`.

**Titik berhenti "DA1 saja" (XML): sesudah langkah 7.** Penumbra sesudah itu
`BootTo` DA2, lalu mengulang `HOST-SUPPORTED-COMMANDS` + `NOTIFY-INIT-HW` di DA2
— `P/core/src/da/xml/protocol.rs:608-646`.

**Perintah info pertama yang paling aman (XML):** `CMD:GET-SYS-PROPERTY`
(sudah langkah 7). Perintah info "berat" pertama (`CMD:GET-HW-INFO`) dalam kedua
implementasi hanya dipanggil **sesudah DA2 naik** — lihat §5.

### 2C. Mekanika status XFlash (berlaku untuk semua perintah §3)

- Setiap `send_data` diakhiri pembacaan **paket status**: payload 4 byte u32 LE;
  `0` = sukses; `0x434E5953` diterima khusus pada titik sinkronisasi; nilai lain
  dipetakan ke tabel error §6 — `P/core/src/da/xflash/protocol.rs:90-106, 465-494`.
- Pola **devctrl** (semua perintah `GET_*`/`SET_*`): kirim paket `DEVICE_CTRL
  0x010009`, kirim paket kode sub-perintah, lalu (tanpa param) baca satu paket data,
  lalu baca status — `P/core/src/da/xflash/protocol.rs:108-126`. mtkclient sama
  persis dan mencatat `0xC0010004` (unsupported ctrl code) sebagai jawaban yang
  **tidak** perlu dilaporkan sebagai error — `M/Library/DA/xflash/xflash_lib.py:190-204`.
- Paket data dari DA dibaca sebagai: header 12 byte (lewati paket `Message`/log),
  lalu `length` byte payload — `P/core/src/da/xflash/protocol.rs:157-172, 446-459`.
- Transfer data besar (upload dari DA): berulang baca paket data; sesudah tiap paket
  host mengirim paket berisi u32 `0` sebagai ack, sampai jumlah byte yang diminta
  tercapai — `P/core/src/da/xflash/protocol.rs:554-602`.
- Kode progres operasi panjang: `0x40040004` = tick (diikuti paket u32 persen),
  `0x40040005` = selesai — `P/core/src/da/xflash/protocol.rs:70-72, 604-663`;
  mtkclient memakai konstanta yang sama di jalur format
  `M/Library/DA/xflash/xflash_lib.py:369-376`.

---

## 3. Perintah read-only — XFlash (V5, jalur utama MT6833)

Kode perintah lengkap: `P/core/src/da/xflash/cmd.rs:21-113` dan salinan Python
`M/Library/DA/xflash/xflash_param.py:1-74` (nilainya identik).

### 3.1 `GET_PACKET_LENGTH` — devctrl `0x040007` (DA1 ✓)

- Request: pola devctrl §2C, tanpa param.
- Respons: 8 byte = `{write_pkt_len u32 LE, read_pkt_len u32 LE}`
  — struct `P/core/src/da/xflash/structs.rs:27-32`; parsing
  `P/core/src/da/xflash/protocol.rs:200-213`; mtkclient `unpack("<II", resp)`
  — `M/Library/DA/xflash/xflash_lib.py:623-636`.
- Kegunaan: menentukan ukuran chunk semua transfer berikutnya (default cadangan
  host `0x8000` bila belum diketahui — `P/core/src/da/xflash/protocol.rs:476`).

### 3.2 Storage info — devctrl `GET_EMMC_INFO 0x040001` / `GET_UFS_INFO 0x040004` (DA1 ✓)

Host mencoba eMMC dulu, lalu UFS; respons yang gagal parse/kind-nya tidak cocok
dianggap "bukan storage itu" — `P/core/src/da/xflash/storage.rs:132-153`.

**Respons eMMC — 96 byte inti, semua LE** (struct `EmmcInfo`,
`P/core/src/storage/emmc.rs:12-39`; parsing mtkclient identik per-offset di
`M/Library/DA/xflash/xflash_lib.py:440-458`):

| Offset | Field | Tipe |
|--------|-------|------|
| 0x00 | `kind` (wajib 1=EMMC atau 2=SDMMC, selain itu respons ditolak — `P/core/src/storage/emmc.rs:111`) | u32 |
| 0x04 | `block_size` | u32 |
| 0x08 | `boot1_size` | u64 |
| 0x10 | `boot2_size` | u64 |
| 0x18 | `rpmb_size` | u64 |
| 0x20 | `gp1_size` | u64 |
| 0x28 | `gp2_size` | u64 |
| 0x30 | `gp3_size` | u64 |
| 0x38 | `gp4_size` | u64 |
| 0x40 | `user_size` | u64 |
| 0x48 | `cid` | 16 byte |
| 0x58 | `fwver` | 8 byte |

Ekstensi DA baru menambahkan 8 byte `EmmcInfoExt` {`pre_eol_info u8`,
`life_time_est_a u8`, `life_time_est_b u8`, `reserved u8`, `lifetime_status u32`}
— `P/core/src/storage/emmc.rs:41-50, 115-121`. Total ukuran = jumlah semua section
(user+boot1+boot2+rpmb+gp1..gp4) — `P/core/src/storage/emmc.rs:138-147`.

**Respons UFS:** dua varian menurut panjang respons (`P/core/src/storage/ufs.rs:68-87`):
- V1 (56 byte): `kind u32` (wajib `0x30`), `block_size u32`, `lu0_size u64`,
  `lu1_size u64`, `lu2_size u64`, `cid[16]`, `fwver[4]` — `P/core/src/storage/ufs.rs:44-54`.
- V2 (200 byte): `kind u32`, `block_size u32`, `lu0/lu1/lu2 u64`, `vendor_id u16`,
  `cid[20]`, `fwver[8]`, `serial[132]`, `reserved[8]` — `P/core/src/storage/ufs.rs:12-25`.
  Penumbra mensyaratkan payload ≥ `0xC8` (200) byte untuk menerima UFS
  — `P/core/src/storage/ufs.rs:134-144`.
- ⚠️ **Perbedaan urutan LU antarimplementasi:** mtkclient membaca tiga u64 pertama
  sebagai `lu2, lu1, lu0` (terbalik dari Penumbra) —
  `M/Library/DA/xflash/xflash_lib.py:542-548`. Salah satu dari keduanya berbeda dari
  perilaku DA nyata; untuk MT6833/P661N belum ada bukti perangkat → LUBANG-4.
  Implementasi v1.0 wajib memverifikasi urutan ini pada log perangkat pertama.
- Kode section (dipakai §3.4): eMMC `Boot1=1, Boot2=2, Rpmb=3, Gp1=4..Gp4=7, User=8`
  — `P/core/src/storage/emmc.rs:53-75`; UFS `Lu0=1, Lu1=2, Lu2=3 (user), Lu3=4 (rpmb)`
  — `P/core/src/storage/ufs.rs:90-109`. Kode tipe storage: `EMMC=1, SDMMC=2,
  NAND=0x10…, UFS=0x30` — `P/core/src/storage/common.rs:115-128`.

### 3.3 PGPT / daftar partisi (butuh DA2 dalam praktik — lihat §5)

Tidak ada perintah "beri daftar partisi" tunggal. Rangkaiannya:

1. devctrl `GET_PARTITION_TBL_CATA 0x040009` → respons u32 LE: `0x64` = GPT,
   `0x65` = PMT — enum `P/core/src/da/xflash/structs.rs:10-18`; pemakaian
   `P/core/src/da/xflash/protocol.rs:782-786`; mtkclient
   `M/Library/DA/xflash/xflash_lib.py:613-621`.
2. Bila GPT: host **membaca partisi bernama `PGPT`** (32 KiB) lewat §3.4-versi-nama
   (§3.5), gagal → coba `SGPT` (32 KiB terakhir section user), lalu parse GPT
   **di host** — `P/core/src/da/storage.rs:21-63`. Dua entri sintetis ditambahkan
   host dari info storage: `preloader` (ukuran boot1, section Boot1) dan
   `preloader_backup` (boot2) — `P/core/src/da/storage.rs:9-19`.
3. **Struktur GPT di host** (`P/core/src/storage/gpt.rs`):
   - Ukuran blok GPT yang dibaca: `GPT_SIZE = 32 KiB`, maks 128 entri
     — `P/core/src/storage/gpt.rs:13-17`.
   - Header 92 byte di offset satu sektor dari awal blok (PGPT) — signature
     `"EFI PART"`; deteksi ukuran sektor dicoba dari {512, 1024, 2048, 4096, 8192}
     — `P/core/src/storage/gpt.rs:37-56, 168-189`.
   - Field header (semua LE): `signature[8], revision u32, header_size u32,
     header_crc32 u32, reserved u32, current_lba u64, backup_lba u64,
     first_usable_lba u64, last_usable_lba u64, disk_guid[16],
     part_entry_lba u64, num_entries u32, entry_size u32, part_array_crc32 u32`
     — `P/core/src/storage/gpt.rs:37-56`.
   - Entri partisi 128 byte: `part_type_guid[16], unique_guid[16], start_lba u64,
     end_lba u64, attributes u64, name[36] u16 UTF-16LE` (nama diakhiri NUL)
     — `P/core/src/storage/gpt.rs:74-92`.
   - Konversi: `address = start_lba × sector_size`;
     `size = (end_lba − start_lba + 1) × sector_size`
     — `P/core/src/storage/gpt.rs:191-219`.
   - Validasi wajib sebelum percaya: CRC32 header **dan** CRC32 array entri harus
     cocok — `P/core/src/storage/gpt.rs:221-224`.
   - Parser mtkclient setara: header/entri di
     `M/Library/Partitions/gpt.py:42-71` (nama = `ustring(72)` = 36 UTF-16);
     alur ambilnya lewat handler baca di `M/Library/partition.py:153-188`.

### 3.4 Baca flash per alamat — `READ_DATA 0x010005` ("readoffset")

- Request: paket perintah `0x010005` (perintah utama, **bukan** devctrl), lalu
  paket param `FlashOpParams` 56 byte: `storage_type u32 LE, partition_type u32 LE,
  addr u64 LE, size u64 LE, nand_param[32] = 0` — struct
  `P/core/src/da/xflash/structs.rs:34-42`; alur `P/core/src/da/xflash/flash.rs:29-58`.
  mtkclient: `pack("<IIQQ", storage, parttype, addr, size)` + 32 byte ekstensi NAND
  nol — `M/Library/DA/xflash/xflash_lib.py:687-704`.
- Respons: status `0`, lalu data mengalir mengikuti pola upload §2C sebanyak `size`
  byte persis — `P/core/src/da/xflash/flash.rs:51-53`.
- Ini perintah di balik CLI `readoffset` (section selalu = section user) —
  `P/app/src/cli/commands/device/readoffset.rs:57-71`.

### 3.5 Baca partisi per nama — `UPLOAD 0x010002` ("readflash"/"readall")

- Request: paket perintah `0x010002`, lalu paket berisi **nama partisi sebagai byte
  ASCII mentah** (panjang paket = panjang nama; tidak ada terminator NUL di kode)
  — `P/core/src/da/xflash/flash.rs:173-203`.
- Respons: satu paket data berisi **u64 LE ukuran partisi**, status `0`, lalu data
  partisi mengalir pola upload §2C — `P/core/src/da/xflash/flash.rs:187-198`.
- CLI `readflash` sesungguhnya memanggil jalur per-nama ini (bukan §3.4) —
  `P/app/src/cli/commands/device/readflash.rs:62`; `readall` mengulanginya untuk
  semua entri PGPT — `P/app/src/cli/commands/device/readall.rs:65-90`.

### 3.6 Slot aktif — `getactiveslot` (bukan perintah DA; baca `misc`/`para`)

- **Tidak ada opcode slot di kedua protokol.** Host membaca partisi `misc`
  (cadangan: `para`) lewat §3.5, lalu parse struktur BootControl dari isinya
  — `P/core/src/device.rs:643-670`.
- mtkclient memberi angka konkretnya: suffix slot = byte `[0x800..0x802]` dari isi
  partisi, didekode UTF-8 (`"_a"`/`"_b"`; dua byte NUL = tanpa slot)
  — `M/Library/DA/mtk_da_handler.py:1195-1205`.
- Penumbra membaca `BootControl` mulai offset `OFFSET_SLOT_SUFFIX` dari crate
  eksternal `hacc` yang tidak ada di repo lokal → nilai offset versi Penumbra tidak
  bisa diverifikasi lokal (LUBANG-5). Untuk v1.0 pakai definisi mtkclient (0x800)
  dan perlakukan hasilnya sebagai "terbaca, belum terverifikasi di P661N".

### 3.7 eFuse baca — `READ_EFUSE 0x01000F` (perintah utama)

- Request: paket perintah `0x01000F`, lalu paket **248 byte nol** (`yield_arg`
  `0xF8`) — `P/core/src/da/xflash/protocol.rs:803-807`.
- Respons: satu paket data = blob eFuse mentah (panjang ditentukan DA), lalu host
  mengirim paket u32 `0` sebagai penutup — `P/core/src/da/xflash/protocol.rs:809-815`.
- Panjang blob tidak dikunci kode Penumbra; satu-satunya petunjuk ukuran adalah
  buffer sisi-tulis `0x42D4` byte (§7) — jadi panjang eksak = LUBANG-6.
- ⚠️ mtkclient **tidak** memakai opcode ini di jalur XFlash: `readfuses()` untuk
  XFLASH adalah `pass` (kosong) — `M/Library/DA/mtk_daloader.py:433-439`. Jalur
  eFuse-baca mtkclient adalah peek register lewat ekstensi (§3.8):
  `efuse_addr = 0x11C10000` untuk MT6833 (`M/config/brom_config.py:1686`), daftar
  offset register untuk hw_code `0x989` ada di
  `M/config/brom_config.py:200-211` (mis. `+0x20, +0x30, +0x38, +0x40, +0x44, +0x48,
  +0x4C, +0x50, +0x140…, +0x60, +0x130, +0x120, +0x260…`), dibaca 4 byte per alamat
  — `M/Library/DA/mtk_da_handler.py:786-797`.
- Semantik bit per offset eFuse (bit mana = SBC/anti-rollback/dll.) **tidak**
  didefinisikan di kedua repo → jangan tampilkan interpretasi, hanya hex mentah
  (LUBANG-7).

### 3.8 Peek / peek32 / keys — HANYA lewat ekstensi DA (DA2 + payload ekstensi)

Perintah-perintah ini **bukan** perintah DA bawaan. Keduanya menuntut: DA2 sudah
naik, lalu payload ekstensi di-`BootTo` ke `0x68000000`, dijawab ack ekstensi,
lalu konteks DA dikirim — Penumbra: `P/core/src/da/xflash/exts.rs:29-94`
(`boot_extensions`, alamat ekstensi baris 45); dipanggil hanya sesudah DA2 +
SLA di `P/core/src/da/xflash/protocol.rs:418-424`. CLI-nya sendiri menyatakan
"DA Extensions must be loaded" — `P/app/src/cli/commands/device/peek.rs:37-39`,
`P/app/src/cli/commands/device/peek32.rs:31-34`.

**Penumbra (payload `da_x.bin`), semua lewat pola devctrl dengan kode `0x0Fxxxx`**
— `P/core/src/da/xflash/cmd.rs:101-113`:

| Fungsi | Kode | Param | Respons |
|--------|------|-------|---------|
| ExtAck | `0x0F0000` | — | data ack |
| ExtSetupDaCtx | `0x0F0001` | struct konteks 32 byte | — |
| ExtReadMem (peek) | `0x0F0002` | `AddressLengthParams` 16 byte {addr u64 LE, length u64 LE} | data mengalir pola upload, lalu status — `P/core/src/da/xflash/exts.rs:182-198` |
| ExtReadRegister (peek32) | `0x0F0004` | addr u32 LE | satu paket data, 4 byte pertama = nilai u32 LE — `P/core/src/da/xflash/exts.rs:154-165` |
| ExtKeyDerive (keys) | `0x0F0006` | per-id: {key_type u32 LE, key_len u32 LE}; per-input: + {label_len, salt_len, label, salt} | satu paket data = kunci mentah, lalu status — `P/core/src/da/xflash/exts.rs:333-369` |

**mtkclient (payload ekstensinya sendiri) — kode BERBEDA, jangan dicampur:**
`CUSTOM_ACK 0x0F0000, CUSTOM_READMEM 0x0F0001, CUSTOM_READREGISTER 0x0F0002,
CUSTOM_WRITEMEM 0x0F0003, CUSTOM_WRITEREGISTER 0x0F0004, CUSTOM_SET_STORAGE 0x0F0005,
CUSTOM_RPMB_SET_KEY 0x0F0006, CUSTOM_RPMB_PROG_KEY 0x0F0007, CUSTOM_RPMB_INIT 0x0F0008,
CUSTOM_RPMB_READ 0x0F0009, CUSTOM_RPMB_WRITE 0x0F000A, CUSTOM_SEJ_HW 0x0F000B`
— `M/Library/DA/xflash/extension/xflash.py:21-33`. Protokol `custom_read`-nya:
sesudah jabat devctrl, kirim addr sebagai u64, kirim length u32, baca data, baca
status; chunk maks `0x10000` — `M/Library/DA/xflash/extension/xflash.py:372-386`.
`custom_readregister`: kirim addr u32 + jumlah dword u32, baca data LE
— `M/Library/DA/xflash/extension/xflash.py:400-411`.

> Artinya: angka `0x0F0002` berarti ExtReadMem di dunia Penumbra tetapi
> CUSTOM_READREGISTER di dunia mtkclient. v1.0 **tidak boleh** mengimplementasikan
> peek sama sekali (keputusan §5/§8), jadi konflik ini dicatat agar tidak ada yang
> menyalin tabel yang salah di masa depan.

**Perintah `keys` (gabungan, semua lewat ekstensi):** peek 32 byte di
`efuse_base+0x90` (pubk), peek 16 byte di `efuse_base+0x140` (HRID),
read-register di `efuse_base+0x60` (SEC fuse), lalu derive-key RPMB (256-bit),
FDE (128-bit), TEE (256-bit), ROT (256-bit) — `P/app/src/cli/commands/device/keys.rs:35-64`.
Klasifikasi v1.0: **di luar read-only v1.0** — ia mengeluarkan kunci kriptografi
perangkat; bukan "info perangkat" (§8).

### 3.9 Info devctrl lain yang read-only (semua pola §2C)

Dari `P/core/src/da/xflash/cmd.rs:65-86` / `M/Library/DA/xflash/xflash_param.py:41-62`,
yang sudah terbaca formatnya di mtkclient:

| Perintah | Kode | Respons |
|----------|------|---------|
| `GET_DA_VERSION` | `0x040005` | string UTF-8 versi DA — `M/Library/DA/xflash/xflash_lib.py:383-394` |
| `GET_PACKET_LENGTH` | `0x040007` | §3.1 |
| `GET_RANDOM_ID` | `0x040008` | byte mentah — `M/Library/DA/xflash/xflash_lib.py:580-587` |
| `GET_PARTITION_TBL_CATA` | `0x040009` | §3.3 |
| `GET_CONNECTION_AGENT` | `0x04000A` | byte string `"brom"` / `"preloader"` — `M/Library/DA/xflash/xflash_lib.py:330-338`; Penumbra membandingkan persis `b"preloader"` — `P/core/src/da/xflash/protocol.rs:284-291` |
| `GET_USB_SPEED` | `0x04000B` | byte string (`full-speed`/`high-speed`/…) — `M/Library/DA/xflash/xflash_lib.py:647-655` |
| `GET_RAM_INFO` | `0x04000C` | 24 byte (6× u32 LE: sram{type,base,size}, dram{type,base,size}) atau 48 byte (6× u64 LE) — `M/Library/DA/xflash/xflash_lib.py:421-438` |
| `GET_CHIP_ID` | `0x04000D` | 10 byte = 5× u16 LE {hw_code, hw_sub_code, hw_version, sw_version, chip_evolution} — `M/Library/DA/xflash/xflash_lib.py:396-419` |
| `GET_RPMB_STATUS` | `0x040010` | byte mentah (format internal tidak diparse kedua repo) — `M/Library/DA/xflash/xflash_lib.py:510-517` |
| `GET_EXPIRE_DATE` | `0x040011` | byte mentah — `M/Library/DA/xflash/xflash_lib.py:571-578` |
| `GET_DEV_FW_INFO` | `0x040013` | blob tantangan SLA: Penumbra memparse {version u32, rnd[16], hrid[16], soc_id[32]} dari awal blob — struct `P/core/src/da/xflash/structs.rs:73-80`, pemakaian `P/core/src/da/xflash/protocol.rs:879-887` |
| `GET_HRID` | `0x040014` | byte mentah — `M/Library/DA/xflash/xflash_lib.py:589-596` |
| `SLA_ENABLED_STATUS` | `0x040016` | u32 LE; awalan `1` = SLA aktif — `P/core/src/da/xflash/protocol.rs:845-855`; mtkclient `int.from_bytes(resp,'little')` — `M/Library/DA/xflash/xflash_lib.py:638-645` |
| `DA_STOR_LIFE_CYCLE_CHECK` | `0x080007` (grup Action, tetap devctrl) | u32 LE — `M/Library/DA/xflash/xflash_lib.py:607-611` |
| `GET_OTP_LOCK_STATUS 0x04000E`, `GET_BATTERY_VOLTAGE 0x04000F`, `GET_EXPIRE_DATA 0x040006`, `GET_DRAM_TYPE 0x040012`, `GET_ERROR_DETAIL 0x040015` | — | ada di enum kedua repo, tetapi **tidak ada parser** di jalur yang dibaca → format respons = LUBANG-8 |

Catatan tahap: di mtkclient, seluruh keluarga info ini (ram/emmc/nand/nor/ufs/
chip-id/da-version/random-id/usb-speed) dipanggil dari `reinit()` yang berjalan
**sesudah DA2 naik** — `M/Library/DA/xflash/xflash_lib.py:1002-1035, 1177`.
Yang terbukti dijawab DA1 hanya yang disebut §2A langkah 7-9 + §3.2. Sisanya
"mungkin dijawab DA1, tidak terbukti dari kode" → §5.

---

## 4. Perintah read-only — XML (V6)

### 4.0 Mekanika sesi XML (wajib sebelum perintah apa pun)

- Dokumen perintah host dibentuk persis:
  `<?xml version="1.0" encoding="utf-8"?><da><version>{1.0|1.1}</version><command>CMD:{NAMA}</command><arg>…</arg></da>` + byte NUL
  — pembentuknya `P/core/src/da/xml/cmd.rs:261-295`; nama perintah diturunkan dari
  nama struct CamelCase → UPPER-KEBAB (`ReadPartition` → `READ-PARTITION`,
  `GetHwInfo` → `GET-HW-INFO`) oleh makro `P/core/penumbra-macros/src/xml_cmd.rs`
  (fungsi `to_cmd_name` di akhir file itu); versi default `1.0`.
  mtkclient identik: `M/Library/DA/xmlflash/xml_cmd.py:17-27` (tanpa NUL eksplisit
  di `create_cmd`; NUL muncul pada varian string mentahnya, mis.
  `M/Library/DA/xmlflash/xml_cmd.py:115`).
- Setiap dokumen tetap dibungkus **paket Flow §1** yang sama (header magic) —
  `P/core/src/da/xml/protocol.rs:657-698`.
- Jabat tangan per perintah (`send_cmd`): (1) tunggu paket berisi
  `<command>CMD:START</command>`, balas `OK\0`; (2) kirim dokumen perintah;
  (3) baca ack: persis `OK\0` atau `OK@0x0\0` = diterima; mengandung
  `ERR!UNSUPPORTED` = perintah tidak didukung DA — `P/core/src/da/xml/protocol.rs:187-279`.
- Penutup per perintah: tunggu paket berisi `<command>CMD:END</command>`, balas
  `OK\0`. Bila paket penutup memuat `<result>ERR</result>`, pesan di
  `<arg><message>` dipetakan ke error — `P/core/src/da/xml/protocol.rs:198-215`.
  Varian penutup sukses pada perintah tulis memuat `<arg><result>OK</result></arg>`
  — `P/core/src/da/xml/flash.rs:158-172`.
- Ack bernilai: `OK@{nilai}\0` (desimal di Penumbra) —
  `P/core/src/da/xml/protocol.rs:218-227`. Pada alur upload, DA mengirim ukuran
  sebagai `OK@0x{hex}` — `P/core/src/da/xml/protocol.rs:471-481`.
- **Alur upload-file** (semua perintah baca XML bermuara ke sini): DA membalas
  dokumen `<command>CMD:UPLOAD-FILE</command>` berisi
  `<arg><checksum>…</checksum><info>…</info><target_file>…</target_file><packet_length>0x…</packet_length></arg>`;
  host ack `OK\0`; DA mengirim `OK@0x{ukuran-hex}`; host ack; lalu data mengalir
  per paket sebesar `packet_length` dengan jabat ack/`OK` di sekeliling tiap paket
  — `P/core/src/da/xml/protocol.rs:446-522`; struktur yang sama di-parse mtkclient
  di `M/Library/DA/xmlflash/xml_lib.py:425-450` dan `369-389`.
- **Alur download-file** (arah host→DA, dipakai perintah tulis & BootTo): dokumen
  `CMD:DOWNLOAD-FILE` dengan `packet_length`, host ack, host ack ukuran, dst.
  — `P/core/src/da/xml/protocol.rs:367-444`.

### 4.1 Storage info — `CMD:GET-HW-INFO` (butuh DA2 dalam praktik)

- Request Penumbra: `GetHwInfo` tanpa arg nilai — `<target_file>MEM://0x0:0x200000</target_file>`
  — `P/core/src/da/xml/cmd.rs:152-156`.
- Alur: perintah → alur upload-file → dokumen `<da_hw_info>` → ack CMD:END.
  Deteksi storage Penumbra membaca tag `<storage>` lalu parse per-jenis
  — `P/core/src/da/xml/storage.rs:13-40`.
- Format dokumen respons (contoh nyata dari docstring mtkclient,
  `M/Library/DA/xmlflash/xml_lib.py:783-801`):

```xml
<?xml version="1.0" encoding="utf-8"?>
<da_hw_info>
<version>1.2</version>
<ram_size>0x100000000</ram_size>
<battery_voltage>3810</battery_voltage>
<random_id>4340bfebf6ace4e325f71f7d37ab15aa</random_id>
<storage>UFS</storage>
<ufs>
    <block_size>0x1000</block_size>
    <lua0_size>0x400000</lua0_size>
    <lua1_size>0x400000</lua1_size>
    <lua2_size>0xee5800000</lua2_size>
    <lua3_size>0</lua3_size>
    <id>4D54303634474153414F32553231202000000000</id>
</ufs>
<product_id></product_id>
</da_hw_info>
```

- Template resmi per-jenis ada di `M/Library/DA/xmlflash/xml_cmd.py:334-355`:
  eMMC: `<emmc><block_size>0x…</block_size><boot1_size>…</boot1_size><boot2_size>…</boot2_size><rpmb_size>…</rpmb_size><user_size>…</user_size><gp1_size>0</gp1_size>…<id>…</id></emmc>`;
  UFS: `<ufs><block_size>…</block_size><lua0_size>…</lua0_size><lua1_size>…</lua1_size><lua2_size>…</lua2_size><lua3_size>0</lua3_size><id>…</id><ufs_vendor_id>0x…</ufs_vendor_id><ufs_cid>…</ufs_cid><ufs_fwver>…</ufs_fwver></ufs>`;
  semua angka **heksadesimal berawalan `0x`** kecuali `battery_voltage` (desimal mV)
  dan `version`.
- Parsing Penumbra: eMMC membaca tag `emmc/block_size` (hex), `emmc/boot1_size`,
  `boot2_size`, `rpmb_size`, `gp1..gp4_size`, `user_size` (semua `get_tag_u64` =
  desimal? — lihat catatan), `emmc/id` (hex → CID 16 byte)
  — `P/core/src/storage/emmc.rs:178-212`. UFS membaca `ufs/block_size` (hex),
  `ufs/lua0_size`, `lua1_size`, `lua2_size`, `lua3_size` (opsional, default 0)
  — `P/core/src/storage/ufs.rs:213-241`. mtkclient mem-parse angka-angkanya dengan
  `int(field, 16)` secara eksplisit — `M/Library/DA/xmlflash/xml_lib.py:809-846`.
  Basis parse `get_tag_u64` Penumbra tidak diverifikasi di tugas ini → LUBANG-9
  (risiko salah tafsir bila DA mengirim desimal; contoh nyata di atas heksadesimal).

### 4.2 Daftar partisi XML — dua jalur berbeda

- **Penumbra:** tidak memakai perintah tabel khusus; sama seperti XFlash —
  baca partisi `PGPT`/`SGPT` lewat `CMD:READ-PARTITION` lalu parse GPT di host
  (§3.3 berlaku penuh) — `P/core/src/da/xml/protocol.rs:867-884` +
  `P/core/src/da/storage.rs:21-63`.
- **mtkclient:** perintah khusus DA2 `CMD:READ-PARTITION-TABLE` dengan
  `<target_file>MEM://0x…:0x200000</target_file>` — diberi komentar seksi `# DA2`
  di `M/Library/DA/xmlflash/xml_cmd.py:197-216`. Respons (contoh nyata dari kode,
  `M/Library/DA/xmlflash/xml_cmd.py:217-241`):

```xml
<?xml version="1.0" encoding="utf-8"?>
<partition_table version="1.0">
<pt>
    <name>proinfo</name>
    <start>0x8000</start>
    <size>0x300000</size>
</pt>
<pt>
    <name>misc</name>
    <start>0x308000</start>
    <size>0x80000</size>
</pt>
<pt>
    <name>para</name>
    <start>0x388000</start>
    <size>0x80000</size>
</pt>
<pt>
    <name>expdb</name>
    <start>0x408000</start>
    <size>0x8000000</size>
</pt>
</partition_table>
```

  `start`/`size` adalah heksadesimal **byte**; mtkclient mengonversinya ke sektor
  dengan membagi `pagesize` — `M/Library/DA/xmlflash/xml_lib.py:891-924`
  (di baris 917 ada bug salin: yang dicek `size == ""`, bukan `rsize`).

### 4.3 Baca partisi / baca flash XML

- `CMD:READ-PARTITION`: arg `<partition>{nama}</partition><target_file>{nama}.bin</target_file>`
  (Penumbra, `P/core/src/da/xml/cmd.rs:158-165`); mtkclient memakai
  `<target_file>"C:/file.bin"</target_file>` harfiah — `M/Library/DA/xmlflash/xml_cmd.py:464-472`.
  Sesudah perintah: alur upload-file §4.0, lalu ack CMD:END
  — `P/core/src/da/xml/flash.rs:118-139`.
- `CMD:READ-FLASH` (per alamat/offset, "readoffset" versi XML): arg
  `<partition>{section-string}</partition><target_file>{section}</target_file><length>0x{HEX}</length><offset>0x{HEX}</offset>`
  — struct `P/core/src/da/xml/cmd.rs:167-178`; alur `P/core/src/da/xml/flash.rs:43-66`.
  Section-string contoh: `EMMC-USER`, `UFS-LUA2` (pemetaan di
  `M/Library/DA/storage.py:235-318`). mtkclient: `<target_file>ROM_0</target_file>`
  — `M/Library/DA/xmlflash/xml_cmd.py:474-484`.
- Slot aktif XML: sama seperti §3.6 — baca `misc`/`para` lewat READ-PARTITION,
  parse di host. Tidak ada perintah slot XML.

### 4.4 eFuse baca XML — `CMD:READ-EFUSE`

- Request Penumbra: `<target_file>MEM://0x0:0x200000</target_file>`
  — `P/core/src/da/xml/cmd.rs:233-238`; alur: perintah → upload-file dengan buffer
  nominal `0x5000` byte → ack CMD:END — `P/core/src/da/xml/protocol.rs:886-892`.
- mtkclient: `<target_file>ms-appdata:///local/efuse.xml</target_file>`; DA membalas
  `CMD:UPLOAD-FILE` — `M/Library/DA/xmlflash/xml_cmd.py:272-286`,
  `M/Library/DA/xmlflash/xml_lib.py:341-352`.
- Isi blob eFuse XML (teks XML `efuse.xml`?) tidak dicontohkan di kedua repo →
  format isi = LUBANG-6 (sama seperti XFlash: tampilkan mentah saja).
- `readfuses()` mtkclient jalur XML pun sebenarnya peek register ekstensi
  (daftar offset §3.7), bukan perintah ini — `M/Library/DA/xmlflash/extension/v6.py:1249-1261`.

### 4.5 Info & ekstensi XML lain

- `CMD:GET-SYS-PROPERTY` `<key>…</key><target_file>MEM://0x0:0x200000</target_file>`:
  satu-satunya pemakaian terbaca adalah key `DA.SLA` (jawaban mengandung
  `ENABLED`/`DISABLED`) — `P/core/src/da/xml/cmd.rs:124-131`,
  `P/core/src/da/xml/protocol.rs:905-918`; mtkclient parse `<item key=…>`
  — `M/Library/DA/xmlflash/xml_lib.py:852-884`. Key lain yang valid = LUBANG-10.
- `CMD:SECURITY-GET-DEV-FW-INFO` `<target_file>MEM://0x0:0x200000</target_file>`:
  respons upload-file berisi dokumen `<sla><rnd>hex</rnd><hrid>hex</hrid><socid>hex</socid></sla>`
  — `P/core/src/da/xml/cmd.rs:133-138`, parsing `P/core/src/da/xml/protocol.rs:949-973`;
  template mtkclient `M/Library/DA/xmlflash/xml_cmd.py:288-314`.
- `CMD:GET-DA-INFO` (hanya mtkclient): respons `<da_info><version>1.0</version><da_version>2021</da_version><build>…</build></da_info>`
  — `M/Library/DA/xmlflash/xml_cmd.py:560-577`. Penumbra tidak mengimplementasikannya.
- Peek/peek32/keys XML = ekstensi lagi, pola sama seperti §3.8 tetapi perintahnya
  `CMD:EXT-READ-MEM` {address `0xHEX` (u32), length `0xHEX`},
  `CMD:EXT-READ-REG` {address} → respons upload-file berisi tag `<value>`,
  `CMD:EXT-KEY-DERIVE` → respons tag `<result>` berisi kunci hex
  — struct `P/core/src/da/xml/exts.rs:62-102`, implementasi
  `P/core/src/da/xml/exts.rs:285-376`. mtkclient memakai nama lain lagi:
  `CMD:CUSTOMMEMR` / `CMD:CUSTOMREGR` dengan addr/length biner sesudah `OK`
  — `M/Library/DA/xmlflash/extension/v6.py:883-928`. Tetap di luar v1.0.

---

## 5. DA1 saja vs butuh DA2 — matriks penentu fitur v1.0

Bukti tahap diambil dari **urutan panggilan di kode**, bukan dari nama perintah.

| Kemampuan | XFlash: DA1 saja | XFlash: butuh DA2 | XML: DA1 saja | XML: butuh DA2 |
|-----------|------------------|-------------------|---------------|----------------|
| Sinkronisasi + setup sesi (§2) | ✓ (memang tahap DA1) | — | ✓ | — |
| `GET_CONNECTION_AGENT` | ✓ terbukti — dipakai di tengah `upload_stage1` sebelum BootTo (`P/core/src/da/xflash/protocol.rs:284`) dan oleh mtkclient sebelum DA2 (`M/…/xflash_lib.py:1107`) | | n/a | n/a |
| `GET_PACKET_LENGTH` | ✓ terbukti — Penumbra memanggilnya di antara DA1 dan DA2 (`P/core/src/da/xflash/protocol.rs:398`) | | n/a | n/a |
| `GET_EMMC_INFO` / `GET_UFS_INFO` (storage info) | ✓ terbukti — mtkclient memanggilnya saat DA1 untuk mencari EMI, sebelum DA2 (`M/…/xflash_lib.py:1111-1120`) | | ✗ — `GET-HW-INFO` pertama dipanggil dari `reinit()` sesudah DA2 (`M/…/xml_lib.py:703, 1012-1022`) | ✓ |
| `GET_EXPIRE_DATE`, `SET_RESET_KEY`, `SET_CHECKSUM_LEVEL` | ✓ (mtkclient, tepat sesudah `upload_da1`, sebelum BootTo DA2 — `M/…/xflash_lib.py:1102-1106`) | | n/a | n/a |
| `GET-SYS-PROPERTY DA.SLA` | n/a (padanan XFlash `SLA_ENABLED_STATUS` dipanggil Penumbra **sesudah** DA2 — `P/core/src/da/xflash/protocol.rs:418, 845`) | | ✓ terbukti — dicoba di tahap DA1 (`P/core/src/da/xml/protocol.rs:312-317`) | |
| Info devctrl lain (§3.9: chip-id, ram-info, da-version, random-id, hrid, dev-fw-info, usb-speed) | ? tidak pernah dipanggil sebelum DA2 di kedua repo; mtkclient memanggilnya dari `reinit()` pasca-DA2 (`M/…/xflash_lib.py:1002-1035`) → **LUBANG-2** | (jalur aman: anggap DA2) | ? | (anggap DA2) |
| PGPT / daftar partisi (§3.3 / §4.2) | ✗ tidak pernah dicoba pada DA1; `partitions()` Penumbra hanya berjalan sesudah `upload_da` penuh (`P/core/src/device.rs:379-399`) | ✓ | ✗ | ✓ |
| Baca partisi / baca flash (§3.4-3.5 / §4.3) | ✗ (tidak ada bukti DA1; EMI/DRAM untuk akses storage disiapkan DA1, eksekusi baca adalah kerja DA2 di kedua alur) | ✓ | ✗ | ✓ |
| Slot aktif (§3.6) | ✗ (turunan dari baca partisi) | ✓ | ✗ | ✓ |
| eFuse baca (§3.7 / §4.4) | ? opcode ada di enum DA (grup utama), tetapi tidak ada implementasi yang memanggilnya pada tahap DA1 → **LUBANG-3** | (anggap DA2) | ? | (anggap DA2) |
| Peek/peek32/keys/RPMB/SEJ (§3.8) | ✗✗ — butuh DA2 **dan** payload ekstensi pihak-ketiga di-boot ke `0x68000000` | ✓+ekstensi | ✗✗ | ✓+ekstensi |

**Konsekuensi untuk janji fitur "Info Perangkat via DA" v1.0:**

1. Bila v1.0 benar-benar berhenti di DA1 (tanpa upload DA2), data yang **terbukti
   dari kode** bisa ditampilkan hanyalah:
   - XFlash: connection agent (`brom`/`preloader`), packet length, **storage info
     eMMC/UFS lengkap** (tipe, block size, ukuran boot1/boot2/rpmb/gp/user, CID,
     fwver), expire date.
   - XML: status `DA.SLA` (ENABLED/DISABLED) saja.
   - Plus info tahap preloader yang sudah dimiliki dari Gelombang 5 (hw_code,
     target_config SBC/SLA/DAA, SOC ID, MEID) — itu bukan perintah DA.
2. **Daftar partisi (PGPT), slot aktif, isi eFuse, dan baca partisi apa pun TIDAK
   boleh dijanjikan pada mode DA1-saja.** Semuanya menuntut DA2 ter-upload penuh
   (dan untuk XML, DA2 pula yang menjawab `GET-HW-INFO`).
3. Jadi ada dua varian fitur yang jujur secara kode:
   - **v1.0-DA1**: "Info Perangkat (DA1)" = storage info + connection agent +
     packet length (XFlash). Kecil, tetapi seluruhnya read-only dan terbukti.
   - **v1.0-DA2-readonly**: upload DA2 juga, lalu hanya perintah §3/§4 yang
     read-only yang boleh jalan (PGPT, storage info, slot, baca PGPT/misc saja).
     Ini tetap read-only secara perintah, tetapi bukan lagi "DA1 saja" — beri
     nama yang membedakan keduanya di UI/dokumen agar janji tidak bergeser diam-diam.
4. Peek/peek32/keys **tidak** masuk varian mana pun di v1.0: keduanya menuntut
   payload ekstensi (kode pihak ketiga yang di-boot ke RAM perangkat) — itu
   mengubah kelas risiko sesi, dan `keys` mengeluarkan kunci kriptografi.

---

## 6. Kode status

### 6A. XFlash (u32 LE pada paket status)

- `0x00000000` — sukses (satu-satunya nilai yang diterima `status_ok!`)
  — `P/core/src/da/xflash/protocol.rs:90-106`.
- `0x434E5953` — SYNC_SIGNAL; hanya sah pada titik sinkronisasi §2A dan sebagai
  jawaban `BootTo` — `P/core/src/da/xflash/protocol.rs:101-105, 439`;
  mtkclient `M/Library/DA/xflash/xflash_lib.py:315`.
- `0x40040004` / `0x40040005` — progres tick / selesai (§2C).
- Skema kode error MTK: bit 30-31 = tingkat (0 sukses, 1 info `0x40000000`,
  2 warning `0x80000000`, 3 error `0xC0000000`), bit 16-29 = domain, sisanya kode
  — dijelaskan di `P/core/src/error.rs:271-290`.
- Kode yang paling relevan untuk perintah read-only (definisi Penumbra
  `P/core/src/error.rs`, identik dengan tabel mtkclient `M/Library/error.py:552-718`):

| Kode | Arti | Baris Penumbra |
|------|------|----------------|
| `0xC0010003` | Unsupported command | `error.rs:299-300` |
| `0xC0010004` | Unsupported devctrl code | `error.rs:301-302` |
| `0xC0010005` | Protocol error | `error.rs:304` |
| `0xC0020004` | DL forbidden | `error.rs:338` |
| `0xC002000C` | Write data not allowed | `error.rs:354` |
| `0xC002000D` | Format not allowed | `error.rs:356` |
| `0xC0020052` | Invalid partition name | `error.rs:482` |
| `0xC0020053` | DA version anti-rollback error | `error.rs:484` |
| `0xC0030008` | Invalid GPT | `error.rs:524` |
| `0xC003000E` | Partition table doesn't exist | `error.rs:536` |
| `0xC0040006` | Partition not found | `error.rs:570` |
| `0xC0040007` | Read partition table failed | `error.rs:572` |
| `0xC0040009` | Unknown storage type | `error.rs:576` |
| `0xC0040050` | EMI setting version error (status ini **ditoleransi** mtkclient pada `send_param` — `M/…/xflash_lib.py:180`) | `error.rs:598` |
| `0xC0040200`–`0xC004020E` | keluarga error eFuse (unknown, blown, revert bit, partly blown, invalid argument, value not zero, …) | `error.rs:606-634` |
| `0xC0070004` | DA hash mismatch (DA2 hash ≠ hash di DA1) — muncul pada jalur BootTo | `error.rs:685-686` |

### 6B. XML

Tidak ada kode numerik; status adalah teks di dalam alur §4.0:

- `OK\0` / `OK@0x0\0` — perintah diterima (`P/core/src/da/xml/protocol.rs:230-243`).
- `ERR!UNSUPPORTED` — perintah tidak didukung DA ini (padanan `0xC0010003/04`)
  — `P/core/src/da/xml/protocol.rs:238-240, 270-276`; pemetaan nama
  `P/core/src/error.rs:775`.
- Paket CMD:END dengan `<result>ERR</result>` + `<arg><message>…</message></arg>`;
  pesan-pesan yang dikenali Penumbra antara lain `"Server is not authenticated.
  Locked."` (SLA ditolak) dan `"Invalid DA Version"` (anti-rollback)
  — `P/core/src/error.rs:764-795`.
- `OK!PROGRESS@…` / `OK!EOT` — alur laporan progres — `P/core/src/da/xml/protocol.rs:524-589`.
- mtkclient memperlakukan jawaban diawali `ERR!` sebagai kegagalan perintah
  — `M/Library/DA/xmlflash/xml_lib.py:188-220`.

---

## 7. DAFTAR HITAM — perintah yang DILARANG untuk fitur read-only

Daftar ini diekstrak dari inventaris perintah kedua repo. Fitur "Info Perangkat via
DA" (kedua varian §5) **tidak boleh** mengirim satu pun dari daftar ini, termasuk
"hanya untuk mencoba". Grup penomoran XFlash: `0x010000` utama, `0x020000` set,
`0x030000` security, `0x040000` get, `0x080000` action, `0x0E0000` test,
`0x0F0000` ekstensi — `P/core/src/da/xflash/cmd.rs:13-19`.

### 7A. XFlash — perintah utama & devctrl terlarang

| Perintah | Kode | Alasan | Rujukan |
|----------|------|--------|---------|
| `DOWNLOAD` | `0x010001` | tulis partisi per nama | `cmd.rs:25`; alur tulis `flash.rs:127-171` |
| `FORMAT` | `0x010003` | format seluruh section | `cmd.rs:27`; alur `P/core/src/da/xflash/protocol.rs:1041-1068` |
| `WRITE_DATA` | `0x010004` | tulis flash per alamat | `cmd.rs:28`; `flash.rs:60-101` |
| `FORMAT_PARTITION` | `0x010006` | format satu partisi (param sama seperti baca, efek menghapus) | `cmd.rs:30`; `flash.rs:205-241` |
| `SHUTDOWN` | `0x010007` | mematikan sesi/perangkat — bukan info | `cmd.rs:31` |
| `BOOT_TO` | `0x010008` | **mesin sesi**, bukan fitur: menulis+menjalankan kode di RAM. Hanya boleh dipakai oleh lapisan sesi (upload DA2/ekstensi), tidak pernah sebagai aksi "info" | `cmd.rs:32`; `protocol.rs:431-444` |
| `INIT_EXT_RAM` | `0x01000A` | mesin sesi (EMI) — hanya langkah 7 §2A | `cmd.rs:34` |
| `WRITE_OTP_ZONE` | `0x01000D` | tulis OTP (permanen) | `cmd.rs:38` |
| `WRITE_EFUSE` | `0x01000E` | **blow eFuse** — Penumbra mengirim buffer 0x42D4 byte; CLI-nya mewajibkan flag `--confirm --iamawareoftherisks` | `cmd.rs:39`; `protocol.rs:818-843`; `P/app/src/cli/commands/efuse.rs:71-93` |
| `NAND_BMT_REMARK` | `0x010010` | menulis ulang tabel bad-block NAND | `cmd.rs:41` |
| `SRAM_WRITE_TEST` | `0x010011` | uji tulis memori | `cmd.rs:42` |
| Seluruh grup SET `0x020001`–`0x020012` (`SET_EMMC_PARAM`, `SET_UFS_PARAM`, `SET_REGISTER_VALUE 0x020009`, `SET_REMOTE_SEC_POLICY 0x02000B`, `SET_ALL_IN_ONE_SIG 0x02000C`, `SET_CHECKSUM_LEVEL`, `SET_UFS_CONFIG`, `SET_DYNAMIC_PART_MAP`, …) | | mengubah state DA/perangkat. Pengecualian mesin-sesi yang sudah tercantum di §2A: hanya `SET_CHECKSUM_LEVEL=0` pada langkah 8 dan jawaban SLA `SET_REMOTE_SEC_POLICY` bila SLA aktif | `cmd.rs:44-63` |
| `ACT_SET_META_BOOT_MODE` | `0x080001` | mengubah mode boot berikutnya | `cmd.rs:88` |
| `ACT_LOCK_OTP_ZONE` | `0x080003` | mengunci OTP (permanen) | `cmd.rs:90` |
| `CTRL_STORAGE_TEST` | `0x0E0001` | uji storage destruktif berpotensi | `cmd.rs:97` |
| `CTRL_RAM_TEST` | `0x0E0002` | uji RAM destruktif | `cmd.rs:98` |
| Ekstensi: `ExtWriteMem 0x0F0003`, `ExtWriteRegister 0x0F0005`, `ExtSej 0x0F0007`, `ExtRpmbInit 0x0F0008`, `ExtRpmbWrite 0x0F000A` | | tulis memori/register, operasi kripto SEJ, inisialisasi & tulis RPMB | `cmd.rs:101-113` |
| Ekstensi: `ExtKeyDerive 0x0F0006` + perintah CLI `keys` | | read-only secara teknis, tetapi **mengeluarkan kunci kriptografi perangkat** → dilarang oleh kebijakan fitur (§5 poin 4) | `cmd.rs:108`; `P/app/src/cli/commands/device/keys.rs:35-64` |
| Ekstensi: `ExtReadMem`/`ExtReadRegister` (peek/peek32) | | dilarang di v1.0 karena prasyaratnya (boot payload ekstensi) sendiri di luar kelas read-only; baca memori arbitrer juga bukan "info perangkat" | §3.8 |

Fungsi gabungan terlarang (XFlash, Penumbra):
- `set_seccfg_lock_state` — membaca seccfg lalu **menulisnya kembali** dengan lock
  state baru; ada di kedua protokol — XFlash `P/core/src/da/xflash/protocol.rs:905-1014`,
  XML `P/core/src/da/xml/protocol.rs:996-1088`.
- `set_rpmb_lock_state` — pola sama untuk RPMB —
  `P/core/src/da/xflash/protocol.rs:1016-1039`.
- CLI: `writeflash`, `writeall`, `writeoffset`, `eraseflash`, `formatpartition`,
  `scatter`, `setslot` (menulis balik partisi `misc` —
  `P/app/src/cli/commands/device/setslot.rs:61-75`), `poke`/`poke32` tulis
  (`P/core/src/da/xflash/exts.rs:200-216`), `crash`, `boot-pl` — inventaris
  `references/RE-PENUMBRA-RINGKAS.md`.

### 7B. XML — perintah terlarang

| Perintah XML | Alasan | Rujukan struct |
|--------------|--------|----------------|
| `CMD:WRITE-PARTITION` | tulis partisi | `P/core/src/da/xml/cmd.rs:180-187` |
| `CMD:WRITE-FLASH` | tulis per alamat | `cmd.rs:189-198` |
| `CMD:ERASE-PARTITION` | hapus partisi | `cmd.rs:206-211` |
| `CMD:ERASE-FLASH` | hapus per alamat | `cmd.rs:213-220` |
| `CMD:FLASH-UPDATE` | update firmware (tulis massal) | `cmd.rs:200-204` |
| `CMD:WRITE-EFUSE` | **blow eFuse** | `cmd.rs:240-246` |
| `CMD:SECURITY-SET-FLASH-POLICY` | mengubah kebijakan keamanan flash | `cmd.rs:140-144` |
| `CMD:SECURITY-SET-ALLINONE-SIGNATURE` | memasang signature SLA host | `cmd.rs:146-150` (mesin sesi SLA, bukan fitur) |
| `CMD:SET-BOOT-MODE` | mengubah mode boot | `cmd.rs:248-252` |
| `CMD:REBOOT` | mengakhiri sesi | `cmd.rs:254-258` |
| `CMD:EXT-WRITE-MEM`, `CMD:EXT-WRITE-REG`, `CMD:EXT-KEY-DERIVE`, `CMD:EXT-RPMB-INIT-FOR-READ-WRITE`, `CMD:EXT-RPMB-WRITE`, `CMD:EXT-SEJ-*` | setara §7A ekstensi | `P/core/src/da/xml/exts.rs:70-102` |
| Perintah sesi `CMD:SET-RUNTIME-PARAMETER`, `CMD:SET-HOST-INFO`, `CMD:HOST-SUPPORTED-COMMANDS`, `CMD:NOTIFY-INIT-HW`, `CMD:BOOT-TO` | mesin sesi §2B/§4.0 — boleh dipakai lapisan sesi, tidak pernah sebagai aksi fitur | `cmd.rs:89-122, 222-231` |

Padanan mtkclient yang sama-sama terlarang (untuk audit silang):
`da_write`, `da_erase`, `da_write_partition` (`M/Library/DA/mtk_da_handler.py:313, 540, 654`);
fungsi blow eFuse `efuse_blow_protect` / `efuse_write_macro` /
`efuse_runtime_blow_main_handler` (`mtk_da_handler.py:808, 1052, 1059`);
sub-perintah RPMB tulis pada dispatch `rpmb` (`mtk_da_handler.py:1595-1607` —
hanya sub `r` yang baca); `seccfg` lock/unlock (`mtk_da_handler.py:1467`);
ekstensi mtkclient `CUSTOM_WRITEMEM 0x0F0003`, `CUSTOM_WRITEREGISTER 0x0F0004`,
`CUSTOM_RPMB_SET_KEY 0x0F0006`, `CUSTOM_RPMB_PROG_KEY 0x0F0007`,
`CUSTOM_RPMB_WRITE 0x0F000A`, `CUSTOM_SEJ_HW 0x0F000B`
(`M/Library/DA/xflash/extension/xflash.py:21-33`).

### 7C. Aturan pagar untuk pembangun v1.0

1. **Allowlist, bukan blocklist, di kode:** fitur hanya boleh memanggil perintah
   yang tercantum di §3/§4 sebagai read-only dan sesuai tahap §5. Daftar hitam §7
   adalah jaring pengaman audit, bukan mekanisme utama.
2. Perintah yang namanya mirip tetapi beda efek (`READ_DATA 0x010005` vs
   `WRITE_DATA 0x010004`; `READ_EFUSE 0x01000F` vs `WRITE_EFUSE 0x01000E`;
   `FORMAT_PARTITION` memakai param identik dengan baca) wajib dibedakan lewat
   konstanta enum, bukan string bebas.
3. Tidak ada jalur "baca seccfg untuk menampilkan status kunci" di v1.0: satu-satunya
   fungsi seccfg di kedua implementasi adalah pasangan baca-**tulis-balik**
   (§7A), jadi status seccfg tidak masuk output §8.

---

## 8. Spesifikasi output fitur "Info Perangkat via DA"

### 8.1 Yang ditampilkan — varian DA1 (XFlash), semua terbukti dari kode

| Blok UI | Field | Sumber |
|---------|-------|--------|
| Sesi | Connection agent: `brom` / `preloader` | §3.9 `GET_CONNECTION_AGENT` |
| Sesi | Packet length tulis/baca (u32) | §3.1 |
| Storage | Tipe: `EMMC` / `SDMMC` / `UFS` (+ kode mentah kind) | §3.2 |
| Storage | Block size (byte) | §3.2 |
| Storage | Ukuran: boot1, boot2, rpmb, user; eMMC tambah gp1-gp4; UFS tambah LU0-LU2 (+LU serial/fwver pada V2) — tampilkan hex + human-readable | §3.2 |
| Storage | CID (hex 16/20 byte), fwver (hex) | §3.2 |
| Storage | Total = jumlah semua section | `P/core/src/storage/emmc.rs:138-147` |
| Sesi | Expire date (byte mentah → hex; format tanggalnya tidak diparse kedua repo) | §3.9 |

Format teks acuan (CLI Penumbra `storageinfo`): mencetak persis field-field di atas
dengan label `Storage Type`, `Number of Partitions`, `Total Size`, `Block Size`,
`Boot1/Boot2/User/RPMB Size` dalam hex + kurung human-readable, plus GP1-4 dan CID
untuk eMMC — `P/app/src/cli/commands/device/storageinfo.rs:48-79`.

### 8.2 Tambahan — varian DA2-readonly (XFlash & XML)

| Blok UI | Field | Sumber |
|---------|-------|--------|
| Partisi | Tabel: nama, alamat hex, ukuran hex (+human), section (`EMMC-USER`, `UFS-LUA2`, …) untuk semua entri PGPT + `preloader`/`preloader_backup` sintetis | §3.3; format baris acuan CLI: `Name: {nama:<25} Addr: 0x{addr:016X} Size: 0x{size:016X} ({human}) Section: {section}` — `P/app/src/cli/commands/device/pgpt.rs:42-52` |
| Partisi | Kategori tabel: `GPT` / `PMT` (bila PMT: daftar kosong — Penumbra tidak memparse PMT, `P/core/src/da/xflash/protocol.rs:797`) | §3.3 langkah 1 |
| Slot | Slot aktif: `_a` / `_b` / `(tanpa slot)` dari `misc`@0x800 | §3.6 — labeli "belum terverifikasi di P661N" |
| DA | Versi DA (string), chip id {hw_code, hw_sub_code, hw_version, sw_version, chip_evolution}, RAM {sram/dram type+base+size}, USB speed, random id (hex), HRID (hex) | §3.9 |
| eFuse | Blob mentah hex (XFlash) / dokumen mentah (XML) + daftar nilai register per-offset bila jalur register dipakai di masa depan — **tanpa interpretasi bit** | §3.7, §4.4, LUBANG-7 |
| SLA | Status SLA: XFlash u32 (1 = aktif) / XML `DA.SLA` ENABLED/DISABLED | §3.9, §4.5 |

Contoh respons nyata untuk pengujian parser sudah tertanam di §4.1 (dokumen
`<da_hw_info>` UFS lengkap) dan §4.2 (dokumen `<partition_table>` dengan 4 entri
berangka heksadesimal) — keduanya disalin verbatim dari kode sumber, bukan karangan.

### 8.3 Yang TIDAK ditampilkan (dan alasannya)

- Status kunci seccfg / RPMB lock state — hanya bisa diperoleh lewat fungsi yang
  menulis balik (§7C poin 3); menampilkan status bootloader dari jalur preloader
  (`target_config`) adalah urusan Gelombang 5, bukan sesi DA.
- Interpretasi bit eFuse (SBC on/off, anti-rollback index, dll.) — tidak ada tabel
  semantik di kedua repo (LUBANG-7).
- Kunci hasil derive / pubk / HRID mentah dari perintah `keys` — dilarang §7A
  (HRID dari `GET_HRID` §3.9 boleh ditampilkan sebagai identifier perangkat biasa;
  bedakan keduanya).

---

## 9. LUBANG — tidak terjawab dari kode, jangan ditebak

- **LUBANG-1.** Versi protokol berkas DA Transsion MT6833 milik user (V5/XFlash atau
  V6/XML): Penumbra membaca versi dari berkas DA itu sendiri
  (`P/core/src/device.rs:422-441`); isi berkas tidak diperiksa dalam tugas ini.
  Implikasi: implementasikan XFlash dulu (indikasi mtkclient `damode=XFLASH`,
  `M/config/brom_config.py:1687`), tetapi jangan kunci UI ke satu protokol.
- **LUBANG-2.** Apakah DA1 Transsion stok menjawab keluarga devctrl info §3.9 selain
  yang terbukti di §5: kedua implementasi hanya memanggilnya pasca-DA2. Perlu uji
  perangkat (aman: semuanya read-only; jawaban terburuk `0xC0010004`).
- **LUBANG-3.** Apakah `READ_EFUSE 0x01000F` dan PGPT/baca-partisi dijawab DA1:
  tidak ada panggilan tahap-DA1 di kedua repo.
- **LUBANG-4.** Urutan LU pada respons `GET_UFS_INFO`: Penumbra `lu0,lu1,lu2`
  (`P/core/src/storage/ufs.rs:44-54`) vs mtkclient `lu2,lu1,lu0`
  (`M/Library/DA/xflash/xflash_lib.py:542-548`). P661N memakai eMMC menurut konteks
  proyek, jadi lubang ini tidak memblokir v1.0, tetapi parser UFS tidak boleh
  dianggap benar sebelum ada log UFS nyata.
- **LUBANG-5.** Nilai `OFFSET_SLOT_SUFFIX` versi Penumbra ada di crate eksternal
  `hacc`, tidak ada di repo lokal. Angka yang dipakai dokumen ini (0x800, 2 byte)
  berasal dari mtkclient (`M/Library/DA/mtk_da_handler.py:1195-1205`).
- **LUBANG-6.** Panjang & format isi blob eFuse: XFlash tidak dikunci kode
  (buffer tulis 0x42D4 hanya petunjuk); isi dokumen eFuse XML tidak dicontohkan
  di kedua repo.
- **LUBANG-7.** Semantik bit/field eFuse MT6833 (offset registernya ada —
  `M/config/brom_config.py:200-211` — artinya tidak). Tanpa datasheet/manual
  Transsion, output eFuse = hex mentah saja.
- **LUBANG-8.** Format respons `GET_OTP_LOCK_STATUS`, `GET_BATTERY_VOLTAGE`,
  `GET_EXPIRE_DATA`, `GET_DRAM_TYPE`, `GET_ERROR_DETAIL`, `GET_NAND_INFO`,
  `GET_NOR_INFO`: opcode ada, parser tidak ada di jalur kode yang dibaca.
- **LUBANG-9.** Basis angka `get_tag_u64` Penumbra untuk tag ukuran pada
  `<da_hw_info>` (desimal vs heksadesimal) tidak diverifikasi di tugas ini;
  mtkclient memakai `int(…, 16)` eksplisit dan contoh nyata berformat `0x…`.
- **LUBANG-10.** Key valid lain untuk `CMD:GET-SYS-PROPERTY` selain `DA.SLA`.
- **LUBANG-11.** Apakah DA XML Transsion mendukung `CMD:READ-PARTITION-TABLE`
  (jalur mtkclient §4.2) — Penumbra tidak memakainya sama sekali; jalur aman XML
  adalah PGPT-via-READ-PARTITION ala Penumbra.

---

## 10. Ringkasan keputusan untuk pembangun v1.0

1. Implementasikan **XFlash/V5** sebagai jalur utama; XML/V6 sebagai jalur kedua
   yang dipilih dari versi berkas DA (§0).
2. Sesi minimal XFlash: byte `0xC0` → `SYNC_SIGNAL 0x434E5953` → `SETUP_ENVIRONMENT`
   → `SETUP_HW_INIT_PARAMS` → status `SYNC_SIGNAL` → `GET_CONNECTION_AGENT`/EMI →
   `SET_CHECKSUM_LEVEL 0` (§2A). Perintah info pertama: `GET_CONNECTION_AGENT`,
   lalu `GET_EMMC_INFO`/`GET_UFS_INFO`.
3. Janji fitur yang jujur: **DA1-saja = storage info saja**; PGPT/slot/eFuse-baca
   mensyaratkan varian DA2-readonly yang dinamai terpisah (§5).
4. Fitur memakai **allowlist** §3/§4 + tahap §5; daftar hitam §7 untuk audit.
   Peek/peek32/keys tidak masuk v1.0 dalam bentuk apa pun.
5. Output mengikuti §8; semua lubang §9 diberi label di UI/dokumen rilis, bukan
   ditambal tebakan.
