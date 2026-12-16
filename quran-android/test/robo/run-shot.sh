#!/bin/bash
set -e
export JAVA_HOME=$HOME/build/jdk17; export PATH=$JAVA_HOME/bin:$PATH
cd $HOME/build/quran
AJ=$HOME/build/android-34/android.jar
BT=$HOME/build/android-14
LIBS=$HOME/build/quran/robo/libs
CFG=/tmp/quran-cfg
mkdir -p $CFG/com/android/tools
sed -e "s#out/base.apk#$PWD/out/base.apk#" -e "s#^manifest=.*#manifest=$PWD/AndroidManifest.xml#" \
    -e "s#^assets=.*#assets=$PWD/assets#" test/robo/test_config.properties > $CFG/com/android/tools/test_config.properties
rm -rf /tmp/quran-app /tmp/shots && mkdir -p /tmp/quran-app
[ -f gen/com/mdibrahim/quran/R.java ] || { mkdir -p out gen; $BT/aapt2 compile --dir res -o out/res.zip; \
  $BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --java gen out/res.zip -A assets --min-sdk-version 26 --target-sdk-version 34; }
javac -encoding UTF-8 -nowarn -cp "$AJ" -d /tmp/quran-app $(ls *.java) $(find gen -name '*.java')
CP="$CFG:$LIBS/junit-4.13.2.jar:$(ls $LIBS/*.jar | tr '\n' ':')$AJ:/tmp/quran-app"
javac -encoding UTF-8 -nowarn -cp "$CP" -d /tmp/quran-app test/robo/Shot.java
java -Xmx1400m -cp "$CP" org.junit.runner.JUnitCore com.mdibrahim.quran.Shot
