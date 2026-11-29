# Telegram Lanjutan — 27 Nov 2026 (Rose verbatim + grup kedua + Global + Updates + Dump + topik OC)

Sumber: penelusuran browser Telegram Web (baca-saja, gabung grup publik, DM bot Rose). Tanpa posting, tanpa unduhan berkas.

## 1. Catatan Rose grup utama — 36 catatan, diambil kata-per-kata via DM @MissRose_bot

### lock-bootloader (PENTING — daftar partisi Rose menyertakan odm + odm_dlkm)
```
FLASH THIS ON BOOTLOADER:
fastboot flash boot_a boot.img / boot_b
fastboot flash dtbo_a dtbo.img / dtbo_b
fastboot flash odm_a odm.img / odm_b
fastboot flash odm_dlkm_a odm_dlkm.img / odm_dlkm_b
fastboot flash vbmeta_a / vbmeta_b
fastboot flash vbmeta_system_a / _b
fastboot flash vbmeta_vendor_a / _b
RUN AFTER: fastboot -w ; fastboot flashing lock
WARNING: flash everything, otherwise bootloop. Tested By @KlimpLawsen
```
Catatan Muse: daftar Rose TIDAK memuat vendor_boot/lk/super — cocok dengan pola "flash manual subset + super terpisah". Wizard Lock BL kita bersandar pada Full Flash; odm/odm_dlkm kini terdokumentasi eksplisit sebagai bagian subset lock.

### cara-paksa-fastboot-via-android-utility-pro
1. instal driver mtk + vivo usb driver (di grup)
2. buka AUP v165 (gratisan bisa tanpa internet)
3. pilih MediaTek → reboot to fastboot
4. colok HP hidup atau mati, tunggu masuk fastboot

### command / letak-perintah-cmd (telegra.ph/Command-perintah-01-14)
- Bootloader: boot.img, dtbo.img, odm.img, odm_dlkm.img, vbmeta.img, vbmeta_system.img, vbmeta_vendor.img
- Fastbootd: super.img, system.img, system_dlkm.img, system_ext.img, vendor.img, vendor_dlkm.img, product.img

### tutorial-ubl-pc
UBL: OEM unlock + USB debugging → adb reboot bootloader → fastboot flashing unlock. "Takut bootloop": fastboot --disable-verity --disable-verification flash vbmeta vbmeta.img

### Catatan lain (ringkas)
- boot.img per versi tersedia sebagai file di notes: v53 (4.19.191+.img), v80 (belum dipatch), v87, v124, v612.
- flashable_v612: gofile.io/d/EwADMY; dipasang via TWRP/OFox; bootloop sesudahnya diatasi flash super dari file flashable itu sendiri.
- root-v612: tutor root 2 HP via Bugjaeger (patch boot di HP kedua) — pola yang sama dengan visi aplikasi kita.
- strong_integrity: peringatan admin JANGAN menyalahgunakan keybox (keybox bocor = mati/dicabut; penipu jual keybox "privat" palsu). Kredit @TempMeow.
- t-base-to-tgl (telegra.ph, @guren9T): super luar 4GB lalu super Global 1GB di fastbootd — halaman berhenti di langkah 3 (memang terpotong di sumbernya).
- tutorial-gsi-lengkap (telegra.ph): vbmeta --disable-verity --disable-verification di fastbootd, flash system, wipe. Kembali ke stok: AMT atau fastbootd flash super.
- twrp_v612: TWRP 3.7.1 FIX-V2 (6 Apr 2025, @ProjectKernel3, SourceForge) — known issue: OTG still not working; install: fastboot flash vendor_boot; hanya FW V612+.
- file di notes: Disable Vbmeta Flashable.zip (65 KB), Minimal_ADB_Fastboot_v1.4.3.zip, platform-tools_r31.0.1-windows.zip, TWRP_12102024.zip (57,4 MB, flasher.bat), driver AMT (Windows 11 Fastboot Drivers droidwin), vbmeta.img 4 KB, modul OTG GSI (1,7 KB), Itel_P55_5g_Raw_3.0.zip, ACCA bypass charging APK.
- TIDAK terbaca: instal-customrom-p55-5g (.txt, perlu unduh), video paksa-fastboot Bugjaeger 2:25 (tanpa transkrip), sisa langkah tutorial-bootloop-recovery (gambar, terbaca sebagian: wipe/format data via recovery → flash boot.img dari flashable recovery).

## 2. Grup kedua @itelp555g (477 anggota) — riwayat 11–27 Nov 2026 terbaca penuh
- **Metode recovery V124 TERKONFIRMASI**: V124 tidak pakai vendor_boot — `fastboot flash boot TWRP_STABLE.img` + vbmeta WAJIB didisable. TWRP_STABLE.img = build TWRP 3.7.1 8 Okt 2024 (basis V124) dari kanal Updates.
- OFox R11.3 (Ikanbandengultra): GitHub **github.com/rdndds/recovery-device_itel_P661N** (akun baru pengganti yang 404) — Fix OTG (@smiley9000), install `fastboot flash vendor_boot ... --slot=all`, V612+.
- LineageOS 21 (A14) zip 1,8 GB beredar (nanang) disebut "anti brick"; fw_P661N_V660 dianggap setara V612 oleh anggota ("sama aja").

## 3. Grup Global @ItelP555GCommunity (343 anggota)
- **Skyhawk = SHRP**: SHRP_P661N.img 64 MB (28 Jun 2026, dari Kelvin Chinedu) — "torch light working and all partitions present"; tanpa langkah install/versi di posnya.
- Topik Keybox Update: KOSONG. Header Chat memuat status keybox "STRONG" + serial + "Fetch unbanned fp from pif module" — tidak ada berkas keybox yang dipos.
- **#upv612 (Israel) — resep up-fw manual PALING LENGKAP di komunitas** (`fastboot --slot=all flash` untuk: boot, vendor_boot, super, **preloader_p661n_h334.bin**, dtbo, gz, lk, logo, md1img, pi_img, scp, spmfw, sspm, tee, vbmeta, vbmeta_system, vbmeta_vendor, mcupm, dpm; lalu `fastboot flash userdata userdata.img`, `fastboot -w`, reboot). Catatan Muse: resep ini MEM-flash preloader lewat fastboot — berbeda dari konsensus Diskusi (preloader jangan disentuh di jalur AUP/scatter); dicatat sebagai varian komunitas, bukan standar kita.
- #bootloop (Israel): masuk fastboot → erase userdata → flash super → -w → reboot; bila tak bisa masuk fastboot pakai AUP (password mfdl).
- Red State (J A, 23 Nov): "use AUP, and SPAM reboot to fastboot".
- #twrp (Clumsy): varian flash TWRP ke boot (konteks V124).
- Kernel GKI: katalog forward universal 5.10 (SuiKernel, VorteX, Anisphia, Templar, v1llhaze s.d. 5.10.270, Alice 5.10.269 KSUN 3.4.0 SuSFS 2.3.0, Hinomori); satu entri relevan P661N: Zixine Elysium "fix bootlop itel p55" (sumber ramabondanp).
- ROM kustom A16 (basis V660) katalog lengkap di topik Updates + PORT ROM UPDATES (@goupstream); instruksi flash resmi kanal: telegra.ph/Custom-ROM-Flashing-Instruction-for-itel-P55-5G-P661N-04-06.
- Recovery terbaru Sang Ikan: github.com/transsion-graveyard/recovery_device_itel_P661N (rilis untuk beta ROM Sep 2026).

## 4. Kanal Updates @ItelP555GUpdates (pos substantif hanya 27–30 Nov 2024)
- AndroidUtility.v160.00.6666.7z (166,5 MB) = berkas rujukan #bootloop Global.
- SHRP Reborn V3.2 (3 Okt 2024, PGYT Project): fix touchscreen dari kombinasi tombol; MediaFire. PBRP 4.0 (29 Sep & 4 Okt 2024): fix senter.
- OFox R12.1 zip (basis V124): bug tidak bisa boot di GSI (SELinux).
- DUA vbmeta.img berbeda: 4 KB (umum) dan 8 KB ("firmware V87 keatas").
- Vendor Mod V5 Stable (SourceForge): perbaikan respons sentuh; backup vendor dulu; stok wajib format data.
- Daftar status boot GSI (LineageOS TD A14 = Recommended dll).

## 5. Kanal Dump @itelp555gdump — 12 pos, hanya screenshot ROM + 1 recovery.img 64 MB tanpa nama (3 Mei 2026). Tidak ada yang baru.

## 6. Topik "Overclock CPU & GPU" grup utama — AKHIRNYA TERBACA (29 pesan)
Inventaris berkas komunitas: ZIP GPU Rabbids (1.300/1.400/1.500/1.650, 3,3 MB), CPU_DVFS.ko D-DNI (A55 2,00/A76 2,45; 2,10/2,65; 2,40/2,89), ZIP CPU+GPU gabungan, mtk_gpufreq_mt6833.ko Jester "1.6Ghz" & D-DNI "1.70Ghz optimal", FKM Premium APK, Scene v8.0.7, Module_Vulkan_1.4.zip, vulkan.mali.so, app-debug-v3/v3.1.apk (D-DNI, 26 Nov). Catatan admin: "backup vendor.img" + peringatan panas. Tidak ada langkah tertulis selain path /data/DNA/.../vendor/lib/modules. (Relevan proyek OC user di chat utama; bukan cakupan aplikasi rescue.)

## Sisa belum tergali dari jalur ini
- Kanal @itelp555gcustomrom (229 subs) — sumber forward recovery/ROM, belum dibaca tersendiri.
- Chat Global 12.412 pesan: baru jendela 20–27 Nov 2026 + pin.
- Berkas .txt instal-customrom & video Bugjaeger 2:25 (perlu unduh/transkrip).
