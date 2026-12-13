# 6. Simulated trading at the last known price

Status: Accepted

## Context

The goal is to practise trading without risk. Real orders would need exchange accounts, keys and money, and an order
book simulation would be far beyond the scope of the project.

## Decision

- Every new account gets 100,000 virtual US dollars (`trading.starting-balance`).
- A market order is filled immediately and completely at the last price the backend received from Binance, with a
  0.1 % fee (`trading.fee-rate`). The user gives either a quantity of the currency or an amount in dollars.
- Quantities are rounded down to a fixed step per currency (`trading.quantity-steps`); dollar amounts are kept to the
  cent.
- A trade runs in one transaction with the user's cash row locked, so parallel trades cannot overspend.

## Consequences

- Simple, predictable rules that are easy to test and explain.
- No slippage, no spread and no partial fills, so results are better than on a real exchange with large orders.
- Limit orders, more currencies and deposits are left for later iterations.
