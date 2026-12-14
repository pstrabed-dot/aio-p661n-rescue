# AIO BROM PC Simple — panduan 5 menit (Windows x64)

File: `AIO-BROM-PC.exe`  
Unduh: https://github.com/pstrabed-dot/aio-p661n-rescue/releases/download/pc-simple-2026.12.14/AIO-BROM-PC.exe  
Ukuran: 1.949.490 byte  
SHA-256: `ff1c04a7e81775e8df61769853138c9add8504d2ae18699314ae346fa276108e`  
Windows 10/11 64-bit. File belum ditandatangani: kalau muncul SmartScreen, klik **More info → Run anyway**.

Tool ini cuma **7 tombol**. Tidak ada tombol erase, format, atau tulis partisi.

## Urutan untuk unit D-DNI

1. Taruh `.exe` di folder biasa, misalnya `Downloads\AIO`. Jangan di `Program Files` — tool menulis file dump + log di folder yang sama.
2. Buka aplikasi → klik **Start Monitor**.
3. Colok HP mati **tanpa menekan tombol**. Tunggu log `PRELOADER 0x2000` + `Handshake OK`.
4. Klik **Dump Preloader**. Tunggu sampai muncul `Saved:` + `SHA-256:`. Jangan cabut saat proses berjalan.
5. Kirim ke chat: file `preloader-p661n-*.bin`, baris `SHA-256:`, dan `logs\aio-brom-pc-*.txt`.
6. **Baru setelah dump selesai**: tahan **Volume Up**, klik **Enter BROM (Test)**, lalu klik **Yes**. Tahan Vol Up ±5 detik setelah HP reboot.
   - Log `BROM 0x0003 is active` → lepas Vol Up, klik **Run Kamakiri2**.
   - Log `PRELOADER 0x2000` lagi → berhenti. Jangan ulangi crash. Kirim log.
7. Kalau dump gagal menemukan pola, tool menyimpan `preloader-ram-probe-*.bin` (64 KB). Kirim file itu juga.

## Isi 7 tombol

| Tombol | Fungsi | Menulis? |
|---|---|---|
| **Start Monitor** | Cari HP MediaTek, handshake, jalankan tes read-only otomatis | Tidak |
| **Dump Preloader** | Baca RAM `0x00200000` dengan pola/panjang mtkclient, simpan `.bin` + SHA-256 | Tidak |
| **Enter BROM (Test)** | Kirim READ32 ke alamat 0 (crash mode 1), tutup port, tunggu BROM sambil tahan Vol Up; satu percobaan | Tidak menulis flash |
| **Run Kamakiri2** | Hanya dari BROM `0x0003` + HW `0x0989`: payload 612 B + DA1 pasangan ke SRAM, handshake, JUMP_DA | SRAM saja |
| **Read BROM Registers** | Baca kandidat `0x1001A080`, `0x1001A100`, `0x1001A108`, `0x10000818`, `0x10007000/08` | Tidak |
| **Disconnect** | Tutup sesi dan port | Tidak |
| **Guide** | 7 metode masuk BROM + status bukti | Tidak |

## Batas jujur

- **Tidak ada jaminan 100% masuk BROM.** BROM `0x0003` belum pernah muncul di unit ini; crash + tahan Vol Up belum terbukti.
- Crash preloader sendirian sudah terbukti gagal. `Enter BROM (Test)` hanya satu percobaan per proses aplikasi.
- Kamakiri2 juga belum pernah terbukti di unit ini. Gerbangnya benar: sesi preloader `0x2000` ditolak.
- Alamat `BOOT_MISC0` MT6833 **belum dikonfirmasi**. Tool hanya membaca register; jangan menulis register sebelum dump dianalisis.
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
