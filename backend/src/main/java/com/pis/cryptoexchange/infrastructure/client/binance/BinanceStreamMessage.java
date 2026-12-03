package com.pis.cryptoexchange.infrastructure.client.binance;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A message from Binance's combined stream. Binance uses one-letter field names,
 * and sends other events (e.g. serverShutdown) on the same connection, so data may be missing.
 */
record BinanceStreamMessage(@Nullable String stream, @Nullable AggTrade data) {

	record AggTrade(
			@JsonProperty("e") @Nullable String eventType,
			@JsonProperty("s") String symbol,
			@JsonProperty("p") BigDecimal price,
			@JsonProperty("T") long tradeTime) {
	}
}
