#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SDK="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="$SDK/build-tools/35.0.0"
PLATFORM_JAR="$SDK/platforms/android-35/android.jar"

BUILD_DIR="$ROOT/build"
GEN_DIR="$BUILD_DIR/gen"
OBJ_DIR="$BUILD_DIR/obj"
DEX_DIR="$BUILD_DIR/dex"
RES_ZIP="$BUILD_DIR/compiled_res.zip"
UNALIGNED_APK="$BUILD_DIR/projeto-zepasa-unaligned.apk"
ALIGNED_APK="$BUILD_DIR/projeto-zepasa-aligned.apk"
FINAL_APK="$ROOT/ProjetoZepasa-arm64-standalone.apk"
KEYSTORE="$BUILD_DIR/zepasa-release.jks"

echo "=== [1/6] Checking procedural assets ==="
if [ ! -f "$ROOT/assets/textures/concrete_dirty.zpkm" ] || [ ! -f "$ROOT/assets/sfx/vacuum_pssh.wav" ]; then
    python3 "$ROOT/scripts/generate_assets.py"
fi

rm -rf "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR" "$RES_ZIP" "$UNALIGNED_APK" "$ALIGNED_APK"
mkdir -p "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR"

echo "=== [2/6] Compiling resources with aapt2 ==="
"$BUILD_TOOLS/aapt2" compile --dir "$ROOT/res" -o "$RES_ZIP"
"$BUILD_TOOLS/aapt2" link \
    -o "$UNALIGNED_APK" \
    -I "$PLATFORM_JAR" \
    --manifest "$ROOT/AndroidManifest.xml" \
    --java "$GEN_DIR" \
    -A "$ROOT/assets" \
    --min-sdk-version 24 \
    --target-sdk-version 34 \
    "$RES_ZIP"

echo "=== [3/6] Compiling Java sources (Java 11 bytecode for ART/d8) ==="
JAVA_FILES=$(find "$ROOT/src" "$GEN_DIR" -name "*.java")
javac \
    --release 11 \
    -encoding UTF-8 \
    -classpath "$PLATFORM_JAR" \
    -d "$OBJ_DIR" \
    $JAVA_FILES

echo "=== [4/6] Converting .class to classes.dex with d8 ==="
CLASS_FILES=$(find "$OBJ_DIR" -name "*.class")
"$BUILD_TOOLS/d8" \
    --release \
    --min-api 24 \
    --lib "$PLATFORM_JAR" \
    --output "$DEX_DIR" \
    $CLASS_FILES

echo "=== [5/6] Packaging classes.dex & aligning APK ==="
(cd "$DEX_DIR" && zip -q -u "$UNALIGNED_APK" classes.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 "$UNALIGNED_APK" "$ALIGNED_APK"

echo "=== [6/6] Signing APK (v1 + v2 + v3) ==="
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -alias zepasa \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -storepass zepasa2026 \
        -keypass zepasa2026 \
        -dname "CN=Projeto Zepasa, OU=Mobile Games, O=Zepasa Studio, L=Sao Paulo, ST=SP, C=BR" \
        >/dev/null 2>&1
fi

"$BUILD_TOOLS/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-key-alias zepasa \
    --ks-pass pass:zepasa2026 \
    --key-pass pass:zepasa2026 \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --v3-signing-enabled true \
    --out "$FINAL_APK" \
    "$ALIGNED_APK"

"$BUILD_TOOLS/apksigner" verify --verbose "$FINAL_APK"
ls -lh "$FINAL_APK"
echo "=== BUILD CONCLUÍDO COM SUCESSO: $FINAL_APK ==="
