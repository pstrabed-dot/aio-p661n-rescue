# HASIL UJI v1413-test — 3 Des 2026

**59 PASS / 0 FAIL** (standalone, classpath runner). Suite penuh run ke-2
(`suite-v1413-run2.log`): **1769 PASS / 0 FAIL** di 39 harness aktif
(v1412: 1736; −26 v1412-test pensiun +59 v1413-test = 1769 ✓).

Isi: versi 1.4.13/134 (V); magic isi file M1–M23 (termasuk sparse
sintetis + `readSparseExpandedHead`); severity STAGE L1–L8 (regresi:
"mengirim" generik tetap WARN); label Full Flash F1–F9; dialog bahaya
D1–D7; bootloader B1–B7; warna W1–W4.

Catatan kejujuran suite: run pertama gagal di pin-pin lama — pin versi
1.4.12/133 di semua harness aktif (mekanis diperbarui ke 1.4.13/134),
pin judul/tagline lama di v030/v136 (diperbarui ke nama Opsi A), pin
warna Force v145 L4 (diperbarui ke pemetaan planning v1.4.13), jangkar
segmen FlashSession v1410 F1–F3 (pindah ke lambda flashAction; isi
pemeriksaan sama). Semua pembaruan pin tercatat di TestMain.kt
masing-masing dengan komentar v1.4.13.

Build: assembleDebug sukses sesudah 1 kurung dobel di dialog FLASH
dibuang; assembleRelease sukses 11m27s. APK rilis: 2.746.422 B,
sha256 3227e784…, sertifikat pin 108c3f3f… (UPDATE di atas v1.4.12).
