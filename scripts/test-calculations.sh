#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Set ANDROID_SDK_ROOT or ANDROID_HOME}}"
JAVA="${JAVA_HOME:?Set JAVA_HOME}/bin"
JAR="$SDK/platforms/android-35/android.jar"
OUT="$ROOT/app/build/test-calculations"
mkdir -p "$OUT"
"$JAVA/javac" --release 11 -cp "$JAR" -d "$OUT" "$ROOT/app/src/main/java/io/devicepulse/app/DeviceStats.java" "$ROOT/tests/DeviceStatsTest.java" "$ROOT/app/src/main/java/io/devicepulse/app/HistoryBuffer.java" "$ROOT/tests/HistoryBufferTest.java" "$ROOT/app/src/main/java/io/devicepulse/app/ChartData.java" "$ROOT/tests/ChartDataTest.java"
"$JAVA/java" -cp "$OUT:$JAR" io.devicepulse.app.DeviceStatsTest
"$JAVA/java" -cp "$OUT:$JAR" io.devicepulse.app.HistoryBufferTest

"$JAVA/java" -cp "$OUT:$JAR" io.devicepulse.app.ChartDataTest
