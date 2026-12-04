#!/bin/bash
# usage: KPW=<keystore pw> ./build.sh  -> MVideo.apk
set -e
export JAVA_HOME=~/build/jdk17 PATH=~/build/jdk17/bin:$PATH
BT=~/build/sdk/build-tools/34.0.0; AJ=~/build/sdk/platforms/android-34/android.jar
cd ~/build/mvideo
LIBS=$(ls libs_clean/*.jar | tr '\n' ':')
rm -rf classes dex out gen; mkdir -p classes dex out gen
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --java gen out/res.zip --min-sdk-version 26 --target-sdk-version 34
if ! javac -encoding UTF-8 -source 8 -target 8 -cp "$AJ:$LIBS" -d classes $(find src gen -name '*.java') > /tmp/javac.log 2>&1; then
  grep -v '^Note' /tmp/javac.log; echo "JAVAC FAILED"; exit 1
fi
if ! $BT/d8 --min-api 26 --lib $AJ --output dex $(find classes -name '*.class') libs_clean/*.jar > /tmp/d8.log 2>&1; then
  grep -vi 'warning' /tmp/d8.log | tail -20; echo "D8 FAILED"; exit 1
fi
cp out/base.apk out/app.apk && (cd dex && zip -q ../out/app.apk classes*.dex)
$BT/zipalign -f 4 out/app.apk out/aligned.apk
$BT/apksigner sign --ks ~/build/android/mclipboard.jks --ks-key-alias mclip --ks-pass env:KPW --key-pass env:KPW --out MVideo.apk out/aligned.apk
rm -f MVideo.apk.idsig
$BT/apksigner verify --print-certs MVideo.apk | grep SHA-256
$BT/aapt dump badging MVideo.apk | head -1
ls -l MVideo.apk
