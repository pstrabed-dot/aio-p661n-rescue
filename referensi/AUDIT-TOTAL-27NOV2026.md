# AUDIT TOTAL AIO P661N v0.26 — Metode Interogasi Diri

Tanggal: 27 Nov 2026. Metode: setiap pertanyaan dijawab HANYA dari bukti yang bisa dibuka kembali — kode di `~/android-tools/build-app`, hasil uji di `hidden_files/`, dokumen di `references/`, dan RE di `~/workspace/rea-cases/`. Tidak ada jawaban dari ingatan/kesan. Audit ini baca-saja; tidak ada kode diubah.

STATUS berarti: **TERBUKTI** (bukti langsung di kode/hasil uji/dokumen) · **SEBAGIAN** (bukti ada tapi tidak lengkap) · **BELUM** (tidak ada bukti; klaim terbuka) · **GAGAL** (bukti menunjukkan sebaliknya).

---

## A. KEAMANAN PENGGUNA

### A1. Tombol/langkah mana saja yang bisa MENULIS ke perangkat?
**JAWABAN:** Sepuluh jalur tulis teridentifikasi di kode:
1. Flash Partisi manual — `fb.flash(...)` (MainActivity.kt:3483)
2. Flash Full Firmware — `fb.flash(...)` (:3579)
3. Up FW — `flashVbmetaDisable` (:1804), `fb.flash` (:1836), super sparse/raw (:1894/:1915), erase opsional
4. Full Flash Metode Grup — `flashSparse`/`fb.flash` (:1993/:2009/:2117) + erase penutup
5. Full Flash Scatter — `flashSparse`/`fb.flash` (:2234/:2250/:2307) + erase opsional
6. Hapus Partisi — `fb.erase(...)` (:3519), pilihan hanya userdata/cache/metadata
7. Perintah — `set_active:a/b`, reboot, reboot-bootloader, reboot-recovery (simpleCommand), Matikan Daya via ADB (`shell:reboot -p`)
8. UBL — `flashing unlock` (:2476); Lock BL — erase userdata+metadata lalu `flashing lock` (:2506–2522)
9. ADB Sideload — `adb.sideload(...)` (paket .zip ke recovery)
10. BROM — Kirim DA (`BromClient.sendDa`, BromClient.kt:288) menulis DA ke RAM target; Force Fastboot — burst string "FASTBOOT" ke port preloader (PreloaderBurst.kt)

**BUKTI:** grep `\.flash(|flashSparse(|flashVbmetaDisable(` dan pembacaan BromScreen/Perintah di MainActivity.kt.
**STATUS: TERBUKTI** (inventaris lengkap dari kode).

### A2. Apakah setiap jalur tulis punya gerbang bermakna?
**JAWABAN:** Hampir semua. Flash manual: cek ukuran partisi dulu + dialog konfirmasi "FLASH". Hapus: dialog konfirmasi. Sideload: dialog konfirmasi yang menyebut verifikasi tanda tangan recovery. Up FW: wizard bertahap + dialog per langkah berisiko. Metode Grup: paket tak lengkap ditolak sebelum mulai. Scatter: layar rencana kering + centang paham-risiko wajib. Lock BL: 4 gerbang (GroupMethodLogic.kt:236–251 `lockBlockers`) + verifikasi ulang segar + dialog. Kirim DA: dialog konfirmasi + tombol hanya aktif sesudah handshake (`client != null && handshakeOk && daBytes != null`, BromScreen). **Pengecualian:** tombol "Slot A"/"Slot B" di menu Perintah menembakkan `set_active:a/b` dalam SATU ketukan tanpa dialog apa pun (MainActivity.kt:3305/:3310). set_active tidak menulis firmware dan bisa dibalikkan, tapi ia mengubah keadaan boot perangkat tanpa konfirmasi.
**BUKTI:** MainActivity.kt:3305, :3310; GroupMethodLogic.kt:236–251; BromScreen (MainActivity.kt:4325–4345).
**STATUS: SEBAGIAN** — satu-satunya jalur pengubah-keadaan tanpa konfirmasi adalah set_active; tidak ada jalur penulisan firmware yang tanpa dialog/rencana.

### A3. Apakah preloader benar-benar mustahil ter-flash dari SEMUA jalur fastboot?
**JAWABAN:** Ya, per jalur:
- **Flash Partisi manual:** daftar tujuan adalah konstanta tetap 10 partisi — vendor_boot, boot, vendor, super, dtbo, vbmeta, vbmeta_system, vbmeta_vendor, logo, lk (MainActivity.kt:1007–1010). Tidak ada preloader, tidak ada masukan teks bebas.
- **Flash Full Firmware:** `FIRMWARE_FILES` 10 partisi yang sama, preloader secara eksplisit dikecualikan dengan alasan tertulis (MainActivity.kt:1093–1104; komentar :1085–1089).
- **Up FW:** langkah 2 hanya mem-flash berkas dari peta yang sama; log menyatakan "preloader TIDAK pernah di-flash lewat jalur ini" (:1822) dan penyaring berkas tambahan membuang preloader (:2195).
- **Metode Grup:** daftar berslot tetap 7 partisi (GroupMethodLogic.kt:41–43); preloader masuk kategori `skipped` — dicatat, tidak di-flash (GroupMethodLogic.kt:70–72).
- **Scatter:** ScatterLogic mengunci preloader sebagai dilewati-terkunci dengan alasan, tanpa sakelar (ScatterLogic.kt:337–341); kasus ini tercakup uji offline 49/49.
- **Perintah:** tidak ada perintah flash sama sekali di menu ini.
Lapisan kedua: bootloader fastboot MTK sendiri tidak menerima penulisan partisi preloader (komentar ScatterLogic.kt:19–22; konsisten dengan praktik grup). Kirim DA BROM menulis ke RAM (alamat muat DA), bukan ke partisi preloader — itu jalur berbeda dan berlabel eksperimental.
**BUKTI:** file:baris di atas; hidden_files/scatter-test/HASIL-UJI.txt (49/49 PASS).
**STATUS: TERBUKTI** (untuk jalur fastboot; BROM adalah jalur terpisah yang memang dirancang menyentuh tahap itu).

### A4. Apakah aplikasi memverifikasi target benar-benar sebuah P661N sebelum menulis?
**JAWABAN:** **Tidak.** Tidak ada satu pun pembacaan `getvar:product` (atau padanannya) di seluruh kode — grep "product" hanya menemukan USB productId/productName untuk tampilan info. Klasifikasi perangkat (`MtkDevices.classify`) hanya memeriksa VID/PID fastboot MediaTek. Konsekuensinya: image stok P661N bisa dikirim ke perangkat MTK lain yang kebetulan tercolok dalam mode fastboot, tanpa satu pun peringatan identitas. Mitigasi yang ada hanya niat pengguna dan nama berkas.
**BUKTI:** grep `product` di MainActivity.kt (hanya :3878–3879, konteks USB); usb/MtkDevices.kt (34 baris, klasifikasi VID/PID saja).
**STATUS: GAGAL** — gerbang identitas target tidak ada.

### A5. Apakah cek ukuran benar-benar menghalangi flash yang terlalu besar?
**JAWABAN:** Di jalur wizard dan manual: ya, dengan satu celah yang diakui kode sendiri. Flash manual membatalkan bila ukuran berkas > ukuran partisi terbaca; **bila getvar partition-size gagal dibaca, flash DILANJUTKAN tanpa cek** dan itu dicatat di log ("lanjut tanpa cek ukuran") — bukan ditolak. Langkah wizard (Scatter/Metode Grup/Up FW) memakai `sizeBlocked(...)` per target (MainActivity.kt:1773) dan cabang super-raw memeriksa max-download-size + partition-size sebelum mengirim (:1998–2015, :2240–2260). `FastbootClient.flash()` sendiri tidak memeriksa ukuran — ia bersandar pada pemanggil dan pada penolakan FAIL dari perangkat.
**BUKTI:** MainActivity.kt:1773, :1904–1920, :1998–2015, :2240–2260; usb/FastbootClient.kt (fungsi `flash`).
**STATUS: SEBAGIAN** — celah "getvar gagal → lanjut" itu nyata dan terdokumentasi di kode.

### A6. Apakah eksekusi berhenti pada kegagalan pertama?
**JAWABAN:** Ya di semua wizard: pola `if (!ok) return false`/break konsisten; SparseFlasher mengembalikan false pada potongan pertama yang gagal (usb/SparseFlasher.kt, fungsi `flashSparse`); Lock BL membatalkan `flashing lock` bila erase userdata/metadata gagal, dengan log eksplisit "LOCK DIBATALKAN" (MainActivity.kt:2506, :2515).
**BUKTI:** file:baris di atas.
**STATUS: TERBUKTI** (pada tataran kode; perilaku perangkat saat FAIL parsial tidak teruji — lihat E).

---

## B. KEJUJURAN LABEL

### B1. Klaim teks apa saja yang tampil di UI, dan apakah ada yang melebihi bukti?
**JAWABAN:** Klaim terkuat di UI adalah judul seksi **"Full Flash Scatter (setara AUP)"** (MainActivity.kt:2938). Bedah AUP (references/RINGKASAN-RE-AUP-V165.md) membuktikan AUP mengeksekusi scatter apa adanya lewat fastboot.exe eksternal — satu slot sesuai daftar, preloader bisa dicentang. Aplikasi kita membaca scatter yang sama tetapi menambahkan sintesis dua slot dan kunci preloader: cakupan partisinya setara, perilakunya TIDAK identik (lebih aman, tapi berbeda). Kata "setara" dapat dipertahankan sebagai kesetaraan cakupan, bukan kesetaraan perilaku — dan seksi itu sendiri memajang peringatan BELUM TERUJI (:2944). Tidak ditemukan kata "terbukti", "dijamin", "100%", atau "pasti berhasil" yang mengklaim fitur belum teruji; kata "terbukti" yang muncul adalah syarat bagi pengguna ("sudah terbukti boot normal", :3795) di gerbang Lock BL.
**BUKTI:** grep `terbukti|setara|dijamin|100%` di MainActivity.kt; RINGKASAN-RE-AUP-V165.md.
**STATUS: SEBAGIAN** — label jujur secara keseluruhan; "setara AUP" adalah satu-satunya frasa yang lebih longgar daripada bukti harfiahnya.

### B2. Apakah status BELUM TERUJI tampil di tempat yang benar?
**JAWABAN:** Ya — di setiap permukaan tulis baru: Up FW (:2731, dialog :3646, log langkah super :1854, log penutup :1960), Metode Grup (:2833), Scatter (:2944, dialog rencana :3677, centang paham :3741), Lock BL (:3160, dialog :3790). Seksi BROM berlabel "Status: EKSPERIMENTAL" (:4134) dan BromClient berkop EKSPERIMENTAL (BromClient.kt:12).
**BUKTI:** grep `BELUM TERUJI|EKSPERIMENTAL` di MainActivity.kt (14+ titik).
**STATUS: TERBUKTI.**

### B3. Apakah hasil Kirim DA dilaporkan sejujur kenyataannya?
**JAWABAN:** Belum sepenuhnya. `BromClient.sendDa()` mengembalikan `true` begitu seluruh byte terkirim, **tanpa memeriksa status akhir** pada 4 byte ekor jawaban BROM — byte itu hanya dicetak ke log sebagai hex mentah (BromClient.kt:288–316). Lapisan UI memperbaikinya sebagian: bunyi sukses hanya bila DA menjawab byte sinkronisasi sesudah JUMP_DA (MainActivity.kt, dialog Kirim DA: outcome "DA MELOMPAT dan menjawab byte sinkronisasi … bukti kuat DA hidup"). Tetapi log/riwayat tingkat "DA terkirim" tetap bisa tercatat untuk pengiriman yang sebenarnya ditolak BROM di tahap akhir.
**BUKTI:** usb/BromClient.kt:288–316; MainActivity.kt:4342–4378.
**STATUS: SEBAGIAN** — lubang kejujuran teknis yang konkret (lihat Lubang #1).

### B4. Apakah Inspektur DA/Auth berani berkata "tidak tahu"?
**JAWABAN:** Ya. Logika murninya punya jenis vonis `NO_EVIDENCE` dan uji offline terhadap berkas sungguhan membuktikan jalurnya: AllInOne → GENERIK, auth → AUTH_SV5, DA berpenanda [oplus] → bukan-P661N, DA polos → NO_EVIDENCE ("inspektur tidak mengarang").
**BUKTI:** usb/DaInspectorLogic.kt; hidden_files/brom-test/HASIL-UJI.txt (57/57 PASS, Bagian B).
**STATUS: TERBUKTI** (offline; parser belum pernah membaca berkas lewat UI di perangkat — lihat E).

---

## C. KODE MATI & KONSISTENSI

### C1. Apakah penghapusan konsol manual menyisakan rujukan mati?
**JAWABAN:** Tidak. Pencarian `ConsoleScreen`, `executeConsoleCommand`, `CONSOLE_HELP`, `USB_PERMISSION_CONSOLE`, `showConsole` di seluruh `app/src` menghasilkan **0 hasil**. Mesin bersama (FastbootClient/AdbClient/runFastbootCommand) utuh dan tetap dipakai menu lain.
**BUKTI:** grep di MainActivity.kt + usb/*.kt (0 hit).
**STATUS: TERBUKTI.**

### C2. Adakah fungsi yatim / kode mati?
**JAWABAN:** Sedikit, tidak berbahaya: `BromClient.read32()` (BromClient.kt:267) tidak punya pemanggil dari UI; pembungkus lama `getHwCode()`/`getTargetConfig()` (:186/:211) tertinggal di samping varian `*Full` yang benar-benar dipakai Uji Baca-Saja (:4218–4221). Tidak ada TODO/FIXME di seluruh sumber (grep = 0).
**BUKTI:** grep pemakaian di MainActivity.kt; grep `TODO|FIXME` = 0.
**STATUS: SEBAGIAN** — kode mati kecil ada; tidak ada tombol mati yang ditemukan (semua seksi yang diperiksa punya penangan nyata; pemeriksaan ini sampling menyeluruh per seksi, bukan enumerasi mekanis tiap tombol).

### C3. Adakah duplikasi logika yang bisa berbeda hasil — khususnya jalur super?
**JAWABAN:** Pengirim sparse-nya SATU: kelas `SparseFlasher` yang sama dipakai Up FW, Metode Grup, dan Scatter (MainActivity.kt:1892, :1991, :2232). Tetapi cabang "super RAW" ditulis terpisah di tiga tempat (:1904–1920, :1998–2015, :2240–2260). Audit membaca ketiganya: **ketiganya memeriksa max-download-size dan partition-size sebelum mengirim** — jadi hari ini perilakunya konsisten; risikonya adalah risiko pemeliharaan (perbaikan di satu cabang bisa tertinggal di dua lainnya), bukan perbedaan hasil saat ini.
**BUKTI:** file:baris di atas; usb/SparseFlasher.kt.
**STATUS: SEBAGIAN** — konsisten terverifikasi hari ini; struktur duplikatnya tetap utang.

### C4. Apakah ada dua parser scatter / dua kebenaran daftar partisi?
**JAWABAN:** Parser scatter hanya satu (usb/ScatterLogic.kt). Daftar partisi tetap ada di tiga fitur berbeda (Flash manual/Full Firmware, Metode Grup, Up FW) karena ketiganya memang fitur berbeda dengan sumber kebenaran berbeda (daftar tetap vs scatter pengguna) — bukan duplikasi tak disengaja. Namun lihat Lubang #2: daftar tetap Metode Grup ternyata kurang lengkap dibanding prosedur Rose.
**STATUS: TERBUKTI** (struktur disengaja), dengan catatan Lubang #2.

---

## D. CAKUPAN BRICK — per kelas

### D1. Bootloop, masih bisa masuk fastboot (bootloader)
**JAWABAN:** Jalur relevan: Flash Partisi, Full Firmware, Up FW, Metode Grup, Scatter. Bukti komunitas: metode grup teruji anggota (@KlimpLawsen dkk.), catatan Rose (references/TEMUAN-GRUP-TELEGRAM-27NOV2026.md; TELEGRAM-LANJUTAN-27NOV2026.md). Status uji aplikasi: **BELUM pernah di perangkat** untuk semua wizard v0.20+.
**STATUS: SEBAGIAN** (metode terbukti di komunitas; implementasi kita belum).

### D2. Bootloop, hanya fastbootd yang terjangkau
**JAWABAN:** Jalur relevan: flash super dari fastbootd via SparseFlasher + mekanisme Lanjutkan sesudah reboot-fastboot (Up FW langkah 3, MainActivity.kt:1872–1898); Force Fastboot untuk memaksa masuk fastboot dari siklus preloader. Bukti komunitas: super memang di-flash di fastbootd dalam praktik grup; mekanisme burst dari referensi open-source R0rt1z2 (references/force-fastboot-android; RE v0.23). Status uji: **BELUM** — burst dan super fastbootd keduanya nol-bukti perangkat.
**STATUS: SEBAGIAN.**

### D3. Red State
**JAWABAN:** Tidak ada tombol "fix red state" — dan itu benar secara mekanisme: red state adalah akibat lock/verifikasi di atas isi non-stok (kasus slot-B grup; sapuan Republic of Root: red state konsisten = akibat lock BL). Obatnya di aplikasi = full flash stok penuh lalu, bila perlu, Lock BL bergerbang. Bukti komunitas kuat (TELEGRAM-LANJUTAN-27NOV2026.md; REPUBLIC-OF-ROOT-SAPUAN-27NOV2026.md). Status uji: **BELUM**.
**STATUS: SEBAGIAN.**

### D4. Orange State
**JAWABAN:** Bukan brick — keadaan normal sesudah UBL. Aplikasi memperlakukannya tepat: tanda sukses Lock BL menurut grup adalah *tidak adanya* Orange/Red State sesudah lock (MainActivity.kt:2521, :3251). Tidak ada fitur yang diperlukan.
**STATUS: TERBUKTI** (penanganan konseptual benar).

### D5. Hard brick — hanya BROM yang menjawab (tidak ada fastboot)
**JAWABAN:** Satu-satunya permukaan aplikasi: Uji BROM Baca-Saja (v0.26, baca konfigurasi SBC/SLA/DAA lalu berhenti) dan Kirim DA EKSPERIMENTAL. Bukti riset menutup hampir semua pintu: DA publik lolos auth P661N **MATI** (keyakinan tinggi, RISET-JALUR-SULIT-27NOV2026.md); keyring Penumbra hanya berisi kunci Motorola — tidak ada Transsion (RE-PENUMBRA-RINGKAS.md); mtkclient berhenti di SLA 0x1D0D tanpa kunci Transsion (rea-cases/mtkclient/RE-MTKCLIENT.md); Republic of Root menyatakan eksplisit "Itel P55 5G gabisa" (Penumbra) dan "p55 butuh auth". **Aplikasi saat ini TIDAK memiliki jalur penyelamatan hard brick yang terbukti** — dan ia mengatakannya (label EKSPERIMENTAL), tidak menyembunyikannya.
**STATUS: GAGAL untuk cakupan** (jalurnya belum ada), **TERBUKTI untuk kejujuran labelnya**.

### D6. Brick sesudah lock gagal (kasus Alif: fastboot loop, tak bisa unlock ulang)
**JAWABAN:** Bila fastboot masih menjawab, tombol UBL aplikasi adalah jalur keluarnya. Pada kasus Alif fastboot tidak lagi bisa dipakai untuk unlock — pemulihan komunitasnya adalah AMT berbayar. Aplikasi tidak punya jawaban untuk varian itu (sama dengan D5).
**STATUS: SEBAGIAN.**

---

## E. KESENJANGAN BUKTI — belum teruji di perangkat, urut paling menentukan

Semua uji offline yang ada: **186/186 PASS** (upfw 25, lockbl 36, forcefastboot 19, scatter 49, brom 57 — hidden_files/*/HASIL-UJI.txt). Semua uji itu logika murni di JVM. Yang belum teruji di perangkat, dari paling menentukan vonis proyek:

1. **Uji BROM Baca-Saja di P661N nyata** — membaca bit SBC/SLA/DAA unit user. Menentukan seluruh arah hard-brick. Uji minimal: deteksi port + handshake + baca config (murni baca). Risiko uji: rendah — tetapi prasyaratnya sendiri belum pernah tercapai: masuk BROM P661N gagal 2× pada percobaan v0.18 (kombinasi tombol tidak menahan perangkat di BROM).
2. **Flash super sparse di perangkat** — tulang punggung Up FW + Metode Grup + Scatter sekaligus. Uji minimal: satu flash super ke unit dengan jalur penyelamat (firmware stok + PC/AMT) siap. Risiko: sedang–tinggi; kegagalan di tengah = super korup = bootloop (dapat dicoba ulang dari fastbootd).
3. **Kirim DA** — dalam bentuk kode saat ini uji ini *tidak bermakna*: `sendDa` mengirim berkas mentah, padahal DA komunitas (MT6833_2.bin) adalah kontainer AllInOne yang harus diekstrak region DA1-nya dulu (parsernya ada di DaInspectorLogic, tidak dipakai sendDa), dan tidak ada penanganan SEND_AUTH sama sekali (sig len = 0, BromClient.kt:296). Perbaiki kode dulu (v0.27 #1), baru uji. Risiko uji sesudah perbaikan: rendah–sedang (penolakan BROM adalah hasil aman yang diharapkan).
4. **Force Fastboot burst di unit bootloop nyata** — uji minimal: unit bootloop + Mode Force Fastboot. Risiko: rendah (hanya string ke port preloader).
5. **Satu wizard penuh end-to-end** (Metode Grup atau Scatter) di unit — risiko sedang; prasyarat #2.
6. **Lock BL end-to-end** — risiko TERTINGGI (red state yang pemulihannya bisa berbayar). Jangan diuji sebelum #2 dan #5 terbukti dan paket stok terverifikasi hash-nya.
7. **Aplikasi sebagai host di perangkat lain** (OPPO A37f, Android 5.1.1/API 22) — nol bukti; klaim rentang API belum teruji sama sekali (lihat F4).

Catatan presisi: fitur lama (deteksi/pantau fastboot, Mode Siaga) pernah berjalan di perangkat user pada era v0.18–v0.19 (percobaan BROM 24 Nov memakai aplikasi). Yang nol-bukti adalah **semua kemampuan menulis v0.20–v0.26**.

---

## F. UTANG & RISIKO TEKNIS

### F1. Build release R8 (v0.24+) — risiko apa?
**JAWABAN:** `proguard-rules.pro` berisi hanya komentar ("aturan bawaan library cukup") — tidak ada keep rules khusus. Kode aplikasi tidak memakai refleksi/serialisasi (pemeriksaan laporan v0.24), lint vital lulus, dan build R8 sukses berulang v0.24–v0.26. Tetapi **tidak ada satu pun build R8 yang pernah dijalankan di perangkat** — risiko perilaku runtime berbeda (kelas ter-strip, dsb.) hanya bisa gugur lewat uji perangkat. Utang kedua: release ditandatangani **kunci debug** (app/build.gradle.kts, `signingConfig = signingConfigs.getByName("debug")`) — disengaja agar bisa timpa-pasang, tetapi bukan kunci rilis pribadi; tidak layak untuk distribusi publik luas.
**BUKTI:** app/build.gradle.kts; app/proguard-rules.pro (1 baris komentar).
**STATUS: SEBAGIAN.**

### F2. Dependensi & build offline
**JAWABAN:** Seluruh dependensi (Compose BOM 2024.09.00, core-ktx 1.13.1, activity-compose 1.9.2, coroutines 1.8.1) terdaftar di app/build.gradle.kts dan build `--offline` berhasil berulang (v0.20–v0.26). Utangnya: tidak ada jalur pembaruan dependensi tanpa unduhan manual ke local-repo.
**STATUS: TERBUKTI** (untuk build), utang tercatat.

### F3. Ukuran APK
**JAWABAN:** v0.26 release = **11.363.422 byte** (vs ±19,3 MB era debug v0.20–v0.23), hash terverifikasi `18a07bad…95be4`.
**BUKTI:** `ls -la` + sha256sum atas files/AIO-P661N-v0.26.apk.
**STATUS: TERBUKTI.**

### F4. Klaim kompatibilitas API 21–37
**JAWABAN:** Konfigurasi: minSdk 21, targetSdk 34, compileSdk 34 (app/build.gradle.kts). Jadi "API 21" benar sebagai lantai deklarasi, tetapi targetSdk 34 berarti perilaku ditargetkan ke Android 14 — klaim "sampai API 37" tidak didukung konfigurasi maupun uji apa pun; dan tidak ada uji di perangkat API 21/22 sama sekali.
**STATUS: SEBAGIAN** — deklarasi benar, klaim rentang penuh BELUM terbukti.

### F5. Apa yang terjadi bila USB putus di tengah flash super?
**JAWABAN:** Di dalam proses yang sama: keadaan konsisten — SparseFlasher berhenti, log menyatakan jujur "potongan sebelumnya sudah tertulis; ulangi langkah super dari awal", dan wizard menyimpan sisa langkah untuk tombol Lanjutkan (MainActivity.kt:2263–2327 untuk Scatter; pola sama di wizard lain). **Lintas proses: tidak ada.** Seluruh state wizard adalah `remember` biasa — `rememberSaveable` muncul **0 kali** di MainActivity.kt. Bila aplikasi mati (OOM, host reboot) di tengah full flash, tidak ada resume dan tidak ada catatan langkah mana yang sudah tertulis; perangkat tertinggal setengah ter-flash dan pemulihan adalah menjalankan ulang wizard dari awal. History hanya mencatat aksi yang selesai.
**BUKTI:** usb/SparseFlasher.kt; grep `rememberSaveable` = 0; usb/History.kt.
**STATUS: SEBAGIAN** — konsisten dalam-proses, rapuh lintas-proses (Lubang #5).

### F6. Privasi & izin
**JAWABAN:** Manifest **tidak** memuat izin INTERNET — aplikasi secara struktural tidak bisa telemetri (kontras langsung dengan VendoraTools yang terbukti mengirim data ke Bot Telegram, RINGKASAN-RE-VENDORATOOLS.md). Tetapi manifest meminta `MANAGE_EXTERNAL_STORAGE` (AndroidManifest.xml:13) yang luas, padahal akses berkas berjalan lewat SAF (picker folder/berkas) — izin berlebih yang layak dicabut atau dibenarkan tertulis.
**BUKTI:** app/src/main/AndroidManifest.xml:10–13.
**STATUS: TERBUKTI** (tanpa INTERNET), **SEBAGIAN** (izin penyimpanan berlebih).

---

## G. PENGETAHUAN — pertanyaan riset yang masih terbuka

**Bisa dijawab dari disk/sumber yang sudah terjangkau:**
- (Tidak ada yang besar — pertanyaan disk sudah habis digali: 13 berkas DA terkatalog hash-nya, rantai OTA resmi V80→V641 terpeta, semua RE tool selesai.)

**Butuh sumber luar yang belum terjangkau:**
- Hash berkas `MT6833_2.bin` milik grup vs cermin GitHub (`fd05df0a…`) — ukuran identik 753 KiB, hash grup belum pernah didapat. (DA-DIABLOSAT-JALUR-LAIN.md)
- Isi paket MEGA V680 [Factory/Signed] — MEGA menolak akses dari semua jalur browser yang dicoba; daftar isi belum terverifikasi.
- Isi ENG ROM P661N di HalabTech (2 GB, berbayar) — kandidat sumber DA/auth resmi; belum diverifikasi siapa pun.
- Daftar isi otoritatif archive.diablosat.cc — 403 tidak diakali; kelengkapan cermin GitHub tidak terverifikasi.
- Menjalankan OTA prober dengan fingerprint unit user (rantai sesudah V660) — menunggu keputusan user karena menyamar sebagai perangkatnya ke server Google.

**Butuh perangkat (tidak bisa dijawab riset):**
- Bit SLA/DAA/SBC BROM P661N produksi (gerbang E#1).
- Apakah eksploit Linecode/Kamakiri2 masih hidup di revisi BROM P661N — kode mtkclient/Penumbra tidak mengecualikan MT6833 (RE-MTKCLIENT.md; RE-PENUMBRA-RINGKAS.md); ini pertanyaan perangkat, dan jalurnya adalah eksploit tulis-memori (bukan baca-saja) — keputusan user.
- Lokasi test point P661N — tidak dipublikasikan di mana pun yang terjangkau (RISET-JALUR-SULIT-27NOV2026.md); hanya bisa dijawab dari foto board unit donor.

---

## 1. LIMA LUBANG PALING BERBAHAYA

1. **Kirim DA cacat desain untuk uji yang sebenarnya.** `sendDa` mengirim berkas mentah tanpa mengekstrak region DA1 dari kontainer AllInOne (padahal parsernya sudah ada di DaInspectorLogic), tanpa SEND_AUTH (panjang tanda tangan dipatok 0), dan mengembalikan `true` tanpa memeriksa status akhir BROM (BromClient.kt:288–316). Uji DA hari ini hampir pasti gagal *dan* kegagalannya bisa tercatat menyesatkan.
2. **Premis Lock BL bocor di odm/odm_dlkm.** Prosedur lock teruji Rose mem-flash odm + odm_dlkm ke kedua slot sebelum lock (TELEGRAM-LANJUTAN-27NOV2026.md:12–13), tetapi kata "odm" muncul **0 kali** di seluruh kode aplikasi: Metode Grup — yang menjadi bukti "full flash selesai" bagi gerbang Lock BL — tidak mem-flash keduanya, dan Full Firmware juga tidak. Gerbang bisa lulus sementara odm masih non-stok → red state, persis kecelakaan yang wizard ini dibangun untuk mencegah.
3. **Tidak ada verifikasi identitas target.** `getvar:product` tidak pernah dibaca (A4). Satu-satunya yang berdiri antara pengguna dan pengiriman image P661N ke perangkat MTK yang salah adalah perhatian pengguna sendiri.
4. **Tulang punggung bersama yang belum teruji.** Satu mekanisme (SparseFlasher) menopang langkah super di tiga wizard; seluruh kemampuan menulis v0.20–v0.26 nol-bukti perangkat. Satu kegagalan mekanisme super menggugurkan tiga fitur sekaligus — dan ia adalah langkah yang paling tidak bisa diuji parsial.
5. **State flash hanya hidup di memori proses.** `rememberSaveable` = 0; proses host mati di tengah full flash = tidak ada resume, tidak ada catatan langkah tertulis, perangkat tertinggal setengah jalan tanpa peta (F5).

## 2. PERBAIKAN KONKRET v0.27 (urut prioritas)

1. **Perbaiki Kirim DA sebelum uji apa pun:** ekstrak region DA1 dari kontainer memakai parser DaInspectorLogic; periksa status akhir dari byte ekor dan jangan pernah melaporkan "terkirim" tanpa status OK; tampilkan hasil target-config (SLA/DAA) di dialog Kirim DA dan peringatkan eksplisit bila SLA/DAA aktif.
2. **Tutup celah odm:** tambahkan odm + odm_dlkm ke `GROUP_SLOTTED_PARTITIONS` dan `GROUP_IMAGE_NAMES` sesuai catatan Rose; buat gerbang Lock BL menolak (atau memperingatkan keras bernama) bila paket full-flash tidak memuat keduanya.
3. **Verifikasi identitas target:** baca `getvar:product` saat Hubungkan, tampilkan di kartu status, dan blokir wizard tulis dengan peringatan keras bila produk terbaca bukan P661N (dengan jalan lanjut sadar-risiko yang tercatat di History).
4. **Persistensi sesi flash:** tulis rencana + indeks langkah selesai ke berkas di filesDir setiap langkah tereksekusi; saat aplikasi dibuka dengan sesi terputus, tawarkan "Lanjutkan" / "Mulai ulang" beserta daftar yang sudah tertulis.
5. **Satukan cabang super-raw** tiga wizard menjadi satu fungsi bersama (sparse → SparseFlasher; raw → cek maxDl + partition-size → kirim), dan arahkan pilihan "super" di Flash Partisi manual ke SparseFlasher agar sparse besar tidak gagal tanpa penjelasan.
6. **Konfirmasi ringan untuk set_active:a/b** di menu Perintah (satu dialog gabungan), agar tidak ada pengubah keadaan boot yang berjalan satu ketukan.
7. **Kebersihan rilis:** cabut `MANAGE_EXTERNAL_STORAGE` bila SAF terbukti cukup (uji picker), bersihkan kode mati `read32`/pembungkus lama, dan jadwalkan satu uji asap perangkat untuk build R8 (instal + buka semua tab + deteksi) sebelum v0.27 dinyatakan selesai.

## 3. VONIS

**Aplikasi ini jujur dan bergerbang rapi di atas bukti kode — setiap klaimnya berlabel dan hampir setiap jalur tulisnya berpagar — tetapi seluruh kemampuan menulisnya masih nol-bukti di perangkat nyata, jadi statusnya adalah alat yang siap diuji secara bertahap, bukan alat yang sudah terbukti menyelamatkan.**
