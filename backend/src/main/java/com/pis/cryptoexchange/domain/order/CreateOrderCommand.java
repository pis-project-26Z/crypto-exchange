package com.pis.cryptoexchange.domain.order;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

public record CreateOrderCommand(
		String symbol,
		OrderType type,
		@Nullable BigDecimal targetPrice,
		@Nullable BigDecimal stopPrice,
		@Nullable BigDecimal trailPercent,
		@Nullable BigDecimal quantity,
		@Nullable BigDecimal amount) {
}
