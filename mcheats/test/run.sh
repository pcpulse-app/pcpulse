#!/bin/bash
# Opens every game in the real MainActivity on the JVM (no device needed) and checks the
# table it builds. Fails loudly if any game throws. Also runs a deliberately broken
# cheats.json through the loader to prove bad data cannot crash the app.
set -e
export JAVA_HOME=~/build/jdk17 PATH=~/build/jdk17/bin:$PATH
cd "$(dirname "$0")/.."
BT=~/build/sdk/build-tools/34.0.0
AJ=~/build/sdk/platforms/android-34/android.jar
if [ ! -f gen/com/mdibrahim/mcheats/R.java ]; then
  mkdir -p gen out
  $BT/aapt2 compile --dir res -o out/res.zip
  $BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --java gen out/res.zip \
      -A assets --min-sdk-version 26 --target-sdk-version 34
fi
rm -rf /tmp/mcheats-test && mkdir -p /tmp/mcheats-test
javac -encoding UTF-8 -d /tmp/mcheats-test $(find test/stubs -name '*.java') \
    gen/com/mdibrahim/mcheats/R.java src/com/mdibrahim/mcheats/MainActivity.java test/Harness.java
echo "--- all games, real cheats.json"
java -Dmcheats.assets="$PWD/assets" -cp /tmp/mcheats-test com.mdibrahim.mcheats.Harness
echo "--- broken cheats.json"
java -Dmcheats.assets="$PWD/test/baddata" -cp /tmp/mcheats-test com.mdibrahim.mcheats.Harness
