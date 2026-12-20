#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
tools="$root/.dev/toolchain"
if [[ "$(uname -s)" != Darwin || "$(uname -m)" != arm64 ]]; then
  echo "This bootstrap targets Apple Silicon macOS." >&2
  exit 1
fi
mkdir -p "$tools" "$root/.dev/cache/tmp"
temporary="$(mktemp -d "$tools/bootstrap.XXXXXX")"
trap 'rm -rf "$temporary"' EXIT

download_verified() {
  local url="$1" checksum="$2" archive="$3"
  curl --fail --location --retry 3 --output "$archive" "$url"
  printf '%s  %s\n' "$checksum" "$archive" | shasum -a 256 -c -
}

if [[ ! -x "$tools/node-v22.24.0-darwin-arm64/bin/node" ]]; then
  download_verified \
    https://nodejs.org/dist/v22.24.0/node-v22.24.0-darwin-arm64.tar.gz \
    3c50870c74752340f1413be9b5005f1b1d71dbbe8e1a890a9425568614a75b5b "$temporary/node.tar.gz"
  tar -xzf "$temporary/node.tar.gz" -C "$temporary"
  mv "$temporary/node-v22.24.0-darwin-arm64" "$tools/"
fi

if [[ ! -x "$tools/jdk/Contents/Home/bin/java" ]]; then
  download_verified \
    https://cdn.azul.com/zulu/bin/zulu17.70.201-ca-jdk17.0.21.1-macosx_aarch64.tar.gz \
    098dbf65069d8e0886aaa7f1fd90adc8d8e41e4b80a1bca8d88e308f3c91f97c "$temporary/jdk.tar.gz"
  mkdir "$temporary/jdk"
  tar -xzf "$temporary/jdk.tar.gz" -C "$temporary/jdk" --strip-components=1
  mv "$temporary/jdk" "$tools/jdk"
fi

echo "Project toolchain ready. Run bash scripts/dev-exec.sh <command>."
