#!/usr/bin/env bash
# MC Skin Creator - Copyright (C) 2026 clixmods - All rights reserved (see LICENSE)
#
# Writes a version where the repository states its own: the pom, which is what gets
# published, and the snippets of the README, which is what people copy.
#
#   set-version.sh <X.Y.Z>     from the root of the repository
set -euo pipefail

version=${1:-}
if ! [[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "not a version: '$version'" >&2
    exit 1
fi

# The <version> right under our own artifactId, never a dependency's or a plugin's.
sed -i "/<artifactId>mcsc-engine<\/artifactId>/{n;s|<version>[^<]*</version>|<version>${version}</version>|}" \
    pom.xml README.md
sed -i -E "s/(fr\.clixmods\.mcsc:mcsc-engine:)[0-9]+\.[0-9]+\.[0-9]+/\1${version}/g" README.md

# sed says nothing when it finds nothing, and a pom left at the old number would be
# published under it.
written=$(grep -A1 '<artifactId>mcsc-engine</artifactId>' pom.xml || true)
if [[ $written != *"<version>${version}</version>"* ]]; then
    echo "the pom does not say ${version}" >&2
    exit 1
fi
