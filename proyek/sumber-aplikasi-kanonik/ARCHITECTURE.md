# Architecture — AIO P661N Rescue (canonical app)

**Ringkasan (ID)**: `MainActivity.kt` yang 8.570 baris sudah dipecah menjadi 16 berkas per fitur
(tabel di bawah); deklarasi dipindahkan apa adanya dan seluruh aplikasi masih lolos kompilasi.
Sisa pekerjaan besar: mengeluarkan *state* dari tiga komposabel raksasa (`FlasherScreen`,
`BromScreen`, `ForceScreen`), lalu memindahkan `usb/` ke modul `:core` tersendiri.

## 1. Layers

| Layer | Package / path | Rule |
|---|---|---|
| Entry point | `MainActivity.kt` (`com.khajat.p661nrescue`) | Activity, USB permission plumbing, USB broadcast receiver. No UI content. |
| Root UI | `ui/AppRoot.kt` | Frame: navigation, theme switch, log panel wiring, tool routing. |
| Screens | `ui/screens/*.kt` | One file per user-visible tool (Home, Force, Flasher, BROM, About). |
| Components | `ui/components/*.kt` | Reusable composables (navigation, containers, log panel, status chips). |
| Theme & status | `ui/Theme.kt`, `ui/StatusText.kt`, `ui/BannerConfig.kt` | Colours, typography, themed text colours, banner assets. |
| Data helpers | `data/*.kt` | Partition tables, UI models, SAF (Storage Access Framework) queries. |
| Protocol & pure logic | `usb/*.kt` — 36 files, 10321 lines | USB protocols plus pure decision logic. The logic objects have no `android.*` imports, so they run and are tested on a plain JVM. |

Dependency direction is one-way: `screens -> components -> theme`, and every layer may use `usb/`
and `data/`. `usb/` never references UI.

## 2. The 16 files that replaced the monolith

Only these 16 files carry code moved out of `MainActivity.kt`:

The monolith was 8,570 lines / 455,196 bytes at the base commit and held 63 top-level
declarations in one file. They now live in:

| File | Lines |
|---|---|
| `MainActivity.kt` | 79 |
| `data/Models.kt` | 89 |
| `data/Partitions.kt` | 28 |
| `data/SafQueries.kt` | 128 |
| `ui/AppRoot.kt` | 560 |
| `ui/BannerConfig.kt` | 24 |
| `ui/StatusText.kt` | 126 |
| `ui/components/Containers.kt` | 401 |
| `ui/components/LogPanel.kt` | 170 |
| `ui/components/Navigation.kt` | 228 |
| `ui/components/StatusChips.kt` | 44 |
| `ui/screens/AboutScreen.kt` | 112 |
| `ui/screens/BromScreen.kt` | 2770 |
| `ui/screens/FlasherScreen.kt` | 3540 |
| `ui/screens/ForceScreen.kt` | 654 |
| `ui/screens/HomeScreen.kt` | 371 |

`ui/Theme.kt`, `ui/BannerVideo.kt`, `ui/StaticBanner.kt` and everything under `usb/` are unchanged.

Three files are still large; they are the next refactor targets, not accidents:

| Screen | Lines | Why it is still big |
|---|---|---|
| `ui/screens/FlasherScreen.kt` | 3541 | Owns the fastboot session state, the scatter / Group / UpFw wizards, SAF pickers and the DA inspector. |
| `ui/screens/BromScreen.kt` | 2771 | Owns the BROM/DA ladder state (Linecode), Kamakiri2, the read-only tests and the DA pickers. |
| `ui/screens/ForceScreen.kt` | 655 | Owns the preloader-burst session state, permission bookkeeping and the stage stepper. |

## 3. Conventions

- **Visibility**: a declaration used by more than one file is `internal` (module-private), not
  `private`. In the monolith `private` meant file-private, which a split would have broken, so the
  mechanical split relaxed exactly those declarations. The `usb/` API stays public, so the planned
  `:core` extraction needs no signature change.
- **Comments stay Indonesian**: the original per-version rationale comments moved with their code and
  were not rewritten. New documentation is in English.
- **No behaviour change**: the split moved text. The only edits are the visibility keyword and four
  deprecated icon imports (see the upgrade report).

## 4. Build and test

```sh
./gradlew assembleRelease         # APK — needs the binary resource zip, see BUILDING.md
./gradlew :app:testDebugUnitTest  # 35 JVM unit tests for the pure decision logic
```

JVM-only tests for the decision logic live in `app/src/test/java/com/khajat/p661nrescue/usb/` and
cover the log colour classifier, session-log masking, target-identity verification, the static
firmware chain and the destructive-command guard. The recorded run is in
`pengujian/refactor-arsitektur-20261208/HASIL-UJI.txt`.

## 5. Roadmap (not part of this change)

1. Move the state of the three big screens into a state holder or ViewModel so the wizards can be
   tested without Compose. Today the state is `remember` + `mutableStateOf` inside each screen.
2. Hoist the nested helper functions that already take only explicit parameters into `usb/` or `data/`.
3. Extract `usb/` into a `:core` Kotlin module without the Android plugin, so its tests need no
   Android SDK; `usb/` is already Android-free except for `History.kt`.
4. Split `FlasherScreen` and `BromScreen` further only after (1) lands — otherwise the split just
   moves nested closures between files.
