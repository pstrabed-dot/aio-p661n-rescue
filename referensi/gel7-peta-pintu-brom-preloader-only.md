# Gelombang 7 — Peta Pintu BROM untuk Unit Preloader-Only (P661N, UBL off)

Tanggal: 14 Des 2026 (WIB). Sifat: riset baca-saja + pembacaan log PC pemilik unit. Tidak ada perintah yang dijalankan ke perangkat dari dokumen ini.
Subjek: unit D-DNI — itel P55 5G P661N, MT6833, HW `0x0989`, UBL off, tanpa fastboot/ADB, preloader `0x2000` hidup, crash selalu kembali ke `0x2000`.

Dokumen pendamping: [`gel5-A-brom-testpoint.md`](gel5-A-brom-testpoint.md) (peta metode untuk unit **UBL on + root**) dan [`gel5-B-linecode-dossier.md`](gel5-B-linecode-dossier.md) (linecode/kamakiripl).

Label bukti yang dipakai: **Terbukti** (log/uji nyata) / **Terbukti di chipset lain** / **Klaim tool** (tulisan tool, bukan hasil) / **Teori** (mekanisme masuk akal, nol laporan) / **Mati-dibuktikan** (sudah diuji dan gagal).

---

## 1. When BROM actually appears

BROM adalah tahap **pertama** setiap power-on di MTK. Ia tidak "dipanggil" dari PC; ia hanya **tinggal** di mode dengar USB (`0E8D:0003`) dalam tiga kondisi:

1. **Preloader tidak ada / gagal validasi / gagal dimuat** — BROM tidak punya tujuan lompat, lalu berhenti mendengar di USB. Ini mekanisme di balik "erase preloader → BROM" dan di balik hardbrick yang "jatuh sendiri ke BROM".
2. **Boot key ter-sample saat reset** — pad `KCOL0` (matriks keypad) ke GND, atau tombol volume yang dirutekan ke jalur itu, dibaca BROM sebelum ia memutuskan lompat ke preloader.
3. **Baterai absen secara elektrik saat power-on** — BROM menunggu; ini butuh lepas konektor baterai.

Konsekuensi yang penting untuk unit ini: **selama preloader sehat, BROM tidak ada di bus USB.** Preloader yang berhasil dimuat menutup pintu itu, dan tidak ada perintah dari sisi PC (termasuk "crash") yang bisa membukanya kembali tanpa (a) mengubah isi partisi preloader, atau (b) membuat reset berikutnya ter-sample sebagai boot key, atau (c) membuat preloader gagal dimuat.

---

## 2. Every known entry method, judged for this unit

| # | Metode | Mekanisme | Bukti | Status untuk unit D-DNI | Risiko / izin |
|---|---|---|---|---|---|
| 1 | **Vol Down saja**, tahan, lalu colok (tool sudah menunggu) | Boot key di-sample saat power-on | Ada laporan pemilik P661N (Hovatek) yang mendapat **preloader** `0x2000`, bukan BROM | **Klaim, arahnya salah**: yang muncul preloader | Nol. Boleh |
| 2 | **Vol Up saja**, varian sama | idem | Generik MTK (hint mtkclient: "vol up, vol dwn, or all hw buttons") | Belum diuji terpisah di unit ini | Nol. Boleh |
| 3 | **Vol Up + Vol Down** (+ Power) | idem | Terdokumentasi sebagai boot key P661N (2 panduan flash) | **Mati** di HP user lewat OTG; belum mati di PC dengan tool menahan port | Nol. Boleh (sekali, terstruktur) |
| 4 | **Tanpa tombol** | Preloader murni | Log unit ini sendiri: `0x2000` | **Terbukti** — ini yang selama ini didapat | Nol |
| 5 | **Crash preloader** (mtkclient / AUP / TFM) | Payload memfault preloader → SoC reset → preloader dimuat ulang | Log unit ini: "crash succeed" tanpa enumerasi `0x0003`; kasus Transsion MT6833 lain juga gagal (`DAA_SIG_VERIFY_FAILED`) | **Mati-dibuktikan** di unit ini | Crash berulang dilarang pemilik |
| 6 | **Crash sambil tahan Vol Up sepanjang proses** | idem + berharap reset berikutnya ter-sample sebagai boot key | Teori; tidak ada laporan publik | **Belum dicoba** — varian murah, 1 percobaan | Rendah. Butuh izin |
| 7 | **Crash via payload AUP v165** (bukan mtkclient) | Implementasi crash berbeda; timing/hasil bisa beda | Teori; AUP punya payload sendiri | **Belum dicoba** — 1 percobaan | Rendah. Butuh izin |
| 8 | **Hapus / korup preloader** (`dd`, `fastboot erase`, write memory) | Tanpa preloader valid, BROM jatuh sendiri | **Terbukti generik** di banyak MTK; **nol bukti P661N**; Hovatek P661N justru mentok `STATUS_BROM_SEND_DA_FAIL 0xC0060003` sesudah BROM | **Terlarang** di unit ini (preloader = aset terakhir) dan **melingkar**: FORMAT ada di set terlindungi DA2 → butuh SLA/BROM | Tinggi. Dilarang pemilik |
| 9 | **Test point** (`KCOL0`→GND, atau tahan `CLK`/`DAT0`) | Boot key / storage ditahan agar preloader gagal dimuat | Terbukti di board MT6833 lain (Oppo A79 5G, Samsung A13/A14 5G); **nol rujukan P661N** | **Tertutup**: tanpa bongkar; bitmap P661N hanya berbayar & belum terverifikasi | Tinggi. Dilarang pemilik |
| 10 | **Lepas baterai saat colok USB** | BROM menunggu bila baterai absen | Teori generik (DeepWiki) | **Tertutup**: butuh bongkar | Tinggi. Dilarang |
| 11 | **Deep discharge** (baterai habis total) | Dianggap memaksa BROM | **Nol sumber** | **Tidak dipakai** — bukan metode | Nol, tapi sia-sia |
| 12 | **Kabel BROM khusus** | Short/resistor di jalur data | **Nol sumber MTK** yang berhasil; hanya cerita EDL Qualcomm | **Tidak dipakai** | Nol. Jangan beli |
| 13 | **`adb reboot edl` / `fastboot oem brom` / meta mode** | Reboot software ke mode rendah | Untuk sebagian device hanya menghidupkan **preloader**; nol laporan Transsion | **Mati**: tidak ada ADB, tidak ada fastboot | Nol |
| 14 | **Hardbrick "jatuh sendiri ke BROM"** | Konsekuensi dari #8, bukan metode mandiri | Prinsip generik | **Bukan pintu yang bisa dicari**; ini efek samping kalau preloader akhirnya gagal dimuat | — |
| 15 | **Dongle berbayar** (UMT PL Exploit, Infinity "BROM On\|Off") | Exploit preloader milik vendor, masuk lewat `0x2000` | Klaim vendor; **P661N tidak terdaftar** di daftar model | **Di luar scope** (bukan free/open source) | Berbayar, tak terverifikasi |
| 16 | **Linecode / kamakiripl** | Menambal konfigurasi keamanan **di konteks preloader** → DA unsigned diterima | Terbukti di **BROM** Transsion MT6833 (gagal di anti-rollback); **nol laporan dari preloader** | **Satu-satunya jalur software yang tidak butuh BROM** — terbuka, bukan pasti | Sedang. Satu sesi satu percobaan |
| 17 | **Auth resmi / service center** | Full flash firmware seversi dengan kredensial | Jalur yang memang dikenal | **Paling pasti**, di luar software | Biaya |

---

## 3. Why crash loses structurally here

Urutan yang benar-benar terjadi di unit ini:

```
power-on → BROM → preloader (valid) → [tool crash] preloader memfault
        → SoC reset → BROM → preloader (valid, sama persis) → 0x2000
```

Crash tidak mengubah partisi apa pun — preloader tidak punya primitif tulis. Jadi setiap reset memuat preloader yang sama sehatnya, dan BROM kembali menyerahkan kendali. Yang bisa mengubah hasil hanya tiga hal di §1: preloader rusak, boot key ter-sample, atau baterai absen.

Karena itu:

- Tulisan **"Force preloader to BootROM(0)... crash succeed!"** adalah **klaim tool** bahwa payload terkirim dan preloader berhenti menjawab. Itu **bukan** bukti BROM. Bukti BROM hanya satu: **enumerasi PID `0x0003`** (WinUSB atau COM) di Device Manager / log AIO.
- "Crash berhasil tapi tetap `0x2000`" bukan kegagalan teknik — itu hasil yang **diharapkan** dari preloader sehat. Mengulanginya tidak mengubah struktur.

---

## 4. What is still open, in order

1. **Crash + tahan Vol Up sepanjang proses** — satu percobaan. Tujuannya bukan "crash lebih keras", tapi membuat reset berikutnya ter-sample sebagai boot key.
2. **Crash via AUP v165** — satu percobaan, implementasi berbeda dari mtkclient.
3. **Linecode/kamakiripl dari preloader** — `--ptype kamakiripl --loader MT6833_2-PAIR-KAMAKIRI.bin`. Ini bukan pintu BROM, tapi melewati gerbang yang sama (DA unsigned). Butuh port stabil dan timing; satu sesi satu percobaan.
4. **Bersiap, bukan berharap**: kalau linecode/crash membuat preloader gagal dimuat, BROM akan muncul sendiri. Aplikasi AIO BROM PC harus **sudah memantau** saat itu terjadi — bukan dinyalakan sesudahnya.

---

## 5. What is closed, with the specific reason

- **Erase preloader** — bukan pintu masuk; FORMAT berada di set terlindungi DA2 yang butuh SLA/BROM. Melingkar. Dan dilarang pemilik.
- **Test point** — nol rujukan publik P661N; butuh bongkar; dilarang.
- **Lepas baterai** — butuh bongkar; dilarang.
- **Dongle berbayar** — bukan free/open source; P661N tak terdaftar.
- **Kabel BROM, deep discharge, reboot-ke-BROM dari software** — nol bukti di MTK/Transsion.

---

## 6. Evidence rules

- **BROM** = PID `0x0003`. **Preloader** = PID `0x2000`. Tidak ada istilah ketiga.
- Teks sukses tool, nama tombol ("Force BROM"), dan klaim vendor **bukan** bukti.
- Satu sesi = satu percobaan = satu baris log. Kegagalan dicatat, bukan diulang otomatis.

---

## 7. Clash with the "kamakiripl from preloader" claim (verified against mtkclient source, 14 Des 2026)

Klaim yang beredar: `python mtk.py printgpt --ptype kamakiripl --loader MT6833_2-PAIR-KAMAKIRI.bin` bisa membuka gerbang **dari preloader**. Setelah membaca sumber mtkclient (`main` branch), klaim ini **tidak cocok dengan kode**:

| Klaim | Fakta di sumber | Vonis |
|---|---|---|
| `--ptype kamakiripl` | `--ptype` hanya menerima `amonet, kamakiri, kamakiri2, carbonara` (`mtk.py` baris 85) | **Tidak ada** — argumen ditolak |
| `printgpt` jalan dari preloader | `printgpt` adalah subperintah **DA**; butuh DA1+DA2 hidup (SLA/auth lolos) | **Salah konteks** — di preloader tidak ada storage API |
| Payload linecode dari preloader | `crasher --mode 3` = `reset_to_brom()` (`exploit_handler.py`), menulis `BOOT_MISC0` lewat `misc_lock` | **Tidak tersedia untuk MT6833** — `0x989` di `brom_config.py` tidak punya `misc_lock` (None) → exception ditelan `except Exception: pass`, nol efek |
| Jalur preloader-mode payload yang **nyata ada** | `plstage` — "Run stage2 payload via preloader mode (send_da)"; `--preloader` + `patch_preloader_security_da1` | Ada, tapi tetap butuh `send_da` menerima payload → **DAA/SBC** yang menolak |

Kesimpulan: yang benar-benar ada di mtkclient adalah **`plstage`** (kirim payload lewat `send_da`, bukan lewat BROM) dan **`crasher --mode 0/1/2`** (varian crash). Keduanya berhenti di dinding yang sama: `send_da` pada unit ini hanya menerima DA1 bertanda tangan stok (`checksum 0xBD76`), dan DA1 tidak punya perintah storage.

Satu hal yang **layak dicatat sebagai teori**, bukan jalan: `reset_to_brom()` menulis flag USB-download ke `BOOT_MISC0` (magic `0x444C0000` + bit EN, bit BROM dibersihkan) lalu watchdog reset — kalau alamat `BOOT_MISC0` untuk MT6833 bisa dipastikan, BROM bisa dijatuhkan tanpa crash. **Alamatnya tidak boleh ditebak** (salah register = risiko permanen), dan `write32` dari preloader belum terbukti di unit ini. Status: **Teori, butuh alamat terkonfirmasi — jangan dieksekusi.**

### 7.1 Satu lead teknis yang konkret (belum dieksekusi)

Urutannya, kalau suatu hari disetujui:

1. **Dump preloader dari RAM** (baca-saja). Preloader berjalan dari SRAM; `read32` sudah terbukti hidup di unit ini (watchdog terbaca). Dump tidak menulis apa pun.
2. **Cari alamat `BOOT_MISC0`** di biner preloader: konstanta magic `0x444C0000` dan instruksi tulis di sekitarnya memberi alamat register yang benar untuk chip ini (bukan tebakan).
3. **Baru** putuskan apakah flag usbdl + watchdog reset dilakukan lewat primitif `write32` preloader/DA1.

Batas jujur: langkah 1–2 aman dan murni baca. Langkah 3 adalah tulis register — belum pernah diuji di MT6833, dan tidak boleh dilakukan tanpa alamat terkonfirmasi dari langkah 2. Sampai langkah 3 terbukti, ini **bukan** pintu yang bisa dijanjikan.

## 8. References

- Peta metode lengkap (unit UBL on): [`gel5-A-brom-testpoint.md`](gel5-A-brom-testpoint.md)
- Dossier linecode: [`gel5-B-linecode-dossier.md`](gel5-B-linecode-dossier.md)
- mtkclient issue "Failed to crash to brom" (#368, Sep 2026): https://github.com/bkerler/mtkclient/issues/368
- Hovatek — P661N `STATUS_BROM_SEND_DA_FAIL 0xC0060003`: https://www.hovatek.com/forum/thread-46669.html
- Hovatek — MT6833 Transsion, crash gagal `DAA_SIG_VERIFY_FAILED`: https://www.hovatek.com/forum/thread-47392.html
- XDA — Infinix Note 30 5G MT6833: "even crashing the preloader to brom didn't work": https://xdaforums.com/t/bricked-infinix-note-30-5g-after-flashing-twrp-and-gsi-cant-install-mtk-drivers.4718286/
- Mekanisme BROM masuk mode dengar (korup preloader / baterai / boot key): https://deepwiki.com/arzam16/empty-sixty-five/5.5-entering-brom-mode
- Passware test-point gallery MT6833 (tahan `DAT0`/`CLK`): https://support.passware.com/hc/en-us/articles/7121135326999-MediaTek-test-point-gallery
