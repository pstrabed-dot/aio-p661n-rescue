# PROTOKOL — Dump Preloader P661N (baca-saja)

Tanggal: 14 Des 2026. Untuk unit D-DNI. Tujuan: mengambil isi preloader dari RAM **tanpa menulis, tanpa crash, tanpa DA**, supaya alamat register `BOOT_MISC0`/usbdl bisa dipastikan dari kode aslinya — bukan tebakan.

Alat: `proyek/tools/baca-preloader.py` (dump) + `proyek/tools/analisa-preloader.py` (analisis offline). Di aplikasi Windows: tombol **Dump Preloader** (baca-saja) memakai algoritma yang sama.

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
   Atau, di aplikasi Windows: tekan **Mulai Pantau**, colok HP, lalu tekan **Dump Preloader**.
5. Saat muncul tulisan "Menunggu preloader", **colok kabel tanpa menekan tombol apa pun**.
6. Tunggu. Kalau berhasil, akan muncul:
   - `Handshake OK. HW code: 0x989`
   - `Membaca 64 KB di 0x00200000` dan pola header `4D 4D 4D 01 38 00 00 00`
   - panjang dari header dan progres baca
   - `Tersimpan: preloader-p661n.bin (...)` dan `SHA-256: ...`
7. Kirim ke chat: **file `preloader-p661n.bin` + baris SHA-256 + seluruh teks terminal** (salin apa adanya, termasuk yang gagal).

Alamat 0x00200000 dan pola header itu berasal dari algoritma `mtk_da_handler.dump_preloader_ram` di mtkclient — bukan tebakan. Kalau pola tidak ditemukan, alat menyimpan 64 KB probe (`preloader-ram-probe-*.bin`) untuk analisis; kirim file itu + log. Jangan mengulang lebih dari sekali.

## Analisis (dilakukan di sisi kita, offline)

```
python analisa-preloader.py preloader-p661n.bin
```

Yang dicari: kemunculan magic `0x444C0000` (penanda USB-download BROM), konstanta register `0x10002xxx`, dan string `usbdl`/`boot_misc`/`meta`.

Hasilnya menentukan apakah jalur "set flag usbdl + watchdog reset" punya alamat yang **terkonfirmasi** untuk MT6833. Tanpa itu, langkah tulis register **tidak** dijalankan.

## Kalau dump berhasil

Langkah berikutnya masih butuh keputusan terpisah — dump ini hanya menghapus spekulasi soal alamat, bukan izin menulis register.
