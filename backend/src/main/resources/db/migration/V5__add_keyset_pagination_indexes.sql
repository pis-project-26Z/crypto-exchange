DROP INDEX trades_user_id_executed_at_idx;
CREATE INDEX trades_user_id_executed_at_id_idx
    ON trades (user_id, executed_at DESC, id DESC);
CREATE INDEX trades_user_id_symbol_executed_at_id_idx
    ON trades (user_id, symbol, executed_at DESC, id DESC);

DROP INDEX orders_user_id_created_at_idx;
CREATE INDEX orders_user_id_created_at_id_idx
    ON orders (user_id, created_at DESC, id DESC);
CREATE INDEX orders_user_id_symbol_status_created_at_id_idx
    ON orders (user_id, symbol, status, created_at DESC, id DESC);

DROP INDEX price_alerts_user_id_created_at_idx;
CREATE INDEX price_alerts_user_id_created_at_id_idx
    ON price_alerts (user_id, created_at DESC, id DESC);
CREATE INDEX price_alerts_user_id_symbol_status_created_at_id_idx
    ON price_alerts (user_id, symbol, status, created_at DESC, id DESC);
