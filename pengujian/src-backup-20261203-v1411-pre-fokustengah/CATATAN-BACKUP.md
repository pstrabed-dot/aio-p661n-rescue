# CATATAN BACKUP — pra-edit v1.4.11 Fokus Tengah (3 Des 2026)

Snapshot ini dibuat SEBELUM satu baris pun source diubah untuk v1.4.11
(desain Force Fastboot "Fokus Tengah", pilihan user 3 Des 2026 14:33 WIB,
syarat mutlak user: ada backup desain Force Fastboot saat ini supaya bisa
dibalikin kalau user nggak suka).

## Isi snapshot
- `src/` — salinan lengkap `~/android-tools/build-app/app/src`
  (terverifikasi `diff -r` BERSIH terhadap source saat snapshot dibuat).
- `app-build.gradle.kts` — salinan `app/build.gradle.kts` (versi saat itu:
  versionCode 131 / versionName "1.4.10"; terverifikasi diff bersih).
- `build.gradle.kts` — salinan root `build.gradle.kts` (diff bersih).

## APK jalur revert instan
- APK rilis saat ini (desain Force Fastboot LAMA, sebelum Fokus Tengah):
  **v1.4.10**, versionCode 131
- SHA-256: `d1b3b264ad288e0aa06cbf63ab1408c12ec29cbdab88219d47249b0f4452ded0`
- Ukuran: 2.487.730 byte
- Lokasi (TIDAK ditimpa oleh rilis v1.4.11):
  - `~/workspace/goals/aio-p661n-brick-rescue-app/files/AIO-P661N-Rescue-v1.4.10.apk`
  - `~/workspace/your_files/AIO-P661N-Rescue-v1.4.10.apk`
  (kedua salinan terverifikasi sha256 sama persis saat snapshot dibuat)

## Langkah revert (kalau user nggak suka Fokus Tengah)
Jalur cepat (tanpa build ulang):
1. Pasang ulang `AIO-P661N-Rescue-v1.4.10.apk` di atas v1.4.11 TIDAK bisa
   langsung (versionCode 131 < 132 — Android menolak downgrade biasa).
   Cara sah: uninstall v1.4.11 dulu, lalu pasang APK v1.4.10
   (sertifikat sama 108c3f3f…, data aplikasi ikut terhapus saat uninstall —
   tidak ada data kritis di aplikasi), ATAU pakai jalur source di bawah
   dengan versionCode dinaikkan.

Jalur source (hasilnya APK baru berisi desain lama):
1. Kembalikan source: salin `src/` dari folder snapshot ini menimpa
   `~/android-tools/build-app/app/src`, dan `app-build.gradle.kts` menimpa
   `~/android-tools/build-app/app/build.gradle.kts`.
2. Naikkan versionCode di app/build.gradle.kts di atas versi terpasang
   (mis. 133) supaya bisa terpasang sebagai UPDATE; versionName bebas
   (mis. "1.4.12-revert").
3. Build: `source ~/android-tools/env.sh; unset JAVA_TOOL_OPTIONS;
   GRADLE_OPTS="-Djava.net.preferIPv4Stack=true" gradle assembleRelease
   --offline --no-daemon` dari `~/android-tools/build-app`.
4. Verifikasi aapt badging + apksigner (sertifikat pin
   108c3f3fb84e3f78ff7a1c548355a09cc2e18160259ddf6553cd83c302d68af4)
   lalu pasang sebagai UPDATE.
