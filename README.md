![Banner](docs/assets/banner.jpg)

# AIO P661N Rescue — Project & Research Archive

![Version](https://img.shields.io/badge/version-v1.4.14-212121?style=flat-square) ![Platform](https://img.shields.io/badge/platform-Android-212121?style=flat-square) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-212121?style=flat-square) ![Device](https://img.shields.io/badge/device-itel%20P55%205G%20%28P661N%29-212121?style=flat-square) ![Chipset](https://img.shields.io/badge/chipset-MediaTek%20MT6833-212121?style=flat-square)

An all-in-one Android rescue app for the **itel P55 5G (P661N, MediaTek MT6833)**:
a Bugjaeger replacement that works phone-to-phone over USB OTG. No PC required —
the host phone drives the bricked unit through BROM, Download Agent, fastboot, and ADB.
Material 3, no gimmicks — every feature has to be proven working on a real P661N.

**Free & open source** (MIT — see [`LICENSE`](LICENSE)). This archive publishes the project's full progress: what worked, what failed, and the evidence for both — release notes, test results, daily journals, and the research record in `proyek/STATUS.md`.

> **Read this first:** [`proyek/STATUS.md`](proyek/STATUS.md) — the project's compact source of truth
> (gate status, release history, verification evidence), and [`proyek/GOAL.md`](proyek/GOAL.md).

## Features

- **BROM / DA session** — classic SEND_DA flow with a Transsion DA that passes DAA on V660 firmware; full XFlash conversation with live storage readout (UFS type, capacity, CID)
- **Fastboot partition flasher** — `.img`-only flashing with a one-door **Full Flash** flow
- **UBL & Lock BL wizards** — bootloader unlock/lock gated on verified device identity
- **Force Fastboot** — spams FASTBOOT tokens to the preloader over USB until the unit drops into fastboot
- **ADB sideload** — pushes update packages from the host phone
- **Brick Diagnosis** — classifies the unit into 13 brick classes with a guided verdict
- **NVRAM / NVDATA backup** — read-only backup over the DA session
- **Persistent BROM log** — exportable, with sensitive identifiers (IMEI / MEID / SOC) masked

## How it works

The target unit is driven entirely from a second Android phone over USB OTG — no PC, no server.

1. **Detect** — the host watches for the target's MediaTek USB interfaces as the unit cycles through preloader / BROM.
2. **Handshake** — the app opens the preloader session, reads the chip identity (HW code `0x0989` = MT6833) and the target security config, then classifies the connection.
3. **Send DA** — the stock Transsion Download Agent is uploaded with the classic SEND_DA flow; on V660 firmware it passes DAA and syncs.
4. **XFlash session** — once DA1 is alive, the app speaks XFlash: it reads the storage geometry (UFS logical units, capacity, CID) and keeps the session synced for read-only work such as NVRAM backup.
5. **Fastboot side** — units that still reach fastboot are handled there: partition flashing, Full Flash, UBL & Lock BL, and ADB sideload.

The deep research records live in [`proyek/STATUS.md`](proyek/STATUS.md) and the `referensi/` folder.

## Screenshots

| Screen | Dark | Light |
|---|---|---|
| **Home** | <img src="docs/screenshots/home-dark.png" alt="Home — Dark" width="250"> | <img src="docs/screenshots/home-light.png" alt="Home — Light" width="250"> |
| **Flasher** | <img src="docs/screenshots/flasher-dark.png" alt="Flasher — Dark" width="250"> | <img src="docs/screenshots/flasher-light.png" alt="Flasher — Light" width="250"> |
| **About** | <img src="docs/screenshots/about-dark.png" alt="About — Dark" width="250"> | <img src="docs/screenshots/about-light.png" alt="About — Light" width="250"> |

## Download

| | |
|---|---|
| Version | **v1.4.14** (versionCode 135) |
| APK | `files/AIO-P661N-Rescue-v1.4.14.apk` (2,761,495 bytes) — hasil build final clean (`clean assembleRelease` → `BUILD SUCCESSFUL`, 14m 7s) |
| APK SHA-256 | `f9cb38fce97411b7f73996d4899b6804fcc19575ca07d8e1e484a6b814828468` |
| Signing certificate | SHA-256 `108c3f3fb84e3f78ff7a1c548355a09cc2e18160259ddf6553cd83c302d68af4` (pinned since v1.1.0) |

## v1.4.14 results — BROM Patch (Kamakiri2)

- **New feature** — a **BROM Patch (Kamakiri2)** section under `Send DA`: the 612-byte Kamakiri2 payload
  (SHA-256 `92159054…9ef03`) is loaded into SRAM (`0x100A00`) through the 0xDA primitives → handshake
  `A0 0A 50 05` + echo `5F F5 AF FA` + ACK `A1 A2 A3 A4` → SEND_DA with DA1 from
  `MT6833_2-PAIR-KAMAKIRI.bin` → JUMP_DA → wait for the `0xC0` byte → automatic Tahap 3a sync.
- **Tahap 3b** — uses the same paired DA2 and checks `0x10A4C = 00 20 70 47` before BOOT_TO;
  `0xC0070004` (DA hash mismatch) is handled as a BOOT_TO rejection.
- **Build** — `clean assembleRelease`: **BUILD SUCCESSFUL** (14m 7s), R8 + shrinkResources ON,
  versionCode 135 / versionName 1.4.14.
- **Offline suite** — `pengujian/run-suite-v1414.sh`: **464 PASS / 0 FAIL** (10 harnesses, including
  `kamakiri2-test` 80/80: 0x989 parameter table, pins, step verdicts, BROM gate, step order, `verifyPair`,
  source binding, version pin).
- **Status** — **BUILT, UNPROVEN**: no real-device run yet. The preloader is never touched; the mode is
  only for units already parked in BROM (PID `0x0003`). All device claims: **UNSETTLED**.

## Architecture upgrade (8 Dec 2026)

The canonical app's 8,570-line `MainActivity.kt` was split into 16 feature files, and the pure
decision logic in `usb/` gained 35 JVM unit tests (all passing). Full-app compile after the change:
**0 errors, 0 warnings**, 604 classes emitted (before: 0 errors, 4 deprecation warnings, 579 classes).
**No feature behaviour changed**, and no APK was built and no device run happened in that change —
the device gates (Gate 3a proven, Gate 3b blocked on the DA2 SLA) are untouched.

Details: [`proyek/UPGRADE-2026-12-08.md`](proyek/UPGRADE-2026-12-08.md) ·
[`ARCHITECTURE.md`](proyek/sumber-aplikasi-kanonik/ARCHITECTURE.md) ·
test record: [`pengujian/refactor-arsitektur-20261208/HASIL-UJI.txt`](pengujian/refactor-arsitektur-20261208/HASIL-UJI.txt).

## Status & known limitations

- **Current release v1.4.14** (6 Dec 2026): the BROM Patch (Kamakiri2) added — payload 612 B → SRAM,
  handshake + ACK, SEND_DA DA1 paired container, JUMP_DA, 0xC0, auto Tahap 3a; Tahap 3b uses the paired
  DA2 with the `0x10A4C = 00 20 70 47` check before BOOT_TO. Clean release build: **BUILD SUCCESSFUL**
  (14m 7s), SHA-256 `f9cb38fce97411b7f73996d4899b6804fcc19575ca07d8e1e484a6b814828468`.
  Offline suite: **464 PASS / 0 FAIL** (10 harnesses). **BUILT, UNPROVEN** — no real-device run yet.
- **Gate 3a — PROVEN on device** (29 Nov 2026): full XFlash session against a V660 unit, UFS storage read back (LU2 ±122 GB, Hynix H9QT0GECN6X145).
- **Gate 3b — blocked by the DA2 SLA**: the DA enforces real RSA-OAEP SLA verification at the DA2 stage (`0xC002004A RsaOaepFailed`, device-proven). Partition reads/writes over DA stay gated until that is solved; the DA write layer exists at protocol level but is deliberately not wired to any button.
- **Red state** (Transsion) is a separate class and is not covered by the DA path.
- The fastboot side reads and writes for real; the BROM/DA side is read-only by design until gate 3b falls.

## Repository layout

| Folder | Contents |
|---|---|
| `proyek/` | The project core: `STATUS.md`, `GOAL.md`, the MT6833 DA/pair binaries, and the app source |
| `proyek/sumber-aplikasi-kanonik/` | The app's **canonical source code** (Kotlin, `com.khajat.p661nrescue`) — `app/src/main/java/.../usb/` holds the BROM/DA/ADB/Fastboot logic and pure decision logic, `ui/screens/*` the per-tool UI, `ui/` the theme & banners. See [`ARCHITECTURE.md`](proyek/sumber-aplikasi-kanonik/ARCHITECTURE.md) |
| `proyek/sumber-aplikasi-v1.4.13/` | Source snapshot matching the v1.4.13 release exactly (the v1.3.10 snapshot is kept alongside) |
| `files/` | Release APK archives (`AIO-P661N-Rescue-v1.4.14.apk`) |
| `docs/` | Branding asset (`assets/banner.jpg`), UI screenshots (`screenshots/`), and the binary index [`BINARI.md`](docs/BINARI.md) |
| `referensi/` | Research & audit results (28 documents): the full audit, DA/BROM teardowns, research waves 1–6, Penumbra, mtkclient, the DA2 SLA, and more |
| `riset-rea/` | Raw reverse-engineering material by topic: `penumbra/`, `aup-v165/`, `da-diablosat/`, `da2-sla-re/`, `vendoratools/`, `authzip-tools/`, etc. |
| `pengujian/` | Offline test harnesses & results for every version (v0.27–v1.4.14, `run-suite-v*.sh`, `*-test/` folders with `HASIL-UJI.txt`), AI panel notes (`*-panel/`), and pre-edit source snapshots (`src-backup-*`) |
| `dokumen/` | Daily journals, 27 Nov–5 Dec 2026, & the research prompts used |
| `log-perangkat/` | Original logs from the P661N device (28 Nov – 5 Dec 2026) |
| `catatan-panel/` | AI panel notes & briefs (Gemini / Groq / OpenRouter) + the UI-language overhaul inventory |

## Source code

Package: `com.khajat.p661nrescue` — Kotlin + Jetpack Compose, Android Gradle Plugin 8.5.2, Kotlin 2.0.20.

Main logic modules (`.../usb/`): `BromClient`, `BromReadOnlyLogic`, `DaSessionClient`/`DaSessionLogic`,
`DaPatchLogic`, `DaInspectorLogic`, `ScatterLogic`, `SparseFlasher`, `AdbClient`, `FastbootClient`,
`BrickDiagnosisLogic`, `LinecodeLogic`, and more. The UI is split per feature since the 8 Dec 2026 architecture upgrade: `MainActivity.kt` (activity + USB permission plumbing), `ui/AppRoot.kt` (frame), `ui/screens/*` (one file per tool), `ui/components/*` (shared composables), `data/*` (partition tables, models, SAF queries). The pure decision logic in `usb/` has 35 JVM unit tests (`./gradlew :app:testDebugUnitTest`).

## A note on binary files

This repository archives DA files (`*.bin`), auth files (`*.auth`), and third-party/MediaTek APKs
found during the research. Those files are **not this project's work** and most likely belong to
MediaTek / the device vendor — they are included as research material and for testing on my own device.
Consider keeping this repository **private**, and do not redistribute those binaries commercially.

Build outputs (`out/`, `*.class`, `build/`) are deliberately not committed — see `.gitignore`.

**Binary files:** 337 binary files (APKs, DA `*.bin`, `*.auth`, images, audio; ±88 MB) cannot be pushed through GitHub's text API, so for now they are only indexed in [`BINARI.md`](docs/BINARI.md), with the size & SHA-256 of each. The original files are available as Release assets under **[v1.4.13](https://github.com/pstrabed-dot/aio-p661n-rescue/releases/tag/v1.4.13)**, split into 10 parts of under 25 MB each (`arsip-biner-p661n-part1.zip` … `part10.zip`; sizes & SHA-256 in [`BINARI.md`](docs/BINARI.md)). The current v1.4.14 APK is checked in directly at [`files/AIO-P661N-Rescue-v1.4.14.apk`](files/AIO-P661N-Rescue-v1.4.14.apk).
Updated archive: `HASIL-AIO-P661N` (5 Dec 2026), 2,018 files before build-output cleanup.

---

*Built & maintained by **@Evenimaycry7** — itel P55 5G community.*
