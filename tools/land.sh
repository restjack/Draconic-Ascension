#!/usr/bin/env bash
# Lands one job branch on main and prints ONE line:
#   OK main=<hash> unit=N game=M
#   FAIL <step>: <first error lines>
# Full output goes to a log file, never to stdout.
#
# Usage (from the job's worktree, on its branch):
#   tools/land.sh <issue> [comment-file]
# With a comment file, the issue gets that comment and is closed after main is pushed.
#
# Steps: checks (author, no Co-Authored-By line, no jars/zips/libs/site, optional private-word guard), merge
# origin/main in, quiet build + runGameTestServer + testCounts, push the branch, merge it into main (rebuilding if
# main moved meanwhile), push main, then comment and close the issue.
#
# Settings come from the environment, so machine paths stay out of the repo:
#   DA_LAND_LOG_DIR  log folder (default build/land)
#   DA_LAND_GUARD    file of extended regexes for words that must not reach the public repo (optional)
#   DA_LAND_RETRY    regex of known flaky GameTest names: one rerun when only those fail (optional)
#   DA_GIT_NAME, DA_GIT_EMAIL  committer (default restjack, restjack@users.noreply.github.com)
#   DA_GRADLE_ARGS   extra Gradle flags (default --no-daemon --offline)
set -uo pipefail

issue="${1:?usage: tools/land.sh <issue> [comment-file]}"
comment="${2:-}"
name="${DA_GIT_NAME:-restjack}"
email="${DA_GIT_EMAIL:-restjack@users.noreply.github.com}"
gargs="${DA_GRADLE_ARGS:---no-daemon --offline}"
top="$(git rev-parse --show-toplevel)" || { echo "FAIL setup: not in a git worktree"; exit 1; }
cd "$top"
logdir="${DA_LAND_LOG_DIR:-$top/build/land}"
mkdir -p "$logdir"
log="$logdir/land-$issue.log"
: > "$log"
branch="$(git branch --show-current)"
G=(git -c "user.name=$name" -c "user.email=$email")

fail() { # step, then lines to show
  local step="$1"; shift
  local msg; msg="$(printf '%s' "$*" | grep -v '^\s*$' | head -3 | tr '\n' ' ' | cut -c1-300)"
  echo "FAIL $step: ${msg:-see $log}"
  echo "FAIL $step (log: $log)" >> "$log"
  exit 1
}
run() { echo "+ $*" >> "$log"; "$@" >> "$log" 2>&1; }
errors() { grep -E 'FAILED|[Ff]ailed|error:|Exception|^> ' "$1" | grep -v 'BUILD SUCCESSFUL' | head -3; }

[ -n "$branch" ] && [ "$branch" != main ] || fail setup "run it on a job branch, not main"
[ -z "$comment" ] || [ -f "$comment" ] || fail setup "comment file $comment not found"
run git fetch -q origin || fail fetch "git fetch failed"

# 1. Checks
bad_auth="$(git log origin/main..HEAD --format='%an <%ae>' | grep -vxF "$name <$email>" | sort -u)"
[ -z "$bad_auth" ] || fail checks "other author: $bad_auth"
git log origin/main..HEAD --format=%B | grep -qi 'co-authored-by' && fail checks "a commit has a Co-Authored-By line"
bad_files="$(git diff --name-only origin/main...HEAD | grep -E '\.(jar|zip)$|^libs(/|$)|^site/')"
[ -z "$bad_files" ] || fail checks "files not allowed here: $bad_files"
if [ -n "${DA_LAND_GUARD:-}" ] && [ -f "$DA_LAND_GUARD" ]; then
  hit="$(git diff origin/main...HEAD | grep '^+' | grep -iEf "$DA_LAND_GUARD" | head -2)"
  [ -z "$hit" ] || fail guard "$hit"
fi
crlf=""
# Text files only: binary files (numstat "-") such as PNGs can hold CR bytes by chance.
for f in $(git diff --numstat --diff-filter=M origin/main...HEAD | awk '$1 != "-" {print $3}'); do
  if git show "origin/main:$f" 2>/dev/null | grep -q $'\r'; then
    n="$(git show "HEAD:$f" | grep -c $'\r$')"; t="$(git show "HEAD:$f" | wc -l)"
    [ "$n" -ge "$t" ] || crlf="$crlf $f"
  fi
done
[ -z "$crlf" ] || fail crlf "CRLF lost in:$crlf"

# 2. Merge main in
if ! git merge-base --is-ancestor origin/main HEAD; then
  if ! run "${G[@]}" merge --no-ff --no-edit -m "Merge origin/main into $branch" origin/main; then
    u="$(git diff --name-only --diff-filter=U | tr '\n' ' ')"
    run git merge --abort
    fail conflict "$u"
  fi
fi

# 3. Build and test (quiet)
gradle_test() { # $1 = log file
  bash ./gradlew $gargs --quiet build runGameTestServer > "$1" 2>&1
}
blog="$logdir/build-$issue.log"
if ! gradle_test "$blog"; then
  cat "$blog" >> "$log"
  failed="$(grep -A40 'required tests failed' "$blog" | grep -E '^\s+- ' | sed 's/^\s*- //')"
  if [ -n "${DA_LAND_RETRY:-}" ] && [ -n "$failed" ] && ! printf '%s\n' "$failed" | grep -vqE "$DA_LAND_RETRY"; then
    echo "+ rerun: only known flaky tests failed" >> "$log"
    gradle_test "$blog" || { cat "$blog" >> "$log"; fail build "$(errors "$blog")"; }
  else
    fail build "$(errors "$blog")"
  fi
fi
cat "$blog" >> "$log"
counts="$(bash ./gradlew $gargs testCounts 2>>"$log" | grep -E 'tests:' | tail -1)"
echo "$counts" >> "$log"
unit="$(sed -nE 's/.*Unit tests: ([0-9]+) run, ([0-9]+) failed.*/\1 \2/p' <<<"$counts")"
game="$(sed -nE 's/.*GameTests: ([0-9]+) run, ([0-9]+) failed.*/\1 \2/p' <<<"$counts")"
[ -n "$unit" ] && [ -n "$game" ] || fail counts "no testCounts line"
[ "${unit#* }" = 0 ] && [ "${game#* }" = 0 ] || fail tests "$counts"

# 4. Push the branch, merge into main
run git push -q -u origin "$branch" || fail push "branch push failed"
run git fetch -q origin
mw="$(mktemp -d "${TMPDIR:-/tmp}/da-land-$issue.XXXX")"; rmdir "$mw"
cleanup() { git worktree remove --force "$mw" >/dev/null 2>&1; }
trap cleanup EXIT
run git worktree add -q --detach "$mw" origin/main || fail merge "worktree add failed"
run "${G[@]}" -C "$mw" merge -q --no-ff "origin/$branch" -m "Merge branch '$branch'" || fail merge "merge into main failed"
if [ "$(git merge-base HEAD origin/main)" != "$(git rev-parse origin/main)" ]; then
  echo "+ main moved: rebuilding the merged tree" >> "$log"
  [ -e "$top/libs" ] && ln -s "$(readlink -f "$top/libs")" "$mw/libs"
  (cd "$mw" && bash ./gradlew $gargs --quiet build runGameTestServer) > "$logdir/merged-$issue.log" 2>&1 \
    || { cat "$logdir/merged-$issue.log" >> "$log"; fail merged-build "$(errors "$logdir/merged-$issue.log")"; }
  rm -f "$mw/libs"
fi
run git -C "$mw" push -q origin HEAD:main || fail push "main push failed (main moved? rerun)"
main="$(git -C "$mw" rev-parse --short HEAD)"

# 5. Issue
if [ -n "$comment" ]; then
  run gh issue comment "$issue" -F "$comment" || fail issue "comment failed (main=$main is pushed)"
  run gh issue close "$issue" || fail issue "close failed (main=$main is pushed)"
fi
echo "OK main=$main unit=${unit% *} game=${game% *}"
