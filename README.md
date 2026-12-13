# Crypto Exchange

Paper trading of BTC, ETH and SOL at live Binance prices: Spring Boot backend (`backend/`), React frontend
(`frontend/`), OpenAPI contracts (`api/`). Deployment is described in
[crypto-exchange-infra](https://github.com/pis-project-26Z/crypto-exchange-infra).

## Versions and releases

Versions come from `v*` git tags (`cd backend && ./gradlew printVersion`):

- a tagged commit is its release, for example `1.6.0`;
- any other commit is a snapshot of the next version with its commit: `1.7.0-SNAPSHOT-abc1234` on `main`,
  `1.6.1-SNAPSHOT-abc1234` on `release/1.6`.

| What | How | Result |
|---|---|---|
| merge to `main` | pull request | snapshot deployed to **dev** |
| new minor release | `./gradlew createMinorRelease` on an up-to-date `main` | tag `v1.7.0`, branch `release/1.7`, deployed to **prod** |
| new major release | `./gradlew createMajorRelease` on an up-to-date `main` | tag `v2.0.0`, branch `release/2.0`, deployed to **prod** |
| fix for a release | pull request to `release/1.7` (usually a cherry-pick from `main`) | built and tested only |
| patch release | Jenkins → `crypto-exchange` → `release/1.7` → *Build with Parameters* → `RELEASE_PATCH` | tag `v1.7.1`, deployed to **prod** |

Every release is also published to Nexus (Maven `com.pis:cryptoexchange`, Docker images `crypto-exchange/{backend,frontend}`).
