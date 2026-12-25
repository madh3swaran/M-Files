#!/usr/bin/env bash
set -euo pipefail

export PATH="/data/user/0/com.agy/files/usr/lib/jvm/java-17-openjdk/bin:/data/user/0/com.agy/files/usr/bin:$PATH"
export HOME="/data/user/0/com.agy/files"

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
ANDROID_JAR="$ROOT_DIR/tools/android.jar"
KEYSTORE="$ROOT_DIR/tools/debug.keystore"
BUILD_DIR="$ROOT_DIR/build"
DIST_DIR="$ROOT_DIR/dist"

rm -rf "$BUILD_DIR" "$DIST_DIR"
mkdir -p "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex" "$DIST_DIR"

echo "[1/6] Compiling resources with aapt2..."
aapt2 compile --dir "$ROOT_DIR/res" -o "$BUILD_DIR/res.zip"

echo "[2/6] Linking resources and generating R.java..."
aapt2 link \
  --manifest "$ROOT_DIR/AndroidManifest.xml" \
  -I "$ANDROID_JAR" \
  --java "$BUILD_DIR/gen" \
  --auto-add-overlay \
  -o "$BUILD_DIR/app-unsigned.apk" \
  "$BUILD_DIR/res.zip"

echo "[3/6] Compiling Java sources..."
find "$ROOT_DIR/src" "$BUILD_DIR/gen" -name "*.java" > "$BUILD_DIR/sources.txt"
LIBS_CP="$ANDROID_JAR:$ROOT_DIR/libs/zip4j-2.11.5.jar:$ROOT_DIR/libs/commons-io-2.16.1.jar"
javac -source 11 -target 11 \
  -encoding UTF-8 \
  -classpath "$LIBS_CP" \
  -d "$BUILD_DIR/classes" \
  @"$BUILD_DIR/sources.txt"

echo "[4/7] Dexing bytecode with d8..."
d8 --min-api 24 \
  --lib "$ANDROID_JAR" \
  --output "$BUILD_DIR/dex" \
  $(find "$BUILD_DIR/classes" -name "*.class") \
  "$ROOT_DIR/libs/zip4j-2.11.5.jar" \
  "$ROOT_DIR/libs/commons-io-2.16.1.jar"

echo "[5/7] Packaging classes.dex and native libs into APK..."
(cd "$BUILD_DIR/dex" && jar uf "$BUILD_DIR/app-unsigned.apk" classes.dex)
if [ -f "$ROOT_DIR/libs/arm64-v8a/libmfiles_native.so" ]; then
  mkdir -p "$BUILD_DIR/native/lib/arm64-v8a"
  cp "$ROOT_DIR/libs/arm64-v8a/libmfiles_native.so" "$BUILD_DIR/native/lib/arm64-v8a/"
  (cd "$BUILD_DIR/native" && jar uf "$BUILD_DIR/app-unsigned.apk" lib/arm64-v8a/libmfiles_native.so)
fi

echo "[6/7] Aligning APK (4-byte alignment for Android 11+)..."
javac -d "$BUILD_DIR/classes" "$ROOT_DIR/tools/ZipAlign.java"
java -cp "$BUILD_DIR/classes" ZipAlign "$BUILD_DIR/app-unsigned.apk" "$BUILD_DIR/app-aligned.apk"

if [ ! -f "$KEYSTORE" ]; then
  echo "[*] Generating debug keystore..."
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storepass android \
    -alias androiddebugkey \
    -keypass android \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=MFiles,O=Android,C=US"
fi

echo "[7/7] Signing and verifying APK..."
BUILD_VER=$(grep -oE 'android:versionName="[^"]+"' "$ROOT_DIR/AndroidManifest.xml" | head -n1 | cut -d'"' -f2)
APK_NAME="MFiles-Build${BUILD_VER:-3}.apk"
apksigner sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --key-pass pass:android \
  --ks-key-alias androiddebugkey \
  --out "$DIST_DIR/$APK_NAME" \
  "$BUILD_DIR/app-aligned.apk"

apksigner verify --print-certs "$DIST_DIR/$APK_NAME"
mkdir -p /storage/emulated/0/apps
cp "$DIST_DIR/$APK_NAME" "/storage/emulated/0/apps/$APK_NAME"
ls -lh "$DIST_DIR/$APK_NAME" "/storage/emulated/0/apps/$APK_NAME"
echo "BUILD SUCCESS: /storage/emulated/0/apps/$APK_NAME"
