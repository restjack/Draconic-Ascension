#!/bin/bash
# Downloads the other mods' jars listed in ci/mods.txt into a libs folder and checks each SHA-256 (#461).
# Usage: bash ci/fetch-mods.sh <libs dir>. Files already there with the right checksum are kept.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
libs="$(mkdir -p "$1" && cd "$1" && pwd)"
while read -r sum name url; do
    case "$sum" in ''|'#'*) continue ;; esac
    target="$libs/$name"
    if [ -f "$target" ] && [ "$(sha256sum "$target" | cut -d' ' -f1)" = "$sum" ]; then continue; fi
    curl -fsSL --retry 3 -A "draconic-ascension-ci" -o "$target.part" "$url"
    got="$(sha256sum "$target.part" | cut -d' ' -f1)"
    if [ "$got" != "$sum" ]; then
        rm -f "$target.part"; echo "::error::$name SHA-256 $got, ci/mods.txt says $sum"; exit 1
    fi
    mv "$target.part" "$target"; echo "$sum  $name"
done < "$here/mods.txt"
