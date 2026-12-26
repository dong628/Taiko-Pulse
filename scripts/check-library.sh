#!/usr/bin/env bash
set -eo pipefail
root="$(realpath "${1:?请指定曲库目录}")"
cd "$(dirname "$0")/.."
source ./env.sh
./gradlew --offline -q :app:compileDebugKotlin
stdlib=$(find "$GRADLE_USER_HOME/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib" -name 'kotlin-stdlib-2.1.21.jar' -print -quit)
java -cp "app/build/tmp/kotlin-classes/debug:$stdlib" scripts/LibraryCheck.java "$root"
