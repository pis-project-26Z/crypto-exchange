# Learning resources

Materials for the technologies used in the project, official documentation first. Start with the section for the part
you work on; the [architecture](architecture.md) explains how the parts fit together.

## Backend

| Topic | Resource | Why |
|---|---|---|
| Java | [Dev.java: Learn Java](https://dev.java/learn/) | records, sealed types, `var`, the language features the code uses |
| Spring Boot | [Spring Boot reference](https://docs.spring.io/spring-boot/reference/) | configuration, profiles, Actuator, Docker Compose support |
| Spring Framework | [Data access with JdbcClient](https://docs.spring.io/spring-framework/reference/data-access/jdbc/core.html) | how repositories run SQL |
| Spring Security | [Spring Security reference](https://docs.spring.io/spring-security/reference/) | form login, sessions, CSRF for single-page apps |
| Spring MVC | [Server-Sent Events with SseEmitter](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-async.html#mvc-ann-async-sse) | the live price stream |
| Spring WebSocket | [WebSocket API](https://docs.spring.io/spring-framework/reference/web/websocket/server.html) | the client side of the Binance connection |
| Flyway | [Flyway documentation](https://documentation.red-gate.com/fd) | versioned and repeatable migrations |
| PostgreSQL | [PostgreSQL tutorial](https://www.postgresql.org/docs/current/tutorial.html) | SQL basics, `SELECT … FOR UPDATE`, time functions |
| Lombok | [Lombok features](https://projectlombok.org/features/) | `@RequiredArgsConstructor`, `@Slf4j` |
| MapStruct | [MapStruct reference](https://mapstruct.org/documentation/stable/reference/html/) | mapping between REST models and the domain |
| JSpecify and NullAway | [JSpecify user guide](https://jspecify.dev/docs/user-guide/), [NullAway](https://github.com/uber/NullAway) | `@NullMarked`, `@Nullable` and the compile-time null checks |
| Hexagonal architecture | [Alistair Cockburn: Hexagonal architecture](https://alistair.cockburn.us/hexagonal-architecture/) | the idea behind `domain`, `interfaces`, `infrastructure` |

## API contracts

| Topic | Resource | Why |
|---|---|---|
| OpenAPI | [OpenAPI learning guide](https://learn.openapis.org/) | how to write the contracts in `api/` |
| OpenAPI Generator | [Spring generator options](https://openapi-generator.tech/docs/generators/spring/) | what the `:api` module generates |

## Frontend

| Topic | Resource | Why |
|---|---|---|
| React | [react.dev: Learn](https://react.dev/learn) | components, state, hooks |
| TypeScript | [TypeScript handbook](https://www.typescriptlang.org/docs/handbook/intro.html) | types used across the frontend |
| Vite | [Vite guide](https://vite.dev/guide/) | dev server, proxy to the backend, build |
| Vitest and Testing Library | [Vitest guide](https://vitest.dev/guide/), [React Testing Library](https://testing-library.com/docs/react-testing-library/intro/) | frontend tests |
| Server-Sent Events | [MDN: Using server-sent events](https://developer.mozilla.org/en-US/docs/Web/API/Server-sent_events/Using_server-sent_events) | `EventSource` in the price stream hook |

## Market data

| Topic | Resource | Why |
|---|---|---|
| Binance WebSocket streams | [WebSocket streams](https://developers.binance.com/docs/binance-spot-api-docs/web-socket-streams) | `aggTrade` and `kline` messages |
| Binance REST market data | [Market data endpoints](https://developers.binance.com/docs/binance-spot-api-docs/rest-api/market-data-endpoints) | candle backfill (`/api/v3/klines`) |

## Testing

| Topic | Resource | Why |
|---|---|---|
| JUnit 5 | [JUnit user guide](https://docs.junit.org/current/user-guide/) | test structure |
| AssertJ | [AssertJ documentation](https://assertj.github.io/doc/) | soft assertions used in every test |
| Mockito | [Mockito documentation](https://javadoc.io/doc/org.mockito/mockito-core/latest/org.mockito/org/mockito/Mockito.html) | mocking ports in domain tests |
| Testcontainers | [Testcontainers for Java](https://java.testcontainers.org/) | PostgreSQL in integration tests |

## Delivery and operations

| Topic | Resource | Why |
|---|---|---|
| Git and GitHub flow | [Pro Git book](https://git-scm.com/book/en/v2), [GitHub flow](https://docs.github.com/en/get-started/using-github/github-flow) | branches and pull requests |
| Docker | [Docker get started](https://docs.docker.com/get-started/), [Compose file reference](https://docs.docker.com/reference/compose-file/) | images and the compose stacks on the server |
| Jenkins | [Pipeline syntax](https://www.jenkins.io/doc/book/pipeline/syntax/) | the `Jenkinsfile` |
| SonarQube Cloud | [SonarQube Cloud documentation](https://docs.sonarsource.com/sonarqube-cloud/) | quality gate on pull requests |
| Nexus | [Nexus Repository documentation](https://help.sonatype.com/en/sonatype-nexus-repository.html) | Docker and Maven repositories |
| GitVersion | [GitVersion documentation](https://gitversion.net/docs/) | how build versions are computed |
| GitOps | [OpenGitOps principles](https://opengitops.dev/) | why the server is described in the infrastructure repository |
| Prometheus and Grafana | [Prometheus overview](https://prometheus.io/docs/introduction/overview/), [Grafana documentation](https://grafana.com/docs/grafana/latest/) | metrics, dashboards and alerts |
| Renovate | [Renovate documentation](https://docs.renovatebot.com/) | dependency update pull requests |

## Architecture and documentation

| Topic | Resource | Why |
|---|---|---|
| C4 model | [c4model.com](https://c4model.com) | the diagrams in the architecture document |
| Architecture decision records | [Michael Nygard: Documenting architecture decisions](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions) | the format of `docs/adr/` |
| Mermaid | [Mermaid documentation](https://mermaid.js.org/intro/) | writing the diagrams |
