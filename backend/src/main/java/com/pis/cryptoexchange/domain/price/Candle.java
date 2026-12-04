package com.pis.cryptoexchange.domain.price;

import java.math.BigDecimal;
import java.time.Instant;

public record Candle(
		String symbol,
		Instant openTime,
		BigDecimal open,
		BigDecimal high,
		BigDecimal low,
		BigDecimal close,
		BigDecimal volume) {
}
