![Banner](Banner%20Rei%20%E2%80%94%20versi%20sempurna%203344%C3%971882.jpg)

# AIO P661N Rescue — Project & Research Archive

![Version](https://img.shields.io/badge/version-v1.3.10-212121?style=flat-square) ![Platform](https://img.shields.io/badge/platform-Android-212121?style=flat-square) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-212121?style=flat-square) ![Device](https://img.shields.io/badge/device-itel%20P55%205G%20%28P661N%29-212121?style=flat-square) ![Chipset](https://img.shields.io/badge/chipset-MediaTek%20MT6833-212121?style=flat-square)

An all-in-one Android rescue app for the **itel P55 5G (P661N, MediaTek MT6833)**:
a Bugjaeger replacement that works phone-to-phone over USB OTG. No PC required —
the host phone drives the bricked unit through BROM, Download Agent, fastboot, and ADB.
Material 3, no gimmicks — every feature has to be proven working on a real P661N.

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
| **Home** | <img src="Screenshot_20261130-072556_AIO%20P661N.png" alt="Home — Dark" width="250"> | <img src="Screenshot_20261130-072629_AIO%20P661N.png" alt="Home — Light" width="250"> |
| **Flasher** | <img src="Screenshot_20261130-072719_AIO%20P661N.png" alt="Flasher — Dark" width="250"> | <img src="Screenshot_20261130-072726_AIO%20P661N.png" alt="Flasher — Light" width="250"> |
| **About** | <img src="Screenshot_20261130-072612_AIO%20P661N.png" alt="About — Dark" width="250"> | <img src="Screenshot_20261130-072633_AIO%20P661N.png" alt="About — Light" width="250"> |

## Download

| | |
|---|---|
| Version | **v1.3.10** (versionCode 120) |
| APK | [`proyek/AIO-P661N-Rescue-v1.3.10.apk`](proyek/AIO-P661N-Rescue-v1.3.10.apk) (1,826,226 bytes) |
| APK SHA-256 | `c3a4d6b823d372e2db5436165eec5ea1d2569c1c3a56d13f2555c4ee219ac739` |
| Signing certificate | SHA-256 `108c3f3fb84e3f78ff7a1c548355a09cc2e18160259ddf6553cd83c302d68af4` (pinned since v1.1.0) |

## Status & known limitations

- **Gate 3a — PROVEN on device** (29 Nov 2026): full XFlash session against a V660 unit, UFS storage read back (LU2 ±122 GB, Hynix H9QT0GECN6X145).
- **Gate 3b — blocked by the DA2 SLA**: the DA enforces real RSA-OAEP SLA verification at the DA2 stage (`0xC002004A RsaOaepFailed`, device-proven). Partition reads/writes over DA stay gated until that is solved; the DA write layer exists at protocol level but is deliberately not wired to any button.
- **Red state** (Transsion) is a separate class and is not covered by the DA path.
- The fastboot side reads and writes for real; the BROM/DA side is read-only by design until gate 3b falls.

## Repository layout

| Folder | Contents |
|---|---|
| `proyek/` | The project core: `STATUS.md`, `GOAL.md`, the release APK, MT6833 DA files, and the app source |
| `proyek/sumber-aplikasi-kanonik/` | The app's **canonical source code** (Kotlin, `com.khajat.p661nrescue`) — `src/main/java/.../usb/` holds the BROM/DA/ADB/Fastboot logic, `ui/` the theme & banners |
| `proyek/sumber-aplikasi-v1.3.10/` | Source snapshot matching the v1.3.10 release exactly |
| `referensi/` | Research & audit results (26 documents): the full audit, DA/BROM teardowns, research waves 1–6, Penumbra, mtkclient, the DA2 SLA, and more |
| `riset-rea/` | Raw reverse-engineering material by topic: `penumbra/`, `aup-v165/`, `da-diablosat/`, `da2-sla-re/`, `vendoratools/`, `authzip-tools/`, etc. |
| `pengujian/` | Offline test harnesses & results for every version (v0.27–v1.3.10, `run-suite-v*.sh`, `*-test/` folders with `HASIL-UJI.txt`), AI panel notes (`*-panel/`), and pre-edit source snapshots (`src-backup-*`) |
| `dokumen/` | Daily journals, 27–29 Nov 2026, & the research prompts used |
| `log-perangkat/` | Original logs from the P661N device (28–29 Nov 2026) |
| `catatan-panel/` | AI panel notes & briefs (Gemini / Groq / OpenRouter) + the UI-language overhaul inventory |

## Source code

Package: `com.khajat.p661nrescue` — Kotlin + Jetpack Compose, Android Gradle Plugin 8.5.2, Kotlin 2.0.20.

Main logic modules (`.../usb/`): `BromClient`, `BromReadOnlyLogic`, `DaSessionClient`/`DaSessionLogic`,
`DaPatchLogic`, `DaInspectorLogic`, `ScatterLogic`, `SparseFlasher`, `AdbClient`, `FastbootClient`,
`BrickDiagnosisLogic`, `LinecodeLogic`, and more. The UI lives in `MainActivity.kt` + `ui/`.

## A note on binary files

This repository archives DA files (`*.bin`), auth files (`*.auth`), and third-party/MediaTek APKs
found during the research. Those files are **not this project's work** and most likely belong to
MediaTek / the device vendor — they are included as research material and for testing on my own device.
Consider keeping this repository **private**, and do not redistribute those binaries commercially.

Build outputs (`out/`, `*.class`, `build/`) are deliberately not committed — see `.gitignore`.

**Binary files:** 263 binary files (APKs, DA `*.bin`, `*.auth`, images, audio; ±52 MB) cannot be pushed through GitHub's text API, so for now they are only indexed in [`BINARI.md`](BINARI.md), with the size & SHA-256 of each. The original files are available as a Release asset, **[v1.3.10-archive](https://github.com/pstrabed-dot/aio-p661n-rescue/releases/tag/v1.3.10-archive)** (`arsip-biner-p661n.zip`, 40 MB, SHA-256 `d2f0cdd1998248f8ee5444429094fcdabfa159b53e3922be6aa6daab0c92bfb4`).
Original archive: `HASIL-AIO-P661N-ARSIP-FINAL` (29 Nov 2026), 1,813 files before build-output cleanup.

---

*Built & maintained by **@imaycry** — itel P55 5G community.*
