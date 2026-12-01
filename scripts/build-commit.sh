#!/usr/bin/env bash
# Finds the commit a build came from, from its build number (Android's versionCode, or
# CFBundleVersion on iOS and the Mac App Store), the reverse of scripts/build-number.sh.
#   scripts/build-commit.sh 29920211             # the commit(s) build 29920211 was made from
#   scripts/build-commit.sh 29920211 29921034    # several at once
#
# A build number is the minutes since 1970-01-01 UTC at its commit's committer time, so it
# matches every commit made in that minute (usually just one). Builds made with BUILD_NUMBER
# set match no commit; then the newest commit before that minute is shown, as the likely one.
set -euo pipefail
cd "$(dirname "$0")/.."

[ $# -ge 1 ] || { sed -n '4,5p' "$0" | sed 's/^# \{0,1\}//' >&2; exit 2; }

for build in "$@"; do
    [[ "$build" =~ ^[0-9]+$ ]] || { echo "Not a build number: $build" >&2; exit 2; }
    from=$((build * 60))
    when=$(date -u -r "$from" '+%Y-%m-%d %H:%M UTC' 2>/dev/null || date -u -d "@$from" '+%Y-%m-%d %H:%M UTC')
    echo "Build $build ($when):"
    # Every branch and tag, so a build from a branch that's gone from main still turns up.
    found=$(git log --all --format='%ct %h%x09%ci%x09%s%x09%D' |
        awk -v b="$build" '{ if (int($1 / 60) == b) { sub(/^[0-9]+ /, ""); print } }')
    if [ -n "$found" ]; then
        printf '%s\n' "$found" | awk -F'\t' '{ printf "  %s  %s  %s%s\n", $1, $2, $3, ($4 == "" ? "" : "  (" $4 ")") }'
    else
        echo "  no commit from that minute (built with BUILD_NUMBER?); the newest before it:"
        git log --all -1 --before="$((from + 59))" --format='  %h  %ci  %s%d' 2>/dev/null ||
            echo "  none"
    fi
done
