#!/usr/bin/env bash
# Pre-commit validation for my-music-library. All stages must pass before a commit.
set -euo pipefail
cd "$(dirname "$0")/.."

echo "==> Android unit tests (./gradlew :app:testDebugUnitTest)"
if [ -z "${JAVA_HOME:-}" ]; then
  for cand in "$HOME/.jdks/ms-21.0.12.1" /usr/lib/jvm/*; do
    [ -x "$cand/bin/java" ] && export JAVA_HOME="$cand" && break
  done
fi
./gradlew --no-daemon :app:testDebugUnitTest

echo "==> pre-commit OK"
