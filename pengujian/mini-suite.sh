#!/bin/bash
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
run_harness() {
  local name="$1"; shift
  local dir="$HF/$name"; cd "$dir" || return
  rm -rf out/classes
  $JAVACMD -cp "$KC:$STD:$COR:$TROVE:$ANN" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp "$STD:$ANN" -d out/classes "${FILESET[@]}" TestMain.kt 2>out/compile.log
  if [ $? -ne 0 ]; then echo "$name: COMPILE-FAIL"; grep -m3 "error:" out/compile.log; return; fi
  $JAVACMD -cp "out/classes:$STD" TestMainKt "$@" > out/run.log 2>&1
  grep -E "^TOTAL:" out/run.log | tail -1 | sed "s/^/$name: /"
}
FILESET=($SRC/AppNavLogic.kt); run_harness v134-test "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/DaPatchLogic.kt $SRC/DaInspectorLogic.kt $SRC/CatchLogic.kt $SRC/LogSeverityLogic.kt $SRC/MtkDevices.kt AndroidStub.kt); run_harness v137-test "$DA2" "$SRC/DaSessionClient.kt" "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/AupSwitchLogic.kt $SRC/ForceFastbootLogic.kt); run_harness v142-test "$SRC/PreloaderBurst.kt" "$SRC/AupSwitchLogic.kt" ~/android-tools/build-app/app/build.gradle.kts
FILESET=($SRC/SwitchReadyV2Logic.kt $SRC/PreflightLogic.kt $SRC/AupSwitchLogic.kt); run_harness v144-test "$SRC/PreloaderBurst.kt" "$SRC/AdbClient.kt" "$SRC/../MainActivity.kt" ~/android-tools/build-app/app/build.gradle.kts
echo MINI-SELESAI
