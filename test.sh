#!/usr/bin/env bash
# JVM unit tests for the pure-logic core (no Android runtime needed).
set -euo pipefail
cd "$(dirname "$0")"
if [ -x "$HOME/workspace/android-toolchain/jdk/bin/java" ]; then
  export JAVA_HOME="$HOME/workspace/android-toolchain/jdk"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
rm -rf build/test-classes
mkdir -p build/test-classes
javac -encoding UTF-8 -cp app/src/main/java -d build/test-classes \
  app/src/main/java/com/defha/waffirha/core/*.java \
  app/src/test/java/LogicTest.java
java -cp build/test-classes LogicTest
