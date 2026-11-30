![Banner](Banner%20Rei%20%E2%80%94%20versi%20sempurna%203344%C3%971882.jpg)

# AIO P661N Rescue — Project & Research Archive

An all-in-one Android rescue app for the **itel P55 5G (P661N, MediaTek MT6833)**:
a Bugjaeger replacement that works phone-to-phone over USB OTG, with a DA flasher,
`.img`-only partition flashing, force reboot to fastboot, brick / dead-device handling,
and ADB sideload. Material 3, no gimmicks — every feature has to be proven working on a real P661N.

> **Read this first:** [`proyek/STATUS.md`](proyek/STATUS.md) — the project's compact source of truth
> (gate status, release history, verification evidence), and [`proyek/GOAL.md`](proyek/GOAL.md).

## Current release

| | |
|---|---|
| Version | **v1.3.10** (versionCode 120) |
| APK | [`proyek/AIO-P661N-Rescue-v1.3.10.apk`](proyek/AIO-P661N-Rescue-v1.3.10.apk) (1,826,226 bytes) |
| APK SHA-256 | `c3a4d6b823d372e2db5436165eec5ea1d2569c1c3a56d13f2555c4ee219ac739` |
| Status | Gate 3a PROVEN; 3b is blocked by the DA2 SLA (`0xC002004A RsaOaepFailed`, device-proven). New in v1.3.10: a read-only DA1-stage discriminator probe — awaiting a single device test. Full details in STATUS.md. |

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
