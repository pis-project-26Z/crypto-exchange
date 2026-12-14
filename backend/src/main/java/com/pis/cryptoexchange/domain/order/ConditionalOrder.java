package com.pis.cryptoexchange.domain.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

public record ConditionalOrder(
		long id,
		long userId,
		String symbol,
		OrderType type,
		@Nullable BigDecimal targetPrice,
		@Nullable BigDecimal stopPrice,
		@Nullable BigDecimal trailPercent,
		@Nullable BigDecimal peakPrice,
		BigDecimal quantity,
		BigDecimal reservedCash,
		BigDecimal reservedQuantity,
		OrderStatus status,
		@Nullable OrderFillTrigger filledTrigger,
		@Nullable BigDecimal filledPrice,
		@Nullable Long tradeId,
		Instant createdAt,
		@Nullable Instant filledAt) {

	private static final BigDecimal HUNDRED = new BigDecimal("100");
	private static final int PRICE_SCALE = 8;

	public ConditionalOrder withId(final long newId) {
		return new ConditionalOrder(newId, userId, symbol, type, targetPrice, stopPrice, trailPercent, peakPrice,
				quantity, reservedCash, reservedQuantity, status, filledTrigger, filledPrice, tradeId, createdAt, filledAt);
	}

	public @Nullable OrderFillTrigger evaluateTrigger(final BigDecimal livePrice) {
		return switch (type) {
			case LIMIT_BUY -> targetPrice != null && livePrice.compareTo(targetPrice) <= 0 ? OrderFillTrigger.LIMIT : null;
			case LIMIT_SELL -> targetPrice != null && livePrice.compareTo(targetPrice) >= 0 ? OrderFillTrigger.LIMIT : null;
			case OCO -> {
				if (targetPrice != null && livePrice.compareTo(targetPrice) >= 0) {
					yield OrderFillTrigger.TAKE_PROFIT;
				}
				if (stopPrice != null && livePrice.compareTo(stopPrice) <= 0) {
					yield OrderFillTrigger.STOP_LOSS;
				}
				yield null;
			}
			case TRAILING_STOP -> stopPrice != null && livePrice.compareTo(stopPrice) <= 0
					? OrderFillTrigger.TRAILING_STOP : null;
		};
	}

	public static BigDecimal trailingStopPrice(final BigDecimal peakPrice, final BigDecimal trailPercent) {
		final var factor = HUNDRED.subtract(trailPercent).divide(HUNDRED, PRICE_SCALE, RoundingMode.HALF_UP);
		return peakPrice.multiply(factor).setScale(PRICE_SCALE, RoundingMode.HALF_UP);
	}
}
