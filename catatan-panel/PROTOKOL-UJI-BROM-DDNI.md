# Protokol Uji BROM — Unit D-DNI (remote terpandu)

Disusun 3 Des 2026. Tujuan sesi: bukti perangkat PERTAMA rantai BROM AIO di unit
hardbrick beneran (P661N D-DNI, parkir BROM 0x0003, preloader rusak pas crash AUP).
Model: D-DNI pasang aplikasi di HP hariannya, colok unit matot via OTG, dipandu
langkah demi langkah oleh user; log diekspor balik ke user.

## Sifat sesi
- BACA SAJA dari awal sampai akhir. TIDAK ADA langkah menulis dalam sesi ini.
- Berhasil/gagal di tiap langkah ditentukan dari log, bukan tebakan.

## Yang dikirim ke D-DNI sebelum sesi
1. APK AIO v1.4.12 (rilis berjalan).
2. Berkas DA terverifikasi: `MT6833_2-DA-TERBUKTI-P661N.bin` (dari folder files/ proyek).
3. Kabel OTG + kabel data yang sehat (disiapkan D-DNI sendiri).

## Langkah sesi (berurutan, satu-satu)
0. D-DNI install AIO v1.4.12 di HP hariannya; buka tab BROM sekali supaya izin USB siap.
1. Kirim berkas DA ke HP harian D-DNI (tersimpan, bisa dipilih dari aplikasi).
2. Di layar BROM: nyalakan Auto-Detect / tekan Deteksi, lalu colok unit matot
   mengikuti Panduan Masuk BROM di aplikasi.
   - LOLOS: unit terdeteksi sebagai BROM (0x0003).
3. Tekan Connect — handshake.
   - LOLOS: kode hardware terbaca, status koneksi hidup.
4. Buka Read-Only Test, jalankan probe baca konfigurasi.
   - LOLOS: nilai konfigurasi kembali terbaca (bukan kosong/timeout).
5. Send DA: pilih berkas DA (hash dicek aplikasi), tekan Kirim DA + Lompat.
   - LOLOS: DA menjawab sinkron (sesi DA terbuka).
6. DA Session — perintah baca saja, berurutan:
   a. Baca info storage. LOLOS: data storage kembali.
   b. Baca peta partisi (PGPT). LOLOS: daftar partisi kembali.
   c. Backup SATU partisi kecil. LOLOS: berkas backup tersimpan di HP harian.
7. Tekan Disconnect sampai sesi tertutup bersih.
8. About → Export Session Log → kirim berkas log ke user.

## Aturan berhenti
- Satu langkah gagal DUA kali → berhenti, jangan diulang buta; langsung langkah 8
  (ekspor log) dan sesi selesai. Analisis dari log, bukan dari coba-coba.
- Unit tidak terdeteksi sama sekali sesudah 3x colok ulang → berhenti, ekspor log.
- TIDAK ada improvisasi di luar daftar langkah ini selama sesi.

## Definisi gerbang lolos
Langkah 2–6 lolos di unit brick ini = bukti perangkat pertama rantai BROM.
Sesudah itu (bukan di sesi ini): obrolan lapisan tulis baru dibuka, berbasis log sesi ini.
