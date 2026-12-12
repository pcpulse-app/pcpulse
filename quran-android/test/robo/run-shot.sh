#!/bin/bash
set -e
export JAVA_HOME=$HOME/build/jdk17; export PATH=$JAVA_HOME/bin:$PATH
cd $HOME/build/quran
AJ=$HOME/build/android-34/android.jar
LIBS=$HOME/build/quran/robo/libs
CFG=/tmp/quran-cfg
mkdir -p $CFG/com/android/tools
cp test/robo/test_config.properties $CFG/com/android/tools/test_config.properties
rm -rf /tmp/quran-app /tmp/shots && mkdir -p /tmp/quran-app
[ -f gen/com/mdibrahim/quran/R.java ] || { mkdir -p out gen; $HOME/build/android-14/aapt2 compile --dir res -o out/res.zip; \
  $HOME/build/android-14/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --java gen out/res.zip -A assets --min-sdk-version 26 --target-sdk-version 34; }
javac -encoding UTF-8 -nowarn -cp "$AJ" -d /tmp/quran-app $(find src gen -name '*.java')
CP="$CFG:$LIBS/junit-4.13.2.jar:$LIBS/hamcrest-core-1.3.jar:$(ls $LIBS/*.jar | tr '\n' ':')$AJ:/tmp/quran-app"
javac -encoding UTF-8 -nowarn -cp "$CP" -d /tmp/quran-app test/robo/Shot.java
java -Xmx1200m -cp "$CP" org.junit.runner.JUnitCore com.mdibrahim.quran.Shot
