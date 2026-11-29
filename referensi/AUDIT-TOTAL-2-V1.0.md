# AUDIT TOTAL #2 — Gerbang Rilis v1.0 AIO P661N

Metode: interogasi diri, sama seperti AUDIT-TOTAL-27NOV2026.md. Setiap jawaban HANYA dari bukti kode/dokumen dengan rujukan file:baris. Baca-saja — tidak ada kode diubah selama audit.
Objek audit: kode v1.0 (versionCode 100 / versionName "1.0", `app/build.gradle:15-16`) di `~/android-tools/build-app`.
Acuan: SPEC-LINECODE-IMPLEMENTASI.md, RISET-GELOMBANG-6-FULLRELEASE.md §3, gel6-da-session-readonly.md, hasil uji `hidden_files/v100-test/HASIL-UJI.txt` (407/407 PASS).

---

## 1. TANGGA LINECODE vs SPEC

### 1.1 Alamat & parameter 0x989
- PERTANYAAN: Apakah konstanta implementasi cocok dengan spec §1 (wdt 0x10007000, ptr_usbdl 0xDFE0, ptr_da 0xE4A0, cert 0x100A00, hw 0x989)?
- JAWABAN: Cocok semua. HW_CODE=0x989, WDT=0x10007000, PTR_USBDL=0xDFE0, PTR_DA=0xE4A0, CERT_ADDR=0x100A00, DA_PAYLOAD_ADDR=0x201000.
- BUKTI: `usb/LinecodeLogic.kt:29-34`; spec §1 tabel parameter.
- STATUS: TERBUKTI

### 1.2 Payload 612 byte + verifikasi hash
- PERTANYAAN: Apakah payload yang dikirim T2 benar-benar `mt6833_payload.bin` 612 byte dengan sha256 spec, dan apakah integritasnya diverifikasi di kode sebelum T2 boleh jalan?
- JAWABAN: Ya dua-duanya. Aset di disk: 612 byte, sha256 `921590545eadd986ebdb152e268afea672e0d0930c43a0b25c5743623569ef03` (diverifikasi ulang auditor dengan sha256sum langsung — cocok dengan spec §1 dan konstanta kode). Di aplikasi, `payloadVerified` = ukuran == 612 DAN sha256 == konstanta spec; tombol T2 `enabled` mensyaratkan `payloadVerified`, dan UI menampilkan teks pengunci bila gagal.
- BUKTI: `app/src/main/assets/mt6833_payload.bin` (sha256sum auditor); `usb/LinecodeLogic.kt:37-38`; `MainActivity.kt:4286-4298` (payloadBytes + payloadVerified), `MainActivity.kt:4757-4762` (teks terkunci), `MainActivity.kt:4776` (enabled T2).
- STATUS: TERBUKTI

### 1.3 Urutan primitif & trigger
- PERTANYAAN: Apakah urutan ctrl_sequence, da_read/da_write (spec §2.2/§2.4), dan trigger T2 (spec §3) diikuti persis?
- JAWABAN: Ya. GET_LINE_CODING 0xA1/0x21 len 7 + byte 0 → buffer 8; SET_LINE_CODING data = 8 byte line-coding + val u32 LE (12 byte); GET_DESCRIPTOR len 9 dengan wValue parameter; hasil transfer pemicu ditelan. daReadWrite: priming (register access addr 0 len 1 + read WDT+0x50, kegagalan ditelan) → urutan val dari `ctrlValsForOp` (0xE4A5..0xE4A7, lalu 0xE49E.. sesuai cabang alamat) → primitif 0xDA pada alamat efektif (alamat −0x40 untuk alamat ≥0x40). T2: baca ptr di 0xDFE0 → ptr_send = nilai +8 → tulis payload ke CERT_ADDR → tulis ptr_send dengan checkStatus=false → bukti objektif tulis-baca pola di CERT_ADDR+0x300 (di luar ekor payload 0x264 byte).
- BUKTI: `usb/BromClient.kt:386-420` (fetchLineCoding, ctrlSequence), `usb/BromClient.kt:461-482` (daReadWrite), `usb/LinecodeLogic.kt:50-64` (ctrlValsForOp, effectiveAddress), `usb/BromClient.kt:515-551` (linecodeT2).
- STATUS: TERBUKTI (kesesuaian ke spec; perilaku di perangkat tetap BELUM — lihat §6)

### 1.4 Titik berhenti T1 — apakah T1 bisa mencapai daWrite?
- PERTANYAAN: Apakah jalur UI Tahap 1 secara fisik mustahil mencapai daWrite?
- JAWABAN: Mustahil dari jalur T1. `linecodeT1()` hanya memanggil `daRead` dua kali; `daReadWrite` dengan data=null selalu mode 0 (baca). Grep seluruh kode: `daWrite(` hanya terdefinisi sekali dan dipanggil di 3 titik, semuanya di dalam `linecodeT2()`. Tidak ada pemanggil daWrite lain di MainActivity atau file lain.
- BUKTI: `usb/BromClient.kt:499-513` (linecodeT1), `usb/BromClient.kt:478-487` (mode dari data==null), grep `daWrite(` → definisi `BromClient.kt:484` + panggilan `BromClient.kt:526, 536, 541` (semua di linecodeT2).
- STATUS: TERBUKTI

### 1.5 Gerbang T2 — jalan pintas UI/state?
- PERTANYAAN: Adakah cara membuka T2 tanpa T1 lolos di sesi yang sama — lewat rotasi layar, mati proses, atau state tersimpan?
- JAWABAN: Tidak ditemukan. Tombol T2 mensyaratkan `LinecodeLogic.canRunT2(ladder)` = `t1Passed && !t2Passed`, plus client + handshakeOk + payloadVerified + dialog peringatan eksplisit. `ladder` adalah `remember` polos (bukan rememberSaveable, tidak ada persistensi ke disk/SharedPreferences untuk tangga). Rotasi: manifest menyatakan `configChanges="orientation|screenSize|keyboardHidden"` sehingga Activity tidak direkreasi — state UI, client, dan ladder hidup/mati bersama, tidak ada keadaan di mana ladder selamat tapi sesi hilang. Mati proses: SEMUA state (client, handshakeOk, hwCodeRead, ladder) gugur bersama — T2 terkunci lagi dari nol. `disconnect()` BROM mereset ladder + hwCodeRead secara eksplisit. hwCodeRead hanya diset dari hasil Tes Read-Only sesi berjalan.
- BUKTI: `usb/LinecodeLogic.kt:96-97` (canRunT2), `MainActivity.kt:4264` (ladder by remember), `app/src/main/AndroidManifest.xml:29` (configChanges), `MainActivity.kt:4306-4321` (disconnect mereset), `MainActivity.kt:4652` (hwCodeRead diset dari bacaan), `MainActivity.kt:4776` (enabled T2), `MainActivity.kt:5370-5420` (dialog peringatan T2).
- STATUS: TERBUKTI

### 1.6 Fallback wValue 0x02FF → 0x0200
- PERTANYAAN: Apakah fallback LUBANG-1 bisa menyembunyikan kegagalan asli?
- JAWABAN: Sebagian. Fallback hanya terpicu oleh vonis INCONCLUSIVE; vonis DEAD (dua bacaan 0) TIDAK memicu fallback, jadi kegagalan paling penting (bug mati) tidak bisa tertutup. Tetapi bila set primer inkonsisten (bacaan nonzero tak konsisten / sebagian gagal), seluruh T1 diulang dengan 0x0200 dan vonis akhir hanya dari set kedua — ambiguitas set primer hanya terlihat di log BromClient, tidak ditampilkan berdampingan di kartu vonis UI. Ini sesuai status LUBANG-1 di spec (variabel eksperimen yang diterima sadar), bukan pelanggaran spec.
- BUKTI: `MainActivity.kt:4711-4724` (fallback satu kali pada INCONCLUSIVE), `usb/LinecodeLogic.kt:57-62` (verdictT1: 0,0 = DEAD), SPEC §9 LUBANG-1.
- STATUS: SEBAGIAN (sesuai spec; catatan kejujuran tampilan)

---

## 2. ALLOWLIST SESI DA

### 2.1 Apakah sendCmd satu-satunya jalur kirim perintah sesi DA?
- PERTANYAAN: Buktikan dari kode bahwa tidak ada jalur lain mengirim opcode sesi DA, dan validasinya tidak bisa dilewati.
- JAWABAN: Invariant keamanannya utuh, tetapi klaim harfiahnya lebih kuat dari struktur kode. Transport sesungguhnya adalah `sendData` (private); `sendCmd` memvalidasi enum ke `validateCommand` sebelum memakai sendData. Namun `syncSession()` mengirim SETUP_ENVIRONMENT dan SETUP_HW_INIT_PARAMS dengan memanggil `sendData(listOf(le32(code), …))` LANGSUNG, melewati sendCmd/validateCommand. Kedua kode itu tetap konstanta enum compile-time (`DaSessionLogic.Cmd`), `sendData`/`writePacket`/`writeRaw` semuanya private, dan tidak ada input UI yang dapat menjadi opcode — jadi perintah di luar allowlist tetap mustahil terkirim, hanya saja jaring validasi kedua tidak mencakup dua perintah setup itu. Jalur Kirim DA klasik TIDAK berbagi kode sesi: ia memakai BromClient (protokol BROM 0xD7/0xD5), kelas terpisah dari DaSessionClient. Satu-satunya controlTransfer di DaSessionClient di luar protokol paket adalah SET_CONTROL_LINE_STATE CDC saat open (0x21/0x22) — bukan perintah DA.
- BUKTI: `usb/DaSessionClient.kt:191-198` (sendCmd + validasi), `usb/DaSessionClient.kt:269-276` (syncSession via sendData langsung), `usb/DaSessionClient.kt:88-120` (writeRaw/readExact private), `usb/DaSessionClient.kt:77` (controlTransfer CDC), `usb/DaSessionLogic.kt:42-61` (enum Cmd), `usb/DaSessionLogic.kt:64-82` (BLACKLISTED_CODES + validateCommand), `usb/BromClient.kt:302-375` (jalur klasik terpisah).
- STATUS: SEBAGIAN (invariant TERBUKTI; klaim "satu-satunya" perlu dilunakkan menjadi "satu-satunya transport, semua opcode konstanta enum")

### 2.2 Apakah enum bisa ditambah dari UI?
- PERTANYAAN: Adakah jalan bagi UI/pengguna menyuntikkan opcode (mis. lewat enum yang bisa ditambah, angka mentah dari input, atau file)?
- JAWABAN: Tidak ada. Semua pemanggil sendCmd di kode memakai konstanta `DaSessionLogic.Cmd.*` tertulis; tidak ada `cmdFromCode`/parsing opcode dari input pengguna di jalur UI (cmdFromCode hanya dipakai harness/audit). Perintah tulis DA (DOWNLOAD 0x010001, WRITE_DATA 0x010004, FORMAT, WRITE_EFUSE) tidak ada di enum sama sekali.
- BUKTI: grep `sendCmd(` → semua panggilan internal DaSessionClient dengan konstanta enum (`DaSessionClient.kt:201-202, 217-218, 332, 380, 419`); `usb/DaSessionLogic.kt:42-61`.
- STATUS: TERBUKTI

---

## 3. PATCH DA2 & IKAT HASH

### 3.1 Batas region patch
- PERTANYAAN: Apakah fungsi patch menambal semua kemunculan konstanta anti-rollback di DA2 saja, tidak menyentuh DA1, dan apakah "DA2" di kode adalah region yang benar dari parser kontainer (bukan tebakan offset)?
- JAWABAN: Ya. Region dipilih dari hasil `parseContainer` berdasarkan alamat muat: DA1 = region ber-addr 0x200000, DA2 = region ber-addr 0x40000000 pada entri yang juga punya DA1 — bukan offset paten (offset spec 0x39DC/0x553F4 muncul dari parser yang sama). `patchAntiRollbackAll` berjalan hanya atas byte DA2; DA1 hanya ditulis pada slot hash (ikat §4.3 spec) sepanjang digest. Harness v100 memverifikasi terhadap berkas nyata MT6833_2.bin: konstanta muncul 2× di DA2 (semua ditambal) dan 1× di DA1 (tidak disentuh patch anti-rollback), verifyBinding asli = true, pasangan ter-patch ter-ikat ulang dan terverifikasi.
- BUKTI: `usb/DaPatchLogic.kt:44-62` (extractDa2 via parser), `usb/DaInspectorLogic.kt:352-368` (extractDa1 via parser), `usb/DaPatchLogic.kt:100-110` (patchAntiRollbackAll), `usb/DaPatchLogic.kt:196-232` (preparePatchedPair), `hidden_files/v100-test/HASIL-UJI.txt` (verifikasi berkas nyata).
- STATUS: TERBUKTI

### 3.2 Ikat identitas file DA — apa yang terjadi bila user memilih file DA lain?
- PERTANYAAN: Apakah tangga mengikat file DA ke hash MT6833_2.bin terverifikasi (fd05df0a…), atau menerima file lain secara diam-diam?
- JAWABAN: **Tidak diikat — ini lubang paling material di v1.0.** Konstanta `EXPECTED_CONTAINER_SHA256` didefinisikan di DaPatchLogic tetapi grep seluruh kode menunjukkan NOL pemakai selain definisinya. `daPair = preparePatchedPair(daBytes)` menerima kontainer AllInOne MANA PUN yang strukturnya cocok (punya region 0x200000 + 0x40000000) — termasuk MT6833_1.bin (Transsion 2023) dan berpotensi kontainer MT6833 vendor lain — tanpa peringatan apa pun; selama pair != null, Kirim DA tangga mengirim DA1 ter-patch dari file itu dan T3b meng-upload DA2-nya. Spec §6 menetapkan syarat masuk Tahap 3: "DA = MT6833_2.bin hash terverifikasi fd05df0a…" — syarat itu tidak diimplementasikan. Satu-satunya penyebutan hash ada di teks error bila pair == null, yang justru tidak terpicu untuk file struktural-cocok yang salah.
- BUKTI: `usb/DaPatchLogic.kt:33-34` (konstanta), grep `EXPECTED_CONTAINER_SHA256` → hanya `DaPatchLogic.kt:33`; `MainActivity.kt:4302` (daPair tanpa cek hash), `MainActivity.kt:4949-4955` (teks error T3b menyebut hash), SPEC §6 baris Tahap 3.
- STATUS: GAGAL (syarat spec tidak ditegakkan)

---

## 4. BACKUP NVRAM/NVDATA

### 4.1 Gerbang T3b
- PERTANYAAN: Apakah Backup benar-benar hanya bisa jalan sesudah T3b lolos, ditelusur dari state-nya?
- JAWABAN: Di dalam satu sesi DA yang tak terputus: ya — tombol mensyaratkan `daSession != null && LinecodeLogic.canBackup(ladder)` = t3bPassed, dan t3bPassed hanya diset sesudah PGPT terparse-CRC. TETAPI ada kebocoran batas sesi: `disconnectDaSession()` TIDAK mereset ladder (berbeda dengan disconnect() BROM yang mereset). Sesudah T3b lolos, user bisa memutuskan sesi DA, menyambung sesi DA BARU (bahkan ke perangkat/DA lain yang sedang mode DA), dan tombol Backup langsung terbuka karena t3bPassed masih hidup di state layar. Maksud desain "hanya bila sesi T3b hidup" tidak ditegakkan pada pergantian sesi DA.
- BUKTI: `MainActivity.kt:5034` (enabled Backup), `usb/LinecodeLogic.kt:108-109` (canBackup), `MainActivity.kt:4324-4334` (disconnectDaSession tanpa reset ladder), bandingkan `MainActivity.kt:4319` (disconnect BROM mereset).
- STATUS: SEBAGIAN (lubang konsistensi gerbang — lihat daftar lubang #2)

### 4.2 Ukuran/partisi: dari PGPT atau angka paten?
- PERTANYAAN: Apakah ukuran backup dibaca dari PGPT terbaca atau ada angka paten?
- JAWABAN: Bukan angka paten — dan juga bukan dari PGPT. `uploadPartition(name)` menanyakan ukuran ke DA (jawaban u64 sesudah status), membatasi kewajaran ≤512 MB, lalu membaca sebanyak itu. Nama partisi ("nvram"/"nvdata") adalah konstanta UI. Kelemahan kecilnya: nama tidak dicocokkan silang ke `pgptEntries` yang sudah terbaca di T3b — aplikasi mempercayai jawaban DA atas nama itu (DA yang sah menjawab PARTITION_NOT_FOUND untuk nama tak ada, jadi risikonya rendah).
- BUKTI: `usb/DaSessionClient.kt:377-411` (uploadPartition), `MainActivity.kt:5018-5050` (tombol backup per nama).
- STATUS: TERBUKTI (dengan catatan rendah)

### 4.3 Jalur restore tersembunyi?
- PERTANYAAN: Adakah jalur menulis/mengembalikan nvram/nvdata di seluruh kode?
- JAWABAN: Tidak ada. Tidak ada perintah tulis DA di enum allowlist (DOWNLOAD/WRITE_DATA tidak ada), tidak ada fungsi restore nvram/nvdata, dan teks UI menyatakan "Hanya backup: TIDAK ada restore, TIDAK ada tulis IMEI." Backup mengalir satu arah: DA → memori → file SAF pilihan user + catatan History berisi SHA-256.
- BUKTI: `usb/DaSessionLogic.kt:42-61` (enum tanpa perintah tulis), `MainActivity.kt:4441-4462` (backupSaver menulis file), `MainActivity.kt:5013-5016` (teks UI).
- STATUS: TERBUKTI

---

## 5. KLAIM UI v1.0

### 5.1 Teks red state vs §3 gelombang 6
- PERTANYAAN: Apakah teks Diagnosis Brick untuk red state sesuai rumusan tiga bagian gelombang 6 §3?
- JAWABAN: Sesuai, nyaris kata-per-kata. Kelas LOCK (obat bernama: AMT + unlock ulang Android Utility, keyakinan sedang; full flash fastboot dinyatakan tidak bisa karena fastboot menolak tulis saat locked), kelas VBMETA-unlocked (full flash stok = "teori kuat, BUKAN terbukti", nol kasus bernama P661N), kelas TAK TERATASI (kasus Harold M. Serrano disebut), dan Lock BL ditulis sebagai PENCEGAHAN di appNote. sourceClass menyebut dasarnya dengan jujur (4 kasus laporan diri XDA, nol pulih via full flash fastboot).
- BUKTI: `usb/BrickDiagnosisLogic.kt:65-73`; RISET-GELOMBANG-6-FULLRELEASE.md §3.
- STATUS: TERBUKTI

### 5.2 Kartu info versi firmware
- PERTANYAAN: Apakah rantai, ukuran, dan tanggal di kartu Info Versi cocok dengan sumber (gelombang 4 + koreksi kanal tracker)?
- JAWABAN: Cocok. Rantai V80→V87 (423,8 MB) →V124 (1.479 MB) →V437 (326,8 MB) →V612 (582,6 MB) →V631 (88,5 MB) →V641 (99,6 MB) →V660 (99,9 MB, Agu 2025) — sama dengan angka gelombang 4 plus langkah terakhir dari @TranssionUpdatesTracker; NOTE menyatakan rantai berakhir di V660, tidak ada from-V660/V7xx/full OTA, dicek 27 Nov 2026; fingerprint V660 cocok dengan config prober gelombang 4; KERNEL_NOTE (V124 = 4.19, V612+ = 5.10) cocok dengan temuan grup.
- BUKTI: `usb/FirmwareInfoLogic.kt:22-43`; RISET-GELOMBANG-4.md (rantai + fingerprint); `MainActivity.kt:5255-5280` (kartu UI menyebut "dicek 27 Nov 2026").
- STATUS: TERBUKTI

### 5.3 Label slot aktif T3b
- PERTANYAAN: Apakah label "belum terverifikasi" untuk slot aktif dari misc masih ada?
- JAWABAN: Masih ada, di dua tempat: doc parser ("definisi mtkclient; label 'belum terverifikasi di P661N'") dan teks hasil T3b di UI yang menyatakan "definisi mtkclient @0x800, belum terverifikasi di P661N" bila tak terbaca; bila terbaca, tampil sebagai "Slot aktif (dari misc): _a/_b" tanpa klaim lebih.
- BUKTI: `usb/DaSessionLogic.kt:324-340` (parseActiveSlot), `MainActivity.kt:4973-4979` (teks hasil T3b), `MainActivity.kt:5005-5007` (tampilan slot).
- STATUS: TERBUKTI

### 5.4 Klaim tangga secara umum
- PERTANYAAN: Adakah teks tangga/backup yang melebihi bukti (menjanjikan akan bekerja)?
- JAWABAN: Tidak ditemukan janji berlebih. Kepala layar BROM: "Belum pernah dijalankan ke P661N sungguhan." T1/T2/T3a/T3b semua berlabel [Riset]/[Belum teruji di HP]; T3a secara eksplisit menyatakan "PGPT TIDAK dijanjikan di 3a"; dialog T2 menyatakan "BELUM pernah teruji di HP mana pun". Satu catatan posisi: seksi "Kirim Download Agent" duduk di dalam alur tangga dan teksnya menyebut "Anak tangga sesudah Linecode Tahap 2", tetapi tombolnya sendiri TIDAK digerbang t2Passed — yang digerbang hanyalah cabang payload ter-patch dan pembukaan T3a (lihat 5.5).
- BUKTI: `MainActivity.kt:4566-4572, 4690-4696, 4752-4756, 4858-4865, 5333-5363`.
- STATUS: TERBUKTI (dengan catatan 5.5)

### 5.5 Kirim DA klasik di dalam tangga
- PERTANYAAN: Apakah Kirim DA klasik bisa jalan tanpa T2, dan apakah itu melanggar desain tangga?
- JAWABAN: Bisa — tombol Kirim DA aktif dengan syarat client + handshakeOk + file dipilih saja, sama seperti v0.26/v0.27. Yang digerbang t2Passed: (a) pengiriman DA1 TER-PATCH (tanpa T2 selalu DA1 klasik hasil ekstrak — jadi DA modifikasi tidak pernah dikirim ke BROM yang belum ter-defuse), dan (b) pembukaan gerbang T3a (daJumped hanya diset bila jumpedOk && t2Passed). Dialog konfirmasi menyatakan cabang aktifnya dengan jujur. Ini kelanjutan desain lama yang disengaja, bukan jalan pintas ke kemampuan baru — tetapi posisi visualnya di tengah tangga bisa dibaca user sebagai terkunci-padahal-tidak.
- BUKTI: `MainActivity.kt:4843-4852` (enabled Kirim DA), `MainActivity.kt:5299-5310` (ladderNote dialog), `MainActivity.kt:5333-5337` (cabang kirim), `MainActivity.kt:5360-5363` (daJumped digerbang t2Passed).
- STATUS: SEBAGIAN (aman secara kemampuan; catatan kejujuran posisi UI)

---

## 6. REGRESI AUDIT #1 (sekilas, titik yang diperiksa ulang)

### 6.1 Preloader dari semua jalur
- JAWABAN: Tetap mustahil pada titik yang diperiksa: daftar flash manual tanpa preloader; Scatter mengunci preloader permanen (PRELOADER_LOCKED, tanpa sakelar); Cara Grup tidak mem-flash preloader; jalur Linecode/DA baru tidak punya perintah tulis flash sama sekali (allowlist §2). Jalur baru v1.0 tidak menambah permukaan tulis fastboot apa pun.
- BUKTI: `MainActivity.kt:1074-1077` (FLASH_PARTITIONS), `usb/ScatterLogic.kt:384-388`, `usb/GroupMethodLogic.kt:28`, `usb/DaSessionLogic.kt:42-61`.
- STATUS: TERBUKTI

### 6.2 Kirim DA klasik memeriksa status akhir
- JAWABAN: Tetap. sendDa mengekstrak DA1 + sig_len region dan sendDaImage hanya mengembalikan true bila status akhir BROM terbaca dan 0x0000; jawaban akhir tak terbaca = gagal jujur. (Catatan lama yang masih berdiri: jumpDa membaca balasan sebagai status u16==0, sedangkan spec §5 menyebut balasan dword harus sama dengan alamat — warisan v0.26, belum terverifikasi perangkat dua arah; uji perangkat pertama yang memutuskannya.)
- BUKTI: `usb/BromClient.kt:276-375` (sendDa/sendDaImage), `usb/BromClient.kt:302-308` (jumpDa), SPEC §5.
- STATUS: TERBUKTI (dengan catatan jumpDa)

### 6.3 Gerbang Lock BL + ODM & verifikasi product
- JAWABAN: Utuh. gfDoneOk/gfOdmComplete hidup seperti v0.27 (diset dari hasil Cara Grup, direset saat ganti folder), blocker ODM_UNVERIFIED tampil, jalur pernyataan manual tetap ada. verifyTargetOrAbort masih dipanggil di 8 titik tulis (Up FW, Cara Grup + resume, Scatter + resume, manual, UBL, Lock BL).
- BUKTI: `MainActivity.kt:1377-1382, 2259-2263, 3404-3475`; `usb/GroupMethodLogic.kt:263-271`; grep `verifyTargetOrAbort` → definisi `MainActivity.kt:1521` + 8 pemanggil.
- STATUS: TERBUKTI

### 6.4 Persistensi sesi — apakah langkah tangga tercakup?
- JAWABAN: TIDAK tercakup FlashSession. start/step/end FlashSession hanya dipanggil wizard fastboot (Up FW, Cara Grup, Scatter + langkah super/erase terkait). Langkah tangga (T1, T2, Kirim DA tangga, T3a, T3b, Backup) hanya dicatat ke History (permanen, per tahap selesai). Akibatnya kartu Home "Sesi flash terputus" (yang membaca flash-session.jsonl) tidak akan menampilkan sesi tangga yang terputus di tengah — mis. host mati sesudah T2 sebelum Kirim DA.
- BUKTI: grep `FlashSession.` → `MainActivity.kt:1968, 2027-2257, 2307-2639` (semua wizard fastboot) + pembaca Home `MainActivity.kt:306, 4098, 4128`; History.record untuk tangga di `MainActivity.kt:4731, 4907, 4982, 5399-5405, 4453`.
- STATUS: SEBAGIAN (kesenjangan cakupan, bukan regresi perilaku)

---

## 7. PEMENSIUNAN JALUR LAMA "Flash Full Firmware"

- PERTANYAAN: Apakah runner lama benar-benar hilang (0 referensi), adakah state/dialog yatim, dan apakah Riwayat lama tetap terbaca?
- JAWABAN: Runner hilang. Grep `showFullFirmware` dan `ffConfirm` = 0 di kode; sisa sebutan "Flash Full Firmware" hanya komentar penanda pemensiunan dan satu rujukan komentar di GroupMethodLogic. Tidak ditemukan dialog/state yatim dari jalur itu (state folder bersama yang dulu dipakai kini milik konsolidasi Full Flash v0.30). Riwayat lama tetap terbaca: format History label-agnostik (epoch|aksi|detail|ok), parser menerima aksi apa pun termasuk "Flash Full Firmware".
- BUKTI: grep `showFullFirmware|ffConfirm` → 0; `MainActivity.kt:1151, 1342-1352` (komentar pemensiunan); `usb/History.kt:42-53` (read).
- STATUS: TERBUKTI

---

## DAFTAR LUBANG (terurut keparahan)

1. **TINGGI — Identitas file DA tangga tidak diikat hash terverifikasi.** `EXPECTED_CONTAINER_SHA256` mati (0 pemakai). Tangga menerima kontainer AllInOne struktural-cocok mana pun sebagai pasangan ter-patch (MT6833_1.bin, berpotensi kontainer MT6833 vendor lain) tanpa peringatan — melanggar syarat masuk Tahap 3 spec §6. Perbaikan kecil: bandingkan sha256 file pilihan ke konstanta itu sebelum `daPair` dipakai tangga; file lain tetap boleh untuk Kirim DA klasik dengan label jelas. (§3.2)
2. **SEDANG — Gerbang Backup bocor di batas sesi DA.** `disconnectDaSession()` tidak mereset ladder → Backup terbuka di sesi DA baru tanpa T3b di sesi itu. Perbaikan: reset ladder (atau minimal t3bPassed) saat sesi DA diputus/diganti. (§4.1)
3. **SEDANG-RENDAH — Klaim allowlist lebih kuat dari struktur.** Dua perintah setup sesi dikirim via sendData langsung, melewati sendCmd/validateCommand. Invariant aman (opcode = konstanta enum, transport private), tapi lunakkan klaim di kode/dokumen menjadi "satu transport, semua opcode konstanta enum", atau lewatkan keduanya lewat sendCmd. (§2.1)
4. **SEDANG-RENDAH — Langkah tangga tidak masuk FlashSession.** Sesi tangga terputus tidak muncul di kartu "Sesi flash terputus" Home; hanya History yang mencatat tahap selesai. (§6.4)
5. **RENDAH — Vonis fallback wValue menyembunyikan ambiguitas set primer dari kartu UI** (hanya ada di log). Sesuai LUBANG-1 spec; DEAD tidak tertutup fallback. (§1.6)
6. **RENDAH — Kirim DA klasik tidak digerbang tangga secara visual** — aman secara kemampuan (DA ter-patch & T3a tetap digerbang t2Passed), tetapi posisinya di tengah tangga bisa disalahbaca sebagai terkunci. (§5.5)
7. **RENDAH — Backup mempercayai nama partisi ke DA tanpa cocok-silang PGPT terbaca; jumpDa membaca balasan sebagai status u16 vs spec dword==alamat** (warisan v0.26, menunggu vonis perangkat). (§4.2, §6.2)

## VONIS

**RILIS DENGAN CATATAN** — tidak ada lubang yang memberi aplikasi kemampuan menulis di luar desain (T1 terbukti read-only secara fisik, allowlist invariant utuh, patch DA2 parser-benar dan terverifikasi berkas nyata, gerbang T2 tanpa jalan pintas state), tetapi satu syarat spec yang material belum ditegakkan — ikat hash file DA tangga (lubang #1) — dan gerbang Backup bocor di batas sesi DA (lubang #2); keduanya perbaikan kecil yang sebaiknya masuk sebelum tangga Linecode dinyatakan siap uji perangkat, sementara seluruh tangga tetap berstatus jujur BELUM TERUJI DI PERANGKAT di UI maupun dokumen ini.
