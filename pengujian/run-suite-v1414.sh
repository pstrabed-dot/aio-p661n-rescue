#!/bin/bash
# Runner suite AIO — v1.4.14 (BROM Patch / Kamakiri2), versi PORTABEL.
#
# Perbedaan dari run-suite-v1413.sh (yang menunjuk ~/android-tools):
#  - SRC/APP/SUITE diturunkan dari lokasi repo ini (bisa ditimpa env).
#  - Harness dibaca dari pengujian/<nama>/TestMain.kt (bukan hidden_files).
#  - Jar Kotlin diunduh ke LIBDIR bila belum ada (Maven Central).
#  - DA2/DA1 opsional lewat env; harness yang membutuhkannya akan
#    melaporkan COMPILE/RUN gagal bila tidak diberikan, bukan diam.
#
# Pemakaian:
#   ./pengujian/run-suite-v1414.sh
#   DA2=/path/MT6833_2.bin DA1=/path/MT6833_1.bin ./pengujian/run-suite-v1414.sh
set -u

REPO=$(cd "$(dirname "$0")/.." && pwd)
SRC=${SRC:-$REPO/proyek/sumber-aplikasi-kanonik/app/src/main/java/com/khajat/p661nrescue/usb}
MA=$SRC/../MainActivity.kt
APP=${APP:-$REPO/proyek/sumber-aplikasi-kanonik/app}
GRADLE=$APP/build.gradle.kts
SUITE=${SUITE:-$REPO/pengujian}
LIBDIR=${LIBDIR:-/tmp/opencode/kt-libs}
JAVA_HOME=${JAVA_HOME:-/opt/jdk17}
export JAVA_HOME
JAVACMD="$JAVA_HOME/bin/java -Djava.net.preferIPv4Stack=true"
PAYLOAD=$APP/src/main/assets/mt6833_payload.bin
DA2=${DA2:-}
DA1=${DA1:-}

mkdir -p "$LIBDIR"
fetch() { # url file
  [ -s "$2" ] && return 0
  curl -sSL --retry 5 --retry-delay 2 --retry-all-errors --max-time 300 -o "$2" "$1"
}

M=https://repo1.maven.org/maven2
KC=$LIBDIR/kotlin-compiler-embeddable-2.0.20.jar
STD=$LIBDIR/kotlin-stdlib-2.0.20.jar
ANN=$LIBDIR/annotations-13.0.jar
COR=$LIBDIR/kotlinx-coroutines-core-jvm-1.8.1.jar
TROVE=$LIBDIR/trove4j-1.0.20200330.jar
DAEMON=$LIBDIR/kotlin-daemon-embeddable-2.0.20.jar
fetch $M/org/jetbrains/kotlin/kotlin-compiler-embeddable/2.0.20/kotlin-compiler-embeddable-2.0.20.jar "$KC"
fetch $M/org/jetbrains/kotlin/kotlin-stdlib/2.0.20/kotlin-stdlib-2.0.20.jar "$STD"
fetch $M/org/jetbrains/annotations/13.0/annotations-13.0.jar "$ANN"
fetch $M/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.1/kotlinx-coroutines-core-jvm-1.8.1.jar "$COR"
fetch $M/org/jetbrains/intellij/deps/trove4j/1.0.20200330/trove4j-1.0.20200330.jar "$TROVE"
fetch $M/org/jetbrains/kotlin/kotlin-daemon-embeddable/2.0.20/kotlin-daemon-embeddable-2.0.20.jar "$DAEMON"
CP="$KC:$STD:$COR:$TROVE:$ANN:$DAEMON"

run_harness() {
  local name="$1"; shift
  local dir="$SUITE/$name"
  if [ ! -f "$dir/TestMain.kt" ]; then echo "$name: MISSING"; return; fi
  cd "$dir" || return
  rm -rf out/classes; mkdir -p out
  $JAVACMD -cp "$CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -cp "$STD:$ANN" -d out/classes "${FILESET[@]}" TestMain.kt 2>out/compile.log
  if [ $? -ne 0 ]; then echo "$name: COMPILE-FAIL"; grep -m3 "error:" out/compile.log; return; fi
  $JAVACMD -cp "out/classes:$STD" TestMainKt "$@" > out/run.log 2>&1
  local total=$(grep -E "^TOTAL:|PASS /" out/run.log | tail -1)
  local verdict=$(echo "$total" | grep -q " 0 FAIL" && echo 1 || echo 0)
  echo "$name: ${total:-RUN-FAIL} (lulus-penuh=$verdict)"
}

# ---- v1.4.14: harness baru ----
FILESET=($SRC/Kamakiri2Logic.kt $SRC/DaPatchLogic.kt $SRC/DaInspectorLogic.kt $SRC/BromReadOnlyLogic.kt)
run_harness kamakiri2-test "${PAIR_BIN:-$REPO/proyek/MT6833_2-PAIR-KAMAKIRI.bin}" "$MA" "$GRADLE" "$SRC/BromClient.kt" "$SRC/DaPatchLogic.kt"

# ---- Harness lama yang pin versinya berubah (1.4.13/134 -> 1.4.14/135) ----
# FILESET disalin dari run-suite-v1413.sh; hanya path yang dibuat portabel.
FILESET=($SRC/CdcAcm.kt $SRC/ForceFastbootLogic.kt $SRC/ScatterLogic.kt $SRC/GroupMethodLogic.kt)
run_harness v140-test "$MA" "$SRC/PreloaderBurst.kt" "$GRADLE"

FILESET=($SRC/AupSwitchLogic.kt $SRC/ForceFastbootLogic.kt)
run_harness v142-test "$SRC/PreloaderBurst.kt" "$SRC/AupSwitchLogic.kt" "$GRADLE"

FILESET=($SRC/ProbeV142Logic.kt $SRC/DaSessionLogic.kt $SRC/RxFifo.kt $SRC/BromReadOnlyLogic.kt)
run_harness v143-test "${DA2:-/nonexistent/MT6833_2.bin}" "$SRC/DaSessionClient.kt" "$SRC/BromClient.kt" "$MA" "$GRADLE"

FILESET=($SRC/SwitchReadyV2Logic.kt $SRC/PreflightLogic.kt $SRC/AupSwitchLogic.kt)
run_harness v144-test "$SRC/PreloaderBurst.kt" "$SRC/AdbClient.kt" "$MA" "$GRADLE"

FILESET=($SRC/AppNavLogic.kt)
run_harness v145-test "$MA" "$GRADLE" "$SRC/Sfx.kt" "$APP/src/main/res/raw/tap.ogg"

FILESET=($SRC/AppNavLogic.kt)
run_harness v147-test "$MA" "$GRADLE" "$SRC/Sfx.kt" "$APP/src/main"

FILESET=($SRC/AppNavLogic.kt)
run_harness v150-test "$MA" "$GRADLE" "$SRC/Sfx.kt" "$APP/src/main"

FILESET=($SRC/ScatterLogic.kt $SRC/GroupMethodLogic.kt $SRC/PreflightLogic.kt $SRC/History.kt $SUITE/v137-test/AndroidStub.kt $SUITE/v1410-test/AndroidStub.kt)
run_harness v1410-test "$MA" "$GRADLE" "$SRC/AdbClient.kt" "$APP/src/main/AndroidManifest.xml"

FILESET=($SRC/PreflightLogic.kt $SRC/UpFwLogic.kt $SRC/LogSeverityLogic.kt $SRC/FullFlashMethodLogic.kt)
run_harness v1413-test "$MA" "$GRADLE"

echo "SUITE SELESAI"
