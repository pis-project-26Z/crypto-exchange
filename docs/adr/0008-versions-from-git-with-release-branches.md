# 8. Versions from git (GitVersion) and release branches

Status: Accepted

## Context

With dev and prod environments, everyone needs to know which code runs where, and prod should only get versions that
were chosen on purpose. The repository holds both the backend and the frontend, so the version cannot come from a
Gradle- or npm-only tool.

## Decision

- The version of every build is computed from git by GitVersion (`GitVersion.yml`, GitHub Flow): `1.7.0-alpha.5` on
  `main`, `1.6.1-rc.2` on `release/1.6`, `1.6.0` on a tagged commit. It is passed to Gradle, Vite and the Docker images
  as `APP_VERSION` and shown in the app header and in `/actuator/info`.
- A release is made in Jenkins with the `RELEASE` parameter: `minor` or `major` on `main` creates the tag and the
  branch `release/X.Y`; `patch` on a release branch tags the next fix. Release branches are protected like `main`.
- Every merge to `main` is deployed to dev; only release builds are deployed to prod and published to Nexus.

## Consequences

- No version numbers to edit by hand and no release commits; the same rule versions both parts of the app.
- Fixes for prod go through a pull request to the release branch, usually a cherry-pick from `main`.
- The release build is a separate build of the tagged commit, not the exact image tested on dev; it is built from the
  same code, so the risk was judged acceptable.
