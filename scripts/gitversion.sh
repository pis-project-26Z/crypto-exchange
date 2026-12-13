#!/bin/sh
# Prints one GitVersion variable (SemVer, MajorMinorPatch, ...) of the current checkout, see README.
# Jenkins checks out a detached HEAD and names the branch in BRANCH_NAME.
set -eu
image=${GITVERSION_IMAGE:-gittools/gitversion:7.0.1}
# Pull first, so that pull messages never end up in the printed version
docker image inspect "$image" >/dev/null 2>&1 || docker pull --quiet "$image" >&2
exec docker run --rm --volume "$(git rev-parse --show-toplevel):/repo" ${BRANCH_NAME:+--env GIT_BRANCH="$BRANCH_NAME"} \
    "$image" /repo \
    --telemetry-opt-out --no-cache --no-fetch --output json --show-variable "$1"
