CREATE TABLE candles (
    symbol    VARCHAR(20)    NOT NULL,
    open_time TIMESTAMPTZ    NOT NULL,
    open      NUMERIC(30, 8) NOT NULL,
    high      NUMERIC(30, 8) NOT NULL,
    low       NUMERIC(30, 8) NOT NULL,
    close     NUMERIC(30, 8) NOT NULL,
    volume    NUMERIC(38, 8) NOT NULL,
    PRIMARY KEY (symbol, open_time)
);
