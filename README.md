# Crypto Exchange

Paper trading of BTC, ETH and SOL at live Binance prices: Spring Boot backend (`backend/`), React frontend
(`frontend/`), OpenAPI contracts (`api/`). Deployment is described in
[crypto-exchange-infra](https://github.com/pis-project-26Z/crypto-exchange-infra).

## Versions and releases

Versions of the whole repository come from git with [GitVersion](https://gitversion.net) (`GitVersion.yml`).
To see the version of the current checkout:

```
docker run --rm -v "$PWD:/repo" gittools/gitversion:7.0.1 /repo --telemetry-opt-out --output json --show-variable SemVer
```

- a tagged commit is its release, for example `1.6.0`;
- other commits get a numbered snapshot: `1.7.0-alpha.5` on `main`, `1.6.1-rc.2` on `release/1.6`.

Releases are made in Jenkins: job `crypto-exchange` → branch → *Build with Parameters* → `RELEASE`.

| What | Where | `RELEASE` | Result |
|---|---|---|---|
| merge to `main` | pull request | – | snapshot deployed to **dev** |
| new minor release | `main` | `minor` | tag `v1.7.0` and branch `release/1.7`; its build deploys to **prod** |
| new major release | `main` | `major` | tag `v2.0.0` and branch `release/2.0`; its build deploys to **prod** |
| fix for a release | pull request to `release/1.7` (usually a cherry-pick from `main`) | – | built and tested only |
| patch release | `release/1.7` | `patch` | tag `v1.7.1`, deployed to **prod** |

Every release is also published to Nexus (Maven `com.pis:cryptoexchange`, Docker images `crypto-exchange/{backend,frontend}`).
