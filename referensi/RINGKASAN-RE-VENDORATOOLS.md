# Ringkasan RE VendoraTools — untuk AIO P661N

Laporan penuh: `~/workspace/rea-cases/vendoratools/RE-VENDORATOOLS.md` (bedah statis, tidak ada berkas dijalankan).
Berkas dibedah: `vendoratools.py` 42.594 B (sha256 `6a8bbbb6…`, versi "Add dialog gui" 4 Mei 2025), `vendoratools.py.obf.py` 331.420 B (`78b669fc…`), `VendoraTools.tar.gz` 36.303 B (`f013977e…`, versi modular Juni 2025).

## Mekanisme inti
- Parser scatter menerima XML MTK + YAML/scatter-edit (scatter .txt klasik lolos lewat cabang YAML); filter `is_download=true`; file hilang = dilewati. Urutan: scatter utama → GlobalScatter → `fastboot -w`.
- Flash scatter: `fastboot --force flash <partisi> <file>` untuk semua; super/userdata tanpa perlakuan khusus selain menampilkan output — **tidak ada resparse/pemotongan sparse, tidak ada cek max-download-size**. Nama partisi apa adanya (tanpa ekspansi slot), tanpa `set_active`.
- **Tidak ada penjaga preloader** — preloader ikut ter-flash bila scatter mencantumkannya.
- vbmeta/recovery pasca-scatter lewat helper A/B (`--disable-verity --disable-verification` untuk vbmeta), tetapi `detect_dual_slots()` mencari substring `"has-slot:yes"` yang kemungkinan tidak cocok dengan output getvar nyata → rawan salah simpulan slot tunggal.

## Temuan kritis
1. **Lock BL tanpa gerbang.** Ada dua definisi `lock_bootloader()`; yang efektif (definisi kedua, baris 963) menjalankan `fastboot flashing lock` langsung tanpa konfirmasi/cek — versi berkonfirmasi (baris 460) adalah kode mati. Klaim grup "Vendora membersihkan slot B sebelum lock" **tidak ada di kode**.
2. **Telemetri senyap.** `send_status()` (baris 183–248) mengirim username OS, waktu, platform, prosesor, jumlah core ke Telegram Bot API (token tertanam keras, chat_id tetap), terpicu setiap menu utama ditampilkan. Ada **dua token berbeda** antarversi (rotasi token). Versi obfuscated setelah didekode statis ternyata **identik dengan versi polos kecuali baris token itu** — obfuscation-nya praktis menyembunyikan token telemetri.
3. Isi tar.gz = kode yang sama dimodulkan + parser Qualcomm rawprogram/patch + penggantian fastboot→termux-fastboot + tampilan info sistem; telemetri sama (token kedua). Setup-nya memakai pola longgar: auto-pip-install saat start, unduh-jalankan skrip pihak ketiga (Android), elevasi Admin + ExecutionPolicy Bypass (Windows).
4. Bonus tak relevan: fitur Bypass HyperOS Xiaomi (dekripsi logcat, tanda tangan ulang, POST ke server unlock Xiaomi) — jangan diserap, berisiko ToS/hukum.

## Vonis untuk aplikasi kita
- **Serap polanya saja**: pratinjau rencana partisi→file dari scatter (dry-run v0.25), filter `is_download`, urutan dua scatter + `-w`.
- **Jangan tiru**: telemetri (garis merah), lock tanpa gerbang (wizard Lock BL kita terbukti lebih aman dari kode ini), `--force` di semua flash, ketiadaan guard preloader.
- Keyakinan: tinggi untuk mekanisme flash/lock/telemetri (kode + diff penuh terverifikasi); sedang untuk bug deteksi slot (inferensi format output fastboot, tidak diuji jalan).
