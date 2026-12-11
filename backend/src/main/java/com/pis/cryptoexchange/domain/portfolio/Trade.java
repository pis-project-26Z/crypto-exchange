package com.pis.cryptoexchange.domain.portfolio;

import java.math.BigDecimal;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

public record Trade(
		long id,
		String symbol,
		TradeSide side,
		BigDecimal quantity,
		BigDecimal price,
		BigDecimal value,
		BigDecimal fee,
		@Nullable BigDecimal realizedProfit,
		Instant executedAt) {

	public Trade withId(final long newId) {
		return new Trade(newId, symbol, side, quantity, price, value, fee, realizedProfit, executedAt);
	}
}
