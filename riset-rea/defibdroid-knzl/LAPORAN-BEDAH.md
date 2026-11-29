# Bedah DefibDroid_1.0_37_knzl.apk — Laporan Reverse Engineering

- File: `DefibDroid_1.0_37_knzl.apk`, 18 MB, sha256 `3452793ce961869ea42938be801c5016e301474c4433c13cd24a1818eb16e983`
- Tanggal bedah: 28 Nov 2026 (analisis statis bytecode DEX via dexdump; APK tidak dijalankan)
- Package: `com.aistudio.rescuedroidmtk.x8v2kp`, versionName 1.0, MainActivity `com.example.MainActivity`

## Identitas build (bukti)

- Package `com.aistudio.*` + kelas `com.example.*` = hasil generate **Google AI Studio** (vibe coding), bukan build studio/komersial.
- Ditandatangani **Android Debug certificate** (CN=Android Debug, sha256 0889334f…e450).
- `android:debuggable=true`, `allowBackup=true`, build debug tanpa minify (D8 compilation-mode debug) — total DEX mentah ±57 MB, mayoritas library Compose/Kotlin.
- Tidak ada folder `assets/`, tidak ada DA/auth/scatter bawaan, tidak ada native library selain `libandroidx.graphics.path.so`.
- Permission hanya: VIBRATE, WAKE_LOCK, INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE. Tidak ada root, tidak ada `Runtime.exec`, tidak ada URL eksternal/telemetri — satu-satunya HTTP adalah server lokal Wireless WebDrop (127.0.0.1 / 192.168.43.1:8080).

## Yang BENERAN ditulis (lapisan bawah)

| Bagian | Bukti |
|---|---|
| USB transport (`MtkUsbTransportManager`) | `openDevice`, `claimInterface`, `bulkTransfer` IN/OUT ter-chunk 16 KB, cek detach & timeout, exception khusus. Kode sungguhan. |
| Deteksi perangkat | `device_filter.xml`: MTK 0x0E8D:0x0003 (BROM), 0x2000/0x2001 (Preloader), Qualcomm 0x05C6:0x9008, Unisoc 0x1782:0x4D00, interface ADB/fastboot. |
| Gerbang koneksi | `ensureUsbReadyForProtocol()` menolak jalan bila tidak ada target USB fisik ("No physical USB OTG target connected"). UI tidak pura-pura jalan tanpa kabel. |
| BROM handshake & identitas | Sync [0xA0,0x0A,0x50,0x05] mengharap ACK [0x5F,0xF5,0xAF,0xFA]; konstanta perintah benar: GET_HW_CODE 0xFD, GET_HW_SW_VER 0xFC, GET_TARGET_CONFIG 0xD8, SEND_DA 0xD7, JUMP_DA 0xD5, SEND_AUTH 0xE0, WRITE32 0xD4. `queryTargetIdentity` dan `injectAuthTokenIfRequired` benar-benar membaca balasan/status. |
| Fastboot engine | Protokol standar dan dicek: `getvar:`, `download:%08x` → DATA → kirim data → `flash:` dengan parsing OKAY/FAIL/INFO. Ini implementasi paling benar di APK ini. |
| ADB reboot | CNXN handshake + OPEN `reboot:bootloader` — sederhana, masuk akal. |
| Alat file offline | ScatterParser (parse scatter.txt), AvbVbmetaPatcher (flags AVB di offset 0x78 — benar), BootloaderControlBlockBuilder (BCB misc), WirelessWebDropServer (ServerSocket sungguhan), tema/customizer. Murni lokal, memang jalan. |
| Red State Fix | Isinya fastboot flash vbmeta yang flags-nya dipatch (0x78 → 0x03) / vbmeta sintetis 4096 byte. Mekanisme nyata *lewat jalur fastboot*, bukan sulap. |

## Yang GIMMICK (klaim sukses tanpa verifikasi — fire-and-forget)

Pola berulang: fungsi mengirim byte ke kabel lalu **langsung menulis log sukses tanpa pernah membaca satu byte pun balasan perangkat**.

| Fitur | Bukti bytecode | Kenapa mustahil/diragukan |
|---|---|---|
| **SLA/DAA Bypass MT6833** | `executeSlaDaaBypassForMt6833` = 70 baris, isinya 2× `write32Register` (WDT 0x10007000, "clearing SRAM flags @0x001021EC") + log "bypass active. Unauthenticated DA & partition writes permitted." `write32Register` sendiri: 1 bulkWrite, **0 bulkRead, return void** — status BROM tidak pernah dibaca. | Di MT6833 asli, SLA/DAA tidak gugur oleh WRITE32 seperti ini. Bandingkan riset AIO sendiri: mtkclient berhenti di "SLA required" tanpa kunci Transsion; Penumbra untuk MT6833 pun mentok. |
| **Upload DA pipeline** | `uploadDownloadAgentPipeline`: 387 baris, 5 bulkWrite, **0 bulkRead**. | Protokol BROM asli mewajibkan baca status sesudah SEND_DA dan handshake dengan DA1 yang sudah berjalan. Di sini sesudah JUMP_DA langsung diklaim "DA2 Flash Engine active… storage unlocked", dan DA2 di-stream seolah SEND_DA kedua — model protokol salah (DA2 berjalan lewat protokol DA, bukan BROM). |
| **Parse DA** | `parseAndSplitDaBinary`: split offset tetap (DA1 di 0x200000, potongan ukuran tetap), bukan parse header MTK AllInOne DA per hw-code/entry. Bila user tidak memilih file DA: aplikasi mengirim **"64 KB generic DA1/DA2 probe stub"** (string verbatim di ViewModel). | DA asli akan terpotong salah; stub generik tidak mungkin dieksekusi BROM/DA perangkat nyata. |
| **Write/readback partisi via DA** | `writePartitionViaDa`: 2 bulkWrite, 0 bulkRead, perintah "DA2_CMD" 0x5A/0x5B/0x5C, log "%d bytes verified". | Kode perintah itu bukan protokol DA MediaTek yang dikenal; "verified" diklaim tanpa membaca apa pun. |
| **Qualcomm EDL 9008** | `executeQualcommEdl9008HandshakeAndFirehose`: 82 baris, 2 bulkWrite, **0 bulkRead**. | Tidak membaca Sahara HELLO, **tidak pernah meng-upload firehose programmer**, langsung kirim XML `<configure>` lalu klaim "Firehose configured… Ready for rawprogram0.xml". Di perangkat 9008 nyata urutan ini tidak bisa bekerja. |
| **Unisoc FDL** | `executeUnisocFdlHandshake`: 3 bulkWrite, **0 bulkRead**, log "HDLC framing synchronized (… CRC16-XMODEM verified)". | "Verified" tanpa membaca satu byte pun dari target. |
| **Force Fastboot MT6833** | Rantai: handshake → SLA bypass (palsu, di atas) → tulis payload LK/misc lewat jalur DA (palsu) → WRITE32 WDT buta → klaim "Device successfully forced into Fastboot Mode!". | Dibangun di atas dua lapisan yang tidak terverifikasi; WDT register write pun tidak dicek statusnya. |
| **Anti-Rollback Guard** | Fungsi bernama `updateSimulatedDeviceArbIndex` — indeks ARB "perangkat" berasal dari input/simulasi UI, diteruskan ke `runAntiRollbackVerification`. | Bukan dibaca dari perangkat (getvar/DA). Guard-nya membandingkan angka karangan pengguna vs berkas. |
| **One-Click Root Rescuer** | Log jujurnya sendiri: "Armed Magisk/KernelSU Safe-Mode BCB payload … **in memory**. Connect target via OTG to commit." Commit-nya memakai jalur misc/DA yang sama seperti di atas. | Payload BCB-nya nyata sebagai byte, jalur menuliskannya yang tidak terbukti. |

## Proporsi isi

Kode protokol+data+USB aplikasi sendiri hanya ±200 KB DEX (classes4+classes5), ViewModel ±1,2 MB mayoritas UI Compose, ditambah dex khusus tema (classes3) dan fitur customizer tampilan besar (tema warna, banner — termasuk gambar banner kucing `banner_defibdroid_cat_cup.jpg`, TTS coach, getar). Fokus pembuatannya jelas di tampilan dan daftar fitur, bukan di kebenaran protokol.

## Risiko

- **Bukan malware**: tidak ada telemetri, pencurian data, atau server eksternal. (Keyakinan tinggi, dari pemindaian seluruh string & permission.)
- **Risiko nyata = menyesatkan + setengah-jalan**: pengguna bisa yakin DA sudah naik / partisi sudah tertulis / vbmeta sudah aman padahal perangkat tidak pernah mengonfirmasi apa pun. Menulis partisi dengan jalur buta seperti ini, kalau sebagian byte benar-benar masuk, justru bisa memperparah brick.
- Build debug bertanda tangan debug key: bukan rilis produksi.

## Vonis

**Campuran, condong gimmick di fitur headline-nya.**

- Fondasi: **beneran** — transport USB, deteksi, handshake BROM tahap awal, fastboot, dan alat file offline ditulis sungguhan dan sebagian mengikuti protokol yang benar.
- Fitur penyelamat yang dijual namanya — SLA/DAA bypass MT6833, DA pipeline, tulis/baca partisi via DA, Force Fastboot, Qualcomm EDL, Unisoc FDL — **gimmick berjubah protokol**: byte dikirim betulan ke kabel, tetapi tanpa verifikasi balasan perangkat, beberapa langkah protokolnya memang tidak ada/ngarang, lalu UI menyatakan berhasil.
- Untuk Itel P55 5G (MT6833) yang brick: jangan jadikan andalan unbrick. Yang realistis bisa dipakai hanyalah fungsi fastboot-nya (syarat: target masih bisa masuk fastboot) dan alat offline-nya (patch vbmeta, parse scatter, BCB).

Tingkat keyakinan: **Tinggi** untuk vonis fire-and-forget & asal-usul AI Studio/debug (bukti langsung bytecode: hitungan bulkRead = 0, string stub, sertifikat debug). **Sedang** untuk "fastboot-nya bekerja di perangkat nyata" — protokolnya benar di atas kertas, tetapi tidak ada bukti uji perangkat; analisis ini statis, APK tidak dijalankan.
