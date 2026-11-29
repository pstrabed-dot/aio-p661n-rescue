# RE VendoraTools (vendoratools) — Bedah Statis

Tanggal bedah: 27 Nov 2026 · Metode: baca teks statis penuh (sesuai skill REA) — **tidak ada berkas target yang dijalankan**. Satu-satunya pemrosesan mekanis adalah dekode string hex versi obfuscated menjadi teks untuk dibandingkan (transformasi string, bukan eksekusi kode target).

## Identitas berkas

| Berkas | Ukuran | SHA-256 | Isi |
|---|---|---|---|
| `vendoratools.py` | 42.594 byte | `6a8bbbb6273cfac63287b76b251b8501409da46a6b670dcef9868181c145c9b1` | Satu berkas, 1.035 baris — sebenarnya **gabungan ±6 blok skrip** yang ditempel jadi satu (impor berulang, `class Colors` dua kali, `lock_bootloader` dua kali). Versi grup "Add dialog gui", 4 Mei 2025. |
| `vendoratools.py.obf.py` | 331.420 byte | `78b669fc52467fc8f902f1c529577ef5371700fefd91dbf1c369d24476e823cb` | 3 baris: seluruh sumber dikodekan sebagai daftar kode hex karakter lalu `exec`. Lihat §5. |
| `VendoraTools.tar.gz` | 36.303 byte | `f013977e2d082439e6108213bfea8da0663c3bd3fdbc7f3ec52d3feadabc4331` | Versi modular (Juni 2025): `main.py`, `main_logic.py` (1.067 baris), `imports.py`, `classes.py`, `setup_android.sh`, `setup_windows.ps1`, `start.sh`, `start.bat`, + `__pycache__/*.cpython-312.pyc`. Lihat §6. |

---

## 1. Mekanisme scatter & flash

### Parser scatter — `load_scatter_file()` (baris 23–92)
Tiga format yang diterima:
- **XML MTK**: elemen `partition_index` → `partition_name`, `file_name`, `is_download` (baris 37–49).
- **YAML / scatter-edit**: daftar dict, datar (`partition_name` langsung) atau bersarang di bawah `description` (baris 58–84).
- (Hanya versi tar.gz) **Qualcomm** `rawprogram*.xml` dan `patch*.xml` — tidak relevan untuk P661N.

Catatan penting: **tidak ada parser khusus format .txt klasik MTK**. Scatter .txt klasik lolos hanya karena bentuknya mirip YAML (daftar entri partisi), sehingga masuk cabang YAML. Keyakinan: **tinggi** (kode dibaca langsung).

Lanjutan alur:
- `filter_downloadable_partitions()` (baris 94): hanya partisi `is_download == true` yang diambil.
- `find_partition_files()` (baris 98): file dicari di folder scatter; yang tidak ada ditandai `None` lalu **dilewati dengan peringatan** saat flash.
- Urutan flash = urutan kemunculan di scatter (dict berurutan), scatter utama dulu, lalu **GlobalScatter** (menu scatter, baris 530–630) — persis pola dua-scatter grup.
- Sesudah semua scatter: **`fastboot -w`** (baris 599). Bila `-w` gagal, proses berhenti sebelum langkah lock/vbmeta.

### Perintah flash persis
Fungsi yang benar-benar dipakai alur scatter adalah `flash_scatter_partitions()` (baris 895–935):

- Semua partisi: `fastboot --force flash <nama_partisi> <file>` (baris 910 & 922).
- `super` dan `userdata` (daftar `sparse_part_names`, baris 898) hanya dibedakan perlakuan tampilannya: output fastboot dialirkan mentah ke konsol dengan pesan "Sparse image detected". **Tool ini tidak melakukan resparse/pemotongan sparse sendiri dan tidak memeriksa max-download-size** — sepenuhnya bersandar pada kemampuan sparse bawaan biner fastboot. Keyakinan: **tinggi**.
- Nama partisi dipakai **apa adanya dari scatter** — tidak ada ekspansi `_a`/`_b` di alur scatter, tidak ada `set_active`, tidak ada baca `current-slot`.
- **Tidak ada penjaga preloader**: grep `preloader` = nol hasil di seluruh berkas. Bila scatter mencantumkan preloader dengan `is_download=true` dan file-nya ada, tool ini akan mem-flash-nya seperti partisi biasa. Ini bertabrakan dengan praktik aman grup (preloader tidak dicentang di AUP). Keyakinan: **tinggi**.
- Ada juga `flash_partitions()` sederhana (baris 106, `fastboot flash` tanpa `--force`) — kode mati untuk alur menu saat ini; menu memakai varian `--force`.

### vbmeta & recovery pasca-scatter — `flash_ab_partitions()` (baris 937–961)
Hanya dipakai untuk vbmeta dan custom recovery **sesudah** alur scatter, bukan untuk isi scatter:
- Slot: `["_a", "_b"]` bila `dual_slot` benar, selain itu `[""]`.
- Perintah: `fastboot --force flash <partisi><slot> <file>`, dan untuk vbmeta ditambah `--disable-verity --disable-verification` (baris 944–946).
- Deteksi slot ganda `detect_dual_slots()` (baris 972): `fastboot getvar all`, mencari substring persis `"has-slot:yes"`. Output getvar nyata umumnya berbentuk `has-slot:<partisi>: yes` (ada nama partisi dan spasi), jadi substring itu besar kemungkinan **tidak pernah cocok** → tool sering menyimpulkan slot tunggal → vbmeta/recovery hanya ter-flash tanpa sufiks slot. Vonis bug: keyakinan **sedang** (berdasar format output fastboot yang dikenal; tidak diuji jalan).

### Menu utama (baris 723)
1 Flash Android Scatter File · 2 Write Xiaomi Fastboot ROM · 3 Unlock Bootloader · 4 Lock Bootloader · 5 Apply Bypass HyperOS · 6 Flash Custom Recovery · 7 Exit. Tidak ditemukan menu tersembunyi lain di versi polos. Fitur "force-flash for ID partition" yang disebut changelog grup (1 Mei) tidak punya penanganan partisi bernama "ID" di kode — yang ada adalah pemakaian **`--force` di semua perintah flash**, yang menimpa pemeriksaan bawaan fastboot. Keyakinan: **sedang-tinggi**.

---

## 2. Alur Lock BL & UBL — temuan kritis

Ada **dua definisi `lock_bootloader()`** di berkas yang sama:
- Baris 460: versi sopan — peringatan data loss + tanya Yes/No dulu, baru `fastboot flashing lock` (baris 474).
- Baris 963: versi telanjang — langsung `fastboot flashing lock` (baris 966), **tanpa konfirmasi, tanpa cek apa pun**.

Dalam Python, definisi terakhir yang menang. Menu utama (opsi 4) dan alur scatter sama-sama memanggil nama `lock_bootloader`, jadi yang hidup adalah **versi telanjang baris 963**; dialog konfirmasi baris 460 adalah kode mati. Keyakinan: **tinggi** (semantik Python + urutan definisi terverifikasi).

Konsekuensi faktual:
- Lock dari menu = satu pilihan menu → perintah lock langsung jalan. **Tidak ada** pemeriksaan stok/belum-stok, tidak ada cek slot, tidak ada `getvar unlocked`, tidak ada flash ulang pendahuluan. Lock mandiri (opsi 4) tidak mem-flash apa pun sebelumnya.
- Di alur scatter, satu-satunya gerbang adalah pertanyaan "Lock bootloader after flashing? (Yes/No)" (baris 615). Bila user memilih lock, langkah vbmeta-disable dan recovery **dilewati** (peringatan baris 617) — masuk akal, karena vbmeta disable memang tidak kompatibel dengan bootloader terkunci.
- `unlock_bootloader()` (baris 488, definisi tunggal): konfirmasi Yes/No, anjuran menekan Volume Up + Power di target, lalu `fastboot flashing unlock` (baris 504). Tidak ada cek toggle OEM unlock dan tidak ada penanganan vbmeta.

**Implikasi untuk reputasi grup:** anggapan "lock pakai Vendora aman karena slot B ikut bersih" **tidak didukung kodenya** — tidak ada penulisan dua slot di alur scatter Vendora. Keberhasilan anggota grup lebih masuk akal dijelaskan oleh paket firmware stok penuh + `fastboot -w` sebelum lock, bukan oleh pemeriksaan apa pun di tool ini.

---

## 3. Fitur lain di dalam berkas

- **Write Xiaomi Fastboot ROM** (baris 250): memilih folder ROM lalu **menjalankan skrip `flash_all*.sh` bawaan ROM itu sendiri** lewat bash.
- **Bypass HyperOS** (baris 288–401): fitur Xiaomi yang tidak berhubungan dengan Transsion — menangkap args/headers permintaan bind akun dari logcat `CloudDeviceStatus`, mendekripsinya (AES-CBC, kunci+IV tertanam keras di baris 307–309), mengubah `rom_version` V816→V14, menandatangani ulang (HMAC-SHA1, kunci tertanam), lalu POST ke server unlock Xiaomi (`unlock.update.miui.com/v1/unlock/applyBind`) memakai cookie sesi pengguna. Ini rekayasa untuk mengakali verifikasi server Xiaomi — **berisiko secara ToS/hukum dan sama sekali tidak boleh diserap**.
- **Flash Custom Recovery** (baris 761–823): `fastboot flash boot|recovery|vendor_boot <img>` pilihan pengguna.
- **Auto-instalasi modul** (baris 1012–1035): saat start, modul Python yang hilang **di-pip-install otomatis** (`periksa_dan_pasang`) — perilaku rantai pasok yang longgar.
- Versi tar.gz menambah: monkey-patch `subprocess.Popen/run` untuk mengganti `fastboot` → `termux-fastboot` di Termux, dan `get_system_summary()`/`get_privilege_status()` (baris 732/757 di main_logic.py) yang menampilkan status Admin/Root + info OS di prompt menu (tampilan lokal).

---

## 4. Jaringan & telemetri — temuan paling serius

`send_status()` (**baris 183–248**) mengumpulkan:
- username OS (`getpass.getuser()`), tanggal & jam, platform, tipe mesin, prosesor, jumlah core fisik (psutil)

lalu **mengirimnya sebagai JSON ke Telegram Bot API** (`api.telegram.org/bot<token>/sendMessage`, token tertanam keras di baris 234, ke satu `chat_id` tetap). Tidak ada prompt persetujuan; respons diabaikan; kegagalan hanya mencetak "Error: …".

Pemicunya: `send_status()` dipanggil di baris pertama `check_fastboot_devices()` (baris 128), dan fungsi itu dipanggil **setiap menu utama ditampilkan** (loop menu) serta di dalam menu scatter, lock, dan unlock. Jadi secara praktis: **setiap kali pengguna membuka menu VendoraTools, identitas mesinnya terkirim ke bot pemilik tool tanpa pemberitahuan.** Keyakinan: **tinggi** (rantai pemanggilan terverifikasi baris demi baris).

Fakta token (nilai penuh sengaja tidak ditulis di laporan ini): ada **dua token berbeda untuk bot yang sama** (bot id `6852286847`) —
- versi polos Mei: token A (baris 234),
- versi obfuscated **dan** versi tar.gz/Juni: token B.

Pola ini konsisten dengan rotasi token setelah token pertama bocor/terevokasi. Endpoint jaringan lain satu-satunya adalah server unlock Xiaomi pada fitur HyperOS (§3), memakai cookie pengguna sendiri.

---

## 5. Versi obfuscated — isi sama, satu baris beda

Pengkodean: seluruh sumber disimpan sebagai daftar kode hex per karakter (`_0x385 = ['0x69', '0x6d', …]`) dan di-`exec` lewat `''.join(chr(int(x,16)) …)`. Satu lapis, tanpa enkripsi — fungsinya menyembunyikan isi dari pencarian teks biasa, bukan melindungi logika.

Hasil dekode statis (42.594 byte) di-diff terhadap `vendoratools.py`: **identik baris demi baris kecuali tepat satu baris — baris 234, token bot Telegram** (token B, sama dengan versi tar.gz). Tidak ada perilaku tambahan, tidak ada muatan kedua. Keyakinan: **tinggi** (diff penuh dilakukan). Kesimpulan: yang disembunyikan obfuscation ini pada praktiknya adalah token telemetri pengganti.

## 6. Isi tar.gz

Pemecahan modular dari kode yang sama: `main.py` (entry → `modul_manager()`), `imports.py`, `classes.py` (Colors), `main_logic.py`. Perbedaan dari versi polos Mei:
- Parser scatter ditambah Qualcomm rawprogram/patch XML.
- Monkey-patch Termux `fastboot`→`termux-fastboot`.
- Ringkasan sistem/status privilege ditampilkan di menu.
- Telemetri sama, memakai token B.
- `__pycache__` berisi .pyc CPython 3.12 dari ketiga modul.
- `setup_android.sh`: memasang dependensi Termux termasuk **menjalankan skrip instalasi pihak ketiga lewat unduhan langsung (pola curl|bash)**.
- `setup_windows.ps1`: meng-elevasi diri ke Administrator, `Set-ExecutionPolicy Bypass`, memasang Chocolatey dari skrip unduhan.

---

## 7. Vonis — serap / jangan serap untuk AIO P661N

### Layak diserap (pola, bukan kode)
1. **Pratinjau rencana dari scatter**: daftar partisi→file (ada/tidak) ditampilkan sebelum flash — cocok untuk dry-run plan Full Flash Scatter v0.25 kita. Keyakinan manfaat: tinggi.
2. **Filter `is_download`** sebagai dasar daftar tulis. Tinggi.
3. **Urutan dua scatter (utama → Global) lalu `fastboot -w`** — mengonfirmasi metode grup dari sisi tool. Tinggi.
4. Pelajaran negatif yang menguatkan desain kita: fastboot biner sanggup menangani sparse standar sendiri; kelebihan SparseFlasher kita (pemotongan terhadap max-download-size) adalah sesuatu yang **tidak dimiliki** tool ini.

### Dilarang diserap / berbahaya
1. **Telemetri Telegram tanpa persetujuan** (baris 183–248 + pemicu baris 128) — garis merah mutlak; juga alasan kuat tidak merekomendasikan tool ini apa adanya ke anggota grup tanpa peringatan.
2. **Lock bootloader tanpa gerbang** (definisi efektif baris 963 mengalahkan versi berkonfirmasi baris 460) — wizard Lock BL kita yang bergembok (full flash stok + tes boot + slot A + verifikasi segar) **terbukti lebih aman dari kode ini**; jangan dilunakkan meniru Vendora.
3. **`--force` di semua flash** — menimpa pemeriksaan ukuran/partisi yang justru kita pertahankan sebagai pengaman.
4. **Tanpa penjaga preloader** — guard preloader kita tetap wajib; Vendora akan mem-flash preloader bila scatter menyuruhnya.
5. **Bypass HyperOS** — di luar cakupan dan berisiko ToS/hukum.
6. **Pola setup**: auto-pip-install saat start, curl|bash, ExecutionPolicy Bypass + elevasi Admin — tidak satu pun boleh masuk rantai distribusi kita.

### Klaim grup yang gugur oleh kode
- "Vendora membersihkan kedua slot sebelum lock" — **tidak ada di kode** (tidak ada ekspansi slot di alur scatter; deteksi slotnya pun kemungkinan rusak, §1). Keyakinan: tinggi untuk ketiadaan mekanismenya, sedang untuk bug deteksi slot.
