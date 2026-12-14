# 5. Prices from the Binance WebSocket, pushed to browsers with SSE

Status: Accepted

## Context

The app shows live prices and draws charts that move in real time. Binance publishes public market data both as a
WebSocket stream and as a REST API. Browsers could connect to Binance directly, but then the price a user sees could
differ from the price the backend trades at.

## Decision

- The backend keeps one WebSocket connection to Binance (`aggTrade` and closed 1-minute `kline` streams for every
  configured symbol) and reconnects with a delay when it drops. The symbols are configured in `application.yml`.
- The latest price of each symbol is kept in memory; closed 1-minute candles are stored in PostgreSQL. Missing candles
  are downloaded over REST on start and after every reconnect.
- Browsers receive prices from the backend over Server-Sent Events, every 500 ms, whether or not the price changed, so
  the chart moves at an even pace. The history charts read stored candles over REST.
- SSE is described in the OpenAPI contract as a `text/event-stream` response.

## Consequences

- Everyone sees and trades at the same price; Binance sees one connection regardless of the number of users.
- SSE is plain HTTP: it goes through nginx and the session cookie like any other request and reconnects on its own in
  the browser. Prices only go one way, so a WebSocket to the browser is not needed.
- nginx must not buffer the stream (`proxy_buffering off`) and must keep it open long enough.
- When the Binance connection is down, the last price stays in memory; trading on a stale price is planned to be
  blocked in iteration 2.
