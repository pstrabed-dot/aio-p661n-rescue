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
`arsip-biner-p661n-part10.zip` (SHA-256 in `BINARI.md` at the repo root).
Extract that zip over the repository root — the paths inside match this
tree — before building, or resource linking will fail on the missing
`res/` media. Everything else in this folder is complete as cloned.
