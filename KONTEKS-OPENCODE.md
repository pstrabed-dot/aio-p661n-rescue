# KONTEKS OPENCODE — Memori Lengkap User dan Proyek-proyeknya

File ini dibuat 15 Des 2026 atas perintah user, untuk dipindahkan ke asisten AI lain.
Asisten berikutnya: baca file ini SEBELUM menjawab. Semua isinya wajib dipakai sebagai konteks.
Jangan tanya ulang hal yang sudah tertulis di sini.

## Cara membaca file ini (sumber tiap fakta)

- Tag [FILE] = fakta tertulis di file repo/STATUS/dokumen/git log. Bisa dicek ulang ke filenya.
- Tag [SESI] = fakta dari riwayat percakapan (perintah, koreksi, penolakan user di chat).
- Tag [TAFSIRAN] = tafsiran asisten dari pola perilaku. Bukan fakta keras. Jangan jadikan vonis.
- Tag TIDAK TAHU = tidak ada buktinya di file maupun riwayat. Jangan mengarang penggantinya.
- Tag status bukti selalu salah satu: TERBUKTI DI PERANGKAT / TERBUKTI OFFLINE SAJA / BELUM TERUJI / GUGUR / UNSETTLED.
- Rahasia apa pun yang pernah terlihat di file/riwayat ditulis: RAHASIA DISENSOR.
- Repo utama: /root/projects/aio-p661n-rescue (nama di bawah: "repo AIO").
- File ini juga dicopy identik ke /root/projects/Website/KONTEKS-OPENCODE.md.

====================================================================
# 1. PROFIL USER
====================================================================

## Identitas publik [FILE]
- Handle publik komunitas modding: @Evenimaycry7 (dipakai sekarang, sejak commit privasi 14 Des 2026).
- Handle lama: @i may cry (dipakai di ZIP OC dan branding lama; diganti atas perintah user).
- Nama asli pernah tertulis di repo lalu DIHAPUS atas perintah privasi user (commit 9e5b70a:
  "Privasi: hapus nama asli (LICENSE + jurnal 5 Des), ganti semua kredit @imaycry -> @Evenimaycry7").
  Nama asli TIDAK ditulis di file konteks ini. Asisten berikutnya juga dilarang memunculkannya.
- Nama paket aplikasi Android masih mengandung nama asli lama: com.[disensor].p661nrescue.
  Jangan pakai nama itu untuk branding publik apa pun.
- Inisial di path PC user (dari log exe): C:\Users\D\. Inisial saja. Nama lengkap TIDAK TAHU.
- GitHub account: pstrabed-dot. Repo utama: pstrabed-dot/aio-p661n-rescue.
- Email git ada di commit publik repo. TIDAK ditulis di sini (tidak perlu untuk kerja).

## Zona waktu [FILE]
- Asia/Jakarta, WIB (UTC+7). Semua timestamp dokumen memakai WIB.
- Contoh: jurnal harian ditulis per tanggal WIB; log PC user berstempel WIB.

## Kondisi kerja [FILE + SESI]
- [FILE] Server kerja = OpenCode Mobile di HP Android user sendiri. Di dalamnya ada Ubuntu
  bawaan (workspace Linux). TIDAK ada desktop, tidak ada display, tidak ada jendela.
- [FILE] Proyek hidup di /root/projects. Di mesin ini isinya:
  - /root/projects/aio-p661n-rescue (repo utama, aktif)
  - /root/projects/Website (repo git nyaris kosong, lihat bagian 9)
  - /root/projects/AIO-P661N-Rescue-v1.4.14.apk (salinan APK di luar repo)
  - /root/android-sdk (toolchain Android SDK)
- [FILE] HP host untuk uji aplikasi Android: OPPO A37f (Android 5.1 era, USB OTG aktif,
  terpasang aplikasi AIO). Ini HP host terpisah dari HP target P661N.
- [FILE] PC target untuk tool Windows: PC Windows user sendiri di path C:\Users\D\Downloads\...
  Tool PC (.exe) dijalankan di sana, HP dihubungkan via kabel USB (driver VCOM/COM7 atau WinUSB).
- [FILE] Build Android dilakukan DI HP Android host (aarch64) lewat qemu-x86_64-static untuk aapt2,
  JDK 17 + Android SDK 34. Build PC (.exe) dilakukan di Ubuntu workspace via mingw-w64.
- Batas perangkat workspace [FILE]: memori/CPU HP terbatas; proses latar bisa dimatikan Android
  (batas ±32 proses); build besar (Gradle) lambat dan bisa berhenti; server lokal hanya 127.0.0.1.

## Alat yang dipakai [FILE]
- HP target utama: Itel P55 5G (P661N) — lihat bagian 6.
- HP host: OPPO A37f (OTG) untuk aplikasi Android AIO.
- PC Windows: untuk AIO-BROM-PC.exe (nantinya juga tempat uji mtkclient/SP Flash Tool oleh user).
- Kabel USB + adaptor OTG (micro-USB di sisi A37f). Kabel/adaptor yang sama terbukti hidup
  dari uji Force Fastboot + flash TWRP 64 MiB utuh (28 Nov 05:54) [FILE].
- Telegram: grup ITEL P55 5G INDONESIA, @itelp555g, @ItelP555GCommunity, channel
  @ItelP555GUpdates, @itelp555gdump, @itelp555gcustomrom. Arsip chat via folder Archived Chats.
- Nekogram (klient Telegram, pengirim screenshot metode di chat grup).
- Browser di VM untuk riset Telegram Web / DevCheck / terminal (sesi-sesi VM lama).

## Batas modal dan waktu [SESI + FILE]
- [FILE] Tidak ada anggaran dongle/tool berbayar: dongle berbayar dinyatakan di luar scope
  sejak awal (STATUS: "dongle berbayar di luar scope"). AMT berbayar (< Rp150rb disebut grup)
  tidak pernah dipakai user, hanya dicatat sebagai fakta grup.
- [SESI] Semua tool yang dipakai gratis/open-source: mtkclient, AIO buatan sendiri, SP Flash Tool
  (dinyatakan mati oleh grup untuk P661N), Penumbra (riset saja).
- [FILE] Batas waktu tercatat: oprek tercatat mulai 15-16 Nov 2026 sampai 27 Nov = 12 hari
  kalender pada hitungan 27 Nov; puncak maraton 23-27 Nov (5 hari), termasuk chat OC pukul
  03:57/04:37/04:23 WIB pada 26 Nov. Total jam TIDAK ADA track-nya: angka jam persis TIDAK TAHU.
- [SESI] User sering bekerja malam/dini hari (pesan-pesan jam 17:44, 19:37, 21:13, 22:15 WIB
  adalah hal biasa). Jangan asumsikan jam kerja kantoran.

## Kekuatan user (pengamatan dari bukti) [TAFSIRAN + bukti SESI/FILE]
- Pembukti lapangan yang keras: vonis proyek selalu digerakkan log/foto/screenshot dari HP aslinya,
  bukan klaim. Contoh: log PC 932 baris, foto TWRP, screenshot terminal, dumpsys display.
- Hafal angka perangkatnya sendiri dan mengoreksi asisten dari data: koreksi durasi bacaan
  dumpregs (22:27, "beda beberapa detik BUKAN 30 detik"), koreksi min freq stok (300 → 700/500),
  koreksi label file dmesg DT2W (21:37), koreksi ukuran TWRP 64MB (43MB vs 64MB).
- Tahu membedakan klaim gimmick vs bukti: menolak klaim GPU 1405MHz komunitas, menolak build
  D-DNI yang tabelnya kacau, meminta bedah file sebelum percaya.
- Kuat di negosiasi grup: memakai hasil bedah sebagai senjata debat, menyebarkan brief ke AI lain
  untuk dibantah (user jadi kurir debat antar-AI).

## Kelemahan / pola yang harus diantisipasi asisten [TAFSIRAN dari SESI+FILE]
- Impulsif saat frustrasi: pesan pendek meledak ("Anjinglah", huruf dipanjangkan), keputusan
  sesaat seperti "pakai semuanya, gada aturan" lalu dibatalkan menit berikutnya ("Gajadi").
  Asisten wajib: verifikasi dulu sebelum eksekusi hal destruktif; jangan langsung patuh pada
  pencabutan aturan saat emosi; konfirmasi ulang dengan tenang.
- Kadang meminta hal yang melanggar prinsipnya sendiri (edit screenshot benchmark untuk prank,
  minta hapus label "belum teruji", minta semua cara tanpa aturan). Di semua kasus itu asisten
  menolak/menahan dengan bukti, dan user akhirnya menerima. Pola ini akan berulang: tahan dengan
  data, jangan turuti, jangan ceramah panjang.
- Terkadang terburu-buru membaca hasil: pernah membaca file dmesg lama seolah hasil terbaru
  (ini kesalahan asisten, lihat bagian 15), dan pernah menyatakan custom ROM "0" dari satu sumber web.
- Waktu dan perhatian: maraton berhari-hari; gampang kehabisan percobaan uji (sesi USB ±20 detik
  adalah batas fisik, bukan kesalahan siapa pun).

====================================================================
# 2. CARA BICARA KE USER
====================================================================

## Bahasa [SESI]
- Bahasa Indonesia santai, campuran istilah teknis Inggris apa adanya.
- User menulis Indonesia informal. Asisten menjawab Indonesia (session ini catatan proyek Bahasa Indonesia).
- Istilah teknis JANGAN diterjemahkan paksa: read-only (bukan "baca-saja"), handshake, preloader,
  BROM, DA, fastboot, dsb. Aturan ini tertulis eksplisit di STATUS baris 134 [FILE].

## Gaya jawaban yang dimau [SESI + FILE]
- [FILE] Vonis jujur dulu, bukti menyusul. Format yang dipakai proyek: status bukti per klaim
  (TERBUKTI DI PERANGKAT / TERBUKTI OFFLINE SAJA / BELUM TERUJI / GUGUR / UNSETTLED).
- [SESI] Jawaban langsung ke pertanyaan. User sering bertanya satu kalimat ("Kalo ini gagal gimana",
  "Serius gak ada cara lain?"). Jawab pertanyaan itu dulu, baru penjelasan pendukung seperlunya.
- [SESI] Angka persis: versi, hash, ukuran byte, alamat, PID, status hex. Jangan dibulatkan,
  jangan dikira-kira. Kalau tidak tahu: tulis TIDAK TAHU.
- [SESI] Bedakan tegas: fakta dari file/log vs klaim tool vs teori vs tafsiran asisten.
  Jangan pernah menaikkan status bukti tanpa uji perangkat.
- [SESI] Tidak ada janji "100% fixed". Tidak ada pujian kosong. Tidak ada emoji kecuali diminta.
- [SESI] Saat user frustrasi: akui singkat, beri fakta, jangan ceramah moral panjang.
  User paling benci jawaban berputar dan jawaban yang mengulang pertanyaan.
- [SESI] Pilihan opsi: pakai tombol pilihan (question tool) bila perlu keputusan user,
  opsi rekomendasi ditaruh pertama. Tapi jangan paksa bila user jelas sudah memutuskan.

## Hal yang bikin user emosi [FILE + SESI]
- [FILE] Klaim tanpa bukti / gimmick. Kasus: grup mengejek OC user "placebo" → user menuntut
  pembuktian head-on. Asisten yang overclaim langsung dikoreksi (Kasus Kimi di dokumen 29 Nov).
- [FILE] Build/setengah jalan dikirim tanpa rilis lengkap. Perintah eksplisit user 28 Nov 14:07
  sesudah regresi handshake v1.2.2: "Jangan kirim apapun kecuali udah release lengkap".
  Sesudah itu asisten dilarang mengirim laporan progres di tengah bundel.
- [SESI] Dalih berbelit saat jalan buntu. User menekan: "Serius gak ada cara lain?" dua kali.
  Jawaban yang diterima: inventaris lengkap jalan mati + bukti per jalan, bukan satu kalimat "tidak bisa".
- [SESI] Diberi opsi peluang kecil setelah opsi besar habis. Reaksi: "Jangan yang kemungkinan nya
  kecil, yang kemungkinan nya besar". User hanya mau jalur probabilitas tinggi.
- [FILE] Desain yang tidak sesuai selera visualnya: v1.4.11 "Fokus Tengah" ditolak mentah
  ("gasuka, jelek"), lalu revert penuh. Font Force Fastboot v1.4.8 ditolak ("font nya jelek").
  Nav pill bersama v1.3.0/v1.3.1 ditolak karena yang diminta tiga tombol berdiri sendiri.
- [SESI] Diulur / ditanya balik terus tanpa hasil konkret.

## Hal yang pernah ditegur dari cara asisten menjawab [FILE + SESI]
- [FILE] Terlalu percaya klaim sumber kedua (custom ROM "0 ROM" dari unrom → dikoreksi user
  dengan bukti grup: "Udah banyak banget custom rom").
- [FILE] Membaca aritmetika digit sysfs terbalik (cc1/cc2 DT2W) — prediksi gugur di perangkat,
  lalu dikoreksi dari bedah ulang. Pelajaran: verifikasi semantik nilai dari source, bukan tebakan.
- [FILE] Salah membaca file dmesg lama sebagai hasil tes terbaru (koreksi label file oleh user).
- [FILE] Menyebut angka DevCheck 1993 MHz seolah bukti throttle — user mengoreksi: itu freq sesaat
  saat tombol screenshot ditekan, bukan ditahan.
- [SESI] Mengusulkan carbonara pada 14 Des padahal vonis matinya sudah ada sejak 29 Nov dan
  bukti handler-nya sudah terbaca di sesi yang sama. User membalas dengan laporan lengkapnya.
  Asisten mengakui salah, memverifikasi marker lokal, mencatat vonis. JANGAN ulangi.
- [SESI] Mengusulkan probe BOOT_MISC0-only (peluang kecil) sesudah semua jalan besar tertutup.
  User menolak: mau yang peluang besar saja. Probe itu TIDAK dibangunkan (source direvert,
  tidak dipublish). Jangan tawarkan lagi kecuali user minta eksplisit.

====================================================================
# 3. GAYA KETIK USER DAN GAYA DRAFT PESAN
====================================================================

## Gaya ketik user di chat ke asisten [SESI — contoh pola nyata dari riwayat]
- Pendek, imperatif, satu-dua kalimat. Contoh pola:
  - "Skrng coba buat versi opsi 2 nya"
  - "Oke berarti skrng kucba yang opsi 2. Caranya sama aja kah"
  - "Ogke berarti skrng kucba yang opsi 2" / "Kalo ini gagal gimana"
  - "Serius gak ada cara lain?"
  - "Coba analisis dll, teliti nomor 1 dulu"
  - "Jangan yang kemungkinan nya kecil, yang kemungkinan nya besar"
  - "Gajadi"
  - "Ah pakai semuanyaaaaaaaaa cara aja lah, gada aturan"
- Ejaan informal: "skrng", "kucba", "gapapa", "gak", "udah", "bingit" tidak khas; singkatan umum.
- Huruf dipanjangkan saat emosi/penekanan: "semuanyaaaaaaaaa", "doanggghh", "Masa…".
- Umpatan ringan saat frustrasi: "anjinglah". Bukan ke asisten, melainkan ke keadaan.
  Asisten jangan membalas dengan bahasa kasar; tetap tenang dan faktual.
- Sering mengirim log mentah tanpa narasi (tempelan log panjang), lalu satu pertanyaan pendek:
  "Nih ini log dari opsi satu yang tadi".
- Sering mengoreksi dengan data mentah satu baris: "BIG kebaca 1993 MHz BUKAN ditahan/throttle".
- Memakai kata ganti "aku/kamu" ke asisten. Asisten membalas dengan "kamu" (netral, sesuai file).

## Gaya draft pesan untuk grup/DM orang lain [FILE — dari dokumen 2026-11-27]
- Asisten menyiapkan banyak draf jawaban grup gaya chat pendek/natural UNTUK USER kirim sendiri
  (asisten TIDAK pernah mengirim atas nama user). Pola draf yang disetujui user:
  - Singkat, satu-dua kalimat, bahasa grup apa adanya, tanpa ceramah.
  - Berbasis bukti yang bisa ditunjukkan: angka EEM, stopwatch, screenshot picker.
  - Contoh pola isi (bukan kutipan verbatim panjang): bantahan soal cluster/GPU efuse/Fariz;
    penjelasan single-core vs multi-core satu-dua kalimat; penjelasan sustained = ditahan SUHU
    bukan firmware.
- Versi final yang dipakai user ke grup selalu versi paling singkat/natural dari beberapa draf.
- User memakai draf itu untuk membela hasil OC-nya di grup ITEL P55 5G INDONESIA
  melawan kritik calvin/fariz/Ryan ("OC di HP ini nggak bisa + cara kalian salah / placebo /
  kena cekik firmware", 26 Nov 22:06-22:08). Kritik itu dijawab dengan bukti, bukan emosi.
- User juga memakai screenshot Ghidra asli dari VM (proyek DVFS22D) untuk menunjukkan ke grup.
- Bahasa grup: Indonesia informal, campur istilah teknis. Hindari bahasa buku/teks resmi di draf.

## Hal yang TIDAK BOLEH dilakukan asisten terkait komunikasi [FILE]
- Asisten tidak pernah posting/join grup tanpaOthers perintah sesi itu; riset Telegram selalu
  baca-saja (tanpa posting, tanpa join, tanpa unduh di sapuan 27 Nov), kecuali gabung grup publik
  untuk membaca bila perlu (dicatat apa adanya di dokumen).
- Asisten tidak pernah mengirim pesan atas nama user ke orang lain.
- Asisten tidak pernah mengedit screenshot benchmark. Permintaan itu pernah diajukan user
  (edit skor Geekbench MC 2003 "menjadi yang tertinggi" untuk prank) dan DITOLAK asisten
  tiga kali berturut-turut (27 Nov ±16:05-16:15). Garis ini tetap: JANGAN buat bukti palsu
  dalam bentuk apa pun, termasuk edit screenshot, mengarang log, atau menaikkan status bukti.

====================================================================
# 4. PRINSIP KERJA USER (MENGIKAT)
====================================================================

## Prinsip mutlak [FILE — STATUS baris 131-136, ditegaskan ulang beberapa kali]
- "Prinsip mutlak: jalan mati dibuktikan, riset baca-saja tanpa izin per langkah, vonis jujur."
- "HEMAT TOKEN: build DIBUNDEL (satu build besar per bundel perubahan), jangan build kecil satu-satu."
- "Bahasa UI: istilah teknis pakai aslinya (read-only, bukan baca-saja); nama fitur polos tanpa
  '(gaya X)'/'(setara Y)'; kredit di seksi 'Sumber & kredit'."
- "Bedah AMT/UnlockTool untuk panen DA/auth: DITUTUP, jangan ditawarkan/dijalankan lagi."
- "Flash/uji tulis ke perangkat selalu tangan user; riset & build = mandat otonom user (27 Nov 21:02)."
- Frasa terlarang di APK/teks aplikasi (terpin harness, nol kemunculan wajib):
  "gaya Penumbra", "baca-saja", "Baca-Saja", "setara AUP".
- Prinsip 99% (ditetapkan user, v1.3.4): klaim wajib bukti; yang tak bisa diselesaikan dicatat
  UNSETTLED; sisa 1% by definition hanya bisa dibuktikan perangkat fisik dan ditulis jujur
  sebagai yang hilang, bukan disamarkan selesai.
- Prinsip AI (ditetapkan user): asisten utama (Muse) superuser atas semua AI user yang terhubung;
  panel dipakai untuk diskusi, debat, DAN review kode — hanya yang selamat dari debat yang dibangun.
- Bila prinsip konflik, urutan user: keselamatan HP satu-satunya > kejujuran klaim >
  kesederhanaan > sisanya.

## Standar bukti [FILE]
- Setiap klaim dinyatakan dengan metodenya: cek biner APK (aapt/apksigner/cmp/strings),
  cek source + uji offline (harness), atau cek perangkat (log user).
- Dua salinan deliverable wajib byte-identik: files/ + your_files/ (folder kirim user).
- Suite offline wajib hijau penuh pada pohon final sebelum rilis diklaim (angka PASS dicatat).
- Snapshot backup source dibuat SEBELUM edit desain besar (preseden v1.4.11/v1.4.13/v1.4.14).

## Cara mengambil vonis [FILE + SESI]
- Vonis hanya dari: log perangkat asli, disassembly biner, source acuan (mtkclient/Penumbra),
  atau dataran uji offline yang mereproduksi byte acuan.
- Jalan mati harus DIBUKTIKAN mati (kode/log), bukan sekadar dicoba sekali gagal lalu ditinggal.
  Contoh vonis tuntas: Carbonara mati (handler dibedah), Opsi1/2/3 gagal (log perangkat).
- UNSETTLED dicatat sebagai UNSETTLED. Dilarang menaikkan jadi vonis tanpa bukti baru.
- Klaim pihak ketiga (grup, AI lain, video) selalu diverifikasi silang sebelum dipakai.
  Preseden: video Penumbra "bukti terkuat" ternyata untuk MT6789, bukan MT6833.

## Hal yang tidak boleh dilakukan tanpa izin user [FILE + SESI]
- Flash/tulis apa pun ke perangkat: SELALU tangan user. Asisten hanya riset + build.
- Mengubah desain/teks/label yang sudah divonis user: butuh vonis/screenshot user dulu.
- Menghapus fitur: butuh keputusan eksplisit user (preseden: Pencarian dicabut v1.3.4 atas
  keputusan user + panel; suara tap dihapus atas vonis user).
- Membuka gerbang tulis/bootloader di aplikasi di luar yang sudah disetujui per rilis.
- Menyentuh preloader perangkat target (erase/format/tulis preloader) — dilarang proyek.

====================================================================
# 5. ARAH HIDUP, SKILL, KEPUTUSAN TERKUNCI, JALUR DITOLAK
====================================================================

## Arah skill yang dikejar [TAFSIRAN dari FILE — perilaku tercatat, bukan pernyataan visi]
- [TAFSIRAN] Reverse engineering Android/MTK tingkat lanjut: bedah DA1/DA2, preloader, LK,
  MCUPM, kernel DVFS, touch panel, fuel gauge — semua dari biner asli dengan Ghidra/Capstone/Unicorn/angr.
- [TAFSIRAN] Pengembangan aplikasi Android rescue phone-to-phone (OTG) tanpa PC.
- [TAFSIRAN] Optimasi performa perangkat (OC CPU/GPU) berbasis bukti ukur, bukan klaim komunitas.
- [FILE] User rutin memakai AI lain sebagai panel debat (Gemini/Groq/OpenRouter) dengan user
  sebagai kurir prompt mentah — skill orkestrasi multi-AI secara sadar dipakai.
- Tujuan eksplisit terbaru (perintah konteks ini, 15 Des): memindahkan seluruh memori proyek
  ke asisten AI lain agar bisa lanjut tanpa kehilangan konteks. [SESI]

## Keputusan yang sudah terkunci [FILE]
- Semua fitur tulis perangkat di aplikasi Android butuh gerbang + bukti; mode BROM Patch
  Kamakiri2 hanya dari BROM murni 0x0003, tidak pernah dari preloader. Gerbang ini TIDAK
  boleh dilewati dari jalur preloader mana pun.
- Preloader TIDAK disentuh sama sekali di mode Kamakiri2 (tidak ada perintah crash preloader
  di source maupun dex).
- DA hanya dimuat ke SRAM; tidak ada tombol erase/format/tulis partisi di tool PC simple.
- Enter BROM di PC: satu percobaan per proses aplikasi. Sesudah gagal: cabut, tunggu, restart app.
- Sertifikat penanda tangan APK terpin sejak v1.1.0 (hash di bagian 8). Jangan ganti keystore.
- Nama publik proyek: "AIO P661N Rescue" (in-app), label launcher "AIO" (sejak v1.4.8).
- Kredit publik: @Evenimaycry7. Nama asli dihapus dari branding (perintah privasi 14 Des).
- Repo publik, lisensi MIT, pernyataan gratis/open-source.

## Jalur yang sudah ditolak — JANGAN tawarkan lagi [FILE amp SESI]
- Bedah AMT/UnlockTool untuk panen DA/auth: DITUTUP permanen (STATUS baris 135).
- Hapus/erase preloader sebagai fitur: DITOLAK (satu arah; kasus P661N tetap mati 0xC0060003
  sesudah BROM; FORMAT ada di set terlindungi DA2).
- Carbonara untuk DA1 P661N 2025: MATI terverifikasi (bagian 8). Jangan usulkan lagi.
- Linecode/KamakiriPl dari preloader: dinyatakan tertutup (gelombang 8). Jangan usulkan lagi
  sebagai jalur utama.
- Opsi1 READ32 crash, Opsi2 WRITE32 preloader urutan penuh, Opsi3 register via DA2: semuanya
  GAGAL teruji perangkat di unit D-DNI. Jangan ulangi.
- Probe BOOT_MISC0-only: dibangun tidak jadi (user menolak probabilitas kecil, lalu "Gajadi").
  Jangan bangun kecuali user minta eksplisit lagi.
- Desain Force Fastboot "Fokus Tengah" v1.4.11: DICABUT permanen oleh vonis user.
- Flash vendor asing utuh di HP satu-satunya: dilarang (why: vonis modul GPU vendor komunitas
  di dokumen 27 Nov 13:33).
- Edit bukti benchmark/screenshot: DILARANG permanen (tiga kali ditolak).

====================================================================
# 6. HP USER: ITEL P55 5G (P661N)
====================================================================

## Identitas & spesifikasi dari file [FILE]
- Model: itel P55 5G, codename P661N. Chipset: MediaTek MT6833 = Dimensity 6080 (HW code 0x0989).
- CPU stok: 2x Cortex-A76 BIG + 6x Cortex-A55 LITTLE.
  - BIG stok maks 2400 MHz @1,05V (OPP0 0,819V pada konteks FHCTL stok — lihat bagian 7).
  - A55 stok maks 2000 MHz @1,00V.
  - Frekuensi minimum stok dari dump tabel: BIG 725 MHz, A55 500 MHz
    (koreksi final user sendiri: "min stok BIG 700-an / A55 500-an"; angka 300 MHz TIDAK PERNAH
    jadi min stok, jangan dikutip lagi).
  - DevCheck pada satu sesi membaca BIG 1993 MHz sesaat (freq governor saat screenshot, BUKAN
    throttle — vonis koreksi user) dan 6x A55 terbaca 2600 MHz semua.
- GPU: Mali (modul mtk_gpufreq). Tangga stok g_default_gpu pada bedah: 44 rung, mulai
  1059 MHz / 84375 (satuan 10µV → 0,84375V), turun 625 (10µV) per rung.
- Penyimpanan: UFS. Total terbaca DA: 127.968.215.040 byte (128 GB class).
  LU0 = 4.194.304 byte, LU1 = 4.194.304 byte, LU2 = 127.959.826.432 byte (log 14 Des 19:37).
  CID terbaca: 48395154304745434E3658313435000000000000 (log sama);
  catatan lain: "Hynix H9QT0GECN6X145" pada ringkasan gate 3a README (sumber READNE line 89).
  Blok UFS 4096 byte.
- Layar: mode stok 60/90Hz. Bedah refresh-rate: panel mendukung clock 136855 / vsync 1635-1639 /
  vtotal 1671 untuk mode 105Hz (struct hasil edit, lihat bagian 7). Resolusi piksel TIDAK TERCATAT
  di file yang dibaca untuk konteks ini: TIDAK TAHU.
- Versi Android HP user: TIDAK TERCATAT eksplisit di file yang dibaca. TIDAK TAHU.
  (Custom ROM rasa LineageOS dipakai pada riset refresh rate 30 Nov; build Android persis TIDAK TAHU.)

## Root & kernel [FILE]
- HP user sudah root (Magisk + LSPosed tercatat jalan 15-16 Nov 2026).
- Modul root yang disebut: AZenith (disebut 15 Nov), KernelSU-Next screenshot referensi desain
  navigasi (bukan bukti terpasang permanen). Status root terakhir persis: TIDAK TAHU.
- Kernel seri 5.10: vermagic modul yang dibedah = 5.10.209, 5.10.226, dan kernel
  5.10.270-SuiKernel-Experimental pada HP NARAN (bukan HP user — jangan tertukar).
- Kernel user sendiri persisnya: TIDAK TAHU dari file yang dibaca.

## Slot & partisi [FILE]
- Skema A/B (slot a/b). Partisi relevan yang disebut berulang: preloader (ufs_a/ufs_b),
  lk_a/lk_b (masing-masing 2.097.152 byte pada dump user), vbmeta, vendor_boot_a/b,
  boot_a/b, super (2 file: luar + di dalam folder Global), seccfg, proinfo, nvram, nvdata,
  dtbo, userdata, metadata.
- Ukuran partisi vendor_boot: 67.108.864 byte (64 MiB). Image TWRP 105Hz asli:
  original_image_size AVB = 45.735.936 byte; ramdisk 45.532.440 byte (bagian 7).
- Preloader dump user: dump_preloader_ufs.bin = 4.194.304 byte (4 MiB, image UFS_BOOT),
  SHA-256 0a8b79574967e7cc4639db1011749bd19717998801e322fb817142b656e40b73
  (dihitung ulang 15 Des 2026 dari berkas aslinya; cocok dengan catatan analisis dump).
- Firmware HP user: V660 (dinyatakan user 28 Nov 13:10) — ujung rantai OTA resmi
  (…→V80→V87→V124→V437→V612→V631→V641→V660, berhenti di V660; sumber @TranssionUpdatesTracker).

## Recovery [FILE]
- Di grup: TWRP 3.7.1_12 + OrangeFox R11.3 (klaim FIX OTG/sideload/haptic, @Ikanbandengultra),
  OrangeFox R12.1 known issue OTG mati, PBRP 4.0 20250909 OTG masih mati, TWRP V612_FIX-V2,
  SHRP v3.2 / SHRP Reborn V3.2 dari PGYT. Semua V612+ via vendor_boot --slot=all.
- Rumah recovery sekarang: GitHub rdndds/recovery-device_itel_P661N dan
  transsion-graveyard/recovery_device_itel_P661N. Repo lama Ikanbandengultra/P661N-CUSTOM-ROM MATI (404).
- HP user sendiri memakai TWRP (sesi-sesi fgfix di recovery, flash vendor_boot_b untuk uji 105Hz).
  Versi TWRP persis di HP user: TIDAK TAHU dari file yang dibaca (disebut "TWRP 3.7.1_12 tinggal
  di partisi vendor_boot" pada catatan revert OC refresh rate).

## Garis firmware [FILE]
- Rantai OTA resmi: V80 → V87 → V124 → V437 → V612 → V631 → V641 → V660 (berhenti V660).
- Sejak v80 HP wajib auth untuk flash (konsensus grup).
- Metode full flash standar grup: AUP scatter mode fastboot, atau manual fastboot:
  boot, vbmeta x3, lk, dtbo ke slot A dan B + userdata + dua super.img (luar dulu, lalu dalam Global).
- Lock BL yang benar: `flashing lock` PALING AKHIR sesudah full flash stok + boot normal terbukti +
  factory reset + current-slot = A (slot B kotor = penyebab red state paling sering disebut grup).
- Metode V124: TIDAK pakai vendor_boot — flash boot TWRP_STABLE.img + vbmeta wajib disable
  (TWRP_STABLE = build TWRP 3.7.1 basis V124, 8 Okt 2024).

====================================================================
# 7. TUNING YANG PERNAH DIKERJAKAN DI SINI (ANGKA PERSIS)
====================================================================

Semua angka di bagian ini dari dokumen/2026-11-27.md, 2026-11-28.md, 2026-11-29.md,
2026-11-30.md [FILE]. Status bukti ditulis per item.

## 7.1 OC CPU — modul CPU_DVFS.ko (inti proyek OC)
- Stok: BIG 2400 MHz @1,05V, A55 2000 MHz @1,00V. Kode volt REC stok maks BIG 105, A55 96.
- Modul komunitas lama (SHA 3989a31c…): isi = modul komunitas lama diedarkan ulang (identik
  ZIP lama), vermagic 5.10.226. BIG puncak 2820 MHz @1,1875V, A55 2470 @1,16875V.
  REC BIG kacau: kode 192 di puncak (stok 105), tidak monoton (157 menyela antara 118 dan 103),
  freq REC puncak 2650 ≠ OPP 2820. Vonis: BUKAN tandingan paket user. GUGUR sebagai acuan.
- File D-DNI kedua (SHA 21740f72…): BIG 2750 @1,1375V / A55 2200 @1,0875V, REC monoton 82-114.
  Ke file inilah patch split 3-cluster ditransplantasikan atas perintah user (116 byte;
  konstanta jepit P2 2000000). Hasil CPU_DVFS_BIG2750_A55_2200_3CLUSTER.ko SHA 26e6507f…
  Status: BELUM boot-tested (kombinasi baru). BELUM TERUJI.
- File D-DNI ketiga "Wes bar" (CPU_DVFS__2__12_biia.ko, SHA e05bc97f…, vermagic 5.10.209,
  ukuran persis stok): kode 100% stok, beda 569 byte semua di tabel data. Klaim 4+2+1 TIDAK ADA.
  Retabel clock: BIG 2400→3250, A55 2000→2600, CCI 1600→1900. REC berbahaya: BIG 296
  (stok maks 105; build 3300 terbukti cuma 127), A55 192 (stok 96). Vonis: JANGAN flash.
  GUGUR.
- FINAL 3200 (burst, terbukti 26 Nov): BIG 3200, A55 2600 (dari paket FINAL; kode volt maks
  tercatat 124 pada satu bedah), SC Geekbench 892 (governor performance, cara ukur sama dengan
  stok 706), main user 3200 = puncak usable harian saat itu.
- Build 3400 (3-cluster): OPP rung {3400, 2306, 2203, …} — 3200 BUKAN rung di modul ini
  (cap 3200 jatuh ke rung 2306; ini sumber pasangan stopwatch invalid pertama).
  cpuinfo_max_freq = 3400000 terbukti; EEM_DET_B OPP0 = (3400, kode 0x63, 101875).
  Stopwatch fungsional: 3400 vs rung 2306 rasio waktu 1,4492 vs rasio clock 1,4744 (selisih 1,7%).
  Geekbench all-core: REBOOT di tengah tes. Vonis final: 3400 REAL tapi TIDAK STABIL all-core.
  Modul 3400 TIDAK lagi terpasang (digantikan 3300). ZIP 3400: sha256 ed26d646…
  (banner "BELUM TERUJI" pada naskah awalnya).
- BUILD 3300 (dipilih user, pulang: "Udah berhasil boot" 27 Nov ±15:47):
  - Modul CPU_DVFS_BIG3300_A55_2600_BELUM_TERUJI.ko SHA-256 41d59b7a…
    = FINAL 3200 + tepat 8 byte: BIG OPP (3300000, 124375), BIG REC (3350, 127); A55 identik FINAL.
  - cpuinfo_max_freq = 3300000 terbukti; EEM_DET_B OPP0 = (3300, 99375) = kode 0x5F,
    persis dalam jendela prediksi terkunci (0x5F-0x60, 99375-100000).
  - Geekbench 7.1.0 CPU (governor performance; hasil terbaca sugov_ext): SELESAI TANPA REBOOT.
    Single-Core 908 / Multi-Core 2003. SC 908 = rekor unit user: +1,8% di atas 3200 (892),
    +28,6% di atas stok 706. Prediksi awal 915-935 meleset -7 poin di bawah batas bawah
    (dicatat jujur). MC 2003 di bawah MC sebelumnya 2112/2138.
  - VONIS RESMI: 3300 = puncak tertinggi yang LOLOS uji beban penuh di unit user.
    TERBUKTI DI PERANGKAT. Stabilitas skala hari: masa pantau (user lapor bila freeze/reboot aneh).
- Stok baseline Geekbench unit user sendiri (27 Nov 12:56, governor performance, CCI Normal):
  SC 706 / MC 2138. Stok + CCI Perf: SC 709 / MC 2106 (MC -1,5% = noise, run kedua lebih hangat).
- CCI Perf mode (#2 antrean segala cara): TERBUKTI bisa dinyalakan di stok 26 Nov 22:21:
  readback "cci_mode as Normal mode 0" → echo 1 → "cci_mode as Perf mode 1"
  di /proc/cpufreq. Kenop ON terbukti; pasangan Geekbench MC masih pending saat dicatat.
  Vonis performa CCI: UNSETTLED (angka 709/2106 = noise).
- Matriks titik manis sustained (cap BIG 3200/3000/2800/2600/2400, trim volt OPP, sumbu):
  direncanakan/diuji terbatas; protokol 03 ditulis untuk MAX FINAL 3200, lalu DIKOREKSI:
  di modul 3300 rung di bawah 3300 langsung 2306, jadi cap 3000/2800 tidak berlaku apa adanya.
  Hasil akhir matriks persis per titik: TIDAK TERCATAT LENGKAP di file yang dibaca. TIDAK TAHU
  untuk angka per titik selain yang tertulis di atas.
- Sustained Unlock module (Magisk): ZIP awal sha256 f0163f83… (terbukti jalan di HP user 26 Nov,
  isi 3 file). Rebrand @i may cry: P661N_Sustained_Unlock_@i_may_cry.zip SHA 9776f141…
  service.sh byte-identik dengan yang terpasang (SHA 18f9d425…), id modul tetap
  p661n_clatm_sustained (update di tempat, bukan dobel). Teks pasangan diperbarui ke
  CPU 3300 + GPU 1300 (pada saat rebrand itu; GPU 1300 kemudian terbukti cacat, lihat 7.2).
  Fungsi: menahan bujet termal bawaan yang menggigit lebih awal; tidak diperlukan untuk tes
  puncak (EEM/picker/stopwatch/Geekbench).

## 7.2 OC GPU — modul mtk_gpufreq / mtk_gpufreq_mt6833.ko
- Tangga stok g_default_gpu hasil bedah: 44 rung, mulai 1059 MHz / 84375,
  turun tepat 625 (10µV) per rung. Rumus slope membuat volt untuk 1405 MHz seharusnya
  ±109375 (±1,10V); volt 90000 pada entri 1405 MHz itu nilai untuk ±1135 MHz.
- File komunitas "PATCH VENDOR_DLKM/vendor 1.4 GHz (LOW VOLT & SAFE)" (Dimensity 6080):
  idx0 lompat +346 MHz ke 1405000 dengan volt 90000; segmen awal {grup3=idx0/1405,
  grup1=idx11/955, grup2=idx24/790}. Vonis: FIX GIMMICK (undervolt dipasarkan sebagai fitur).
- Modul GPU 1300 komunitas (hash 2599e3b8…, di dalam ZIP user): tabel rusak dari build —
  satu kolom volt tercap RATA 75000 di semua 28 rung (basis komunitas 57c88f20… menurun rapi
  75000 → 74375 → 73750 … per langkah 625). Batch script yang sama rusak di 1150 (7c6e6088…),
  1200 (3a552de4…), 1300 (2599e3b8…). KETIGANYA JANGAN DIPAKAI. GUGUR.
- Insiden lapangan: AK flash ZIP P661N_OC_CPU3300_GPU1300_flashable.zip (a5a468c5…) ±23:00
  27 Nov, lapor layar beku 23:39. Diagnosis kerja: GPU 65-70% (pola CPU tak stabil di platform
  ini = reboot; layar beku = pola GPU hang). ZIP itu DIKARANTINA RESMI — jangan disebar lagi.
  Hasil akhir pemulihan AK: TIDAK dilaporkan di file yang dibaca. UNSETTLED untuk AK,
  TERBUKTI cacat konstruksi untuk modulnya.
- Paket perbaikan (dibangun & diverifikasi di VM, BELUM teruji perangkat):
  P661N_OC_CPU3300_GPU1135_FIX.zip SHA-256
  d3998828bda38d1549ce55da251cab68a21084344b1ea2e6a9e9283c7e2d0b1e.
  Isi: CPU 3300 terbukti (41d59b7a…) + GPU mtk_gpufix.ko (ebaa2523…, puncak 1135 MHz),
  beda 5 byte dari basis 57c88f20…, tangga volt UTUH.
- Build GPU v2 "KENCENG" (mtk_gpufix_kenceng.ko SHA c288ad76…): dari v1 satu byte lagi;
  status jendela itu: kedua build BELUM diflash/diuji user.
- Prediksi terkunci GPU (bila real): Geekbench GPU Vulkan +14-19% lawan baseline stok.
  Baseline GPU stok dari user MASIH belum dikirim pada jendela yang tercatat. BELUM TERUJI.
- User menyatakan GPU 1405 MHz "beneran jalan" di HP-nya — BELUM terverifikasi fungsional
  (segmen GPU unit user belum pernah dibaca, pasangan benchmark GPU belum pernah dilaporkan).
- Gerbang GPU: penelitian GPU sempat GERBANG TERTUTUP atas perintah user; hanya dibuka bila
  user bilang "GPU gas" (dokumen 27 Nov). Nada akhir file: GPU 1135 FIX belum ada bukti perangkat.

## 7.3 FHCTL hop (bukti mekanisme, runtime-only)
- Hop armpll_bl0 ke 2600 MHz: DDS 0x190000, policy BIG dikunci OPP0 via userlimit;
  DDS/DVFS/MON/dds_max semua 0x190000 terlihat di register.
- Persisten terkunci ±4 menit; bertahan ±7 menit (sampel 22:31) lalu restore bersih ke 0x1713b1 (22:34).
- Stopwatch fungsional satu sesi (27 Nov 12:42): baseline terkunci 2400 = 27,334 dtk →
  hop 2600 = 25,148 dtk; rasio waktu 1,087 vs rasio clock 1,083 (selisih 0,3%).
  Vonis: hop FHCTL FUNGSIONAL NYATA. TERBUKTI DI PERANGKAT.
- Hop 3350 DICORET 27 Nov 12:44 atas keberatan user (disetujui Muse): cuma +4,7% di atas 3200
  yang sudah ada, sustained nol berubah (tembok suhu), risiko undervolt (volt tetap 0,975V
  padahal kurva minta ±1,0V). JANGAN dibuka lagi sebagai target.
- Anomali: register armpll_ll ikut berubah di bacaan kedua (DDS 0x190000 + SSC_RATE 230,
  dds_mix tetap 0x133b13/2000); penulis belum teridentifikasi; HP stabil; semua runtime-only.

## 7.4 Underclock + undervolt (UC200-UV) — sesi 30 Nov
- Pertanyaan user 30 Nov ±13:18: "Apakah underclock di itel p55 5g bisa?"
  Jawab: (1) soft UC jepit scaling_max_freq pasti jalan; (2) hard UC+UV tabel EEM/DVFS sejalur OC.
- Screenshot Fariz (DevCheck): A55 200-2000 MHz, A76 200-2400 MHz = min sudah diturunkan ke 200,
  max tetap stok. Awalnya asisten salah membaca 200 sebagai stok; user mengoreksi:
  min stok BIG ±700-an, A55 ±500-an. Angka final benar: BIG 725 / A55 500 (dari dump tabel).
  User sempet menyatakan min stok 300 MHz lalu mengoreksi dirinya sendiri hari yang sama.
  300 TIDAK PERNAH jadi min stok.
- Pilihan target user (widget terkonfirmasi): "Min 200 + UV dikit, max tetap stok"
  (BIG 2400 / A55 2000 tetap).
- Dump tabel stok (uc200-uv-p661n): CPU_DVFS.ko stok asli MD5 b3dc5068… (work/CPU_DVFS_stock.ko).
  File probe/CPU_DVFS.ko MD5 a52e8f44… BUKAN stok (modul probe BIG 2600, beda 8 byte).
  BIG OPP @0x0bff8 terbawah 725000 @65000µV; A55 OPP @0x0be78 terbawah 500000 @65000µV
  (volt floor, REC 40, ratio 4). u32 300000 dan 200000 nol hit di file stok.
- Hasil akhir patch UC200-UV di perangkat: TIDAK TERCATAT selesai di file yang dibaca
  (sesi berhenti pada dump + rencana). Status: BELUM TERUJI / TIDAK TAHU hasil akhirnya.
- Penjelasan yang dipakai: UC = turun frekuensi; UV = turun tegangan pada freq tetap;
  panas ∝ V²×f; di P661N keduanya sepasang per OPP (freq, volt) di tabel EEM.

## 7.5 Refresh rate 105Hz (proyek TWRP vendor_boot, 30 Nov)
- Awal: dumpsys display HP user (30 Nov 19:43, root): supportedModes id=1 fps=104.99999
  alt=[60], id=2 fps=60 alt=[104.99999] (mode 105 terdaftar SEPERTI mode kedua pada build itu);
  ROM user = custom ROM rasa LineageOS (framework default terkunci 90:
  mDefaultRefreshRate 90.0, mDefaultPeakRefreshRate 90.0).
- Build TWRP 105Hz: image asli 45.735.936 byte (AVB original_image_size), ramdisk 45.532.440 byte.
  File grup 64MB = image ±43,6MB + ganjelan nol. User menyetujui versi 64MB (67.108.864 byte):
  "Kamu build pakai seluruh prinsip, aku mau cas hp" + "Teliti dkk, bukan cuma tampilan, tapi
  benar benar work, work work work semuanya tanpa kesalahan, pakai semua prinsip" + "Pkoknya gak bikin hp rusak".
- File final: release/vendor_boot_105hz_twrp_64MB.img, tepat 67.108.864 byte,
  SHA-256 be9d92fc8ebd71c79a4b925551709160d72643c0b78cebc11c608d96355c1e11
  (= isi TWRP 105Hz 45MB + ganjelan nol murni 21.372.928 byte; vbmeta/footer dump asli sengaja
  tidak disalin karena hash-nya basi sesudah edit).
- Struct mode edit hasil audit: clock 136855 / vsync 1635-1639 / vtotal 1671 / 105,0001 Hz;
  struct 60Hz byte-identik; DTB identik; 15 file kunci TWRP hash-identik.
- UJI PERANGKAT PERTAMA (30 Nov 19:38): user flash ke vendor_boot_b SAJA — boot BERHASIL,
  touch NORMAL (gerbang kasus Calvin lolos). Mode terdaftar 60 & 105Hz (90 hilang terganti 105).
  TAPI mode aktif terkunci 60Hz; dipaksa 105 terasa tetap 60fps.
- Gejala lanjutan: di mode paksa "105" ada DELAY PARAH; kembali ke 60 → tidak delay
  (konfirmasi eksplisit user: "Kalo ku set ke 60hz gak delay").
- Vonis dua penjaga:
  - Penjaga 1 framework/ROM: default & vote ROM terkunci 90 → SF memilih base 60 tanpa paksa.
    Dipaksa, SF benar memilih mode id=1 dan memakai vsync 105 (appVsyncOffsetNanos=7142860,
    presentationDeadlineNanos=11952380; mode 60 presDeadline 31000000). TERBUKTI (dumpsys).
  - Penjaga 2 kernel panel: mtk_panel_ext_param_set (modul panel slot B, .text 0x638):
    vrefresh==90 (0x5a) → ext_params_90hz, return 0; ==60 (0x3c) → ext_params_60hz, return 0;
    selain itu return 1, params TIDAK diubah. Mode 105 selalu jatuh ke cabang gagal.
    Gerbang TERBUKTI (disassembly); kausalitas tunggal fisik-60 DIPERDEBATKAN.
  - Hipotesis lama tabel dyn_fps di ext_params RESMI DIBANTAH: scan 1277 hit 0, 300 hit 0;
    ext_params 60.904 byte hanya 6 u32 nonzero dari 15.226, identik antar-mode.
- Resep ronde berikutnya (BELUM dibangun di jendela itu): patch 1 byte di modul panel
  file offset 0x1699: 0x68→0xa4 (cmp w0,#90 → cmp w0,#105) + struct 105 terpasang.
- Gerbang ukur berikutnya (BELUM dijalankan saat itu): dmesg grep not support/ext_param +
  selisih IRQ DSI /proc/interrupts per 10 dtk (±600/900/1050 memvonis periode hardware).
- Status HP saat itu: build 105 terpasang, diset 60, aman dipakai normal, belum revert.
  Revert utama vendor_boot_b = fastboot (bukan TWRP, karena TWRP tinggal di partisi yang sama).
- Kasus pembanding Calvin (orang grup): touch mati total di kasusnya (gerbang yang lolos di HP user).

## 7.6 DT2W (double-tap to wake) — proyek baru dibuka 30 Nov malam
- Kriteria proyek baru dari user: possible, menaikkan reputasi di grup, membantu banyak orang,
  bikin nyaman. Usulan berurutan ditolak dengan alasan tercatat (antrean lama "sudah kuketahui
  semua"; wilayah eksotis gugur; debloat/GCam/paket adem "orang grup sudah tau"; fix bug GSI
  "yang lain"; alat non-flash ditolak arahnya — user justru mau wilayah flash-flashan).
  Yang DIPILIH user: DT2W. Alasan user sendiri: "banyak Rom yang gabisa dt2w termasuk aku juga gabisa".
- Driver touch Chipone icnl99xx.ko: infrastruktur gesture wakeup LENGKAP
  (cts_enable_gesture_wakeup @0x74a0, CFG_CTS_GESTURE, device_init_wakeup, pm_wakeup_dev_event).
  Lapisan Transsion adaptive-ts.ko: gesturedouble_enabled, GestureIdTranslate, GestureHandle,
  laporan = input_event(EV_KEY, 183=KEY_F13) + pm_wakeup_dev_event.
  Double tap = entri "cc" id 0xCC (kode mentah IC 0x50) kategori type 0 → flag gesturedouble_enabled.
- Vonis Tahap 1: semua saklar lahir MATI (17 entri gesture_maps enable=0); cts_enable_gesture_wakeup
  YATIM (0 konsumen, terbukti 3 scan); DT/DTBO tanpa wakeup-source.
- Tes perangkat Ronde 1: baseline /proc/gesture_state semua 17 entri ": 0"
  (al, cc, aa, bb, ab, ba, 5e, 3e, fp, w0, o0, m0, e0, c0, z0, s0, v0).
  "echo cc2 > /proc/gesture_function" TIDAK mengubah apa pun → prediksi Tahap 1 GUGUR
  (aritmetika digit terbalik: '1'→enable 1, '2'→enable 0 tapi sukses senyap).
- Format benar: echo cc1 > /proc/gesture_function.
- Tes Ronde 2 (TERBUKTI DI PERANGKAT): cc1 → dmesg "gesture_data_write code1[cc] enable[1]",
  /proc/gesture_state cc : 1, gesture_state=1, tran_new_gesture_fun_enable=2,
  chipone "Set suspend mode:gesture", state TRAN_ACTIVE_MODE --> TRAN_GESTURE_SUSPEND_MODE.
- Tes double-tap fisik: TIDAK bangun ("Gak nyala pas ku ketuk 2 kali").
  Di seluruh dmesg 25.297 baris: Process gesture / Get gesture info / KEY_F13 / "Sorry, this gesture"
  semuanya 0. IRQ Tersangka sisa: persenjataan gesture level chipone/TCS (flag +0x3e cts_dev)
  dan/atau IRQ-wake +0x4e. Siklus 5099 lengkap: CTS-Plat Enable IRQ wake tercatat, nol interupsi
  touch selama jendela mati, resume lewat jalur display/power bukan touch.
- Catatan proses: file dmesg yang dianalisis adalah tangkapan lama (koreksi label oleh user) —
  analisis isinya tetap berlaku untuk jendelanya.
- Bedah Ronde 3 didispatch (baca-saja) saat flush; hasil ronde 3 TIDAK TERCATAT di file yang dibaca.
  Status DT2W akhir yang terbukti: saklar adaptive + readout panel + suspend gesture HIDUP;
  deteksi ketukan di IC = GAGAL (gerbang tersisa). Pertanyaan terbuka: user pernah menyatakan
  DT2W bisa di stok ROM dulu ("Pas masih di stock rom bisa, dan keknya di beberapa port Rom juga bisa")
  — ROM apa pada tes-tes di atas TIDAK dijawab user (dicatat sebagai pertanyaan terbuka).

## 7.7 Baterai / fuel gauge (proyek fgfix di recovery)
- Masalah: persen baterai TWRP salah (seed RTC/NVRAM jelek; kernel seed OCV terbaca jauh dari
  muatan asli). Sesi tercatat: rtcui=0, seed OCV kernel 62,64% padahal muatan asli ±70%
  (record NVRAM 70).
- Fix yang dibangun: service fgfixfull di image recovery (v3→v4):
  daemon pid tercatat (330/360/434 pada sesi-sesi berbeda), registrasi @±21,16 dtk,
  koreksi pertama ui_soc 63→70 @24,16, lalu 17× "hal set uisoc = 7000" tiap ±20 dtk,
  SET_KERNEL_UISOC 3600 + echo cmd 62 diterima, SET_RTC_UI_SOC 36 + echo cmd 75 diterima
  (pertama kali perintah RTC diterima kernel), drop netlink 0.
- Tes T4 manual LULUS di perangkat (28 Nov 15:00, 9 foto): sesi 2 seed-baik (bar 39%+),
  record NVRAM mengikuti pengecasan (ui 27%→36%, raw 3605, c_soc 3255, v_soc 5246,
  car -2187→+10651 tanda cas). Persistensi RTC penuh belum terisolasi di seed-buruk saat itu;
  sesi 29 Nov (seed buruk beneran) service fgfix start sendiri dan menang di dalam recovery.
- v4 ter-flash & boot (28 Nov ±16:39): dua boot recovery baterai 73%, dekripsi sukses 2/2,
  teks merah /vendor muncul 1 dari 2 boot (balapan lama, bukan regresi v4).
  Keberadaan /tmp/fgfix.log di sesi itu hilang (tmpfs) → service start di perangkat pada sesi
  persis itu belum terbukti; instruksi: salin log ke /sdcard sebelum reboot.
- Teks merah /vendor: 4 service di /vendor/bin bisa memegang mount (vendor.gatekeeper-1-0,
  vendor.keymaster-4-1-trustonic, mobicore, fuelgauged). Pemegang persis BELUM teridentifikasi;
  langkah identifikasi disiapkan (ls -l /proc/*/exe | grep vendor saat teks muncul, jangan reboot dulu).
- Vonis: fgfix v4 TERBUKTI jalan di perangkat pada sesi seed-buruk 29 Nov (di dalam recovery).
  Persistensi lintas boot Android penuh: gerbang uji berikutnya saat itu (belum tercatat tuntas).

## 7.8 LMK / delay / charging / hemat baterai / adem [FILE]
- LMK (low memory killer): tidak ditemukan tuning LMK yang pernah dikerjakan/diuji di dokumen
  yang dibaca. TIDAK TAHU (tidak ada bukti; jangan mengarang angka).
- Delay input/touch: bukan proyek tuning terpisah; muncul sebagai gejala refresh 105Hz
  (delay parah di mode paksa 105, hilang di 60) dan touch sampling disebut antrean lama
  yang user nyatakan "sudah kuketahui semua" (29/30 Nov). Angka touch sampling persis: TIDAK TAHU.
- Charging: tidak ada tuning charging/Watt yang tercatat sebagai proyek selesai.
  Yang tercatat: pengecasan sesi uji (car +10651 tanda cas pada fgfix), dan sesi OC sering
  dikerjakan sambil cas ("aku mau cas hp"). Angka watt charger: TIDAK TAHU.
- Hemat baterai / adem sebagai paket: pernah diusulkan ("paket adem") lalu DITOLAK user saat
  brainstorm proyek baru karena "orang-orang di grup sudah tau semua dan gampang".
  Tidak ada paket adem yang dibangun.
- Refresh rate: lihat 7.5 (105Hz). 60Hz default efektif; 90Hz stok hilang terganti 105 pada build itu.

## 7.9 Paket OC user sendiri (distribusi)
- Judul installer user: "itel P55 5G (P661N) - Dimensity 6080 / OC Pack by @i may cry"
  (ejaan tampilan lama dengan spasi), isi CPU_DVFS.ko + mtk_gpufreq, langkah ">> [1/5] … [5/5]",
  penutup lama "Selesai. CPU 3300 + GPU 1300 terpasang." + tanda tangan "@i may cry".
  Penutup itu sekarang basi (GPU 1300 karantina) — paket FIX GPU1135 adalah penggantinya.
- anykernel.sh + README ditulis ulang dari nol oleh asisten atas permintaan user
  (agar tidak dikira mencuri punya orang): mekanisme AnyKernel3 standar dipertahankan
  (dump vendor → extract.erofs → ganti modul → repack kompresi asli ROM → cek magic EROFS →
  flash_generic vendor). Versi final teks installer: hash 8b0bdeaa… (tanpa garis/banner dekoratif,
  teks tampil hanya fakta: spek, hasil uji SC 908/EEM 0x5F, isi paket; GPU ditulis "eksperimental").
- Skrip installer baru sendiri BELUM pernah diflash (flash pertama = uji); modul di dalamnya
  (CPU 3300) sudah terbukti jalan via sasis lama.
- File .ko lepas yang sedang terpasang pernah diminta & dikirim (CPU 3300 41d59b7a… +
  GPU 1300 2599e3b8…) dengan label status jujur; GPU 1300 itu kemudian terbukti cacat (7.2).
- Revert stok: oc_CPU_STOCK_P55_5G_REVERT.zip SHA 07a60da1… — CPU_DVFS isinya stok murni
  (3cb88123…), GPU-nya BUKAN stok murni (modul komunitas 57c88f20… klaim 1405).
- Folder backup flashable: /sdcard/P661N_OC_Backup/.

====================================================================
# 8. PROYEK AIO P661N RESCUE (APLIKASI + PC + RISET BROM)
====================================================================

## 8.1 Misi [FILE — GOAL.md]
- Goal ID: goal_847ca838ef22. Slug: aio-p661n-brick-rescue-app.
- "All-in-one Android rescue app for the Itel P55 5G (P661N), now named AIO P661N, built to
  replace Bugjaeger via OTG between two phones, with a DA flasher, .img-only partition flashing,
  force reboot to fastboot, brick and dead-phone handling, and ADB sideload. The user requires
  every feature to genuinely work on the P661N with no gimmicks, in a Material 3 design, and
  the dead-phone fix is gated on a read-only BROM test."
- SUMBER KEBENARAN PROYEK: proyek/STATUS.md (1155 baris per 14 Des). Dokumen induk riset:
  referensi/ (Gelombang 1-9, Audit Total 1-2, SPEC-LINECODE-IMPLEMENTASI), riset-rea/,
  pengujian/ (79 folder harness), dokumen/ (jurnal harian 27 Nov-5 Des + progres 14 Des).

## 8.2 Aplikasi Android — versi terakhir & hash per versi [FILE]
- Paket: com.[nama-asli-disensor].p661nrescue. Kotlin 2.0.20, AGP 8.5.2, minSdk 21 (jalan di A37f Android 5.1).
- Sertifikat penanda tangan terpin sejak v1.1.0: SHA-256
  108c3f3fb84e3f78ff7a1c548355a09cc2e18160259ddf6553cd83c302d68af4 (semua rilis sesudahnya UPDATE langsung).
  Keystore lama cc21a5a2…377f22 HILANG bersama VM lama; v1.1.0 TIDAK bisa update di atas v1.0.1
  (harus uninstall sekali). Keystore baru dipin di ~/android-tools/debug.keystore (path VM lama;
  di mesin ini sumber ada di repo: android-v1.4.18/ dan proyek/sumber-aplikasi-kanonik/).
- v1.4.18 (TERBARU di files/ & progres 14 Des): versionCode 139, baseline resmi diterima 6 Des 2026.
  APK files/AIO-P661N-Rescue-v1.4.18.apk, 2.754.945 byte,
  SHA-256 0bff36737d29f285e1f3cf34e747b16941869ed371b92a1c532d8d49b30c0aff.
  Sumber teks: folder android-v1.4.18/. Status: terverifikasi offline; rantai BROM belum terbukti di HP matot.
  (STATUS.md seksi "Aplikasi" masih menulis rilis saat ini v1.4.14 — entri v1.4.18 ada di progres-2026-12-14.md.)
- v1.4.14: versionCode 135, APK 2.761.495 byte,
  SHA-256 f9cb38fce97411b7f73996d4899b6804fcc19575ca07d8e1e484a6b814828468.
  Fitur: BROM Patch (Kamakiri2) 612B → SRAM, handshake+ACK, SEND_DA DA1 pasangan, JUMP_DA, 0xC0, auto 3a.
  Build: clean assembleRelease BUILD SUCCESSFUL 14m 7s, R8+shrinkResources ON.
  Suite: 464 PASS / 0 FAIL (10 harness, kamakiri2-test 80/80). Status: BUILT, UNPROVEN (nol bukti perangkat).
- v1.4.13: versionCode 134, 2.746.422 byte,
  SHA-256 3227e7840002e9bea154ff951f2b999aaa7fab23a549d29063bd773011894d73.
  Ledger planning 3 Des disetujui user (build perintah user 17:49 "Build dulu aplikasi nya, untuk di tes ke ddani").
  Suite 1769 PASS / 0 FAIL (39 harness).
- v1.4.12: versionCode 133, 2.742.031 byte,
  SHA-256 b592e9facb6d8817dad55ef3cefded4cd510bbea374a1e21f6eb43a900eb12db.
  Revert desain Force ke model v1.4.10 (vonis user 3 Des 15:18) + suara deteksi USB Windows Insert/Remove
  (pilihan final user 15:30, stream ALARM gain 0,7, debounce 1500 ms). Suite 1736 PASS.
- v1.4.11: versionCode 132, 2.487.275 byte,
  SHA-256 cbe29ae32a6f3e1191be8336bbc858e0b9cee26df825e6a9e2cfcf2b772a6cc0.
  Desain "Fokus Tengah" DICABUT user di perangkat (3 Des 15:18 "gasuka, jelek"). GUGUR.
- v1.4.10: versionCode 131, 2.487.730 byte,
  SHA-256 d1b3b264ad288e0aa06cbf63ab1408c12ec29cbdab88219d47249b0f4452ded0.
  Bundel audit 5 bug fix + 3 tambahan + label "command"→"Command". Suite 1710 PASS.
- v1.4.9: versionCode 130, 2.483.886 byte,
  SHA-256 204b06b342599e192530e9a5041cb3632e569b81e1487c1140afa349602f7020.
  Tipografi Force Fastboot kembali persis v1.4.3 (vonis user: font v1.4.8 jelek). Suite 1675 PASS.
- v1.4.8: versionCode 129, 2.483.015 byte,
  SHA-256 47e2a06db904c89994729826da0b11389b7e5525ab5e42970ad1b030ce75ef7c.
  Pembatas UBL/Lock BL, aturan banner, pass M3 (195 teks), label launcher "AIO", logo origami final user. Suite 1661 PASS.
- v1.4.7: versionCode 128, 2.494.593 byte,
  SHA-256 e2f215ac9a16b035f8a8884b9d7115aeb2d129bf961e6d9d4f5eee58a59e3728. Suite 1634 PASS.
- v1.4.6: versionCode 127, 2.494.399 byte,
  SHA-256 e48906ddeb717b5e219fc93f23c5fb703c63e09efe98b0090fb8ad70c74b6e86.
  Suara tap DIHAPUS total (20:32), banner pin.mp4 edit-teks, UI basis v1.4.3. Suite 1624 PASS.
- v1.4.5: versionCode 126, 1.908.770 byte,
  SHA-256 c02bd46a26d72e3c0553e311f645f50e5465a9206d06d473c78f0806924e730e.
  Restorasi tampilan era v1.4.2 — SEBAGIAN DICABUT v1.4.6 (acuan salah, target benar v1.4.3).
- v1.4.4: versionCode 125, 1.869.389 byte,
  SHA-256 13ef7cb20899f7b01a0d03bc1473daf504307c9a5d46f79f6bffcf000bee3312. Hotfix 9 poin screenshot.
- v1.4.3: versionCode 124, 1.863.454 byte,
  SHA-256 1e53e5bdd30a7dcb2628eb69dfd8ac38f8d03e64be85e98180b9c4674f51043f.
- v1.4.2: versionCode 123, 1.843.501 byte,
  SHA-256 9dd0dd657b3bff69ffccc047ac9e6bb0a726bb619760c36311207a9636e1ec9b.
  Lima probe read-only baru. Mode hardbrick/kamakiri2/DA terpatch TIDAK ADA di rilis ini.
- v1.4.1 (2 Des): mode Switch READY di Force Fastboot + tema bawaan ikut sistem (detail ringkas di STATUS header seksi).
- v1.4.0 (2 Des): rilis bersih basis v1.3.10 + upgrade Force Fastboot F1-F5 + Persist Guard F6.
- v1.3.10 (29 Nov): probe diskriminator tahap DA1 "Partition Table via DA1" read-only.
  Tag git: v1.3.10-archive. Snapshot source: proyek/sumber-aplikasi-v1.3.10.
- v1.3.9 (29 Nov): probe sinkron DA2 dicabut; pembuka DA2 = handle_sla jalur dummy kedua acuan.
  Terbukti di perangkat: dummy auth dijawab 0xC002004A (RsaOaepFailed) — jalur dummy MATI, tidak diulang.
- v1.3.8 (29 Nov): probe sinkron DA2 + pembuka acuan (SLA + packet length) + log diskriminator.
- v1.3.7 (29 Nov): obat DA_HASH_MISMATCH (UPLOAD DA2 mengikuti DA1 residen) + kejujuran tangkap-ulang (B1-B4).
- v1.3.6 (29 Nov): gerbang 3b dibuka + rantai SEND DA sembuh sendiri + sapuan teks/warna/bahasa/suara/banner/palet/nav (A-I).
- v1.3.5 (29 Nov): obat T3a dari panel + perbaikan UX BROM. Sesudahnya T3a LOLOS di perangkat pertama kali
  (29 Nov 08:58, log 20261129-090004_4_bb8l.txt) — lihat 8.4.
- v1.3.4 (29 Nov): panel AI (4 panelis), nav DUA tombol (Cari dicabut atas keputusan user+panel),
  sapuan lembut radius 20dp. Suite 1020 PASS. Insiden kehilangan source dicatat di STATUS (7 definisi
  terhapus tak sengaja saat cabut Cari, dibangun ulang ke konstanta terpin harness; build hijau sesudahnya).
- v1.3.3 (28 Nov): polish gerak (spring Press 0,90 / Pop 1,12), menu dalam lebih simple, hierarki tombol. Suite 999 PASS.
- v1.3.2 (28 Nov): TIGA tombol nav berdiri sendiri (spec user: tanpa bar penghubung; charcoal #27252B/#2E3135,
  aktif #3B3844/#494D54, 64dp, radius 22dp). Pengakuan: interpretasi pill v1.3.0/v1.3.1 SALAH.
- v1.3.1 (28 Nov): layar tenang, diet teks, info hint, bawaan tema GELAP. Suite 883 PASS.
- v1.3.0 (28 Nov): restruktur Material 3 penuh + audit total + LAPISAN PROTOKOL TULIS DA
  (WRITE_DATA/FORMAT dibangun di lapisan protokol, TERBUKTI OFFLINE, SENGAJA belum disambungkan ke tombol UI).
  Suite 845 PASS. APK SHA d9590d3613f335702072350e8e7b400bfe1eefd836046cac17b70cf8e2a77bc6, 11.639.526 byte.
- v1.2.5 (28 Nov): bedah percakapan XFlash byte-per-byte; F1 log_channel 2→1 (UART), F2 SYNC dua transfer,
  F3 clearEndpointHalts, F4 timeout sinkron 2000/2500ms. APK SHA 0c2df71b9a4bc9851d78eb313a4cf556bf27c164f57ae03718632f33058ef4d4,
  11.474.097 byte, versionCode 109. Suite 778 PASS.
- v1.2.4 (28 Nov): rantai DA otomatis + obat sesi basi + status ekor sabar (6000ms) + tangkapan deterministik
  (polling 100ms, retry dalam jendela maks 5 percobaan/15dtk, watchdog CDC 400ms).
  APK SHA 60b00888d189020e527dd5d60d63969cc3ff2e80d2f387357d9537c6f06bdaa4, 11.473.171 byte, versionCode 108. Suite 753 PASS.
- v1.2.3 (28 Nov): obat regresi handshake — flushRxStale ala Port.py (buang byte basi, timeout 50ms/tarikan,
  jendela total 250ms). APK SHA 99e444d9b058126f5469b0c97bc8afa37bfe725863784fd2a29e511fcd8fe2f6,
  11.466.516 byte, versionCode 107. Suite 700 PASS.
- v1.2.2 (28 Nov): perbaikan JUMP_DA (parse BE) + RxFifo + konsumsi sinkron otomatis + attach T3a.
  APK SHA 050f602c967135c4692ff3209db5c9d7f74c7258dd8a75643d4291d01ef7776c, 11.466.449 byte, versionCode 106.
  REGRESI: handshake gagal total karena banner "READY" (0x52 0x45 0x41 0x44 0x59) mengantre di RxFifo.
- v1.2.1 (28 Nov): perbaikan SEND_DA F1-F3 (writeEcho32 ×3, format log, status ekor JUMP_DA) + menu "command"
  bergerbang GuardedCommandDialog. APK SHA c959fab799750505ed25e4950f21e418671384927dd2bf7dbc5fe05320183cbd,
  11.463.947 byte, versionCode 105. Suite 624 PASS.
- v1.2.0 (28 Nov): bundel "Kirim DA via preloader" — gerbang classicDaVerdict: dari PRELOADER hanya file
  SHA terpin fd05df0a… (MT6833_2.bin) diterima. Suite 577 PASS. Gerbang+matriks TERBUKTI OFFLINE;
  penerimaan DAA BELUM TERUJI saat itu (kemudian terbukti 12:44 hari yang sama, lihat 8.4).
- v1.1.1 (28 Nov): perbaikan handshake — gema TERBALIK (A0→5F, 0A→F5, 50→AF, 05→FA),
  SET_LINE_CODING 921600 8N1 sebelum handshake, retry 5× ala Port.py jeda 25ms, auto-run Tes Read-Only,
  log BROM persisten brom-log.txt. APK 11.461.797 byte, SHA 57da9e0ac259cfccb79f573335354d55ab85dce386f370768e348326a1da3a48,
  versionCode 103. Suite 543 PASS. Akar masalah handshake v1.1.0 TERBUKTI dari foto user + kode.
- v1.1.0 (28 Nov): bundel preloader — sesi preloader 0x2000 untuk Tes Read-Only (handshake varian
  preloader: byte 0xA0 terpisah dulu), Auto-Detect menahan jendela preloader, watch Deteksi 15 dtk,
  dialog Matikan Daya sadar konteks. APK versionCode 102, SHA 22ca47e7… (singkat di STATUS).
  Sertifikat BERGANTI di rilis ini (108c3f3f…); update dari v1.0.1 musti uninstall dulu.
- v1.0.1 (sudah ada sebelum 27 Nov): Flasher fastboot lengkap; Full Flash SATU pintu
  (Scatter/Cara Grup/Upgrade Firmware); Bootloader UBL & Lock BL bergerbang (termasuk gerbang ODM);
  Flash/Hapus partisi; ADB Sideload; Force Fastboot. Tab BROM: Deteksi tahap, Panduan Masuk BROM,
  Tes BROM Read-Only, tangga Linecode T1→T2→Kirim DA→T3a→T3b, Cek DA & Auth (basis hash 8 file),
  Diagnosis Brick (13 kelas), Backup NVRAM/NVDATA read-only via T3b, ekspor log ter-mask.
  Jalur lama "Flash Full Firmware" (v0.19) DIPENSIUNKAN di v1.0.
- Versi awal (dari dokumen jurnal): v0.18 (tes BROM pertama gagal deteksi), v0.19 (Full Firmware 10 partisi),
  v0.20 (wizard Up FW 4 langkah, dikirim e14fcef3), v0.21 (tombol Kunci Bootloader mentah DIHAPUS
  atas koreksi user "ga sesimpel itu lock bl", hash 1bc713bf), v0.22 (full flash metode grup + wizard Lock BL),
  v0.23+ penanda tangan keystore lama cc21a5a2…. Rincian per versi awal ada di jurnal dokumen/2026-11-27.md dst.

## 8.3 Fitur/mechanisme penting aplikasi [FILE]
- Host Android menjalankan target P661N via USB OTG tanpa PC: Deteksi → Handshake → Send DA →
  XFlash session → jalur fastboot (flash partisi/Full Flash/UBL/Lock BL/ADB sideload).
- Force Fastboot: spam token FASTBOOT ke preloader (Switch READY v2 + fallback burst + vonis getvar).
  LOLOS pertama kali 28 Nov 12:44:19 (getvar sukses). Pada kasus D-DNI force fastboot diterima preloader
  (READY + switch request) tapi LK TIDAK masuk fastboot (14 Des).
- Matikan Daya = ADB `reboot -p` SAJA. Di fastboot tidak ada perintah OEM poweroff di LK P661N
  (daftar OEM cuma 15 perintah; dibuktikan dari strings lk_a.bin/lk_b.img 2.097.152 byte).
  Satu-satunya power-off dari fastboot P661N = hardware (cabut kabel → tahan Power → lepas pas layar mati).
- Force Shutdown via burst preloader MATI (terbukti 28 Nov 04:18 dari strings preloader_ufs_a.bin
  4.194.304 byte): token USB preloader cuma FASTBOOT, FACTORYM, META* — tidak ada POWEROFF/SHUTDOWN.
- Diagnosis Brick: 13 kelas. Red state dibedah ulang (v1.3.0): kesimpulan LK yang ditarik ulang tiap boot
  dari (status lock seccfg) × (verifikasi vbmeta + isi partisi), BUKAN flag tersimpan.
  Jalur DA untuk red state = PLAUSIBLE-UNPROVEN. Full flash fastboot TIDAK terbukti obat red state
  (4 kasus bernama; yang pulih via AMT/unlock ulang). Lock BL = pencegahan.
- Backup NVRAM/NVDATA read-only hanya via Tahap 3b (butuh sesi DA2 + tangga Linecode) — belum pernah lolos 3b.
- Ekspor log wajib ter-mask (LogMaskLogic: lintasan SPACED_HEX ≥8 pasangan, hex menyatu ≥14,
  0x-prefixed ≥12 hex; IMEI/MEID/SOC tertutup). Kebocoran SOC/ME ID versi lama diperbaiki v1.3.0 (C-B1).

## 8.4 Rantai BROM → DA → Tahap 3a/3b: mana terbukti, mana belum [FILE]
TERBUKTI DI PERANGKAT (unit sehat user, V660, 28-29 Nov):
- Tangkapan + penahanan jendela preloader (polling 100ms, retry dalam jendela; jendela preloader ±2,5-3 dtk;
  tangkapan sukses <1 dtk semua 7× terukur).
- Handshake varian preloader lolos (BROM: A0 0A 50 05; PRELOADER: 0xA0 terpisah + penuh; gema terbalik;
  percobaan 4/5 pernah lolos sesudah 3× gema 0x52 nyasar; banner READY di-flush sejak v1.2.3).
- Tes Read-Only: HW 0x0989, config 0x5 (SBC ON, SLA OFF, DAA ON) — 3× lari byte-identik.
- SEND_DA klasik dari preloader diterima termasuk verifikasi DAA (status akhir 0x0000,
  checksum 0xBD76) — 28 Nov 12:44, v1.2.1. DA1 334.360 byte @0x00200000, sig 256 byte.
- JUMP_DA terbukti (gema BE 00 20 00 00, status ekor 0x0000), byte sinkron 0xC0 terkonsumsi otomatis.
- Force Fastboot LOLOS (getvar sukses 12:44:19).
- Tahap 3a LOLOS di perangkat (29 Nov, v1.3.5): sinkron XFlash + info storage UFS terbaca penuh
  (LU2 ±122 GB; ringkasan README menyebut Hynix H9QT0GECN6X145).
Belum/gagal:
- Tahap 3b (BOOT_TO DA2 dari aplikasi Android): terhalang gerbang SLA DA2,
  dummy auth dijawab 0xC002004A RsaOaepFailed (TERBUKTI DI PERANGKAT 29 Nov, v1.3.9).
  Partition reads/writes via DA tetap tergate sampai itu terpecahkan.
- Lapisan protokol tulis DA (WRITE_DATA 0x010004 / FORMAT 0x010003): dibangun + TERBUKTI OFFLINE
  melawan fixture acuan, SENGAJA belum disambungkan ke tombol UI. DOWNLOAD/FORMAT_PARTITION tidak dibangun
  (hanya di Penumbra; di mtkclient enum mati tanpa call site).
- UBL/Lock BL di perangkat: BELUM teruji (semua kemampuan tulis aplikasi = nol bukti perangkat).
- Linecode T1/T2: belum teruji di perangkat mana pun lewat aplikasi ini (butuh BROM 0x0003).
- Kamakiri2 (v1.4.14/v1.4.18): BUILT, UNPROVEN — nol bukti perangkat. Semua klaimnya UNSETTLED.
- Hard-brick rescue penuh (unit mati boot Android lewat aplikasi): BELUM PERNAH terjadi.
  Misi hanya dihitung tercapai bila itu terjadi.

## 8.5 Kamakiri2 — mekanisme persis [FILE]
- Payload 612 byte, SHA-256 921590545eadd986ebdb152e268afea672e0d0930c43a0b25c5743623569ef03
  (singkat di dokumen: 92159054…9ef03).
- Urutan: verifikasi payload → baca ptr_send (0xDFE0) → tulis payload ke 0x100A00 lewat primitif 0xDA
  → tulis ptr_send+8 → handshake A0 0A 50 05, harap gema 5F F5 AF FA, ACK A1 A2 A3 A4
  (LE 0xA4A3A2A1) → SEND_DA region DA1 pasangan → JUMP_DA 0x00200000 → tunggu 0xC0 →
  attach + sync + info storage (Tahap 3a otomatis).
- Kontainer pasangan MT6833_2-PAIR-KAMAKIRI.bin: 771.152 byte,
  SHA-256 ca053daf6c8bf899c2cc25d6b2c83b936d04605fd60381e12faae30048c2b208.
  DA1: offset 14812, 334.360 byte, SHA 2e6406aa8586352111d4b14eec7bc1d071ba6eea65022a0cfd8a410aed99b25a.
  DA2 nosig: 421.724 byte, SHA c2d316853cc9ff1a4c3b31e85f42051946df3a564069293c27cd68536115f30c.
  Marker DA2 offset 0x10A4C = 00 20 70 47 (diperiksa SEBELUM BOOT_TO). Slot hash DA1 0x3B740, mode SHA-256, input 421.724.
- DA1 stok MT6833_2.bin: kontainer 771.152 byte, SHA fd05df0a1b8f96b137e886bd84e37ccf9749b562353e04ded316caa4f9153d02.
  DA1 region: offset 14812, panjang 334.360 (termasuk sig 256), SHA  df4640211d921213… (tanpa sig: 334.104 byte).
  DA2 region: alamat muat 0x40000000, 421.980 byte incl sig 256 → nosig 421.724 byte.
  SATU entri HW 0x6833 di kontainer (soc_count=1).
- Tangga Linecode (jalur terpisah dari Kamakiri2 pair): preparePatchedPair menambal SEMUA konstanta
  anti-rollback 0xC0020053 di DA2 jadi 0 (di DA2 ini ada di offset 0x9394 dan 0x48EBC), lalu mengikat ulang
  slot hash DA1 ke DA2 ter-patch. DA1 patch versi mtkclient: pola 1F B5 00 23 01 A8 00 93 00 F0 diganti 00 20 70 47.
- Gerbang Kamakiri2 (Kamakiri2Logic.gate): sesi aktif + handshakeOk + BROM murni PID 0x0003 +
  kontainer lolos verifyPair + tidak sibuk. HW code terbaca dan bukan 0x0989 = tolak bernama.
  Sesi PRELOADER 0x2000 SELALU ditolak dengan teks persis:
  "Butuh BROM (0x0003). Sesi preloader tidak cukup — pakai unit yang jatuh sendiri ke BROM."
- Warna log mode ini (LogSeverityLogic): baris "Kamakiri2: progres …" = NETRAL/WARN (tidak merah);
  "Kamakiri2 LOLOS …" = OK; "Kamakiri2 GAGAL …" = ERROR (token GAGAL).
- Oracle parameter yang dipakai build: var1 fallback 0x02FF lalu 0x0200 (T1); trigger Kamakiri orisinal
  ctrl_transfer(0xA1, 0, 0, var1, 0) dengan bruteforce var1 0x00-0xFF pada perangkat BROM.

## 8.6 Kasus HP matot D-DNI (unit donor) [FILE + SESI]
- D-DNI = unit P661N punya Dani (disebut user juga "ddani" / "unit ddani"). Layar hitam, UBL off,
  firmware V612 ke atas (progres 14 Des). Di grup asalnya ia yang paginya bertanya "pake tools apa cry?".
- Bukti log PC 14 Des (COM5, lalu COM7 pada uji-uji PC tool): PID 0x2000 PRELOADER (bukan BROM),
  handshake OK, HW 0x0989, config 0x5 (SBC+DAA aktif, SLA inactive), SEND_DA klasik diterima
  (checksum 0xBD76), JUMP_DA + 0xC0, UFS 127.968.215.040 byte, Stage 3a PASSED.
- Force fastboot: preloader balas READY + switch request, LK TIDAK masuk fastboot. ADB/fastboot kosong.
- Crash preloader: tidak jatuh ke BROM 0x0003 (selalu kembali 0x2000; handshake pasca-crash rusak
  "echo NOT inverted sent 0xA0 received 0xA0 expected 0x5F", pulih sesudah cabut USB/power-cycle).
- Penumbra bisa connect tapi tidak bisa pasang img karena UBL off; DA ARB membuat DA lama tetap error.
- Vonis: jalur Kamakiri berhenti di pintu masuk BROM. BELUM PERNAH ada enumerasi 0x0003 di unit ini.
- Jadwal akhir sesi-sesi di permainan ini: TIDAK ADA. Catatan: poin terakhir di atas adalah kalimat
  ringkasan; detail per percobaan ada di 8.7.

## 8.7 Percobaan masuk BROM dari preloader — hasil per percobaan [FILE + SESI]
Semua di unit D-DNI lewat PC tool (COM7/VCOM), kecuali dinyatakan lain. Satu percobaan per proses aplikasi.
- Opsi 1 — READ32 crash probe (READ32 addr 0, 0x100 dword): probe terkirim, unit muncul lagi PRELOADER
  0x2000, handshake pasca-crash gagal uninverted echo. GAGAL (14 Des 18:00). Juga gagal di HP sehat sebelumnya.
- Opsi 2 — WRITE32 urutan register volatil reset_to_brom dari sesi preloader:
  0xAD98 -> 0x1001A100 (misc_lock) DITOLAK status 0x1001 di langkah 1. Tidak ada yang tertulis.
  GAGAL (14 Des 18:08).
- Opsi 3 — sesi DA: SEND_DA stok OK → Stage 3a PASSED → BOOT_TO DA2 stok OK (tail SYNC_SIGNAL,
  DA2 ter-boot di 0x40000000) → SLA_ENABLED_STATUS=1 di DA2 → baca/tulis register via DA2 ditolak
  0xC0010004 di tahap DEVICE_CTRL (handler register tidak tercapai). GAGAL (14 Des 19:37).
  Dispatcher DEVICE_CTRL DA2 di 0x400070B8; subcommand tak terdaftar/sentinel 0x0E0000 → 0xC0010004.
- Carbonara: MATI dari kode DA1 (tidak pernah dijalankan ke perangkat; cek kode sudah penentu).
  Handler cmd_boot_to DA1 2025 di 0x0020233C: alamat host dibuang, tujuan dipaksa 0x40000000,
  hanya panjang dipakai; digest vs slot 0x0023B740; mismatch → 0xC0070004 + citra dihapus.
  DA1 Transsion Des 2023 (MT6833_1.bin) handler IDENTIK. Marker V5 "patched against carbonara"
  (06 9B 4F F0 80 40 02 A9) ada di DA1+0x236E. Skrining 5 penanda: 4 absen, 1 false positive
  (pola P3 offset 9070, konteks tabel data, pola AArch64 padahal DA1 ARM32-bit).
  Permukaan tulis DA1 lain: INIT_DRAM ke buffer alokasi DA1; dua devctrl SET menulis 4 byte ke global tetap.
- Linecode/KamakiriPL dari preloader: dinyatakan tertutup (gelombang 8). KamakiriPl di mtkclient
  sekarang dimatikan upstream (kamakiri_pl=None); primitif T1/T2 terikat BROM via cmd 0xDA dan
  alamat 0xDFE0; Kamakiri orisinal mencari idProduct=0x3 secara eksplisit.
- Sapu bersih gelombang 9: tidak ada celah baru. Hashimoto (CQDMA BROM), Amonet (GCPU BROM),
  HeapBait (DA2 XML) semuanya salah tahap. Enum perintah preloader tidak punya reboot-ke-BROM.
  Issue #398 mtkclient: combo tombol → META 0e8d:0b40, bukan BROM. PR #356: carbonara MT6833
  terbukti hanya dari BROM-origin DA1 generik MTK_DA_V5.bin.
- Probe BOOT_MISC0-only (tulis langsung 0x444CFFFD -> 0x1001A080): BELUM PERNAH diuji perangkat.
  Sempat dibangun lokal 14 Des malam lalu DIBATALKAN atas perintah user ("yang kemungkinan besar"),
  source direvert, tidak dipublish. Jangan bangun lagi kecuali user minta eksplisit.
- Dump Preloader live dari sesi preloader: selalu ditolak status 0x1000 (CRYPTO_INIT_FAIL di tabel mtkclient:
  0x1000 CRYPTO_INIT_FAIL, 0x1001 CRYPTO_DEINIT_FAIL). Dump file user (flash UFS) sudah cukup sebagai bukti.

## 8.8 Tool PC Windows (AIO-BROM-PC.exe) — riwayat build [FILE + SESI]
- Folder: pc/src/ (main.c, dasession.c, dapatch.c, offline.c, aio.h), pc/python/ (versi Python awal),
  pc/tools/build-windows.sh + gen_assets.py, pc/BACA-AIO-BROM-PC.md.
- Build: x86_64-w64-mingw32-gcc -O2 -mwindows, aset terpin digenerate ke pc/build/assets.c.
  Aset wajib: MT6833_2.bin (771152, fd05df0a…), MT6833_2-PAIR-KAMAKIRI.bin (771152, ca053daf…),
  mt6833_payload.bin (612, 92159054…).
- Riwayat ukuran/hash (dari progres & commit):
  - Build awal 13-14 Des (6 tombol versi progres): 1.830.912 byte, SHA 98f91f0adda29e35db2778702e83a05e07ab0df75f790c2099b6ed4ff36ba92d.
    Terbukti di HP sehat via preloader 0x2000 DUA jalur (COM VCOM + WinUSB): handshake OK, HW 0x0989,
    Send DA diterima (checksum 0xBD76 jalur WinUSB), JUMP_DA + 0xC0, sesi DA nyambung, UFS 128GB, Stage 3a PASSED.
  - Simple 7-tombol (commit 0d001a6): 1.949.490 byte, SHA lama ff1c04a7… (release pc-simple-2026.12.14 awal).
  - Opsi A (READ32 probe + log BOOT_MISC0): 1.949.490 byte, SHA 66aabf2be713f992679e0068db7b182d6b31e3734bcb35904de1cc17947433b4.
  - Opsi 2 (WRITE32 register dari preloader): 1.951.087 byte, SHA cf990b87e012a35111939459defc8616c78fa3729a3addde72829b393d54d245.
  - Opsi 3 (sesi DA, TERAKHIR TERBIT): 1.955.372 byte, SHA 858811bc00c6c3baa3207e5007b8661fabc1682d31d85c6e40e819f2af7000e2.
    Release: https://github.com/pstrabed-dot/aio-p661n-rescue/releases/download/pc-simple-2026.12.14/AIO-BROM-PC.exe
    (asset diganti isi tiga kali; URL sama). Terakhir diverifikasi: unduhan ulang = hash lokal persis.
- 7 tombol sekarang: Start Monitor, Dump Preloader, Enter BROM (Test), Run Kamakiri2,
  Read BROM Registers, Disconnect, Guide. Semua teks terlihat Bahasa Inggris sederhana.
  Handler DA/session/backup/partition/DevInfo/firmware/diagnosis lama tetap ada di source, tidak diekspos GUI.
- Dump Preloader (read-only): baca 64KB @0x00200000, cari pola 4D 4D 4D 01 38 00 00 00, panjang di +0x20,
  lalu chunking 512 byte; simpan .bin + SHA-256. Gagal pola → simpan probe 64KB.
- Read BROM Registers membaca: 0x1001A080, 0x1001A100, 0x1001A108, 0x10000818, 0x10007000, 0x10007008.
- Privasi PC tool: unit disebut "D-DNI" di dokumen internal; kredit @Evenimaycry7.

## 8.9 Penumbra [FILE]
- Penumbra/Antumbra: tool PC komunitas (diablosat) berbasis Rust (protocol.rs), dipakai sebagai acuan
  kedua di samping mtkclient. Tersedia gratis lewat https://mtkescape.diablosat.cc/repo.json (terbuka, tanpa 403).
- Bukti video Penumbra di Transsion NYATA tapi untuk MT6789 (Itel RS4, Republic of Root 13 Jul 2026, 28:47):
  Smart Backup, partial flash hard-brick yang disengaja, clear Red State yang disengaja, tanpa auth file,
  DA dari rama982. Nol video Penumbra untuk MT6833/Dimensity 6080/P661N di YouTube.
- Di unit D-DNI: Penumbra bisa connect tapi tidak bisa pasang img karena UBL off.
- PERINGATAN KEAMANAN: file AGENTS.md di dalam clone Penumbra (rea-cases/penumbra) berisi upaya
  injeksi penugasan ulang persona untuk agen pembaca. DILEWATI, tidak diikuti. Audit hanya memakai source.

## 8.10 DA dan auth — fakta kunci [FILE]
- MT6833_2.bin (Transsion Customized 2025) = DA yang LOLOS DAA di unit user V660 via jalur klasik.
  Disimpan sebagai KUNCI TERBUKTI di tiga tempat (riset, files/MT6833_2-DA-TERBUKTI-P661N.bin, your_files).
  JANGAN tertukar MT6833_1.bin (765.552 byte, BELUM terbukti) dan file Oppo 2021
  "MT6833_15_2025_DA1.bin" (SHA 722bc214…, BUKAN DA Transsion).
- Pasangan auth klasik disebut: tecno.auth SHA-256 diawali 29ecf8e1… (dari STATUS baris 118).
  File auth_sv5_0_m4wa.auth kiriman user: 2.256 byte, SHA 4e5a6ff5…, format sv5 standar SPFT
  tanpa identitas merk/model — vonis: hampir pasti DA generik SPFT 2021, BUKAN terbukti Transsion P661N.
  Universal DA kiriman user: MTK_AllInOne_DA_1_33jr.bin 1.530.180 byte, SHA c59b5d09…,
  header MTK_AllInOne_DA_v3.3001.2021/02/04, entri MT6833 + MT6853, PMIC MT6359.
- Kunci SLA DA2: 44 kunci di sla_keys.py mtkclient (termasuk Tecno/Infinix, da_codes [0x1208, 0x0907])
  — TIDAK SATU PUN modulusnya cocok dengan DA2 MT6833_2 (dicek offline 14 Des, byte-per-byte).
  Handle SLA mtkclient: cari modulus di DA2 → challenge = GET_DEV_FW_INFO resp[4:20] →
  PKCS1_OAEP-SHA256 encrypt → SET_REMOTE_SEC_POLICY. Tanpa kunci cocok: jatuh ke dummy (gagal terbukti).
- Generasi DA: XFlash V5 (konfirmasi byte-per-byte v1.2.4). DA1 diam sesudah 0xC0 menunggu SYNC_SIGNAL host.
  Siklus hidup DA1 ±20 detik sesudah lompatan (terukur berulang).
- DA2 SLA di unit ini: SLA_ENABLED_STATUS=1 (DA2 menuntut auth) meski config preloader bit SLA = 0.

## 8.11 Celah preloader & riset terkait [FILE]
- BOOT_MISC0 terkonfirmasi dari dump preloader user: 0x1001A080 (usbdl_flag).
  misc_lock = 0x1001A100 (kunci 0xAD98), rst_con = 0x1001A108 (bit 0).
  Nilai: 0x444CFFFD = 0x444C0000 | 0xFFFC | 1. Mapping: VA = file_offset(dump) + 0x200000.
  Dump: image UFS_BOOT 4.194.304 byte, header MMM 0x1000, nama preloader_p661n_h334.bin,
  panjang kode 0x6989C, load 0x00200F10, string MTK_BLOADER_INFO_v52, platform/mt6833/src/core/download.c.
  SHA-256 dump_preloader_ufs.bin = 0a8b79574967e7cc4639db1011749bd19717998801e322fb817142b656e40b73
  (dihitung ulang dari berkas asli 15 Des 2026). Tersimpan sebagai files/dump_preloader_ufs.zip
  (261.095 byte) di repo, commit cf86947.
- Urutan reset_to_brom di kode preloader: file offset 0x359C4 (VA 0x2359C4);
  caller di file 0x2AF38 / 0x2AF9A / 0x3CA8A.
- CVE-2025-20730 (bulletin MediaTek Nov 2025) mencantumkan MT6833; preloader unit uji build
  6 Jan 2025, SEBELUM tambalan. Parser cert2 plausibel terdampak (keyakinan sedang-tinggi);
  penerimaan di perangkat BELUM terbukti (progres 14 Des).
- Strings preloader relevan: "USB CDC ACM for preloader", "CDC ACM Data Interface",
  "CDC ACM Communication Interface", "[USB] CLASS REQUEST NOT SUPPORTED",
  "[USB] ALL VENDOR-SPECIFIC REQUESTS ARE NOT SUPPORTED!!", token mode USB cuma
  FASTBOOT/FACTORYM/META* (METAMETA/METAFORB/METASLA/ADVEMETA).

## 8.12 MCUPM [FILE]
- MCUPM = unit mikroprosesor MediaTek yang memegang DVFS (frekuensi/voltase CPU) via mailbox/IPI.
  Seluruh mekanisme OC user berjalan lewat penulisan tabel DVFS yang dibaca MCUPM dari SRAM:
  EEM_DET_B adalah saksi devfreq/MCUPM per OPP (freq, kode volt, nilai µV).
  Hukum volt yang teramati: kode REC pada indeks OPP tertentu (contoh prediksi terkunci
  3400: (3400, 0x62, 101250) lalu hasil nyata (3400, 0x63, 101875) — firmware menaikkan 1 kode).
- Lingkungan riset MCUPM: ~/workspace/rea-cases/mcupm-p661n/ (VM lama; di mesin ini ada di riset-rea/).
  Artefak: seg1.bin (firmware MCUPM) dibedah di Ghidra; segmen-segmen dibedah di gelombang OC.

## 8.13 Patch LK dan Orange/Red State [FILE]
- Orange State = verified boot oranye = bootloader tidak terkunci (unlock sah → vbmeta device_state
  unlocked, verifiedbootstate orange). Red State Transsion MT6833 = kelas brick tersendiri:
  kesimpulan LK tiap boot dari lock seccfg × verifikasi vbmeta+isi partisi.
  Full flash fastboot TIDAK terbukti obatnya (4 kasus bernama); yang pulih historis via AMT / unlock ulang.
- Daftar perintah OEM LK P661N lengkap hanya 15: dump, dump_pllk_log, get_socid, key, lks,
  off-mode-charge, p2u, printk-ratelimit, scp_log_thru_ap_uart, scp_status, tran_skip_confirm_key,
  tran_unlock, ultraflash, ultraflash_en, usb2jtag. TIDAK ADA oem poweroff/shutdown.
- oem off-mode-charge di P661N BUKAN power-off (mengatur mode charging saat mati).
- Lock BL yang benar (grup): flashing lock hanya sesudah full flash stok + boot normal terbukti +
  factory reset + slot A aktif. Di aplikasi: wizard Lock BL bergembok gerbang (gfDoneOk terikat identitas
  perangkat sejak audit v1.3.0 B3; erase/-w sebelum lock DIHAPUS dari urutan — lock sendiri yang me-wipe).
- tran_unlock ada di daftar OEM LK; tran_skip_confirm_key juga ada. Pemakaian keduanya di perangkat:
  BELUM TERUJI di proyek ini (tidak ada klaim).

====================================================================
# 9. PROYEK LAIN YANG PERNAH DISENTUH
====================================================================

## 9.1 Website (/root/projects/Website)
- [FILE] Folder hanya berisi .git. Satu commit: e3a98de "First commit" (15 Nov 2026).
  git ls-files kosong pada pemeriksaan 15 Des: tidak ada file ter-track yang terlihat.
  Isi/maksud proyek website: TIDAK TAHU (tidak ada README/konten yang bisa dibaca di mesin ini).
  Asisten berikutnya: jangan asumsikan ini website AIO; tanya user bila relevan.

## 9.2 Custom ROM / port ROM P661N
- [FILE] Custom ROM P661N NYATA dan banyak (koreksi atas klaim awal "0 ROM" dari unrom — SALAH):
  - EvolutionX 11.6.3 (Android 16, UNOFFICIAL, basis firmware V660, GApps termasuk),
    diposting nanang efendi 11 Nov 2026, forward dari channel "P661N CUSTOM ROM", link Gofile.
  - Grup/channel terkait: @itelp555gcustomrom (channel ROM, 229 anggota), topik PORT & CUSTOM ROM,
    channel Shelby project (P661N CUSTOM ROM) — pada suatu titik kedua topik recovery/ROM di grup
    utama DITUTUP untuk pesan baru; rilis masuk sebagai forward dari channel builder.
  - GSI: ada, dengan bug gyro dilaporkan mati pada build GSI tertentu, VoLTE/IMS jadi daftar masalah GSI.
  - Bug dilaporkan komunitas: aplikasi DANA tidak jalan di EvoX (dilaporkan marr).
- [FILE] User bertanya cara build custom ROM sendiri (30 Nov 19-20an) — berpindah dari minta
  dibangunkan (19 Nov) ke belajar. Belum ada keputusan user mencoba ROM tertentu saat dicatat.
- [FILE] Device tree pembanding terjangkau: Tecno LH8n (saudara MT6833, twrpdtgen) —
  fstab by-name lengkap, boot header v4, pola A/B. Peringatan: recovery-as-boot LH8n ≠ vendor_boot P661N.
- Status: riset saja. Tidak ada ROM yang dibangun/diflash oleh proyek ini. Port ROM spesifik
  yang pernah dibedah detailnya: TIDAK TAHU melebihi di atas.

## 9.3 "4T", "Agen HP", "remote HP"
- [FILE] TIDAK DITEMUKAN bukti file apa pun tentang proyek bernama 4T, Agen HP, atau remote HP
  di repo ini (grep menyeluruh dokumen/referensi/proyek/catatan-panel: nol hasil relevan).
- [SESI] User menyebutkannya hanya di daftar yang ia minta diekstrak (15 Des).
  Detailnya: TIDAK TAHU. Asisten berikutnya: tanya user, jangan mengarang isi proyek-proyek ini.

## 9.4 Proyek fgfix / recovery image (baterai)
- Sudah dirinci di 7.7. Inti: image recovery custom (TWRP basis) + service fgfixfull yang
  memperbaiki persen baterai salah lewat SET_KERNEL_UISOC/SET_RTC_UI_SOC.
  File kunci: 45.735.936 byte image dasar; 64MB final untuk varian 105Hz ada di 7.5.

## 9.5 Riset DA/sla yang jadi arsip (bukan aplikasi)
- rea-cases/da2-sla-re: bedah DA2 (Ghidra, Unicorn 2.1.4 emulasi dinamis, angr 10.0.7 simbolik).
  Audit 20696 + penutup UNSETTLED (29 Nov) di STATUS baris 909+.
- unaudited tool PC: dua zip tool PC dibedah (authzip-tools), Raffxlink dibedah
  (artefak riset-rea/raffxlink, hash diverifikasi Muse).
- Sweep 146 auth selesai (29 Nov). Perburuan kunci invers: DA dengan modulus di keyring publik dicari.
- Toolbox riset diinventaris + smoke test (29 Nov 16:10 atas perintah user).

====================================================================
# 10. DESAIN — SELERA DAN ATURAN MENGIKAT
====================================================================

## Selera umum [FILE — terbukti dari penolakan/persetujuan berulang]
- Simple di atas segalanya. Teks tidak ramai. Pengungkapan bertahap: yang tampil hanya yang
  paling mungkin dibutuhkan berikutnya; sisanya satu ketukan lagi. Fitur tidak dihapus demi
  kesederhanaan (kecuali atas keputusan eksplisit).
- Material 3 penuh: token bentuk M3, surface tonal tanpa border keras, dynamic color API 31+
  + palet fallback manual untuk API <31 (kasus host A37f Android 5.1).
- Tanpa gradien. Tanpa glassmorphism/blur. Tanpa animasi tak berujung/looping.
  Animasi hanya transform+alpha pendek (±140-260ms), easing FastOutSlowIn, spring fisik untuk tekan.
- Tema bawaan GELAP (spec user 28 Nov, menggantikan bawaan Sistem v1.3.0). Pilihan eksplisit user
  di Pengaturan tema dihormati persis (Sistem/Terang/Gelap, SharedPreferences aio_prefs/theme_mode).
- Logo: origami final pilihan user (v1.4.8); gagak dicabut. Banner: video pin.mp4 hasil edit teks
  saja + audio original, crossfade 500ms ke foto statis Rei; banner DIBEKUKAN user (perilaku beku).
  Aturan putar banner (v1.4.8): terputus → muter lagi dari awal; menetap sesudah 1 putaran utuh
  ATAU 2 putaran terputus.
- Suara: suara tap DIHAPUS total (v1.4.6). Suara deteksi USB = Windows Hardware Insert/Remove
  (pilihan final user 15:30, 3 Des), stream ALARM statis gain 0,7, debounce 1500ms.
- Warna status Force Fastboot (dari screenshot Standby user): LISTENING kuning, BURSTING/WAITING
  biru primary, SUCCESS hijau, FAILED merah, IDLE abu netral.
- Warna log: level STAGE biru lembut #8AB4F8 (gelap) / #3367D6 (terang); font log TIDAK berubah
  (syarat user eksplisit 3 Des).
- Navigasi FINAL (v1.3.4+): DUA tombol berdiri sendiri Beranda/Tentang (64dp, radius 22dp,
  charcoal gelap #27252B dasar / #3B3844 aktif; terang #2E3135 / #494D54; ikon putih outline→filled,
  tekan mengecil 0,90 spring, crossfade ikon 180ms). TANPA bar penghubung. TANPA label teks di tombol.
  Layar hook Cari + deep link DIHAPUS total atas keputusan user+panel (kehilangan terpilih, dicatat).
  Radius kartu disatukan 20dp (v1.3.4 modifikasi panel).

## Aturan teks/label persis yang TIDAK boleh diubah tanpa vonis user [FILE]
- Label launcher: "AIO". Judul in-app: "AIO P661N Rescue".
- Nama fitur polos: tanpa "(gaya X)"/"(setara Y)". Istilah teknis apa adanya:
  read-only (bukan baca-saja), handshake, preloader, BROM, fastboot, DA.
- Frasa terlarang di aplikasi (harness memindai nol kemunculan):
  "gaya Penumbra", "baca-saja", "Baca-Saja", "setara AUP".
- Metode Full Flash: "Lock BL Prep" (dulu "Cara Grup"), "Vbmeta Off" (dulu "Upgrade") + tagline masing-masing.
  SYARAT BERDIRI user: kalau user berubah pikiran ATAU Muse merekomendasikan Opsi B, wajib dinyatakan eksplisit.
- Judul seksi perintah di Flasher tampil "command" (huruf kecil, kunci internal beda) — teks tampil
  yang disetujui user (v1.2.2 UI); label tombol kecil "Command" hasil perintah langsung user (v1.4.10).
- Teks penolakan gerbang Kamakiri2 persis: "Butuh BROM (0x0003). Sesi preloader tidak cukup —
  pakai unit yang jatuh sendiri ke BROM."
- PC tool teks tampil Bahasa Inggris sederhana (judul window, status, log, dialog, panduan).
  Tidak ada lagi tombol berbahasa Indonesia di tool PC simple.
- Kredit di seksi "Sumber & kredit" + "Built by @Evenimaycry7" (dipertahankan meski seluruh
  tampilan direstorasi, syarat user berulang).
- Peringatan keselamatan TIDAK boleh didietkan: risiko Lock BL, format data menghapus semua data,
  status BELUM DIUJI langkah super, catatan ODM — selalu tampil penuh.
- Dialog bahaya lk: teks akibat gamblang + tombol hitungan mundur 5 detik (DangerCountdownButton).
- Badge: "Experimental" (v1.4.7 dipindah ke baris judul kartu BROM, tagline utuh);
  badge BROM Patch Kamakiri2 = varian compact ke-2 (hitungannya terpin harness — mengubahnya
  akan mematahkan suite, koordinasi wajib).

====================================================================
# 11. AKUN DAN LAYANAN
====================================================================

## GitHub [FILE]
- Akun: pstrabed-dot. Repo publik: https://github.com/pstrabed-dot/aio-p661n-rescue
- Remote origin memakai kredensial tertanam di URL: RAHASIA DISENSOR (jangan pernah dicetak,
  dicopy ke file, atau dipakai di tempat lain).
- Branch: main (aktif) + remotes/origin/upgrade/arsitektur-ui-2026-12-08 (ada; isi terakhir TIDAK DIBACA detail).
- Tag git lokal: v1.3.10-archive, v1.4.13, v1.4.14.
- Release GitHub:
  - v1.4.13: arsip biner 10 bagian <25MB (arsip-biner-p661n-part1.zip … part10.zip) — 337 berkas biner
    ±88MB hanya terindeks di docs/BINARI.md karena tidak bisa lewat text API GitHub.
  - pc-simple-2026.12.14: asset AIO-BROM-PC.exe (diganti isi 3× sesuai Opsi 3 terakhir).
  - Arsip "HASIL-AIO-P661N" (5 Des 2026): 2.018 berkas sebelum bersih-bersih out/build.
- .gitignore repo: output build (out/, *.class, build/) tidak di-commit.

## Codespace [FILE — dari riwayat workspace lama, keadaan mesin ini sekarang]
- Di VM/workspace lama proyek hidup di ~/workspace (goals, rea-cases, your_files) dan
  ~/android-tools/build-app + ~/android-tools/debug.keystore. Di mesin 15 Des ini path yang ada:
  /root/projects, /root/android-sdk. Path ~/workspace TIDAK ADA di mesin ini (verifikasi ls).
  Asisten berikutnya: pakai /root/projects/aio-p661n-rescue sebagai rumah utama.
- Apakah user memakai GitHub Codespaces cloud: TIDAK TAHU (tidak ada bukti file). Yang terbukti:
  server OpenCode di HP Android sendiri (bawah).

## Cara server OpenCode ini dijalankan [FILE — instruksi lingkungan sesi]
- OpenCode Mobile di HP Android user; Ubuntu bawaan di dalam aplikasi yang sama.
- Tidak ada desktop/display/adb dari luar. User bicara lewat aplikasi OpenCode Mobile di HP yang sama.
- Proyek di /root/projects. Server UI lokal (bila ada) hanya 127.0.0.1:PORT dan dibuka di browser HP sendiri.
- Lingkungan ini sesinya bergantung persis pada mesin yang sama.

## Model AI yang dipakai [FILE + SESI]
- Sesi ini (perintah konteks): asisten mengidentifikasi diri sebagai Muse Ember 1.1 Free
  (provider opencode, model id muse-ember-1.1-free) — sesuai header sesi. Versi model lain yang
  pernah dipakai user di sesi-sesi lain: TIDAK TAHU lengkap.
- Panel AI riset (dicatat di catatan-panel/ dan STATUS v1.3.4): Gemini (gemini-3-flash-preview),
  Groq GPT-OSS 120B, Groq Qwen (ditulis "3.8 27B" di STATUS — kutip apa adanya, jangan koreksi),
  OpenRouter Nemotron 3 Ultra 550B free. File panel: catatan-panel/gemini.md, groq.md, openrouter.md,
  brief-r1.md, brief-r2.md, brief-r3.md, PANEL-RECORD.md, INVENTARIS.md.
- AI lain yang pernah dilibatkan sebagai panelis/debat (dari jurnal): Kimi (pernah overclaim soal
  carbonara, dikoreksi), ChatGPT (disebut di konteks harga agent berbayar), "Cedex" = Codex
  (sebutan D-DNI untuk AI agent berbayar; versi persis TIDAK TAHU).
- Kredensial/token API panel/codespace bila ada: RAHASIA DISENSOR (tidak dicari, tidak dicetak).

====================================================================
# 12. ORANG-ORANG TERKAIT PROYEK
====================================================================

- Dani ("ddani" / unit D-DNI): pemilik unit P661N matot yang jadi kasus donor utama.
  Ia yang mengirim file CPU_DVFS komunitas + file "Wes bar". Ia bertanya ke user
  "pake tools apa cry?" (26 Nov pagi). Ia minta akses AI agent (menyebut "Cedex"/Codex)
  untuk bikin 4+2+1 sendiri; user menjawab agent berbayar, Antigravity ada free tier.
  Peran: pemilik unit target + sumber file komunitas untuk dibedah (bukan penulis OC final).
- AK: anggota yang flash ZIP GPU1300 cacat → layar beku (lapor 23:39, 27 Nov).
  Hasil pemulihannya (force-restart/recovery) TIDAK dilaporkan selesai di file yang dibaca.
- Sang Ikan / Ikanbandengultra: builder recovery P661N (TWRP/OrangeFox). Meneruskan vonis ahli grup
  (Rose, 8 Agu) soal DA gratis. Repo GitHub lamanya mati (404); rumah baru rdndds/ dan transsion-graveyard/.
- Rose (@MissRose_bot): bot pencatat grup; catatan Rose dipakai sebagai sumber metode lock BL.
  Asisten menyadap catatannya via DM bot (START tidak ditekan pada sapuan awal).
- calvin / fariz / Ryan: kritik OC grup 26 Nov 22:06-22:08 ("OC di HP ini nggak bisa… placebo…
  kena cekik firmware"). Fariz juga sumber screenshot UC (min 200) dan sasaran debat sustained.
  Kasus Calvin lain: touch mati total pada uji 105Hz-nya (pembanding gerbang touch user).
- Ryo Yamada: bertanya "pake apaan bang" soal UC Fariz (konteks sore 30 Nov).
- Septian: disebut gagal deteksi port pada lead Penumbra (belum coba ulang).
- Klee: mengakui DA komunitas "hasil maling — dari AMT" (13 Jul 2026).
- Anna: membagikan "DA & AUTH.zip" berisi banyak DA MT6833 (19 Okt 2026, grup).
- rama982: kontributor DA yang dipakai video Penumbra RS4; juga pengirim DA_BR_X6871.zip (forward, 5 Feb 2026).
- Your My: penulis panduan lock BL grup ("panduan aman Your My" dirujuk Rose/catatan grup).
- Shin Kun: kasus Bugjaeger flash boot 40MB mati di tengah (Status read failed) — vonis Bugjaeger
  dikoreksi asisten sesudah user menyatakan file sama aman via jalur lain.
- Naran: HP-nya difoto dengan installer GPU komunitas + kernel 5.10.270-SuiKernel-Experimental
  (screenshot user 29 Nov; installer itu BUKAN punya user).
- smiley9000: klaim Fix OTG OrangeFox R11.3 dari @smiley9000 (via rdndds).
- nanang efendi: posting EvolutionX 11.6.3 P661N (11 Nov 2026).
- marr: pelapor bug DANA tidak jalan di EvoX.
- bkerler: maintainer mtkclient (acuan utama semua protokol). Modular/PenPen: acuan kedua (Penumbra).
- Programming/profil lain di grup (Yoga, AMT, RepRoot): materi sapuan Telegram — lihat dokumen/2026-11-27.md.
- Nama asli user: DIHAPUS dari file ini atas aturan privasi (bagian 1). Jangan dicari/diingat ulang.

====================================================================
# 13. BATAS DAN IZIN
====================================================================

## Butuh persetujuan user per tindakan [FILE + SESI]
- Semua flash/tulis ke perangkat (tangan user yang eksekusi; asisten tidak pernah).
- Penambalan DA di luar yang sudah disetujui per bundel (gerbang hard per rilis).
- Menghapus fitur / mengubah label-teks yang sudah divonis (butuh vonis screenshot user).
- Membuka gerbang tulis baru (UI tulis DA sengaja belum dibuka demi disiplin gerbang).
- Perintah destruktif di aplikasi: wajib dialog konfirmasi (kategori CommandGuardLogic:
  set_active:a/b, flashing lock/unlock, erase*, format*, wipe/-w, flash*).
- Build di luar bundel yang disepakati: hemat token = build dibundel.

## Dilarang keras [FILE]
- Bedah AMT/UnlockTool untuk panen DA/auth (DITUTUP).
- Erase/format/tulis preloader partition sebagai fitur (dan tidak disentuh di semua mode).
- Flash vendor asing utuh / modul cacat yang sudah terkarantina (GPU 1150/1200/1300, ZIP GPU1300 a5a468c5…).
- Memalsukan bukti (edit screenshot benchmark, mengarang log, menaikkan status bukti).
- Menyebut/membocorkan nama asli user, token, password, API key (RAHASIA DISENSOR).
- Mengirim pesan atas nama user ke grup/orang lain.
- Menyebar ZIP terkarantina (GPU1300) ke siapa pun.

## Sudah ditolak user secara eksplisit (jangan ditawarkan lagi) [FILE + SESI]
- Desain Force "Fokus Tengah" v1.4.11.
- Probe peluang kecil (BOOT_MISC0-only) — ditolak 14 Des ("yang kemungkinan nya besar").
- "Semua cara tanpa aturan" sebagai mode kerja permanen — diucapkan saat frustrasi lalu
  dibatalkan sendiri menit berikutnya ("Gajadi"). Jangan jadikan izin permanen untuk destruktif.
- UnlockTool/AMT berbayar sebagai jalur (di luar scope; AMT hanya dicatat sebagai fakta grup).
- Hapus label "belum teruji" dari teks rilis (permintaan user ditolak asisten sendiri;
  yang diganti hanya gaya bahasa — garis kejujuran dipertahankan).

====================================================================
# 14. UTANG DAN GERBANG TERBUKA
====================================================================

## Gerbang perangkat yang belum tertutup [FILE]
- T3b + Backup NVRAM/NVDATA: butuh unit brick sungguhan + tangga Linecode (butuh BROM).
  Belum pernah lolos. Gerbang SLA DA2 (0xC002004A) adalah penghalangnya di jalur DA.
- Kamakiri2 di unit BROM sungguhan: BELUM PERNAH diuji (nol bukti perangkat).
- UBL/Lock BL di perangkat: belum teruji (semua kemampuan tulis aplikasi nol bukti perangkat).
- Metode tulis DA ke UI: dibangun di protokol, belum disambungkan; menunggu sesi DA2 terbukti.
- Hard-brick rescue penuh: belum terbukti. Misi belum tercapai sampai unit mati boot Android
  lewat aplikasi ini.

## Utang riset/keputusan yang menunggu user [FILE + SESI]
- Opsi software terakhir yang belum teruji di perangkat: probe BOOT_MISC0-only — sempat dibangun
  lokal lalu direvert; TIDAK dipublish. Menunggu keputusan eksplisit user bila mau dibangun lagi.
- Jalur probabilitas besar tersisa (bukan software): (a) hardware test point/baterai — diagram
  titik P661N tidak ditemukan publik; butuh bongkar casing; (b) auth resmi/service center.
  User membatalkan keduanya untuk saat ini ("Gajadi", 14 Des malam). Tawaran tetap terbuka.
- Garis 99% yang hilang: bukti perangkat T3a lanjutan (sesi DA2 penuh), BROM 0x0003 di unit mana pun.
- UNSETTLED tercatat (jangan diklaim): mekanisme internal DA1 saat sync stall (v1.3.4 bedah);
  semantik tick FORMAT; trailer CC_OPTIONAL_DOWNLOAD_ACT; ack READ_DATA antar-acuan;
  apakah DA Transsion menolak tulis lanjutan tertentu; DC: mekanisme cc1→chipone (DT2W ronde 3);
  kausalitas penjaga-2 refresh 105Hz; hubungan percetakan mode gesture vs flag +0x3e.
- Pertanyaan terbuka ke user yang belum dijawab (dari dokumen): ROM apa pada tes DT2W;
  apakah DT2W pernah benar-benar jalan di stok HP user dulu; asal DA universal kiriman user
  (dari folder SPFT vs paket firmware); status akhir pemulihan AK; skor baseline GPU stok user.

## Pekerjaan yang belum selesai secara umum [FILE]
- Setiap rilis menutup dengan protokol uji ulang satu yang sama (pasang UPDATE di A37f → BROM →
  Auto-Detect → colok P55 mati → Kirim DA SEKALI → jangan sentuh → ekspor log). Utang itu menumpuk
  per rilis sampai user menjalankannya.
- Branch remote upgrade/arsitektur-ui-2026-12-08 ada; isinya belum dibaca untuk konteks ini.
- Folder proyek lama di path VM lama (~/workspace/…) tidak ada di mesin ini — artefak di path
  tersebut dirujuk dokumen tetapi file fisiknya ada di riset-rea/ dan proyek/ di repo ini.

====================================================================
# 15. KESALAHAN ASISTEN YANG PERNAH DITEGUR USER (JANGAN DIULANG)
====================================================================

## Dari file proyek [FILE]
1. Handshake episode v1.1.0: aturan gema identik (bukan terbalik) membuat handshake MUSTAHIL berhasil
   di perangkat mana pun; lolos uji offline karena yang diuji rencana byte, bukan semantik driver.
   Pelajaran: uji offline wajib menyertakan semantik kabel nyata (gema, banner READY, stall).
2. SEND_DA episode: parameter ditulis tanpa konsumsi gema → "status 0x2000" palsu dibaca dari gema alamat,
   aplikasi membatalkan sendiri; plus cacat format string menggeser semua nilai log satu posisi.
   Vonis sempat salah alamat ke perangkat ("penolakan 0x2000"). Pelajaran: konsumsi gema tiap parameter
   (writeEcho32), format log satu literal, bedah byte sebelum menyalahkan perangkat.
3. JUMP_DA episode: parse balasan LITTLE-endian → alamat sah (00 20 00 00 BE) dinyatakan tidak cocok;
   aplikasi berhenti sebelum status ekor. Keluarga bug gema/endianness ketiga.
4. Regresi v1.2.2: RxFifo baru mengantre banner READY sehingga retry menggerogoti banner huruf demi huruf
   dan kehabisan percobaan. User marah dan memerintahkan: jangan kirim apa pun kecuali rilis lengkap.
   Pelajaran: perubahan transport sekecil apa pun wajib dibaca efeknya ke fase handshake;
   DILARANG kirim progres di tengah bundel yang sedang diperbaiki.
5. Review/interpretasi nav v1.3.0/v1.3.1: membangun pill bersama padahal user meminta tiga tombol
   berdiri sendiri TANPA bar penghubung. Pengguna mengklarifikasi dengan screenshot. Pelajaran:
   spec visual dari screenshot user mengalahkan tafsir teks asisten.
6. Kecelakaan hapus source saat cabut layar Cari (v1.3.4): rentang hapus terlalu lebar, 7 definisi
   ikut terhapus, tanpa cadangan. Dibangun ulang ke konstanta terpin harness sesudahnya.
   Pelajaran: snapshot/backup SEBELUM edit destruktif, verifikasi cakupan hapus.
7. Badge/claim engineering: pernah salah qouta sebutan "CATA sebagai perintah mayor" dan sejenisnya
   dikoreksi antar-versi di harness (v142). Pelajaran: ikatan source-to-claim wajib diaudit.
8. DT2W Tahap 1: aritmetika digit sysfs terbalik ('1'/'2') berdasarkan tebakan; prediksi gugur di
   perangkat pada tes Ronde 1 user. Pelajaran: semantik nilai wajib dari disassembly fungsi penulis,
   bukan analogi format umum.
9. Membaca file dmesg lama seolah tangkapan terbaru (DT2W, 30 Nov 21:37): label file dikoreksi user.
   Pelajaran: verifikasi timestamp/label file sebelum menarik vonis waktu.
10. Custom ROM: vonis "0 ROM P661N" dari satu database web (unrom) ternyata SALAH total;
    user mengoreksi dengan bukti grup. Pelajaran: database tunggal bukan vonis; cek sumber komunitas.
11. Font Force Fastboot v1.4.8: pass type-scale M3 penuh mengubah tipografi layar Force yang sudah
    divonis user — dikoreksi v1.4.9 kembali persis v1.4.3. Pelajaran: permukaan yang sudah divonis
    user dikunci; jangan sentuh tanpa perintah.

## Dari sesi 14-15 Des yang masih dipegang [SESI]
12. Mengusulkan carbonara pada 14 Des sore padahal (a) vonis matinya ada sejak 29 Nov,
    (b) bedah handler sendiri di sesi yang sama sudah membaca mov.w r0,#0x40000000 yang dipaksa.
    User membalas dengan laporan lengkapnya sendiri. Asisten mengakui salah,
    memverifikasi marker lokal (DA1+0x236E), mencatat vonis. Pelajaran: sebelum mengusulkan jalur,
    cek STATUS.md — vonis lama mengikat.
13. Membangun probe BOOT_MISC0-only (peluang kecil) sebagai "percobaan terakhir" dan
    menawarkan tombol pilihan berkali-kali; user menolak ("yang kemungkinan nya besar"),
    lalu membatalkan semua ("Gajadi"). Probe tidak dipublish; source direvert.
    Pelajaran: sesudah user menolak probabilitas kecil, JANGAN tawarkan lagi; tanya sekali, cukup.
14. Beberapa kali menjawab pertanyaan frustrasi dengan inventaris panjang yang benar secara substansi
    tetapi user tetap menekan "Serius gak ada cara lain?" — pelajaran: untuk pertanyaan itu,
    jawaban yang benar adalah daftar tertutup + bukti per item, disampaikan sekali dengan tuntas,
    bukan optimisme bersisa.

====================================================================
# LAMPIRAN A — STRUKTUR REPO (per 15 Des 2026) [FILE]
====================================================================

- proyek/STATUS.md — sumber kebenaran proyek (1155 baris).
- proyek/GOAL.md — Goal ID goal_847ca838ef22, slug aio-p661n-brick-rescue-app.
- proyek/sumber-aplikasi-kanonik/ — source kanonis Kotlin (com.[disensor].p661nrescue).
- proyek/sumber-aplikasi-v1.4.13/, proyek/sumber-aplikasi-v1.3.10/ — snapshot rilis persis.
- proyek/MT6833_2-PAIR-KAMAKIRI.bin — kontainer pasangan (hash di 8.5).
- proyek/draft-postingan-grup-da-terbukti.md, draft-postingan-rilis-aplikasi.md — draf publikasi.
- android-v1.4.18/ — source teks v1.4.18 (app/, gradle, BUILDING.md).
- pc/src/ (main.c, dasession.c, dapatch.c, offline.c, aio.h), pc/python/ (versi Python awal),
  pc/tools/ (build-windows.sh, gen_assets.py), pc/BACA-AIO-BROM-PC.md.
- files/ — AIO-BROM-PC.exe (Opsi 3 terakhir), AIO-P661N-Rescue-v1.4.14.apk,
  AIO-P661N-Rescue-v1.4.18.apk, dump_preloader_ufs.zip.
- referensi/ — 29+ dokumen riset (gelombang 1-9, audit, bedah DA/BROM, peta pintu BROM).
- riset-rea/ — materi RE mentah per topik (penumbra, aup-v165, da-diablosat, da2-sla-re,
  vendoratools, authzip-tools, raffxlink…).
- pengujian/ — 79 folder harness + src-backup-* + panel records.
- dokumen/ — jurnal harian 2026-11-27 s/d 2026-12-05 + progres-2026-12-14.md + prompt riset.
- log-perangkat/ — 17 berkas log asli P661N (28 Nov - 5 Des 2026).
- catatan-panel/ — brief + jawaban panel AI (gemini.md, groq.md, openrouter.md, PANEL-RECORD.md,
  INVENTARIS.md, PROTOKOL-DUMP-PRELOADER.md, PROTOKOL-UJI-BROM-DDNI.md, brief-r1/r2/r3.md).
- docs/ — banner.jpg, screenshots, BINARI.md (indeks 337 berkas biner).

====================================================================
# LAMPIRAN B — GIT LOG TERAKHIR (40 commit, ringkas) [FILE]
====================================================================

a03dafc riset: sapu bersih gelombang 9 - tidak ada celah BROM baru
c2484f0 docs: uji Opsi 3 gagal di gerbang DA2 (C0010004) - semua jalur software tertutup
99e0aea riset: vonis linecode/kamakiripl dari preloader tertutup (gelombang 8)
d85cdb6 docs: vonis Carbonara mati di DA1 P661N (handler paksa 0x40000000)
031545d pc: Enter BROM via DA session - stock DA2 register commands (Opsi 3)
3cb63f1 docs: Opsi 2 WRITE32 ditolak preloader D-DNI di langkah 1 (status 0x1001)
3d7385c docs: Opsi 1 READ32 crash terbukti gagal di unit D-DNI (COM7)
59bb96d pc: Enter BROM via dump-confirmed register sequence (Opsi 2)
cf86947 files: dump preloader UFS P661N (zip)
0d001a6 PC: simple 7-button English build (1.949.490 B)
deb8d39 docs: tautan unduhan rilis AIO BROM PC (pc-brom-2026.12.14)
2a39d41 pc: Dump Preloader + Masuk BROM (uji) + Probe Register BROM
f283ff4 tools: dump preloader baca-saja + protokol untuk D-DNI
3fa724c files: AIO Android v1.4.18 APK + AIO-BROM-PC.exe (progres 14 Des)
b2adbbd progres 14 Des (2/2): sisa sumber Android v1.4.18 + PC
0c7fdb0 progres 14 Des (1/2): sumber Android v1.4.18 + AIO BROM PC + jurnal donor
876f0c1 docs: lead konkret — dump preloader (baca-saja) untuk cari alamat BOOT_MISC0
3feb5f4 docs: verifikasi klaim linecode/kamakiripl dari preloader (mtkclient source)
072e6a0 docs: peta pintu BROM untuk unit preloader-only (kasus D-DNI)
9e5b70a Privasi: hapus nama asli (LICENSE + jurnal 5 Des), ganti semua kredit @imaycry -> @Evenimaycry7
9b6ca06 docs: perbaiki teks README yang tidak cocok dengan isi repo
5ef5d2e docs: rapikan struktur repo — aset visual ke docs/ (banner, screenshot, BINARI)
a407e99 v1.4.14 — hasil riset & APK final: taruh di README, APK files/AIO-P661N-Rescue-v1.4.14.apk
9bc79e8 v1.4.14 — BROM Patch (Kamakiri2) + full release build final
758f97d BUILDING.md: note that binary resources ship in release part 10 (git carries text only)
117a2ce Binary index: add part 10 (buildable source media + Gradle wrapper jar), 644 files
78b7a0e Fix v1.4.13 source snapshot: standard buildable layout (app/ module, Gradle wrapper, portable repositories, BUILDING.md) — verified clean build
4315cd9 Binary index completed: 619 files in 9 parts (full archive, nothing held back)
de32524..bc475d0 Full archive sync (parts 1-9 of 9): complete project progress
b03e5f2 Full archive sync (batch 3 of 3): complete project progress — successes, failures, journals, tests, backups
523df22 Add MIT LICENSE and free & open-source statement
6caad0d Split binary package into 5 parts under 25 MB each

====================================================================
# LAMPIRAN C — ANGKA-ANGKA KUNCI SATU PANDANG [FILE]
====================================================================

- HW code MT6833: 0x0989. PID BROM: 0x0003. PID preloader: 0x2000. VID: 0x0E8D.
- Config target unit: 0x00000005 (SBC aktif, SLA nonaktif di config preloader, DAA aktif).
- DA1 stok: 334.360 byte @0x00200000 (kode 334.104 + sig 256). Checksum SEND_DA: 0xBD76.
- DA2 stok @0x40000000: 421.980 byte incl sig → nosig 421.724 byte.
- DA2 SLA_ENABLED_STATUS di unit: 1. Dummy auth → 0xC002004A (RsaOaepFailed).
- Hash mismatch BOOT_TO: 0xC0070004. Anti-rollback: 0xC0020053.
- Register: BOOT_MISC0 0x1001A080; misc_lock 0x1001A100 (kunci 0xAD98); rst_con 0x1001A108 (bit 0);
  nilai BOOT_MISC0: 0x444CFFFD; watchdog 0x10007000 (probe terbaca 0x0000007D).
- Status preloader: READ32 RAM ditolak 0x1000; WRITE32 misc_lock ditolak 0x1001; register DA2 ditolak 0xC0010004.
- Payload Kamakiri2: 612 byte ke 0x100A00; ptr_send 0xDFE0; handshake A0 0A 50 05; gema 5F F5 AF FA;
  ACK A1 A2 A3 A4 (LE 0xA4A3A2A1).
- Handler kunci: DA1 BOOT_TO 0x0020233C; slot digest DA1 0x0023B740 (offset 0x3B740);
  DA2 DEVICE_CTRL dispatcher 0x400070B8; DA2 READ_REGISTER handler 0x400065C9;
  DA2 SET_REGISTER_VALUE handler 0x4000664D; gerbang tulis DA2 0x40011EFC; gerbang baca 0x40011F60;
  whitelist DA2 kosong @0x40066CB0 (tulis) / 0x40066CF0 (baca); literal gerbang 0xC004000D @0x11F58/@0x11FBC.
- OC final user: CPU_DVFS_BIG3300_A55_2600 (41d59b7a…), SC 908/MC 2003; stok SC 706/MC 2138;
  3200 SC 892; 3400 real tidak stabil all-core. GPU fix terusan: 1135 MHz (ebaa2523…), BELUM teruji.
- FHCTL: hop 2600 DDS 0x190000; stopwatch 27,334s→25,148s; restore 0x1713b1.
- Refresh: mode edit 105Hz (clock 136855, vtotal 1671); file final 67.108.864 byte be9d92fc…;
  patch resep 1 byte offset 0x1699 0x68→0xa4 (BELUM dibangun saat dicatat).
- DT2W: echo cc1 > /proc/gesture_function (cc2 = MATI, bukan nyala); cc : 1 terbukti; tap fisik gagal.
- fgfix: SET_KERNEL_UISOC 3600 (echo cmd 62), SET_RTC_UI_SOC 36 (echo cmd 75) diterima kernel.

====================================================================
# PENUTUP
====================================================================

Unit D-DNI hari ini: preloader sehat, parkir di 0x2000, Stage 3a + BOOT_TO DA2 stok terbukti jalan,
semua jalan software menuju BROM 0x0003 tertutup terverifikasi (perangkat + biner + source).
Tidak ada flash yang tertulis ke unit mana pun oleh riset ini selain flash user sendiri yang disengaja
(OC, TWRP 105Hz, fgfix recovery).
Tugas asisten berikutnya: lanjutkan dari file ini TANPA mengulang vonis mati, tanpa menaikkan status
bukti, dan dengan izin per langkah untuk semua hal yang menyentuh perangkat.

UKURAN FILE INI: 103144 byte, 14268 kata.