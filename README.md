![Banner](Banner%20Rei%20%E2%80%94%20versi%20sempurna%203344%C3%971882.jpg)

# AIO P661N Rescue — Arsip Proyek & Riset

Aplikasi Android all-in-one untuk rescue **itel P55 5G (P661N, MediaTek MT6833)**:
pengganti Bugjaeger via OTG antar-HP, dengan DA flasher, flashing partisi `.img`-only,
force reboot ke fastboot, penanganan brick / HP mati, dan ADB sideload.
Material 3, tanpa gimmick — setiap fitur harus terbukti bekerja di perangkat P661N.

> **Baca dulu:** [`proyek/STATUS.md`](proyek/STATUS.md) — sumber kebenaran ringkas proyek
> (status gerbang, riwayat rilis, bukti verifikasi) dan [`proyek/GOAL.md`](proyek/GOAL.md).

## Rilis saat ini

| | |
|---|---|
| Versi | **v1.3.10** (versionCode 120) |
| APK | [`proyek/AIO-P661N-Rescue-v1.3.10.apk`](proyek/AIO-P661N-Rescue-v1.3.10.apk) (1.826.226 byte) |
| SHA-256 APK | `c3a4d6b823d372e2db5436165eec5ea1d2569c1c3a56d13f2555c4ee219ac739` |
| Status | Gerbang 3a TERBUKTI; 3b terhalang SLA DA2 (`0xC002004A RsaOaepFailed`, terbukti perangkat). Di v1.3.10: probe diskriminator tahap DA1 read-only — menunggu satu uji perangkat. Detail lengkap di STATUS.md. |

## Struktur repo

| Folder | Isi |
|---|---|
| `proyek/` | Inti proyek: `STATUS.md`, `GOAL.md`, APK rilis, file DA MT6833, dan source aplikasi |
| `proyek/sumber-aplikasi-kanonik/` | **Source code kanonik** aplikasi (Kotlin, `com.khajat.p661nrescue`) — `src/main/java/.../usb/` berisi logika BROM/DA/ADB/Fastboot, `ui/` tema & banner |
| `proyek/sumber-aplikasi-v1.3.10/` | Snapshot source persis rilis v1.3.10 |
| `referensi/` | Hasil riset & audit (26 dokumen): audit total, bedah DA/BROM, riset gelombang 1–6, Penumbra, mtkclient, SLA DA2, dll. |
| `riset-rea/` | Bahan reverse-engineering mentah per topik: `penumbra/`, `aup-v165/`, `da-diablosat/`, `da2-sla-re/`, `vendoratools/`, `authzip-tools/`, dll. |
| `pengujian/` | Harness & hasil uji offline per versi (v0.27–v1.3.10, `run-suite-v*.sh`, folder `*-test/` dengan `HASIL-UJI.txt`), catatan panel AI (`*-panel/`), dan snapshot source pra-edit (`src-backup-*`) |
| `dokumen/` | Jurnal harian 27–29 Nov 2026 & prompt riset yang dipakai |
| `log-perangkat/` | Log asli dari perangkat P661N (28–29 Nov 2026) |
| `catatan-panel/` | Catatan & brief panel AI (Gemini / Groq / OpenRouter) + inventaris perombakan bahasa UI |

## Source code

Paket: `com.khajat.p661nrescue` — Kotlin + Jetpack Compose, Android Gradle Plugin 8.5.2, Kotlin 2.0.20.

Modul logika utama (`.../usb/`): `BromClient`, `BromReadOnlyLogic`, `DaSessionClient`/`DaSessionLogic`,
`DaPatchLogic`, `DaInspectorLogic`, `ScatterLogic`, `SparseFlasher`, `AdbClient`, `FastbootClient`,
`BrickDiagnosisLogic`, `LinecodeLogic`, dan lainnya. UI di `MainActivity.kt` + `ui/`.

## Catatan soal file biner

Repo ini mengarsipkan file DA (`*.bin`), file auth (`*.auth`), dan APK pihak ketiga/MediaTek
yang ditemukan selama riset. File-file itu **bukan karya proyek ini** dan kemungkinan milik
MediaTek / vendor perangkat — disertakan sebagai bahan riset & pengujian perangkat milik sendiri.
Pertimbangkan visibilitas **private** untuk repo ini, dan jangan redistribusikan biner tersebut
secara komersial.

Hasil build (`out/`, `*.class`, `build/`) sengaja tidak di-commit — lihat `.gitignore`.

**File biner:** 263 file biner (APK, DA `*.bin`, `*.auth`, gambar, audio; ±52 MB) tidak dapat di-push lewat API teks GitHub, jadi di repo ini baru terindeks di [`BINARI.md`](BINARI.md) lengkap dengan ukuran & SHA-256 masing-masing. File aslinya tersedia sebagai aset Release **[v1.3.10-archive](https://github.com/pstrabed-dot/aio-p661n-rescue/releases/tag/v1.3.10-archive)** (`arsip-biner-p661n.zip`, 40 MB, SHA-256 `d2f0cdd1998248f8ee5444429094fcdabfa159b53e3922be6aa6daab0c92bfb4`).
Arsip asli: `HASIL-AIO-P661N-ARSIP-FINAL` (29 Nov 2026), 1.813 file sebelum pembersihan hasil build.
