# Bedah SEND_DA status 0x2000 — vonis tuntas (28 Nov 2026)

Pertanyaan: kenapa upaya SEND_DA pertama di perangkat (v1.2.0, sesi PRELOADER
tertahan, file terpin MT6833_2.bin) "ditolak di tahap parameter, status=0x2000"
dalam dua sesi independen — apakah DAA menolak DA Transsion kita?

**VONIS: Perangkat TIDAK PERNAH menolak apa pun. Parameter yang dikirim
aplikasi BENAR PERSIS. Yang salah adalah cara aplikasi MEMBACA jawaban:
`BromClient.sendDaImage` tidak mengonsumsi gema (echo) parameter SEND_DA,
sehingga `readStatus()` membaca 2 byte pertama GEMA ALAMAT MUAT sebagai
"status": be32(0x00200000) = byte `00 20 00 00` → u16 LE = 0x2000. Aplikasi
lalu membatalkan sendiri sebelum satu byte DA pun terkirim, dan status asli
perangkat tidak pernah dibaca. Penerimaan DAA di unit user tetap BELUM
TERUJI — bukan gugur, bukan lolos.**

---

## 1. Jalur runtime yang sebenarnya (bukan parser lain)

Tombol "Kirim DA + Lompat" (klasik, di luar tangga Linecode):

- `MainActivity.kt:5695` — cabang klasik (`ladder.t2Passed == false`):
  `brom.sendDa(bytes)` dengan byte file pilihan user apa adanya.
  (Cabang tangga di `:5693` memanggil `sendDaImage` langsung — di luar sesi uji ini.)
- `BromClient.kt:388` `sendDa(daBytes, loadAddress = DA_LOAD_ADDR)` —
  `DA_LOAD_ADDR = 0x00200000` (`BromClient.kt:72`).
- `BromClient.kt:391` → `DaInspectorLogic.extractDa1(daBytes, 0x200000)`
  (`DaInspectorLogic.kt:352`): parser kontainer yang SAMA dengan yang
  menghasilkan angka acuan (region alamat 0x00200000 pertama yang cocok).
- `BromClient.kt:409` → `sendDaImage(payload, sigLen, sendAddr)`
  (`BromClient.kt:448`): `sendCmd(0xD7)`, lalu `write(be32(addr))`,
  `write(be32(payload.size))`, `write(be32(sigLen))` (`:449-452`),
  lalu `readStatus()` (`:453`, implementasi `:213`).

## 2. Eksekusi parser asli pada file asli (harness kotlinc, 28 Nov)

`DaInspectorLogic.kt` produksi dikompilasi utuh (resep kotlin-compiler-
embeddable 2.0.20 yang sama dengan suite proyek) dan dijalankan pada
`~/workspace/rea-cases/da-diablosat/MT6833_2.bin`:

```
file size = 771152
file sha256 = fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02
entryHwCode = 0x6833 (26675)
region.offset = 14812
region.length = 334360
region.addr = 0x00200000 (2097152)
region.sigLen = 256
payload.size = 334360
payload sha256 = df4640211d9212131a7fce484c7eb7a4eccbb3c12444b01889e0e34c9e4749c8
code-only (334104 B) sha256 = 134994ed157ee5db7c1c26443e8768ee13eda3920927c15672cdbfd92c6ea27c
```

**Tuple parameter SEND_DA yang benar-benar dikirim perangkat saat uji:
(alamat 0x00200000, panjang 334360, sig_len 256)**, payload = byte file
offset 14812..349172 (334.360 byte, sha256 `df464021…`, termasuk ekor
tanda tangan 256 byte; kode murni 334.104 byte sha256 `134994ed…`).
Tuple ini IDENTIK dengan yang dikirim mtkclient untuk file yang sama
(lihat §4). Angka lama "DA1 236.724 byte / hash 1a7c5e0e…" di STATUS.md
lama adalah SALAH dan tidak bersumber (hanya pernah ada sebagai satu
kalimat di STATUS.md sendiri) — sudah dikoreksi.

## 3. Dekode baris log perangkat, field per field

Baris log perangkat: `region DA1 entri HW 0x%04X diekstrak: 26675 byte
@0x00051A18 (sig 2097152 byte) dari file 256 byte.`

Sumbernya `BromClient.kt:397-402`:

```kotlin
"SEND_DA: kontainer AllInOne terdeteksi — region DA1 entri HW 0x%04X diekstrak: " +
    "%d byte @0x%08X (sig %d byte) dari file %d byte.".format(
        extraction.entryHwCode, payload.size, sendAddr, sigLen, daBytes.size,
    )
```

Dua cacat dalam satu ekspresi:

1. `.format(...)` hanya mengikat literal SETELAH `+` (presedensi operator),
   jadi `%04X` di literal pertama TIDAK PERNAH disubstitusi — tampil mentah.
2. Literal kedua cuma punya 4 penentu format tetapi diberi 5 argumen →
   semua nilai BERGESER SATU, argumen terakhir (ukuran file) dibuang diam-diam
   (String.format mengabaikan argumen berlebih).

| Teks di log | Seharusnya | Nilai sebenarnya |
|---|---|---|
| `entri HW 0x%04X` | `entri HW 0x6833` | entryHwCode = 0x6833 |
| `26675 byte` | `334360 byte` | 26675 = 0x6833 desimal (hw code tercetak sebagai "ukuran") |
| `@0x00051A18` | `@0x00200000` | 0x51A18 = 334360 (ukuran tercetak sebagai "alamat") |
| `sig 2097152 byte` | `sig 256 byte` | 2097152 = 0x200000 (alamat tercetak sebagai "sig") |
| `dari file 256 byte` | `dari file 771152 byte` | 256 = sig_len (sig tercetak sebagai "ukuran file") |

Harness yang sama mereproduksi baris log perangkat PERSIS dari ekspresi
verbatim di atas: `… 26675 byte @0x00051A18 (sig 2097152 byte) dari file
256 byte.` — bukti dekode ini bukan tafsir.

## 4. Protokol acuan (mtkclient, source lokal) — parameter DIGEMAKAN

- `Library/Port.py:250` `echo(data)`: int dikemas `pack(">I", data)` (BE),
  ditulis, lalu **dibaca kembali sejumlah byte yang sama dan WAJIB sama**
  — perangkat menggemakan setiap parameter.
- `Library/mtk_preloader.py:1090` `send_da(address, size, sig_len, dadata)`:
  echo perintah 0xD7, **echo(address), echo(len), echo(sig_len)** — ketiga
  gema dikonsumsi — BARU `status = self.rword()`. Bila status di luar
  0..0xFF → error bernama dari tabel. Status khusus 0x1D0D → jalur SLA.
- `Library/DA/legacy/dalegacy_lib.py:556,565-598` `upload_da1()`: membaca
  `region[1]` (m_buf/m_len/m_start_addr/m_sig_len) dan memanggil
  `preloader.send_da(da1address, da1size, da1sig_len, da1)` — tuple yang
  sama persis dengan aplikasi kita. Kelas `mtk_preloader` yang sama melayani
  koneksi BROM maupun PRELOADER (port preloader bukan mode lain; `is_brom`
  hanya mengubah penanganan SLA & syarat patch hash) — **tidak ada perintah
  pembuka khusus sebelum SEND_DA di port preloader.**
- `Library/error.py:455-456` (dict `ErrorCodes`, dipakai `ErrorHandler.status`):
  `0x2000: "AUTH_IMAGE_VERIFY_FAIL"`, `0x2001: "DA_IMAGE_SIG_VERIFY_FAIL"`.
  Nama 0x2000 itu ada — tetapi dalam kejadian ini IRRELEVAN: byte yang
  dibaca aplikasi bukan status sama sekali (lihat §5).

Kode aplikasi sendiri sebenarnya SUDAH tahu aturan gema ini:
`BromClient.kt:544` `writeEcho32` berdokumen "protokol parameter BROM:
semua parameter digemakan" dan dipakai dengan benar oleh jalur 0xDA
(`bromRegisterAccess`). Jalur SEND_DA adalah satu-satunya yang menulis
parameter dengan `write()` polos lalu langsung membaca status.

## 5. Mekanisme "status 0x2000" — deterministik, bukan jawaban perangkat

Sesudah `write(be32(0x00200000))`, perangkat menggemakan `00 20 00 00`.
`readStatus()` (`BromClient.kt:213`) membaca 2 byte pertama gema itu dan
mengurai LE: `0x00 | (0x20 << 8)` = **0x2000**. Simulasi bacaan ini di
harness menghasilkan tepat `0x2000`. Karena alamat muat DA1 memang
0x00200000, "status" palsu ini muncul di SETIAP upaya, di sesi mana pun —
cocok dengan reproduksi identik di dua sesi perangkat. Sisa 10 byte gema
(2 byte alamat + 4 ukuran + 4 sig_len) plus status asli yang tak terbaca
mengotori aliran → upaya ulang di sesi yang sama menjawab gema perintah
0xD7 dengan 0x00 (desinkronisasi), persis seperti log perangkat.

Dua kesimpulan protokol yang menyertai:

- **Status tahap parameter TIDAK BISA menjadi vonis tanda tangan DAA**:
  saat status itu dibaca, perangkat belum menerima satu byte DA pun —
  tidak ada yang bisa diverifikasi tanda tangannya. Cek tahap parameter di
  tabel mtkclient bersifat deklaratif (0x1D14 sig_len > len, 0x1D15 sig_len
  nol saat DAA aktif, 0x1D0D SLA, dst.). Verifikasi tanda tangan DA yang
  asli hanya mungkin sesudah transfer data utuh — di ekor jawaban
  (checksum + status akhir) yang memang sudah dibaca `sendDaImage`
  sesudah transfer; kegagalan tanda tangan asli akan muncul DI SANA
  (keluarga 0x2001 `DA_IMAGE_SIG_VERIFY_FAIL`).
- Jadi data perangkat 28 Nov TIDAK membuktikan apa-apa tentang DAA —
  baik menolak maupun menerima. Gerbang DAA unit user (config 0x00000005:
  SBC on, SLA off, DAA on) tetap pertanyaan terbuka yang hanya bisa
  dijawab uji ulang sesudah perbaikan di bawah.

## 6. Cacat sampingan yang ketemu sekalian: JUMP_DA

`mtk_preloader.py:708` `jump_da`: tulis alamat (BE), `rdword()` harus ==
alamat, lalu `rword()` status HARUS 0. `BromClient.jumpDa` (`:421`) hanya
membaca dword 4 byte dan menafsir dword == alamat sebagai sukses — status
u16 sesudahnya tidak dibaca (berpotensi sisa byte mengotori probe sinkron
berikutnya + positif palsu bila dword itu gema). Masuk spesifikasi
perbaikan sebagai butir sekunder.

## 7. SPESIFIKASI PERBAIKAN (belum dibangun — bundel berikutnya)

**F1 — konsumsi gema parameter SEND_DA** (`BromClient.sendDaImage`,
`BromClient.kt:448-456`): ganti tiga `write(be32(...))` polos dengan
`writeEcho32(...)` yang sudah ada di kelas yang sama (`:544`):

```kotlin
if (!sendCmd(CMD_SEND_DA)) return false
if (!writeEcho32(sendAddr)) { log("SEND_DA: gema alamat muat tidak cocok — batal."); return false }
if (!writeEcho32(payload.size)) { log("SEND_DA: gema panjang tidak cocok — batal."); return false }
if (!writeEcho32(sigLen)) { log("SEND_DA: gema sig_len tidak cocok — batal."); return false }
val statusAfterParams = readStatus()
```

Sesudah itu `readStatus()` membaca status ASLI tahap parameter; bila
!= 0, log dengan nama status (tabel `BromReadOnlyLogic.statusName` /
padanan ErrorCodes) dan batal — itulah titik di mana penolakan perangkat
yang asli (bila ada) akan terlihat pertama kali. Perlakuan khusus
0x1D0D (SLA) TIDAK ditambah di bundel ini (unit user SLA off terbukti;
menambah jalur SLA = ruang lingkup lain).

**F2 — perbaiki baris log ekstraksi** (`BromClient.kt:397-402`): jadikan
SATU literal format utuh dengan 5 penentu untuk 5 argumen:

```kotlin
log("SEND_DA: kontainer AllInOne terdeteksi — region DA1 entri HW 0x%04X diekstrak: %d byte @0x%08X (sig %d byte) dari file %d byte."
    .format(extraction.entryHwCode, payload.size, sendAddr, sigLen, daBytes.size))
```

Hasil yang diharapkan di log: `entri HW 0x6833 diekstrak: 334360 byte
@0x00200000 (sig 256 byte) dari file 771152 byte.`

**F3 — JUMP_DA baca status ekor** (`BromClient.jumpDa`, `:421`): sesudah
dword balasan == alamat tujuan, baca `readStatus()` dan tuntut 0
(men
...[truncated 2559 chars]