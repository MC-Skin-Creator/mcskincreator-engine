#!/usr/bin/env bash
# MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE)
#
# Prints the next version of the library, derived from the conventional-commit
# subjects since the last tag. Prints nothing and exits 0 when no commit earns a
# release, which is how the release workflow decides to stay quiet. The mod's
# script of the same name follows the same rule.
#
#   feat!: / BREAKING CHANGE:  -> minor while below 1.0.0, major above
#   feat:                      -> minor
#   fix: / perf:               -> patch
#   anything else              -> no release
set -euo pipefail

last_tag=$(git tag --list 'v*' --sort=-v:refname | grep -E '^v[0-9]+\.[0-9]+\.[0-9]+$' | head -n 1 || true)
if ! [[ $last_tag =~ ^v([0-9]+)\.([0-9]+)\.([0-9]+)$ ]]; then
    # A shallow checkout has no tags, and starting again from 0.0.0 there would
    # hand out a number that was published long ago.
    echo 'no version tag to start from: is this a shallow checkout?' >&2
    exit 1
fi
major=${BASH_REMATCH[1]}
minor=${BASH_REMATCH[2]}
patch=${BASH_REMATCH[3]}

subjects=$(git log --format='%s' "${last_tag}..HEAD")
bodies=$(git log --format='%b' "${last_tag}..HEAD")

if grep -qE '^[a-zA-Z]+(\([^)]*\))?!:' <<<"$subjects" \
    || grep -qE '^BREAKING[ -]CHANGE:' <<<"$bodies"; then
    # Below 1.0.0 there is no major to raise: 1.0.0 is released by hand, not by a
    # commit message.
    if [ "$major" -eq 0 ]; then
        echo "0.$((minor + 1)).0"
    else
        echo "$((major + 1)).0.0"
    fi
elif grep -qE '^feat(\([^)]*\))?:' <<<"$subjects"; then
    echo "${major}.$((minor + 1)).0"
elif grep -qE '^(fix|perf)(\([^)]*\))?:' <<<"$subjects"; then
    echo "${major}.${minor}.$((patch + 1))"
fi
