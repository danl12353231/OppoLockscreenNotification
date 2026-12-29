#!/usr/bin/env bash
# Compile editable sources using Android 16 framework APIs. The framework JAR
# is compile-only: it is never bundled into the resulting APK.
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
: "${SDK:?Set ANDROID_SDK_ROOT to an Android SDK installation}"
TOOLS="$SDK/build-tools/36.0.0"
BUILD="$PWD/build/android"
mkdir -p "$BUILD" "$PWD/.cache"
FRAMEWORK_JAR="${FRAMEWORK_JAR:-$PWD/.cache/android-all-16-robolectric-13921718.jar}"
if [[ ! -s "$FRAMEWORK_JAR" ]]; then
  curl --fail --location --retry 3 -o "$FRAMEWORK_JAR.tmp" https://repo.maven.apache.org/maven2/org/robolectric/android-all/16-robolectric-13921718/android-all-16-robolectric-13921718.jar
  mv "$FRAMEWORK_JAR.tmp" "$FRAMEWORK_JAR"
fi
rm -rf "$BUILD/classes" "$BUILD/dex"
mkdir -p "$BUILD/classes" "$BUILD/dex"
find app/src/main/java -name '*.java' | LC_ALL=C sort > "$BUILD/sources.list"
javac --release 8 -cp "$FRAMEWORK_JAR" -d "$BUILD/classes" @"$BUILD/sources.list"
jar cf "$BUILD/classes.jar" -C "$BUILD/classes" .
"$TOOLS/d8" --min-api 29 --lib "$FRAMEWORK_JAR" --output "$BUILD/dex" "$BUILD/classes.jar"
"$TOOLS/aapt2" link -I "$SDK/platforms/android-36/android.jar" --manifest app/src/main/AndroidManifest.xml -o "$BUILD/resources.apk"
cp "$BUILD/resources.apk" "$BUILD/unaligned.apk"
(cd "$BUILD/dex"; zip -q "$BUILD/unaligned.apk" classes*.dex)
"$TOOLS/zipalign" -f 4 "$BUILD/unaligned.apk" "$BUILD/OppoLockscreenNotification-unsigned.apk"
"$TOOLS/zipalign" -c 4 "$BUILD/OppoLockscreenNotification-unsigned.apk"
"$TOOLS/aapt2" dump badging "$BUILD/OppoLockscreenNotification-unsigned.apk"
echo "Unsigned APK: $BUILD/OppoLockscreenNotification-unsigned.apk"
