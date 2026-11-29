# DA-DIABLOSAT — Arsip DA dump AMT di archive.diablosat.cc

Tanggal riset: 27 Nov 2026 (WIB). Sifat: baca-saja. Status akhir: **BLOKIR AKSES — daftar isi arsip TIDAK berhasil diperoleh; tidak ada berkas yang diunduh.** Laporan ini sengaja hanya memuat yang benar-benar terverifikasi, dan memisahkan dengan tegas antara fakta, rujukan pihak ketiga, dan yang belum bisa dipastikan.

## 1. Hasil percobaan akses (fakta, dari tool)

| Percobaan | Hasil persis |
|---|---|
| `browser.open` → `https://archive.diablosat.cc/firmwares/amt-dumps/` | Gagal di sisi fetcher: "The request was refused or the site could not be reached" (upstream_fetch_failed, tanpa status HTTP dari sumber). |
| `browser.open` → `https://archive.diablosat.cc/firmwares/amt-dumps/Infinix_Tool_DA/` | **HTTP 403 — access denied** (upstream_access_rejected). Situs menolak akses dari jalur fetcher ini. |

Sesudah penolakan 403 itu, jalur alternatif (curl dari VM) **tidak dipakai**: penolakan akses tidak boleh diakali lewat tool/endpoint lain. Akibatnya:

- Daftar direktori `amt-dumps/` dan subfoldernya (Infinix_Tool_DA, Tecno/Itel/Transsion bila ada) **tidak terverifikasi dari sisi kami**.
- Keberadaan berkas DA **MT6833** di arsip ini **tidak terkonfirmasi maupun terbantahkan**.
- Tidak ada berkas auth (.auth) Transsion, dan tidak ada folder dump Itel/P661N/RS4, yang bisa dicatat — karena memang tidak ada daftar isi yang berhasil dibaca.
- Tidak ada unduhan DA untuk inspeksi statis (langkah 2 tugas tidak terlaksana karena prasyaratnya — daftar isi — tidak didapat).

## 2. Yang terverifikasi dari sumber independen

1. **Pola URL dan folder itu nyata.** Contoh yang diberikan penugas terverifikasi formatnya: `https://archive.diablosat.cc/firmwares/amt-dumps/Infinix_Tool_DA/MT6789_3.bin` (DA MT6789 dari dump tool Infinix/AMT).
2. **Rujukan independen kedua ke folder yang sama.** Hasil pencarian web menemukan kutipan issue GitHub proyek Penumbra (konteks Tecno Pova 4) yang menautkan berkas lain dari folder yang sama: `https://archive.diablosat.cc/firmwares/amt-dumps/Infinix_Tool_DA/MT6789_0.bin`, dengan komentar pengutip bahwa DA itu pun tidak bekerja untuk kasusnya dan bahwa "Pova 4 hanya menerima DA yang sangat lama". Ini menguatkan dua hal: (a) folder `Infinix_Tool_DA` memang berisi seri berkas `MT6789_<n>.bin` dari dump AMT; (b) bahkan di ekosistem Tecno/Infinix sendiri, kecocokan DA bersifat per-perangkat dan sensitif versi — bukan "satu DA per chipset pasti jalan".
3. **Konteks Penumbra umum.** Halaman Fidetec tentang Penumbra (fidetec.com/penumbra-mediatek) menyatakan Penumbra dapat mem-bypass auth pada beberapa perangkat MTK V6 bermerek Infinix/Tecno/Itel/Motorola, dan bahwa sebagian model memerlukan berkas DA termodifikasi yang beredar di GitHub. Pernyataan ini generik per-merek, **bukan** klaim khusus P661N, dan tidak menyebut archive.diablosat.cc.

## 3. Basis pembanding lokal (siap pakai bila suatu saat DA dari arsip ini didapat)

Koleksi DA MT6833 yang sudah kita miliki (`references/da-auth-zip/`, hasil bedah zip DA gelombang 2) — semua generik/2021, tidak ada yang khusus Itel:

| Berkas | Ukuran (byte) | SHA-256 |
|---|---|---|
| MT6833_DA1.bin | 330.088 | 8a276acefb99ca79961851b24d9a984586bd231fd5f80c09655b89b50deaa61d |
| MT6833_DA1 (1).bin | 335.944 | dc4460e4636acc3ac2c551a237e75ccd5178f050c38cfcefb8b2cdf8858750f7 |
| MT6833_DA1 (2).bin | 338.104 | dd1c29086ade21bd31c35728c613291da76d402bde73919489c550b117a4f022 |
| MT6833_2025_DA1.bin | 335.824 | 0f9bda3b66df63b1ebc1696830435f70a0fb96e3af5c73f442c769906313aa72 |
| MT6833_15_2025_DA1.bin | 337.208 | 722bc21475bca1a6794ae0a703808d148b457768ee1258ca3532a758408b61b9 |
| MT6833_Preloader_DA1.bin | 333.080 | 3b49555700eeeb39e62a8d643c6a47dfdc3e31981dfc2264044a2c7ec93e5263 |
| MT6833_DA2.bin | 411.004 | 9a3a1588676587c71423e989bd539029c1436adc2b9c4b781a0df7b34fd377dd |
| MT6833_DA2 (1).bin | 410.108 | c3a3eb7c2a7cf542979f3ae2394cd02cc82545083ec6b74963acb86fd33666d1 |
| MT6833_2025_DA2.bin | 419.964 | a218b7fdc2d808e2638ab8bd3de12292fa8d1acc1d25d25bee44998159792f6a |
| MT6833_15_2025_DA2.bin | 410.108 | c1591cdedb858c9640d64f27935254a521bc8eb9eecbc071676018994b0392c6 |
| MT6833_Preloader_DA2.bin | 410.108 | c1591cdedb858c9640d64f27935254a521bc8eb9eecbc071676018994b0392c6 (identik dgn 15_2025_DA2) |
| MT6833_DA_File/MTK_AllInOne_DA.bin | (di subfolder) | c59b5d096ffc5465ab092ca58574836a126dd0dc23444c104c102f5871be6f28 |
| MT6833_DA_File/auth_sv5.auth | (di subfolder) | 4e5a6ff51d131ab7cf1020751633b77d964110179fcba8b1f36703b5618356e6 |

Catatan: penamaan berkas dump AMT di arsip diablosat mengikuti pola `MT<chipset>_<indeks>.bin` (contoh MT6789_0/3.bin) — pola yang berbeda dari penamaan koleksi lokal kita, jadi perbandingan kelak harus berbasis hash + header GFH + string build, bukan nama.

## 4. Jawaban konteks (hati-hati, sesuai bukti)

Klaim grup Republic of Root: Tecno Pova 5 Pro (MT6833) WORK di Penumbra dengan "DA Mt6833" dari arsip ini, sedangkan Itel P55 5G dinyatakan tidak bisa dan butuh auth.

- Yang bisa kami katakan sekarang: **arsip ini terbukti (dari dua rujukan independen) menjadi sumber DA dump AMT seri MT6789 untuk perangkat Tecno/Infinix**, dan masuk akal secara pola bahwa seri serupa untuk chipset lain — termasuk MT6833 — disimpan dengan pola nama yang sama. Namun **keberadaan, jumlah, ukuran, dan tanggal berkas MT6833 di arsip ini belum terverifikasi oleh kami** karena akses ditolak 403.
- Seandainya pun DA MT6833 dari arsip ini kelak teridentifikasi dan terunduh, kesimpulan yang sah berhenti di: "DA MT6833 hasil dump AMT beredar dan dapat diperoleh". Itu **tidak** mengubah vonis P661N: perbedaan Pova 5 Pro vs P55 5G bukan pada ketersediaan berkas DA, melainkan pada konfigurasi keamanan sisi perangkat (SLA/DAA pada BROM P661N dan kebijakan auth Transsion untuk lini Itel). DA yang sama yang lolos di Pova 5 Pro tetap dapat tertahan di gerbang SLA/DAA P661N — persis seperti pola yang sudah kita buktikan pada mtkclient gelombang sebelumnya (error DAA_SIG_VERIFY_FAILED 0x7024 / anti-rollback 0xc0020053 pada target MT6833 ber-DAA aktif).
- Jadi: temuan arsip ini (bila kelak terkonfirmasi) menutup celah "tidak ada DA MT6833 yang beredar", tetapi **tidak** membuka gerbang P661N. Gerbang penentunya tetap uji perangkat (Uji BROM Baca-Saja v0.26) yang membaca konfigurasi SBC/SLA/DAA unit nyata.

## 5. Batas & sisa

- **Batas keras:** archive.diablosat.cc menolak akses (HTTP 403) dari jalur fetcher yang tersedia bagi agen ini; pengakalan lewat jalur lain tidak dilakukan. Untuk menuntaskan tugas ini dibutuhkan jalur akses lain yang sah — misalnya browser live user (sesi yang bisa melewati perlindungan situs itu) atau unduhan manual oleh user atas satu URL persis, yang kemudian kami bedah secara statis di VM.
- Yang belum tergali karena batas itu: daftar lengkap DA per chipset di arsip; ada/tidaknya MT6833_*.bin; ada/tidaknya berkas .auth Transsion; ada/tidaknya folder dump Itel/P661N/RS4.
