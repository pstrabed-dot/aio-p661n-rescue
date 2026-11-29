# Temuan Grup Telegram ITEL P55 5G INDONESIA — Metode Flash, Lock/Unlock BL, Up FW, Rescue
Riset 27 Nov 2026 lewat Telegram Web, topik Diskusi (167rb pesan) + RECOVERY & FIRMWARE. Semua kata kunci dicari: full flash, flash fw, lock bl, lock bootloader, relock, SP Flash, mtkclient, seccfg, up fw, V124, V612, V660, disable vbmeta, super.img, flashable firmware, matot, red state, hardbrick, test point, DA, auth, ubl. Laporan mentah lengkap ada di riwayat chat side "Android tool to fix Itel P55 5G" 27 Nov 18:08.

## Vonis utama
- **SP Flash Tool MATI untuk P661N** — konsensus grup (Yoga, John, yesyes, Deleted Account): "tidak bisa / ga bisa / don't use". Full flash BUKAN lewat BROM/SP Flash.
- **Lock BL TIDAK pakai mtkclient/seccfg** — nol metode seccfg di grup. Lock = `fastboot flashing lock` SETELAH full flash stok.
- **Auth wajib sejak update v80** (ItzRieyu): MT6833 Transsion butuh auth; jalur BROM gratis mentok SLA/DA. Rescue matot berbayar = AMT (sewa akun+5 kredit < Rp150rb, cek server on) / CarlCare.

## Full flash fw (metode grup)
1. **AUP (Android Utility Pro) — standar di PC:** menu Xiaomi → Flasher → load `MT6833_Android_scatter.txt` (scatter LUAR, bukan scatter Global) → Firmware Update (Fastboot). Preloader TIDAK dicentang (Rabbids). Auto Reboot diperdebatkan (matikan bila mau lanjut flash super Global; Yoga 26 Nov menyalakan untuk kasus recovery).
2. **Manual fastboot per-slot (catatan Rose "lock-bootloader", Tested by @KlimpLawsen):** flash boot_a/b, vbmeta_a/b, vbmeta_system_a/b, vbmeta_vendor_a/b, lk_a/b, userdata, dtbo_a/b, lalu super LUAR global, lalu super DALAM global, lalu `fastboot -w`, lalu `fastboot flashing lock`. Peringatan catatan: flash SEMUA, kalau tidak bootloop. vendor_boot tidak ada di daftar ini (pertanyaan Neko 5 Nov tak terjawab).
3. **Varian --slot=all (Neko, 6 Nov 2026, lapor sukses):** boot, vendor_boot, vbmeta x3, lk, dtbo semua `--slot=all`, super, userdata, `fastboot -w`, reboot tes boot.
4. **VendoraTools.py:** flash tee + recovery, reboot fastbootd, tulis AndroidScatter lalu GlobalScatter (2x flash), set_active a, -w, flashing lock. Ada laporan sukses lock (Miryhyoto, fw612) dan laporan red state (my name is, Apr 2025 — pulih via paksa bootloader → UBL ulang → akhirnya lock via AMT).
5. **fastboot-flasher (transsion-graveyard, GitHub)** — alternatif gratis AUP; uncheck tkv dan tranfs (Sang Ikan). Z lapor sukses setelah bootloop AUP.
6. **Flashable firmware via recovery (tanpa PC):** v80 (@goupstream) & V612 (Klow, Tested by @KlimpLawsen). Urutan Up FW V124→V612 (Yoga 23 Nov 2026): flash disable vbmeta flashable → flash flashable firmware → flash super.img as super (ambil super.img dari dalam zip) → format data. Grup juga punya pesan pin: "Jangan Flash di Recovery ya Adik2" + laporan gagal full flash di OFox (Grox) — jalur recovery tidak bebas risiko.
7. **AMT / Phoenix Tool (berbayar):** AMT bisa flash scatter, auto lock BL, hapus preloader untuk masuk BROM. Phoenix ada laporan gagal (Newzy).
8. **super.img ada DUA di paket stok:** luar (±4 GB) dan dalam folder Global (±1 GB). Untuk V612 "beneran", flash super DALAM Global (jell). Beberapa metode flash keduanya berurutan (luar lalu dalam).

## Lock BL (metode grup)
- **Syarat mutlak:** semua partisi stok, KEDUA slot bersih. Slot B kotor = red state (Neko, Ryo). Tidak bisa lock di custom ROM / keadaan root (banyak laporan red state/bootloop: Nurul, Deleted Account, Mpokk, Sanda N).
- **Panduan aman terlengkap (Your My, 24 Mar 2026, tested @sytemGelap):** Reset di OFox → flash full fw (AUP) → BOOT KE SISTEM dulu, pastikan normal stok → Factory Reset di Pengaturan → masuk fastboot → cek `current-slot` HARUS a → `fastboot flashing lock` (konfirmasi Volume Up di HP) → HP wipe otomatis & reboot ke setup awal. Tanda sukses: tidak ada Orange/Red State.
- **Aturan Arthur (13 Nov 2026):** setelah full flash JANGAN langsung lock — reboot & tes boot dulu, baru balik fastboot dan lock.
- **AUP auto-lock:** full flash di AUP bisa mengunci BL otomatis (Rabbids) — tapi kasus terburuk Alif (Mar 2025): habis downgrade AUP langsung ke-lock + bootloop fastboot + tidak bisa unlock lagi. Dugaan grup: lk kena.
- Bahan lock (Arthur): MTK driver, AUP, platform tools, zip stok ROM full.

## Unlock BL (UBL)
- Catatan Rose: Developer options → Buka Kunci OEM + USB debugging → `adb reboot bootloader` → `fastboot flashing unlock` → bila takut bootloop: `fastboot --disable-verity --disable-verification flash vbmeta vbmeta.img`. UBL menghapus data otomatis. Sang Ikan: OEM unlock butuh login akun Itel (anggota lain, Neko, bilang tidak perlu bila toggle OEM sudah nyala — belum sepakat).

## Up FW
- V124 ke bawah = kernel 4.19, recovery di partisi boot. V612 ke atas = kernel 5.10, recovery di vendor_boot. Jangan flash recovery ke partisi yang salah.
- V612/V660 dianggap sama (kernel sama); flashable V660 TIDAK ADA. HP habis up ke V612 bisa tampil "V571" di Tentang ponsel — itu tetap V612 asli (D-DNI).
- fw kecil (fw_P661N_V612_250106.zip, 114,5 MB) = penyama versi untuk pasang cusrom, BUKAN alat up fw / fix brick (miuzukaaaa).

## Rescue brick/mat
...[truncated 1095 chars]