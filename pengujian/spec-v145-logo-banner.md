# Spec v1.4.5 — Logo baru + banner animasi (diputuskan user 2 Des 2026 malam)

## Logo (user kirim sendiri 19:31, file: files/logo-baru-pilihan-user.png)
- Mark kucing putih minimalis di latar hitam polos (sumber 800x600 landscape; mark di tengah — crop persegi tengah untuk ikon).
- Pasang sebagai adaptive icon yang benar: latar hitam + foreground mark di zona aman; package & sertifikat TIDAK berubah (tetap update).
- Splash: DIBATALKAN user (19:25) — tidak ada animasi masuk; aplikasi langsung ke Beranda.

## Banner animasi Beranda (referensi user: pin Pinterest 1137792293391946243)
- Isi pin terverifikasi dari file unduhan (workspace/pin-anim/pin.mp4): teaser OpenAI DevDay 2026, 12,16 dtk, 60fps, ada trek audio AAC — lingkaran warna datar bermuka glyph (* *, > <, x x, ^ ^, - -, o o) mantul pegas di latar hitam + tipografi kinetik.
- Adaptasi MILIK AIO (user 19:29: "teks-teks ganti AIO P661N, kamu buat sendiri"; 19:29 "sesuaikan sama aplikasiku"):
  - Teks kinetik = "AIO P661N" (+ sub "RESCUE TOOLKIT"), BUKAN teks OpenAI.
  - Preview GIF pertama DITOLAK user (19:31: "beda 99%") — terlalu sederhana (lingkaran berjajar + teks). Versi aplikasi WAJIB mengikuti struktur adegan ASLINYA rapat-rapat. Bedah frame 4fps pin.mp4 (2 Des 19:33, 48 frame) — LINI MASA ASLI & PEMETAANNYA:
    1. 0,0–0,5 dtk: kartu abu rounded bermata asterisk `* *` segede layar MORPH jadi lingkaran besar (mata sama).
    2. 0,5–2,0 dtk: satu lingkaran abu di tengah; mata asterisk BERGERAK-GERAK di dalamnya (kayak melirik), lalu kedip jadi `- -`, lalu jadi `O O`.
    3. 2,25–3,0 dtk: muka jadi `> <`; setengah lingkaran warna (oranye, ungu, hijau, biru) ngintip dari tepi-tepi lalu lingkaran-lingkaran bermuka MENUMPUK MEMENUHI layar.
    4. 3,0–4,25 dtk: tumpukan padat lingkaran bermuka (ungu OO, abu ><, hijau XX & ++, charcoal ^^, biru, oranye) bergoyang; lalu MENYUSUT pergi, sisa 3 lingkaran kecil di kiri bawah.
    5. 4,5–6,0 dtk: partikel titik oranye berkumpul membentuk teks dot-matrix "1 day." → terisi putih, titik oranye tetap nempel sebagai node di hurufnya.
    6. 6,0–8,5 dtk: teks mengecil ke tengah jadi satu baris bersih "1 day. 20+ launches." (kata terakhir selesai dari glitch titik), tahan.
    7. 8,5–12,16 dtk: baris brand muncul glitch di kiri bawah "OpenAI DevDay[2026]" (OpenAI putih, DevDay hijau, [2026] ungu), tahan sampai akhir.
    PEMETAAN AIO: adegan 1–4 persis (bentuk, muka, warna, gerak, urutan); adegan 5 teks titik = "AIO"; adegan 6 baris = "AIO P661N Rescue."; adegan 7 brand = "AIO P661N[Rescue]" segmen warna putih/hijau/ungu. Kanvas disesuaikan rasio banner; durasi ngikut asli ±12 dtk lalu fade ke foto statis.
  - KONSEP PUTAR (user 19:32, final): pas BARU MASUK aplikasi, banner menayangkan animasi ini SATU KALI putar; begitu animasi selesai, banner langsung ganti ke FOTO STATIS banner seperti biasanya (banner Rei yang sekarang). BUKAN looping terus-menerus.
  - Implementasi Compose native (Canvas/animasi vektor, dibuat ulang adegan demi adegan, teks AIO P661N), BUKAN file video mentah — ringan, 60fps. Peralihan animasi→foto statis pakai fade halus.
  - Suara: pop/boing SINTESIS via Sfx (bukan audio iklan OpenAI), sinkron gerak selama animasi pembuka itu diputar, ikut volume media; sesudah ganti foto statis, banner diam seperti sekarang.
  - Chip status koneksi banner tetap tampil di atas animasi.
- Nama aplikasi: BELUM diputuskan user (daftar usulan BrickBack/Rescue Kit/Revive/Savior/Phoenix ditolak diam-diam; sementara tetap "AIO P661N Rescue").

## Urutan
v1.4.4 sudah rilis (2 Des 19:31, sha256 13ef7cb2…). v1.4.5 = logo + banner animasi ini, dibangun sesudahnya dari pohon v1.4.4.

## KEPUTUSAN FINAL user 19:45-19:46 — RESTORASI TAMPILAN PENUH (v1.4.5)
"Balikin semuanya aja deh. Dan simple. Dan ada built by.....juga pertahankan. Gak ramai teks dll" + "Kecuali mekanisme dll ya!!" + "Otak nya jangan" + "Kecuali log doang jangan diubah".
- SEMUA tampilan aplikasi kembali ke era v1.4.2 (sebelum redesign v1.4.3 & polish v1.4.4), simple, tidak ramai teks.
- OTAK/MEKANISME nol berubah (semua logika v1.4.4 utuh, termasuk Sfx & format Scatter yang sudah benar).
- PENGECUALIAN dipertahankan: "Built by @Evenimaycry7" di About; badge Experimental compact; PANEL LOG persis v1.4.4 (disebut eksplisit user 19:46); yang terkunci bagus (layar utama Flasher, Device Info, History, nav); perbaikan tabrakan teks daftar Flasher tidak ikut mundur.
- Isi TEKS tidak diganti (klarifikasi user 19:46 soal "tulisan bug bug" → teks-teks perbaikan tetap; contoh konkret user: "perbaikan kayak di Flasher" gausah diganti).
- Syarat mutu user 19:47: FULL OPTIMASI (sisi render saja, bukan logika), experience SMOOTH, SIMPLE TANPA RAMAI.
- Suara ketukan/tap DI-IMPROVE (perintah user 19:48; laporan user: di v1.4.4 terpasang bunyinya BELUM ADA — audit jalur SoundPool wajib, bukan cuma volume).
- Teks hasil perbaikan dibekukan dengan contoh user 19:49: tulisan "Experimental" tetap, semua teks menu Full Flash tetap kata-per-kata.
- KUNCI user 19:49: tombol kecil ⓘ + tampilan penjelasan yang dibukanya SUDAH BAGUS — tidak diubah.

## PERBAIKAN DISETUJUI user 19:40 — "yang di home 3 itu kayak ai slop banget, perbaiki"
Scope awal v1.4.5: wadah "Tools" + 3 kartu alat Beranda (Force Fastboot, Flasher, BROM) + (ditambah user 19:42 "Gas build") TAMPILAN layar Force Fastboot DIKEMBALIKAN ke era v1.4.2 (status polos + tombol Start/Stop, tanpa stepper 6 tahap, tanpa chip sesi, tanpa kartu status v1.4.3) — FUNGSI Force tetap v1.4.4 penuh (Switch READY v2, vonis getvar, Lanjut Flash). User: Force versi redesign "jelek, masih bagusan versi sebelumnya". (Cakupan ini terserap penuh oleh keputusan final 19:45 di atas.)
- Kotak wadah Tools DIBUANG (tanpa outline, tanpa permukaan kotak) — judul "Tools" + kartu langsung di atas latar layar.
- Outline kartu alat DICABUT total; pemisahan cuma beda tone permukaan (satu tingkat dari latar, token skema dua tema).
- Isi kartu, badge Experimental compact, chevron, tagline utuh: TIDAK berubah. Semua yang terkunci (Flasher, log, Device Info, History, nav) TIDAK disentuh. Logo & banner animasi TETAP BEKU.
- Penegasan user 19:42: MODE TERANG yang paling parah AI slop-nya — perbaikan tonal tanpa outline wajib terbukti di skema terang juga, bukan cuma gelap.
- Kesimpulan user 19:42: biang "kerasa buatan AI" = WARNA + OUTLINE. Pilihan tone permukaan poin 7 v1.4.4 (tangga wadah/kartu yang mepet & generik) ikut bersalah, bukan outline-nya saja — makanya obatnya pasangan token skema M3 yang benar, bukan sekadar cabut garis.

## STATUS 19:54 — BEKU LOGO+BANNER DICABUT user, masuk v1.4.5
User menegaskan ulang konsepnya: pas awal buka aplikasi, banner menjalankan animasi ini; sesudah selesai balik ke foto statis kayak biasanya. Tulisan OpenAI dll diganti NAMA APLIKASI + "Built by @Evenimaycry7" (baris akhir: nama aplikasi dan kredit itu). TANPA mengubah animasi aslinya — gerakan/adegan/warna persis, cuma teks/branding yang ditukar. Logo kucing juga naik di bundel yang sama (konfirmasi user 19:36 "Logo nya ganti ini").

## STATUS 19:35 — DIBEKUKAN user ("jangan build dulu, kita omong dulu") [riwayat]
- Rencana downgrade UI ke v1.4.3: DIBATALKAN user sebelum dibangun.
- Logo + banner animasi: BEKU sampai user bilang lanjut. (Dicabut 19:54, lihat di atas.)
- KEPUTUSAN user 19:35 (screenshot Flasher 19:34): layar utama Flasher (daftar seksi Flash Partition / Full Flash / Bootloader / Advanced) UI-nya SUDAH BAGUS — JANGAN DIGANTI. Ini patokan "bagus" versi user.
- KEPUTUSAN user 19:37: PANEL LOG sudah bagus — JANGAN DIAPA-APAIN lagi (warna, susunan, perilaku dikunci apa adanya).
- KEPUTUSAN user 19:39: DEVICE INFO dan HISTORY (dua baris pill di Beranda) sudah bagus — JANGAN DIGANTI juga. Daftar terkunci sekarang: layar utama Flasher, panel log, Device Info, History. — DICABUT user 19:53: "yang device info dan history balikin aja deh" → keduanya IKUT direstorasi ke era v1.4.2 dalam v1.4.5.
- VONIS AKAR user 19:38: v1.4.4 TERLALU BANYAK OUTLINE (poin 7 Muse: outlineVariant ditambah ke kartu & seksi demi "pemisahan lapisan") — hasilnya BUKAN Material 3 dan terasa AI SLOP, ketara buatan AI. PRINSIP BENAR versi user: Material 3 asli memisahkan lapisan pakai beda tone permukaan, outline cuma hemat di elemen yang memang varian outlined — BUKAN semua kartu dikotaki garis. Arah perbaikan bila UI dibuka lagi: CABUT outline tambahan poin 7, kembalikan pemisahan tonal halus ala M3 asli. Tambahan user 19:38: outline yang ada juga TERLALU TEBAL — kalaupun outline dipakai, standarnya hairline tipis 1dp ala M3, bukan garis tegas yang narik mata.
- VONIS user 19:39 (screenshot Beranda v1.4.4): bagian HOME paling kerasa "dibuat sama AI". Tiga sebab yang dibaca dari screenshot: (1) KOTAK DI DALAM KOTAK — wadah "Tools" ber-outline, kartu-kartu di dalamnya ber-outline lagi, border bertumpuk; (2) semua elemen bentuknya sama persis (radius sama, gaya pill sama untuk kartu alat / Device Info / History / LOG) — monoton kayak template; (3) ritme serba seragam tanpa hierarki hidup. M3 asli: tanpa kotak wadah, kartu langsung di atas latar, beda tone saja.
- Aturan kerja baru dari user: PLANNING/OMONG DULU untuk urusan UI — tidak ada build UI sebelum arahnya disepakati dalam obrolan.
