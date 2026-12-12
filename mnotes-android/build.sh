#!/bin/bash
# usage: KPW=<keystore password> ./build.sh
set -e
export JAVA_HOME=${JAVA_HOME:-$HOME/build/jdk17}
export PATH=$JAVA_HOME/bin:$PATH
BT=${BT:-$HOME/build/android-14}
AJ=${AJ:-$HOME/build/android-34/android.jar}
KS=${KS:-$HOME/build/mnotes.jks}
cd "$(dirname "$0")"
rm -rf classes dex out gen; mkdir -p classes dex out gen
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --java gen out/res.zip \
    --min-sdk-version 26 --target-sdk-version 34
SRC=$(find src -name '*.java')
set +e
javac -encoding UTF-8 -source 8 -target 8 -nowarn -cp $AJ -d classes $SRC $(find gen -name '*.java') 2>&1 | grep -v 'warning:\|^Note:'
JC=${PIPESTATUS[0]}
set -e
if [ "$JC" != "0" ] || [ ! -d classes/com/mdibrahim/mnotes ]; then echo "COMPILE FAILED"; exit 1; fi
$BT/d8 --min-api 26 --lib $AJ --output dex $(find classes -name '*.class') 2>&1 | grep -v 'Warning\|warning' || true
cp out/base.apk out/app.apk && (cd dex && zip -q ../out/app.apk classes*.dex)
$BT/zipalign -f 4 out/app.apk out/aligned.apk
$BT/apksigner sign --ks "$KS" --ks-key-alias mnotes --ks-pass env:KPW --key-pass env:KPW \
    --out ${OUT:-M-Notes-1.0.0.apk} out/aligned.apk
rm -f ${OUT:-M-Notes-1.0.0.apk}.idsig
$BT/apksigner verify --print-certs ${OUT:-M-Notes-1.0.0.apk} | grep SHA-256
$BT/aapt dump badging ${OUT:-M-Notes-1.0.0.apk} | head -2
ls -l ${OUT:-M-Notes-1.0.0.apk}
