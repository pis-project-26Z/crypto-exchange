package com.pis.cryptoexchange.domain.price;

import java.math.BigDecimal;
import java.time.Instant;

public record Price(String symbol, BigDecimal price, Instant time) {
}
