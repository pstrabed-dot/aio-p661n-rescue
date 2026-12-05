#!/bin/bash
# Runner suite penuh AIO (v1.4.13 PLANNING) — salinan run-suite-v1412.sh, harness v1412-test PENSIUN (pin revert v1.4.12), harness v1413-test BARU (paket planning inspeksi) — kompilasi ulang semua harness melawan
# source produksi final, jalankan, kumpulkan TOTAL per harness.
# Delta dari run-suite-v143.sh: harness baru v142-test (integrasi
# switch READY AupSwitchLogic ke PreloaderBurst). Tidak ada harness
# lain yang diubah.
source ~/android-tools/env.sh
unset JAVA_TOOL_OPTIONS
LR=~/android-tools/local-repo
KC=$LR/org/jetbrains/kotlin/kotlin-compiler-embeddable/2.0.20/kotlin-compiler-embeddable-2.0.20.jar
STD=$LR/org/jetbrains/kotlin/kotlin-stdlib/2.0.20/kotlin-stdlib-2.0.20.jar
ANN=$LR/org/jetbrains/annotations/13.0/annotations-13.0.jar
COR=$LR/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.1/kotlinx-coroutines-core-jvm-1.8.1.jar
TROVE=$LR/org/jetbrains/intellij/deps/trove4j/1.0.20200330/trove4j-1.0.20200330.jar
JAVACMD="java -Djava.net.preferIPv4Stack=true"
SRC=~/android-tools/build-app/app/src/main/java/com/khajat/p661nrescue/usb
HF=~/workspace/goals/aio-p661n-brick-rescue-app/hidden_files
DA2=~/workspace/rea-cases/da-diablosat/MT6833_2.bin
DA1=~/workspace/rea-cases/da-diablosat/MT6833_1.bin
PAYLOAD=~/android-tools/build-app/app/src/main/assets/mt6833_payload.bin
mkdir -p /tmp/upfw-test

run_harness() {
  local name="$1"; shift
  local args=("$@")
  local dir="$HF/$name"
  cd "$dir" || return
  rm -rf out/classes
  local files=("${FILESET[@]}")
  $JAVACMD -cp "$KC:$STD:$COR:$TROVE:$ANN" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -cp "$STD:$ANN" -d out/classes "${files[@]}" TestMain.kt 2>out/compile.log
  if [ $? -ne 0 ]; then echo "$name: COMPILE-FAIL"; grep -m3 "error:" out/compile.log; return; fi
  $JAVACMD -cp "out/classes:$STD" TestMainKt "${args[@]}" > out/run.log 2>&1
  local total=$(grep -E "^TOTAL:|PASS /" out/run.log | tail -1)
  local verdict=$(grep -c "SEMUA UJI LULUS" out/run.log)
  echo "$name: $total (lulus-penuh=$verdict)"
}

FILESET=($SRC/BromReadOnlyLogic.kt $SRC/DaInspectorLogic.kt); run_harness brom-test
FILESET=($SRC/CdcAcm.kt); run_harness forcefastboot-test
FILESET=($SRC/GroupMethodLogic.kt); run_harness lockbl-test
FILESET=($SRC/ScatterLogic.kt $SRC/GroupMethodLogic.kt); run_harness scatter-test
FILESET=($SRC/UpFwLogic.kt); run_harness upfw-test
FILESET=($SRC/DaInspectorLogic.kt $SRC/GroupMethodLogic.kt $SRC/TargetCheckLogic.kt $SRC/FlashSession.kt); run_harness v027-test
FILESET=($SRC/BromReadOnlyLogic.kt $SRC/DaInspectorLogic.kt $SRC/BrickDiagnosisLogic.kt); run_harness v028-test
FILESET=($SRC/FullFlashMethodLogic.kt); run_harness v030-test
FILESET=($SRC/LinecodeLogic.kt $SRC/DaPatchLogic.kt $SRC/DaSessionLogic.kt $SRC/LogMaskLogic.kt $SRC/FirmwareInfoLogic.kt $SRC/DaInspectorLogic.kt $SRC/ScatterLogic.kt $SRC/GroupMethodLogic.kt $SRC/BromReadOnlyLogic.kt); run_harness v100-test "$DA2" "$PAYLOAD"
FILESET=($SRC/DaPatchLogic.kt $SRC/LinecodeLogic.kt $SRC/FlashSession.kt $SRC/DaSessionLogic.kt $SRC/BromReadOnlyLogic.kt $SRC/DaInspectorLogic.kt $SRC/LogMaskLogic.kt); run_harness v101-test "$DA2" "$DA1"
FILESET=($SRC/BromReadOnlyLogic.kt $SRC/LinecodeLogic.kt); run_harness v110-test
FILESET=($SRC/BromReadOnlyLogic.kt $SRC/CdcAcm.kt); run_harness v111-test
FILESET=($SRC/LinecodeLogic.kt $SRC/BromReadOnlyLogic.kt $SRC/DaPatchLogic.kt $SRC/DaInspectorLogic.kt); run_harness v120-test "$DA2" "$DA1"
FILESET=($SRC/DaInspectorLogic.kt $SRC/CommandGuardLogic.kt); run_harness v121-test "$DA2" "$SRC/BromClient.kt"
FILESET=($SRC/BromReadOnlyLogic.kt $SRC/DaSessionLogic.kt $SRC/RxFifo.kt); run_harness v122-test "$SRC/BromClient.kt" "$SRC/DaSessionClient.kt" "$SRC/../MainActivity.kt"
FILESET=($SRC/BromReadOnlyLogic.kt $SRC/RxFifo.kt); run_harness v123-test "$SRC/BromClient.kt"
FILESET=($SRC/BromReadOnlyLogic.kt $SRC/DaSessionLogic.kt $SRC/DaPatchLogic.kt $SRC/DaInspectorLogic.kt $SRC/RxFifo.kt $SRC/CatchLogic.kt); run_harness v124-test "$DA2" "$SRC/BromClient.kt" "$SRC/DaSessionClient.kt" "$SRC/../MainActivity.kt"
# v1.3.9 (pengungkapan): FILESET v125-test & v130-test ditambah
# BromReadOnlyLogic.kt — DaChainLogic baru di DaSessionLogic.kt
# mereferensikan BromReadOnlyLogic.JumpOutcome; tanpa itu kedua
# harness gagal KOMPILASI (bukan gagal uji). Tidak ada pin diubah
# oleh penambahan ini.
FILESET=($SRC/DaSessionLogic.kt $SRC/RxFifo.kt $SRC/BromReadOnlyLogic.kt); run_harness v125-test "$SRC/DaSessionClient.kt" "$SRC/BromClient.kt" "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/AppNavLogic.kt $SRC/LogMaskLogic.kt $SRC/DaSessionLogic.kt $SRC/UpFwLogic.kt $SRC/BromReadOnlyLogic.kt); run_harness v130-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/src/main/java/com/khajat/p661nrescue/ui/Theme.kt ~/android-tools/build-app/app/build.gradle.kts "$SRC/DaSessionClient.kt"
FILESET=($SRC/AppNavLogic.kt); run_harness v131-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/AppNavLogic.kt); run_harness v132-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/AppNavLogic.kt); run_harness v133-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/AppNavLogic.kt); run_harness v134-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/BromReadOnlyLogic.kt $SRC/CatchLogic.kt $SRC/DaSessionLogic.kt); run_harness v135-test "$SRC/DaSessionClient.kt" "$SRC/BromClient.kt" "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/LinecodeLogic.kt $SRC/DaSessionLogic.kt $SRC/BromReadOnlyLogic.kt $SRC/LogSeverityLogic.kt $SRC/AppNavLogic.kt $SRC/FullFlashMethodLogic.kt); run_harness v136-test "$SRC/DaSessionClient.kt" "$SRC/BromClient.kt" "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts ~/android-tools/build-app/app/src/main/java/com/khajat/p661nrescue/ui/Theme.kt ~/android-tools/build-app/app/src/main/res/raw/tap.ogg "$SRC/Sfx.kt" ~/android-tools/build-app/app/src/main
FILESET=($SRC/DaPatchLogic.kt $SRC/DaInspectorLogic.kt $SRC/CatchLogic.kt $SRC/LogSeverityLogic.kt $SRC/MtkDevices.kt AndroidStub.kt); run_harness v137-test "$DA2" "$SRC/DaSessionClient.kt" "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
# v1.3.9 (pengungkapan): harness v138-test PENSIUN dari runner ini —
# subjeknya (probe sinkron DA2) dihapus dari produksi sehingga
# harness itu tidak bisa lagi dikompilasi melawan source v1.3.9.
# Uji-uji non-probe-nya (kode perintah, status ekor BOOT_TO, warna
# baris SLA/packet-length) diteruskan di v139-test A/E/G.
FILESET=($SRC/DaSessionLogic.kt $SRC/RxFifo.kt $SRC/BromReadOnlyLogic.kt $SRC/LogSeverityLogic.kt); run_harness v139-test "$SRC/DaSessionClient.kt" "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts "$SRC/DaSessionLogic.kt"
FILESET=($SRC/DaSessionLogic.kt $SRC/LogSeverityLogic.kt $SRC/BromReadOnlyLogic.kt); run_harness v1310-test "$SRC/DaSessionClient.kt" "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/CdcAcm.kt $SRC/ForceFastbootLogic.kt $SRC/ScatterLogic.kt $SRC/GroupMethodLogic.kt); run_harness v140-test "$SRC/../MainActivity.kt" "$SRC/PreloaderBurst.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/AupSwitchLogic.kt $SRC/ForceFastbootLogic.kt); run_harness v142-test "$SRC/PreloaderBurst.kt" "$SRC/AupSwitchLogic.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/ProbeV142Logic.kt $SRC/DaSessionLogic.kt $SRC/RxFifo.kt $SRC/BromReadOnlyLogic.kt); run_harness v143-test "$DA2" "$SRC/DaSessionClient.kt" "$SRC/BromClient.kt" "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/SwitchReadyV2Logic.kt $SRC/PreflightLogic.kt $SRC/AupSwitchLogic.kt); run_harness v144-test "$SRC/PreloaderBurst.kt" "$SRC/AdbClient.kt" "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/AppNavLogic.kt); run_harness v145-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts "$SRC/Sfx.kt" ~/android-tools/build-app/app/src/main/res/raw/tap.ogg
# v1.4.6 (pengungkapan): v146-test PENSIUN dari runner — subjeknya (pin restorasi
# v1.4.5: SectionCard bare, tanpa stepper, BannerIntro prosedural, tap-fix) DICABUT
# user 2 Des 20:32-20:37; pin yang masih sah (logo, versi) pindah ke v147-test.
FILESET=($SRC/AppNavLogic.kt); run_harness v147-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts "$SRC/Sfx.kt" ~/android-tools/build-app/app/src/main
FILESET=($SRC/AppNavLogic.kt); run_harness v148-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts "$SRC/Sfx.kt" ~/android-tools/build-app/app/src/main
FILESET=($SRC/AppNavLogic.kt); run_harness v149-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts "$SRC/Sfx.kt" ~/android-tools/build-app/app/src/main
FILESET=($SRC/AppNavLogic.kt); run_harness v150-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts "$SRC/Sfx.kt" ~/android-tools/build-app/app/src/main
FILESET=($SRC/ScatterLogic.kt $SRC/GroupMethodLogic.kt $SRC/PreflightLogic.kt $SRC/History.kt AndroidStub.kt); run_harness v1410-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts "$SRC/AdbClient.kt" ~/android-tools/build-app/app/src/main/AndroidManifest.xml
# v1.4.12 (pengungkapan): v1411-test PENSIUN dari runner ini —
# subjeknya (desain Force Fokus Tengah) DICABUT user di perangkat
# 3 Des 15:18 ("gasuka jelek, balikin aja"); pin revert (source
# identik snapshot backup + penanda Fokus Tengah absen) ada di
# v1412-test. Harness v1411-test tetap di disk sebagai arsip rilis.
# v1.4.13 (pengungkapan): v1412-test PENSIUN dari runner ini —
# subjeknya (pin source identik snapshot revert v1.4.12) gugur
# karena v1.4.13 mengubah source secara sah (paket planning).
# Harness v1412-test tetap di disk sebagai arsip rilis v1.4.12.
FILESET=($SRC/PreflightLogic.kt $SRC/UpFwLogic.kt $SRC/LogSeverityLogic.kt $SRC/FullFlashMethodLogic.kt); run_harness v1413-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
echo "SUITE SELESAI"
