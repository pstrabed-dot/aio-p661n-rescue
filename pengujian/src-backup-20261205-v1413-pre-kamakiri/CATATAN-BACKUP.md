# Snapshot pra-v1.4.14 (BROM Patch / Kamakiri2)

- Tanggal: 5 Des 2026
- Sumber: `git archive HEAD` commit `758f97d` (BUILDING.md: catatan part10)
- Isi: `proyek/sumber-aplikasi-kanonik/src/main` PERSIS seperti di git
  sebelum perubahan v1.4.14 (43 file teks; biner tidak masuk git).
- Alasan: snapshot SEBELUM restrukturisasi `src/main` → `app/src/main`
  dan sebelum penambahan BROM Patch (Kamakiri2).
- Biner/aset tidak ada di snapshot ini karena memang tidak dibawa git;
  dipulihkan dari rilis resmi v1.4.13 `arsip-biner-p661n-part10.zip`
  (banner, audio, video, mipmap, `assets/mt6833_payload.bin`) dan
  dicatat SHA-256-nya di laporan rilis.
- Revert: salin isi `src/main` kembali ke
  `proyek/sumber-aplikasi-kanonik/app/src/main`, lalu buang file baru
  `usb/Kamakiri2Logic.kt` dan blok v1.4.14 di `MainActivity.kt`,
  `DaPatchLogic.kt`, `BromClient.kt`, `LogSeverityLogic.kt`.
