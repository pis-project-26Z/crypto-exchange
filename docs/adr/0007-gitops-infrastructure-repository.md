# 7. GitOps with a separate infrastructure repository

Status: Accepted

## Context

At first the app pipeline deployed directly to the CI VM, and the setup of Jenkins, Nexus, the database and
monitoring lived partly in this repository and partly only on the server. Nobody could tell from git what was running,
and a restart of monitoring happened on every app deploy.

## Decision

- Everything that runs on the VM is described in
  [crypto-exchange-infra](https://github.com/pis-project-26Z/crypto-exchange-infra): the platform (Jenkins, agent,
  Nexus), PostgreSQL, monitoring and the app environments.
- The app pipeline does not deploy. It builds images, pushes them to Nexus and commits the new image version to
  `apps/crypto-exchange/dev.env` or `prod.env` in the infrastructure repository.
- The infrastructure pipeline applies each commit on `main` to the server. The platform itself is applied by a cron job
  on the VM, because Jenkins cannot redeploy itself.
- Every image version is pinned; Renovate proposes updates as pull requests.

## Consequences

- The git log of the infrastructure repository is the deployment history; a rollback is a revert.
- Changes to the server are reviewed like code, and the same setup can be rebuilt on another machine.
- A deployment takes two pipelines instead of one, and secrets still have to be kept outside git (Jenkins credentials
  and a git-ignored `.env` on the VM).
