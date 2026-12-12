#!/bin/bash
# Builds Draconic Evolution, Brandon's Core and CodeChicken Lib from the pins in ci/forks.properties (#461) and copies
# the three jars into a libs folder. Usage: bash ci/build-forks.sh <work dir> <libs dir>
# Needs Git, Python 3.8+ and a JDK 25. The jars stay on this machine: never commit or upload them.
# SKIP_SHA256=1 skips the jar checksum check (for bumping a pin, see the header of ci/forks.properties).
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
work="$(mkdir -p "$1" && cd "$1" && pwd)"
libs="$(mkdir -p "$2" && cd "$2" && pwd)"
# shellcheck source=forks.properties
. "$here/forks.properties"

checkout() { # <dir> <repo> <commit>: the exact commit, nothing else
    if [ "$(git -C "$1" rev-parse HEAD 2>/dev/null)" != "$3" ]; then
        rm -rf "$1"; git init -q "$1"
        git -C "$1" fetch -q --depth=1 "$2" "$3"
        git -C "$1" checkout -q --detach FETCH_HEAD
    fi
    test "$(git -C "$1" rev-parse HEAD)" = "$3"
    test -z "$(git -C "$1" status --porcelain --untracked-files=no)"
}
checkout "$work/Draconic-Evolution" "$de_repo" "$de_commit"
checkout "$work/CodeChickenLib" "$ccl_repo" "$ccl_commit"
checkout "$work/BrandonsCore" "$bc_repo" "$bc_commit"   # its build reads ../CodeChickenLib/build/libs

# Draconic Evolution's bootstrap: a checksum-verified local mirror of the NeoForge files all three builds use.
export DE_BUILD_ROOT="$work/de-stage"
python3 -I -c '
import importlib.util, sys
spec = importlib.util.spec_from_file_location("build_port", sys.argv[1])
module = importlib.util.module_from_spec(spec); spec.loader.exec_module(module); module.prepare_maven()
' "$work/Draconic-Evolution/gradle/build-port.py"
init="$work/Draconic-Evolution/gradle/neoforge-mirror.gradle"
gradle() { (cd "$1" && shift && bash ./gradlew --no-daemon --init-script "$init" "$@"); }

gradle "$work/CodeChickenLib" jar
gradle "$work/BrandonsCore" jar
mkdir -p "$DE_BUILD_ROOT/deps"
cp "$work/CodeChickenLib/build/libs/$ccl_jar" "$work/BrandonsCore/build/libs/$bc_jar" "$DE_BUILD_ROOT/deps/"
gradle "$work/Draconic-Evolution" --project-cache-dir "$DE_BUILD_ROOT/Draconic-Evolution/project-cache" jar

status=0
for jar in "$DE_BUILD_ROOT/Draconic-Evolution/build/libs/$de_jar:$de_sha256" \
           "$DE_BUILD_ROOT/deps/$bc_jar:$bc_sha256" "$DE_BUILD_ROOT/deps/$ccl_jar:$ccl_sha256"; do
    file="${jar%:*}" want="${jar##*:}"
    got="$(sha256sum "$file" | cut -d' ' -f1)"
    echo "$got  $(basename "$file")"
    if [ "${SKIP_SHA256:-0}" != 1 ] && [ "$got" != "$want" ]; then
        echo "::error::$(basename "$file") SHA-256 $got, ci/forks.properties says $want"; status=1
    fi
    cp "$file" "$libs/"
done
exit $status
