# GELOMBANG 9 — Sapu bersih internet: celah apa pun menuju BROM dari preloader P661N

Tanggal: 14 Des 2026. Diminta user: "riset mendalam, telusuri seluruh internet, cari celah apa pun buat masuk BROM."

## Metode & keterbatasan

- Source penuh mtkclient lokal (semua modul Exploit, `mtk_preloader.py`, `Port.py`, `error.py`, `sla_keys.py`) — terbaca penuh.
- GitHub API (issue/PR mtkclient + pencarian global) — berfungsi.
- Mesin pencari umum (websearch bawaan `402`, Brave `429`, DuckDuckGo bot-challenge, Bing RSS tidak relevan) — tidak usable dari lingkungan ini. Klaim "seluruh internet" karena itu dibatasi pada: codebase exploit publik kanonis (mtkclient) + diskusi GitHub resmi + seluruh biner lokal (preloader dump, DA1/DA2) yang sudah dibedah di gelombang-gelombang sebelumnya. Forum komunitas per-perangkat (Hovatek/GSMForum) tidak terjangkau dari sini; di proyek ini jalur-jalur dari sana (tombol resmi P661N, test point) sudah tercatat di gelombang awal dan tidak berubah.

## Temuan baru (di luar vonis sebelumnya)

### 1. Tidak ada perintah "reboot ke BROM" di protokol preloader/BROM

Enum `Cmd` lengkap di `mtk_preloader.py` ditinjau satu per satu: `JUMP_BL (0xD6)` melompat ke bootloader/LK (bukan BROM); `brom_register_access (0xDA)` adalah perintah ekstensi BROM (dipakai Kamakiri2 sesudah masuk BROM); sisanya read/write/send_da/get_id standar. Tidak ada opcode yang meminta reset-ke-BROM. Satu-satunya jalan register ialah tulis `BOOT_MISC0` — yang dari preloader ditolak di langkah unlock-nya (terbukti perangkat, status `0x1001` = `CRYPTO_DEINIT_FAIL` pada tabel status mtkclient).

### 2. Exploit BROM lain di mtkclient tidak satu pun berlaku dari preloader

- **Hashimoto**: payload via CQDMA (`disable_range_blacklist("cqdma", …)`), `exploit()` kosong — berjalan dari sesi BROM via `da_payload`.
- **Amonet**: baca/tulis memori via GCPU AES dari sesi BROM.
- **HeapBait**: eksploitasi heap DA2 **XML** (libxml) — tahap DA2, bukan preloader→BROM (bukti: issue #409 MT6789 "heapbait patched at transport layer" konteksnya sesi DA2 XML).
- **Kamakiri orisinal**: `usb.core.find(idProduct=0x3)` — secara eksplisit menembak perangkat BROM saja.
- **Kamakiri2**: butuh sesi BROM `0x0003` (gerbang proyek kita meniru ini dengan benar).

### 3. Konfirmasi komunitas: carbonara-preloader hanya hidup di DA1 yang belum dipatch

Issue mtkclient #398 (MT6765, DAA on): tombol combo → **META `0e8d:0b40`**, tidak pernah BROM; solusi terverifikasi = DA1 OEM-signed yang **tidak** dipatch terhadap Carbonara, dipakai dari sesi preloader. Komentar menegaskan Kamakiri2 tetap hanya untuk BROM + test point. DA1 Transsion 2025 kita justru **ter-patch** (handler `0x0020233C` membuang alamat host; marker V5 ada di DA1+0x236E) — prasyarat solusi itu gagal di unit ini. Dan kalaupun carbonara hidup, ia memberi akses DA, bukan sesi BROM `0x0003`.

### 4. PR #356 (MT6833 SH-53D): carbonara dari BROM-origin DA1 generik

Carbonara terbukti di MT6833 (HW `0x0989`) bila DA1 generik `MTK_DA_V5.bin` dimulai **dari BROM** dan agent=`brom`. Prasyaratnya persis hal yang tidak kita miliki (sudah di BROM) ditambah DA1 generik yang bukan DA1 Transsion 2025 yang ter-patch. Sirkular untuk unit ini.

### 5. Kunci SLA DA2: tidak ada yang cocok

44 kunci di `sla_keys.py` mtkclient (termasuk Tecno/Infinix) dicocokkan modulusnya ke DA2 MT6833_2.bin: **nol cocok**. Dummy auth terbukti gagal di perangkat (`0xC002004A`). Gerbang SLA DA2 stok tidak bisa dilewati dengan materi publik yang ada.

## Inventaris akhir semua permukaan (status bukti)

| Permukaan | Vonis | Bukti |
|---|---|---|
| Tombol boot (Vol Down/Up/combo) | → preloader/META, bukan BROM | perangkat + issue #398 |
| Crash READ32/SEND_DA(0) | → reload preloader | perangkat D-DNI |
| WRITE32 register (urutan penuh) | ditolak langkah 1 `0x1001` | perangkat D-DNI |
| WRITE32 BOOT_MISC0-only | **belum diuji perangkat**; ekspektasi ditolak (satu domain proteksi) | — satu-satunya probe software tersisa |
| Register via DA2 stok (Opsi 3) | ditolak gerbang DA2 `0xC0010004`, SLA tak bisa dilewati | perangkat 14 Des 19:37 + cek 44 kunci |
| Carbonara (slot-hash rewrite) | mati: DA1 membuang alamat host | disasm handler + marker + DA1 2023 identik |
| Linecode/KamakiriPl dari preloader | tertutup (gelombang 8) | upstream `kamakiri_pl=None` |
| Hashimoto/Amonet/HeapBait | salah tahap (BROM/DA2), bukan preloader→BROM | source |
| Perintah reboot-ke-BROM | tidak ada di protokol | enum Cmd lengkap |
| META mode (`0x0B40`) | tidak bicara protokol BROM/preloader | issue #398 |
| UART console | butuh hardware pin | — |
| Test point / strap / baterai | efektif secara mekanisme, butuh bongkar | di luar batas proyek |
| Auth resmi / service center | jalur pasti | — |

## Kesimpulan

Tidak ditemukan celah baru. Literatur publik kanonis (mtkclient + diskusi resminya) justru mengonfirmasi penutupan dari tiga arah independen: protokol tidak punya perintahnya, exploit yang ada semuanya butuh BROM sebagai prasyarat (sirkular), dan DA1/DA2 Transsion 2025 membawa patch untuk dua celah yang secara historis dipakai dari preloader (carbonara, SLA DA2). Satu-satunya item software yang belum teruji di perangkat tetap probe BOOT_MISC0-only dengan ekspektasi ditolak; selain itu hanya hardware (di luar batas) atau auth resmi.
