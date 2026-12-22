#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
APP_DIR="$PROJECT_DIR/app/src/main"
BUILD_TOOLS="/opt/android-sdk/build-tools/35.0.0"
ANDROID_JAR="/opt/android-sdk/platforms/android-35/android.jar"
OUT_DIR="$PROJECT_DIR/build_out"

rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR/compiled_res" "$OUT_DIR/gen" "$OUT_DIR/classes" "$OUT_DIR/dex"

echo "[1/6] Compiling Android resources with aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir "$APP_DIR/res" -o "$OUT_DIR/compiled_res.zip"

echo "[2/6] Linking resources and generating R.java..."
"$BUILD_TOOLS/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$APP_DIR/AndroidManifest.xml" \
  --min-sdk-version 24 \
  --target-sdk-version 35 \
  --version-code 1 \
  --version-name "1.0.0" \
  --java "$OUT_DIR/gen" \
  -o "$OUT_DIR/unaligned.apk" \
  "$OUT_DIR/compiled_res.zip"

echo "[3/6] Compiling Java sources..."
javac --release 17 \
  -classpath "$ANDROID_JAR" \
  -d "$OUT_DIR/classes" \
  $(find "$APP_DIR/java" "$OUT_DIR/gen" -name "*.java")

echo "[4/6] Converting bytecode to DEX with d8..."
"$BUILD_TOOLS/d8" \
  --lib "$ANDROID_JAR" \
  --min-api 24 \
  --output "$OUT_DIR/dex" \
  $(find "$OUT_DIR/classes" -name "*.class")

echo "[5/6] Packaging classes.dex and aligning APK..."
(cd "$OUT_DIR/dex" && zip -q "$OUT_DIR/unaligned.apk" classes.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 "$OUT_DIR/unaligned.apk" "$OUT_DIR/aligned.apk"

echo "[6/6] Signing APK with debug keystore..."
KEYSTORE="$HOME/.android/debug.keystore"
if [ ! -f "$KEYSTORE" ]; then
  mkdir -p "$HOME/.android"
  keytool -genkey -v -keystore "$KEYSTORE" \
    -storepass android -alias androiddebugkey -keypass android \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=TrueMark Debug,O=TrueMark,C=IN" >/dev/null 2>&1
fi

FINAL_APK="$PROJECT_DIR/TrueMark-v1.0.0.apk"
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --key-pass pass:android \
  --ks-key-alias androiddebugkey \
  --out "$FINAL_APK" \
  "$OUT_DIR/aligned.apk"

echo "Verifying APK signature..."
"$BUILD_TOOLS/apksigner" verify --print-certs "$FINAL_APK"
ls -lh "$FINAL_APK"
echo "SUCCESS: $FINAL_APK"
