package com.pis.cryptoexchange.infrastructure.client.binance;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(SoftAssertionsExtension.class)
class BinancePriceMapperTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();
	private final BinancePriceMapper mapper = Mappers.getMapper(BinancePriceMapper.class);

	@Test
	void testToPrice_whenAggTradeFromCombinedStream_shouldMapSymbolPriceAndTradeTime(final SoftAssertions softly) {
		// given
		final var json = """
				{
				  "stream": "btcusdt@aggTrade",
				  "data": {
				    "e": "aggTrade", "E": 1764792000123, "s": "BTCUSDT", "a": 12345,
				    "p": "60123.45000000", "q": "0.01200000", "f": 100, "l": 105,
				    "T": 1764792000100, "m": true, "M": true
				  }
				}
				""";
		final var trade = Objects.requireNonNull(jsonMapper.readValue(json, BinanceStreamMessage.class).data());

		// when
		final var price = mapper.toPrice(trade);

		// then
		softly.assertThat(price.symbol()).isEqualTo("BTCUSDT");
		softly.assertThat(price.price()).isEqualByComparingTo(new BigDecimal("60123.45"));
		softly.assertThat(price.time()).isEqualTo(Instant.ofEpochMilli(1764792000100L));
	}

	@Test
	void testReadValue_whenMessageIsNotATrade_shouldHaveNoTradeData(final SoftAssertions softly) {
		// given
		final var json = """
				{"e": "serverShutdown", "E": 1764792000123}
				""";

		// when
		final var message = jsonMapper.readValue(json, BinanceStreamMessage.class);

		// then
		softly.assertThat(message.data()).isNull();
	}
}
