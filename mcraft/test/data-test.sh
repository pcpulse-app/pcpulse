#!/bin/bash
# The data file on a plain JVM: counts, grid shape, ingredient keys, search, version.
set -e
export JAVA_HOME=${JAVA_HOME:-$HOME/build/jdk17}
export PATH=$JAVA_HOME/bin:$PATH
cd "$(dirname "$0")/.."
rm -rf /tmp/mcraft-data && mkdir -p /tmp/mcraft-data
javac -encoding UTF-8 -nowarn -d /tmp/mcraft-data \
    src/com/mdibrahim/mcraft/Json.java src/com/mdibrahim/mcraft/Data.java test/DataTest.java
java -cp /tmp/mcraft-data DataTest
