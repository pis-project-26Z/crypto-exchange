# Crypto Exchange

Paper trading of BTC, ETH and SOL at live Binance prices. Every new account gets 100,000 virtual US dollars to buy and
sell crypto with; prices, charts and the portfolio update live in the browser.

| Part | Directory | Technology |
|---|---|---|
| API contracts | `api/` | OpenAPI 3, Java interfaces and models generated with OpenAPI Generator |
| Backend | `backend/` | Java 25, Spring Boot 4, Spring Security, JdbcClient, Flyway, PostgreSQL |
| Frontend | `frontend/` | React 19, TypeScript, Vite |
| Build and delivery | `Jenkinsfile` | Jenkins, SonarQube Cloud, Nexus, Docker |

Servers, environments and monitoring are described in
[crypto-exchange-infra](https://github.com/pis-project-26Z/crypto-exchange-infra).

Documentation:

- [Architecture](docs/architecture.md): layers and C4 diagrams
- [Architecture decisions](docs/adr/)
- [Learning resources](docs/learning-resources.md)

## Running locally

You need:

- JDK 25 (Gradle itself comes with the wrapper `./gradlew`)
- Node.js 26 with npm, the version the pipeline builds with
- Docker, for the database and for the integration tests

### Backend

```
cd backend
./gradlew bootRun
```

- `bootRun` starts the `dev` profile, which creates the account `dev@example.com` with the password `devpassword`.
- PostgreSQL starts on its own from `backend/compose.yaml` (Spring Boot Docker Compose support). It keeps running
  after the app stops: `docker compose down` in `backend/` stops it, `docker compose down -v` also deletes its data.
- On first start the backend downloads a week of price history from Binance, which takes a few seconds.
- The API listens on http://localhost:8080/api, health and metrics on http://localhost:8080/actuator.

### Frontend

```
cd frontend
npm ci
npm run dev
```

Open http://localhost:5173 and log in with the dev account. Vite forwards `/api` to the backend on port 8080, so the
browser sees one origin and the session cookie works without CORS.

### API contracts

The contracts in `api/*.yaml` are the source of truth for the REST API. `./gradlew build` in `backend/` regenerates
the Java interfaces and models from them (module `:api`). After changing a contract, implement the new or changed
methods in the matching `*Delegate` class in `backend/src/main/java/.../infrastructure/web/`.

## Tests

| What | Command | Notes |
|---|---|---|
| Backend: unit and integration tests | `cd backend && ./gradlew build` | integration tests start PostgreSQL with Testcontainers, so Docker must be running |
| Frontend: lint, types, tests | `cd frontend && npm run lint && npm run build && npm test` | `npm run test:coverage` writes a coverage report to `coverage/` |

Every pull request runs the same steps in Jenkins plus the SonarQube Cloud analysis; a pull request can be merged only
when they pass and a teammate has approved it.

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
