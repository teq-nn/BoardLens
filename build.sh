#!/bin/bash
set -eu
cd "$(dirname "$0")"
export JAVA_HOME=${JAVA_HOME:-$HOME/sdks/jdk17}
export ANDROID_HOME=${ANDROID_HOME:-$HOME/sdks/android-sdk}
gradle=( "$HOME"/.gradle/wrapper/dists/gradle-8.14-all/*/gradle-8.14/bin/gradle )
"${GRADLE:-${gradle[0]}}" -Pandroid.aapt2FromMavenOverride="$ANDROID_HOME/build-tools/35.0.0/aapt2" --offline --max-workers=2 assembleDebug
cp build/outputs/apk/debug/*debug.apk BoardLens.apk
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify BoardLens.apk
