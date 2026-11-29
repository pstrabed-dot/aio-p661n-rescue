# Bedah APK: Force Fastboot (23 Nov 2026)

- File: app-release_2_zep8.apk, 1.136.840 byte, SHA-256 12b4786765ad903843e73cca49defba8e3414801993daf3bbda5db4d838c6b1e
- Paket: com.rdndds.forcefastboot, versi 1.0, MainActivity tunggal, Jetpack Compose, kode ter-obfuscate (kelas a0/a1/...), tanpa lib native protokol, tanpa aset DA/script.
- Izin/fitur: android.hardware.usb.host, intent USB_DEVICE_ATTACHED, permission DUMP (sisa, tidak berbahaya), TANPA izin INTERNET di manifest.
- Mekanisme (dari string log aplikasinya sendiri):
  1. Mendengarkan perangkat USB MediaTek yang bootloop ("Listening for MTK bootloop device...", mengenali mode "MTK PRELOADER" / "MTK ADB" / "MTKUSB").
  2. Saat preloader muncul di jendela USB singkatnya, aplikasi mengirim string "FASTBOOT" secara BURST LOOP ("Starting FASTBOOT burst loop...", "Sending FASTBOOT to PID 0x...") — membalap jendela preloader yang berulang tiap siklus bootloop.
  3. Preloader MediaTek memang punya jalur bawaan: menerima string "FASTBOOT" saat handshake -> boot dialihkan ke fastboot, bukan boot normal.
  4. Sesudah perangkat masuk fastboot, aplikasi berbicara protokol fastboot standar (kelas FastbootProtocol, respons OKAY/FAIL/INFO): getvar current-slot, version-bootloader, max-download-size. Menulis log mtk_detector_log.txt.
- BUKAN: tidak ada DA, tidak ada BROM, tidak ada exploit. Murni balapan string ajaib preloader.
- Analisis statis saja; APK tidak dijalankan.
