# Inventaris String v0.29 — Perombakan Bahasa UI

Dibuat SEBELUM edit (27 Nov 2026). Nomor baris = sumber v0.28.
Aturan user: (1) nama fitur polos tanpa embel kredit/gaya; kredit pindah ke satu
seksi "Sumber & kredit" di Home. (2) Istilah teknis tidak diterjemahkan paksa
("read-only", bukan "baca-saja"); kalimat penjelas Bahasa Indonesia gaya
komunitas: pendek, langsung, buang kata formulir. (3) Makna label kejujuran,
angka, kode status 0x…, nama partisi, perintah fastboot, hash TIDAK berubah.

## A. Ganti nama fitur (sistematis, semua kemunculan di string UI + komentar)

| Lama | Baru | Kemunculan |
|---|---|---|
| Uji BROM Baca-Saja (gaya Penumbra) | Tes BROM Read-Only | MainActivity:4500 |
| Uji BROM Baca-Saja | Tes BROM Read-Only | 16x (MainActivity, BromReadOnlyLogic, BrickDiagnosisLogic) |
| Uji BROM (sisa, mis. log "Uji BROM: …") | Tes BROM | 4x MainActivity |
| uji baca-saja / Baca-Saja / baca-saja | tes read-only / Read-Only / read-only | 27x |
| Full Flash Scatter (setara AUP) | Full Flash Scatter | MainActivity:3116, ScatterLogic:4 |
| Full Flash FW (Metode Grup) | Full Flash (Cara Grup) | MainActivity:2186,2220,2289,2988,3105,3901; GroupMethodLogic |
| Full Flash Metode Grup | Full Flash (Cara Grup) | MainActivity:2192 |
| Lock BL (Metode Grup) | Lock BL | MainActivity:2669,2678,2691,3336 |
| Metode Grup (sisa: log, gerbang, sesi) | Cara Grup | 38x |
| metode grup | cara grup | 13x |
| Inspektur DA/Auth | Cek DA & Auth | MainActivity:4444,4452,4607; DaInspectorLogic:4 |
| Inspektur: gagal membaca berkas | Gagal membaca file | MainActivity:4425 |
| Inspektur SHA-256: | SHA-256: | MainActivity:4445 |
| Inspektur basis dikenal: | Basis dikenal: | MainActivity:4447,4449 |
| Inspektur vonis: | Vonis: | MainActivity:4451 |
| Pilih Berkas untuk Diinspeksi / Inspeksi Berkas Lain | Pilih File / Pilih File Lain | MainActivity:4618 |
| Diagnosis Kelas Brick | Diagnosis Brick | MainActivity:4771, BrickDiagnosisLogic:4,162 |
| Mode Siaga | Auto-Detect BROM | MainActivity:4350,4481,4489; BromReadOnlyLogic:79,119,129 |
| Siaga aktif: … (kalimat standby BROM) | Auto-Detect aktif: … | MainActivity:4489 |

## B. Istilah teknis & kata benda (sistematis)

| Lama | Baru | Catatan |
|---|---|---|
| berkas / Berkas | file / File | 73x; "berkasnya" → "file-nya" |
| citra / Citra | image / Image | 9x (image DA) |
| padanan fastboot -w | = fastboot -w | konteks tanda kurung disesuaikan per kalimat |
| BELUM TERUJI DI PERANGKAT | BELUM PERNAH DIUJI DI HP | label status, makna sama kuat |
| belum teruji di perangkat | belum pernah diuji di HP | kalimat prose (kecuali substring terkunci tes, lihat E) |
| Seluruh paket terkirim | Semua paket terkirim | AdbClient:450 |
| Menunggu vonis perangkat | Menunggu hasil dari perangkat | AdbClient:450 |
| vonis asal-usul / divonis (DaInspector) | hasil asal-usul / divonis → dinilai | DaInspectorLogic:269,288 (disesuaikan per kalimat) |
| sakelar (scatter) | opsi | MainActivity:3118 |
| mengurai header (Cek DA) | membaca header | MainActivity:4609 |

## C. Tulis ulang kalimat kaku (manual, per lokasi)

### MainActivity.kt
- :2888 Up FW desc → "Naik versi firmware (mis. V124 → V612) pakai cara grup P661N (metode TWRP): vbmeta disable → flash firmware → flash super → format data. Folder firmware-nya sama dengan Flash Full Firmware."
- :2990 Full Flash (Cara Grup) desc (paragraf panjang) → dipecah lebih pendek, isi sama: dua slot, 7 inti + odm/odm_dlkm, userdata, dua super, erase penutup, vbmeta stok apa adanya, preloader tidak di-flash.
- :3118 Scatter desc → buang "(setara AUP)…pawflash" dari label; prose: "Daftar partisi dibaca dari file SCATTER di paket firmware ini (MT6833_Android_scatter.txt) — pola yang sama seperti AUP di PC: susun rencana dari scatter (dry-run), tampilkan utuh, baru jalankan. Partisi berslot di-flash ke KEDUA slot; scatter Global (kalau ada) jadi tahap kedua, seperti pola dua-scatter grup. Preloader TERKUNCI dilewati — tidak ada opsi untuk mengaktifkannya."
- :3134 → "Folder ini tidak punya file scatter yang terbaca di root-nya — fitur ini tidak bisa dipakai untuk folder ini. Full Flash (Cara Grup) di atas tetap bisa."
- :3216 → buang "meniru allow_incomplete_slots=false pawflash": "PAKET TIDAK LENGKAP — file tahap root hilang: …. Rencana DITOLAK (catatan grup: flash SEMUA; paket tak lengkap berisiko bootloop)."
- :3297 → "Cara dari catatan Rose, grup P661N. Status di bawah dibaca langsung dari HP (getvar) — bukan tebakan aplikasi."
- :3318 UBL syarat → kalimat dipecah, isi sama.
- :3338 Lock BL warning → isi & kekuatan peringatan sama, kalimat lebih pendek.
- :3359 gerbang 2 → "LULUS (Full Flash (Cara Grup) selesai sukses di sesi ini, termasuk odm + odm_dlkm)".
- :3368 CATATAN ODM → isi sama, kalimat dipecah lebih pendek.
- :3377/:3379 pernyataan user → isi sama (pernyataan dicatat, tidak diverifikasi), bahasa lebih natural.
- :3447 urutan eksekusi Lock BL → "Urutan eksekusi: erase userdata + metadata (= fastboot -w, catatan Rose) → flashing lock → kamu tekan Volume Up di HP target. Sesudah lock, HP wipe & reboot ke setup awal; tanda sukses menurut grup: tidak ada Orange State / Red State."
- :4155 peringatan sesi terputus → "PERINGATAN: JANGAN ulangi flash secara buta. Cek dulu kondisi HP target (sudah sampai langkah mana), baru putuskan mulai ulang dari awal atau lanjut manual. Aplikasi TIDAK melanjutkan sesi ini otomatis."
- :4489 standby BROM → "Auto-Detect aktif: colok HP target yang mati sambil coba metode di Panduan Masuk BROM (pertama Vol Down saja, lalu Vol Up+Down) — aplikasi menyambung sendiri begitu BROM muncul, tanpa perlu pencet tombol."
- :4502/:4503 Tes BROM desc → "Baca identitas & konfigurasi keamanan langsung dari BROM: HW code, bit SBC/SLA/DAA, SOC ID, ME ID — lalu berhenti. Tidak kirim DA, tidak menjawab tantangan auth."
- :4609/:4610 Cek DA desc → "Pilih file DA (.bin) atau auth (.auth) — aplikasi membaca header & string di dalamnya, lalu menentukan jenisnya dari isi file. File tidak dikirim ke HP mana pun dari seksi ini."
- :4651 basis dikenal → "Basis dikenal: file ini tidak ada di basis hash dikenal aplikasi (basisnya kecil — cuma file yang sudah dibedah riset). Ini BUKAN vonis buruk; nilai file-nya dari hasil parse di bawah."
- :4742 Panduan Masuk BROM intro → "Cara mencapai BROM murni (0x0003) di P661N, diurutkan dari yang paling berpeluang menurut Riset Gelombang 5. Tidak ada metode di sini yang dijamin berhasil — status buktinya tertulis di tiap metode."
- :4776 Diagnosis Brick intro → "Pilih gejala yang paling dekat dengan kondisi HP target. Hasilnya: kelas brick, penyebab paling mungkin, dan jalan keluar yang TERBUKTI — termasuk pengakuan jujur kalau aplikasi ini tidak bisa, dan jalur luar apa yang terbukti."
- :4851–4860 dialog Kirim DA → "Tes BROM Read-Only" (sistematis) + "Kirim tetap bisa dicoba, tapi buta." → "Kirim tetap bisa dicoba, tapi kamu tidak tahu gerbangnya."

### usb/BromReadOnlyLogic.kt (substring terkunci tes dipertahankan — lihat E)
- :51 → "BROM (PID 0x0003) — tahap paling awal; tes read-only bisa jalan sesudah handshake."
- :74 → "Langkah berikutnya: 'Hubungkan ke BROM', lalu jalankan Tes BROM Read-Only untuk baca HW code + bit SBC/SLA/DAA HP ini."
- :77 kalimat kedua dipangkas; kalimat pertama (terkunci) utuh.
- :79 (sistematis Mode Siaga → Auto-Detect BROM) + "Untuk mencapai BROM murni" → "Untuk sampai ke BROM murni".
- :85 → "Tes BROM Read-Only TIDAK jalan di tahap ini — khusus BROM murni (0x0003)."
- :89 → "Kalau target masih bisa fastboot, pakai tab Flasher. Tes BROM Read-Only hanya jalan di tahap BROM."
- :117–150 langkah panduan: "Matikan target sepenuhnya" → "Matikan HP target total"; sisanya pemangkasan ringan, substring terkunci utuh.
- :304 → "Target config: TIDAK TERBACA — vonis keamanan tidak bisa diberikan. Ulangi tesnya (BROM sensitif soal timing)." (substring terkunci dipertahankan)
- :305/:335 → "Catatan: tes ini cuma membaca identitas & konfigurasi. Tidak ada SEND_AUTH, tidak ada SEND_DA, tidak ada tantangan auth yang dijawab." (substring terkunci dipertahankan)
- :311–323 baris SBC/SLA/DAA: "menurut bit ini" → "dari bit ini", isi sama.
- :329–333 baris vonis: isi sama, kata "terbaca" dipertahankan di awalan "Vonis terbaca:" (terkunci tes).

### usb/DaInspectorLogic.kt
- :181 → "Ada string khas program DA (\"DA build time\" / \"DA version is\")."
- :186 → "File besar: hanya sebagian yang dipindai (…) — kesimpulan terbatas ke sampel itu." (substring terkunci dipertahankan)
- :207/:208 → "Kemungkinan besar DA GENERIK (bukan khusus P661N): … Cocok dengan hasil bedah zip DA grup (koleksi generik 2020–2023)."
- :211 → "Struktur kontainer DA valid, tapi bukti belum cukup untuk bilang ini khusus P661N atau generik."
- :237 kindLabel → "File auth format sv5 (GFH + TOOL_AUTH)"; :248 → "File GFH (tanpa blok TOOL_AUTH)"; :273 → "Image DA mentah (satu region, tanpa header kontainer)".
- :241–243 vonis auth → "Strukturnya format auth sv5 yang valid: GFH FILE_INFO + blok TOOL_AUTH berisi kunci PUBLIK SLA. File auth tidak membawa kunci privat — lolos atau tidaknya di P661N cuma bisa dibuktikan lewat uji di HP, bukan dari file ini." (substring "kunci PUBLIK" dipertahankan; embel "(Penumbra/mtkclient)" dibuang)
- :264/:265 → "BUKAN DA khusus P661N: image DA mentah ini memuat penanda asal Oppo/oplus (…) — build untuk HP lain, walau SoC-nya sama-sama MT6833." (substring "Oppo" dipertahankan)
- :268/:269 → "Image DA mentah terdeteksi, tapi bukti belum cukup untuk vonis khusus P661N atau generik — yang terbaca cuma: string DA, tanggal build, dan nama SoC di atas. Vonis asal-usul butuh pembanding dari kontainer/sumbernya."
- :287/:288 → "Tidak cukup bukti: awal file tidak cocok dengan header kontainer DA (MTK_DOWNLOAD_AGENT), header GFH/auth sv5 (MMM + FILE_INFO), dan tidak ditemukan string khas DA. File ini tidak divonis apa pun."
- :440–482 deskripsi DA dikenal: pemangkasan ringan ("berkas"→"file" sistematis), fakta & angka utuh. :470 label bohong dipertahankan kekuatannya. :482 → "Payload DA2 generik MENTAH (416.092 byte) tanpa header kontainer, tanpa tanggal build asli (dummy 2099.12.30), tanpa penanda Transsion. Cuma potongan tahap-2 — bukan file DA utuh yang bisa dikirim sendiri."

### usb/BrickDiagnosisLogic.kt (substring terkunci tes dipertahankan — lihat E)
- :42 → "Full flash firmware stok. Empat jalur: Up FW, Full Flash (Cara Grup), Full Flash Scatter, atau flash manual per partisi (vbmeta disable kalau HP menolak boot)."
- :43 → "Komunitas P661N (metode terbukti); eksekusi dari aplikasi ini belum pernah diuji di HP"
- :51 → "kalau lk yang rusak" (dari "bila"), isi sama.
- :105 → "Yang terbukti hari ini: AMT berbayar (server auth Transsion). Gratis: BELUM ADA yang terbukti untuk P661N — pasangan DA Transsion 2025 sudah ada di tangan, tapi lolos-tidaknya ditentukan konfigurasi SLA/DAA unit itu sendiri."
- :108/:153 "Uji BROM Baca-Saja" → sistematis.
- :162 appTargetLabel → "Ke Tes BROM Read-Only".
- Sisanya: pemangkasan ringan tanpa mengubah fakta/sumber kelas.

### usb/BromClient.kt, AdbClient.kt, FastbootClient.kt, SparseFlasher.kt, TargetCheckLogic.kt, GroupMethodLogic.kt, ScatterLogic.kt
- Log teknis: hanya "berkas→file", "citra→image", "padanan→=" (label langkah GroupMethodLogic:222–235, ScatterLogic:446,452), dan ScatterLogic:341 alasan preloader → "preloader dilewati & dikunci — fastboot tidak bisa menulis preloader, dan mencentangnya di scatter = hardbrick (terbukti di grup)". Alasan tkv ScatterLogic:207 TIDAK diubah isinya (terkunci tes: "verified-boot" + "OTA").
- TargetCheckLogic: substring terkunci "BUKAN P661N" & "tidak terverifikasi" dipertahankan.

## D. Seksi baru: "Sumber & kredit" (Home, kartu kecil sesudah Riwayat)
Isi (teks kecil, satu tempat): metode full flash grup P661N (catatan Rose dkk.,
grup Itel P55 5G Indonesia); protokol BROM/DA dari Penumbra & mtkclient
(open source); parser scatter & pola dry-run dari fastboot-flasher/pawflash;
file DA Transsion dari mirror diablosat (mtkescape). VendoraTools TIDAK disebut.

## E. String KUNCI LOGIKA — TIDAK diubah (dicatat sesuai aturan tugas)
- Status langkah wizard "Menunggu"/"Berjalan"/"Selesai"/"Gagal"/"Belum jalan":
  dibandingkan dengan == dan when untuk warna status (MainActivity:2400,2935,3277).
  Sudah natural — dibiarkan.
- Kata kunci pewarna log di logLineColor (MainActivity:197–202): "gagal",
  "ditolak", "tidak bisa", "tidak ada", "belum terhubung", "belum berhasil",
  "tertutup", " ok", "okay", "berhasil", "memantau", "menunggu", "mengirim".
  Semua pesan log hasil tulis ulang tetap memuat kata kunci semantik yang sama
  (BERHASIL/GAGAL/ditolak/dsb.) supaya warna log tidak berubah.
- String PENCARIAN isi file di DaInspectorLogic ("DA SLA Customer Disabled",
  "DA build time", "DA version is", "[oplus]", "[OPPO]", "oppo_custom",
  "MTK_DOWNLOAD_AGENT", "MMM") — kunci pencocokan isi berkas DA, bukan teks UI.
  TIDAK disentuh.
- Format string FlashSession/History ("STEP|…", "START|…") — format berkas.
  TIDAK disentuh. Nama wizard/action yang dilewatkan ke keduanya adalah teks
  tampil (di Home & kartu sesi terputus) → ikut diganti namanya (A).

## F. Substring yang DIKUNCI harness uji — dipertahankan persis
- brom-test: "MT6833" (describeHwCode), "SLA" & "DAA_SIG_VERIFY_FAILED" &
  "DA_HASH_MISMATCH" (statusName), awalan "Vonis terbaca:" + kata "tertutup",
  "Tidak ada SEND_AUTH, tidak ada SEND_DA", "semua nonaktif",
  "vonis keamanan tidak bisa diberikan", "kunci PUBLIK" (vonis auth),
  "Oppo" (vonis DA oplus), "hanya sebagian yang dipindai".
- v028-test: "BROM murni", "fastboot/ADB mungkin masih bisa dijangkau",
  "BROM belum tercapai", "Vol Down" + "Panduan Masuk BROM", "Download Agent" +
  "SUDAH berjalan", "Vol Down SAJA", "BELUM teruji di unit user",
  "Vol Up + Vol Down", "GAGAL 2x di unit user", "hapus preloader",
  "TIDAK disediakan aplikasi ini", "Tidak ada langkah di sini", "satu-arah" +
  "0xC0060003", "Crash preloader", "TERBUKTI GAGAL", "AMT" (red state),
  "BUKAN brick" (orange), "XIAOMI" + "Red State" (destroyed), "chip-off",
  "chip-off UFS", "PEMILIK SENDIRI" + "TIDAK membangun bypass FRP",
  "MILIK UNIT ITU SENDIRI".
- scatter-test: alasan tkv memuat "verified-boot" + "OTA".
- v027-test: productLogLine memuat "BUKAN P661N" & "tidak terverifikasi".

## G. Verifikasi akhir (direncanakan)
- grep frasa terlarang di string UI: "gaya Penumbra", "baca-saja", "Baca-Saja",
  "setara AUP" → 0.
- Semua harness (305 tes) dijalankan ulang; penyesuaian harness: TIDAK ada yang
  direncanakan (semua substring terkunci dipertahankan) — bila ternyata ada
  yang lolos dari daftar F, dicatat di sini.
- Build release, versionCode 29 / "0.29", sha256 + sertifikat cc21a5a2…,
  salin APK ke files/ goal + ~/workspace/your_files/.

## H. Hasil eksekusi (ditulis sesudah edit, 27 Nov 2026)
- Penggantian sistematis: 210 penggantian di 197 baris (log lengkap:
  LOG-GANTI-SISTEMATIS.txt di folder ini). Tulis ulang manual: ±45 kalimat
  di MainActivity, BromReadOnlyLogic, DaInspectorLogic, BrickDiagnosisLogic,
  ScatterLogic, AdbClient — sesuai daftar C.
- Seksi baru "Sumber & kredit" terpasang di Home (sesudah Riwayat).
  VendoraTools tidak disebut di mana pun sebagai kredit.
- Verifikasi frasa terlarang: grep "gaya Penumbra|baca-saja|Baca-Saja|
  setara AUP" di seluruh sumber .kt = 0; di dex APK jadi juga 0.
  Nama baru terverifikasi ada di dex: "Tes BROM Read-Only", "Cek DA & Auth",
  "Diagnosis Brick", "Auto-Detect BROM", "Full Flash (Cara Grup)",
  "Sumber & kredit", "BELUM PERNAH DIUJI DI HP".
- String kunci logika (bagian E): TIDAK ada yang diubah. Status langkah
  "Menunggu/Berjalan/Selesai/Gagal/Belum jalan" dan kata kunci pewarna log
  utuh; semua substring terkunci tes (bagian F) dipertahankan persis.
- Penyesuaian harness: TIDAK ADA. Semua TestMain.kt tidak diubah.
- Uji offline (dikompilasi & dijalankan ulang dari sumber v0.29):
  brom-test 57/57, forcefastboot-test 19/19, lockbl-test 38/38,
  scatter-test 49/49, upfw-test 25/25, v027-test 59/59, v028-test 58/58.
  Total 305/305 PASS, 0 FAIL.
- Build: gradle assembleRelease --offline --no-daemon, BUILD SUCCESSFUL.
  APK: versionCode 29 / versionName "0.29", 11.411.734 byte,
  SHA-256 73f274a5ba6ac5e47c875b3177d467dbc3277799d86ceeb06da86470cc1b7ea8,
  sertifikat penanda tangan cc21a5a22b5cbbd04a2e9b018d1ceebfb1dd340cf86cfae00c0b191adf377f22
  (identik v0.23–v0.28 — terpasang sebagai pembaruan).
- Batas jujur: perubahan ini murni teks; tidak ada perilaku yang berubah,
  dan seperti versi sebelumnya belum teruji di perangkat fisik.
