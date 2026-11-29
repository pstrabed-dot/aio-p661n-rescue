# SPEC IMPLEMENTASI — Linecode / Kamakiri2 untuk MT6833 (hw_code 0x989)

Tanggal: 27 Nov 2026 · Status: SIAP BANGUN untuk v1.0 (bertahap, bergerbang)
Sumber: pembacaan langsung kode lokal `~/workspace/rea-cases/mtkclient` dan `~/workspace/rea-cases/penumbra` (semua rujukan file:baris dari salinan lokal itu), dossier `gel5-B-linecode-dossier.md`, log GitHub mtkclient discussion #1001.
Catatan proses: draf pertama spec ini hilang karena penulisan agen terinterupsi; dokumen ini ditulis ulang induk dari kode + fakta terverifikasi agen tersebut (hash payload, offset region DA, jumlah kemunculan konstanta anti-rollback — semuanya dicek ulang dari disk saat penulisan).

> Peringatan lisensi: mtkclient = GPLv3, Penumbra = AGPL-3.0, payload biner keduanya ikut lisensi masing-masing. Port ke AIO berarti kode turunan; keputusan distribusi APK v1.0 harus sadar kewajiban lisensi itu (atribusi + tawaran sumber). Ini bukan nasihat hukum — dicatat sebagai fakta lisensi dari header berkas (`kamakiri2.py:3`, `linecode.rs:1-9`).

---

## 1. Parameter 0x989 (kedua tool sepakat)

| Parameter | Nilai | Sumber |
|---|---|---|
| hw_code | `0x989` | brom_config.py:1665; kamakiri.csv baris 0x989 |
| watchdog (wdt) | `0x10007000` | brom_config.py:1667; csv |
| ptr_usbdl / send_ptr | `0xDFE0` (pasangan config: `(0x102884, 0xDFE0)`) | brom_config.py:1677; csv |
| ptr_da / brom_register_access | `0xE4A0` (pasangan: `(0xE3E8, 0xE4A0)`) | brom_config.py:1679; csv |
| cert_addr / brom_payload_addr | `0x100A00` | brom_config.py:1669; csv |
| da_payload_addr | `0x201000` | brom_config.py:1670 |
| blacklist | `[(0x102844, 0), (0x106B54, 0)]`, count `0xA` | brom_config.py:1676 |
| ctrl_buffer | `0x102AA4` | brom_config.py:1678 |
| cmd_handler | `0xEDAD` | brom_config.py:1678 |
| damode / dacode | XFLASH / `0x6833` | brom_config.py:1681-1682 |
| var1 | `0x73` — **hanya Kamakiri v1**, tidak dipakai Linecode/Kamakiri2 | brom_config.py:1666 |
| Payload BROM | `mt6833_payload.bin`, **612 byte**, sha256 `921590545eadd986ebdb152e268afea672e0d0930c43a0b25c5743623569ef03` | `mtkclient/mtkclient/payloads/mt6833_payload.bin` (dicek dari disk) |
| Payload Penumbra | `brom_defuse.bin` generik, **878 byte**, sha256 `7f14688efe797f607abd3fcc27de5d02578cd926ac812c1695befadec1c4ecc6` | `penumbra/src/core/payloads/brom_defuse.bin` (dicek dari disk) |

**Fakta kontainer Penumbra (penting, mudah terlewat):** `linecode.rs:20-21` mengharapkan `brom_defuse.bin` dalam format kontainer `PENUMBRALC` (magic 12 byte `PENUMBRALC\0\0`, lalu header `<12sIII`: entry_count, payload_offset, payload_len; entri 20 byte `<5I`: hw_code, wdt, ptr_usbdl, ptr_da, cert — `linecode.rs:24-42`). Berkas di salinan lokal adalah kode ARM **mentah tanpa header** (byte pertama `01 30 8F E2`); kontainer dibangun oleh `penumbra/src/scripts/pack_kamakiri.py` dari `src/scripts/data/kamakiri.csv` (baris MT6833: `0x989,,0x10007000,0xdfe0,0xe4a0,0x100A00`).

**Rekomendasi payload untuk port Android:** pakai jalur mtkclient — payload khusus `mt6833_payload.bin` (612 B) + tabel parameter hardcoded 0x989. Alasan: (1) payload ini yang terbukti terkirim di log #1001 pada Transsion MT6833 produksi; (2) tidak perlu mereproduksi format kontainer Penumbra; (3) Penumbra memakai satu payload generik untuk semua hw_code — untuk satu perangkat target, kekhususan lebih baik daripada keumuman. Payload Penumbra dicatat sebagai pembanding silang bila payload mtkclient gagal di unit user.

## 2. Primitif dasar (semua operasi dibangun dari ini)

### 2.1 Handshake BROM (sudah ada di AIO sejak v0.26 — jangan bangun ulang)
Perangkat pada PID `0x0E8D:0x0003`, handshake `A0 0A 50 05` dengan echo per-byte, lalu `GET_HW_CODE 0xFD` harus menjawab `0x989` dan `GET_TARGET_CONFIG 0xD8` dibaca. Linecode hanya sah di BROM murni: Penumbra menolak mode lain secara eksplisit (`linecode.rs:128-130`, `WrongBootMode`).

### 2.2 Urutan line-coding (jantung bug CDC) — `ctrl_sequence(val)`
Dari `kamakiri2.py:22-31` dan `linecode.rs:79-87` (identik):

1. Sekali di awal sesi: `GET_LINE_CODING` = control IN `bmRequestType=0xA1, bRequest=0x21, wValue=0, wIndex=0, len=7`. Hasil 7 byte + tambahkan satu byte `0x00` → buffer line-coding 8 byte. (mtkclient `exploit()` memakai varian awal `0xA1/0x25` len 8 di `kamakiri2()` — lihat LUBANG-2; jalur `exploit()` yang dipakai untuk trigger penuh memakai `0xA1/0x21` len 7, `kamakiri2.py:63`.)
2. `SET_LINE_CODING` = control OUT `0x21, 0x20, wValue=0, wIndex=0`, data = buffer line-coding 8 byte **+ `val` u32 little-endian** (total 12 byte).
3. Pemicu: `GET_DESCRIPTOR` = control IN `0x80, 0x06, wValue=0x02FF, wIndex=0, len=9` (mtkclient `kamakiri2.py:29`) — Penumbra memakai `wValue=0x0200` (`linecode.rs:84`). **Perbedaan nyata antar-tool; lihat LUBANG-1.**
4. Semua exception di langkah 2–3 **ditelan** oleh kedua tool (`try/except: pass`) — kegagalan transfer di sini bukan vonis; vonis datang dari primitif 0xDA sesudahnya.

### 2.3 Primitif register access 0xDA (`SysRegionAccess` / `brom_register_access`)
Format paket (mtkclient `mtk_preloader.py:884-921`; Penumbra `protocol.rs:296-335` — sepakat di kabel, lihat catatan attr):

- Echo byte perintah `0xDA`, lalu tiga u32 **big-endian** yang masing-masing di-echo: `attr/mode`, `address/offset`, `length`.
  - mtkclient: mode `0` = read, `1` = write (mode `2` juga dibaca sebagai read).
  - Penumbra: `attr = (data.is_some() as u32) | (region << 0x1E)` — write → bit0=1, read → bit0=0; region selalu 0 di jalur Linecode. **Komentar di protocol.rs:311-315 menyatakan kebalikannya (0=Write, 1=Read) — komentar itu salah; kode kedua tool sepakat: 1=write, 0=read.** Ikuti kode, bukan komentar.
- Status: 2 byte dibaca sesudah header; mtkclient meng-unpack **little-endian** (`unpack("<H")`). Sukses = `0x0000`. Status khusus: `0x1A1D` = "Kamakiri2 failed, cache issue" (`mtk_preloader.py:901-902`).
- Read: sesudah status OK, baca `length` byte data, lalu status akhir 2 byte lagi. Write: kirim data, lalu status akhir.

### 2.4 Satu operasi read32/write32 via Linecode (`da_read_write`)
Urutan eksak (mtkclient `kamakiri2.py:33-55`; Penumbra `linecode.rs:89-122` — urutan sama):

0. Priming (ditelan bila gagal): `brom_register_access(0, 1)` lalu `read32(wdt + 0x50)` = read32 di `0x10007050`. (Penumbra hanya melakukan read32-nya, `linecode.rs:97`.)
1. Tiga kali `ctrl_sequence(ptr_da + 5 + i)` untuk i=0,1,2 → val `0xE4A5, 0xE4A6, 0xE4A7`.
2. Bila alamat target < `0x40`: empat kali `ctrl_sequence(ptr_da - 6 + (4 - i))` untuk i=0..3 → val `0xE49E, 0xE49D, 0xE49C, 0xE49B` (ptr_da−2, −3, −4, −5). Lalu panggil 0xDA dengan alamat apa adanya.
   Bila alamat ≥ `0x40`: tiga kali `ctrl_sequence(ptr_da - 5 + (3 - i))` untuk i=0..2 → val `0xE49E, 0xE49D, 0xE49C` (ptr_da−2, −3, −4). Lalu panggil 0xDA dengan `alamat - 0x40`.
3. Panggil `brom_register_access(alamat_efektif, length, data)`.

Catatan pembangun: langkah 1–2 menggeser pointer internal BROM secara kumulatif — **urutan dan jumlah panggilan tidak boleh diubah, digabung, atau di-cache antar-operasi**. Setiap operasi da_read/da_write mengulang seluruh tarian dari langkah 0.

## 3. Trigger penuh (Tahap 2) — `exploit()`

Dari mtkclient `kamakiri2.py:59-71` + Penumbra `linecode.rs:124-185` (alur identik):

1. `linecode` diambil sekali (GET_LINE_CODING, §2.2 langkah 1).
2. **Baca ptr_send:** `da_read(0xDFE0, 4)` → u32 LE → `ptr_send = nilai + 8`.
3. **Tulis payload:** `da_write(0x100A00, 612, mt6833_payload.bin)` (Penumbra: payload generiknya, panjang dari kontainer).
4. **Picu eksekusi:** `da_write(ptr_send, 4, pack("<I", 0x100A00), check_result=False)` — status akhir sengaja tidak diperiksa; BROM melompat ke payload.
5. Sesudah payload hidup, jalur mtkclient: payload adalah extloader mini. `runpayload` (`kamakiri2.py:196-208`) mengharapkan **ack 4 byte big-endian `0xA1A2A3A4`** sesudah pengiriman payload-DA via `da_payload`; `payload()` (`kamakiri2.py:175-194`) menjalankan `disable_range_blacklist` lewat `run_ext_cmd` lalu `write32(blacklist[0] + 0x40, daaddr)` dengan `blacklist[0] = 0x102844` → tulis u32 alamat DA ke `0x102884` (konsisten dengan send_ptr config), dan `hwcrypto.disable_range_blacklist` menulis nilai 0 ke kedua alamat blacklist (`hwcrypto.py:166+`, `cqdma.py:124-131` untuk varian cqdma; varian kamakiri2 memakai run_ext_cmd payload).
   - Urutan praktis di mtkclient main: `da_payload()` (`exploit_handler.py:76-98`) memanggil `exploit()` lalu payload yang sudah hidup dipakai `mtk_da_handler` untuk mengunggah DA yang sudah di-patch (§4) lewat protokol ext_cmd payload — **bukan** lewat SEND_DA BROM biasa. Penumbra menempuh jalan berbeda sesudah trigger: `patch_da(da)` lalu protokol unduh normalnya (`linecode.rs:187-202`).
   - Untuk port Android v1.0: ikuti alur Penumbra sesudah trigger (SEND_DA/JUMP_DA biasa dengan DA ter-patch, §4–§5) karena AIO sudah punya jalur Kirim DA (v0.27) — jalur ext_cmd mtkclient adalah pekerjaan tambahan yang belum perlu. Perbedaan ini dicatat sebagai keputusan desain, bukan lubang.

**Bukti sukses objektif Tahap 2:** sesudah langkah 4, perintah BROM normal dijawab oleh payload/BROM yang sudah ter-defuse — bukti paling bersih: `GET_TARGET_CONFIG` tetap terbaca DAN uji tulis-baca SRAM sepele (tulis 4 byte pola uji ke alamat SRAM bebas yang dipakai payload, baca kembali sama) ATAU lanjut langsung ke Tahap 3 dan SEND_DA tidak lagi menjawab `0x1D0D/0x7024`. Bukti gagal: perangkat hang/disconnect (watchdog) → power cycle; status `0x1A1D` pada primitif = cache issue, ulangi dari sesi BROM baru.

## 4. Patch DA (Tahap 3) — yang dilakukan mtkclient ke DA V5/XFlash

DA target: `MT6833_2.bin` (AllInOne V5, build 2025/02/11), sha256 `fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02`, 771.152 byte. Region hasil parse (dicek dari disk): **DA1 di offset berkas `0x39DC`, panjang `0x51A18`, alamat muat `0x200000`; DA2 di offset `0x553F4`, panjang `0x6705C`, alamat muat `0x40000000`.** Mode untuk 0x989 = XFLASH, jadi patch yang berlaku = `xflash/extension/xflash.py`, dipanggil lewat `mtk_daloader.patch_da2` (`mtk_daloader.py:229-237`) dan `patchda1_and_da2` (`kamakiri2.py:210-233`).

### 4.1 patch_da1 (xflash.py:214-231)
1. `patch_preloader_security_da1` (patch keamanan preloader generik mtkclient).
2. Version check: cari pola Thumb `\x1F\xB5\x00\x23\x01\xA8\x00\x93\x00\xF0` → timpa 4 byte pertama dengan `\x00\x20\x70\x47` (mov r0,#0; bx lr). Tidak ketemu → warning, lanjut (bukan abort).

### 4.2 patch_da2 (xflash.py:233-…) — daftar lengkap, semua `find_binary` = **kemunculan pertama saja** kecuali yang disebut loop
1. `patch_preloader_security_da2` (generik).
2. Huawei RMA (tidak relevan Transsion): pola `\x01\x2B\x03\xD1\x01\x23` → 4 byte nol.
3. Blok Oppo (hanya bila string `[oplus]`/`[OPPO]` ada — **tidak ada di DA Transsion kita**, lewati).
4. Hash binding (error 0xC0020004/5): pola `\x01\x23\x03\x60\x00\x20\x70\x47\x70\xB5` → byte pertama `0x00`; fallback pola ARM Tecno `\x01\x10\xA0\xE3…` + patch buf_chk & general_check berantai. Fallback inilah yang relevan untuk DA Transsion bila pola pertama absen.
5. **DA_HASH_MISMATCH:** cari konstanta LE `0xC0070004` → timpa `0`. Fallback: pola Thumb movw pembentuk konstanta itu (`\x4F\xF0\x04\x09\xCC\xF2\x07\x09`, atau varian 14 byte) → diganti membentuk 0.
6. Security check: pola `\x01\x23\x03\x60\x00\x20\x70\x47\x70\xB5` → 2 byte pertama `\x00\x23`.
7. **Anti-rollback:** cari konstanta LE `0xC0020053` → timpa `0`. ← patch yang gagal di kasus #1001; lihat §4.4.
8. SBC disable: pola `\x02\x4B\x18\x68\xC0\xF3\x40\x00\x70\x47` → timpa offset+4..+8 dengan `\x4F\xF0\x00\x00`.
9. SLA disable (pola Moto): `\x01\x00\x01\xC0\x01\x20\x70\x47` → offset+4..+6 = `\x00\x20`.
10. Register read/write: konstanta LE `0xC004000D` → `0`.
11. Write-not-allowed: pola `\x37\xB5\x00\x23\x04\x46\x02\xA8` → `\x37\xB5\x00\x20\x03\xB0\x30\xBD` — **yang ini loop ke semua kemunculan**.

### 4.3 Ikat hash DA1↔DA2 (`patchda1_and_da2`, kamakiri2.py:210-233 + mtk_daloader.py:90-128)
1. `da2patched = patch_da2(da2)` lalu potong sig ekor: `[:-da2sig_len]`.
2. `compute_hash_pos`: cari hash DA2 di dalam DA1 — jalur V5: cari string `"MMU MAP: VA"` di DA1; slot hash = 0x30 byte tepat sebelumnya; bila 4 byte terakhir slot = 0 → mode SHA256 (hashlen 0x20), selain itu SHA1 (0x14 di ekor slot). (Jalur umum calc_da_hash dicoba dulu; V5 fallback di atas.)
3. Hash da2patched (MD5/SHA1/SHA256 sesuai mode) ditulis menimpa slot di DA1 → `da1patched`.
4. Pasangan (da1patched, da2patched) inilah yang diunggah. Mengunggah DA2 ter-patch tanpa DA1 yang hash-nya diperbarui = `DA_HASH_MISMATCH (0xC0070004)`.

### 4.4 Vonis anti-rollback & kasus #1001 (pertanyaan wajib gelombang 6)
- Log #1001 (Pova 5 Pro, Transsion MT6833): payload terkirim, DA1 ter-jump, lalu `0xC0020053` — diagnosis komentator: pola patch basi.
- Dari kode lokal: patch anti-rollback (§4.2 butir 7) menambal **kemunculan pertama** konstanta `0xC0020053` di DA2. Pada berkas `MT6833_2.bin` kita, konstanta itu muncul **2× di DA2 dan 1× di DA1** (dihitung dari disk). Patch DA1 (§4.1) **tidak** menambal konstanta anti-rollback sama sekali.
- Artinya risiko #1001 **belum tertutup oleh kode lokal**: bila cek yang dieksekusi DA adalah kemunculan kedua di DA2 (atau yang di DA1), hasil di unit user akan sama persis dengan #1001. Tidak ada varian pola kedua / iterasi semua-kemunculan untuk patch ini di repo lokal (beda dengan patch write-not-allowed yang memang loop).
- **Apakah kode lokal lebih baru dari yang dipakai pelapor #1001?** Tidak bisa dibuktikan dari salinan lokal (tidak ada penanda versi yang bisa dibandingkan dengan log #1001) → dicatat sebagai LUBANG-3. Yang BISA dilakukan pembangun v1.0 tanpa menebak: terapkan patch anti-rollback ke **semua** kemunculan konstanta di DA2 sebagai penyimpangan sadar dari mtkclient, catat sebagai eksperimen terukur (bukti sukses/gagalnya = hasil Tahap 3 di perangkat), dan jangan sentuh kemunculan di DA1 pada percobaan pertama agar variabel yang berubah hanya satu.

## 5. Kirim DA sesudah patch (Tahap 3, lanjutan)

Lewat perintah BROM biasa (alur Penumbra; AIO v0.27 sudah punya kerangka Kirim DA dengan ekstraksi DA1 + cek status akhir — pakai itu):

- `SEND_DA 0xD7` (`mtk_preloader.py:1090-1120`): echo cmd, echo alamat (`0x200000` untuk DA1), echo ukuran, echo sig_len; status dibaca (rword). Status `0x1D0D` = SLA required — **sesudah defuse, status ini tidak boleh muncul lagi**; kemunculannya = bukti Tahap 2 tidak benar-benar menonaktifkan penegakan (vonis gagal Tahap 3 di anak tangga ini). Data diunggah dengan checksum lewat `upload_data/prepare_data` (data = isi region dikurangi sig, lalu sig).
- `JUMP_DA 0xD5` (`mtk_preloader.py:708-735`): echo cmd, tulis alamat `>I`, baca dword balasan — harus sama dengan alamat tujuan.
- DA2 diunggah oleh DA1 yang sudah jalan lewat protokol XFlash (bukan perintah BROM) — detail sesi DA ada di `gel6-da-session-readonly.md`.
- **KOREKSI dari dokumen sesi DA (gel6, mengikat):** pada mode DA1-saja, perintah read-only yang terbukti dari kode hanyalah info storage eMMC/UFS lengkap (XFlash GET_EMMC_INFO/GET_UFS_INFO) + connection agent + expire date. **PGPT/daftar partisi, slot aktif, dan baca partisi apa pun baru ada sesudah DA2 ter-upload** di kedua implementasi referensi. Jadi Tahap 3 terbagi dua anak tangga: **3a** = DA1 jalan → bukti suksesnya storage info terbaca; **3b** = DA2 (ter-patch, §4) ter-upload → PGPT terbaca. Jangan menjanjikan PGPT di 3a.

## 6. Tiga tahap gerbang v1.0 (ringkasan eksekutif spec)

| | Tahap 1 — Primitif Read-Only | Tahap 2 — Trigger | Tahap 3 — DA Read-Only |
|---|---|---|---|
| Syarat masuk | BROM murni 0x0003; hw_code terbaca 0x989; Tes BROM Read-Only v0.26 sudah jalan di unit itu | Tahap 1 sukses di sesi yang sama/unit yang sama; persetujuan eksplisit user per tahap (keputusan user 27 Nov: bertahap) | Tahap 2 sukses; DA = MT6833_2.bin hash terverifikasi fd05df0a… |
| Yang dilakukan | Hanya §2.2 + §2.4 mode read: `da_read(0xDFE0,4)` dan satu read32 pembanding (mis. wdt+0x50). **Tidak ada da_write sama sekali dalam kode tahap ini.** | §3 langkah 1–4: tulis payload ke 0x100A00 + tulis ptr_send. Tidak ada perintah flash. | §4 patch di host + §5 SEND_DA/JUMP_DA → **3a** storage info dari DA1 → **3b** upload DA2 ter-patch → PGPT + slot aktif (turunan baca misc). Hanya perintah read-only dari allowlist `gel6-da-session-readonly.md` |
| Bukti sukses objektif | Nilai di 0xDFE0 terbaca masuk akal (pointer SRAM/BROM, bukan 0/error) dan konsisten antar dua bacaan; tidak ada status error 0xDA | Uji tulis-baca SRAM lolos atau SEND_DA uji tidak lagi dibalas 0x1D0D/0x7024 | **3a:** storage info eMMC/UFS terbaca dari DA1. **3b:** sesudah DA2 ter-upload, PGPT terbaca — tabel partisi P661N masuk akal (nama & ukuran cocok scatter stok) |
| Mode gagal dikenal | Status 0xDA ≠ 0; 0x1A1D cache issue; bacaan 0xDFE0 = 0 → bug tidak hidup / revisi BROM ter-patch → **vonis: unit tidak rentan, jalur Linecode mati untuk unit ini (terbukti, bukan asumsi)** | Hang/watchdog sesudah tulis ptr_send → power cycle, ulangi maksimal percobaan terbatas; perangkat tidak menjawab sama sekali sesudah trigger | 0x1D0D di SEND_DA (defuse gagal); 0x7024 (verifikasi DA masih aktif); 0xC0070004 (ikat hash §4.3 salah); 0xC0020053 (anti-rollback — lihat §4.4) |
| Risiko permanen | Nol (read-only; semua efek di SRAM sesi BROM) | Nol dari eksploitnya (terbukti dari kode, dossier gel5-B §4); risiko baru mulai dari perintah DA tulis — yang tidak ada di tahap ini | Read-only secara janji fitur; risiko ada pada patch host yang salah → DA gagal jalan (bukan brick: DA gagal = sesi mati, perangkat tetap di BROM/preloader) |

## 7. Peta port Android

| Operasi | Padanan Android (UsbDeviceConnection) |
|---|---|
| ctrl IN 0xA1/0x21 & 0x80/0x06 | `controlTransfer(0xA1, 0x21, 0, 0, buf, len, timeout)` / `(0x80, 0x06, wValue, 0, buf, 9, timeout)` |
| ctrl OUT 0x21/0x20 (12 byte) | `controlTransfer(0x21, 0x20, 0, 0, data12, 12, timeout)` — data lewat buffer, bukan wValue |
| Echo byte & u32 protokol BROM/0xDA | bulk OUT endpoint BROM yang sudah dipakai BromClient v0.26 + baca echo per byte seperti implementasi sekarang |
| Klaim interface | Interface CDC BROM yang sama dengan Tes Read-Only v0.26; jangan lepas-klaim antar tahap dalam satu sesi |
| Re-enumerasi BROM→DA | Sesudah JUMP_DA sukses perangkat re-enumerasi (PID DA mode 0x2001 per pemetaan MtkDevices v0.26); host harus lepas koneksi lama, tunggu device node baru, klaim ulang — pola yang sama dengan resume fastbootd di wizard (v0.20+) |
| Timeout | Transfer kontrol Linecode ditelan bila gagal di kedua tool referensi — di Android: timeout pendek (≤1000 ms) + abaikan hasil transfer pemicu, nilai dari primitif 0xDA sesudahnya |

## 8. Daftar hitam tahap 1–3 (tidak boleh ada di kode v1.0 untuk fitur ini)
Tulis flash/erase/format apa pun; seccfg unlock/lock; efuse blow; RPMB write; SEND_AUTH/SLA challenge; fitur hapus preloader; restore NVRAM lintas perangkat. Gerbangnya di lapisan perintah, sesuai vonis dossier: eksploitnya sendiri tidak bisa matot permanen — perintah sesudahnya yang bisa.

## 9. LUBANG (tidak dijawab kode lokal — jangan ditebak pembangun)
- **LUBANG-1:** wValue GET_DESCRIPTOR pemicu berbeda antar-tool (mtkclient `0x02FF` vs Penumbra `0x0200`). Keduanya mengklaim bekerja. Keputusan spec: bawaan `0x02FF` (jalur yang terbukti di #1001), fallback `0x0200` bila Tahap 1 gagal dengan pola kegagalan transfer — dicatat sebagai variabel eksperimen, bukan kepastian.
- **LUBANG-2:** mtkclient mengambil line-coding awal dengan dua cara berbeda (`0xA1/0x25` len 8 di `kamakiri2()`, `0xA1/0x21` len 7 + byte 0 di `exploit()`). Spec mengikuti jalur `exploit()`; varian lain belum teruji silang.
- **LUBANG-3:** Umur pola patch lokal relatif terhadap log #1001 tidak terverifikasi (§4.4) + patch anti-rollback hanya kemunculan pertama padahal konstanta muncul 2× di DA2 berkas kita.
- **LUBANG-4:** Endianness status 0xDA: mtkclient membaca LE; nilai sukses 0x0000 kebal perbedaan ini, tetapi pemetaan kode error non-nol di Android harus diverifikasi pada perangkat pertama yang menjawab error.
- **LUBANG-5:** Perilaku re-enumerasi BROM→DA di host Android per OEM belum terbukti (dossier gel5-B §5) — Tahap 3 adalah pembuktiannya.
- **LUBANG-6:** `da1sig_len` di `patchda1_and_da2` diambil dari `region[2].m_sig_len` (region DA2), bukan region DA1 (kamakiri2.py:186) — kemungkinan bug laten mtkclient atau memang konvensi format V5; pembangun wajib memverifikasi angka sig_len DA1 dari header kontainer MT6833_2.bin secara independen sebelum memakai fungsi itu apa adanya.

## 10. Checklist siap bangun
- [x] Parameter 0x989 eksak dari dua sumber kode yang sepakat
- [x] Payload terpilih + hash terverifikasi dari disk
- [x] Urutan primitif per byte/perintah dari dua implementasi yang sepakat (satu perbedaan tercatat: LUBANG-1)
- [x] Daftar patch DA lengkap dengan pola byte (XFlash, berlaku untuk DA V5 kita)
- [x] Titik berhenti aman per tahap + bukti sukses objektif per tahap
- [x] Mode gagal bernama + kode error per anak tangga
- [ ] LUBANG-1 s.d. 6 — diterima sadar sebagai variabel uji perangkat, bukan diisi tebakan
