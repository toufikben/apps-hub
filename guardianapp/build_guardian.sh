#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
BT="$(ls -d "$SDK"/build-tools/* | sort -V | tail -n 1)"
PLATFORM_JAR="$(ls -d "$SDK"/platforms/android-* | sort -V | tail -n 1)/android.jar"
JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/javac}"
[ -n "$JAVAC" ] || JAVAC="$(command -v javac)"
KEYTOOL="${JAVA_HOME:+$JAVA_HOME/bin/keytool}"
[ -n "$KEYTOOL" ] || KEYTOOL="$(command -v keytool)"
OUT=build
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/gen" "$OUT/deps"
if [ ! -s "$OUT/deps/zxing.jar" ]; then
  curl -fsSL -o "$OUT/deps/zxing.jar" https://maven-central.storage-download.googleapis.com/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar
fi

"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link --java "$OUT/gen" -o "$OUT/base.apk" -I "$PLATFORM_JAR" --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 36 "$OUT/res.zip"

find src -name '*.java' > "$OUT/sources.list"
find "$OUT" -name 'R.java' >> "$OUT/sources.list" || true
"$JAVAC" -encoding UTF-8 -cp "$PLATFORM_JAR:$OUT/deps/zxing.jar" -d "$OUT/classes" @"$OUT/sources.list"

find "$OUT/classes" -name '*.class' > "$OUT/classes.list"
"$BT/d8" --output "$OUT/dex" "$OUT/deps/zxing.jar" @"$OUT/classes.list" || "$BT/d8.bat" --output "$OUT/dex" "$OUT/deps/zxing.jar" @"$OUT/classes.list"

cp "$OUT/base.apk" "$OUT/withdex.apk"
python3 -c "import zipfile,sys; z=zipfile.ZipFile(sys.argv[1],'a'); z.write(sys.argv[2],'classes.dex'); z.close()" "$OUT/withdex.apk" "$OUT/dex/classes.dex"

"$BT/zipalign" -f -p 4 "$OUT/withdex.apk" "$OUT/aligned.apk"

KS=debug.keystore
if [ ! -f "$KS" ]; then
  "$KEYTOOL" -genkeypair -v -keystore "$KS" -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname 'CN=Android Debug,O=Android,C=US'
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --out guardian-debug.apk "$OUT/aligned.apk" \
  || "$BT/apksigner.bat" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --out guardian-debug.apk "$OUT/aligned.apk"
echo "BUILT: guardian-debug.apk"
