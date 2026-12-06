#!/bin/bash
# Opens the real M Blocker screen on a plain JVM, turns the filter on and off, runs the service
# over a tunnel file holding a real DNS query, and parses the whole bundled list.
set -e
export JAVA_HOME=~/build/jdk17 PATH=~/build/jdk17/bin:$PATH
BT=~/build/sdk/build-tools/34.0.0
AJ=~/build/sdk/platforms/android-34/android.jar
cd "$(dirname "$0")/.."
if [ ! -f gen/com/mdibrahim/mblocker/R.java ]; then
  mkdir -p gen out
  $BT/aapt2 compile --dir res -o out/res.zip
  $BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --java gen out/res.zip \
      -A assets --min-sdk-version 26 --target-sdk-version 34
fi
rm -rf /tmp/mblocker-test && mkdir -p /tmp/mblocker-test /tmp/mblocker-files
javac -encoding UTF-8 -d /tmp/mblocker-test $(find test/stubs -name '*.java') \
    gen/com/mdibrahim/mblocker/R.java \
    src/com/mdibrahim/mblocker/BlockList.java src/com/mdibrahim/mblocker/DnsFilter.java \
    src/com/mdibrahim/mblocker/TunnelPump.java src/com/mdibrahim/mblocker/UpstreamResolver.java src/com/mdibrahim/mblocker/PulseView.java \
    src/com/mdibrahim/mblocker/PowerButton.java src/com/mdibrahim/mblocker/BackgroundView.java \
    src/com/mdibrahim/mblocker/BlockerService.java src/com/mdibrahim/mblocker/MainActivity.java \
    test/Harness.java
java -Dmblocker.assets="$PWD/assets" -Dmblocker.files=/tmp/mblocker-files -Dmblocker.tun=/tmp/mblocker-tun.bin -Dmblocker.layout="$PWD/res/layout/activity_main.xml" \
    -cp /tmp/mblocker-test com.mdibrahim.mblocker.Harness
