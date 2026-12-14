package com.pis.cryptoexchange.domain.portfolio;

import java.math.BigDecimal;

public record Holding(String symbol, BigDecimal quantity, BigDecimal reservedQuantity, BigDecimal averagePrice) {

	public Holding(final String symbol, final BigDecimal quantity, final BigDecimal averagePrice) {
		this(symbol, quantity, BigDecimal.ZERO, averagePrice);
	}

	public BigDecimal availableQuantity() {
		return quantity.subtract(reservedQuantity);
	}
}
