# RE Penumbra/Antumbra — Ringkasan (laporan penuh: ~/workspace/rea-cases/penumbra/RE-PENUMBRA.md)

Dibedah dari kode sumber v2.0.0 (crate penumbra-mtk), statis, tanpa menjalankan biner. Parsing DA/auth sebenarnya ada di crate eksternal `hacc`; basis data SoC di `acon`.

**Arsitektur:** trait port tunggal (bulk + ctrl transfer) dengan backend nusb/libusb/serial → PlProtocol (handshake BROM/preloader: sekuens A0 0A 50 05, balasan XOR 0xFF; perintah info BE) → SendDa+JumpDa (DA1) → protokol V5 XFlash (paket magic 0xFEEEEEEF, sync 0xC0, EMI dari preloader, BootTo untuk DA2) atau V6 XML (CMD:START/END, SetRuntimeParameter, NotifyInitHw). Pemeriksaan keamanan berlapis: target_config bitmask (bit0 SBC, bit1 SLA, bit2 DAA) saat init → DAA memverifikasi tanda tangan DA1 → DA SLA di dalam DA2 (tantangan hrid/rnd/soc_id, dijawab RSA-OAEP via SetRemoteSecPolicy; fallback tanda tangan dummy 256 byte nol hanya di build exploits).

**Eksploit (dicoba otomatis berurutan saat upload DA):** Unfused → Linecode → Carbonara → (V6: HeapBait).
- **Linecode/Kamakiri2:** penyalahgunaan SET_LINE_CODING (0x21/0x20, buffer 12 byte = line coding + u32) menjadi primitif SysRegionAccess BROM; payload ARM tunggal (brom_defuse.bin) + tabel per-SoC {hw_code, wdt, ptr_usbdl, ptr_da, cert_addr}. **Tabel `scripts/data/kamakiri.csv` memuat hw_code 0x989 = MT6833** (wdt 0x10007000, ptr_usbdl 0xDFE0, ptr_da 0xE4A0, cert 0x100A00) — keyakinan tinggi. Syarat: mode BROM murni + port sanggup ctrl transfer.
- **Carbonara:** timpa slot hash DA2 di memori DA1 lewat BootTo beralamat liar (V5: slot = posisi "MMU MAP: VA" − 0x30; hash MD5/SHA1/SHA256 dideteksi dari panjang). **Tetap butuh DA1 bertandatangan** (atau unfused/Linecode dulu) — dokumentasi resmi: DAA aktif tanpa DA1 signed = error 0xC0070004. Mati di DA yang BootTo-nya sudah dipaksa ke 0x40000000.
- **HeapBait:** overflow heap DA2 V6 via CMD:SECURITY-SET-ALLINONE-SIGNATURE; untuk V6 anti-Carbonara; kemungkinan tak relevan di P661N (sedang).

**Auth — koreksi penting atas asumsi gelombang sebelumnya:**
- Keyring lokal (`localslakeyring`) berisi **tepat 1 kunci privat RSA: "Motorola ODMs"** (G24/G15/G05/E15/G06/G17). **Tidak ada kunci Tecno/Infinix/Itel di repo publik** (pencarian menyeluruh nol). Tak cocok → NoMatchingKeyFound.
- "Fidetec/Fenix" **tidak ditemukan** di repo ini. Yang ada: RemoteSigner — klien HTTP ke server tanda tangan yang dikonfigurasi sendiri (login Bearer, /api/v1/can-sign|is-authorized|sign, izin per tujuan brom/pl/meta/da_sla); servernya tidak dibagikan.
- Berkas `--auth` = GFH sv5 standar (TOOL_AUTH berisi kunci *publik* SLA) — dipakai untuk SendAuth (DAA) + modulus tantangan SLA.

**Berkas grup:** tecno.auth sekelas auth_sv5.auth lokal 2.256 byte (identik dengan unggahan user 22 Nov) — formatnya persis yang Penumbra terima (tinggi). MT6833_2.bin (753 KB) tidak ada di repo/zip kita; Penumbra hanya menerima DA multi-entri standar (header MTK_DOWNLOAD_AGENT, entri 0xDC B/SoC); 753 KB paling konsisten dengan satu entri DA utuh — isi tak bisa divonis tanpa berkasnya (rendah).

**Perintah:** baca-saja = pgpt, read/upload, read-flash, read-all, read-offset, peek/peek32, storageinfo, getactiveslot (+patchda lokal). Tulis = write/download, write-flash, write-all, write-offset, erase, format, scatter, seccfg, rpmb, poke/poke32, efuse tulis, setactiveslot, crash, boot-pl. Catatan: pgpt pun butuh DA sudah naik.

**Portabilitas Android:** seluruh logika protokol murni aliran byte + ctrl transfer → bisa diimplementasikan di atas USB Host API; **tidak ada yang mustahil secara teknis**. Risiko praktis saja: klaim interface PID BROM di HP host non-root, dan izin USB ulang saat re-enumerasi PID (0x0003 → 0x2001).

**Vonis fitur Uji BROM Baca-Saja kita:**
1. ✅ Bangun: handshake + GetHwCode/GetTargetConfig/GetSocId → laporan SBC/SLA/DAA dari bitmask — murni baca-saja (tinggi).
2. ✅ Bangun: inspektur offline header DA + GFH auth untuk memvonis berkas dari user (tinggi).
3. ⚠️ Kondisional: SendAuth→SendDa→JumpDa→pgpt saja bila user memasok DA+auth, sesudah (1) terbukti di perangkat.
4. ❌ Mati terbukti: mengandalkan keyring Penumbra untuk SLA Transsion; Carbonara tanpa DA1 signed.
5. 🔶 Riset terpisah (bukan baca-saja): Linecode punya entri MT6833 — satu-satunya jalur teori melewati DAA P661N, tapi eksploit tulis-memori BROM; keputusan uji perangkat di tangan user.
