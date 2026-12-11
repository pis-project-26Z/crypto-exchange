package com.pis.cryptoexchange.infrastructure.client.price;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonProperty;

import tools.jackson.databind.JsonNode;

/**
 * A message from Binance's combined stream. Binance uses one-letter field names. The stream name tells which kind
 * of event the data is; other events (e.g. serverShutdown) come without a stream and data.
 */
record BinanceStreamMessage(@Nullable String stream, @Nullable JsonNode data) {

	record AggTrade(
			@JsonProperty("s") String symbol,
			@JsonProperty("p") BigDecimal price,
			@JsonProperty("T") long tradeTime) {
	}

	record KlineEvent(@JsonProperty("k") Kline kline) {
	}

	record Kline(
			@JsonProperty("s") String symbol,
			@JsonProperty("t") long openTime,
			@JsonProperty("o") BigDecimal open,
			@JsonProperty("h") BigDecimal high,
			@JsonProperty("l") BigDecimal low,
			@JsonProperty("c") BigDecimal close,
			@JsonProperty("v") BigDecimal volume,
			@JsonProperty("x") boolean closed) {
	}
}
