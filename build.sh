#!/bin/bash
# YuTracer client build: aapt2 + javac + d8 + zipalign + apksigner.
# Needs JDK 17 and Android SDK build-tools 36 / platform android-36.
# Set ANDROID_HOME if the SDK is not at ~/Android/Sdk.
set -e
cd "$(dirname "$0")"
if [ -d tools ] && ls -d tools/jdk-* >/dev/null 2>&1; then
  export JAVA_HOME=$(ls -d tools/jdk-* | head -1)
  export PATH="$JAVA_HOME/bin:$PATH"
fi
SDK=${ANDROID_HOME:-$HOME/Android/Sdk}
BT=$SDK/build-tools/36.0.0
AJAR=$SDK/platforms/android-36/android.jar
VER=$(grep -o 'versionName="[^"]*"' AndroidManifest.xml | cut -d'"' -f2)
if [ ! -f yutracer.keystore ]; then
  PW=$(head -c 24 /dev/urandom | base64 | tr -d '/+=' | head -c 24)
  printf '%s' "$PW" > .keystore-pass; chmod 600 .keystore-pass
  keytool -genkeypair -keystore yutracer.keystore -alias yutracer -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass "$PW" -keypass "$PW" -dname "CN=YuTracer, O=Yu, C=CN" >/dev/null 2>&1
  chmod 600 yutracer.keystore
fi
PW=$(cat .keystore-pass)
mkdir -p out/classes out/dex
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I "$AJAR" --manifest AndroidManifest.xml out/res.zip
javac -encoding UTF-8 --release 8 -cp "$AJAR" -d out/classes src/com/yuez/yutracer/*.java
$BT/d8 --lib "$AJAR" --output out/dex $(find out/classes -name '*.class')
cp out/base.apk out/unsigned.apk
(cd out/dex && zip -q ../unsigned.apk classes.dex)
$BT/zipalign -f 4 out/unsigned.apk out/aligned.apk
$BT/apksigner sign --ks yutracer.keystore --ks-pass "pass:$PW" --key-pass "pass:$PW" \
  --out "out/YuTracer-v$VER.apk" out/aligned.apk
$BT/apksigner verify "out/YuTracer-v$VER.apk"
echo "BUILT out/YuTracer-v$VER.apk"
