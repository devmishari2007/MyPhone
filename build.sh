#!/usr/bin/env bash
# Build My Phone from source without Gradle: aapt2 + javac + R8 + zipalign
# + apksigner. Plain Java, no external dependencies. minSdk 24, target 34.
#
# The result is signed with a local debug key generated under build/ (or
# with your own keystore when KEYSTORE/KEYSTORE_PASS/KEY_ALIAS are set).
# It is NOT signed with the developer's release key and cannot update an
# official install.
set -euo pipefail
cd "$(dirname "$0")"

if [ -z "${ANDROID_HOME:-}" ]; then
  if [ -d "$HOME/workspace/android-toolchain/sdk" ]; then
    ANDROID_HOME="$HOME/workspace/android-toolchain/sdk"
  else
    ANDROID_HOME=/opt/android-sdk
  fi
fi
if [ -x "$HOME/workspace/android-toolchain/jdk/bin/java" ]; then
  export JAVA_HOME="$HOME/workspace/android-toolchain/jdk"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
BT="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
OUT="${1:-build/MyPhone-debug.apk}"
VERSION_CODE="${VERSION_CODE:-15}"
VERSION_NAME="${VERSION_NAME:-2.4}"

rm -rf build/classes build/gen build/dex
mkdir -p build/classes build/gen build/dex "$(dirname "$OUT")"

echo "==> Compiling resources"
"$BT/aapt2" compile --dir app/src/main/res -o build/res.zip

echo "==> Linking APK"
"$BT/aapt2" link -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest app/src/main/AndroidManifest.xml \
  --java build/gen \
  --min-sdk-version 24 \
  --target-sdk-version 34 \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION_NAME" \
  build/res.zip

echo "==> Compiling Java"
find app/src/main/java build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 \
  -classpath "$ANDROID_JAR" \
  -d build/classes @build/sources.txt
(cd build/classes && jar cf ../classes.jar .)

echo "==> R8 shrink + obfuscate + dex"
java -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 --release --min-api 24 \
  --lib "$ANDROID_JAR" --pg-conf app/proguard-rules.pro \
  --output build/dex build/classes.jar

echo "==> Packaging dex"
python3 - <<'PY'
import zipfile, shutil
shutil.copy('build/unsigned.apk', 'build/with-dex.apk')
with zipfile.ZipFile('build/with-dex.apk', 'a', zipfile.ZIP_DEFLATED) as z:
    z.write('build/dex/classes.dex', 'classes.dex')
PY

echo "==> Aligning"
"$BT/zipalign" -f -p 4 build/with-dex.apk build/aligned.apk

if [ -n "${KEYSTORE:-}" ]; then
  KS="$KEYSTORE"; PASS="${KEYSTORE_PASS:?set KEYSTORE_PASS}"; ALIAS="${KEY_ALIAS:?set KEY_ALIAS}"
else
  KS=build/debug.keystore; PASS=android; ALIAS=androiddebugkey
  if [ ! -f "$KS" ]; then
    echo "==> Generating local debug keystore (build/debug.keystore)"
    keytool -genkeypair -keystore "$KS" -storetype PKCS12 \
      -storepass "$PASS" -keypass "$PASS" -alias "$ALIAS" \
      -keyalg RSA -keysize 2048 -validity 10000 \
      -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
  fi
fi

echo "==> Signing"
"$BT/apksigner" sign --ks "$KS" \
  --ks-pass "pass:$PASS" --key-pass "pass:$PASS" \
  --ks-key-alias "$ALIAS" \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --v4-signing-enabled false \
  --out "$OUT" build/aligned.apk

"$BT/apksigner" verify --verbose "$OUT" | head -5
echo "APK ready: $OUT"
ls -lh "$OUT"
