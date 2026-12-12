#!/bin/bash
set -e
export JAVA_HOME=$HOME/build/jdk17; export PATH=$JAVA_HOME/bin:$PATH
cd "$(dirname "$0")/../.."
AJ=$HOME/build/android-34/android.jar
LIBS=$HOME/build/libs
CFG=/tmp/mnotes-cfg
mkdir -p $CFG/com/android/tools
cp test/robo/test_config.properties $CFG/com/android/tools/test_config.properties
rm -rf /tmp/mnotes-app /tmp/shots && mkdir -p /tmp/mnotes-app /tmp/shots
[ -f gen/com/mdibrahim/mnotes/R.java ] || { mkdir -p out gen; $HOME/build/android-14/aapt2 compile --dir res -o out/res.zip; \
  $HOME/build/android-14/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --java gen out/res.zip --min-sdk-version 26 --target-sdk-version 34; }
javac -encoding UTF-8 -nowarn -cp "$AJ" -d /tmp/mnotes-app $(find src gen -name '*.java') 2>&1 | grep -v 'warning:\|^Note:' || true
CP="$CFG:$LIBS/junit-4.13.2.jar:$LIBS/hamcrest-core-1.3.jar:$(ls $LIBS/*.jar | tr '\n' ':')$AJ:/tmp/mnotes-app"
javac -encoding UTF-8 -nowarn -cp "$CP" -d /tmp/mnotes-app $(find test/robo -name '*.java') 2>&1 | grep -v 'warning:\|^Note:' || true
java -Xmx1500m -cp "$CP" org.junit.runner.JUnitCore com.mdibrahim.mnotes.Shots
