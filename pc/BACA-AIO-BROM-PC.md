# AIO BROM PC — panduan singkat (Windows x64)

File: `files/AIO-BROM-PC.exe`  
Unduh langsung: https://github.com/pstrabed-dot/aio-p661n-rescue/releases/download/pc-brom-2026.12.14/AIO-BROM-PC.exe  
Ukuran: 1.950.002 byte  
SHA-256: `21f9610ac85c4cb1619fa0f16cd76a926a71a00bc51d9fa4e7bc80c47577dd50`  
Build: 14 Des 2026, dari `pc/src/` + aset terpin.

## Cara pakai (paling aman)

1. Colok **tidak** dulu. Buka `AIO-BROM-PC.exe`.
2. Tekan **Mulai Pantau**.
3. Colok unit mati ke PC. Aplikasi menyambung sendiri dan menjalankan **Tes Read-Only**.
4. Baca log:
   - `BROM 0x0003` → unit sudah di BROM. Lanjut **Run BROM Patch (Kamakiri2)**.
   - `PRELOADER 0x2000` → unit hanya membuka preloader. Jangan harap Kamakiri jalan di sesi ini.
5. Kalau preloader: tahan **Volume Up**, klik **Masuk BROM (uji)**, tahan ±5 detik setelah unit reboot.
   - Ini **satu percobaan** per aplikasi. Kalau kembali `0x2000`, berhenti dan kirim log.
   - Pemantauan di-arm ulang otomatis; tidak perlu klik **Mulai Pantau** lagi.
6. Kalau tetap preloader: klik **Dump Preloader** dan **Probe Register BROM**. Kirim file + log.
7. Jangan cabut saat proses dump/probe berjalan.

## Isi tombol

| Tombol | Fungsi | Menulis? |
|---|---|---|
| Mulai Pantau | Memantau USB MediaTek, menyambung otomatis, handshake, tes read-only | Tidak |
| Tes Read-Only | Baca HW code, target config, SOC ID, ME ID, watchdog | Tidak |
| Masuk BROM (uji) | Kirim READ32 ke alamat 0 (crash mode 1 mtkclient) + minta tahan Vol Up; tunggu PID 0x0003 | Tidak menulis flash |
| Run BROM Patch (Kamakiri2) | Hanya BROM 0x0003 + HW 0x0989: payload 612 B ke SRAM, handshake, SEND_DA pasangan, JUMP_DA, sync 0xC0 | SRAM saja |
| Send DA | Kirim DA klasik/terpilih ke SRAM; dari preloader hanya `MT6833_2.bin` terpin hash | SRAM saja |
| Pilih DA | Pilih file `.bin`, cek SHA-256 | Tidak |
| Dump Preloader | Baca RAM 0x00200000, cari pola header MTK, simpan `.bin` + SHA-256 | Tidak |
| Disconnect | Tutup sesi dan port | Tidak |
| Connect DA Session | Tempel sesi DA setelah DA menjawab 0xC0 | Tidak |
| Sync + Storage | Baca info storage (Stage 3a) | Tidak |
| Upload DA2 | Kirim DA2 pasangan ke SRAM, BOOT_TO, baca PGPT | SRAM saja |
| DevInfo | Probe info DA1 | Tidak |
| Backup NVRAM / NVDATA | Baca partisi dan simpan ke PC (butuh Stage 3b) | Membaca saja |
| Baca Partisi DA1 | Baca PGPT lewat DA1 (sebelum DA2) | Tidak |
| Periksa DA | Cek struktur/hash file DA offline | Tidak |
| Panduan Masuk BROM | 7 metode masuk BROM + status bukti | Tidak |
| Diagnosis Brick | Klasifikasi brick + jalur yang terbukti | Tidak |
| Versi Firmware | Daftar versi firmware P661N | Tidak |
| Probe Register BROM | Baca 0x1001A080 / 0x1001A100 / 0x1001A108 / 0x10000818 / watchdog | Tidak |

## Batas yang tidak dilanggar

- Tidak ada erase, format, tulis partisi, atau hapus preloader.
- Kamakiri2/Linecode **hanya** dari BROM `0x0003`; sesi preloader `0x2000` sengaja ditolak.
- Dump Preloader dan Probe Register hanya `READ32`; tidak ada `WRITE32`/`SEND_DA`.
- `Masuk BROM (uji)` adalah percobaan, **bukan jaminan**. Crash preloader sendirian sudah terbukti gagal di unit ini; varian tahan Vol Up belum terbukti.
- Alamat `BOOT_MISC0` MT6833 **belum dikonfirmasi**. Jangan menulis register sebelum dump dianalisis.

## Kalau mau kirim hasil

Kirim ke chat:
1. File `preloader-p661n-*.bin` (atau `preloader-ram-probe-*.bin`).
2. Baris `SHA-256:` dari log.
3. Seluruh log sesi (`logs\aio-brom-pc-*.txt`).

Jangan kirim file DA/APK/identitas pribadi. Log tidak berisi kredensial.

## Build ulang

Butuh Python 3 + `x86_64-w64-mingw32-gcc`:

```bash
./pc/tools/build-windows.sh /folder/berisi/3-aset
```

Tiga aset wajib:
- `MT6833_2.bin` (771.152 B, SHA `fd05df0a...`)
- `MT6833_2-PAIR-KAMAKIRI.bin` (771.152 B, SHA `ca053daf...`)
- `mt6833_payload.bin` (612 B, SHA `92159054...`)
