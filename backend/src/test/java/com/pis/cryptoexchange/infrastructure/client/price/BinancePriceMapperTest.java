package com.pis.cryptoexchange.infrastructure.client.price;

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
		final var message = jsonMapper.readValue("""
				{
				  "stream": "btcusdt@aggTrade",
				  "data": {
				    "e": "aggTrade", "E": 1764792000123, "s": "BTCUSDT", "a": 12345,
				    "p": "60123.45000000", "q": "0.01200000", "f": 100, "l": 105,
				    "T": 1764792000100, "m": true, "M": true
				  }
				}
				""", BinanceStreamMessage.class);
		final var trade = jsonMapper.treeToValue(Objects.requireNonNull(message.data()), BinanceStreamMessage.AggTrade.class);

		// when
		final var price = mapper.toPrice(trade);

		// then
		softly.assertThat(price.symbol()).isEqualTo("BTCUSDT");
		softly.assertThat(price.price()).isEqualByComparingTo(new BigDecimal("60123.45"));
		softly.assertThat(price.time()).isEqualTo(Instant.ofEpochMilli(1764792000100L));
	}

	@Test
	void testToCandle_whenKlineFromCombinedStream_shouldMapOpenTimeAndPrices(final SoftAssertions softly) {
		// given
		final var message = jsonMapper.readValue("""
				{
				  "stream": "btcusdt@kline_1m",
				  "data": {
				    "e": "kline", "E": 1796385660001, "s": "BTCUSDT",
				    "k": {
				      "t": 1796385600000, "T": 1796385659999, "s": "BTCUSDT", "i": "1m", "f": 100, "L": 200,
				      "o": "60100.50", "c": "60123.45", "h": "60250.00", "l": "60010.25", "v": "12.345",
				      "n": 100, "x": true, "q": "742000.1", "V": "6.1", "Q": "366000.2", "B": "0"
				    }
				  }
				}
				""", BinanceStreamMessage.class);
		final var kline = jsonMapper.treeToValue(Objects.requireNonNull(message.data()), BinanceStreamMessage.KlineEvent.class).kline();

		// when
		final var candle = mapper.toCandle(kline);

		// then
		softly.assertThat(kline.closed()).isTrue();
		softly.assertThat(candle.symbol()).isEqualTo("BTCUSDT");
		softly.assertThat(candle.openTime()).isEqualTo(Instant.parse("2026-12-04T12:00:00Z"));
		softly.assertThat(candle.open()).isEqualByComparingTo("60100.50");
		softly.assertThat(candle.high()).isEqualByComparingTo("60250");
		softly.assertThat(candle.low()).isEqualByComparingTo("60010.25");
		softly.assertThat(candle.close()).isEqualByComparingTo("60123.45");
		softly.assertThat(candle.volume()).isEqualByComparingTo("12.345");
	}

	@Test
	void testReadValue_whenMessageHasNoStream_shouldHaveNoData(final SoftAssertions softly) {
		// when
		final var message = jsonMapper.readValue("""
				{"e": "serverShutdown", "E": 1764792000123}
				""", BinanceStreamMessage.class);

		// then
		softly.assertThat(message.stream()).isNull();
		softly.assertThat(message.data()).isNull();
	}
}
