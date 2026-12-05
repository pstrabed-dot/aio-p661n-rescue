# Aturan bawaan library (Compose BOM dsb. membawa consumer rules-nya
# sendiri) + keep minimal aplikasi (v0.27, perbaikan audit F1):
#
# Kode aplikasi tidak memakai refleksi/serialisasi, tetapi nama kelas
# paket usb + MainActivity dijaga dari penggantian nama R8 supaya
# mapping rilis tetap bisa dibaca saat audit dan jejak kelas di log
# diagnostik tetap jelas. Ini keep NAMA saja untuk activity, dan
# keep kelas logika/USB yang menjadi tulang punggung fitur tulis —
# R8 tetap memangkas & mengoptimalkan sisanya.
-keep class com.khajat.p661nrescue.usb.** { *; }
-keepnames class com.khajat.p661nrescue.MainActivity
