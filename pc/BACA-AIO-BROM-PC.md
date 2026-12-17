# AIO BROM PC Simple — panduan 5 menit (Windows x64)

File: `AIO-BROM-PC.exe`  
Unduh: https://github.com/pstrabed-dot/aio-p661n-rescue/releases/download/pc-simple-2026.12.14/AIO-BROM-PC.exe  
Ukuran: 1.956.396 byte  
SHA-256: `609326125c3fd12655cb03ed0c4ac9c99b32bec9f9e14030ada9ecd7d162ccbc`  
Windows 10/11 64-bit. File belum ditandatangani: kalau muncul SmartScreen, klik **More info → Run anyway**.

Tool ini cuma **7 tombol**. Tidak ada tombol erase, format, atau tulis partisi.

## Urutan untuk unit D-DNI

1. Taruh `.exe` di folder biasa, misalnya `Downloads\AIO`. Jangan di `Program Files` — tool menulis file dump + log di folder yang sama.
2. Buka aplikasi → klik **Start Monitor**.
3. Colok HP mati **tanpa menekan tombol**. Tunggu log `PRELOADER 0x2000` + `Handshake OK`.
4. *(Opsional — dump dari file sudah dianalisis offline dan tidak wajib diulang.)* Klik **Dump Preloader**. Kalau muncul `status 0x1000 - CRYPTO_INIT_FAIL`, itu normal: perangkat menolak baca RAM. Jangan cabut saat proses berjalan.
5. Kirim ke chat: baris `SHA-256:` (kalau dump sempat tersimpan) dan `logs\aio-brom-pc-*.txt`.
6. Klik **Enter BROM (Test)**, lalu klik **Yes**. **Kabel tetap tercolok, jangan tekan tombol apa pun** — tidak perlu tahan Vol Up. Versi ini masuk lewat **sesi DA**: kirim DA1 stok → Stage 3a → BOOT_TO DA2 stok → baca register via DA2 → tulis urutan register via perintah register DA2. Prosesnya ±30–60 detik; jangan cabut kabel di tengah.
   - Log `BROM 0x0003 is active` → klik **Run Kamakiri2**.
   - Log `DA register WRITE ... rejected` (kemungkinan besar status `0xC004000D` — whitelist register DA2 stok kosong) → **tidak ada yang tertulis**. Berhenti di sini: cabut kabel untuk mengakhiri sesi DA, tunggu 10 detik, restart aplikasi, kirim log. Jangan coba lagi di aplikasi yang sama.
   - Log `PRELOADER 0x2000` lagi → berhenti. Cabut kabel, tunggu 10 detik, restart aplikasi, kirim log. Jangan coba lagi di aplikasi yang sama.

## Isi 7 tombol

| Tombol | Fungsi | Menulis? |
|---|---|---|
| **Start Monitor** | Cari HP MediaTek, handshake, jalankan tes read-only otomatis | Tidak |
| **Dump Preloader** | Baca RAM `0x00200000` dengan pola/panjang mtkclient, simpan `.bin` + SHA-256 | Tidak |
| **Enter BROM (Test)** | Rantai sesi DA: DA1 stok ke SRAM + Stage 3a → BOOT_TO DA2 stok (tanpa patch; DA1 memeriksa digest-nya) → baca `0x1001A080/0x1001A100/0x1001A108` via DA2 → tulis 4 register volatil via perintah register DA2 (0xAD98 → misc_lock, bit 0 → rst_con, 0 → misc_lock, 0x444CFFFD → BOOT_MISC0), berhenti di penolakan pertama; satu percobaan | Tidak menulis flash |
| **Run Kamakiri2** | Hanya dari BROM `0x0003` + HW `0x0989`: payload 612 B + DA1 pasangan ke SRAM, handshake, JUMP_DA | SRAM saja |
| **Read BROM Registers** | Baca kandidat `0x1001A080`, `0x1001A100`, `0x1001A108`, `0x10000818`, `0x10007000/08` via READ32, lalu register PMIC `0x0A88` via cmd `0xC6` (observasi bit gerbang usbdl — read-only) | Tidak |
| **Disconnect** | Tutup sesi dan port | Tidak |
| **Guide** | 7 metode masuk BROM + status bukti | Tidak |

## Batas jujur

- **Tidak ada jaminan 100% masuk BROM.** BROM `0x0003` belum pernah muncul di unit ini. Jalur register dari sesi preloader **terbukti ditolak** di unit ini (Opsi 2, langkah 1 WRITE32, status `0x1001`); jalur DA ini memakai perintah register bawaan DA2 stok yang di belakang whitelist kosong — penolakan status `0xC004000D` tanpa menulis apa pun adalah hasil yang paling mungkin, dan itu **belum terbukti di perangkat** sampai log uji pertama masuk.
- `Enter BROM (Test)` hanya satu percobaan per proses aplikasi. Gagal/ditolak → cabut kabel, tunggu 10 detik, restart aplikasi, kirim log.
- Kamakiri2 juga belum pernah terbukti di unit ini. Gerbangnya benar: sesi preloader `0x2000` ditolak.
- **Alamat `BOOT_MISC0` MT6833 terkonfirmasi dari preloader dump analisis:** `0x1001A080`. Urutannya (0xAD98 → 0x1001A100 `misc_lock`, bit 0 → 0x1001A108 `rst_con`, 0 → `misc_lock`, 0x444CFFFD → `BOOT_MISC0`) sesuai `reset_to_brom()` mtkclient dan kode preloader di VA `0x2359C4`. Register ini volatil — power-cycle menghapusnya.
- **Kenapa DA2-nya stok, tidak dipatch?** DA1 stok menolak DA2 yang digest-nya tidak cocok dengan slot tertanamnya (`0xC0070004`), dan DA1 ter-patch tidak akan lolos verifikasi tanda tangan DA (DAA aktif). Jadi patch gerbang register ala mtkclient tidak bisa dipakai dari sesi preloader ini; yang dites justru gerbang stok DA2 itu sendiri.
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
