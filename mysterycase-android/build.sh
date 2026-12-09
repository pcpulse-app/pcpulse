#!/bin/bash
set -e
export JAVA_HOME="${JAVA_HOME:-/home/sandbox/tools/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_SDK:-/home/sandbox/android-sdk}"
BT="${BT:-$SDK/build-tools/34.0.0}"; AJ="${AJ:-$SDK/platforms/android-34/android.jar}"
KS="${KS:-/home/sandbox/build/android/mystery.jks}"
cd "$(dirname "$0")"
VER=$(sed -n 's/.*VERSION = "\([^"]*\)".*/\1/p' src/MainActivity.java | head -1)
OUT="MysteryCase-$VER.apk"
rm -rf classes dex out gen; mkdir -p classes dex out gen
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --version-name "$VER" --java gen out/res.zip \
    -A assets --min-sdk-version 26 --target-sdk-version 34
javac -encoding UTF-8 -source 8 -target 8 -cp "$AJ" -d classes $(find src gen -name '*.java') 2>&1 | grep -v 'warning\|^Note' || true
test -f classes/com/mdibrahim/mysterycase/MainActivity.class || { echo "javac failed"; exit 1; }
$BT/d8 --min-api 26 --lib $AJ --output dex $(find classes -name '*.class') 2>&1 | grep -v 'Warning\|warning' || true
test -f dex/classes.dex || { echo "no dex"; exit 1; }
cp out/base.apk out/app.apk
(cd dex && zip -q ../out/app.apk classes*.dex)
$BT/zipalign -f 4 out/app.apk out/aligned.apk
$BT/apksigner sign --ks "$KS" --ks-key-alias mystery \
  --ks-pass env:KPW --key-pass env:KPW --out $OUT out/aligned.apk
rm -f $OUT.idsig
$BT/apksigner verify --print-certs $OUT | grep SHA-256
$BT/aapt dump badging $OUT | head -4
ls -l $OUT
