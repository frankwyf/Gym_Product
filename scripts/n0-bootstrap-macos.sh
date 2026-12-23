#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
[[ "$(uname -s)" == Darwin && "$(uname -m)" == arm64 && "$root" == /Volumes/*/* ]] ||
  { echo "This bootstrap requires an Apple Silicon external volume" >&2; exit 1; }
volume="/Volumes/$(printf '%s' "$root" | cut -d/ -f3)"
[[ "$(diskutil info -plist "$volume" | plutil -extract Internal raw -o - -)" == false ]] ||
  { echo "External physical volume required" >&2; exit 1; }
export HOME="$root/.dev/cache/home" TMPDIR="$root/.dev/cache/tmp"
mkdir -p "$HOME" "$TMPDIR" "$root/.dev/cache/downloads" "$root/.dev/toolchain" "$root/.dev/reports"
cd "$root/.dev/cache/downloads"
fetch() {
  local name="$1" url="$2" digest="$3"
  if [[ ! -f "$name" ]]; then curl -fL --retry 2 "$url" -o "$name.part"; mv "$name.part" "$name"; fi
  printf '%s  %s\n' "$digest" "$name" | shasum -a 256 -c -
}
fetch mysql.tar.gz https://cdn.mysql.com/Downloads/MySQL-8.4/mysql-8.4.13.1-macos15-arm64.tar.gz 037e10356421005ad693e62dba823912861f5949facfe7aeca56626d29e01b89
fetch redis.tar.gz https://download.redis.io/releases/redis-8.12.2.tar.gz 4e8d8d5d9922eff2357a1c091bf1dc88438c3cded5dd1a826b38d0a8dd667c00
if [[ ! -x "$root/.dev/toolchain/mysql/bin/mysqld" ]]; then
  [[ ! -e "$root/.dev/toolchain/mysql" ]] || { echo "Inspect existing MySQL toolchain" >&2; exit 1; }
  mkdir "$root/.dev/toolchain/mysql"
  tar -xzf mysql.tar.gz --strip-components=1 -C "$root/.dev/toolchain/mysql"
fi
if [[ ! -x "$root/.dev/toolchain/redis/src/redis-server" ]]; then
  [[ ! -e "$root/.dev/toolchain/redis" ]] || { echo "Inspect existing Redis toolchain" >&2; exit 1; }
  mkdir "$root/.dev/toolchain/redis"
  tar -xzf redis.tar.gz --strip-components=1 -C "$root/.dev/toolchain/redis"
  make -C "$root/.dev/toolchain/redis" -j4 MALLOC=libc BUILD_TLS=no redis-server redis-cli \
    > "$root/.dev/reports/n0-redis-build.log" 2>&1
fi
"$root/.dev/toolchain/mysql/bin/mysqld" --version
"$root/.dev/toolchain/redis/src/redis-server" --version
