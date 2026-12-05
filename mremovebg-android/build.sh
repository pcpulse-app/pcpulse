#!/bin/bash
set -e
export JAVA_HOME=~/build/jdk17 PATH=~/build/jdk17/bin:$PATH
BT=~/build/sdk/build-tools/34.0.0; AJ=~/build/sdk/platforms/android-34/android.jar
cd "$(dirname "$0")"
rm -rf classes dex out gen; mkdir -p classes dex out gen
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --java gen out/res.zip \
    -A assets --min-sdk-version 26 --target-sdk-version 34
javac -encoding UTF-8 -source 8 -target 8 -cp "$AJ:libs/onnxruntime.jar" -d classes $(find src gen -name '*.java') > /tmp/mbg-javac.log 2>&1 || { grep -v 'warning' /tmp/mbg-javac.log | head -40; exit 1; }
$BT/d8 --min-api 26 --lib $AJ --classpath libs/onnxruntime.jar --output dex $(find classes -name '*.class') libs/onnxruntime.jar 2>&1 | grep -v 'Warning\|warning' || true
test -f dex/classes.dex || { echo "no dex produced"; exit 1; }
cp out/base.apk out/app.apk
(cd dex && zip -q ../out/app.apk classes*.dex)
mkdir -p out/lib/arm64-v8a out/lib/armeabi-v7a
cp libs/jni/arm64-v8a/*.so out/lib/arm64-v8a/
cp libs/jni/armeabi-v7a/*.so out/lib/armeabi-v7a/
(cd out && zip -q -r app.apk lib)
$BT/zipalign -f 4 out/app.apk out/aligned.apk
export KPW=$(cat ~/.vault/m-clipboard-apk-keystore-cad638/password)
$BT/apksigner sign --ks ~/build/android/mclipboard.jks --ks-key-alias mclip --ks-pass env:KPW --key-pass env:KPW --out MRemoveBG-1.0.1.apk out/aligned.apk
rm -f MRemoveBG-1.0.1.apk.idsig
$BT/apksigner verify --print-certs MRemoveBG-1.0.1.apk | grep SHA-256
$BT/aapt dump badging MRemoveBG-1.0.1.apk | head -2
ls -l MRemoveBG-1.0.1.apk
