export JAVA_HOME=/tmp/jdk/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
set -e
SDK=/tmp/sdk
BT=$SDK/buildtools/android-13
PLAT=$SDK/platform/android-13/android.jar
P=/tmp/proj
rm -rf $P/out && mkdir -p $P/out/compiled $P/out/classes $P/out/dex $P/gen
$BT/aapt2 compile --dir $P/res -o $P/out/compiled/res.zip
$BT/aapt2 link -o $P/out/base.apk \
  -I $PLAT \
  --manifest $P/AndroidManifest.xml \
  --java $P/gen \
  --min-sdk-version 23 --target-sdk-version 33 \
  --version-code 2 --version-name 1.0.1 \
  --auto-add-overlay \
  $P/out/compiled/res.zip
/tmp/jdk/jdk-17.0.21.1+2/bin/javac -encoding UTF-8 -source 1.8 -target 1.8 -nowarn -bootclasspath $PLAT -d $P/out/classes \
  $(find $P/src $P/gen -name '*.java')
$BT/d8 --lib $PLAT --min-api 23 --output $P/out/dex $(find $P/out/classes -name '*.class')
cd $P/out && cp base.apk unaligned.apk && cd $P/out/dex && zip -q ../unaligned.apk classes.dex
cd $P/out && $BT/zipalign -f 4 unaligned.apk aligned.apk
if [ ! -f $P/mread.jks ]; then
  keytool -genkeypair -keystore $P/mread.jks -alias mread -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KS_PASS" -keypass "$KS_PASS" -dname "CN=M Read, O=MD Design, C=EG" >/dev/null 2>&1
fi
$BT/apksigner sign --ks $P/mread.jks --ks-key-alias mread --ks-pass pass:"$KS_PASS" --key-pass pass:"$KS_PASS" \
  --out $P/out/MRead-v1.0.1.apk aligned.apk
$BT/apksigner verify --print-certs $P/out/MRead-v1.0.1.apk | head -5
ls -lh $P/out/MRead-v1.0.1.apk
