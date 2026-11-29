# RISET GELOMBANG 6 — SISA RISET WEB (PENUTUPAN ANTREAN LAMA)
### Itel P55 5G (P661N, MT6833 / Dimensity 6080) — untuk AIO P661N Brick Rescue App
Tanggal akses semua sumber: **27 November 2026** (±21.03–21.10 WIB) · Baca-saja · Prober TIDAK dijalankan · Firmware TIDAK diunduh · Tidak ada jalur login yang dicoba

Gelombang ini menutup lima sisa antrean dari gelombang 3–4: (a) status terbaru transsion-ota-prober, (b) bukti bernama RED STATE di Transsion MT6833, (c) kanal Telegram @itelp555gcustomrom, (d) isi paket MEGA V680 Hovatek, (e) video Bugjaeger force-fastboot ±2:25. Setiap item berakhir dengan status: **TERBUKTI** / **TERTUTUP-MATI** / **BUNTU-DENGAN-BUKTI**.

---

## (a) OTA PROBER — tidak ada rilis "from V660", tidak ada entri P661N baru — **TERBUKTI (negatif)**

Diperiksa 27 Nov 2026 malam lewat tiga jalur independen (API publik GitHub, halaman rilis GitHub dengan filter `?q=P661N`, dan raw file config):

1. **Repo lama `ramabondanp/transsion-ota-prober-old`:**
   - Halaman rilis terfilter P661N (https://github.com/ramabondanp/transsion-ota-prober-old/releases?q=P661N) menampilkan **tepat 6 rilis P661N yang sama** seperti yang dipanen Gelombang 4 — yang terakhir adalah transisi V631 → **V641** (15 Mei 2025). **Tidak ada rilis "from V660" dan tidak ada rilis P661N ketujuh.**
   - Rilis terbaru repo secara keseluruhan (API `releases?per_page=15`, urutan menurun) bertanggal **31 Oktober 2025** (perangkat X6861/X6838/dll.) — artinya repo lama **tidak menerbitkan rilis apa pun sejak 31 Okt 2025**, jadi juga tidak ada yang baru "sejak 27 Nov sore".
   - `configs/config-P661N.yml` dibaca ulang mentah (raw.githubusercontent.com, 27 Nov 2026): **tidak berubah** — `incremental: "250723V660"`, `product: "P661N-GL"` — posisi probe tetap "mencari OTA dari V660", persis seperti Gelombang 4.
2. **Repo baru `ramabondanp/transsion-ota-prober`:**
   - Halaman rilisnya (https://github.com/ramabondanp/transsion-ota-prober/releases) menjawab: **"There aren't any releases here"** — repo baru memang tidak memakai GitHub Releases sama sekali.
   - Direktori `configs/` repo baru (API contents) tetap **tidak memuat entri P661N** (hasil filter P661N = `[]`), konsisten dengan Gelombang 4.
3. **Catatan metode:** API publik GitHub beberapa kali menjawab `API rate limit exceeded` (kuota anonim IP bersama habis) untuk endpoint commits — karena itu vonis di atas bertumpu pada endpoint releases yang berhasil terbaca + halaman HTML rilis terfilter + raw config, tiga sumber yang saling menguatkan. Prober **tidak dijalankan** (sesuai perintah tugas).

**Vonis (a): TERBUKTI — keadaan tidak berubah sejak Gelombang 4.** Rantai OTA tertangkap tetap berhenti di V641; config tetap menunjuk V660; tidak ada rilis/entri P661N baru per 27 Nov 2026. Dampak ke aplikasi: nol perubahan — data kurasi firmware resmi Gelombang 4 §1.3 tetap yang terbaru.

---

## (b) RED STATE di Transsion MT6833 — bukti bernama: 4 kasus, NOL yang pulih lewat full flash fastboot — **TERBUKTI (dengan koreksi nuansa untuk Diagnosis Brick v0.28)**

Pertanyaan yang diuji: adakah kasus **bernama** perangkat Transsion MT6833 (P661N / Infinix Note 30 5G / Tecno sejawat) yang RED STATE lalu **pulih lewat full flash stok via fastboot** (kedua slot + super + vbmeta stok)? **Jawaban: tidak ditemukan satu pun.** Yang ditemukan justru pola sebaliknya, plus satu jalur pemulihan kedua yang bukan AMT dan bukan full flash.

### Kasus 1 — Infinix Note 30 5G (X6711, MT6833) — pulih via AMT, fastboot TERBUKTI mati
- **Sumber:** XDA thread-4694239, OP **C4huz_0**, Sep 2024 — https://xdaforums.com/t/it-is-my-phone-brick-after-relock-bootloader.4694239/
- **Penyebab:** root → unroot dengan flash `boot.img` + `super.img` via fastboot (mengikuti video YouTube flash stok via fastboot) → **relock bootloader** → RED STATE + bootloop.
- **Kenapa fastboot tidak bisa menolong:** fastboot masih bisa dimasuki, tetapi perangkat dalam keadaan **locked** — perintah unlock ditolak: `FAILED (remote: 'Unlock operation is not allowed')`. Flashing apa pun mustahil dari fastboot. Upaya unlock via mtkclient dibahas panjang di thread (moderator alecxs: *"red state is caused by locked bootloader. if you unlock it, it's gone"*) tetapi tidak membuahkan hasil yang dilaporkan.
- **Hasil akhir:** OP menyunting postingnya: *"@TechySkills — He is the one who helps. Unbrick my device. He helped me with the AMT tool."* → **pulih via AMT** (tool auth server berbayar), bukan fastboot.

### Kasus 2 — Infinix Note 30 5G (MT6833) — klaim pulih via FORCE-FASTBOOT + UNLOCK ULANG (bukan full flash)
- **Sumber:** XDA thread-4665438, OP **SnowwyXD**, Apr 2024 — https://xdaforums.com/t/my-phone-is-brick-after-relocking-the-bootloader.4665438/
- **Penyebab:** relock bootloader (setelah sempat custom ROM/root, lalu kembali ke ROM stok untuk update patch keamanan) → RED STATE, bootloop tiap 5 detik, tombol tidak bisa masuk fastboot/recovery, USB terus rekonfigurasi.
- **Yang gagal:** SP Flash Tool — `STATUS_BROM_CMD_SEND_DA_FAIL (0xC0060003)`.
- **Hasil akhir (klaim OP di posting pertamanya, hasil suntingan):** *"NOW I CAN FIX IT WITH 'ANDROID UTILITY FORCE TO FASTBOOT MODE AND UNLOCK BOOTLOADER AGAIN'"* — yaitu: perangkat dipaksa masuk fastboot dari mode preloader oleh Android Utility (PC), lalu **bootloader di-unlock ulang**; red state hilang karena penyebabnya memang status lock di atas partisi yang tidak lolos verifikasi. **Tidak ada full flash yang dilakukan.**
- **Kelas bukti:** laporan diri satu orang, tanpa log/tangkapan layar hasil akhir di halaman yang terbaca — keyakinan **sedang**. Tetapi mekanismenya koheren dengan pernyataan moderator di Kasus 1 (red state jenis ini = fungsi status lock; unlock ulang menghapusnya).

### Kasus 3 — itel P55 5G (P661N) — RED STATE, semua tool gratis GAGAL, tidak teratasi di thread
- **Sumber:** komentar **Harold M. Serrano** di XDA thread-4694239 (utas yang sama dengan Kasus 1).
- **Penyebab:** secara tidak sengaja **mengaktifkan kembali OEM unlocking** di Developer Settings (dan tidak bisa mematikannya lagi) → setelah restart: RED STATE.
- **Yang dicoba dan gagal semuanya:** MTK Auth Bypass Tool, SP Flash Tool, MTK Bypass Utility, MTKClient — *"All of them can't fix."* Berminggu-minggu tanpa solusi di thread; tidak ada laporan full flash fastboot (perangkat locked, jadi jalur itu bahkan tidak bisa dicoba).
- **Hasil akhir:** tidak teratasi dalam sumber yang terbaca.

### Kasus 4 — itel P55 5G (P661N, build V660) — RED STATE dilaporkan pulih, METODE TIDAK DISEBUT
- **Sumber:** XDA, thread oleh **bomi.gg**, 29 Okt 2025, **0 balasan** — judul: *"I want to root my itel P55 5G (P661N-H334IJKLN-T-GL-250723V660) again after it got a red state"* (terindeks di https://xdaforums.com/tags/red-state/ ; URL utas langsung tidak tertangkap hasil pencarian — hanya halaman tag/daftar yang mengutipnya).
- **Penyebab:** **mematikan OEM unlocking selagi perangkat dalam keadaan rooted** → hard brick red state.
- **Hasil akhir:** OP menyatakan perangkatnya *"got it back fixed"* dan stabil (tidak ada tanda DL image fail) — **tetapi tidak menyebut metode sama sekali**, dan tidak ada satu pun balasan yang menanyakan/mengonfirmasi.
- **Kelas bukti:** paling tipis — satu laporan diri, tanpa metode, tanpa saksi. Ini satu-satunya kasus P661N red state yang "pulih" di luar AMT, dan ia **tidak bisa dipakai** untuk menyimpulkan jalur apa pun.

### Kasus pendukung (di luar MT6833, hanya pola — TIDAK dihitung sebagai bukti MT6833)
- **Tecno Camon 20 (CK6, MT6768)** — XDA, sdsboot, Jun 2024: red state + bootloop, fastboot terkunci tidak bisa unlock, SP Flash terhalang SLA/DAA, unlock via mtkclient gagal. Pola identik, SoC berbeda.
- **MTK Revvl 6 5G (MT6833, T-Mobile — bukan Transsion)** — Hovatek thread-31664, user NinjaAdmin: dm-verity/red state diperbaiki dengan `fastboot oem cdms` + flash vbmeta `--disable-verity --disable-verification`. **Konteksnya berbeda secara menentukan:** perangkat itu bisa boot ke ADB/fastboot dalam keadaan **tidak terkunci** — ini kelas "red state karena vbmeta pada perangkat unlocked", bukan kelas relock.

### Pembedaan dua kelas red state (jawaban atas sub-pertanyaan tugas)
- **Kelas A — red state karena status lock (relock / OEM-unlock dimatikan di atas partisi termodifikasi):** musuh sebenarnya adalah **lock**, bukan isi partisi. Pemulihan bernama yang terdokumentasi: (i) **AMT** (Kasus 1), (ii) **force-fastboot + unlock ulang** (Kasus 2, keyakinan sedang). Full flash fastboot **tidak pernah** jadi jalan keluar di kelas ini karena flashing ditolak selama locked.
- **Kelas B — red state/verity karena vbmeta pada perangkat yang MASIH unlocked:** bisa pulih via fastboot (flash vbmeta stok / disable-verification) — tetapi bukti bernama MT6833-nya berasal dari perangkat non-Transsion (Revvl 6 5G); untuk Transsion MT6833 tidak ditemukan kasus bernama kelas B yang terpisah dari kelas A.
- **Kelas C — red state yang diselesaikan via BROM/DA bertanda tangan (SP Flash/AMT):** Kasus 1 (AMT) adalah satu-satunya penyelesaian BROM bernama di MT6833 Transsion; SP Flash justru tercatat **gagal** di Kasus 2 (`0xC0060003`) dan Kasus 3 — konsisten dengan seluruh gelombang sebelumnya (DA publik mati di DAA).

### Vonis (b) & koreksi untuk Diagnosis Brick v0.28
- **Seberapa tipis buktinya — dikatakan eksplisit:** total basis bukti bernama untuk red state Transsion MT6833 di seluruh web yang terjangkau = **4 kasus** (2× Infinix Note 30 5G, 2× P661N), semuanya **laporan diri di satu forum (XDA)**, tanpa satu pun log tool, video proses, atau verifikasi pihak ketiga. Tidak ada kasus dari Hovatek/GSMForum/blog teknisi/YouTube yang memenuhi syarat "bernama + urutan flash persis + hasil akhir" untuk perangkat ini.
- **Klaim v0.28 "red state hanya bisa AMT" — arahnya BENAR tetapi terlalu mutlak.** Koreksi yang didukung bukti: (1) tidak ada satu pun kasus red state MT6833 Transsion yang pulih lewat **full flash fastboot** — bagian itu aman dipertahankan, bahkan diperkuat (di Kasus 1 flash fastboot-lah yang menjadi *penyebab* jebakan relock-nya); (2) tetapi ada **satu jalur kedua yang bernama**: force-fastboot dari preloader + **unlock ulang** (Kasus 2) untuk red state kelas lock — relevan langsung dengan fitur Force Fastboot aplikasi kita; (3) ada satu kasus P661N yang pulih dengan metode **tidak diungkap** (Kasus 4), jadi kata "hanya" sebaiknya diganti: *"red state (kelas lock) terbukti pulih lewat AMT; satu laporan mengklaim pulih lewat force-fastboot + unlock ulang; tidak pernah terbukti pulih lewat full flash fastboot."*

---

## (c) Kanal @itelp555gcustomrom — pratinjau publik TIDAK ADA — **BUNTU-DENGAN-BUKTI**

- URL yang dicoba (27 Nov 2026): https://t.me/s/itelp555gcustomrom — endpoint pratinjau web resmi Telegram.
- **Yang dikembalikan halaman, persis:** hanya halaman stub kontak — judul *"Telegram: Contact @itelp555gcustomrom"* dan satu baris teks: *"If you have **Telegram**, you can contact @itelp555gcustomrom right away."* **Nol postingan, nol daftar isi, nol tautan berkas.**
- Artinya: kanal ini tidak menyediakan pratinjau web publik (kanal privat, atau pratinjau dinonaktifkan). Inventarisasi isi (recovery/ROM/DA/firmware) **tidak bisa dilakukan** dari web publik.
- Sesuai perintah tugas: berhenti di sini — **tidak ada jalur login yang dicoba.**

**Vonis (c): BUNTU-DENGAN-BUKTI.** Isi kanal hanya bisa dilihat dari dalam Telegram oleh anggota — di luar jangkauan riset web baca-saja.

---

## (d) MEGA V680 Hovatek — metadata TERBUKTI terbaca via API publik; isi arsip tetap tertutup TANPA unduhan — **TERBUKTI (metadata) / TERTUTUP oleh desain (isi)**

### Langkah 1 — tautan asli ternyata disamarkan Hovatek, dan berhasil dibuka samarnya
- Halaman thread-49811 (https://www.hovatek.com/forum/thread-49811.html) menampilkan tautan sebagai teks terpotong: `https://mega.nz/file/BspWSS4C#HEINknZ_0M...mbT_jsCLFY` — baik di teks halaman maupun di HTML mentahnya, kunci ditampilkan elipsis.
- Tetapi atribut `href` tautan itu adalah URL redirect Hovatek yang memuat target dalam **base64**: `hovatek.com/redirectcode.php?link=aHR0cHM6Ly9tZWdhLm56L2ZpbGUvQnNwV1NTNEMjSEVJTmtuWl8wTWlrOEFJZU9ydTRQeWtNT1lzY29YZ0NobWJUX2pzQ0xGWQ==` — didekode menjadi tautan MEGA utuh:
  **`https://mega.nz/file/BspWSS4C#HEINknZ_0Mik8AIeOru4PykMOYscoXgChmbT_jsCLFY`**
- Penting: ini tautan **`/file/` (satu berkas)**, bukan `/folder/` — jadi konsep "daftar isi folder" tidak berlaku; yang bisa dibaca tanpa unduhan hanyalah metadata berkasnya.

### Langkah 2 — API publik MEGA menjawab (tanpa mengunduh satu byte pun isi)
- Permintaan: `POST https://g.api.mega.co.nz/cs` dengan `[{"a":"g","g":1,"p":"BspWSS4C"}]`.
- Respons persis (dipotong pada URL unduh sementaranya — sengaja TIDAK dipakai):
  `[{"s":4409916421,"at":"whDYJ2z6xURSvFDL59iF3SwKnQU7XLlsthDHIkmNThez5j4f0-…","msd":1,"g":"http://gfs270n486.userstorage.mega.co.nz/dl/…","fh":"i0GP53Oixx8"}]`
  → berkas **hidup**, ukuran **`s` = 4.409.916.421 byte (±4,41 GB / 4,11 GiB)**.
- Atribut terenkripsi `at` didekripsi lokal memakai kunci dari fragmen tautan (skema standar MEGA: kunci atribut = XOR paruh kunci berkas, AES-128-CBC) — hasil dekripsinya persis:
  **`MEGA{"n":"[Hovatek] Itel Power 55 (P661N-H334IJK-T-GL-231124V680).7z"}`**
  → nama berkas: **`[Hovatek] Itel Power 55 (P661N-H334IJK-T-GL-231124V680).7z`**
- Permintaan gaya folder (`{"a":"f",…}` tanpa konteks folder) dijawab MEGA dengan **`[-15]`** (error — tidak ada folder untuk didaftar), menguatkan bahwa objek ini berkas tunggal.

### Batas jujur
- Yang **TERBUKTI**: paket V680 factory/signed itu nyata, hidup, berupa **satu arsip .7z ±4,41 GB** dengan nama persis di atas.
- Yang **tidak bisa dibuktikan tanpa mengunduh**: daftar isi di dalam .7z (apakah memuat scatter, preloader, DA, auth). MEGA tidak menyediakan intip isi arsip; API hanya memberi metadata berkas. Mengunduh dilarang oleh tugas — jadi pertanyaan "apakah di dalamnya ada DA" tetap **terbuka**, sama seperti vonis Gelombang 3, tetapi sekarang dengan kepastian paketnya ada dan teridentifikasi penuh.
- Catatan samping: halaman Hovatek yang sama tetap memuat instruksi flash template Unisoc (".pac format", Research Download) yang salah untuk perangkat MTK ini — peringatan Gelombang 3 tetap berlaku: **jangan kutip instruksi itu.**

**Vonis (d): TERBUKTI untuk identitas & ukuran paket; isi arsip TERTUTUP oleh desain (hanya bisa dibuka dengan unduhan penuh, di luar izin tugas ini).**

---

## (e) Video Bugjaeger force-fastboot ±2:25 — TIDAK DITEMUKAN di web publik — **TERTUTUP-MATI (sebagai video YouTube publik)**

### Query yang dicoba (27 Nov 2026, browser.search)
1. `Bugjaeger force fastboot itel P55 5G video`
2. `youtube Bugjaeger "force fastboot" MTK preloader mode`
3. `Bugjaeger paksa fastboot itel P55 5G tanpa PC OTG` (bahasa Indonesia)
4. `"Bugjaeger" fastboot bricked phone dead boot force fastboot mode tutorial youtube`
5. (gelombang pencarian terkait) `Bugjaeger force-fastboot` dalam konteks P55/MTK lewat tiga variasi tambahan di sesi yang sama.

### Yang ditemukan — semuanya BUKAN video yang dicari
- Video/guid
...[truncated 1862 chars]