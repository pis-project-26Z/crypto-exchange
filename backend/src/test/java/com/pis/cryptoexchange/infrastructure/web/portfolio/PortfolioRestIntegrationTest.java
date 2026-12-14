package com.pis.cryptoexchange.infrastructure.web.portfolio;

import java.math.BigDecimal;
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
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.pis.cryptoexchange.TestClockConfiguration;
import com.pis.cryptoexchange.TestcontainersConfiguration;
import com.pis.cryptoexchange.api.model.ErrorRest;
import com.pis.cryptoexchange.api.model.PortfolioRest;
import com.pis.cryptoexchange.api.model.TradeListRest;
import com.pis.cryptoexchange.api.model.TradeRest;
import com.pis.cryptoexchange.api.model.TradeSideRest;
import com.pis.cryptoexchange.domain.price.Price;
import com.pis.cryptoexchange.infrastructure.web.TestSession;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;

import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "binance.enabled=false")
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class})
@ExtendWith(SoftAssertionsExtension.class)
class PortfolioRestIntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private PriceUseCase priceUseCase;

	@Autowired
	private JsonMapper jsonMapper;

	@Test
	void testGetPortfolio_whenUserIsNew_shouldHaveStartingCashAndNoHoldings(final SoftAssertions softly) {
		// given
		final var session = TestSession.loggedIn(mvc);

		// when
		final var result = mvc.get().uri("/api/portfolio").session(session.session()).exchange();

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.OK);
		final var portfolio = body(result, PortfolioRest.class);
		softly.assertThat(portfolio.getCash()).isEqualByComparingTo("100000");
		softly.assertThat(portfolio.getHoldings()).isEmpty();
	}

	@Test
	void testCreateTrade_whenBuyingAndSelling_shouldUpdatePortfolioAndHistory(final SoftAssertions softly) {
		// given
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("60000"), Instant.now()));
		final var session = TestSession.loggedIn(mvc);

		// when
		final var buy = trade(session, """
				{"symbol": "BTCUSDT", "side": "BUY", "amount": 6000}
				""");
		final var sell = trade(session, """
				{"symbol": "BTCUSDT", "side": "SELL", "quantity": 0.04}
				""");

		// then
		softly.assertThat(status(buy)).isEqualTo(HttpStatus.CREATED);
		softly.assertThat(body(buy, TradeRest.class).getQuantity()).isEqualByComparingTo("0.1");
		softly.assertThat(body(buy, TradeRest.class).getExecutedAt().toInstant()).isEqualTo(TestClockConfiguration.NOW);
		softly.assertThat(status(sell)).isEqualTo(HttpStatus.CREATED);
		softly.assertThat(body(sell, TradeRest.class).getRealizedProfit()).isEqualByComparingTo("-4.80");
		final var portfolio = body(mvc.get().uri("/api/portfolio").session(session.session()).exchange(), PortfolioRest.class);
		softly.assertThat(portfolio.getCash()).isEqualByComparingTo("96391.60");
		softly.assertThat(portfolio.getHoldings()).singleElement().satisfies(holding -> {
			softly.assertThat(holding.getSymbol()).isEqualTo("BTCUSDT");
			softly.assertThat(holding.getQuantity()).isEqualByComparingTo("0.06");
			softly.assertThat(holding.getAveragePrice()).isEqualByComparingTo("60060");
		});
		final var trades = body(mvc.get().uri("/api/trades").session(session.session()).exchange(), TradeListRest.class);
		softly.assertThat(trades.getData()).extracting(TradeRest::getSide).containsExactly(TradeSideRest.SELL, TradeSideRest.BUY);
		softly.assertThat(trades.getPage().getLimit()).isEqualTo(20);
		softly.assertThat(trades.getPage().getHasMore()).isFalse();
		softly.assertThat(trades.getPage().getNextCursor()).isNull();
	}

	@Test
	void testGetTrades_whenPaginatedAndFiltered_shouldTraversePagesAndRejectInvalidParams(final SoftAssertions softly) {
		// given
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("60000"), Instant.now()));
		priceUseCase.update(new Price("ETHUSDT", new BigDecimal("3000"), Instant.now()));
		final var session = TestSession.loggedIn(mvc);
		final var t1 = body(trade(session, """
				{"symbol": "BTCUSDT", "side": "BUY", "quantity": 0.1}
				"""), TradeRest.class);
		final var t2 = body(trade(session, """
				{"symbol": "ETHUSDT", "side": "BUY", "quantity": 1}
				"""), TradeRest.class);
		final var t3 = body(trade(session, """
				{"symbol": "BTCUSDT", "side": "SELL", "quantity": 0.05}
				"""), TradeRest.class);

		// when: page 1 with limit=2
		final var page1 = body(mvc.get().uri("/api/trades?limit=2").session(session.session()).exchange(), TradeListRest.class);
		softly.assertThat(page1.getData()).extracting(TradeRest::getId).containsExactly(t3.getId(), t2.getId());
		softly.assertThat(page1.getPage().getHasMore()).isTrue();
		softly.assertThat(page1.getPage().getNextCursor()).isNotBlank();

		// when: page 2 with cursor from page 1
		final var page2 = body(mvc.get().uri("/api/trades?limit=2&cursor=" + page1.getPage().getNextCursor())
				.session(session.session()).exchange(), TradeListRest.class);
		softly.assertThat(page2.getData()).extracting(TradeRest::getId).containsExactly(t1.getId());
		softly.assertThat(page2.getPage().getHasMore()).isFalse();
		softly.assertThat(page2.getPage().getNextCursor()).isNull();

		// when: filter by symbol and side
		final var btcBuys = body(mvc.get().uri("/api/trades?symbol=BTCUSDT&side=BUY")
				.session(session.session()).exchange(), TradeListRest.class);
		softly.assertThat(btcBuys.getData()).extracting(TradeRest::getId).containsExactly(t1.getId());

		// when: invalid query parameters -> 400 VALIDATION_FAILED
		final var badCursor = mvc.get().uri("/api/trades?cursor=not-valid-cursor").session(session.session()).exchange();
		softly.assertThat(status(badCursor)).isEqualTo(HttpStatus.BAD_REQUEST);
		softly.assertThat(body(badCursor, ErrorRest.class).getCode()).isEqualTo("VALIDATION_FAILED");

		final var badLimit = mvc.get().uri("/api/trades?limit=101").session(session.session()).exchange();
		softly.assertThat(status(badLimit)).isEqualTo(HttpStatus.BAD_REQUEST);
		softly.assertThat(body(badLimit, ErrorRest.class).getCode()).isEqualTo("VALIDATION_FAILED");

		final var badSide = mvc.get().uri("/api/trades?side=INVALID").session(session.session()).exchange();
		softly.assertThat(status(badSide)).isEqualTo(HttpStatus.BAD_REQUEST);
		softly.assertThat(body(badSide, ErrorRest.class).getCode()).isEqualTo("VALIDATION_FAILED");

		final var nonNumericLimit = mvc.get().uri("/api/trades?limit=abc").session(session.session()).exchange();
		softly.assertThat(status(nonNumericLimit)).isEqualTo(HttpStatus.BAD_REQUEST);
		softly.assertThat(body(nonNumericLimit, ErrorRest.class).getCode()).isEqualTo("VALIDATION_FAILED");
	}

	@Test
	void testCreateTrade_whenSellingMoreThanHeld_shouldReturnUnprocessable(final SoftAssertions softly) {
		// given
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("60000"), Instant.now()));
		final var session = TestSession.loggedIn(mvc);

		// when
		final var result = trade(session, """
				{"symbol": "BTCUSDT", "side": "SELL", "quantity": 1}
				""");

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
		softly.assertThat(body(result, ErrorRest.class).getCode()).isEqualTo("INSUFFICIENT_HOLDINGS");
	}

	@Test
	void testCreateTrade_whenSymbolIsUnknown_shouldReturnBadRequest(final SoftAssertions softly) {
		// given
		final var session = TestSession.loggedIn(mvc);

		// when
		final var result = trade(session, """
				{"symbol": "DOGEUSDT", "side": "BUY", "quantity": 1}
				""");

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.BAD_REQUEST);
		softly.assertThat(body(result, ErrorRest.class).getCode()).isEqualTo("UNKNOWN_SYMBOL");
	}

	@Test
	void testCreateTrade_whenNoPriceYet_shouldReturnServiceUnavailable(final SoftAssertions softly) {
		// given
		final var session = TestSession.loggedIn(mvc);

		// when
		final var result = trade(session, """
				{"symbol": "SOLUSDT", "side": "BUY", "quantity": 1}
				""");

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		softly.assertThat(body(result, ErrorRest.class).getCode()).isEqualTo("PRICE_UNAVAILABLE");
	}

	@Test
	void testGetPortfolio_whenNotLoggedIn_shouldReturnUnauthorized(final SoftAssertions softly) {
		// when
		final var result = mvc.get().uri("/api/portfolio").exchange();

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	private MvcTestResult trade(final TestSession session, final String json) {
		return mvc.post().uri("/api/trades")
				.session(session.session())
				.cookie(session.csrfToken())
				.header(TestSession.CSRF_HEADER, session.csrfToken().getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content(json)
				.exchange();
	}

	private <T> T body(final MvcTestResult result, final Class<T> type) {
		return jsonMapper.readValue(result.getResponse().getContentAsByteArray(), type);
	}

	private static HttpStatus status(final MvcTestResult result) {
		return HttpStatus.valueOf(result.getResponse().getStatus());
	}
}
