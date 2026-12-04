package com.pis.cryptoexchange.domain.price;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How much missing history is fetched when there is none stored yet.
 */
@ConfigurationProperties("price-history")
record PriceHistoryProperties(Duration backfillPeriod) {
}
