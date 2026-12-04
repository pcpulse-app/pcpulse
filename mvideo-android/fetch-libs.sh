#!/bin/bash
# Downloads the exact jars the build needs into libs/, then strips module-info so d8 accepts them.
set -e
cd ~/build/mvideo
mkdir -p libs libs_clean
NANO=e9d656ddb49a412a5a0a5d5ef20ca7ef09549996
get() { [ -f "libs/$2" ] || curl -s -o "libs/$2" "$1"; }
get "https://jitpack.io/com/github/TeamNewPipe/NewPipeExtractor/v0.27.1/NewPipeExtractor-v0.27.1.jar" NewPipeExtractor.jar
get "https://jitpack.io/com/github/TeamNewPipe/nanojson/$NANO/nanojson-$NANO.jar" nanojson.jar
get "https://repo1.maven.org/maven2/org/jsoup/jsoup/1.24.1/jsoup-1.24.1.jar" jsoup.jar
get "https://repo1.maven.org/maven2/com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2.jar" jsr305.jar
get "https://repo1.maven.org/maven2/com/google/protobuf/protobuf-javalite/4.36.2/protobuf-javalite-4.36.2.jar" protobuf.jar
# rhino 1.8.1 breaks d8; 1.7.15 is the newest one it digests, and the extractor works with it
get "https://repo1.maven.org/maven2/org/mozilla/rhino/1.7.15/rhino-1.7.15.jar" rhino.jar
for j in libs/*.jar; do
  b=$(basename "$j"); d=/tmp/jx/$b
  rm -rf "$d"; mkdir -p "$d"; (cd "$d" && unzip -qq -o "$j")
  rm -rf "$d/META-INF/versions"; find "$d" -name module-info.class -delete
  (cd "$d" && zip -qq -r "$HOME/build/mvideo/libs_clean/$b" .)
done
echo "libs ready"
