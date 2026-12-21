#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK_TOOLCHAIN="${ANDROID_TOOLCHAIN:-/home/stambeto/.gemini/antigravity/scratch/android-toolchain}"
ANDROID_JAR="$SDK_TOOLCHAIN/sdk/platforms/android-35/android.jar"
BUILD_TOOLS="$SDK_TOOLCHAIN/sdk/build-tools/35.0.0"
JAVA_HOME="$SDK_TOOLCHAIN/jdk"
export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"

rm -rf "$ROOT/build"
mkdir -p "$ROOT/build/gen" "$ROOT/build/classes" "$ROOT/build/dex"
"$BUILD_TOOLS/aapt2" compile --dir "$ROOT/res" -o "$ROOT/build/resources.zip"
"$BUILD_TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest "$ROOT/AndroidManifest.xml" \
  --java "$ROOT/build/gen" -A "$ROOT/assets" -o "$ROOT/build/unsigned.apk" \
  "$ROOT/build/resources.zip"
find "$ROOT/src" "$ROOT/build/gen" -name '*.java' -print > "$ROOT/build/sources.txt"
"$JAVA_HOME/bin/javac" -source 8 -target 8 -classpath "$ANDROID_JAR" \
  -d "$ROOT/build/classes" @"$ROOT/build/sources.txt"
"$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --output "$ROOT/build/dex" \
  $(find "$ROOT/build/classes" -name '*.class')
(cd "$ROOT/build" && zip -q -j unsigned.apk dex/classes.dex)

KEYSTORE="${CYBERDECK_KEYSTORE:-$ROOT/.signing/cyberdeck.keystore}"
if [[ ! -f "$KEYSTORE" ]]; then
  mkdir -p "$(dirname "$KEYSTORE")"
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEYSTORE" -storepass cyberdeck-local \
    -keypass cyberdeck-local -alias cyberdeck -keyalg RSA -keysize 2048 -validity 10000 \
    -dname 'CN=Cyberdeck 2077, OU=Local, O=Personal, L=Burgas, C=BG' >/dev/null
fi
"$BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:cyberdeck-local \
  --key-pass pass:cyberdeck-local --out "$ROOT/Cyberdeck-2077.apk" "$ROOT/build/unsigned.apk"
"$BUILD_TOOLS/apksigner" verify --verbose "$ROOT/Cyberdeck-2077.apk"
echo "Built $ROOT/Cyberdeck-2077.apk"
