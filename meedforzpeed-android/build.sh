#!/bin/bash
# Meed for Zpeed 1.0.14 - builds the APK around the user's own HTML game zip.
# Input: his zip unpacked into /tmp/game (index.html + assets). Output: signed APK.
# Keystore: /tmp/build/keys/meedforzpeed.jks, alias "meed"; password in the Instinct vault
# ("Meed for Zpeed APK keystore (live v1.0.14)") and a private copy of the .jks in his Drive.
set -e
export JAVA_HOME=/tmp/jdk/jdk-17.0.21.1+2 PATH=/tmp/jdk/jdk-17.0.21.1+2/bin:$PATH
BT=/tmp/sdk/android-14; AJ=/tmp/sdk/android-34/android.jar; B=/tmp/build/meed
cd $B
rm -rf apkassets out gen classes dex; mkdir -p apkassets out gen classes dex
cp /tmp/game/index.html /tmp/game/*.png /tmp/game/*.jpg /tmp/game/*.mp3 /tmp/game/cairo.ttf apkassets/
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $AJ -A apkassets --manifest AndroidManifest.xml --java gen out/res.zip \
  --min-sdk-version 26 --target-sdk-version 34
javac -encoding UTF-8 -source 8 -target 8 -nowarn -cp $AJ -d classes $(find src gen -name '*.java')
$BT/d8 --min-api 26 --lib $AJ --output dex $(find classes -name '*.class')
cp out/base.apk out/app.apk && (cd dex && zip -q ../out/app.apk classes*.dex)
$BT/zipalign -f 4 out/app.apk out/aligned.apk
KPW="$(cat /tmp/kpw.txt)"
$BT/apksigner sign --ks /tmp/build/keys/meedforzpeed.jks --ks-key-alias meed \
  --ks-pass env:KPW --key-pass env:KPW --out /tmp/build/MeedForZpeed-1.0.14.apk out/aligned.apk
$BT/apksigner verify --print-certs /tmp/build/MeedForZpeed-1.0.14.apk | head -3
