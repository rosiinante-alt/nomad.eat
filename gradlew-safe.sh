#!/bin/zsh
# Runs a Gradle task in this project.
#
# The Gradle caches in ~/.gradle may be pruned by hand (the disk was full),
# and the running daemon still remembers the files that are gone. The build
# then fails with "Number of loaded files in snapshots differs". Stopping the
# daemon and clearing the project snapshot makes the build start from a clean
# slate instead.
set -e
cd "$(dirname "$0")"
if [ -z "$JAVA_HOME" ] && [ -d "/Applications/Android Studio.app/Contents/jbr/Contents/Home" ]; then
    export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
fi
./gradlew --stop >/dev/null 2>&1 || true
rm -rf .gradle/9.6.0
# The Kotlin incremental snapshots live in the build directory, not in .gradle,
# and they still name artifact-transform entries the pruned cache no longer has.
# Clear them too, or the mismatch comes straight back.
find . -maxdepth 3 -type d -path '*/build/kotlin' -exec rm -rf {} + 2>/dev/null || true
# The stale snapshot also lives in the artifact-transform cache, so the
# build cache has to stay off for this run or the mismatch comes back.
./gradlew --no-build-cache "$@"
