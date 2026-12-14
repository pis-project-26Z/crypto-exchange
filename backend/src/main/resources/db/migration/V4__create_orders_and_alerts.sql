CREATE TABLE orders (
    id                BIGINT         GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id           BIGINT         NOT NULL REFERENCES portfolios (user_id),
    symbol            VARCHAR(20)    NOT NULL,
    type              VARCHAR(16)    NOT NULL CHECK (type IN ('LIMIT_BUY', 'LIMIT_SELL', 'OCO', 'TRAILING_STOP')),
    target_price      NUMERIC(30, 8) CHECK (target_price > 0),
    stop_price        NUMERIC(30, 8) CHECK (stop_price > 0),
    trail_percent     NUMERIC(10, 4) CHECK (trail_percent > 0 AND trail_percent < 100),
    peak_price        NUMERIC(30, 8) CHECK (peak_price > 0),
    quantity          NUMERIC(30, 8) NOT NULL CHECK (quantity > 0),
    reserved_cash     NUMERIC(20, 2) NOT NULL DEFAULT 0 CHECK (reserved_cash >= 0),
    reserved_quantity NUMERIC(30, 8) NOT NULL DEFAULT 0 CHECK (reserved_quantity >= 0),
    status            VARCHAR(16)    NOT NULL CHECK (status IN ('OPEN', 'FILLED', 'CANCELLED')),
    filled_trigger    VARCHAR(16)    CHECK (filled_trigger IN ('LIMIT', 'TAKE_PROFIT', 'STOP_LOSS', 'TRAILING_STOP')),
    filled_price      NUMERIC(30, 8),
    trade_id          BIGINT         REFERENCES trades (id),
    created_at        TIMESTAMPTZ    NOT NULL,
    filled_at         TIMESTAMPTZ
);

CREATE INDEX orders_user_id_created_at_idx ON orders (user_id, created_at DESC);
CREATE INDEX orders_open_symbol_idx ON orders (symbol) WHERE status = 'OPEN';

CREATE TABLE price_alerts (
    id              BIGINT         GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         BIGINT         NOT NULL REFERENCES users (id),
    symbol          VARCHAR(20)    NOT NULL,
    condition       VARCHAR(10)    NOT NULL CHECK (condition IN ('ABOVE', 'BELOW')),
    target_price    NUMERIC(30, 8) NOT NULL CHECK (target_price > 0),
    status          VARCHAR(16)    NOT NULL CHECK (status IN ('ACTIVE', 'TRIGGERED')),
    triggered_price NUMERIC(30, 8),
    created_at      TIMESTAMPTZ    NOT NULL,
    triggered_at    TIMESTAMPTZ
);

CREATE INDEX price_alerts_user_id_created_at_idx ON price_alerts (user_id, created_at DESC);
CREATE INDEX price_alerts_active_symbol_idx ON price_alerts (symbol) WHERE status = 'ACTIVE';
