# RE: fastboot-flasher / pawflash (transsion-graveyard)

Sumber: klon lokal repo ini (`fastboot-flasher/`, workspace Rust). Semua klaim menunjuk berkas/fungsi. Analisis statis baca-saja; tidak ada kode yang dijalankan.
Crate terkait: `mtk-scatter-parser` (parser + planner, `mtk-scatter-parser/src/lib.rs`, 3141 baris, VERSION internal `2026-05-17-single-scatter-v5-raw`), `pawflash` (orkestrasi, `pawflash/src/`), `fastboot-rs` (protokol + sparse, `fastboot-rs/src/`), `pawflash-cli` (CLI, `pawflash-cli/src/cli_app.rs`).

---

## 1. Format scatter yang diterima

`parse_scatter` / `load_scatter_manifest` (`mtk-scatter-parser/src/lib.rs`):

- Dua format: **XML** (SP Flash Tool scatter XML: root `<scatter>`/`<root>`/`<da>`, node `storage_type` → `partition_index`) dan **YAML/teks** scatter klasik MTK (`.txt` ala `MT6833_Android_scatter.txt`: record `partition_index`/`partition_name` dst.), dipilih otomatis oleh `looks_like_xml` (300 char pertama). Root XML `scatter`/`checksum` tanpa `partition_index` diperlakukan sebagai berkas checksum → layout kosong, bukan error.
- Encoding: dicoba UTF-8 → UTF-16LE → UTF-16BE → byte-per-char (`decode_text`); CRLF dinormalisasi.
- Layout dikunci nama storage (`UFS`, `EMMC`, …). `StorageSelect::Auto` (default planner): pilih **UFS dulu, lalu EMMC, lalu layout pertama** (`ScatterFile::selected_layouts`).
- Field per partisi yang dinormalisasi (`normalize_partition`): `partition_name` (wajib; tanpa ini entri jadi error plan), `file_name` (token `NONE/NULL/N/A/0`/kosong → None, via `normalize_none_string` + `NONE_TOKENS`), `is_download` (default false), `type`, `linear_start_addr`, `physical_start_addr` (fallback ke linear), `partition_size`, `region`, `storage`, `boundary_check` (default true), `is_reserved`, `operation_type`, `is_upgradable`, `empty_boot_needed`, `combo_partsize_check`. Field tak dikenal disimpan di `unknown_fields`, tidak dibuang.
- Angka: `parse_int` menerima desimal, `0x…`, sufiks `h/H`, underscore sebagai pemisah, dan string hex polos yang mengandung huruf a–f.
- Validasi layout (`validate_layouts`) — **error** (bukan warning): ukuran negatif, alamat negatif, **duplikat ambigu** (nama+region sama tapi extent/profil beda), **overlap partisi** dalam satu region (yang boundary_check & bukan reserved & size>0). Duplikat persis → warning saja. Layout/region family mismatch (UFS vs EMMC) → warning, data vendor dipertahankan apa adanya.
- Identitas paket: SHA-256 teks scatter (`text_hash`), `platform`/`project` dari seksi general (pencarian rekursif `find_general_value`), label chipset dari platform→project (`chipset_label`; placeholder `@tmp/TEMP/UNKNOWN` dibuang).

## 2. Klasifikasi keamanan (jantung kebijakan flash)

`canonical_name` + `safety_class` + daftar kanonik di kepala `lib.rs`:

- Kanonisasi: suffix slot `_a/_b` dibuang; `tee1/tee2`→`tee`, `lk1/lk2`→`lk`, prefix `preloader*`→`preloader`, `loader_ext*`, `vbmeta1/vbmeta_system2` dst → keluarga vbmeta.
- Kelas (`safety_class`):
  - `identity_or_calibration`: nvram, nvdata, nvcfg, protect1/2, protect_f, protect_s, persist, proinfo, otp, sec1, nvram_backup
  - `dangerous`: pgpt, sgpt, gpt, mbr, ebr1, ebr2, frp, **seccfg**, flashinfo, bmtpool
  - `wipe_only`: userdata, metadata, cache
  - `bootloader_critical`: preloader, lk, loader_ext, tee, trustzone, tz
  - `boot_critical`: boot, vendor_boot, init_boot, dtbo, vbmeta, vbmeta_system, vbmeta_vendor, recovery
  - `firmware`: md1img, md1dsp, md3img, modem, spmfw, dpm, pi_img + scp, sspm, mcupm, gz, tinysys, audio_dsp, ccu, apu, vcp
  - `android_system`: super, system, vendor, product, odm, system_ext, *_dlkm (+ awalan system/product/vendor/odm)
  - `regional`: logo, **tkv**, country, cust, oem, csci
  - fallback pola substring (vbmeta/boot/dtbo→boot_critical; logo/splash/cust→regional; modem/radio/dsp/`_fw`→firmware), sisanya `unknown`.

## 3. Mode & gerbang partisi (`mode_allows_partition`)

Mode planner (`Mode`): `DryRun` (default), `Selective`, `DirtyFlash`. CLI `flash package` default **DirtyFlash** (`pawflash-cli/src/cli_app.rs::FlashCommand::Package`); nama mode lama `firmware-upgrade` **ditolak** CLI (ada tesnya), meski README masih menyebutnya.

Gerbang berlaku berurutan untuk SEMUA mode:

1. Kelas `identity_or_calibration` atau `dangerous` → **blokir mutlak** ("blocked safety class"), tidak ada flag yang membukanya. Artinya nvram/seccfg/pgpt/dll tidak pernah bisa diflash lewat planner, bahkan Selective.
2. `preloader` → blokir kecuali `include_preloader=true` (opsi planner `include_preloader`, default **false** di `FlashPlanOptions::default`, `pawflash/src/plan.rs`, dan CLI `--include-preloader`).
3. Syarat dasar flashable (`flashable_by_profile` pada sumber image): `is_download=true` DAN `file_name` ada DAN `size>0`.
4. Per mode:
   - **DryRun**: flashable → masuk plan. Partisi wipe-canonical (userdata/metadata/cache) tidak jadi aksi flash ("normalized as wipe-only in dry run" → skipped).
   - **Selective**: hanya nama yang diminta user (part/`--parts` atau grup) dan flashable.
   - **DirtyFlash**: flashable DAN canonical ∈ gabungan BOOTLOADER∪BOOT_CHAIN∪MODEM∪MCU_FW∪ANDROID∪REGIONAL. Di luar daftar (termasuk `unknown`) → skipped "not included in dirty-flash policy".

Konsekuensi persis untuk paket Transsion/P661N:
- **tkv**: canonical `tkv` ∈ REGIONAL → lolos DirtyFlash dan DryRun (kelas `regional`, juga skip-eligible saat eksekusi). Tool ini TIDAK memblokir tkv secara bawaan; anjuran grup "uncheck tkv/tranfs" di AUP tidak direplikasi sebagai blokir — tkv hanya bisa dikeluarkan lewat Selective tanpa memilihnya.
- **tranfs**: tidak ada di daftar kanonik mana pun → `unknown`. DirtyFlash menolaknya ("not included in dirty-flash policy"), tetapi **DryRun menerimanya** bila flashable, dan Selective menerimanya bila user memilihnya eksplisit. Jadi perlindungan tranfs hanya ada di jalur DirtyFlash.
- Grup pilihan Selective (`group_members`): `boot`, `bootloader`, `avb` (3 vbmeta), `modem`, `mcu`, `firmware` (bootloader+bootchain+modem+mcu), `android`, `regional`, `full-safe` (semua enam daftar). Grup tak dikenal → error plan ("unknown group").

## 4. SlotPolicy & pemetaan partisi→slot

`SlotPolicy`: Auto, A, B, Active, Inactive, Both, AllFromScatter (`pawflash/src/plan.rs::slot_to_scatter` memetakan SlotArg All→Both, tanpa arg→Auto).

- `resolve_effective_slot_policy`: **Auto → Both** untuk DryRun & DirtyFlash; Auto → AllFromScatter hanya untuk Selective. (DryRun sengaja disamakan dengan live flash agar pratinjau jujur.)
- Active/Inactive di planner offline = placeholder: warning "needs live device active-slot info; treating as all-from-scatter".
- Policy A/B: partisi slot lawan dibuang di `skip_reason_for_slot_policy`.
- **Sintesis slot pasangan** (`synthesize_non_download_slot_actions`, hanya policy Both & mode ≠ Selective): bila `boot_a` terpilih tapi `boot_b` ada di scatter dan TIDAK flashable_by_profile (mis. `is_download=false` atau tanpa file_name — pola umum scatter MTK di mana slot B berbagi file yang sama), dibuat aksi `boot_b` yang **memakai image slot A**, alasan tercatat "inferred from slot a image for slot all", dan status image dicek ulang terhadap ukuran partisi B (`recheck_synthesized_image`).
- **Warisan image slot B** (`inherited_image_source_for_slot_b`): khusus policy B, entri `_b` yang tidak flashable mewarisi profil flashable dari `_a`.
- Ekspansi nama Selective (`expand_requested_names`): nama polos `boot` di policy Both/Auto → `boot_a`+`boot_b` yang tersedia; policy A/B/Active/Inactive → satu slot; AllFromScatter → semua yang berawalan nama itu.
- **Pasangan slot tidak lengkap** (`check_incomplete_slots`, hanya policy Both): bila basis punya slot a+b di scatter tapi plan hanya merencanakan satu → dicatat di `incomplete_slots`; jadi **error plan** kecuali `allow_incomplete_slots=true` (→ warning). pawflash selalu memakai `allow_incomplete_slots: false` (`pawflash/src/plan.rs`).
- Target di perangkat (`pawflash/src/device.rs::resolve_flash_partition_target`): bila `partition-size:<nama persis>` ada di getvar → pakai nama persis; bila tidak, fallback ke nama tanpa suffix `_a/_b` bila `partition-size:<base>` ada; selain itu nama persis tetap dipakai. Keberadaan partisi dicek dari kunci `partition-size:*` di `getallvar`.

## 5. Validasi image (saat plan, `check_images`)

`checked_image_status` + `resolve_image_path`:

- Resolusi path berurutan: firmware_dir → scatter_dir (relatif), absolut apa adanya, path Windows absolut di-strip lalu dicoba relatif; kandidat yang keluar dari `package_root` ditolak dengan warning. `image_search` (default false di pawflash) = pencarian basename unik rekursif; basename ambigu → error string.
- Bila `check_images=true` (pawflash mengaktifkannya di `build_scatter_preview`): file di-stat; `fits_partition = size <= partition_size`; magic 8192 byte pertama diklasifikasi (`image_magic`): `ANDROID!` boot, `AVB0` vbmeta, `3A FF 26 ED` sparse, ELF, ext (0x53EF @0x438), `EFI PART` GPT, selain itu raw_or_unknown. Magic hanya label informatif — **tidak ada penolakan berdasarkan magic**.
- Di level plan: jumlah image hilang & oversize dihitung; bila check_images dan (hilang>0 atau oversize>0) → **error plan** ("missing images: N" / "oversized images: N"). Di level eksekusi, error ini membuat `run_scatter_flash` berhenti sebelum mulai (`pawflash/src/workflow.rs`: `if !plan.errors.is_empty() return Err`).

## 6. PreviewPlan — bentuk keluaran

`FlashPlan`/`PreviewPlan` (`build_preview_plan`→`build_flash_plan`): mode efektif, storage_selection, selected_layouts, slot_policy requested vs effective, firmware_dir, package_root, options, summary (flash/wipe/skipped/missing/oversized/action warnings/incomplete slot bases/warning/error counts), `actions[]`, `skipped[]` (dengan alasan per partisi), `incomplete_slots{}`, warnings, errors.
Tiap `FlashAction`: action, execution_kind (Flash/FormatData/EraseIfPresent), partition, base_name, slot, layout, region, start/size (+hex, +human), image{file_name, path{original, normalized, resolved_path, resolved_via, exists, is_absolute_input, contains_parent_reference, outside_package_root, warning}, status{checked, exists, size_bytes, fits_partition, magic}}, image_type, safety_class, reason, warnings[].
Catatan: plan scatter murni hanya menghasilkan aksi `flash`; aksi wipe tidak disintesis planner — userdata/metadata/cache ditangani alur wipe/format terpisah (lihat §8).

## 7. Urutan flash persis (eksekusi)

1. Plan offline dibangun (scatter order dipertahankan — iterasi `selected_parts` mengikuti urutan layout scatter; aksi sintesis slot pasangan ditambahkan di AKHIR daftar).
2. `prepare_scatter_execution` (`pawflash/src/execution.rs`): filter partisi terpilih, baca `max-download-size` dari getvar (wajib ada & >0, parse hex/desimal via `parse_max_download_size`; hilang/nol = error fatal), petakan tiap aksi ke route: Flash (image tak ketemu → Blocked bila tidak skip-eligible, atau Flash tanpa path → diskip saat jalan), FormatData, EraseIfPresent. Blocking reason pada aksi non-skip-eligible masuk `errors` → run batal sebelum mulai.
3. `run_scatter_flash` (`workflow.rs`): eksekusi langkah **berurutan sesuai urutan plan**, satu per satu, cek token batal di tiap langkah. Kegagalan per partisi:
   - Skip-eligible = safety_class BUKAN `bootloader_critical`/`boot_critical`/`android_system` (`domain.rs::action_is_skip_eligible`). Jadi boot/vbmeta/lk/tee/super yang gagal = **fatal, run berhenti**. modem/logo/dll yang gagal boleh diskip.
   - Error yang boleh diskip (`flash.rs::is_scatter_skippable_error`): respons FAIL dari perangkat (FastbootFailed), error materialisasi payload (kecuali SizeTooLarge), error persiapan image. Error transport USB = fatal selalu.
   - EraseIfPresent: partisi tak dilaporkan perangkat → skip diam-diam tercatat; erase gagal → skip hanya bila EraseIfPresent + skip-eligible + skippable-error; userdata tidak pernah diskip dari kegagalan wipe.
4. Reboot ke system hanya bila opsi `reboot` diset.

Per partisi (`flash.rs::flash_one_partition` → `fastboot-rs`): `max_download==0` → bail. `prepare_image` lalu `flash_prepared_image`. Jalur scatter memakai `ResizeLogicalPartition::Skip` — **tidak ada resize-logical otomatis** untuk super di jalur ini (resize hanya dipakai alur GSI/format yang memanggil varian `IfLogical`).

## 8. Penanganan super & sparse (`fastboot-rs/src/image.rs`, `sparse/split.rs`, `executor.rs`)

- Deteksi: 28 byte header sparse dibaca `read_exact`; parse `FileHeader` sukses → sparse; selain itu raw. Jumlah chunk dik sanity-check terhadap ukuran file (`chunks > file_size/12` → error InvalidData).
- Sparse → `split_image(header, chunks, max_download_size)`: dipecah jadi beberapa `Split`, tiap Split adalah **image sparse valid yang berdiri sendiri** ≤ max-download-size (header file baru, checksum 0, blocks = kumulatif termasuk DontCare). Split lanjutan diawali chunk **DONT_CARE sebesar blok yang sudah terkirim** (SplitBuilder `blocks_offset`) supaya offset tulis benar. Chunk Raw yang tak muat dipecah per-blok (`add_raw`); chunk non-Raw yang tak muat utuh → `SplitError::TooSmall`. Batas minimal: size ≥ 28 + 2×12 + block_size, kalau tidak TooSmall.
- Raw ≤ max-download → satu transfer Raw langsung. **Raw > max-download → dikonversi ke sparse** (`split_raw`, block 4096, padding nol di ekor, expanded_size dibulatkan ke blok) — berbeda dari AIO kita yang membatalkan raw oversize.
- Eksekusi per transfer (`executor.rs::flash_prepared_image`): untuk SETIAP transfer: `download:<size>` → stream payload (header+chunk ditulis ulang dari file sumber per potongan, data di-seek dari offset asal, ekor di-pad nol) → `flash:<partisi>`. Jadi super diflash sebagai rangkaian download+flash berulang ke partisi yang sama, persis pola fastboot standar.
- `expanded_size` sparse = `header.total_size()`; dipakai pemanggil untuk resize logical (bila diaktifkan) & pelaporan.

## 9. Wipe/format di luar plan scatter

`workflow.rs::wipe_data_flow` / `format_userdata_flow` + modul format: target userdata (selalu), cache & metadata (opsional). `prepare_partition_reset` mendeteksi info userdata dari perangkat (ukuran, fs) dan **membangkitkan image filesystem kosong** dengan tool format yang dibundel (FormatTools), lalu diflash sebagai FormatData; bila generasi gagal & `erase_fallback` aktif → `erase:userdata`. Metadata/cache diperlakukan Erase/Format serupa per partisi. Ini setara fungsional dengan `fastboot -w` tetapi lewat image hasil generate, bukan perintah format bawaan bootloader.

## 10. Kasus tepi yang DITOLAK/diblokir (ringkasan untuk replikasi)

1. Scatter bukan file / XML rusak → `ScatterError` (NotFile/Io/Xml/Invalid).
2. Entri partisi tanpa `partition_name` → error per entri (masuk `errors` manifest).
3. Ukuran/alamat negatif, duplikat ambigu, overlap region → error validasi layout.
4. Grup Selective tak dikenal → error plan.
5. Policy Both + pasangan slot direncanakan separuh → error plan (allow_incomplete_slots=false bawaan pawflash).
6. check_images: ada image hilang atau image > partisi → error plan; run eksekusi menolak mulai bila `plan.errors` tak kosong.
7. Kelas identity/dangerous → tidak pernah masuk plan (skip tercatat), tanpa override.
8. Preloader → skip tercatat kecuali include_preloader eksplisit.
9. Perangkat: `max-download-size` hilang/nol → eksekusi batal; image raw/sparse yang Split-nya TooSmall → error persiapan (skippable di level partisi non-kritis, fatal untuk kelas kritis).
10. Mode DirtyFlash menolak semua canonical di luar enam daftar (termasuk `unknown`, mis. tranfs) — penolakan lunak (skip tercatat), bukan error.

## 11. Peta replikasi 1:1 untuk v0.25 Full Flash Scatter (aplikasi kita)

- Parser: terima XML + TXT scatter; normalisasi field §1; validasi §1 (overlap/duplikat/negatif = tolak paket).
- Klasifikasi: tabel canonical + safety_class §2 (salin persis, termasuk kanonisasi tee/lk/vbmeta bernomor).
- Kebijakan: gerbang §3 (blokir identity/dangerous mutlak; preloader opt-in default mati; DirtyFlash = enam daftar; tkv lolos sebagai regional — bila kita ingin mengikuti anjuran grup, itu penyimpangan sadar dari pawflash dan harus dilabeli sebagai kebijakan kita, bukan "sama dengan pawflash"; tranfs hanya tertahan di mode DirtyFlash).
- Slot: Auto→Both; sintesis pasangan dari image slot A §4; incomplete-slot = error; target fallback nama tanpa suffix berdasarkan getvar partition-size.
- Validasi image: resolusi path dalam paket saja, fits_partition, magic informatif §5.
- Eksekusi: urutan scatter; skip hanya non-kritis + error skippable; SizeTooLarge & transport = fatal §7.
- Super: resparse DONT_CARE-prefix §8 (sudah kita punya sejak v0.20); keputusan terbuka: pawflash mengonversi raw oversize → sparse, kita selama ini membatalkan — pilih satu dan labeli.
- Wipe: di luar plan; generate-image atau erase fallback §9 (kita saat ini erase userdata+metadata — lebih sederhana, setara hasil akhir untuk metadata/cache; untuk userdata, generate-image ≠ erase pada perangkat yang menolak erase — catat sebagai perbedaan).
