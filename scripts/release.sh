#!/bin/sh
# Tags a release; Jenkins runs it with RELEASE (see README):
#   minor or major on main: tags the release and pushes its new branch release/X.Y, whose build deploys it to prod
#   patch on release/X.Y: tags the next patch, which the same build deploys to prod
set -eu
cd "$(git rev-parse --show-toplevel)"
branch=${BRANCH_NAME:-$(git rev-parse --abbrev-ref HEAD)}

released=$(git tag --points-at HEAD --list 'v*')
if [ -n "$released" ]; then
    echo "This commit is already released as $released"
    exit 1
fi
if [ "$(git rev-parse HEAD)" != "$(git rev-parse "origin/$branch")" ]; then
    echo "This is not the latest commit of $branch; run the build of the latest one"
    exit 1
fi

next=$(sh scripts/gitversion.sh MajorMinorPatch)
case "$RELEASE:$branch" in
    minor:main | patch:release/*) version=$next ;;
    major:main) version="$((${next%%.*} + 1)).0.0" ;;
    *)
        echo "RELEASE=$RELEASE works on main (minor, major) or on release/X.Y (patch), not on $branch"
        exit 1
        ;;
esac

# In Jenkins: push with the deploy key and tag as Jenkins
remote=origin
if [ -n "${RELEASE_KEY:-}" ]; then
    export GIT_SSH_COMMAND="ssh -i $RELEASE_KEY -o IdentitiesOnly=yes -o StrictHostKeyChecking=accept-new -o UserKnownHostsFile=${WORKSPACE:-.}@tmp/known_hosts"
    export GIT_COMMITTER_NAME=Jenkins GIT_COMMITTER_EMAIL=jenkins@pis06
    remote=git@github.com:pis-project-26Z/crypto-exchange.git
fi

git tag --annotate "v$version" --message "Release $version"
refs="v$version"
if [ "$branch" = main ]; then
    refs="HEAD:refs/heads/release/${version%.*} $refs"
fi
# shellcheck disable=SC2086 # refs is a list
if ! git push --atomic "$remote" $refs; then
    git tag --delete "v$version"
    exit 1
fi
echo "Released $version: pushed $refs"
