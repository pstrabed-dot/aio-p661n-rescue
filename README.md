![Banner](Banner%20Rei%20%E2%80%94%20versi%20sempurna%203344%C3%971882.jpg)

# AIO P661N Rescue

![Versi](https://img.shields.io/badge/versi-v1.3.10-212121?style=flat-square) ![Platform](https://img.shields.io/badge/platform-Android-212121?style=flat-square) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-212121?style=flat-square) ![Perangkat](https://img.shields.io/badge/perangkat-itel%20P55%205G%20%28P661N%29-212121?style=flat-square) ![SoC](https://img.shields.io/badge/SoC-MediaTek%20MT6833-212121?style=flat-square)

AIO P661N Rescue adalah aplikasi Android untuk mendiagnosis dan membantu pemulihan itel P55 5G (P661N) berbasis MediaTek MT6833. Ponsel Android kedua berperan sebagai host dan berkomunikasi dengan perangkat sasaran melalui USB OTG. Proyek ini mencakup jalur USB MediaTek/BROM, Download Agent (DA), Fastboot, ADB, diagnosis kondisi perangkat, serta antarmuka Material 3.

> **Status penting:** rilis terakhir adalah v1.3.10. Proyek berstatus diparkir, bukan selesai. README ini membedakan fitur yang ada di kode, pengujian offline, dan kemampuan yang benar-benar pernah dibuktikan pada perangkat. Catatan status terperinci ada di [`proyek/STATUS.md`](proyek/STATUS.md); tujuan proyek ada di [`proyek/GOAL.md`](proyek/GOAL.md).

## Ringkasan kemampuan dan bukti

Aplikasi memiliki jalur deteksi USB MediaTek, pembacaan identitas dan konfigurasi keamanan, pengiriman DA klasik, sesi XFlash, pembacaan informasi storage, utilitas Fastboot, ADB sideload, diagnosis brick, dan wizard tertentu. Keberadaan tombol atau kode bukan bukti bahwa semua operasi berhasil pada P661N.

Istilah bukti dipakai secara ketat: **terbukti pada perangkat** berarti ada hasil uji fisik/log yang mendukung klaim; **lulus offline** berarti logika atau format lulus harness/emulasi tanpa membuktikan perilaku perangkat; **belum terbukti** berarti tidak ada bukti perangkat yang cukup. Ketiga kategori ini tidak saling menggantikan.

Yang terverifikasi pada perangkat mencakup pembacaan informasi identitas/keamanan, pengiriman DA klasik dan lompatan ke DA pada unit uji Transsion yang sesuai, sinkronisasi sesi DA1 serta pembacaan informasi storage, Force Fastboot, dan pemakaian jalur aplikasi untuk transfer/flash Fastboot. Log yang dianalisis mencatat transfer image TWRP daemonfix sebesar 64 MiB melalui Fastboot. Bukti ini tidak berarti semua wizard UBL/Lock BL, sideload, backup, atau alur pemulihan brick telah diuji tuntas.

Uji v1.3.10 menjalankan **1.348 pemeriksaan offline, semuanya lulus**. Pemeriksaan tersebut menguji logika dan fixture, bukan seluruh perilaku pada perangkat fisik. Probe tabel partisi DA1 dijalankan **11 kali dalam dua sesi perangkat**; semua percobaan dijawab `UNSUPPORTED_COMMAND`. Karena itu, pembacaan tabel partisi melalui DA1 tidak didukung pada sesi yang diuji.

## BROM: tahap awal MediaTek

**BROM** adalah kode awal yang berada di dalam SoC MediaTek dan berjalan sebelum preloader, Android, maupun antarmuka Fastboot. Pada kondisi tertentu, SoC dapat mengekspos antarmuka USB BROM. Antarmuka preloader yang muncul sesaat bukan hal yang sama dengan BROM: perbedaan tahap dan jendela koneksi ini penting saat mendiagnosis mengapa sebuah perangkat terdeteksi atau tidak.

Pada alur klasik, aplikasi melakukan handshake, membaca identitas SoC serta konfigurasi keamanan, lalu—jika target dan berkas DA cocok—mengirim Download Agent. DA dimuat ke memori sementara perangkat dan dijalankan. **Mengirim dan menjalankan DA bukan tindakan menulis flash dengan sendirinya.** Penulisan baru mungkin terjadi melalui perintah lanjutan yang didukung dan secara eksplisit dijalankan.

BROM dan DA memiliki gerbang keamanan yang berbeda. Istilah yang terlihat pada proyek ini mencakup SBC (*Secure Boot Check*, pemeriksaan boot aman), SLA (*Serial Link Authentication*, autentikasi tautan serial), dan DAA (*Download Agent Authentication*). Nilai konfigurasi `0x05` pernah terbaca pada unit yang diteliti dan ditafsirkan sebagai SBC aktif, SLA BROM nonaktif, serta DAA aktif. Itu adalah hasil pengamatan pada unit tersebut, bukan jaminan konfigurasi setiap P661N.

Rilis v1.3.10 menggunakan jalur SEND_DA klasik. Dukungan Kamakiri2/Linecode tidak disertakan sebagai mode aplikasi di rilis ini. Tidak ada dasar untuk menyebut v1.3.10 sebagai alat pemulihan hardbrick penuh.

## Download Agent dan XFlash

**Download Agent (DA)** adalah program layanan sementara yang dikirim ke perangkat dan dijalankan di memori. Dalam proyek ini, sesi XFlash menggunakan DA untuk berkomunikasi dengan storage. Tahap DA1 yang telah terbukti pada perangkat dapat menyinkronkan sesi dan membaca informasi storage, termasuk kapasitas, unit logis, dan identitas storage.

Operasi DA lanjutan menghadapi gerbang keamanan di tahap DA2. Pada unit yang diuji, verifikasi SLA kriptografis berbasis RSA-OAEP gagal dengan status `0xC002004A` (`RsaOaepFailed`). Ini bukti bahwa operasi otorisasi DA2 tidak dapat disimpulkan hanya dari keberhasilan mengirim DA1. Percobaan membaca tabel partisi dari DA1 juga ditolak perangkat dengan `0xC0010003` (`UNSUPPORTED_COMMAND`) sebanyak 11 kali.

Lapisan protokol tulis DA ada dalam kode, tetapi tidak disambungkan ke tombol UI. Sesi DA2 dan operasi tulis penuh belum terbukti berhasil pada perangkat fisik. Karena itu, AIO tidak boleh dipahami sebagai flasher DA universal, dan ketiadaan tombol tulis adalah batas yang disengaja, bukan klaim bahwa operasi tulis sudah berfungsi.

## Fastboot, ADB, dan diagnosis

**Fastboot** adalah antarmuka bootloader terpisah dari BROM dan dari sesi DA/XFlash. AIO menyediakan operasi Fastboot untuk membaca informasi perangkat dan mengirim operasi image/partisi tertentu. Sebagian pemakaian Fastboot melalui aplikasi telah tercatat pada perangkat. Status bukti untuk tiap wizard atau partisi tetap harus diperiksa di [`proyek/STATUS.md`](proyek/STATUS.md); jangan menganggap seluruh operasi aman atau teruji hanya karena muncul di UI.

Aplikasi juga memuat Force Fastboot, ADB sideload, diagnosis beberapa kelas brick, dan fitur pencatatan. Fitur diagnosis memberi klasifikasi serta arahan berdasarkan bukti yang dihimpun; diagnosis bukan jaminan bahwa perangkat dapat dipulihkan. Ekspor log memasker pengenal sensitif yang dikenali aplikasi, tetapi pengguna tetap sebaiknya memeriksa berkas sebelum membagikannya.

## Kamakiri dan Kamakiri2: temuan riset

Kamakiri dan Kamakiri2 adalah keluarga riset eksploit Boot ROM MediaTek yang dibahas dalam sumber publik [Kamakiri][1] dan [mtkclient][2]. Driver [Kamakiri2 pada mtkclient][3] menjadi salah satu bahan analisis. Secara konseptual, teknik-teknik ini memanfaatkan kelemahan jalur komunikasi BROM agar payload memperoleh primitif akses memori yang tidak tersedia lewat protokol normal. Catatan proyek membedakan Kamakiri klasik—yang memanfaatkan masalah penanganan indeks/pointer pada jalur sertifikat—dari Kamakiri2/Linecode, yang memakai permukaan permintaan kontrol USB CDC. Pada analisis payload MT6833, mekanismenya bukan menemukan kunci privat; payload mengubah buffer konfigurasi yang dibaca pemeriksaan keamanan BROM. Uraian ini menjelaskan kelas mekanismenya saja, bukan urutan operasi untuk melewati autentikasi.

Analisis sumber publik menemukan dukungan payload yang menargetkan keluarga MT6833. Pemeriksaan dinamis offline dengan Unicorn juga memperlihatkan perilaku payload terhadap lingkungan BROM yang dimodelkan. Di lingkungan emulasi itu, payload melakukan substitusi buffer keamanan dan mengembalikan kendali ke command handler yang disimulasikan. ROM BROM MT6833 yang asli dan transport USB Android tidak dijalankan dalam model tersebut, sehingga hasil emulasi **bukan** bukti bahwa rantai berhasil pada P661N.

Audit mtkclient juga membedakan helper patch yang hanya didefinisikan dari jalur XFlash yang benar-benar dipanggil. Artinya, nama fungsi atau pesan log tentang patch DA saja tidak membuktikan bahwa alur itu dijalankan.

Audit juga menyimpulkan bahwa pola patch generik XFlash tidak otomatis menyelesaikan gerbang SLA spesifik pada DA yang diteliti. Pemeriksaan DA khusus dan keberhasilan pada perangkat merupakan pertanyaan terpisah.

Riset memeriksa pasangan DA yang konsisten secara internal. Kesesuaian pengikatan hash, parsing kontainer, ekstraksi region, dan logika produksi aplikasi lolos pemeriksaan offline, termasuk harness pasangan DA **22/22**. Emulasi DA2 menunjukkan bahwa ketika fungsi verifikasi dimodelkan sebagai sukses, cabang registrasi perintah terlindungi berjalan; DA2 stok, sebaliknya, mencapai batas akselerator kriptografi hardware yang tidak tersedia di emulator. Nilai status kegagalan stok yang dilaporkan aplikasi berasal dari uji perangkat terpisah, bukan dikarang dari emulasi.

Batas terpentingnya: pasangan yang diperiksa **belum diuji pada perangkat**, tidak menjadi fitur v1.3.10, dan hasil emulasi tidak membuktikan keberhasilan rantai. Catatan proyek menyatakan pembuktian perangkat memerlukan unit donor yang memang sudah berada di BROM; tidak ada unit semacam itu untuk pengujian. Log publik dari perangkat MT6833 lain hanya menjadi pembanding terbatas—perbedaan OEM, konfigurasi, DA, versi tool, dan kestabilan USB membuatnya tidak dapat menggantikan uji pada P661N.

AIO v1.3.10 tidak mengintegrasikan mode hardbrick Kamakiri2. Catatan proyek mencatat pasangan DA terpatch sebagai artefak riset offline; pasangan tersebut belum divalidasi pada perangkat dan bukan bagian dari rilis aplikasi yang terbukti siap digunakan. README ini tidak memuat blueprint operasional atau langkah menjalankan rantai, prompt serah-terima untuk membangun bypass, instruksi memanen kunci privat SLA dari AMT/UnlockTool, atau perintah destruktif seperti crash preloader. Bagian ini merangkum kesimpulan teknis dan batas buktinya, bukan panduan untuk melewati autentikasi.

## Rilis terakhir

| Item | Nilai |
|---|---|
| Versi | **v1.3.10** (`versionCode` 120) |
| APK | Ada di [arsip biner ZIP v1.3.10](https://github.com/pstrabed-dot/aio-p661n-rescue/releases/download/v1.3.10-archive/arsip-biner-p661n.zip) (40 MB); ekstrak `proyek/AIO-P661N-Rescue-v1.3.10.apk` dari ZIP, 1.826.226 byte |
| SHA-256 APK | `c3a4d6b823d372e2db5436165eec5ea1d2569c1c3a56d13f2555c4ee219ac739` |
| SHA-256 sertifikat | `108c3f3fb84e3f78ff7a1c548355a09cc2e18160259ddf6553cd83c302d68af4` |

## Tangkapan layar

| Layar | Gelap | Terang |
|---|---|---|
| Beranda | <img src="Screenshot_20261130-072556_AIO%20P661N.png" alt="Beranda — gelap" width="250"> | <img src="Screenshot_20261130-072629_AIO%20P661N.png" alt="Beranda — terang" width="250"> |
| Flasher | <img src="Screenshot_20261130-072719_AIO%20P661N.png" alt="Flasher — gelap" width="250"> | <img src="Screenshot_20261130-072726_AIO%20P661N.png" alt="Flasher — terang" width="250"> |
| Tentang | <img src="Screenshot_20261130-072612_AIO%20P661N.png" alt="Tentang — gelap" width="250"> | <img src="Screenshot_20261130-072633_AIO%20P661N.png" alt="Tentang — terang" width="250"> |

## Struktur repository

- [`proyek/`](proyek/) memuat tujuan, status, APK rilis, berkas terkait proyek, serta source aplikasi kanonik.
- [`proyek/sumber-aplikasi-kanonik/`](proyek/sumber-aplikasi-kanonik/) adalah source Kotlin aplikasi. `MainActivity.kt` dan `ui/` mengatur antarmuka; `usb/` memuat logika BROM, DA/XFlash, Fastboot, ADB, diagnosis, dan pemrosesan image.
- [`proyek/sumber-aplikasi-v1.3.10/`](proyek/sumber-aplikasi-v1.3.10/) adalah snapshot source yang cocok dengan rilis v1.3.10.
- [`pengujian/`](pengujian/) berisi harness offline, hasil uji per versi, serta uji pasangan DA.
- [`riset-rea/`](riset-rea/) dan [`referensi/`](referensi/) menyimpan analisis reverse-engineering, catatan protokol, pembanding sumber publik, serta batas bukti.
- [`dokumen/`](dokumen/) berisi jurnal proyek; [`log-perangkat/`](log-perangkat/) menyimpan log uji; [`catatan-panel/`](catatan-panel/) berisi catatan panel dan inventaris UI.

## Source dan berkas biner

Aplikasi memakai Kotlin 2.0.20, Jetpack Compose/Material 3, Android Gradle Plugin 8.5.2, dan Android USB Host API. Package aplikasi adalah `com.khajat.p661nrescue`.

Repository mengarsipkan sejumlah DA, berkas autentikasi, APK pihak ketiga, gambar, dan bahan riset. Berkas tersebut bukan otomatis karya proyek atau bebas redistribusi; hak dan lisensinya dapat berbeda-beda. Periksa ketentuan masing-masing sumber sebelum membagikan atau menggunakan kembali berkas. Sebagian berkas biner besar hanya tercatat di [`BINARI.md`](BINARI.md) dan arsip rilis [`v1.3.10-archive`](https://github.com/pstrabed-dot/aio-p661n-rescue/releases/tag/v1.3.10-archive).

## Referensi

[1]: https://github.com/R0rt1z2/kamakiri "Repositori Kamakiri"
[2]: https://github.com/bkerler/mtkclient "Repositori mtkclient"
[3]: https://github.com/bkerler/mtkclient/blob/main/mtkclient/Library/Exploit/kamakiri2.py "Implementasi Kamakiri2 di mtkclient"

---

Dibuat dan dirawat oleh **@imaycry** — komunitas itel P55 5G.
BROM dan DA memiliki gerbang keamanan yang berbeda. Istilah yang terlihat pada proyek ini mencakup SBC (*Secure Boot Check*, pemeriksaan boot aman), SLA (*Serial Link Authentication*, autentikasi tautan serial), dan DAA (*Download Agent Authentication*). Nilai konfigurasi `0x05` pernah terbaca pada unit yang diteliti dan ditafsirkan sebagai SBC aktif, SLA BROM nonaktif, serta DAA aktif. Itu adalah hasil pengamatan pada unit tersebut, bukan jaminan konfigurasi setiap P661N.
