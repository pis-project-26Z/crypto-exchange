package com.pis.cryptoexchange.domain.portfolio;

import java.math.BigDecimal;
import java.util.List;

public record Portfolio(BigDecimal cash, BigDecimal reservedCash, List<Holding> holdings) {

	public Portfolio(final BigDecimal cash, final List<Holding> holdings) {
		this(cash, BigDecimal.ZERO, holdings);
	}
}
