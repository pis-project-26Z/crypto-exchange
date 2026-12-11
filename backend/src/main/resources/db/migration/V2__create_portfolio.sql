CREATE TABLE portfolios (
    user_id BIGINT PRIMARY KEY REFERENCES users (id),
    cash    NUMERIC(20, 2) NOT NULL CHECK (cash >= 0)
);

CREATE TABLE holdings (
    user_id       BIGINT         NOT NULL REFERENCES portfolios (user_id),
    symbol        VARCHAR(20)    NOT NULL,
    quantity      NUMERIC(30, 8) NOT NULL CHECK (quantity > 0),
    average_price NUMERIC(30, 8) NOT NULL,
    PRIMARY KEY (user_id, symbol)
);

CREATE TABLE trades (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT         NOT NULL REFERENCES portfolios (user_id),
    symbol          VARCHAR(20)    NOT NULL,
    side            VARCHAR(4)     NOT NULL CHECK (side IN ('BUY', 'SELL')),
    quantity        NUMERIC(30, 8) NOT NULL,
    price           NUMERIC(30, 8) NOT NULL,
    value           NUMERIC(20, 2) NOT NULL,
    fee             NUMERIC(20, 2) NOT NULL,
    realized_profit NUMERIC(20, 2),
    executed_at     TIMESTAMPTZ    NOT NULL
);

CREATE INDEX trades_user_id_executed_at_idx ON trades (user_id, executed_at DESC);
