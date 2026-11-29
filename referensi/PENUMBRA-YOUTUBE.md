# Penumbra / Antumbra di YouTube — Hasil Riset (27 Nov 2026)

Metode: yt-dlp (resep TOOLS.md), transkrip auto-sub Bahasa Indonesia dibaca penuh.
Pencarian: "Republic of Root Penumbra", "Penumbra MTK", "Antumbra MediaTek", "Panumbra",
"Penumbra shomykohai", "Penumbra Tecno Infinix unbrick", "Penumbra Dimensity", "Penumbra GUI flash".
**Hasil konvergen: hanya DUA video khusus Penumbra di seluruh hasil pencarian YouTube.** Keduanya ditranskrip (2 dari jatah maks 6).
Catatan 429: trek subtitle Inggris video utama kena HTTP 429 → hard stop, tidak di-retry; trek Indonesia utuh. Video kedua: trek Indonesia utuh.

---

## Video 1 — Tutorial utama (bukti terkuat)

- **Judul:** Penumbra Tutorial: Fix Bootloop, Red State, and Brick! Free! AMT Alternative
- **Channel:** Republic of Root (kolaborasi "Republic of Root and Shinka Ch.")
- **Tanggal:** 13 Jul 2026 · Durasi 28:47 · ±10.300 views
- **URL:** https://www.youtube.com/watch?v=oA0QMIHei1o
- **Tool:** PenumbraGUI **V3.0** (GUI oleh Kaze; basis logika Antumbra oleh R0rt1z2 & Shomy; script Penumbra oleh shomykohai & roger; **DA untuk perangkat Transsion oleh rama982**). Unduhan via MediaFire (tautan di deskripsi).
- **Perangkat uji: Itel RS4** — Itel = Transsion. SoC **Helio G99 = MT6789**. Presenter memakai HP-nya sendiri dan menyengaja membrick-nya dua kali untuk demo.

### Yang TERLIHAT dilakukan (narasi langkah demi langkah selama proses berjalan, log GUI disebut bergerak di layar)
1. **Pemasangan driver:** uninstall dulu driver AMT/tool lain; Add Legacy Hardware → libusb-win32 "MediaTek Inc."; jalankan installer driver Penumbra. (Deskripsi: driver Penumbra wajib di-uninstall bila mau pakai AMT lagi.)
2. **Smart Backup:** pilih DA → **Smart Backup** → tekan Vol Atas+Bawah saat colok → HP terdeteksi → berkas backup (NVRAM/IMEI dkk) tersimpan; bisa di-restore lewat menu **PGPT Manager**.
3. **Brick sengaja #1:** dari OrangeFox, file vbmeta.img di-flash ke partisi **boot** dan file salah ke partisi **lk** → HP hard brick (tombol power tidak menyalakan sama sekali).
4. **Metode 1 — Partial Flash:** Penumbra membaca partisi lewat **PGPT** dari HP brick; scatter firmware stok (XML; TXT juga bisa) dimuat; hanya **lk_a, lk_b, boot_a, boot_b** dicentang (slot A/B boleh keduanya bila tak tahu slot aktif) → *Flash Selected* → Vol Atas+Bawah → log hijau berjalan → flash sukses → *Reboot Device* → **HP boot normal**.
5. **Brick sengaja #2 — Red State:** HP dibuat red state (bootloader terkunci di atas isi kustom; layar red state mati-hidup terus).
6. **Metode 2 — Full Flash:** scatter dimuat, semua partisi dicentang **KECUALI super** (tool error bila super di-flash bukan terakhir) → flash semua → *Operation Complete* → lalu super di-flash **terpisah** (5–15+ menit) → opsional **Erase FRP** → tahan power 10–15 dtk → red state hilang, berubah **Orange State** (UBL) → **masuk sistem, normal**.

### DA / auth persisnya
- **Tidak ada berkas auth yang dipakai di seluruh video** — tidak ada flag `--auth`, tidak ada langkah auth. Alurnya murni GUI: pilih DA → colok → flash.
- DA terbundel dalam paket PenumbraGUI, per chipset, dengan varian akhiran (polos / "2" / "0"). Untuk **MT6789**: Smart Backup memakai varian **ke-2**, Full Flash memakai varian **ke-1**. (Nama berkas persis terdistorsi auto-sub: terbaca "DA MT6789 … bin"; pola dari video 2: pilih DA sesuai kode MTxxxx chipset.)
- Patokan presenter: DA tidak cocok = HP tidak terdeteksi / flash tidak jalan → coba varian DA lain.

### Klaim lisan / deskripsi (BUKAN yang didemokan)
- Deskripsi: **"Tidak berfungsi di Xiaomi & Poco"**; sebagian HP bisa flash offline, sisanya butuh internet — disarankan online.
- Presenter jujur: Metode 2 (full flash) **baru terkonfirmasi aman di Itel RS4** (tes sendiri); HP lain = risiko sendiri, diminta lapor di komentar.
- Deskripsi menautkan **daftar DA/chipset/HP yang didukung** ke Telegram `t.me/in_root_we_trust/163247` — isi pos tidak terbaca dari pratinjau web (hanya "Copy"); perlu jalur Telegram terpisah. **Belum terverifikasi apakah MT6833/P661N ada di daftar itu.**

---

## Video 2 — Penumbra GUI untuk Transsion (promo-tutorial pendek)

- **Judul:** Is MT Tool Too Expensive? Here's a Free Alternative!
- **Channel:** AlzGadget
- **Tanggal:** 18 Jul 2026 · Durasi 4:24
- **URL:** https://www.youtube.com/watch?v=iHWZGU-G7ng
- **Isi:** jalan pintas setup PenumbraGUI yang sama (kredit identik: rama982 = DA Transsion). Ekstrak → uninstall driver MTK/Spreadtrum/Samsung/AMT dulu → install driver.bat → buka PenumbraGUI.exe → pilih **DA Agent sesuai kode MTxxxx** (contoh lisan: Helio G99 → 6789) → Smart Backup (jaga NVRAM/IMEI) → muat scatter ROM → tahan Vol Atas+Bawah → "operation sukses".
- **Perangkat:** model HP demo **tidak disebut** di transkrip; konteks channel/deskripsi: Infinix/Tecno/Itel (Transsion) secara umum. Tidak ada auth, tidak ada error, tidak ada MT6833.
- Nilai bukti: menguatkan pola yang sama (DA per-MTxxxx, tanpa auth, tanpa server), tapi bukan demo perangkat spesifik.

---

## Yang TIDAK ditemukan
- Tidak ada video Penumbra dari channel lain (pencarian 8 variasi kata kunci hanya mengembalikan dua video di atas; sisanya tool lain: mtkclient, SP Flash Tool, Pandora, AMT).
- **Tidak ada video Penumbra pada MT6833 / Dimensity 6080 / Itel P55 5G (P661N)** — pencarian "Penumbra Dimensity" pun hanya mengembalikan dua video yang sama.
- Tidak ada video yang menampilkan error SLA/DAA Penumbra pada Transsion, maupun yang membahas `tecno.auth`/`MT6833_2.bin`.

## Vonis
- **Ada bukti video Penumbra bekerja penuh pada perangkat Transsion nyata: Itel RS4 (MT6789/Helio G99)** — backup, unbrick hard-brick via partial flash, dan pemulihan red state via full flash, semuanya tanpa auth file dan tanpa server, memakai DA Transsion sumbangan rama982 yang terbundel di GUI.
- **Itu bukti untuk MT6789, BUKAN untuk MT6833.** Polanya konsisten dengan temuan RE mtkclient kita: kunci SLA Transsion yang beredar hanya mencakup MT6789/MT6983 — tidak ada entri 0x6833. Video ini tidak mengubah vonis P661N: jalur Penumbra di P661N tetap **belum terbukti**, dan gerbangnya tetap uji perangkat, bukan video.
- Batas bukti: transkrip adalah narasi lisan + deskripsi; teks log di layar tidak bisa diverifikasi kata-per-kata dari transkrip saja. Klaim "terlihat dilakukan" = tindakan yang dinarasikan selangkah demi selangkah saat proses berjalan (deteksi perangkat, log bergerak, operation complete, HP menyala kembali), bukan tangkapan layar yang kami baca sendiri.
