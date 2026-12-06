#!/bin/bash
# Cold start on a real Android runtime: the actual framework jars with this app's compiled
# resources, inflating the real layout and driving the first taps.
#   ./test/robo/run.sh
# The first run downloads about 190 MB of Robolectric + Android framework jars into
# ~/build/mcraft/robo/libs (once).
set -e
export JAVA_HOME=${JAVA_HOME:-$HOME/build/jdk17}
export PATH=$JAVA_HOME/bin:$PATH
cd "$(dirname "$0")/../.."
AJ=$HOME/build/sdk/platforms/android-34/android.jar
LIBS=$HOME/build/mblocker/robo/libs
mkdir -p "$LIBS"
if [ ! -f "$LIBS/robolectric-4.14.1.jar" ]; then
  python3 test/robo/fetch-robolectric-deps.py
  for a in monitor core; do
    curl -sL -o "$LIBS/$a.aar" "https://dl.google.com/dl/android/maven2/androidx/test/$a/1.6.1/$a-1.6.1.aar"
    (cd "$LIBS" && mkdir -p "x-$a" && cd "x-$a" && unzip -o -q "../$a.aar" classes.jar && cp classes.jar "../$a-classes.jar")
  done
fi
[ -f gen/com/mdibrahim/mcraft/R.java ] || ./build.sh >/dev/null
[ -f out/base.apk ] || { mkdir -p out gen; $HOME/build/sdk/build-tools/34.0.0/aapt2 compile --dir res -o out/res.zip; \
  $HOME/build/sdk/build-tools/34.0.0/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --java gen out/res.zip \
  -A assets --min-sdk-version 26 --target-sdk-version 34; }
mkdir -p /tmp/mcraft-cfg/com/android/tools
sed -e "s#/absolute/path/to/out/base.apk#$PWD/out/base.apk#" \
    -e "s#/absolute/path/to/AndroidManifest.xml#$PWD/AndroidManifest.xml#" \
    -e "s#/absolute/path/to/assets#$PWD/assets#" \
    test/robo/test_config.properties > /tmp/mcraft-cfg/com/android/tools/test_config.properties
rm -rf /tmp/mcraft-robo && mkdir -p /tmp/mcraft-robo
javac -encoding UTF-8 -nowarn -cp "$AJ" -d /tmp/mcraft-robo $(find src gen -name '*.java')
CP="/tmp/mcraft-cfg:$LIBS/junit-4.13.2.jar:$LIBS/hamcrest-core-1.3.jar:$(ls $LIBS/*.jar | tr '\n' ':')$AJ:/tmp/mcraft-robo"
javac -encoding UTF-8 -nowarn -cp "$CP" -d /tmp/mcraft-robo test/robo/ColdStartTest.java test/robo/ShotsTest.java
java -Xmx800m -cp "$CP" org.junit.runner.JUnitCore com.mdibrahim.mcraft.ColdStartTest com.mdibrahim.mcraft.ShotsTest
