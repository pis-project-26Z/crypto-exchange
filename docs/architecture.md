# Architecture

Crypto Exchange lets people practise crypto trading without risk: they trade BTC, ETH and SOL with virtual dollars at
live Binance prices. The diagrams follow the [C4 model](https://c4model.com), from the whole system down to the
backend's components. Why things are built this way is recorded in the [architecture decisions](adr/).

## 1. System context

```mermaid
flowchart TB
    user["<b>Trader</b><br/>[Person]<br/>Practises trading with virtual dollars"]
    team["<b>Development team</b><br/>[Person]<br/>Builds, releases and runs the app"]

    app["<b>Crypto Exchange</b><br/>[Software system]<br/>Accounts, live prices, price history,<br/>trading and portfolio"]

    binance["<b>Binance market data</b><br/>[External system]<br/>Public trade stream and candle history"]
    github["<b>GitHub</b><br/>[External system]<br/>Code, pull requests, reviews"]
    discord["<b>Discord</b><br/>[External system]<br/>Deployment reports and alerts"]

    user -- "trades and watches prices<br/>[HTTPS]" --> app
    app -- "live trades and 1-minute candles<br/>[WebSocket, REST]" --> binance
    team -- "pushes code, reviews<br/>[git]" --> github
    github -- "triggers builds<br/>[webhook]" --> app
    app -- "reports deployments and alerts<br/>[webhook]" --> discord
    discord --> team

    classDef person fill:#08427b,color:#fff,stroke:#052e56
    classDef system fill:#1168bd,color:#fff,stroke:#0b4884
    classDef external fill:#999,color:#fff,stroke:#6b6b6b
    class user,team person
    class app system
    class binance,github,discord external
```

Binance is used only as a read-only source of public market data: no Binance account, no API key, no real orders.

## 2. Containers

```mermaid
flowchart TB
    user["<b>Trader</b><br/>[Person]"]

    subgraph app ["Crypto Exchange"]
        spa["<b>Web app</b><br/>[React, TypeScript; served by nginx]<br/>Login, live charts, trade ticket, portfolio"]
        backend["<b>Backend</b><br/>[Java 25, Spring Boot 4]<br/>REST API, price stream, trading rules"]
        db[("<b>Database</b><br/>[PostgreSQL 19]<br/>Users, portfolios, trades,<br/>1-minute candles")]
    end

    binance["<b>Binance market data</b><br/>[External system]"]

    user -- "uses<br/>[HTTPS]" --> spa
    spa -- "API calls, session cookie<br/>[JSON over HTTP, /api]" --> backend
    spa -- "live prices every 500 ms<br/>[Server-Sent Events]" --> backend
    backend -- "reads and writes<br/>[JDBC]" --> db
    backend -- "trade and kline stream<br/>[WebSocket]" --> binance
    backend -- "candle backfill<br/>[REST]" --> binance

    classDef person fill:#08427b,color:#fff,stroke:#052e56
    classDef container fill:#438dd5,color:#fff,stroke:#2e6295
    classDef external fill:#999,color:#fff,stroke:#6b6b6b
    class user person
    class spa,backend,db container
    class binance external
```

- nginx serves the built web app and forwards `/api` to the backend, so the browser talks to a single origin. That
  keeps the session cookie simple and needs no CORS.
- The backend holds one WebSocket connection to Binance for all users and keeps the latest price of each currency in
  memory. Browsers never talk to Binance.
- The REST API is defined contract-first in `api/*.yaml` (OpenAPI); the backend implements interfaces generated from
  it.

## 3. Backend components

The backend follows a hexagonal (ports and adapters) layout. The domain does not know about HTTP, SQL or Binance; it
talks to the outside world only through the interfaces in `interfaces/`.

```mermaid
flowchart LR
    subgraph inbound ["Inbound adapters (infrastructure)"]
        web["<b>REST delegates</b><br/>web/auth, web/portfolio, web/price<br/>implement the generated API,<br/>map with MapStruct"]
        security["<b>Security</b><br/>security/user<br/>login, session, current user"]
        stream["<b>Binance stream</b><br/>client/price/BinanceMarketStream<br/>WebSocket, reconnects"]
    end

    subgraph ingoing ["interfaces/ingoing (use cases)"]
        uc["UserUseCase<br/>PortfolioUseCase<br/>PriceUseCase<br/>CandleUseCase"]
    end

    subgraph domain ["domain"]
        services["<b>Services</b><br/>UserService, PortfolioService,<br/>PriceService, CandleService"]
        model["<b>Model</b><br/>User, Portfolio, Holding, Trade,<br/>Price, Candle"]
    end

    subgraph outgoing ["interfaces/outgoing (ports)"]
        ports["UserRepository<br/>PortfolioRepository<br/>CandleRepository<br/>MarketDataClient"]
    end

    subgraph outbound ["Outbound adapters (infrastructure)"]
        jdbc["<b>JDBC repositories</b><br/>persistence/*<br/>JdbcClient, SQL"]
        rest["<b>Binance REST client</b><br/>client/price/BinanceCandleClient"]
    end

    db[("PostgreSQL")]
    binance["Binance"]

    web --> uc
    security --> uc
    stream --> uc
    uc -. "implemented by" .- services
    services --> model
    services --> ports
    jdbc -. "implements" .- ports
    rest -. "implements" .- ports
    jdbc --> db
    rest --> binance
    stream --> binance
```

| Package | Contains | May depend on |
|---|---|---|
| `domain` | model, business rules, services | `interfaces` only (plus Spring for transactions and configuration properties) |
| `interfaces.ingoing` | use cases the outside world may call | `domain` model |
| `interfaces.outgoing` | ports the domain needs (storage, market data) | `domain` model |
| `infrastructure` | adapters: REST, security, JDBC, Binance | `interfaces`, generated API classes |
| `config` | Spring wiring: security filter chain, clock, scheduling | everything |

Data is stored with plain SQL through `JdbcClient`; the schema is versioned with Flyway (`db/migration`). The `dev`
profile adds a test account from `db/dev`.

## 4. Key flows

### Live prices

```mermaid
sequenceDiagram
    participant B as Binance
    participant S as BinanceMarketStream
    participant P as PriceService
    participant D as PricesDelegate
    participant W as Web app

    B->>S: aggTrade event (WebSocket)
    S->>P: update(price)
    Note over P: keeps the latest price per symbol in memory
    B->>S: closed 1-minute kline
    S->>S: CandleService.save(candle) → PostgreSQL
    loop every 500 ms
        D->>P: findAllCurrent()
        D-->>W: one price event per symbol (SSE)
    end
    W->>W: moves the live chart and the ticker
```

On start, and after a lost connection, `CandleService.backfill` downloads the missing 1-minute candles over REST, so
the history charts have no gaps.

### Buying or selling

```mermaid
sequenceDiagram
    participant W as Web app
    participant D as PortfolioDelegate
    participant S as PortfolioService
    participant P as PriceService
    participant R as PortfolioRepository

    W->>D: POST /api/trades {symbol, side, quantity or amount} (session cookie, CSRF token)
    D->>S: trade(userId, order)
    S->>P: latest price of the symbol
    S->>S: round the quantity, compute value and fee
    S->>R: lock the user's cash (SELECT … FOR UPDATE)
    S->>S: check cash or holdings
    S->>R: save cash, holding and trade
    S-->>D: trade
    D-->>W: 201 Created with the trade
```

The trade runs in one database transaction with the user's cash row locked, so two trades at the same moment
cannot spend the same dollars twice. The price is the last one the backend received from Binance.

## 5. Deployment

```mermaid
flowchart TB
    dev["Developer"]

    subgraph gh ["GitHub"]
        appRepo["crypto-exchange<br/>(this repository)"]
        infraRepo["crypto-exchange-infra<br/>(what runs on the server)"]
    end

    subgraph vm ["CI VM (Ubuntu, Docker)"]
        subgraph platform ["Platform"]
            jenkins["Jenkins + agent"]
            nexus["Nexus<br/>Docker and Maven repository"]
        end
        subgraph envs ["Environments"]
            prod["prod :8090<br/>frontend + backend"]
            devenv["dev :8091<br/>frontend + backend"]
            pg[("PostgreSQL<br/>cryptoexchange,<br/>cryptoexchange_dev")]
        end
        subgraph mon ["Monitoring"]
            prom["Prometheus, node-exporter, cAdvisor"]
            logs["Loki, Alloy"]
            grafana["Grafana dashboards and alerts"]
        end
    end

    sonar["SonarQube Cloud"]
    discord["Discord"]

    dev -- "pull request" --> appRepo
    appRepo -- "webhook" --> jenkins
    jenkins -- "analysis" --> sonar
    jenkins -- "images" --> nexus
    jenkins -- "commits the new image version" --> infraRepo
    infraRepo -- "webhook" --> jenkins
    jenkins -- "docker compose up" --> envs
    nexus -. "pull" .-> envs
    prod --> pg
    devenv --> pg
    prom -. "scrapes" .-> envs
    grafana -- "alerts" --> discord
    jenkins -- "deployment reports" --> discord
```

- **GitOps.** The infrastructure repository is the only description of what runs on the server. The app pipeline
  never deploys directly: it builds images, pushes them to Nexus and commits the new version to `dev.env` or `prod.env`
  in the infrastructure repository. The infrastructure pipeline then applies that commit. A rollback is a revert.
- **dev and prod.** Every merge to `main` goes to dev. prod gets only releases, which are made from `release/X.Y`
  branches (see [Versions and releases](../README.md#versions-and-releases)).
- **Platform updates.** Jenkins cannot redeploy itself, so a cron job on the VM applies changes to the platform
  (Jenkins, agent, Nexus) from the infrastructure repository when Jenkins is idle.
- **Access.** All services listen only on the VM's localhost; the team reaches them through an SSH tunnel.
