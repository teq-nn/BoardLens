#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
jdk=${JAVA_HOME:-$HOME/sdks/jdk17}
api=${ANDROID_HOME:-$HOME/sdks/android-sdk}/platforms/android-36/android.jar
mkdir -p build/index-test
"$jdk/bin/javac" -cp "$api" -d build/index-test src/main/java/app/boardlens/{Design,SheetIndex,PinLabel}.java tests/{SheetIndexTest,PinLabelTest}.java
"$jdk/bin/java" -cp "build/index-test:$api" app.boardlens.PinLabelTest
"$jdk/bin/java" -Xmx96m -cp "build/index-test:$api" app.boardlens.SheetIndexTest "$@"
