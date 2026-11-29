# Bedah JUMP_DA — vonis tuntas (28 Nov 2026)

Pertanyaan: sesudah SEND_DA diterima penuh (status akhir 0x0000, DAA lolos)
di sesi PRELOADER dengan MT6833_2.bin, kenapa JUMP_DA "tidak berstatus OK"
menurut aplikasi (balasan dword=0x00002000, status u16=0x2000), kenapa
perangkat DA mode 0x2001 tidak pernah muncul, dan apa byte 0xC0 yang
menjawab upaya SEND_DA kedua di sesi yang sama?

**VONIS: Lompatannya BERHASIL di perangkat dan DA1 HIDUP di port yang
sama. Ada dua cacat aplikasi yang berantai: (1) `parseJumpDaReply`
membaca dword balasan JUMP_DA sebagai LITTLE-endian padahal perangkat
menjawab BIG-endian — byte balasan perangkat `00 20 00 00` adalah gema
alamat 0x00200000 yang PERSIS dituntut mtkclient, tetapi parse LE
menghasilkan 0x00002000 sehingga aplikasi menyatakan lompatan gagal dan
berhenti membaca; (2) sesudah itu aplikasi pergi mencari perangkat USB
BARU ber-PID 0x2001 untuk sesi DA, padahal untuk DA ini (dan untuk
kedua keluarga DA mtkclient, legacy maupun xflash) DA1 tetap berada di
koneksi USB yang sama dan mengirim byte sinkron 0xC0 di port itu —
byte 0xC0 yang "mengganggu" upaya SEND_DA kedua pukul 12:45:17 adalah
persis byte sinkron DA1 tersebut. Keyakinan: topologi koneksi-sama
±95% (dua alur acuan independen + klasifikasi usb_ids + log perangkat);
lompatan berhasil di perangkat ±90% (gema alamat BE cocok persis +
byte berikutnya di port itu persis byte sinkron yang diharapkan;
status ekor tidak pernah terbaca aplikasi — lihat §3 — jadi status==0
disimpulkan dari perilaku DA1, bukan dibaca langsung).**

---

## 1. Format kabel JUMP_DA — acuan vs aplikasi

### Acuan: mtkclient `mtk_preloader.py:708` `jump_da(addr)`

```python
if self.echo(self.Cmd.JUMP_DA.value):     # JUMP_DA = 0xD5 (bukan 0xD8;
                                          # 0xD8 = GET_TARGET_CONFIG)
    self.usbwrite(pack(">I", addr))       # alamat ditulis BE, TANPA baca gema
    resaddr = self.rdword()               # 4 byte BIG-endian (devicehandler.py:104
                                          # rdword: little=False -> unpack(">I"))
    if resaddr == addr:
        status = self.rword()             # 2 byte BIG-endian (devicehandler.py:116)
        time.sleep(0.1)                   # "Do NOT read status after sleep!"
        if status == 0: return True
```

Jadi urutan byte yang sah: `D5` (digemakan) → tulis `00 20 00 00` →
perangkat membalas `00 20 00 00` (gema alamat, BE) → `00 00` (status, BE).
Tidak ada tafsir lain di acuan. (`jump_da64`, 0xDE, adalah varian 64-bit
dengan byte mode tambahan — tidak dipakai untuk DA1 32-bit ini.)

### Aplikasi: `BromClient.jumpDa` (BromClient.kt:429) + `BromReadOnlyLogic.parseJumpDaReply` (BromReadOnlyLogic.kt:456)

- `sendCmd(0xD5)` — sama dengan acuan (tulis + baca gema 1 byte). ✓
- `write(be32(loadAddress))` — sama dengan acuan. ✓
- `read(4)` lalu parse: `dword` dirakit **LE** (`reply[i] shl (8*i)`,
  BromReadOnlyLogic.kt:460-461) dan `legacyStatusU16` = u16 **LE** dari
  dua byte pertama. Komentar di kode menyebut ini "tafsir spec §5
  (mtk_preloader.py jump_da)" — sitasi fungsinya benar, endianness-nya
  terbalik: `rdword()` acuan adalah BE.
- Karena parse menyatakan tidak cocok, `jumpDa` `return false` SEBELUM
  membaca status ekor (F3) — status asli tidak pernah dikonsumsi.

### Aritmetika aliran byte atas balasan perangkat yang tercatat

Log perangkat (dua sesi independen, 12:42:54 & 12:44:59, identik):
`balasan dword=0x00002000; status u16=0x2000`.

| Byte perangkat (urut) | `00` | `20` | `00` | `00` |
|---|---|---|---|---|
| Baca BE (acuan) | dword = **0x00200000 == alamat ✓** | | | |
| Baca LE (aplikasi) | dword = 0x00002000 ✗; u16[0..1] LE = 0x2000 ✗ | | | |

Satu-satunya susunan byte yang menghasilkan kedua angka log itu adalah
`00 20 00 00` — gema alamat BE yang sempurna. Perangkat menjawab persis
seperti yang dituntut acuan; aplikasi yang salah membaca. Pola ini
kembar dengan dua bug gema sebelumnya (handshake v1.1.0, SEND_DA
v1.2.0): keluarga cacat yang sama — asumsi bacaan menyimpang dari
protokol gema/ BE MediaTek — kali ini di endianness parse, bukan di
konsumsi gema.

## 2. Topologi sesudah lompatan — DA1 TIDAK re-enumerasi; ia sinkron di koneksi yang sama

### Kedua keluarga DA mtkclient sepakat

**Legacy** — `dalegacy_lib.py:596-605` (`upload_da1`):

```python
if self.mtk.preloader.send_da(da1address, da1size, da1sig_len, da1):
    if self.mtk.preloader.jump_da(da1address):
        sync = self.usbread(1)              # koneksi yang SAMA
        if sync != b"\xC0":
            self.error("Error on DA sync"); return False
        # lanjut: baca NAND_INFO (u32 BE), id NAND, EMMC_INFO, tulis
        # Rsp.ACK (0x5A, dalegacy_param.py:139), baca 3 byte ack,
        # set_stage2_config(), lalu brom_send() DA2 LEWAT DA1 —
        # semuanya di port yang sama.
```

**XFlash** — `xflash_lib.py:981-993` (`upload_da1`): urutan yang sama —
`jump_da(...)` lalu `sync = self.usbread(1)`, tuntut `b"\xC0"`, lalu
`self.sync()` (SYNC_SIGNAL), `setup_env()`, `setup_hw_init()` — juga di
koneksi yang sama. Inilah urutan yang ditiru `DaSessionClient.syncSession()`
aplikasi (0xC0 → SYNC_SIGNAL → SETUP_ENVIRONMENT → SETUP_HW_INIT_PARAMS);
protokol sesinya tidak salah — yang salah hanya transport-nya (§4).

Pemilihan keluarga di mtkclient (`mtk_daloader.py:243` `set_da`):
default **LEGACY**; XFLASH hanya bila kapabilitas preloader
(PL_CAP0_XFLASH_SUPPORT + blver > 1) atau chipconfig menyatakannya; XML
bila loader v6. Keluarga menentukan BAHASA sesudah byte sinkron, bukan
topologinya: di kedua keluarga host membaca 0xC0 di port lama. (Jalur
XML adalah mekanisme boot lain dan bukan file ini.)

Satu-satunya "reconnect" di alur legacy muncul BELAKANGAN dan bersifat
protokol eksplisit: sesudah DA2 hidup, `check_usb_cmd()` bisa meminta
USB high-speed (`set_usb_cmd` + tutup/buka port atas perintah DA,
dalegacy_lib.py:660-681) — bukan perburuan PID buta, dan bukan di tahap
DA1.

### PID 0x2001 bukan "DA mode" di acuan

`mtkclient/config/usb_ids.py:5-9`: 0x2000 DAN 0x2001 sama-sama
terklasifikasi `# MTK Preloader` (penanganan identik, -1). Di mtkclient
0x2001 hanyalah varian PID port preloader di sebagian perangkat — bukan
kelas perangkat DA hasil re-enumerasi. Di log perangkat user, perangkat
target TIDAK PERNAH muncul sebagai 0x2001; ia tetap ter-enumerasi
sebagai 0x2000 sampai 12:45:19 (sesudah lompatan 12:44:59) lalu lepas —
konsisten dengan DA1 hidup ±20 detik di port lama lalu keluar
(timeout/watchdog DA1), disusul burst preloader pendek = boot normal
HP sehat.

### Byte 0xC0 pukul 12:45:17 — hipotesis TERBUKTI (sejauh bukti log memungkinkan)

Urutan sesi kedua: lompatan 12:44:59 (gema BE benar, salah dibaca
aplikasi) → 12:45:10 user menekan "Hubungkan Sesi DA" (pindai 0x2001,
nihil) → 12:45:17 user mengulang Kirim DA di koneksi BromClient yang
masih terbuka: `sendCmd` menulis 0xD7 dan membaca 1 byte "gema" →
**0xC0**. Di titik itu peer di port tersebut bukan lagi preloader
(preloader yang masih hidup akan menggemakan 0xD7 dengan 0xD7, seperti
semua perintah sebelumnya). Byte pertama yang menunggu di port itu
adalah tepat byte yang kedua alur acuan tuntut sebagai tanda DA1 hidup.
Sesi pertama mereproduksi pola yang sama persis (lompatan 12:42:54 →
retry 12:43:02 menjawab 0xC0 → retry 12:43:12 hening → lepas 12:43:15).
Kesimpulan: **DA1 hidup di port yang sama dan byte sinkronnya tidak
pernah dikonsumsi aplikasi** — aplikasi meninggalkannya untuk berburu
perangkat yang tidak ada.

## 3. Yang TIDAK bisa dipastikan dari log (dicatat jujur)

- **Status ekor JUMP_DA tidak pernah terbaca.** `BromClient.read()`
  (BromClient.kt:191) membaca ke scratch 4096 byte dan membuang
  kelebihan byte dari transfer itu (`take = minOf(n, count - got)`).
  Maka dua kemungkinan tidak bisa dibedakan dari log: (a) preloader
  mengirim status `00 00` dan byte itu ikut terbuang/tertinggal tak
  terbaca; atau (b) implementasi preloader ini tidak mengirim status
  ekor pada JUMP_DA. Yang pasti: byte pertama yang terbaca sesudahnya
  di port itu adalah 0xC0, jadi status (bila ada) tidak menghalangi
  sinkron. Perbaikan J3+J6 menutup ketidakpastian ini permanen
  (pembaca ber-buffer + log byte mentah).
- **Keluarga DA1 file ini (legacy vs xflash) belum terbukti di
  perangkat.** Struktur kontainer (region[1] DA1 + region[2] DA2) dan
  default mtkclient mengarah ke legacy; bahasa pasca-sinkronnya beda
  total (legacy: DA1 langsung mengalirkan info NAND/eMMC lalu menunggu
  ACK 0x5A + config tahap-2 + DA2 via brom_send; xflash: DA1 menunggu
  SYNC_SIGNAL). Byte mentah sesudah 0xC0 pada uji berikutnya
  memutuskannya dalam sekali jalan (J5).
- **Endianness status BROM secara umum**: semua status yang pernah
  terbaca aplikasi bernilai 0x0000 (simetris LE/BE), jadi pilihan LE
  aplikasi di perintah lain belum pernah dibedakan perangkat. Acuan
  membaca SEMUA status dengan rword BE. Bundel perbaikan hanya
  menyentuh JUMP_DA (J2); pertanyaan globalnya dibiarkan terbuka dan
  tercatat, tidak ditebak.

## 4. Peta celah aplikasi (Q3)

1. `BromReadOnlyLogic.parseJumpDaReply` (BromReadOnlyLogic.kt:456-464):
   parse dword LE — akar kegagalan. `matchesAddress` adalah vonis yang
   dipakai `jumpDa`.
2. `BromClient.jumpDa` (BromClient.kt:429-458): status ekor (F3) hanya
   dibaca bila `matchesAddress` — tergerbang di belakang parse yang
   salah, jadi tidak pernah jalan; dan `readStatus()`-nya LE sedangkan
   acuan rword BE.
3. `BromClient.read()` (BromClient.kt:191-205): membuang kelebihan byte
   per transfer — bahaya akuntansi byte untuk SEMUA perintah, dan
   tersangka pembuang status ekor/sinkron pada salah satu sesi.
4. `MainActivity.kt:5741` sebenarnya SUDAH memasang kelanjutan yang
   benar: bila `jumpDa()` true → `brom.probeDaSync()` (BromClient.kt:712,
   baca mentah di koneksi yang sama). Jalur itu tidak pernah tercapai
   karena butir 1. `probeDaSync` sendiri membaca dengan pola
   scratch-buang yang sama (butir 3) — harus di atas pembaca ber-buffer
   supaya byte info DA1 tidak ikut terbuang.
5. "Hubungkan Sesi DA" (MainActivity.kt:5214-5216): memindai
   `deviceList` HANYA untuk VID 0x0E8D / PID 0x2001, membuka
   UsbDeviceConnection BARU, dan `DaSessionClient.open()` mengklaim
   interface di koneksi baru itu. Teks penjelas seksinya bahkan
   menegaskan "koneksi BROM yang lama sudah tidak berlaku" — asumsi
   desain yang keliru untuk DA ini (berasal dari model koneksi spec
   sesi; acuan file ini tetap di port lama). Agar T3a bisa sinkron
   dengan DA yang tinggal di koneksi BromClient: transport harus
   bisa diserahkan — DaSessionClient perlu mode attach ke
   koneksi+endpoint yang sudah diklaim (tanpa openDevice/klaim ulang;
   dua klaim atas satu interface dari dua koneksi tidak sah di
   Android), dan tombol itu harus mendahulukan transport hidup
   tersebut bila lompatan + 0xC0 sudah terbukti, dengan pindai 0x2001
   turun jadi fallback berlabel jujur.

## 5. SPESIFIKASI PERBAIKAN (belum dibangun — bundel berikutnya)

**J1 — endianness parse JUMP_DA** (`BromReadOnlyLogic.parseJumpDaReply`):
dword dibaca BIG-endian (`00 20 00 00` → 0x00200000); `matchesAddress =
(dwordBE == loadAddress)`. Tafsir ganda LE dihapus; komentar "tafsir
spec" dikoreksi. Balasan tetap dituntut 4 byte utuh.

**J2 — urutan baca jumpDa meniru acuan persis** (`BromClient.jumpDa`):
sendCmd(0xD5) → write(be32(addr)) → baca dword BE (tuntut == alamat) →
baca status u16 **BE** (tuntut 0) — status dibaca tanpa syarat parse
lain dan SELALU dikonsumsi. Tambahkan helper baca BE (rdwordBE/
rwordBE) di BromClient; JANGAN mengubah readStatus LE perintah lain
dalam bundel ini (lihat §3 butir 3 — belum ada bukti pembeda, jalur
lain terbukti jalan apa adanya).

**J3 — pembaca ber-buffer** (`BromClient`): ganti pola scratch-buang
dengan antrian byte persisten: satu-satunya penarik bulkTransfer
memasukkan semua byte ke FIFO; `read(n)` melayani tepat n byte dari
FIFO. Semua pemanggil lama mempertahankan tanda tangan. `probeDaSync`
dibangun ulang di atas FIFO (konsumsi tepat 1 byte untuk sinkron).

**J4 — konsumsi sinkron segera sesudah lompatan** (MainActivity jalur
Kirim DA + BromClient): begitu jumpDa true, TANPA menunggu ketukan
user, baca byte sinkron dari FIFO (timeout ±4 dtk, sam
...[truncated 2085 chars]