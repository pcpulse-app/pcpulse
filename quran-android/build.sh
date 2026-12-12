#!/bin/bash
# usage: KPW=<keystore pw> ./build.sh
set -e
export JAVA_HOME=${JAVA_HOME:-$HOME/build/jdk17}; export PATH=$JAVA_HOME/bin:$PATH
BT=${BT:-$HOME/build/sdk/build-tools/34.0.0}; [ -x "$BT/aapt2" ] || BT=$HOME/build/android-14
AJ=${AJ:-$HOME/build/sdk/platforms/android-34/android.jar}; [ -f "$AJ" ] || AJ=$HOME/build/android-34/android.jar
KS=${KS:-$HOME/build/android/mclipboard.jks}; [ -f "$KS" ] || KS=$HOME/build/mclip.jks
cd "$(dirname "$0")"
rm -rf classes dex out gen; mkdir -p classes dex out gen
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $AJ -A assets --manifest AndroidManifest.xml --java gen out/res.zip --min-sdk-version 26 --target-sdk-version 34
if [ -d src ]; then SRC=$(find src -name '*.java'); else SRC=$(ls *.java); fi
javac -encoding UTF-8 -source 8 -target 8 -nowarn -cp $AJ -d classes $SRC $(find gen -name '*.java') 2>&1 | grep -v 'warning\|^Note' || true
$BT/d8 --min-api 26 --lib $AJ --output dex $(find classes -name '*.class') 2>&1 | grep -v 'Warning\|warning' || true
cp out/base.apk out/app.apk && (cd dex && zip -q ../out/app.apk classes*.dex)
$BT/zipalign -f 4 out/app.apk out/aligned.apk
$BT/apksigner sign --ks "$KS" --ks-key-alias mclip --ks-pass env:KPW --key-pass env:KPW --out ${OUT:-Quran.apk} out/aligned.apk
rm -f ${OUT:-Quran.apk}.idsig
$BT/apksigner verify --print-certs ${OUT:-Quran.apk} | grep SHA-256
$BT/aapt dump badging ${OUT:-Quran.apk} | head -2
ls -l ${OUT:-Quran.apk}
