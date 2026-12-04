package com.pis.cryptoexchange.infrastructure.client.price;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@ExtendWith(SoftAssertionsExtension.class)
class BinanceCandleClientTest {

	@Test
	void testFetchMinuteCandles_whenBinanceReturnsKlines_shouldMapEachRowToACandle(final SoftAssertions softly) {
		// given
		final var builder = RestClient.builder();
		final var server = MockRestServiceServer.bindTo(builder).build();
		final var properties = new BinanceProperties(true, URI.create("wss://stream.example"),
				URI.create("https://api.example"), List.of("BTCUSDT"));
		final var client = new BinanceCandleClient(builder, properties, Mappers.getMapper(BinancePriceMapper.class));
		server.expect(requestTo("https://api.example/api/v3/klines?symbol=BTCUSDT&interval=1m"
				+ "&startTime=1796385600000&endTime=1796389199999&limit=1000"))
				.andRespond(withSuccess("""
						[[1796385600000, "60100.50", "60250.00", "60010.25", "60123.45", "12.345",
						  1796385659999, "742000.1", 308, "6.1", "366000.2", "0"]]
						""", MediaType.APPLICATION_JSON));

		// when
		final var candles = client.fetchMinuteCandles("BTCUSDT", Instant.parse("2026-12-04T12:00:00Z"),
				Instant.parse("2026-12-04T12:59:59.999Z"), 1000);

		// then
		server.verify();
		softly.assertThat(candles).singleElement().satisfies(candle -> {
			softly.assertThat(candle.symbol()).isEqualTo("BTCUSDT");
			softly.assertThat(candle.openTime()).isEqualTo(Instant.parse("2026-12-04T12:00:00Z"));
			softly.assertThat(candle.open()).isEqualByComparingTo("60100.50");
			softly.assertThat(candle.high()).isEqualByComparingTo("60250");
			softly.assertThat(candle.low()).isEqualByComparingTo("60010.25");
			softly.assertThat(candle.close()).isEqualByComparingTo("60123.45");
			softly.assertThat(candle.volume()).isEqualByComparingTo("12.345");
		});
	}
}
