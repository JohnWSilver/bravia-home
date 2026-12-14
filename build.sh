#!/usr/bin/env bash
set -euo pipefail
SDK="${ANDROID_SDK_ROOT:-$HOME/android-sdk}"
BT=$SDK/build-tools/35.0.0
JAR=$SDK/platforms/android-31/android.jar
cd "$(dirname "$0")"

# Preflight: fail early with a clear message if the toolchain is missing.
die() { echo "build.sh: $*" >&2; exit 1; }
[ -d "$SDK" ] || die "Android SDK not found at $SDK (set ANDROID_SDK_ROOT)"
[ -f "$JAR" ] || die "missing platform android-31 ($JAR); install with: sdkmanager \"platforms;android-31\""
for t in aapt2 d8 zipalign apksigner; do
  [ -x "$BT/$t" ] || die "missing build-tools 35.0.0 ($BT/$t); install with: sdkmanager \"build-tools;35.0.0\""
done
for t in javac keytool zip; do
  command -v "$t" >/dev/null || die "'$t' not found on PATH (install a JDK and zip)"
done
rm -rf out-build && mkdir -p out-build/res out-build/gen out-build/classes out-build/dex
$BT/aapt2 compile --dir app/res -o out-build/res/res.zip
$BT/aapt2 link -I $JAR --manifest app/AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 31 \
  --java out-build/gen -o out-build/base.apk out-build/res/res.zip
javac -source 8 -target 8 -nowarn -Xlint:-options -bootclasspath $JAR:$BT/core-lambda-stubs.jar -d out-build/classes \
  $(find app/src out-build/gen -name '*.java')
$BT/d8 --release --min-api 26 --lib $JAR --output out-build/dex $(find out-build/classes -name '*.class')
cp out-build/base.apk out-build/unsigned.apk
(cd out-build/dex && zip -q ../unsigned.apk classes.dex)
$BT/zipalign -f -p 4 out-build/unsigned.apk out-build/aligned.apk
if [ ! -f signing/release.jks ]; then
  mkdir -p signing && chmod 700 signing
  head -c 24 /dev/urandom | base64 | tr -d '/+=' > signing/storepass.txt; chmod 600 signing/storepass.txt
  keytool -genkeypair -keystore signing/release.jks -storepass "$(cat signing/storepass.txt)" -keypass "$(cat signing/storepass.txt)" \
    -alias bravia -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Bravia Home, O=Local" >/dev/null 2>&1
  chmod 600 signing/release.jks
fi
$BT/apksigner sign --ks signing/release.jks --ks-key-alias bravia --ks-pass file:signing/storepass.txt \
  --out bravia-home.apk out-build/aligned.apk
$BT/apksigner verify --print-certs bravia-home.apk | head -3
ls -l bravia-home.apk; sha256sum bravia-home.apk
