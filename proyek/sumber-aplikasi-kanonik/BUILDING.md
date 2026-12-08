# Building AIO P661N Rescue from source

Requirements: JDK 17, Android SDK (platform 34, build-tools 34), internet
access to google() and mavenCentral() on the first build.

```sh
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

## Signing

The official releases are signed with the maintainer's pinned keystore
(certificate SHA-256 `108c3f3f...`, pinned since v1.1.0). That keystore is
**not** part of this repository and never will be.

- No keystore given: the release build is signed with the standard debug key.
  The APK installs fine on its own, but it cannot update over an official
  install (different signature).
- Your own keystore:
  `./gradlew assembleRelease -PaioKeystore=/path/ks.jks -PaioKeystorePassword=... -PaioKeyAlias=... -PaioKeyPassword=...`
  (or the env vars AIO_KEYSTORE / AIO_KEYSTORE_PASSWORD).

Verified 5 Dec 2026: this exact tree, built in a clean directory, produces a
working release APK of 2,746,422 bytes (the same size as the official
v1.4.13 APK) signed by the pinned certificate when the maintainer keystore
is supplied via AIO_KEYSTORE.

## Repository note: binary resources

The git repository itself carries text only. The binary resources of this
snapshot (banner photos and video, sounds, launcher icons, the payload asset,
and the Gradle wrapper jar) ship in the v1.4.13 Release as
`arsip-biner-p661n-part10.zip` (SHA-256 in `docs/BINARI.md`).
Extract that zip over the repository root — the paths inside match this
tree — before building, or resource linking will fail on the missing
`res/` media. Everything else in this folder is complete as cloned.

## Source layout (8 Dec 2026) and unit tests

`app/src/main/java/com/khajat/p661nrescue/` is split by feature instead of one 8,570-line
`MainActivity.kt`: `MainActivity.kt` (activity + USB plumbing), `ui/AppRoot.kt`,
`ui/screens/*` (one per tool), `ui/components/*`, `ui/Theme.kt`, `ui/StatusText.kt`,
`ui/BannerConfig.kt`, `data/*` (partition tables, models, SAF queries) and `usb/*`
(protocols and pure decision logic). See `ARCHITECTURE.md` for the layer rules.

The pure decision logic under `usb/` is Android-free and has JVM unit tests:

```sh
./gradlew :app:testDebugUnitTest
```

Recorded run for this layout: 35 tests, all passing
(`pengujian/refactor-arsitektur-20261208/HASIL-UJI.txt`). The tests need no device and no
emulator. Anything that touches USB, BROM/DA, fastboot or SAF still requires the phone.
