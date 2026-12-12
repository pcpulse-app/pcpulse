#!/bin/bash
# usage: ./test/robo/run-motion.sh <app-source-dir> <label>
set -e
export JAVA_HOME=$HOME/build/jdk17; export PATH=$JAVA_HOME/bin:$PATH
SRC=$1; LABEL=$2
AJ=$HOME/build/android-34/android.jar
LIBS=$HOME/build/quran/robo/libs
CFG=/tmp/quran-cfg
mkdir -p $CFG/com/android/tools
cp $HOME/build/quran/test/robo/test_config.properties $CFG/com/android/tools/test_config.properties
rm -rf /tmp/motion-$LABEL && mkdir -p /tmp/motion-$LABEL
javac -encoding UTF-8 -nowarn -cp "$AJ" -d /tmp/motion-$LABEL $(ls $SRC/*.java)
CP="$CFG:$LIBS/junit-4.13.2.jar:$LIBS/hamcrest-core-1.3.jar:$(ls $LIBS/*.jar | tr '\n' ':')$AJ:/tmp/motion-$LABEL"
javac -encoding UTF-8 -nowarn -cp "$CP" -d /tmp/motion-$LABEL $HOME/build/quran/test/robo/Motion.java
java -Xmx900m -cp "$CP" org.junit.runner.JUnitCore com.mdibrahim.quran.Motion 2>&1 | grep -E "(FLICK|DRAG|SLOW|HOLD|TAP|READER|SPACING|TIME|LINES|SIZES|SWEEP|WORST)|FAILURES|OK \(|Tests run"
