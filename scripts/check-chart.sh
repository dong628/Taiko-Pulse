#!/usr/bin/env bash
set -eo pipefail
source ./env.sh
./gradlew -q :app:compileDebugKotlin
stdlib=$(find "$GRADLE_USER_HOME/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib" -name 'kotlin-stdlib-2.1.21.jar' -print -quit)
java -cp "app/build/tmp/kotlin-classes/debug:$stdlib" scripts/TaikoCheck.java "$1"
