package com.pis.cryptoexchange.domain.alert;

import java.math.BigDecimal;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

public record PriceAlert(
		long id,
		long userId,
		String symbol,
		AlertCondition condition,
		BigDecimal targetPrice,
		AlertStatus status,
		@Nullable BigDecimal triggeredPrice,
		Instant createdAt,
		@Nullable Instant triggeredAt) {

	public PriceAlert withId(final long newId) {
		return new PriceAlert(newId, userId, symbol, condition, targetPrice, status, triggeredPrice, createdAt, triggeredAt);
	}
}
