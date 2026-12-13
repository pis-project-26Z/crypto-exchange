#!/bin/sh
# Prints the version of this build: v1.3.0 tag builds are 1.3.0, other commits are `git describe` (1.2.0-5-gabc1234).
set -eu

if [ -n "${TAG_NAME:-}" ]; then
    echo "${TAG_NAME#v}"
    exit 0
fi

# Jenkins checks out a branch without its tags
git fetch --quiet --tags origin 2>/dev/null || true

if described=$(git describe --tags --match 'v[0-9]*' --long 2>/dev/null); then
    echo "${described#v}"
else
    echo "0.0.0-$(git rev-list --count HEAD)-g$(git rev-parse --short=7 HEAD)"
fi
