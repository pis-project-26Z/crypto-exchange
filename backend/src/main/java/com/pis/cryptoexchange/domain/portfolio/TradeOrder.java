package com.pis.cryptoexchange.domain.portfolio;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/**
 * Exactly one of quantity (of the currency) and amount (dollars before the fee) is set.
 */
public record TradeOrder(String symbol, TradeSide side, @Nullable BigDecimal quantity, @Nullable BigDecimal amount) {
}
