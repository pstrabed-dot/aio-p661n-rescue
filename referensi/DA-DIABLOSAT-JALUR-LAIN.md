# DA-DIABLOSAT-JALUR-LAIN — Jalur alternatif menuju isi arsip amt-dumps

Tanggal riset: 27 Nov 2026 (WIB). Sifat: baca-saja; 403 situs asal **tidak** diakali (tanpa proxy/VPN/UA-spoof). Yang dicari dan ditemukan adalah **cermin sah di GitHub**. Melengkapi [DA-DIABLOSAT.md](DA-DIABLOSAT.md) (percobaan akses langsung).

## Ringkasan vonis

| Jalur | Hasil |
|---|---|
| Wayback Machine (CDX) | **MATI total** — nol snapshot untuk seluruh domain |
| Cermin GitHub `saidanimelek26/DA_mtk_FirehoseLoaders` | **HIDUP** — struktur amt-dumps tercermin; DA MT6833 Transsion-custom berhasil diunduh & dibedah |
| Mesin pencari lain (Drive/Mega/MediaFire/GitLab) | Tidak ditemukan cermin amt-dumps lain yang bisa dibuka |

## 1. Wayback Machine — mati, ditutup

Query CDX API (27 Nov 2026):
- `url=archive.diablosat.cc/firmwares/amt-dumps*&limit=500` → HTTP 200, **hasil kosong**.
- `url=archive.diablosat.cc*` → kosong.
- `url=diablosat.cc*` → `[]` eksplisit.
- Berkas spesifik `.../Infinix_Tool_DA/MT6789_3.bin` → kosong.

Tidak ada satu pun snapshot daftar direktori maupun berkas dari domain ini. Jalur arsip-web untuk diablosat **tertutup permanen** (kecuali kelak ada crawl baru).

## 2. Cermin yang hidup — GitHub: saidanimelek26/DA_mtk_FirehoseLoaders

URL: https://github.com/saidanimelek26/DA_mtk_FirehoseLoaders

README repo menyatakan sendiri: *"The original files included in this repository were primarily extracted from **AMT DUMP**"* dan menautkan `https://archive.diablosat.cc/firmwares/amt-dumps/` sebagai sumber AmtDump. Daftar isi repo (797 berkas) memuat folder `Infinix_Tool_DA/` dengan pola nama yang **persis sama** dengan arsip diablosat — termasuk berkas yang sudah terverifikasi ada di diablosat (`MT6789_0.bin`, `MT6789_3.bin`). Ini cermin/deposit turunan amt-dumps yang sah dan terbuka.

### Isi folder Infinix_Tool_DA di cermin (relevan)

`DA_Infinix.bin`, MT6739_2, MT6761_2, MT6765_2, MT6768_2, MT6781_2, MT6785_2, **MT6789_0/2/3**, **MT6833_1**, MT6835_1, MT6855, MT6877_2, MT6878, MT6878_0, MT6893_0, MT6895_0/2, MT6897_0, MT6983_0/2, dan subfolder `NEW_LOADER_10_2024/` (MT6765_2, MT6768_2, **MT6833_2**).

Folder pendamping: `Infinix_Tool_AUTH/` berisi **`tecno.auth`** — berkas auth yang sama namanya dengan yang dipakai perintah grup (`antumbra pgpt --da MT6833_2.bin --auth tecno.auth`). Tidak ada folder Itel khusus; tidak ada folder dump P661N/RS4 di cermin ini.

## 3. Berkas MT6833 yang berhasil diunduh & dibedah (statis, tidak dijalankan)

Disimpan di `~/workspace/rea-cases/da-diablosat/` (diunduh via raw.githubusercontent.com dari cermin di atas):

| Berkas (jalur di cermin) | Ukuran | SHA-256 | Identitas dari header/string |
|---|---|---|---|
| `Infinix_Tool_DA/MT6833_1.bin` | 765.552 byte | `3d3b463eba3a01d7e97d674c9c5ba25aeebc0331d0d5e65db2a42e4d9e23ad91` | Header `MTK_DOWNLOAD_AGENT`, `MTK_AllInOne_DA_v3.3001.2023/12/19.14:33_629679`; GFH FILE_INFO; entri hw 0x6833 di header; string **"Transsion Customized. 2023-12-11."** |
| `Infinix_Tool_DA/NEW_LOADER_10_2024/MT6833_2.bin` | 771.152 byte | `fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02` | Header sama; `MTK_AllInOne_DA_v3.3001.2025/02/11.11:10_654171`; string **"Transsion Customized.2025-01-16"** + fungsi `sla_get_random()` / `sla_verify()` berlabel "Transsion Customized. 2025-01-16." |
| `Infinix_Tool_AUTH/tecno.auth` | 2.256 byte | `29ecf8e115cf0984e8b363b9b7418b7d0d089cbfc44d4999f19ddded1a985f5a` | Format auth sv5 (header `MMM` + FILE_INFO) |

Fakta kunci:

1. **Kedua DA MT6833 ini adalah DA AllInOne utuh (DA1+DA2 dalam satu berkas, ±765–771 KB) kustomisasi Transsion** — bukan DA generik MediaTek dan bukan DA merek lain. `MT6833_2.bin` (build Feb 2025) bahkan memuat kode penanganan SLA berlabel Transsion di dalam DA-nya.
2. **Tidak satu pun cocok dengan 13 berkas koleksi lokal kita** (tabel di DA-DIABLOSAT.md §3): semua hash berbeda, dan formatnya pun berbeda (lokal = DA1/DA2 terpisah ±330/410 KB generik 2020–2023; ini = AllInOne tunggal Transsion 2023 & 2025). Jadi ini **berkas baru yang belum pernah kita miliki**.
3. `tecno.auth` cermin **berbeda isi** dari `auth_sv5.auth` lokal kita (hash `29ecf8e1…` vs `4e5a6ff5…`) meski ukuran (2.256 byte) dan format sv5-nya sama — bukan salinan berkas yang sama.
4. Catatan ukuran: `MT6833_2.bin` grup (753 KB, dari bedah Penumbra gelombang 2) vs `MT6833_2.bin` cermin ini (771.152 byte ≈ 753 KiB) — **753 KiB = 771.152 byte persis**. Konsisten kuat bahwa berkas grup dan berkas cermin ini adalah berkas yang sama; kepastian tinggal menunggu hash berkas grup (belum kita miliki) untuk dibandingkan dengan `fd05df0a…`.

## 4. Jawaban konteks (hati-hati, sesuai bukti)

- Celah "apakah DA MT6833 dari dump AMT benar-benar beredar" sekarang **tertutup**: terbukti ada, terbuka, dan teridentifikasi sebagai DA AllInOne kustomisasi Transsion (build Des 2023 & Feb 2025). Ini kemungkinan besar keluarga DA yang sama dengan yang membuat Tecno Pova 5 Pro lolos Penumbra di Republic of Root.
- Ini **tidak** mengubah vonis P661N. DA Transsion-custom ≠ lolos auth Itel: perbedaan Pova 5 Pro vs P55 5G tetap di konfigurasi SLA/DAA sisi BROM perangkat (dan grup yang sama menyatakan P55 5G "gabisa/butuh auth"). Penentu akhirnya tetap uji perangkat v0.26.
- Nilai praktisnya: aplikasi/inspektur kita kini punya **berkas uji nyata kelas baru** — `MT6833_2.bin` (fd05df0a…) + `tecno.auth` (29ecf8e1…) adalah pasangan persis yang beredar untuk MT6833, cocok sebagai fixture uji Inspektur DA/Auth v0.26 dan sebagai kandidat pasangan berkas bila gerbang uji perangkat kelak dibuka user.

## 5. Yang tetap tertutup

- Isi otoritatif arsip diablosat sendiri (daftar direktori aslinya) — 403, tidak diakali; Wayback kosong. Cermin GitHub adalah turunan pihak ketiga: isinya konsisten dengan semua rujukan independen (nama MT6789_0/3 cocok), tetapi kelengkapan cermin terhadap arsip asli tidak bisa diverifikasi dari sini.
- Tidak ditemukan cermin amt-dumps kedua (GitLab/Drive/Mega/MediaFire) yang bisa dibuka.
- Hash berkas `MT6833_2.bin` versi grup Telegram belum dimiliki, jadi identitas byte-per-byte dengan berkas cermin masih "konsisten kuat", belum "terbukti".

## 6. Verifikasi silang lanjutan (27 Nov 2026, sesi kedua)

Tiga pemeriksaan tambahan atas koleksi di §3. Semua statis, tidak ada berkas dijalankan.

### 6.1 `Common/MT6833_DA2.bin` dari cermin yang sama (saidanimelek26)

Diunduh dari `raw.githubusercontent.com/saidanimelek26/DA_mtk_FirehoseLoaders` jalur `Common/MT6833_DA2.bin`, disimpan sebagai `MT6833_DA2_from-saidanimelek26.bin` di `~/workspace/rea-cases/da-diablosat/`.

| Atribut | Hasil |
|---|---|
| Ukuran | 416.092 byte (persis angka pohon berkas API) |
| SHA-256 | `21ef28d3e389bee8458d2a744c3507618e31ddd08e00d1991cf2e535c6f40e0e` |
| Struktur | **Bukan kontainer** — berkas mulai langsung dengan kode ARM (vektor `07 00 00 ea…`), TANPA header `MTK_DOWNLOAD_AGENT` dan tanpa tahap DA1. Di dalamnya ada GFH FILE_INFO (±offset 319.412) dan string fungsi DA tahap-2 (`loader_file/commands_preloader_boot.c`, logika SLA `sla_verify`, `DA SLA Customer Disabled.`, `%s: ID:%x is wrong for MT6833`) |
| Tanggal build | **Tidak ada** — satu-satunya string mirip tanggal adalah `2099.12.30` (tanggal dummy khas biner MTK) |
| Penanda asal | **Tidak ada** string "Transsion Customized"; tidak ada penanda merek apa pun |
| Kesamaan isi | Badan berkas **tidak identik** dengan segmen DA2 di dalam `MT6833_1`/`MT6833_2`/`DA_PL_M6833_HONOR` (yang menyamakan hanya irisan 64 byte tabel vektor ARM generik di awal) |

**Vonis:** ini **DA2 saja** — payload tahap kedua generik MT6833 tanpa kontainer AllInOne, tanpa kustomisasi Transsion, tanpa tanggal build yang bisa diverifikasi. Berbeda kelas dari pasangan `MT6833_1/_2` di §3: bukan loader utuh yang bisa dipakai sendiri, dan tidak membawa bukti asal Transsion. Nilai risetnya pelengkap katalog, bukan kandidat pasangan uji.

### 6.2 Cermin KEDUA untuk `MT6833_2.bin` — progzone122/mtk-escape

Diunduh dari `raw.githubusercontent.com/progzone122/mtk-escape` jalur `da/infinix/NEW_LOADER_10_2024/MT6833_2.bin` (jalur yang sama persis dengan struktur diablosat/mtkescape).

- SHA-256 salinan progzone122: `fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02`
- `cmp` melawan salinan lokal kita: **IDENTIK byte-per-byte** (771.152 byte, nol selisih).

**Vonis:** dua cermin GitHub independen (saidanimelek26 dan progzone122) memuat berkas yang persis sama. Hash `fd05df0a…` kini terkonfirmasi lintas-sumber sebagai `MT6833_2.bin` yang beredar — bukan artefak satu uploader.

### 6.3 Indeks resmi proyek: `mtkescape.diablosat.cc/repo.json`

Endpoint proyek diablosat sendiri, terbuka publik (HTTP 200, 22.949 byte) — disimpan sebagai `mtkescape-repo.json` di folder kasus yang sama. Struktur: `devices` per merek — hanya **motorola, huawei, dooge, itel, vivo**. **Tidak ada seksi infinix/tecno tersendiri, dan tidak ada berkas auth Transsion di seluruh indeks** (satu-satunya `auth_file` non-null di indeks adalah auth Vivo MT6762).

Entri yang berkaitan langsung:

| Entri indeks | Isi |
|---|---|
| itel codename **`a661n`**, nama **"P55 5G - AUTH"** | `da_files`: `da/infinix/NEW_LOADER_10_2024/MT6833_2.bin` (flags: carbonara=false, only_stage1=false), `auth_file`: null |
| itel `s666l` "RS4" | `da/infinix/MT6789_2.bin` |
| itel `s667ln` "S24" | `da/infinix/MT6768_2.bin` |
| 11 model huawei/honor (lily, bali, clk/rky/crt/lly/jdy, dio…) | `da/huawei/DA_PL_M6833_HONOR.bin` |

Catatan ketelitian: codename di indeks tertulis **A661N**, sedangkan perangkat user adalah **P661N** — dicatat apa adanya; label nama di indeks memang "P55 5G - AUTH" dan DA yang dipasangkan proyek untuk model itu adalah persis berkas `fd05df0a…` yang sudah kita pegang dan kini terverifikasi dua cermin. Kata "- AUTH" pada label model konsisten dengan semua bukti sebelumnya bahwa P55 5G adalah varian yang ber-auth.

Satu berkas tambahan yang diunduh (batas maksimal 1 yang diizinkan): **`DA_PL_M6833_HONOR.bin`** — satu-satunya DA MT6833 lain di indeks yang belum kita miliki.

| Atribut | Hasil |
|---|---|
| Ukuran | 763.968 byte |
| SHA-256 | `2e6baf9685be3a5a57075cccc835f0ab6c27d3a3d3afcb55452be10de450231c` |
| Identitas | Kontainer `MTK_DOWNLOAD_AGENT`, `MTK_AllInOne_DA_v3.3001.2025/01/01.16:08_458956`; GFH FILE_INFO; string komponen "Apr 1 2022" |
| Penanda asal | **Tidak ada** "Transsion Customized" — build AllInOne keluarga yang sama, kustomisasi vendor lain (dilayani untuk Honor/Huawei) |

**Nilai pembandingnya:** keluarga AllInOne v3.3001 MT6833 yang sama beredar dalam varian per-vendor — varian Honor tanpa satu pun string Transsion, varian kita (`_1`/`_2`) dengan string "Transsion Customized" eksplisit. Ini menguatkan vonis §3 bahwa penanda Transsion di berkas kita memang kustomisasi nyata, bukan string bawaan generik.

### 6.4 Vonis gabungan verifikasi silang

1. Koleksi DA MT6833 kita kini: `MT6833_1` (Transsion, Des 2023), `MT6833_2` (Transsion, Feb 2025 — **terverifikasi identik di dua cermin independen**), `tecno.auth` sv5, ditambah dua pembanding: `MT6833_DA2` generik (DA2 saja, tanpa kontainer/penanda) dan `DA_PL_M6833_HONOR` (AllInOne Jan 2025, non-Transsion).
2. Indeks resmi proyek mtkescape sendiri memasangkan model berlabel "P55 5G - AUTH" dengan `MT6833_2.bin` kita — rantai "berkas grup ↔ berkas cermin ↔ indeks proyek" tertutup.
3. **Vonis P661N tidak berubah:** tidak ada auth Transsion di indeks resmi proyek, label modelnya sendiri menyandang "- AUTH", dan penentu akhir tetap konfigurasi SLA/DAA sisi perangkat + uji perangkat v0.26 — bukan ketersediaan berkas, yang sekarang sudah tuntas terverifikasi.
