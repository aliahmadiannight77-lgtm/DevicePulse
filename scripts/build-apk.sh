#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Set ANDROID_SDK_ROOT or ANDROID_HOME}}"
TOOLS="$SDK/build-tools/35.0.0"
JAVA="${JAVA_HOME:?Set JAVA_HOME}/bin"
export PATH="$JAVA:$PATH"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
OUT="$ROOT/app/build/standalone"
KEYSTORE="${DEVICEPULSE_DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}"
rm -rf "$OUT/classes" "$OUT/dex" "$OUT/generated"
mkdir -p "$OUT/resources" "$OUT/classes" "$OUT/dex" "$OUT/generated" "$(dirname "$KEYSTORE")"
# This is a local development signing key, never bundled with the source.
if [[ ! -f "$KEYSTORE" ]]; then
  "$JAVA/keytool" -genkeypair -keystore "$KEYSTORE" -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
fi
"$TOOLS/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$OUT/resources.zip"
"$TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest "$ROOT/app/src/main/AndroidManifest.xml" --min-sdk-version 28 --target-sdk-version 34 --version-code 2 --version-name 1.1.0 --java "$OUT/generated" -o "$OUT/unsigned.apk" "$OUT/resources.zip"
find "$ROOT/app/src/main/java" "$OUT/generated" -name '*.java' -print0 | xargs -0 "$JAVA/javac" --release 11 -classpath "$ANDROID_JAR" -d "$OUT/classes"
"$JAVA/jar" cf "$OUT/classes.jar" -C "$OUT/classes" .
"$TOOLS/d8" --min-api 28 --lib "$ANDROID_JAR" --output "$OUT/dex" "$OUT/classes.jar"
(cd "$OUT/dex" && zip -q -j "$OUT/unsigned.apk" classes*.dex)
"$TOOLS/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
"$TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --out "$OUT/DevicePulse-1.1.0-debug.apk" "$OUT/aligned.apk"
"$TOOLS/apksigner" verify --verbose "$OUT/DevicePulse-1.1.0-debug.apk"
"$TOOLS/aapt" dump badging "$OUT/DevicePulse-1.1.0-debug.apk"
echo "APK: $OUT/DevicePulse-1.1.0-debug.apk"
