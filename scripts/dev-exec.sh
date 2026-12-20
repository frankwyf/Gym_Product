#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
dev="$root/.dev"
node="$dev/toolchain/node-v22.24.0-darwin-arm64"
java="$dev/toolchain/jdk/Contents/Home"

if [[ ! -x "$node/bin/node" || ! -x "$java/bin/java" ]]; then
  echo "Missing project toolchain. See docs/upgrade/local-audit.md." >&2
  exit 1
fi

mkdir -p "$dev/cache/npm" "$dev/cache/maven" "$dev/cache/tmp" "$dev/cache/gradle" "$dev/cache/expo"
export JAVA_HOME="$java"
export PATH="$node/bin:$JAVA_HOME/bin:$PATH"
export npm_config_cache="$dev/cache/npm"
export npm_config_prefix="$dev/toolchain/npm-global"
export TMPDIR="$dev/cache/tmp"
export GRADLE_USER_HOME="$dev/cache/gradle"
export __UNSAFE_EXPO_HOME_DIRECTORY="$dev/cache/expo"
export EXPO_NO_TELEMETRY=1
export PLAYWRIGHT_BROWSERS_PATH="$dev/cache/playwright"
export XDG_CACHE_HOME="$dev/cache/xdg"
export MAVEN_OPTS="${MAVEN_OPTS:-} -Dmaven.repo.local=$dev/cache/maven -Djava.io.tmpdir=$TMPDIR"

if [[ $# -eq 0 ]]; then
  echo "Usage: bash scripts/dev-exec.sh <command> [arguments...]" >&2
  exit 2
fi

if [[ "$1" == "mvn" ]]; then
  shift
  exec bash "$root/.tools/apache-maven-3.9.9/bin/mvn" "$@"
fi
exec "$@"
