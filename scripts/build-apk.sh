#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Set ANDROID_SDK_ROOT or ANDROID_HOME}}"
TOOLS="$SDK/build-tools/35.0.0"
JAVA="${JAVA_HOME:?Set JAVA_HOME}/bin"
export PATH="$JAVA:$PATH"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
OUT="$ROOT/app/build/standalone"
KEYSTORE="${DEVICEPULSE_RELEASE_KEYSTORE:-$HOME/.android/devicepulse-release.p12}"
rm -rf "$OUT/classes" "$OUT/dex" "$OUT/generated"
mkdir -p "$OUT/resources" "$OUT/classes" "$OUT/dex" "$OUT/generated" "$(dirname "$KEYSTORE")"
# Preserve upgrade compatibility: never silently replace an existing release signer.
UNSIGNED_ONLY="${1:-}"
if [[ "$UNSIGNED_ONLY" != "--unsigned" && ! -f "$KEYSTORE" ]]; then
  echo "Missing signing key. Supply DEVICEPULSE_RELEASE_KEYSTORE, or run --unsigned for compilation only." >&2
  exit 2
fi
"$TOOLS/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$OUT/resources.zip"
"$TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest "$ROOT/app/src/main/AndroidManifest.xml" --min-sdk-version 28 --target-sdk-version 34 --version-code 5 --version-name 1.4.0 --java "$OUT/generated" -o "$OUT/unsigned.apk" "$OUT/resources.zip"
find "$ROOT/app/src/main/java" "$OUT/generated" -name '*.java' -print0 | xargs -0 "$JAVA/javac" --release 11 -classpath "$ANDROID_JAR" -d "$OUT/classes"
"$JAVA/jar" cf "$OUT/classes.jar" -C "$OUT/classes" .
"$TOOLS/d8" --min-api 28 --lib "$ANDROID_JAR" --output "$OUT/dex" "$OUT/classes.jar"
(cd "$OUT/dex" && zip -q -j "$OUT/unsigned.apk" classes*.dex)
"$TOOLS/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
if [[ "$UNSIGNED_ONLY" == "--unsigned" ]]; then
  "$TOOLS/aapt" dump badging "$OUT/aligned.apk"
  echo "UNSIGNED APK (not installable): $OUT/aligned.apk"
  exit 0
fi
: "${DEVICEPULSE_KEYSTORE_PASSWORD:?Set DEVICEPULSE_KEYSTORE_PASSWORD securely before signing.}"
export DEVICEPULSE_KEYSTORE_PASSWORD
"$TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-pass env:DEVICEPULSE_KEYSTORE_PASSWORD --key-pass env:DEVICEPULSE_KEYSTORE_PASSWORD --ks-key-alias devicepulse-release --out "$OUT/DevicePulse-1.4.0.apk" "$OUT/aligned.apk"
CERT="$("$TOOLS/apksigner" verify --min-sdk-version 28 --max-sdk-version 28 --print-certs "$OUT/DevicePulse-1.4.0.apk")"
EXPECTED="49192b8a2efcec2ce02244db38a14b61918d01c117caf1bc378c655037851c17"
if ! grep -Fxq "Signer #1 certificate SHA-256 digest: $EXPECTED" <<< "$CERT"; then
  rm -f "$OUT/DevicePulse-1.4.0.apk"
  echo "Signer mismatch: this APK would not update the DevicePulse 1.4.0-and-later installations." >&2
  exit 3
fi
"$TOOLS/apksigner" verify --verbose "$OUT/DevicePulse-1.4.0.apk"
"$TOOLS/aapt" dump badging "$OUT/DevicePulse-1.4.0.apk"
echo "APK: $OUT/DevicePulse-1.4.0.apk"
