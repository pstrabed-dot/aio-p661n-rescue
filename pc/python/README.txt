AIO BROM PC - P661N (Windows)
Port fitur BROM dari AIO P661N Rescue terbaru, sebagai aplikasi PC sendiri.
Built by @Evenimaycry7

ISI PAKET
- MULAI.bat        : klik ini untuk membuka aplikasi
- aio_brom_pc.pyw  : jendela aplikasi
- brom_core.py     : inti protokol BROM (port dari AIO terbaru)
- MT6833_2.bin     : file DA terpin hash, sudah disertakan
- logs/            : log tiap sesi tersimpan otomatis di sini

SYARAT DI PC
1. Python 3 dari python.org (centang "Add python.exe to PATH" saat pasang).
   MULAI.bat memasang pyserial otomatis sekali, butuh internet saat itu.
2. Driver MediaTek USB VCOM terpasang, supaya HP muncul sebagai port COM.
   Kalau HP dicolok dan tidak ada port COM baru sama sekali, itu masalah
   driver PC, bukan aplikasinya. Pasang driver MTK (driver SP Flash Tool),
   lalu coba lagi.

CARA TES (urutan aman)
1. Klik MULAI.bat.
2. Tekan "1. Mulai Pantau" SEBELUM mencolok HP.
3. Colok HP mati / donor lewat kabel data.
   - Donor hardbrick parkir BROM: muncul 0E8D:0003.
   - HP sehat: muncul sebentar 0E8D:2000 (preloader), aplikasi
     menangkapnya dan menahan sesi.
4. Handshake + tes read-only jalan otomatis. Baca hasilnya di log:
   HW code harus 0x0989 (MT6833), lalu SBC/SLA/DAA terbaca.
5. Kalau MT6833 terbukti, tombol "2. Kirim DA + Jump" aktif.
   Tekan, setujui dialognya. DA dikirim ke SRAM saja, tidak menulis flash.
6. Hasil akhir yang dicari: "DA menjawab sinkron 0xC0".
7. Kirim file log terbaru di folder logs/ ke Muse untuk tahap berikutnya.

ATURAN AMAN YANG SUDAH DIKUNCI DI APLIKASI
- Tidak ada perintah tulis flash sama sekali di aplikasi ini.
- Kirim DA hanya aktif bila HW code terbukti 0x0989.
- File DA hanya diterima bila SHA-256-nya persis DA terpin AIO.
- Satu sesi hanya satu percobaan Kirim DA. Gagal = cabut kabel,
  mulai sesi baru. Jangan diulang-ulang di sesi yang sama.
- Keluar dari sesi DA: cabut kabel, nyalakan HP normal.

KALAU PORT TIDAK KEDETEK OTOMATIS
Lihat daftar port manual di jendela aplikasi, tekan Segarkan sesudah
HP dicolok, pilih port COM-nya, pilih BROM atau Preloader sesuai
keadaan HP, lalu Hubungkan Manual. Cara otomatis tetap yang utama
karena jendela preloader cuma beberapa detik.

STATUS BUKTI
- Protokol diport dari AIO terbaru (mekanisme v1.4.17/v1.4.18).
- Uji offline 28/28 lolos melawan perangkat BROM palsu, termasuk
  ekstrak DA1 persis angka AIO dan gerbang penolakannya.
- BELUM terbukti di PC + donor asli. Tes pertamamu yang membuktikan.
  Apa pun hasilnya, kirim lognya, jangan menebak dari ingatan.
