# Bedah Gerbang Sesudah T3a — Titik Mati 3b/DA2 AIO P661N

Tanggal bedah: 5 Des 2026. Jenis: **baca-saja** (log perangkat + STATUS.md + source aplikasi saat ini). Tidak ada build, tidak ada edit source, tidak ada edit STATUS.md dari bedah ini.

Cakupan: hanya jalur **DA bertanda tangan resmi** yang sudah dipakai aplikasi (kontainer `MT6833_2.bin`, DA1 stok → BOOT_TO DA2 stok). Laporan ini **tidak merancang dan tidak membangun bypass patch DA/SLA apa pun**. Bila vonisnya jalur resmi ini mentok di gerbang SLA DA2, itu yang dilaporkan apa adanya.

Sumber primer yang dibaca ulang untuk laporan ini:

- Log T3a lolos: `~/workspace/user/files/aio-p661n-log-20261129-090004_4_bb8l.txt` (428 baris)
- Log 3b: `aio-p661n-log-20261129-103839_0_ov1q.txt` (v1.3.6), `aio-p661n-log-20261129-113356_0_nr3m.txt` (v1.3.7), `aio-p661n-log-20261129-131527_0_qkqn.txt` (v1.3.8), `aio-p661n-log-20261129-142331_0_aud7.txt` (v1.3.9), `aio-p661n-log-20261129-153402_0_6436.txt` (v1.3.10) — semua di `~/workspace/user/files/`
- `~/workspace/goals/aio-p661n-brick-rescue-app/STATUS.md` — terutama seksi 33 (TEROBOSAN 4), 35–49, 60, 63, 64. Peringatan: seksi Aplikasi di kepala STATUS.md dan seksi-seksi v1.2.4/v1.2.5 masih memuat status lama ("T3a belum terbukti"); status yang berlaku adalah seksi kronologis sesudahnya.
- `~/memory/2026-11-29.md` — entri "T3a LOLOS DI PERANGKAT (29 Nov 08:58, v1.3.5)", koreksi user 09:22, dan entri rilis v1.3.6–v1.3.10.
- Source saat ini: `~/android-tools/build-app/app/src/main/java/com/khajat/p661nrescue/usb/DaSessionClient.kt`, `.../usb/DaSessionLogic.kt`, `.../MainActivity.kt`.

**Peringatan membaca log ekspor (berlaku untuk semua log di bawah):** setiap ekspor memuat ULANG log persisten sesi sebelumnya di awal panel (di log 09:00, baris replay 07:43–07:45 tampil dengan cap muat 08:58:01) dan tabel STEP di kepala file bersifat kumulatif antar-ekspor. Angka hitungan mentah per file karena itu TIDAK dipakai sebagai jumlah run; yang dipakai adalah sesi segar bertimestamp di dalam panel log tiap file.

---

## 1. Vonis T3a — LOLOS DI PERANGKAT (keyakinan: TINGGI)

T3a lolos pada **29 Nov 2026 pukul 08:58:52**, di aplikasi **v1.3.5**, log `aio-p661n-log-20261129-090004_4_bb8l.txt`, sesi segar yang mulai tertangkap 08:58:48 (bukan bagian replay 07:44 di baris 164–278 file yang sama).

### 1.1 Titik-titik lolos, per baris log

| Anak tangga | Bukti log (file 090004) | Isi |
|---|---|---|
| SEND_DA diterima | baris 363–366, 08:58:51 | DA1 334.360 byte @0x00200000 dari file 771.152 byte; parameter status=0x0000; jawaban akhir checksum=0xBD76, status=0x0000 |
| JUMP_DA terbukti | baris 367–371, 08:58:51 | balasan mentah `00 20 00 00`, gema BE = 0x00200000 cocok, status ekor BE = 0x0000, byte sinkron **0xC0** terbaca di koneksi yang sama |
| Attach tanpa perintah kontrol USB | baris 372–373 | hanya "menempel ke koneksi BROM yang sama" — **tidak ada** baris CLEAR_FEATURE/SET_INTERFACE di sesi ini. Bandingkan replay sesi gagal 07:44:09 di file yang sama, yang memuat tiga baris perintah kontrol itu tepat sebelum attach dan mati di SETUP_ENVIRONMENT. Ini bukti perangkat untuk akar masalah v1.3.5 F1 (STATUS.md seksi 32 & 33; `~/memory/2026-11-29.md` entri T3a lolos) |
| SYNC_SIGNAL | baris 374–375 | TX paket 4 byte awalan `0x434E5953`, selesai 2 ms |
| SETUP_ENVIRONMENT | baris 376–380 | TX perintah `0x00010100`, TX parameter 20 byte (awalan `0x00000002`), RX paket type=1 panjang=4 awalan `0x00000000` (status 0) |
| SETUP_HW_INIT_PARAMS | baris 381–386 | TX `0x00010101`, TX parameter 4 byte nol, RX status 0, lalu RX paket `0x434E5953` (SYNC_SIGNAL) sebagai status akhir setup |
| Connection agent | baris 387–395 | DEVICE_CTRL `0x00010009` → GET_CONNECTION_AGENT `0x0004000A` → RX 9 byte awalan `0x6C657270` → log "connection agent = preloader" |
| SET_CHECKSUM_LEVEL=0 | baris 396–404 | TX `0x00010009` → TX `0x00020003` → TX 0 → semua RX status 0 |
| GET_PACKET_LENGTH | baris 405–414 | TX `0x00040007` → RX 8 byte awalan `0x00008000` → "packet length tulis=32768 baca=32768" → **"sinkronisasi DA1 selesai"** |
| Storage info (UFS) | baris 415–420 | "Storage: UFS, block 4096 byte", LU0 = 4.194.304 byte, LU1 = 4.194.304 byte, LU2 terbaca (ter-mask di ekspor), CID/fwver terbaca (ter-mask) |
| Expire date (tertoleransi) | baris 421 | status `0xC0010004` (UNSUPPORTED_DEVCTRL) pada devctrl pasca-sinkron — sesi tetap sukses; bukan kegagalan |
| Vonis akhir | baris 422–424 | "Tahap 3a LOLOS (rantai otomatis pasca-lompatan): DA hidup, info storage terbaca." Tabel STEP di kepala file yang sama mencatat satu-satunya entri T3a berstatus terbaca: `Tahap 3a sinkron + info storage (otomatis)|UFS|1`, semua entri T3a lain di tabel itu `tidak terbaca|0` |

Urutan di atas persis urutan produksi saat ini: `DaSessionClient.syncSession()` (`DaSessionClient.kt:554`) lalu `readStorageInfo()`.

### 1.2 Kerut yang wajib ikut dicatat (bukan lolos sekali pencet)

- Di sesi segar yang sama, tekanan Send DA **pertama** (baris 309–320, 08:58:26) mati di bacaan status ekor JUMP_DA: gema alamat cocok tetapi status ekor `0xFFFFFFFF` sesudah ±6 detik. Tekanan **kedua** (08:58:51) yang lolos penuh. Koreksi user 29 Nov 09:22 (`~/memory/2026-11-29.md`) menegaskan hal yang sama dari sisi pemakai. Vonis sah: **T3a terbukti bisa lolos dan terbukti lolos berulang sesudahnya** (lihat §2: 3a lolos first-try di run v1.3.6, v1.3.7, v1.3.8, v1.3.9, v1.3.10), tetapi run 08:58 itu sendiri bukan sekali-pencet.
- Sesi tersinkron hidup **63 detik** (lepas USB 08:59:55, baris 425–428) — batas umur ±20 detik hanya berlaku pra-sinkron (STATUS.md seksi 33).
- Sesudah lolos, tombol 3b saat itu masih abu-abu di sesi klasik (gerbang Linecode lama) — itulah pemicu v1.3.6 membuka gerbang 3b (STATUS.md seksi 34 workstream A).

---

## 2. Vonis Titik Mati 3b/DA2 — MATI DI GERBANG SLA DA2, SESUDAH BOOT_TO BERHASIL (keyakinan: TINGGI untuk urutan kejadiannya; lihat §4 untuk peringkat sebabnya)

Titik mati **bukan** di BOOT_TO dan bukan lagi di transfer DA2. Kronologi per versi, semuanya dari sesi segar di perangkat yang sama:

### 2.1 v1.3.6 — mati di BOOT_TO: `0xC0070004` DA_HASH_MISMATCH (log 103839)

- 3a lolos first-try (10:36:48, rantai lengkap di log itu baris ~257–310).
- Tekanan 3b pertama 10:36:52: "status 0xC0070004 (DA_HASH_MISMATCH)" → "BOOT_TO DA2 gagal di transfer/status." Tekanan ulang di sesi sama (10:37:01, 10:37:02, 10:37:06): `0xC0010001` (ERROR) generik.
- Sebabnya **terbukti dari berkas, bukan tebakan** (STATUS.md seksi 36): handler 3b v1.3.6 selalu meng-upload DA2 **ter-patch** (SHA-256 `e936c67a…`), sedangkan DA1 residen adalah DA1 **stok** yang slot hash-nya di offset 243520 (0x3B740) memuat SHA-256 DA2 **stok** terpotong sig 421.724 byte (`d9556aff…`). Hash tidak cocok → penolakan deterministik. Ini bug pasangan aplikasi, sudah diperbaiki v1.3.7 (`da2UploadFor` mengikuti DA1 residen).

### 2.2 v1.3.7 — BOOT_TO LOLOS, mati di bacaan pertama: `0xC0010003` (log 113356)

Tiga sesi segar identik (11:32, 11:33 ×2). Pola sesi pertama (baris 232–239 file itu):

1. 11:32:25 "upload DA2 stok tanpa patch (pasangan DA1 stok sesi ini) — 421724 byte."
2. 11:32:25 "DA2 ter-upload (421724 byte @0x40000000) dan di-boot." — **nol DA_HASH_MISMATCH; ikat hash terbukti.**
3. Dua status `0xC0010004` (UNSUPPORTED_DEVCTRL) — menurut bedah STATUS.md seksi 38 P3, keduanya jawaban atas paket *prefix* DEVICE_CTRL dari `devctrlGet`, yang membatalkan subperintahnya: (1) GET_PACKET_LENGTH ekor `bootToDa2`, (2) GET_PARTITION_TBL_CATA handler 3b. Kedua subperintah itu tidak pernah terkirim.
4. UPLOAD "PGPT" → `0xC0010003` (UNSUPPORTED_COMMAND); fallback READ_DATA → `0xC0010003`. Vonis: "PGPT tidak terbaca lewat UPLOAD maupun READ_DATA."
5. Tekanan 3b ulang di sesi yang sama (11:32:46): BOOT_TO kini dijawab `0xC0010003` — sesi sudah tertolak/keracunan untuk 3b (perilaku ini lalu dikunci jujur oleh `bootToRejected` di v1.3.7).

Catatan kejujuran: v1.3.7 **tidak pernah memanggil cek SLA sama sekali** — kode SLA_ENABLED_STATUS bahkan belum ada di allowlist-nya (STATUS.md seksi 38 P2). Jadi run ini membuktikan "bacaan langsung sesudah BOOT_TO ditolak", belum membuktikan langkah mana yang hilang.

### 2.3 v1.3.8 — diskriminator sinkron: DA2 MENOLAK sinkron gaya DA1; datum SLA=1 pertama (log 131527)

Tiga sesi segar; status ekor BOOT_TO kini tercatat eksplisit = **`0x434E5953` (SYNC_SIGNAL)** di semua sesi (mis. 13:13:56) dan DA2 ter-boot. Lalu probe sinkronisasi DA2 (SYNC + SETUP_ENVIRONMENT + SETUP_HW_INIT_PARAMS gaya DA1):

- Sesi 1 (13:13:56–13:14:08): probe gugur di SETUP_ENVIRONMENT; drain memulihkan tepat 2 paket, keduanya `0xC0010003`; akuntansi paket terbukti pulih.
- Sesi 2–3: sesudah SETUP_ENVIRONMENT endpoint OUT macet (tulis header gugur byte 0/12 sesudah ±5 detik) — tanda tangan wedge lama, kini di tahap DA2.
- **Datum keras baru (13:14:08 dan berulang di sesi lain): "SLA_ENABLED_STATUS = 1"** — devctrl tahap DA2 yang menjawab koheren, dan DA2 melaporkan SLA **aktif**, padahal target config BROM unit ini `0x00000005` berkata SLA nonaktif di tahap BROM/preloader.
- GET_PACKET_LENGTH tahap DA2 tidak terbaca (fallback 32768 dipertahankan). Urutan acuan murni sesudah probe di sesi 1 (SLA → packet length → CATA → UPLOAD → READ_DATA) tetap menghasilkan `0xC0010003` di UPLOAD dan READ_DATA.
- Vonis STATUS.md seksi 41: UNSETTLED-1 selesai — **model acuan benar, DA2 tidak menuntut sinkronisasi ulang gaya DA1**; probe dicabut di v1.3.9. Peringatan yang dicatat STATUS.md sendiri: sesi urutan-acuan-murni *tanpa probe lebih dulu* belum pernah berjalan di perangkat pada titik ini.

### 2.4 v1.3.9 — dummy SLA dijawab `0xC002004A` RsaOaepFailed (log 142331)

Urutan baru tanpa probe: BOOT_TO (ekor SYNC_SIGNAL) → SLA_ENABLED_STATUS = 1 → SET_REMOTE_SEC_POLICY dengan tanda tangan dummy 256 byte nol → bacaan partisi. Terulang di sesi segar 14:22:45, 14:23:04, 14:23:20 di log ini (dan 15:33:32 di log 153402):

1. "status ekor BOOT_TO = 0x434E5953 (SYNC_SIGNAL)" → "DA2 ter-upload (421724 byte @0x40000000) dan di-boot."
2. Satu `0xC0010004` tertoleransi (prefix GET_PACKET_LENGTH internal `bootToDa2`).
3. "SLA_ENABLED_STATUS = 1".
4. "mengirim otentikasi SLA dummy acuan — SET_REMOTE_SEC_POLICY dengan tanda tangan nol 256 byte" → **"status 0xC002004A"** → "otentikasi dummy dijawab status 0xC002004A".
5. GET_PACKET_LENGTH DA2 tidak terbaca (`0xC0010004` lagi); UPLOAD "PGPT" → `0xC0010003`; READ_DATA → `0xC0010003`; "PGPT tidak terbaca lewat UPLOAD maupun READ_DATA."

Nama kode: **`0xC002004A` = `RsaOaepFailed` ("SEC: RSA OAEP failed")** — dari tabel error Penumbra `src/core/src/error.rs:466`, dicatat STATUS.md seksi 45. Makna yang dibuktikan nama + perilaku itu: DA2 benar-benar menjalankan operasi RSA-OAEP atas blob dummy dan pemeriksaannya gagal — verifikasi kriptografi asli, bukan formalitas kehadiran perintah. Tetangga `0xC0020049` (RemoteSecurityPolicyDisabled) TIDAK pernah dikembalikan — jalur remote-sec-policy aktif, langkah RSA-nya yang gagal.

Catatan source saat ini: `DaSessionLogic.statusName()` (`DaSessionLogic.kt:438`) **belum** memuat `0xC002004A`, jadi log aplikasi mencetak kode mentahnya saja; nama RsaOaepFailed datang dari acuan, bukan dari aplikasi.

### 2.5 v1.3.10 — jalan memutar tahap DA1 juga mati (log 153402)

- Probe "Partition Table via DA1" dijalankan **11× dalam 2 sesi segar** (STATUS.md seksi 64): setiap tekanan GET_PARTITION_TBL_CATA / UPLOAD "PGPT" / READ_DATA di tahap DA1 dijawab `0xC0010003`, vonis aplikasi REJECTED konsisten (contoh baris log 15:33:04, 15:33:12, 15:33:30, 15:33:31). **Hipotesis baca partisi via DA1 mati — terbukti di perangkat.** Sesi tetap sehat sesudah probe (tidak ada wedge).
- Tekanan 3b sesudahnya di log yang sama (15:33:32) mengulang pola §2.4 persis: ekor SYNC_SIGNAL → SLA=1 → dummy → `0xC002004A` → UPLOAD/READ_DATA `0xC0010003`.

### 2.6 Keadaan source saat ini (v1.4.2+ di dalam v1.4.13) — BELUM ADA LOG PERANGKATNYA

- `DaSessionClient.bootToDa2(addr, data)` (`DaSessionClient.kt:697`): BOOT_TO → param AddressLengthParams 16 byte + data sebagai satu `sendData` → status transfer → **status ekor kedua** wajib 0 atau SYNC_SIGNAL (dua bacaan, sesuai kedua acuan) → nilai ekor dicatat → `da2Stage = true` → satu GET_PACKET_LENGTH internal (sumber `0xC0010004` pertama di log-log v1.3.7+). Kegagalan mana pun memasang `bootToRejected` lengket.
- Urutan handler 3b (`MainActivity.kt:7203–7262`): pilih DA2 via `da2UploadFor` mengikuti DA1 residen → `bootToDa2` → `readSlaEnabledStatus()` (`DaSessionClient.kt:950`, SLA_ENABLED_STATUS `0x040016`) → bila bukan-nol: `attemptDa2SlaDummyAuth()` (`DaSessionClient.kt:984`, SET_REMOTE_SEC_POLICY `0x02000B`, 256 byte nol, hasil tidak menggugurkan alur) → `refreshPacketLength()` → **`runDa2ReinitReads()` (baru v1.4.2)** → `readPartitionTblCata()` → `uploadPartition("PGPT")` → fallback `readData(0, GPT_READ_SIZE)` → parse GPT + baca "misc".
- Dua divergensi source yang dicatat apa adanya:
  1. Konstanta `DaSessionLogic.DA2_POST_BOOT_STEPS` (`DaSessionLogic.kt:193`) masih berisi 7 langkah tanpa REINIT, sedangkan handler nyata menyisipkan `runDa2ReinitReads()` di antara PACKET_LENGTH dan PARTITION_TBL_CATA. Konstanta itu dokumentasi urutan, bukan mesin penggerak handler.
  2. GET_DEV_FW_INFO (`0x040013`) **tidak ada** di enum `Cmd` (`DaSessionLogic.kt:73–120`) — hanya disebut di komentar. Jalur tanda tangan asli (ambil tantangan → jawab) karena itu memang tidak terhubung sama sekali; satu-satunya langkah auth yang ada di aplikasi adalah dummy.
- Di `~/workspace/user/files/` **tidak ada log perangkat sesudah 29 Nov 2026** untuk jalur 3b. Jadi urutan handler semasa (dengan reinit reads v1.4.2) dan probe "Partition Table via DA1 v2" (CATA sebagai perintah mayor `0x00040009`, `DaSessionClient.kt:761`) **belum teruji di perangkat sama sekali**. STATUS.md seksi 60 mencatat hal yang sama untuk kelima probe v1.4.2 ("Bukti perangkat kelima probe baru menunggu uji user"), dan seksi Aplikasi v1.4.2 merangkum gerbang yang masih berlaku: "3a TERBUKTI; 3b terhalang gerbang SLA DA2 (0xC002004A RsaOaepFailed, terbukti perangkat)".

---

## 3. Pisahan tingkat bukti

### Terbukti di perangkat

- Tangkapan preloader, handshake, Tes Read-Only (HW 0x0989, config 0x00000005: SBC aktif, SLA nonaktif di tahap BROM, DAA aktif).
- SEND_DA DA1 stok diterima + DAA lolos (checksum 0xBD76, status akhir 0x0000), JUMP_DA + 0xC0.
- **T3a penuh** (§1): sync XFlash DA1, agent "preloader", packet length 32768, storage UFS terbaca. Berulang lintas versi (v1.3.5–v1.3.10).
- Akar masalah T3a lama = perintah kontrol USB attach-time v1.2.5 (hilang di v1.3.5 → percakapan langsung jalan; kontras baris log di file yang sama, §1.1).
- BOOT_TO DA2 **stok** berhasil: DA2 421.724 byte @0x40000000 ter-boot, status ekor SYNC_SIGNAL (v1.3.7–v1.3.10, banyak sesi segar).
- DA_HASH_MISMATCH v1.3.6 dan sebab berkasnya (pasangan ter-patch vs DA1 stok).
- DA2 menolak sinkronisasi ulang gaya DA1 (v1.3.8, 3 sesi).
- **SLA_ENABLED_STATUS tahap DA2 = 1** (v1.3.8, v1.3.9, v1.3.10 — konsisten).
- **Dummy SET_REMOTE_SEC_POLICY dijawab `0xC002004A`** (v1.3.9 & v1.3.10, sesi-sesi segar berulang).
- Sesudah BOOT_TO, UPLOAD/READ_DATA selalu dijawab `0xC0010003` dalam semua varian urutan yang pernah dicoba di perangkat (langsung v1.3.7; pasca-probe v1.3.8; pasca-dummy v1.3.9/v1.3.10).
- Baca partisi tahap DA1 ditolak `0xC0010003` (probe v1.3.10, 11×).

### Terbukti offline saja (source/berkas/harness, bukan perangkat)

- Slot hash DA1 → DA2 stok `d9556aff…` @ offset 243520, mode SHA-256 (fungsi produksi `computeHashBinding`/`verifyBinding`, STATUS.md seksi 36).
- Seluruh suite offline rilis- rilis terkait (v1.3.7: 1248/1248; v1.3.8: 1293/1293; v1.3.9: 1301/1301; v1.3.10: 1348/1348; v1.4.2: 1486/1486) — membuktikan logika aplikasi melawan fixture acuan, bukan jawaban perangkat.
- Bedah kode DA2 (STATUS.md seksi 63, RE Ghidra atas region DA2 `MT6833_2.bin`): set perintah terlindungi (UPLOAD, READ_DATA, CATA, GET_PACKET_LENGTH, ±30 devctrl, 12 perintah mayor) **hanya didaftarkan sesudah `sla_verify` kembali 0**; set basis tahap DA2 hanya 4 devctrl (GET_DEV_FW_INFO, SET_REMOTE_SEC_POLICY, SET_ALL_IN_ONE_SIGNATURE, SLA_ENABLED_STATUS); kode tak terdaftar menabrak sentinel → `0xC0010003`; predikat SLA adalah konstanta waktu-kompilasi `movs r0,#1; bx lr`; `sla_verify` dua tahap (RSA-OAEP-SHA256 atas modulus tertanam di offset file DA2 0x4FF38, kegagalan → `0xC002004A`; lalu lapisan hash khas Transsion). Ini bukti dari biner DA yang sama dengan yang ter-boot di perangkat, tetapi tetap bukti *offline* — eksekusi perangkatnya hanya terlihat lewat status-status di §2.
- Kunci privat pasangan modulus SLA DA2 **tidak ada** di: 47 modulus keyring publik (46 mtkclient + 1 Penumbra, uji invers byte BE/LE/word-swap, STATUS.md seksi 42/45/46), berkas `tecno.auth` maupun `auth_sv5.auth` (uji RSA: kedua berkas hanya material publik + tanda tangan penerbit), dan paket ZIP DA/auth yang tersedia di workspace.
- Lapisan protokol tulis DA (WRITE_DATA/FORMAT) terbangun + teruji offline sejak v1.3.0, sengaja tidak terhubung ke tombol (`DaSessionClient.kt` blok "v1.3.0: operasi TULIS DA"; gerbang `writeGateOrLog` menuntut `sessionSynced && da2Stage`).

### Belum teruji sama sekali

- Urutan handler 3b semasa (dengan `runDa2ReinitReads()` v1.4.2) di perangkat — nol log.
- Probe "Partition Table via DA1 v2" (CATA mayor `0x00040009`) di perangkat — nol log.
- GET_USB_SPEED tahap DA2 sebagai diskriminator cabang reconnect full-speed mtkclient (UNSETTLED-2 lama) — kode bacanya kini ada di set reinit, tetapi belum pernah terbaca di perangkat.
- Sesi DA2 yang benar-benar terbuka (PGPT terbaca) — belum pernah terjadi di perangkat mana pun dalam proyek ini.
- Backup NVRAM/NVDATA dan lapisan tulis DA di perangkat — tergerbang di belakang 3b, belum pernah jalan.
- Seluruh rantai ini di unit **matot BROM murni (PID 0x0003)** — semua bukti di atas berasal dari sesi PRELOADER unit sehat; uji BROM D-DNI masih sesi read-only terencana (STATUS.md seksi Aplikasi v1.4.13).

---

## 4. Peringkat hipotesis penyebab gerbang DA2

### H1 — Set perintah terlindungi DA2 belum teregistrasi karena `sla_verify` tidak pernah lolos; gerbangnya kriptografi SLA per-DA yang kunci privatnya tidak tersedia. **Keyakinan: TINGGI. Peringkat #1.**

Bukti penopang, semuanya terverifikasi di atas:

1. Perangkat: SLA_ENABLED_STATUS tahap DA2 = **1** berulang lintas versi, sementara SLA tahap BROM = nonaktif — gerbangnya spesifik tahap DA2.
2. Perangkat: satu-satunya langkah auth yang bisa dikirim jalur resmi (dummy 256 byte nol, persis jalur yang kedua acuan ambil bila kunci tidak ada) dijawab **`0xC002004A` RsaOaepFailed** berulang — DA2 menjalankan verifikasi RSA-OAEP sungguhan dan dummy memang bukan jawaban yang sah.
3. Perangkat: sesudah itu (dan juga tanpa langkah auth sama sekali, v1.3.7) perintah baca terlindungi selalu `0xC0010003` — pola "perintah tidak terdaftar", bukan "perintah ditolak sesudah dievaluasi".
4. Berkas (offline): bedah kode DA2 menunjukkan mekanisme registrasinya persis menghasilkan pola 1–3 — set terlindungi hanya terdaftar sesudah `sla_verify == 0`, predikat SLA konstanta 1, dan verifikasi tahap-1-nya RSA-OAEP yang status gagalnya memang `0xC002004A`, ditambah tahap-2 hash khas Transsion yang tidak ada di model kedua acuan.
5. Berkas (offline): kunci privat untuk modulus SLA DA2 ini tidak ditemukan di satu pun sumber yang tersedia (keyring publik, berkas auth, paket workspace) — jadi dalam cakupan **jalur DA bertanda tangan resmi**, tidak ada langkah sah berikutnya yang bisa dikirim aplikasi.

Konsekuensi yang dilaporkan apa adanya: **pada DA bertanda tangan resmi ini, jalur aplikasi mentok di gerbang SLA DA2.** Itu vonis atas DA/kunci yang tersedia, bukan klaim bahwa tidak ada perkakas berlisensi di dunia yang memegang kunci itu.

### H2 — Urutan pembuka host masih kurang satu langkah non-auth (reinit penuh / GET_DEV_FW_INFO / packet-length) sebelum bacaan. **Keyakinan: RENDAH–SEDANG. Peringkat #2.**

- Yang menopang: v1.3.7 melompat langsung ke bacaan; GET_PACKET_LENGTH tahap DA2 tidak pernah terbaca sukses (prefix devctrl-nya dijawab `0xC0010004`); urutan semasa dengan reinit reads belum pernah diuji di perangkat, jadi varian urutan ini secara harfiah belum gugur di perangkat.
- Yang melemahkan: bedah kode DA2 menempatkan CATA/GET_PACKET_LENGTH/UPLOAD/READ_DATA **di dalam set terlindungi itu sendiri** — bila H1 benar, langkah-langkah reinit itu akan dijawab sama (`0xC0010003`/`0xC0010004`) karena handlernya belum terdaftar; dan GET_DEV_FW_INFO adalah langkah *pengambil tantangan untuk auth*, bukan pembuka independen — tanpa kunci, memanggilnya tidak mengubah registrasi apa pun. H2 tidak bisa menjelaskan `0xC002004A`.

### H3 — DA2 menuntut sinkronisasi sesi gaya DA1. **Keyakinan: GUGUR (terbukti salah di perangkat).**

Probe v1.3.8 ditolak di 3 sesi (drain `0xC0010003`; 2 sesi wedge). Ditutup; jangan dihidupkan lagi.

### H4 — DA2 yang di-upload salah / ikat hash rusak. **Keyakinan: GUGUR untuk jalur stok.**

Itu sebab v1.3.6 (`0xC0070004`, terbukti dari berkas), dan sesudah perbaikan v1.3.7 DA2 stok ter-boot berulang dengan ekor SYNC_SIGNAL. Titik mati sekarang ada *sesudah* boot berhasil.

### H5 — Baca partisi bisa lewat tahap DA1, menghindari DA2. **Keyakinan: GUGUR untuk varian devctrl (terbukti di perangkat); varian mayor belum teruji.**

Probe v1.3.10: 11× `0xC0010003`. Sisa varian perintah-mayor v1.4.2 belum ada lognya (lihat langkah bedah L2 di §5) — peluang prior-nya rendah karena pola penolakannya identik, tetapi secara bukti ia belum gugur.

### H6 — Cabang reconnect full-speed mtkclient (UNSETTLED-2). **Keyakinan: RENDAH, belum teruji.**

Link menegosiasikan paket 32768 (perilaku high-speed) di tahap DA1; tidak ada bukti perangkat bahwa tahap DA2 jatuh ke full-speed. Diskriminatornya murah dan sudah terbangun (GET_USB_SPEED ada di set reinit semasa), jadi ia tertutup otomatis oleh langkah L1 di bawah.

---

## 5. Langkah bedah baca-saja berikutnya (termurah dulu; tanpa merancang/membangun bypass apa pun)

**L1 — Satu run perangkat read-only pada build semasa (v1.4.13) dengan log lengkap.** Send DA sekali → 3a lolos → tekan "Upload DA2 + Partition Table" sekali → ekspor log.
Yang divonis: (a) pola per-item `runDa2ReinitReads()` — bila SLA tetap 1, dummy tetap `0xC002004A`, dan item-item reinit GET ikut `0xC0010003`/`0xC0010004`, model registrasi H1 terkonfirmasi pada build semasa dan H2 gugur untuk urutan ini; (b) GET_USB_SPEED di set yang sama menutup H6 tanpa run tambahan. Biaya: satu sesi perangkat read-only di unit sehat, nol perubahan kode. Ini satu-satunya gerbang bukti yang belum pernah diambil sejak v1.3.9.

**L2 — Di sesi yang sama atau sesi segar berikutnya, tekan "Partition Table via DA1 v2" SEBELUM BOOT_TO apa pun.** Menutup sisa H5 (CATA mayor `0x00040009`): READ ⇒ peta berubah dan bedah lanjut ke handler DA1 itu; `0xC0010003` ⇒ H5 gugur total. Read-only, nol kode baru.

**L3 — Bedah berkas murni (tanpa perangkat) bila ada kandidat DA Transsion MT6833 lain dari file firmware user sendiri:** jalankan metode invers yang sudah ada (cari modulus keyring publik di dalam DA2 kandidat — pemindai offline di Cek DA & Auth aplikasi + metode STATUS.md seksi 46) **sebelum** kandidat apa pun dikirim ke perangkat. Kandidat yang modulusnya ada di keyring adalah satu-satunya bentuk kandidat yang mengubah peta H1; kandidat per-DA lain hanya mengulang §2. Catatan batas dari seksi 46: kandidat asing juga harus lolos DAA di unit user — belum terbukti untuk DA lain mana pun, dan pengujian kirimnya adalah keputusan perangkat terpisah, bukan bagian bedah ini.

**L4 — Kosmetik kejujuran log (catatan saja, bukan build yang diusulkan di sini):** tambahkan nama `0xC002004A` = RsaOaepFailed ke `statusName()` pada bundel build berikutnya yang memang sudah disetujui — supaya log perangkat berikutnya menyebut gerbangnya dengan nama, bukan kode mentah. Tidak mengubah perilaku apa pun.

Yang **sengaja tidak** diusulkan: mengulang probe sinkron DA2 (H3 gugur), mengulang dummy dengan variasi isi (jawaban kriptografinya sudah terbukti), dan segala bentuk patch pada DA/SLA — di luar cakupan bedah ini.

---

## 6. Ringkasan vonis

- **T3a: LOLOS di perangkat** — 29 Nov 2026 08:58:52, v1.3.5, log `aio-p661n-log-20261129-090004_4_bb8l.txt` baris 363–424 (SYNC, SETUP_ENVIRONMENT, SETUP_HW_INIT_PARAMS, agent "preloader", SET_CHECKSUM_LEVEL, packet length 32768, storage UFS). Keyakinan TINGGI. Kerut: run pertama itu butuh dua tekanan Send DA (status ekor JUMP `0xFFFFFFFF` pada tekanan pertama).
- **Titik mati 3b sekarang: sesudah BOOT_TO DA2 stok berhasil** (ekor SYNC_SIGNAL), pada **gerbang SLA DA2** — SLA_ENABLED_STATUS = 1, dummy SET_REMOTE_SEC_POLICY dijawab **`0xC002004A` (RsaOaepFailed)**, dan semua bacaan terlindungi (CATA/UPLOAD/READ_DATA) dijawab `0xC0010003` (perintah tidak terdaftar). Terulang konsisten di log 113356 (v1.3.7, tanpa langkah SLA), 131527 (v1.3.8), 142331 (v1.3.9), 153402 (v1.3.10).
- **Hipotesis #1:** set perintah terlindungi DA2 hanya teregistrasi sesudah `sla_verify` lolos; verifikasi itu kriptografi RSA-OAEP + lapisan hash khas Transsion yang kunci privatnya tidak ada di satu pun sumber yang tersedia — jalur DA bertanda tangan resmi yang dipakai aplikasi **mentok di gerbang ini** (keyakinan TINGGI, gabungan bukti perangkat + bedah kode DA2).
- **Satu-satunya bukti yang belum diambil:** satu run read-only build semasa (reinit reads v1.4.2 + probe DA1 v2) — langkah L1/L2 di §5.
