# Ringkasan RE — AndroidUtility PRO v165 (27 Nov 2026)

Laporan penuh: `~/workspace/rea-cases/aup-v165/RE-AUP-V165.md` (+ `inventaris-sha256.txt`, 850 berkas).
Zip grup: sha256 `4a7a7157…`, password `mfdl`. Analisis statis penuh; tidak ada biner dijalankan.

## Jawaban inti

1. **Mesin flash Xiaomi→Flasher = parser AUP + fastboot.exe eksternal.** AUP mengekstrak `adb.exe`/`fastboot.exe`/DLL dari resources ke `C:\mf_adb\` lalu menjalankannya via QProcess. Parser `SAMPIT::ParseXMFBTFW` membaca flash_all.bat (token `fastboot %*`, kata kerja hanya `flash`/`erase`/`set_active`) ATAU scatter MTK (`partition_name/file_name/is_download/region` dst.). Pekerja mengeksekusi berurutan persis urutan file: `flash %part %file`, `erase %part`, `set_active %slot`. (Keyakinan tinggi.)
2. **Slot = verbatim dari scatter.** AUP tidak membuat `_a/_b` sendiri, tidak menyentuh yang tidak terdaftar. **super** diserahkan utuh ke fastboot.exe (sparse = urusan fastboot). **vbmeta** tanpa flag disable apa pun. **Preloader** = entri biasa yang bisa dicentang — AUP TIDAK mengecualikannya; "preloader unticked" murni disiplin user.
3. **Klaim "AUP cuma membersihkan slot A": benar sebagai efek, salah sebagai redaksi.** Slot B bukan dibersihkan — tidak disentuh sama sekali. Risiko lock dari slot B kotor kini terbukti mekanistis.
4. **Auto-lock di AUP: TIDAK ADA** di jalur flash v165. Satu-satunya `flashing lock` di kode utama = rutinitas Samsung UniSoC A03x. Perbedaan Rabbids (sukses) vs Alif (brick) = kondisi perangkat saat lock manual dilakukan (semua slot stok + boot test vs masih ada yang non-stok), bukan fitur tool. Wizard Lock BL kita (4 gerbang) terbukti tidak punya "mekanisme AUP" yang perlu ditiru — desain kita lebih aman.
5. **AUP membawa DA + bypass BROM generik**: DA V5/AllInOne + DA v6 build 2024 tertanam, auth sv5 hanya untuk Samsung A245F/A156U, dan **tabel payload eksploit mtkclient (bkerler) termasuk entri MT6833**. Log asli pembuat membuktikan bypass bekerja di MT6768 (SEC ON→OFF). Tapi **tidak ada DA/auth khusus Transsion/P661N** — vonis gelombang 1–3 (DA publik mati di P661N) tidak berubah.
6. **Jaringan:** endpoint fungsional saja — `mfdl.io` (situs pembuat), `tools.aimylogic.com/api/now` (cek waktu), `androidangel.com/api/sprd-blu` (token unlock UniSoC), `i.mi.com` (status akun Mi). Tidak ditemukan aktivasi lisensi untuk fungsi inti, tidak ditemukan telemetri ala VendoraTools pada bukti statis.
7. **Catatan kebersihan:** zip grup adalah folder kerja bekas pakai pembuat — ikut terbawa log perangkat & backup IMEI pihak lain. Jangan tiru pola distribusi ini.

## Dampak ke antrean build

- v0.25 Full Flash Scatter: pola parse→plan→eksekusi AUP terkonfirmasi sebagai referensi yang sah; keunggulan kita (preloader terkunci, dua slot, dry-run) terbukti merupakan perbaikan nyata atas kelemahan AUP, bukan gaya-gayaan.
- Lock BL: tidak ada yang perlu diubah dari temuan AUP — gerbang kita tetap standar tertinggi yang ditemukan di semua tool yang dibedah (AUP, Vendora).
- BROM: payload MT6833 gaya mtkclient di dalam AUP tidak mengubah gerbang v0.26 (Uji BROM Baca-Saja tetap pintu satu-satunya).
