# 2. Hexagonal architecture in the backend

Status: Accepted

## Context

The business rules (balances, fees, rounding, what a user may trade) are the part of the app most worth testing. They
should not depend on how they are reached (REST, the Binance stream, scheduled jobs) or where data is kept
(PostgreSQL, Binance REST), so that each side can change without touching them.

## Decision

The backend has three top-level packages:

- `domain`: the model and the services with the business rules;
- `interfaces`: `ingoing` use cases that the outside world calls, implemented by domain services, and `outgoing`
  ports the domain needs (repositories, market data);
- `infrastructure`: the adapters, split by technology (`web`, `security`, `persistence`, `client`) and then by feature.

Shared Spring wiring lives in `config`. Spring may be used in the domain where it is plainly useful (transactions,
configuration properties), but HTTP, SQL and Binance types never appear there.

## Consequences

- Domain services are unit-tested with mocked ports (Mockito); adapters get integration tests (Testcontainers for
  SQL, MockMvc for REST).
- Replacing Binance or the database means writing a new adapter, not changing the rules.
- More types and packages than a classic controller–service–repository layout, which costs some time for small
  features.
