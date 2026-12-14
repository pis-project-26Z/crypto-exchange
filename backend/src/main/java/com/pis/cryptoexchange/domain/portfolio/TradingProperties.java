package com.pis.cryptoexchange.domain.portfolio;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Quantity steps are keyed by symbol; only these symbols can be traded.
 */
@ConfigurationProperties("trading")
public record TradingProperties(BigDecimal startingBalance, BigDecimal feeRate, Map<String, BigDecimal> quantitySteps) {
}
