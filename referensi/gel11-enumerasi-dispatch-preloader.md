# GELOMBANG 11 — Enumerasi penuh dispatch USB preloader + gate mode + state pasca-gagal

Tanggal: 15 Des 2026. Lanjutan gelombang 10, metode sama: disassembly offline atas dump
`dump_preloader_ufs.bin` (SHA-256 `0a8b79574967e7cc4639db1011749bd19717998801e322fb817142b656e40b73`).
Fungsi dispatch utama: mulai ~0x208A20, loop baca byte perintah (echo) lalu cmp-berantai dari 0x208B16.
Tidak ada perangkat disentuh. Format per [G]: cmd → handler → input → check → verdict.

## Tabel enumerasi dispatch

```
cmd  | handler VA | isi          | input host        | check sebelum eksekusi                          | verdict
0x80 | 0x208E5A   | STAY_STILL   | tidak ada         | config getter 0x237C14 == 1 -> panggil reset leaf 0x2359C4 (usbdl_flag+rst_con internal); selain itu loop stay 0x208E76 | CONDITIONAL — satu-satunya kandidat baru (lihat bawah)
0x95 | 0x2089E4   | ?            | struct besar      | memset 0x234 + baca transport ke stack struct   | UNKNOWN (antrean detail)
0xA1 | ->0x208950 | WRITE16 echo | addr32, count, data16[] | addr genap, count!=0 & tanpa overflow, gate 0x23CD98 | BOUNDED (gate-delegated)
0xA2 | ->0x2088D4 | READ16_A2    | addr32, count     | addr<0x80000000, count!=0 & tanpa overflow, gate 0x23CD98 | BOUNDED (gate-delegated)
0xC4 | inline 0x208B4C | PWR_INIT | addr32, val32    | baca+echo saja di handler; efek di ctx/helper  | BOUNDED (fixed-size), efek UNKNOWN
0xC5 | 0x2090D4   | stub         | -                 | langsung status 0                             | BOUNDED (no-op)
0xC6 | 0x209028   | reg-get      | index16           | via getter 0x237AE8(idx, ctx, 0xFFFF)           | BOUNDED (index/table delegated)
0xC7 | inline 0x208B86 | PWR_WRITE16 | addr16, val16 | echo16 x2 lalu helper 0x237B28                  | BOUNDED (index/table helper), kedalaman helper UNKNOWN
0xD0 | ->0x2088D4 | READ16       | addr32, count     | sama worker 0xA2                                | BOUNDED (gate-delegated)
0xD1 | 0x208F4C   | READ32       | addr32, count     | addr<0x40000000, count!=0, anti-overflow, gate 0x23CD98(mode1) gagal->0x1000 | BOUNDED (terbukti perangkat: selektif)
0xD2 | ->0x208950 | WRITE16      | addr32, count, data | sama worker 0xA1                              | BOUNDED (gate-delegated)
0xD3 | 0x208EC2   | WRITE16_NO_ECHO | sama           | sama worker, mode echo 0                        | BOUNDED (gate-delegated)
0xD4 | 0x208FAA   | WRITE32      | addr32, count, data | sama cek READ32; gate mode0 gagal->0x1001       | BOUNDED (terbukti perangkat)
0xD5 | 0x208DD8   | JUMP_DA      | addr32            | byte flag global == 1 (hanya dari SEND_DA sukses) else 0x7024 | BOUNDED (terbukti perangkat)
0xD7 | 0x208C7E   | SEND_DA      | addr,len,sig_len+data | cap 0x400000, cap 0x60000, sig_len<=len, dest tetap 0x40200000, RSA, wipe | BOUNDED (gelombang 10)
0xD8 | 0x208E88   | GET_TARGET_CONFIG | -           | baca 3 bit config (0x24DB84/0x24DBE8/0x24DBD8), echo dword | BOUNDED (info leak by design)
0xDB | 0x2090D4   | UART1_LOG_EN | -                 | stub status 0                                 | BOUNDED (no-op)
0xE1 | 0x209070   | GET_ME_ID    | -                 | memset16 + getter 0x24928C + kirim 16B          | BOUNDED (info)
0xE7 | 0x2090A2   | GET_SOC_ID   | -                 | memset32 + getter 0x2492BC + kirim 32B          | BOUNDED (info)
0xF0 | inline 0x208C10 | ZEROIZATION | dword magic | subs vs konstanta statis di pool; beda -> status -1 | MAGIC-GATED, destruktif by design — JANGAN DITEMBAK
0xFB | 0x208C50   | GET_PL_CAP   | -                 | kirim konstanta (7, 0, ...)                     | BOUNDED (info stub)
0xFD | 0x208C72   | GET_HW_CODE  | -                 | (kecil, tidak dibedah detail gelombang ini)     | UNKNOWN-kecil (antrean)
0xFE | inline 0x208C3A | GET_BL_VER | -               | kirim byte ver + dword global                   | BOUNDED (info)
(tanpa case) | loop 0x208AEC | SEND_AUTH 0xE2, SLA 0xE3, CMD_C8 0xC8, OLD_SLA 0xC1-0xC3, semua byte lain | - | tidak ada cmp/handler; digemakan lalu loop baca berikutnya | TIDAK DIIMPLEMENTASIKAN (gelombang 10)
```

Helper bersama yang terlihat: baca-echo dword 0x208894, tulis-echo dword 0x208830,
baca-echo word 0x208864, tulis-echo word 0x208808, gate memori 0x23CD98 (mode 0=tulis, 1=baca),
getter/setter register-index 0x237AE8/0x237B28, reset leaf 0x2359C4, thunk 0x2359C0 -> 0x245A60.

## Temuan kunci: cmd 0x80 (STAY_STILL) memanggil jalur reset internal — dengan gerbang config

Handler 0x208E5A: kirim status 0, delay, call 0x227FD0, log (tag "[UDL]" ter-resolve dari pool),
call thunk 0x2359C0 (→ 0x245A60: tulis konstanta 0x1971 ke global, branch ke 0x245A5C),
lalu call 0x235A7A: getter config 0x237C14; **bila hasil == 1 → panggil reset leaf 0x2359C4**
(isi persis reset_to_brom internal: tulis 0xAD98 ke misc_lock 0x1001A100, RMW bit0 rst_con 0x1001A108,
0 ke misc_lock, nilai boot_misc0 terhitung (timeout<<2 & 0xFFFC | enable | 0x444C0000) ke 0x1001A080).
Reset leaf mengembalikan bx lr — reset fisik terjadi karena bit rst_con memicu watchdog sesudahnya.
Bila config != 1: handler looping di 0x208E76 (stay-still murni, perangkat tetap di sesi preloader).

Artinya: 0x80 adalah **satu-satunya case dispatch yang secara internal bisa memicu jalur
reset-ke-BROM tanpa WRITE32 host**. Gerbangnya satu-satunya: nilai config yang dibaca
getter 0x237C14 (yang pada gilirannya memanggil 0x235F14 dan bila itu nonzero mengambil
nilai index 0xA88 via 0x237AE8; bila 0x235F14 == 0 hasilnya return 1 — semantik persis
0x235F14 belum dibedah, jadi arah gerbang pada unit kita UNSETTLED dari meja ini).

Biaya probe bila user kelak menyetujui: satu byte 0x80 dalam sesi preloader tertahan yang sudah
terbukti, lalu amati enumerasi. Ekspektasi jujur: stay-loop saja (perangkat diam di preloader,
pulih dengan cabut USB) — atau, bila config ternyata 1, reset dan BROM muncul.
Gelombang 11 adalah enumerasi offline; probe ini TIDAK ditembakkan di gelombang ini,
dan keputusan menembaknya tetap di user (aturan proyek: uji perangkat selalu tangan user).

## (2) Gate mode 0x249710 — sumber dan penulis config word

- Yang dibaca: `**0x269D28` (pointer di .data → pointer → config word) — VA hasil hitung pool
  di 0x249712: pool 0x00020610 + PC. Nilai: 0 = skip verify, 0x11 (17) = verify required,
  0x22 (34) = dynamic (cek register via 0x24DB84), selain itu log + assert 0x23613C.
- Penulis: TIDAK ditemukan di dispatch USB. Tidak ada case yang menulis ke struktur config itu;
  semua jalur tulis memori (0xD1/0xD3/0xD4/worker16) lewat gate 0x23CD98 yang pada perangkat
  terbukti menolak di luar whitelist selektifnya (RAM read 0x1000, misc_lock write 0x1001).
  Kesimpulan aman: config word ditulis init boot-time dari efuse/secboot — **bukan state yang
  bisa dipengaruhi host pre-DA lewat permukaan yang ada**. Identitas persis fungsi init penulisnya:
  UNSETTLED (tidak ditelusuri gelombang ini), tetapi tidak ada permukaan host yang menjangkaunya.
- Gate 0x23CD98 sendiri (dipakai READ/WRITE 16/32): mode 1=baca (gagal -> status caller 0x1000),
  mode 0=tulis (gagal -> 0x1001). Isi whitelist-nya belum dibedah (antrean detail);
  bukti perangkat sudah cukup untuk kelasnya: register watchdog terbaca lolos,
  RAM 0x00200000 ditolak, misc_lock 0x1001A100 ditolak.

## (3) State sesi sesudah RSA gagal (0x7024)

- Wipe sinkron: di jalur gagal SEND_DA, handler memanggil memset(dest=0x40200000, 0, len)
  (0x208DB2) **sebelum** mengirim status akhir. Selektif pada buffer DA di 0x40200000 —
  buffer itulah satu-satunya salinan DA hasil terima (destinasi dipatok gelombang 10).
- Flag "DA sah" tetap 0 → JUMP_DA tetap 0x7024. Tidak ada eksekusi parsial.
- Dispatch LOOP BERLANJUT: sesudah status dikirim, handler kembali ke loop head 0x208AEC
  dan byte perintah berikutnya diterima di sesi yang sama. Jadi sesi tidak mati oleh penolakan
  SEND_DA dari sisi protokol — yang mati hanya kelanjutan alurnya di host bila host memilih berhenti.
- Sisa state: field len/sig_len di ctx struct tetap tertulis (0x235940) — nilainya milik host
  sendiri yang mengirimnya; bukan info leak baru. Salinan parsial lain di luar buffer tujuan
  tidak ditemukan di handler ini.

## Kesimpulan gelombang 11

- Enumerasi dispatch lengkap: 23 case terpetakan + kelompok tak-terimplementasi.
- Semua case memori lewat satu gate (0x23CD98) dengan kelas penolakan terbukti perangkat;
  semua case info bounded; SEND_AUTH/SLA/C8 tidak ada.
- Dua item UNKNOWN masuk antrean detail (0x95 fungsi besar di 0x2089E4; isi whitelist 0x23CD98;
  efek persis 0xC4/0xC7 helper; semantik 0x235F14 untuk gerbang 0x80).
- Satu kandidat probe baru yang sah dari enumerasi: **cmd 0x80 di sesi preloader tertahan**
  (satu byte; hasil yang mungkin: stay-loop saja — pulih cabut USB — atau reset internal
  ke BROM bila config == 1). Belum ditembakkan; keputusan di user.
- Tidak ada permukaan lain di dispatch yang unbounded.


## Koreksi gelombang 11b (15 Des, bedah lanjutan 0x235F14 + 0x237AE8 + 0x238F08)

Temuan yang mengubah bacaan baris 0x80 dan poin (2) di atas:

1. **0x235F14 adalah stub konstan**: isinya persis `movs r0,#1; bx lr` (VA 0x235F14: bytes 01 20 70 47).
   Jadi cabang "nol -> return 1" di wrapper 0x237C14 TIDAK PERNAH diambil; wrapper selalu
   mengambil jalur fetch index 0xA88 dan mengembalikan nilainya.
2. **Getter 0x237AE8** = ekstrak bitfield dari bacaan register-index:
   panggil 0x23904C(index, &raw) (thunk ke worker 0x238F08 mode baca r0=0),
   lalu `*out = (raw >> shift) & mask` (arg r2=mask-1 form, r3=shift).
   Untuk index 0xA88 dipanggil dengan mask-arg 1, shift 0 -> nilai akhir = bit0 register index 0xA88.
3. **Worker 0x238F08** = transaksi PMIC via wrapper MMIO 0x10026880 (command),
   0x10026884 (data tulis), 0x10026894 (data baca), 0x100268A4 (trigger/selesai),
   status poll di 0x100268A8 (ubfx bit1-3). Index host diperiksa hanya `index>>16==0` (err 3)
   dan `value>>16==0` (err 4) — TIDAK ADA allowlist index di worker ini.
   Mode tulis (r5=1) menulis command = index | (1<<29), data = value.
4. **Setter 0x237B28** = baca-modifikasi-tulis bitfield lewat worker yang sama
   (mask arg penuh di jalur 0xC7: r2=0xFFFF, shift 0).
5. **Penulis gate untuk 0x80**: cmd dispatch **0xC7 (PWR_WRITE16, inline 0x208B86)**
   membaca addr16+val16 dari host (echo16 keduanya) lalu memanggil setter 0x237B28.
   Pembaca verifikasi: cmd **0xC6** (getter index via 0x237AE8, handler 0x209028).
   Jadi rantai pre-auth yang lengkap dari enumerasi ini:
   0xC7 tulis PMIC idx 0x0A88 bit0=1 (bila bit itu writable di silicon — TIDAK TAHU,
   bisa efuse/OTP read-only) -> verifikasi baca via 0xC6 -> 0x80 picu reset leaf 0x2359C4.
   Tidak satu pun dari ketiganya butuh DA, verifikasi tanda tangan, atau WRITE32.
6. Fisik index 0x0A88: register PMIC 16-bit (famili MT6359, nama persis TIDAK TAHU tanpa
   datasheet/regmap — TIDAK ditebak di sini). Nilai bit0 pada unit ini juga TIDAK TAHU
   sampai dibaca dari perangkat.
7. Jawaban upside BROM (dari STATUS proyek, bukan asumsi baru): linecode/kamakiri TERBUKTI hidup
   di BROM Transsion MT6833 produksi (log Pova 5 Pro #1001; kegagalannya di anti-rollback,
   bukan di eksploit). BROM P661N sendiri (stepping persis) belum pernah terenumerasi — TIDAK TAHU.
   MT6833 BROM bukan MT6878 V6 yang menolak kamakiri2/carbonara/hashimoto (issue #461).
   Jadi bila 0x80 berhasil memunculkan 0x0003, permukaan Kamakiri2 memang ada di keluarga ini;
   gerbang berikutnya tetap DA2 SLA untuk 3b (pasangan ter-hash adalah desainnya, belum teruji).

Koreksi ini MENGGANTIKAN bacaan poin (2) di badan dokumen: config word gate-mode
0x249710 (**0x269D28) tetap boot-time, tetapi config untuk gerbang 0x80 adalah
register PMIC 0x0A88 bit0 dengan permukaan tulis host (0xC7) yang terpetakan.
Probe yang mungkin (belum ditembakkan, keputusan user): sesi tertahan ->
baca 0xC6 idx 0x0A88 (info) -> tulis 0xC7 idx 0x0A88 val 1 -> baca ulang 0xC6 ->
hanya bila bit terbaca 1, kirim 0x80 satu byte dan amati enumerasi.
Risiko tulis PMIC tidak diketahui efek sampingnya (register tak dikenal) —
itu sebabnya urutan baca-dulu wajib, dan tahap tulis butuh keputusan eksplisit user.
