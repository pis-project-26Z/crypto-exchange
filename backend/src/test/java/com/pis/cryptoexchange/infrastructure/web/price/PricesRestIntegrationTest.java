package com.pis.cryptoexchange.infrastructure.web.price;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.pis.cryptoexchange.TestClockConfiguration;
import com.pis.cryptoexchange.TestcontainersConfiguration;
import com.pis.cryptoexchange.api.model.CandleListRest;
import com.pis.cryptoexchange.domain.price.Candle;
import com.pis.cryptoexchange.domain.price.Price;
import com.pis.cryptoexchange.infrastructure.web.TestSession;
import com.pis.cryptoexchange.interfaces.ingoing.price.CandleUseCase;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;

import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "binance.enabled=false")
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class})
@ExtendWith(SoftAssertionsExtension.class)
class PricesRestIntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private PriceUseCase priceUseCase;

	@Autowired
	private CandleUseCase candleUseCase;

	@Autowired
	private JsonMapper jsonMapper;

	@Test
	void testStreamPrices_whenLoggedIn_shouldSendCurrentPricesRightAway(final SoftAssertions softly) {
		// given
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("60123.45"), Instant.parse("2026-12-03T12:00:00.100Z")));
		priceUseCase.update(new Price("ETHUSDT", new BigDecimal("1650.25"), Instant.parse("2026-12-03T12:00:00.200Z")));
		final var session = TestSession.loggedIn(mvc).session();

		// when
		final var result = mvc.get().uri("/api/prices/stream")
				.session(session)
				.accept(MediaType.TEXT_EVENT_STREAM)
				.asyncExchange();

		// then
		final var body = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
		softly.assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
		softly.assertThat(result.getResponse().getContentType()).startsWith(MediaType.TEXT_EVENT_STREAM_VALUE);
		softly.assertThat(body).contains("event:price");
		softly.assertThat(body).contains("\"symbol\":\"BTCUSDT\"", "\"price\":60123.45");
		softly.assertThat(body).contains("\"symbol\":\"ETHUSDT\"", "\"price\":1650.25");
	}

	@Test
	void testStreamPrices_whenNotLoggedIn_shouldReturnUnauthorized(final SoftAssertions softly) {
		// when
		final var result = mvc.get().uri("/api/prices/stream").accept(MediaType.TEXT_EVENT_STREAM).exchange();

		// then
		softly.assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
	}

	@Test
	void testGetPriceHistory_whenCandlesStored_shouldReturnTheLastHourOldestFirst(final SoftAssertions softly) {
		// given
		final var now = TestClockConfiguration.NOW;
		candleUseCase.save(candle(now.minusSeconds(2 * 3600), "50000"));
		candleUseCase.save(candle(now.minusSeconds(120), "60000"));
		candleUseCase.save(candle(now.minusSeconds(60), "60100"));
		final var session = TestSession.loggedIn(mvc).session();

		// when
		final var result = mvc.get().uri("/api/prices/ETHUSDT/history?range=HOUR").session(session).exchange();

		// then
		softly.assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
		final var candles = jsonMapper.readValue(result.getResponse().getContentAsByteArray(), CandleListRest.class).getData();
		softly.assertThat(candles).hasSize(2);
		softly.assertThat(candles.getFirst().getClose()).isEqualByComparingTo("60000");
		softly.assertThat(candles.getLast().getClose()).isEqualByComparingTo("60100");
	}

	@Test
	void testGetPriceHistory_whenRangeIsUnknown_shouldReturnBadRequest(final SoftAssertions softly) {
		// given
		final var session = TestSession.loggedIn(mvc).session();

		// when
		final var result = mvc.get().uri("/api/prices/ETHUSDT/history?range=CENTURY").session(session).exchange();

		// then
		softly.assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
	}

	private static Candle candle(final Instant openTime, final String close) {
		final var price = new BigDecimal(close);
		return new Candle("ETHUSDT", openTime, price, price, price, price, BigDecimal.ONE);
	}
}
