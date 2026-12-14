# GELOMBANG 8 — Linecode / KamakiriPL dari sesi preloader: analisis & vonis

Tanggal: 14 Des 2026. Metode: riset offline saja (source mtkclient lokal + dump preloader P661N terverifikasi SHA `0a8b7957…`). Tidak ada uji perangkat untuk jalur ini. Pertanyaan: apakah primitif linecode yang mengeksploitasi BROM bisa dijalankan dari sesi **preloader** `0x2000` untuk memaksa masuk BROM `0x0003` / menembus verifikasi DA?

## Ringkasan vonis

**Tidak layak dibangun. Keyakinan menengah-tinggi tertutup untuk preloader P661N.**

Tiga fakta penentu:

1. **KamakiriPl — satu-satunya jalur linecode yang ditujukan ke preloader — sudah dimatikan upstream.** Di mtkclient `main` saat ini, instansiasi dibaca-komentari dan hasilnya di-hardcode `None` (`Library/DA/xflash/xflash_lib.py` baris 69-73), dan satu-satunya panggilan tersisa (`bypass_2nd_da`, baris 987-988) juga dikomentari. `initbrom()` tidak pernah berjalan di mtkclient modern. Tidak ada implementasi terawat untuk diporting.
2. **Primitif linecode di tool kita (T1/T2/Kamakiri2) terikat BROM secara struktural**, bukan sekadar gerbang perangkat lunak: ia butuh (a) transfer kontrol USB mentah (WinUSB, tidak bisa lewat COM/VCOM), dan (b) perintah protokol `0xDA` BROM plus alamat RAM BROM (`0xDFE0` `ptr_send`, watchdog `0x10007050`). Kamakiri orisinal bahkan secara eksplisit mencari perangkat `idProduct=0x3` (BROM) sebelum menembak (`Library/Exploit/kamakiri.py` baris 36). Sesi preloader unit D-DNI terbukti menolak perintah memori di luar whitelist-nya (READ32 RAM → `0x1000`, WRITE32 → `0x1001`); `0xDA` dari preloader belum pernah diuji dan hampir pasti ditolak dengan cara yang sama.
3. **Effek "bypass" KamakiriPl sendiri adalah korupsi byte di samping struktur line-coding BROM** agar verifikasi DA pertama di BROM dilewati. Tata letak memori di samping struktur itu adalah properti build BROM ROM; preloader adalah biner berbeda (build `preloader_p661n_h334`) dengan tata letak `.bss` berbeda. Sekalipun overflow SET_LINE_CODING ada di preloader, byte yang tertimpa bukan variabel yang sama — efeknya tidak terprediksi dan tidak ada yang mengklaimnya bekerja dari preloader di literatur manapun yang bisa kami akses.

## Apa yang diperiksa

### 1. KamakiriPl (`Library/Exploit/kamakiripl.py`, 99 baris)

- `initbrom()`: 5× `GET_LINE_CODING` (`0xA1/0x21`), lalu `SET_LINE_CODING` (`0x21/0x20`) berisi 8 byte `pack("<Q", 0x800000001C200)` (baud 115200 + byte ke-8 `0x80` berlebih), 2× `SET_CONTROL_LINE_STATE` (`0x22`, wValue 3), `GET_LINE_CODING` lagi, `SET_LINE_CODING` dengan nilai bacaan, `SEND_BREAK` (`0x23`), 2× `SET_CONTROL_LINE_STATE`. Komentar sumber: "bypass1stda".
- `bypass_2nd_da()`: klaim interface 0, `GET_DESCRIPTOR` (`0x80/0x06`, wValue `0x02FF`) yang dibuang, `GET_LINE_CODING`, `SET_LINE_CODING` 12 byte dengan dword tambahan `0x22C3B0`, `GET_DESCRIPTOR` lagi.
- **Tidak ada payload, tidak ada WRITE32, tidak ada penargetan BROM_MISC0.** Kodenya tidak pernah dimaksudkan untuk menulis register boot — ia menembus verifikasi DA di BROM. Dari preloader ia tidak punya tujuan yang sudah dirumuskan.
- Status upstream: mati (lihat vonis 1 di atas). Di `upload_da()` panggilan `initbrom()` masih ada di source tetapi dijaga `kamakiri_pl is not None` yang selalu `False`.

### 2. Primitif T1/T2/Kamakiri2 di tool PC kita (port `BromClient.kt`)

- `ctrl_sequence()`: `SET_LINE_CODING` 12 byte (struktur 8 byte + nilai 4 byte berlebih di offset 8) lalu `GET_DESCRIPTOR` wValue `0x02FF` — overflow menulis nilai ke memori di samping struktur line-coding BROM.
- `da_read_write()`: perintah `0xDA` mode 0/1/2 untuk baca/tulis memori arbitrer, dengan urutan `ctrl_sequence(0xE4A0±k)` untuk menyiapkan pointer.
- `linecode_t1()`: baca `0xDFE0` dua kali via primitif itu; konsisten = bug hidup.
- Semua ini hanya masuk akal di sesi BROM `0x0003`. Di sesi preloader, `fetch_line_coding()` sendiri pun sudah gagal di jalur COM/VCOM (butuh WinUSB), dan perangkat D-DNI muncul sebagai COM7 (VCOM).

### 3. Permukaan USB preloader P661N (dump `preloader_p661n_h334`, terverifikasi)

- String ada: `USB CDC ACM for preloader`, `CDC ACM Data Interface`, `CDC ACM Communication Interface`, `MT65xx Preloader` — preloader memang mengekspos interface CDC ACM dua arah seperti BROM, jadi handler class-request memang ada di sisinya.
- String handler: `[USB] STANDARD REQUEST NOT SUPPORTED`, `[USB] CLASS REQUEST NOT SUPPORTED`, `[USB] ALL VENDOR-SPECIFIC REQUESTS ARE NOT SUPPORTED!!` — ada cabang class/standard/vendor yang eksplisit. Apakah cabang class-nya menyalin `wLength` byte mentah (overflow) atau memvalidasi `wLength == 7` (aman) **tidak terbaca** dari pencarian statis cepat (tidak ada xref literal/MOVW-MOVT maupun kluster perbandingan bRequest yang terlokasi; handler memakai konstruksi switch yang tidak terpetakan dalam waktu riset ini). Ini satu-satunya celah pengetahuan yang tersisa, dan ia sendiri saja tidak cukup: lihat vonis 3.
- mtkclient memang mengirim `SET_LINE_CODING` standar (7 byte, 921600 8N1) + `SET_CONTROL_LINE_STATE` ke preloader sebelum handshake untuk PID apa pun (`Library/Port.py` baris 152-159) — jalur standarnya didukung preloader, perilaku panjang-berlebihnya yang tidak diketahui.

### 4. Bukti lapangan dari literatur internal proyek

- Linecode terbukti hidup di **BROM** Transsion MT6833 produksi (log Pova 5 Pro #1001; STATUS.md). Tidak ada satu pun catatan keberhasilan dari sesi preloader, di proyek ini maupun sumber yang kami bedah.

## Yang masih mungkin secara teori (dan kenapa tidak dikejar)

| Ide | Status bukti | Biaya untuk membuktikan |
|---|---|---|
| Overflow SET_LINE_CODING ada di preloader P661N | Tidak diketahui (handler belum terbaca) | RE dalam handler class-request preloader (hari-an kerja statis) atau probe perangkat read-only sekali (rebind WinUSB + GET/SET_LINE_CODING standar — tetap tidak membuktikan overflow) |
| Byte berlebih menimpa variabel berguna di preloader | Tidak ada bukti; tata letak beda dari BROM | Harus tahu persis variabel apa di offset +7/+8 di build ini |
| `0xDA` diterima preloader | Belum diuji; semua perintah memori preloader lain dibatasi whitelist | Satu probe perangkat (mungkin crash sesi; sekali saja) |

Ketiganya harus benar bersamaan untuk jalur ini hidup. Ekspektasinya rendah dan biayanya tinggi; tidak sebanding dengan satu-satunya uji perangkat yang masih menggantung (Opsi 3 sesi DA, file sudah terbit).

## Kesimpulan untuk unit D-DNI

Linecode/KamakiriPl dari preloader **dinyatakan tertutup sebagai jalur pembangunan** per 14 Des 2026. Pintu BROM `0x0003` tidak dibuka oleh primitif ini dari sesi `0x2000`. Yang tersisa untuk unit ini hanya: Opsi 3 (sesi DA, belum diuji perangkat), jalur hardware (di luar batas tanpa-bongkar), dan auth resmi/service center.
