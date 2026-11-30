![Banner](Banner%20Rei%20%E2%80%94%20versi%20sempurna%203344%C3%971882.jpg)

# AIO P661N Rescue

![Version](https://img.shields.io/badge/version-v1.3.10-212121?style=flat-square) ![Platform](https://img.shields.io/badge/platform-Android-212121?style=flat-square) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-212121?style=flat-square) ![Device](https://img.shields.io/badge/device-itel%20P55%205G%20%28P661N%29-212121?style=flat-square) ![SoC](https://img.shields.io/badge/SoC-MediaTek%20MT6833-212121?style=flat-square)

AIO P661N Rescue is an Android application for diagnosing and assisting with the recovery of the MediaTek MT6833-based itel P55 5G (P661N). A second Android phone acts as the host and communicates with the target device over USB OTG. The project includes MediaTek USB/BROM, Download Agent (DA), Fastboot, and ADB workflows, device-state diagnostics, and a Material 3 interface.

> **Project status:** The latest release is v1.3.10. The project is parked, not complete. This README distinguishes implemented code, offline test results, and capabilities that have actually been demonstrated on a physical device. Detailed status notes are available in [`proyek/STATUS.md`](proyek/STATUS.md), and the project goals are documented in [`proyek/GOAL.md`](proyek/GOAL.md).

## Capabilities and evidence at a glance

The application includes MediaTek USB detection, device identity and security-configuration reads, classic DA transfer, XFlash sessions, storage information reads, Fastboot utilities, ADB sideload, brick diagnostics, and selected wizards. The presence of a button or code does not prove that every operation works on the P661N.

Evidence terms are used precisely: **demonstrated on-device** means supported by a physical-device test or log; **passed offline** means the logic or format passed a harness or emulation without demonstrating device behavior; **not demonstrated** means there is not enough on-device evidence. These categories are not interchangeable.

On-device results include reading identity/security information; transferring a classic DA and jumping to it on a suitable Transsion test device; synchronizing a DA1 session and reading storage information; using Force Fastboot; and using the app's Fastboot path for file transfer/flashing. The analyzed logs record a 64 MiB TWRP daemonfix image transfer over Fastboot. This evidence does not mean that every UBL/Lock BL wizard, sideload, backup, or brick-recovery workflow has been fully tested.

The v1.3.10 test suite ran **1,348 offline checks, all of which passed**. These checks cover logic and fixtures, not all behavior on physical devices. The DA1 partition-table probe was run **11 times across two device sessions**; every attempt returned `UNSUPPORTED_COMMAND`. Therefore, DA1 partition-table reads are not supported in the tested sessions.

## BROM: MediaTek's earliest boot stage

**BROM** is code embedded in the MediaTek SoC that runs before the preloader, Android, or the Fastboot interface. Under certain conditions, the SoC can expose a USB BROM interface. A briefly visible preloader interface is not the same as BROM; the distinction between these stages and their connection windows matters when diagnosing why a device is—or is not—detected.

In the classic flow, the application performs a handshake, reads the SoC identity and security configuration, and then—if the target and DA file are compatible—sends the Download Agent. The DA is loaded into the device's temporary memory and executed. **Sending and executing a DA does not, by itself, write to flash.** Writing may occur only through supported follow-up commands that are explicitly issued.

BROM and the DA have separate security gates. Terms used in this project include SBC (*Secure Boot Check*), SLA (*Serial Link Authentication*), and DAA (*Download Agent Authentication*). A configuration value of `0x05` was read on one investigated unit and interpreted as SBC enabled, BROM SLA disabled, and DAA enabled. This is an observation from that unit, not a guarantee about every P661N.

Release v1.3.10 uses the classic SEND_DA path. Kamakiri2/Linecode support is not included as an application mode in this release. There is no basis for describing v1.3.10 as a complete hard-brick recovery tool.

## Download Agent and XFlash

A **Download Agent (DA)** is a temporary service program sent to the device and executed in memory. In this project, DA sessions use XFlash to communicate with storage. The DA1 stage demonstrated on a physical device can synchronize a session and read storage information, including capacity, logical units, and storage identity.

Later DA operations encounter a security gate at the DA2 stage. On the tested unit, RSA-OAEP-based cryptographic SLA verification failed with status `0xC002004A` (`RsaOaepFailed`). This shows that successful DA1 transfer alone is not enough to infer that DA2 authorization will succeed. The device also rejected DA1 partition-table reads with `0xC0010003` (`UNSUPPORTED_COMMAND`) in all 11 attempts.

The DA write-protocol layer exists in the code, but it is not connected to a UI button. A DA2 session and full write operations have not been demonstrated on a physical device. AIO should therefore not be treated as a universal DA flasher; the absence of a write button is an intentional limit, not a claim that writing already works.

## Fastboot, ADB, and diagnostics

**Fastboot** is a bootloader interface separate from BROM and DA/XFlash sessions. AIO provides Fastboot operations to read device information and issue selected image/partition operations. Some use of Fastboot through the application has been recorded on a physical device. The evidence status for each wizard or partition should still be checked in [`proyek/STATUS.md`](proyek/STATUS.md); do not assume an operation is safe or tested merely because it appears in the UI.

The application also includes Force Fastboot, ADB sideload, diagnostics for several brick categories, and logging. Diagnostics classify the evidence gathered and provide guidance; they do not guarantee that a device can be recovered. Log export masks sensitive identifiers recognized by the application, but users should still review files before sharing them.

## Kamakiri and Kamakiri2: research findings

Kamakiri and Kamakiri2 are families of MediaTek Boot ROM exploit research discussed in the public [Kamakiri][1] and [mtkclient][2] sources. The [Kamakiri2 driver in mtkclient][3] was one of the materials analyzed. At a high level, these techniques take advantage of weaknesses in BROM communication paths to obtain memory-access primitives that are unavailable through the normal protocol. The project notes distinguish classic Kamakiri—which exploits an index/pointer-handling issue in the certificate path—from Kamakiri2/Linecode, which uses the USB CDC control-request surface. In the analyzed MT6833 payload, the mechanism does not recover a private key; it changes a security-configuration buffer read by BROM security checks. This describes the general class of mechanism, not an operational sequence for bypassing authentication.

Analysis of public sources found payload support targeting the MT6833 family. Offline dynamic testing with Unicorn also showed how the payload behaves in a modeled BROM environment. In that emulated environment, the payload substitutes the security buffer and returns control to the simulated command handler. The actual MT6833 BROM ROM and Android USB transport were not run in this model, so the emulation is **not** evidence that the chain works on the P661N.

The mtkclient audit also distinguishes patch helpers that are merely defined from code paths that are actually called by XFlash. In other words, a function name or a log message about a DA patch does not, by itself, prove that the patch flow ran.

The audit also found that generic XFlash patch patterns do not automatically resolve the specific SLA gate in the DA under investigation. DA-specific checks and on-device success are separate questions.

The research examined a DA pair that is internally consistent. Hash binding, container parsing, region extraction, and the application's production logic passed offline checks, including a **22/22 DA-pair harness**. DA2 emulation showed that, when the verification function is modeled as successful, the protected-command registration branch executes; stock DA2 instead reaches a hardware cryptographic-accelerator boundary that is unavailable in the emulator. The reported stock failure status comes from separate device testing, not from an inference made from emulation.

The most important limitation is that the examined pair **has not been tested on a device**, is not a feature of v1.3.10, and has not been proven to make the chain work. The project notes state that on-device validation would require a donor unit already in BROM; no such unit was available for testing. Public logs from other MT6833 devices serve only as limited comparison: OEM, configuration, DA, tool-version, and USB-stability differences mean they cannot replace testing on the P661N.

AIO v1.3.10 does not integrate a Kamakiri2 hard-brick mode. The project notes describe the patched DA pair as an offline research artifact; it has not been validated on a device and is not part of an application release demonstrated to be ready for use. This README does not include an operational blueprint or steps for running the chain, a handoff prompt for building a bypass, instructions for harvesting SLA private keys from AMT/UnlockTool, or destructive commands such as crashing the preloader. This section summarizes technical conclusions and the limits of the evidence; it is not a guide to bypassing authentication.

## Latest release

| Item | Value |
|---|---|
| Version | **v1.3.10** (`versionCode` 120) |
| APK | Available in the [v1.3.10 binary ZIP archive](https://github.com/pstrabed-dot/aio-p661n-rescue/releases/download/v1.3.10-archive/arsip-biner-p661n.zip) (40 MB); extract `proyek/AIO-P661N-Rescue-v1.3.10.apk` from the ZIP, 1,826,226 bytes |
| APK SHA-256 | `c3a4d6b823d372e2db5436165eec5ea1d2569c1c3a56d13f2555c4ee219ac739` |
| Certificate SHA-256 | `108c3f3fb84e3f78ff7a1c548355a09cc2e18160259ddf6553cd83c302d68af4` |

## Screenshots

| Screen | Dark | Light |
|---|---|---|
| Home | <img src="Screenshot_20261130-072556_AIO%20P661N.png" alt="Home — dark" width="250"> | <img src="Screenshot_20261130-072629_AIO%20P661N.png" alt="Home — light" width="250"> |
| Flasher | <img src="Screenshot_20261130-072719_AIO%20P661N.png" alt="Flasher — dark" width="250"> | <img src="Screenshot_20261130-072726_AIO%20P661N.png" alt="Flasher — light" width="250"> |
| About | <img src="Screenshot_20261130-072612_AIO%20P661N.png" alt="About — dark" width="250"> | <img src="Screenshot_20261130-072633_AIO%20P661N.png" alt="About — light" width="250"> |

## Repository structure

- [`proyek/`](proyek/) contains the project goals and status, the release APK, related project files, and the canonical application source.
- [`proyek/sumber-aplikasi-kanonik/`](proyek/sumber-aplikasi-kanonik/) contains the Kotlin application source. `MainActivity.kt` and `ui/` define the interface; `usb/` contains BROM, DA/XFlash, Fastboot, ADB, diagnostics, and image-processing logic.
- [`proyek/sumber-aplikasi-v1.3.10/`](proyek/sumber-aplikasi-v1.3.10/) is the source snapshot corresponding to release v1.3.10.
- [`pengujian/`](pengujian/) contains offline harnesses, per-version test results, and DA-pair tests.
- [`riset-rea/`](riset-rea/) and [`referensi/`](referensi/) contain reverse-engineering analyses, protocol notes, public-source comparisons, and evidence limitations.
- [`dokumen/`](dokumen/) contains project journals; [`log-perangkat/`](log-perangkat/) stores device-test logs; [`catatan-panel/`](catatan-panel/) contains panel notes and UI inventories.

## Source and binary files

The application uses Kotlin 2.0.20, Jetpack Compose/Material 3, Android Gradle Plugin 8.5.2, and the Android USB Host API. The application package is `com.khajat.p661nrescue`.

The repository archives various DAs, authentication files, third-party APKs, images, and research materials. These files are not necessarily project-owned or freely redistributable; their rights and licenses may differ. Check each source's terms before sharing or reusing any file. Some large binaries are listed only in [`BINARI.md`](BINARI.md) and the [`v1.3.10-archive`](https://github.com/pstrabed-dot/aio-p661n-rescue/releases/tag/v1.3.10-archive) release archive.

## References

[1]: https://github.com/R0rt1z2/kamakiri "Kamakiri repository"
[2]: https://github.com/bkerler/mtkclient "mtkclient repository"
[3]: https://github.com/bkerler/mtkclient/blob/main/mtkclient/Library/Exploit/kamakiri2.py "Kamakiri2 implementation in mtkclient"

---

Created and maintained by **@imaycry** — itel P55 5G community.
