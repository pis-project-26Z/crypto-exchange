# Architecture decision records

Each record describes one decision: the situation, what we chose and what it costs. A record is never rewritten; when
a decision changes, a new record replaces it and the old one is marked *Superseded*.

| # | Decision | Status |
|---|---|---|
| [0001](0001-contract-first-api.md) | Contract-first REST API in a separate `api` module | Accepted |
| [0002](0002-hexagonal-architecture.md) | Hexagonal architecture in the backend | Accepted |
| [0003](0003-jdbcclient-instead-of-jpa.md) | Plain SQL with JdbcClient instead of JPA | Accepted |
| [0004](0004-session-authentication.md) | Server-side sessions instead of JWT | Accepted |
| [0005](0005-binance-websocket-and-sse.md) | Prices from the Binance WebSocket, pushed to browsers with SSE | Accepted |
| [0006](0006-simulated-trading-at-last-price.md) | Simulated trading at the last known price | Accepted |
| [0007](0007-gitops-infrastructure-repository.md) | GitOps with a separate infrastructure repository | Accepted |
| [0008](0008-versions-from-git-with-release-branches.md) | Versions from git (GitVersion) and release branches | Accepted |

New record: copy the format of an existing one, take the next number and add it to this table.
