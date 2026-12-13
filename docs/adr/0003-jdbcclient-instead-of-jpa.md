# 3. Plain SQL with JdbcClient instead of JPA

Status: Accepted

## Context

The data model is small (users, portfolios, holdings, trades, candles), but some queries matter: candles merged into
larger time buckets for the charts, and locking a user's cash while a trade runs. JPA would add entity mapping,
lazy loading and a persistence context, and would hide the SQL that actually runs.

## Decision

- Repositories use Spring's `JdbcClient` with SQL written by hand, kept as constants next to the repository.
- The schema is created and changed only by Flyway migrations (`db/migration`); test data for local development is a
  repeatable migration in `db/dev`, used only by the `dev` profile.
- Domain objects are immutable records; repositories map rows to them explicitly.

## Consequences

- Every query is visible and reviewable, including `SELECT … FOR UPDATE` for trades and PostgreSQL time functions for
  candles.
- No accidental extra queries and no entity state to manage.
- Mapping code is written by hand and every new column has to be added in the SQL, the mapping and a migration.
