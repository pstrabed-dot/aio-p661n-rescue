# AIO BROM PC Simple — panduan 5 menit (Windows x64)

File: `AIO-BROM-PC.exe`  
Unduh: https://github.com/pstrabed-dot/aio-p661n-rescue/releases/download/pc-simple-2026.12.14/AIO-BROM-PC.exe  
Ukuran: 1.951.087 byte  
SHA-256: `cf990b87e012a35111939459defc8616c78fa3729a3addde72829b393d54d245`  
Windows 10/11 64-bit. File belum ditandatangani: kalau muncul SmartScreen, klik **More info → Run anyway**.

Tool ini cuma **7 tombol**. Tidak ada tombol erase, format, atau tulis partisi.

## Urutan untuk unit D-DNI

1. Taruh `.exe` di folder biasa, misalnya `Downloads\AIO`. Jangan di `Program Files` — tool menulis file dump + log di folder yang sama.
2. Buka aplikasi → klik **Start Monitor**.
3. Colok HP mati **tanpa menekan tombol**. Tunggu log `PRELOADER 0x2000` + `Handshake OK`.
4. *(Opsional — dump dari file sudah dianalisis offline dan tidak wajib diulang.)* Klik **Dump Preloader**. Kalau muncul `status 0x1000 - CRYPTO_INIT_FAIL`, itu normal: perangkat menolak baca RAM. Jangan cabut saat proses berjalan.
5. Kirim ke chat: baris `SHA-256:` (kalau dump sempat tersimpan) dan `logs\aio-brom-pc-*.txt`.
6. Klik **Enter BROM (Test)**, lalu klik **Yes**. **Kabel tetap tercolok, jangan tekan tombol apa pun** — tidak perlu tahan Vol Up.
   - Log `BROM 0x0003 is active` → klik **Run Kamakiri2**.
   - Log `PRELOADER 0x2000` lagi → berhenti. Cabut kabel, tunggu 10 detik, restart aplikasi, kirim log. Jangan coba lagi di aplikasi yang sama.

## Isi 7 tombol

| Tombol | Fungsi | Menulis? |
|---|---|---|
| **Start Monitor** | Cari HP MediaTek, handshake, jalankan tes read-only otomatis | Tidak |
| **Dump Preloader** | Baca RAM `0x00200000` dengan pola/panjang mtkclient, simpan `.bin` + SHA-256 | Tidak |
| **Enter BROM (Test)** | Tulis 4 register volatil (0xAD98 → 0x1001A100, bit 0 → 0x1001A108, 0 → 0x1001A100, 0x444CFFFD → 0x1001A080/BOOT_MISC0, dari dump + mtkclient `reset_to_brom()`), tutup port, tunggu BROM; satu percobaan | Tidak menulis flash |
| **Run Kamakiri2** | Hanya dari BROM `0x0003` + HW `0x0989`: payload 612 B + DA1 pasangan ke SRAM, handshake, JUMP_DA | SRAM saja |
| **Read BROM Registers** | Baca kandidat `0x1001A080`, `0x1001A100`, `0x1001A108`, `0x10000818`, `0x10007000/08` | Tidak |
| **Disconnect** | Tutup sesi dan port | Tidak |
| **Guide** | 7 metode masuk BROM + status bukti | Tidak |

## Batas jujur

- **Tidak ada jaminan 100% masuk BROM.** BROM `0x0003` belum pernah muncul di unit ini; urutan register `Enter BROM (Test)` sekarang **belum terbukti di perangkat fisik**.
- `Enter BROM (Test)` hanya satu percobaan per proses aplikasi. Gagal → cabut kabel, tunggu 10 detik, restart aplikasi, kirim log.
- Kamakiri2 juga belum pernah terbukti di unit ini. Gerbangnya benar: sesi preloader `0x2000` ditolak.
- **Alamat `BOOT_MISC0` MT6833 terkonfirmasi dari preloader dump analisis:** `0x1001A080`. Urutannya (0xAD98 → 0x1001A100 `misc_lock`, bit 0 → 0x1001A108 `rst_con`, 0 → `misc_lock`, 0x444CFFFD → `BOOT_MISC0`) sesuai `reset_to_brom()` mtkclient dan kode preloader di VA `0x2359C4`. Register ini volatil — power-cycle menghapusnya.
- Jalur paling pasti yang dikenal tetap **auth resmi / service center full flash seversi**.

## Build ulang

Butuh Python 3 + `x86_64-w64-mingw32-gcc`:

```bash
./pc/tools/build-windows.sh /folder/berisi/3-aset
```

Tiga aset wajib:
- `MT6833_2.bin` (771.152 B, SHA `fd05df0a...`)
- `MT6833_2-PAIR-KAMAKIRI.bin` (771.152 B, SHA `ca053daf...`)
- `mt6833_payload.bin` (612 B, SHA `92159054...`)
