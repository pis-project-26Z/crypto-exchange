package com.pis.cryptoexchange.domain.portfolio;

import java.math.BigDecimal;

public record Holding(String symbol, BigDecimal quantity, BigDecimal averagePrice) {
}
