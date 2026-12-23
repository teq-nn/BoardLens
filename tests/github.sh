#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
jdk=${JAVA_HOME:-$HOME/sdks/jdk17}
jars=("$HOME"/.gradle/caches/modules-2/files-2.1/org.json/json/*/*/json-*.jar)
json=${JSON_JAR:-${jars[0]}}
mkdir -p build/github-test
"$jdk/bin/javac" -cp "$json" -d build/github-test src/main/java/app/boardlens/GitHub.java tests/GitHubTest.java
"$jdk/bin/java" -cp "build/github-test:$json" app.boardlens.GitHubTest
