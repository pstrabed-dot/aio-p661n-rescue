# PROTOKOL — Dump Preloader P661N (baca-saja)

Tanggal: 14 Des 2026. Untuk unit D-DNI. Tujuan: mengambil isi preloader dari RAM **tanpa menulis, tanpa crash, tanpa DA**, supaya alamat register `BOOT_MISC0`/usbdl bisa dipastikan dari kode aslinya — bukan tebakan.

Alat: `proyek/tools/baca-preloader.py` (dump) + `proyek/tools/analisa-preloader.py` (analisis offline).

## Batas keras

- Skrip **tidak** mengirim DA, tidak JUMP_DA, tidak `WRITE32`, tidak crash, tidak reset.
- Satu sesi. Kalau handshake gagal, cabut-colok, coba sekali lagi, lalu berhenti dan kirim log.
- Jangan jalankan tool lain bersamaan (AUP, TFM, Penumbra, SP Flash Tool) — satu pemegang port saja.

## Langkah untuk D-DNI

1. Pastikan HP mati (tidak ada layar, tidak ada getar). Cabut kabel.
2. Buka terminal di PC, di folder tempat `baca-preloader.py` disimpan.
3. Pasang mtkclient kalau belum: `pip install mtkclient` (atau pakai repo bkerler/mtkclient yang sudah ada).
4. Jalankan:
   ```
   python baca-preloader.py
   ```
5. Saat muncul tulisan "Menunggu preloader", **colok kabel tanpa menekan tombol apa pun**.
6. Tunggu. Kalau berhasil, akan muncul:
   - `Handshake OK. HW code: 0x989`
   - alamat tempat header preloader ditemukan (`0x58881688`)
   - progres baca per 64 KB
   - `Tersimpan: preloader-p661n.bin (...)` dan `SHA-256: ...`
7. Kirim ke chat: **file `preloader-p661n.bin` + baris SHA-256 + seluruh teks terminal** (salin apa adanya, termasuk yang gagal).

Kalau muncul "Header 0x58881688 tidak ditemukan di kandidat": itu bukan kerusakan — berarti preloader tidak berada di alamat yang diduga. Kirim lognya; kandidat alamat akan disesuaikan dari log, bukan ditebak.

## Analisis (dilakukan di sisi kita, offline)

```
python analisa-preloader.py preloader-p661n.bin
```

Yang dicari: kemunculan magic `0x444C0000` (penanda USB-download BROM), konstanta register `0x10002xxx`, dan string `usbdl`/`boot_misc`/`meta`.

Hasilnya menentukan apakah jalur "set flag usbdl + watchdog reset" punya alamat yang **terkonfirmasi** untuk MT6833. Tanpa itu, langkah tulis register **tidak** dijalankan.

## Kalau dump berhasil

Langkah berikutnya masih butuh keputusan terpisah — dump ini hanya menghapus spekulasi soal alamat, bukan izin menulis register.
