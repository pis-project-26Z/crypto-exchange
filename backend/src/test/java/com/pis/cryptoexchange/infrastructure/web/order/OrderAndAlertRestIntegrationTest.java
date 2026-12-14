package com.pis.cryptoexchange.infrastructure.web.order;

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
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.pis.cryptoexchange.TestClockConfiguration;
import com.pis.cryptoexchange.TestcontainersConfiguration;
import com.pis.cryptoexchange.api.model.AlertStatusRest;
import com.pis.cryptoexchange.api.model.ErrorRest;
import com.pis.cryptoexchange.api.model.OrderFillTriggerRest;
import com.pis.cryptoexchange.api.model.OrderListRest;
import com.pis.cryptoexchange.api.model.OrderRest;
import com.pis.cryptoexchange.api.model.OrderStatusRest;
import com.pis.cryptoexchange.api.model.PortfolioRest;
import com.pis.cryptoexchange.api.model.PriceAlertListRest;
import com.pis.cryptoexchange.api.model.PriceAlertRest;
import com.pis.cryptoexchange.api.model.TradeListRest;
import com.pis.cryptoexchange.domain.price.Price;
import com.pis.cryptoexchange.infrastructure.web.TestSession;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;

import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "binance.enabled=false")
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class})
@ExtendWith(SoftAssertionsExtension.class)
class OrderAndAlertRestIntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private PriceUseCase priceUseCase;

	@Autowired
	private JsonMapper jsonMapper;

	@Test
	void testLimitBuyLifecycle_whenFilledBelowLimit_shouldCreateTradeAndRefundSurplusCash(final SoftAssertions softly) {
		// given
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("60000"), Instant.now()));
		final var session = TestSession.loggedIn(mvc);

		// when: place LIMIT_BUY for 0.1 BTC at $58,000 (reserves 5800 + 5.80 fee = 5805.80)
		final var create = post(session, "/api/orders", """
				{"symbol": "BTCUSDT", "type": "LIMIT_BUY", "targetPrice": 58000, "quantity": 0.1}
				""");
		softly.assertThat(status(create)).isEqualTo(HttpStatus.CREATED);
		final var createdOrder = body(create, OrderRest.class);
		softly.assertThat(createdOrder.getStatus()).isEqualTo(OrderStatusRest.OPEN);
		softly.assertThat(createdOrder.getReservedCash()).isEqualByComparingTo("5805.80");

		// then: portfolio reflects available vs reserved cash
		final var portfolioBefore = body(get(session, "/api/portfolio"), PortfolioRest.class);
		softly.assertThat(portfolioBefore.getCash()).isEqualByComparingTo("94194.20");
		softly.assertThat(portfolioBefore.getReservedCash()).isEqualByComparingTo("5805.80");

		// when: price drops to $57,000 (fills below limit; actual cost = 5700 + 5.70 = 5705.70, refund = 100.10)
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("57000"), Instant.now()));

		// then: order is filled, holding created, surplus refunded, trade logged
		final var orders = body(get(session, "/api/orders?symbol=BTCUSDT"), OrderListRest.class);
		softly.assertThat(orders.getData()).singleElement().satisfies(order -> {
			softly.assertThat(order.getStatus()).isEqualTo(OrderStatusRest.FILLED);
			softly.assertThat(order.getFilledTrigger()).isEqualTo(OrderFillTriggerRest.LIMIT);
			softly.assertThat(order.getFilledPrice()).isEqualByComparingTo("57000");
			softly.assertThat(order.getTradeId()).isNotNull();
		});
		final var portfolioAfter = body(get(session, "/api/portfolio"), PortfolioRest.class);
		softly.assertThat(portfolioAfter.getCash()).isEqualByComparingTo("94294.30");
		softly.assertThat(portfolioAfter.getReservedCash()).isEqualByComparingTo("0");
		softly.assertThat(portfolioAfter.getHoldings()).singleElement().satisfies(holding -> {
			softly.assertThat(holding.getQuantity()).isEqualByComparingTo("0.1");
			softly.assertThat(holding.getAveragePrice()).isEqualByComparingTo("57057");
		});
		final var trades = body(get(session, "/api/trades"), TradeListRest.class);
		softly.assertThat(trades.getData()).hasSize(1);
	}

	@Test
	void testOcoOrder_shouldProtectFullHoldingWithSingleReservationAndFillOnTakeProfit(final SoftAssertions softly) {
		// given: user owns 0.1 BTC bought at $60,000
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("60000"), Instant.now()));
		final var session = TestSession.loggedIn(mvc);
		softly.assertThat(status(post(session, "/api/trades", """
				{"symbol": "BTCUSDT", "side": "BUY", "quantity": 0.1}
				"""))).isEqualTo(HttpStatus.CREATED);

		// when: place ONE OCO protecting 100% of 0.1 BTC (TP $65,000, SL $55,000)
		final var oco = post(session, "/api/orders", """
				{"symbol": "BTCUSDT", "type": "OCO", "targetPrice": 65000, "stopPrice": 55000, "quantity": 0.1}
				""");
		softly.assertThat(status(oco)).isEqualTo(HttpStatus.CREATED);

		// then: market sell is rejected because all 0.1 BTC is reserved
		final var doubleSell = post(session, "/api/trades", """
				{"symbol": "BTCUSDT", "side": "SELL", "quantity": 0.01}
				""");
		softly.assertThat(status(doubleSell)).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
		softly.assertThat(body(doubleSell, ErrorRest.class).getCode()).isEqualTo("INSUFFICIENT_HOLDINGS");

		// when: price rises to $66,000 -> Take-Profit leg executes and closes OCO
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("66000"), Instant.now()));

		final var orders = body(get(session, "/api/orders?symbol=BTCUSDT&status=FILLED"), OrderListRest.class);
		softly.assertThat(orders.getData()).singleElement().satisfies(order -> {
			softly.assertThat(order.getFilledTrigger()).isEqualTo(OrderFillTriggerRest.TAKE_PROFIT);
			softly.assertThat(order.getFilledPrice()).isEqualByComparingTo("66000");
		});
		final var portfolio = body(get(session, "/api/portfolio"), PortfolioRest.class);
		softly.assertThat(portfolio.getHoldings()).isEmpty();
	}

	@Test
	void testTrailingStop_shouldFollowNewHighsAndSellOnPullback(final SoftAssertions softly) {
		// given: user owns 1 ETH bought at $3,000
		priceUseCase.update(new Price("ETHUSDT", new BigDecimal("3000"), Instant.now()));
		final var session = TestSession.loggedIn(mvc);
		softly.assertThat(status(post(session, "/api/trades", """
				{"symbol": "ETHUSDT", "side": "BUY", "quantity": 1}
				"""))).isEqualTo(HttpStatus.CREATED);

		// when: place 5% trailing stop -> initial peak $3,000, stop $2,850
		final var trailing = post(session, "/api/orders", """
				{"symbol": "ETHUSDT", "type": "TRAILING_STOP", "trailPercent": 5, "quantity": 1}
				""");
		softly.assertThat(status(trailing)).isEqualTo(HttpStatus.CREATED);
		softly.assertThat(body(trailing, OrderRest.class).getPeakPrice()).isEqualByComparingTo("3000");
		softly.assertThat(body(trailing, OrderRest.class).getStopPrice()).isEqualByComparingTo("2850");

		// when: ETH climbs to $4,000 -> peak becomes $4,000, stop moves up to $3,800
		priceUseCase.update(new Price("ETHUSDT", new BigDecimal("4000"), Instant.now()));
		final var openAfterRally = body(get(session, "/api/orders?symbol=ETHUSDT&status=OPEN"), OrderListRest.class);
		softly.assertThat(openAfterRally.getData()).singleElement().satisfies(order -> {
			softly.assertThat(order.getPeakPrice()).isEqualByComparingTo("4000");
			softly.assertThat(order.getStopPrice()).isEqualByComparingTo("3800");
		});

		// when: ETH pulls back to $3,790 (below $3,800) -> fills with profit!
		priceUseCase.update(new Price("ETHUSDT", new BigDecimal("3790"), Instant.now()));
		final var filled = body(get(session, "/api/orders?symbol=ETHUSDT&status=FILLED"), OrderListRest.class);
		softly.assertThat(filled.getData()).singleElement().satisfies(order -> {
			softly.assertThat(order.getFilledTrigger()).isEqualTo(OrderFillTriggerRest.TRAILING_STOP);
			softly.assertThat(order.getFilledPrice()).isEqualByComparingTo("3790");
		});
	}

	@Test
	void testPriceAlerts_whenTargetCrossed_shouldMarkTriggeredAndAllowDelete(final SoftAssertions softly) {
		priceUseCase.update(new Price("ETHUSDT", new BigDecimal("3000"), Instant.now()));
		final var session = TestSession.loggedIn(mvc);

		final var createdRes = post(session, "/api/alerts", """
				{"symbol": "ETHUSDT", "condition": "ABOVE", "targetPrice": 3200}
				""");
		softly.assertThat(status(createdRes)).isEqualTo(HttpStatus.CREATED);
		final var alert = body(createdRes, PriceAlertRest.class);
		softly.assertThat(alert.getStatus()).isEqualTo(AlertStatusRest.ACTIVE);

		priceUseCase.update(new Price("ETHUSDT", new BigDecimal("3250"), Instant.now()));

		final var alerts = body(get(session, "/api/alerts?symbol=ETHUSDT"), PriceAlertListRest.class);
		softly.assertThat(alerts.getData()).singleElement().satisfies(found -> {
			softly.assertThat(found.getStatus()).isEqualTo(AlertStatusRest.TRIGGERED);
			softly.assertThat(found.getTriggeredPrice()).isEqualByComparingTo("3250");
			softly.assertThat(found.getTriggeredAt()).isNotNull();
		});

		softly.assertThat(status(delete(session, "/api/alerts/" + alert.getId()))).isEqualTo(HttpStatus.NO_CONTENT);
		softly.assertThat(status(delete(session, "/api/alerts/" + alert.getId()))).isEqualTo(HttpStatus.NOT_FOUND);
		softly.assertThat(status(post(session, "/api/alerts", """
				{"symbol": "ETHUSDT", "condition": "BELOW", "targetPrice": 0}
				"""))).isEqualTo(HttpStatus.BAD_REQUEST);
	}

	@Test
	void testCancelAndStopLossLegAndErrors_shouldHandleFullOrderErrorMatrix(final SoftAssertions softly) {
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("60000"), Instant.now()));
		final var session = TestSession.loggedIn(mvc);
		softly.assertThat(status(post(session, "/api/trades", """
				{"symbol": "BTCUSDT", "side": "BUY", "quantity": 0.2}
				"""))).isEqualTo(HttpStatus.CREATED);

		// Cancel an open LIMIT_BUY -> 204 and refund cash
		final var limitBuy = body(post(session, "/api/orders", """
				{"symbol": "BTCUSDT", "type": "LIMIT_BUY", "targetPrice": 50000, "quantity": 0.1}
				"""), OrderRest.class);
		softly.assertThat(status(delete(session, "/api/orders/" + limitBuy.getId()))).isEqualTo(HttpStatus.NO_CONTENT);
		// Cancelling again -> 409 ORDER_NOT_OPEN; unknown id -> 404 ORDER_NOT_FOUND
		softly.assertThat(status(delete(session, "/api/orders/" + limitBuy.getId()))).isEqualTo(HttpStatus.CONFLICT);
		softly.assertThat(status(delete(session, "/api/orders/999999"))).isEqualTo(HttpStatus.NOT_FOUND);

		// Partial OCO sell fills on STOP_LOSS leg, keeping remaining 0.1 BTC holding
		final var oco = body(post(session, "/api/orders", """
				{"symbol": "BTCUSDT", "type": "OCO", "targetPrice": 70000, "stopPrice": 55000, "quantity": 0.1}
				"""), OrderRest.class);
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("54000"), Instant.now()));

		final var filled = body(get(session, "/api/orders?symbol=BTCUSDT&status=FILLED"), OrderListRest.class);
		softly.assertThat(filled.getData()).anySatisfy(order -> {
			softly.assertThat(order.getId()).isEqualTo(oco.getId());
			softly.assertThat(order.getFilledTrigger()).isEqualTo(OrderFillTriggerRest.STOP_LOSS);
		});
		final var portfolio = body(get(session, "/api/portfolio"), PortfolioRest.class);
		softly.assertThat(portfolio.getHoldings()).singleElement().satisfies(holding ->
				softly.assertThat(holding.getQuantity()).isEqualByComparingTo("0.1"));
	}

	@Test
	void testOrdersAndAlertsPaginationAndFilters_shouldTraverseCursorsAndFilterByStatus(final SoftAssertions softly) {
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("60000"), Instant.now()));
		priceUseCase.update(new Price("ETHUSDT", new BigDecimal("3000"), Instant.now()));
		final var session = TestSession.loggedIn(mvc);

		// Create 3 orders and cancel the first one
		final var o1 = body(post(session, "/api/orders", """
				{"symbol": "BTCUSDT", "type": "LIMIT_BUY", "targetPrice": 50000, "quantity": 0.01}
				"""), OrderRest.class);
		final var o2 = body(post(session, "/api/orders", """
				{"symbol": "ETHUSDT", "type": "LIMIT_BUY", "targetPrice": 2500, "quantity": 0.1}
				"""), OrderRest.class);
		final var o3 = body(post(session, "/api/orders", """
				{"symbol": "BTCUSDT", "type": "LIMIT_BUY", "targetPrice": 49000, "quantity": 0.01}
				"""), OrderRest.class);
		softly.assertThat(status(delete(session, "/api/orders/" + o1.getId()))).isEqualTo(HttpStatus.NO_CONTENT);

		// Paginate orders (limit=2 -> [o3, o2], then [o1])
		final var orderPage1 = body(get(session, "/api/orders?limit=2"), OrderListRest.class);
		softly.assertThat(orderPage1.getData()).extracting(OrderRest::getId).containsExactly(o3.getId(), o2.getId());
		softly.assertThat(orderPage1.getPage().getHasMore()).isTrue();
		final var orderPage2 = body(get(session, "/api/orders?limit=2&cursor=" + orderPage1.getPage().getNextCursor()),
				OrderListRest.class);
		softly.assertThat(orderPage2.getData()).extracting(OrderRest::getId).containsExactly(o1.getId());
		softly.assertThat(orderPage2.getPage().getHasMore()).isFalse();

		// Create 3 alerts (2 ACTIVE, 1 TRIGGERED)
		final var a1 = body(post(session, "/api/alerts", """
				{"symbol": "BTCUSDT", "condition": "ABOVE", "targetPrice": 61000}
				"""), PriceAlertRest.class);
		final var a2 = body(post(session, "/api/alerts", """
				{"symbol": "ETHUSDT", "condition": "BELOW", "targetPrice": 2500}
				"""), PriceAlertRest.class);
		final var a3 = body(post(session, "/api/alerts", """
				{"symbol": "BTCUSDT", "condition": "BELOW", "targetPrice": 50000}
				"""), PriceAlertRest.class);
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("62000"), Instant.now())); // triggers a1

		// Paginate all alerts
		final var alertPage1 = body(get(session, "/api/alerts?limit=2"), PriceAlertListRest.class);
		softly.assertThat(alertPage1.getData()).extracting(PriceAlertRest::getId).containsExactly(a3.getId(), a2.getId());
		softly.assertThat(alertPage1.getPage().getHasMore()).isTrue();
		final var alertPage2 = body(get(session, "/api/alerts?limit=2&cursor=" + alertPage1.getPage().getNextCursor()),
				PriceAlertListRest.class);
		softly.assertThat(alertPage2.getData()).extracting(PriceAlertRest::getId).containsExactly(a1.getId());
		softly.assertThat(alertPage2.getPage().getHasMore()).isFalse();

		// Filter alerts by symbol + status
		final var activeBtcAlerts = body(get(session, "/api/alerts?symbol=BTCUSDT&status=ACTIVE"), PriceAlertListRest.class);
		softly.assertThat(activeBtcAlerts.getData()).extracting(PriceAlertRest::getId).containsExactly(a3.getId());
		final var triggeredBtcAlerts = body(get(session, "/api/alerts?symbol=BTCUSDT&status=TRIGGERED"), PriceAlertListRest.class);
		softly.assertThat(triggeredBtcAlerts.getData()).extracting(PriceAlertRest::getId).containsExactly(a1.getId());

		// Validation errors on invalid status / cursor / limit
		softly.assertThat(status(get(session, "/api/orders?status=WRONG"))).isEqualTo(HttpStatus.BAD_REQUEST);
		softly.assertThat(status(get(session, "/api/alerts?status=WRONG"))).isEqualTo(HttpStatus.BAD_REQUEST);
		softly.assertThat(status(get(session, "/api/orders?limit=0"))).isEqualTo(HttpStatus.BAD_REQUEST);
		softly.assertThat(status(get(session, "/api/alerts?cursor=bad"))).isEqualTo(HttpStatus.BAD_REQUEST);
	}

	@Test
	void testNotificationStream_shouldRequireAuthenticationAndOpenSseStream(final SoftAssertions softly) {
		softly.assertThat(status(mvc.get().uri("/api/notifications/stream").accept(MediaType.TEXT_EVENT_STREAM).exchange()))
				.isEqualTo(HttpStatus.UNAUTHORIZED);

		final var session = TestSession.loggedIn(mvc);
		final var result = mvc.get().uri("/api/notifications/stream")
				.session(session.session())
				.accept(MediaType.TEXT_EVENT_STREAM)
				.asyncExchange();

		softly.assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
		softly.assertThat(result.getResponse().getContentType()).startsWith(MediaType.TEXT_EVENT_STREAM_VALUE);
		softly.assertThat(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8))
				.contains(":connected");
	}

	private MvcTestResult get(final TestSession session, final String uri) {
		return mvc.get().uri(uri).session(session.session()).exchange();
	}

	private MvcTestResult post(final TestSession session, final String uri, final String json) {
		return mvc.post().uri(uri)
				.session(session.session())
				.cookie(session.csrfToken())
				.header(TestSession.CSRF_HEADER, session.csrfToken().getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content(json)
				.exchange();
	}

	private MvcTestResult delete(final TestSession session, final String uri) {
		return mvc.delete().uri(uri)
				.session(session.session())
				.cookie(session.csrfToken())
				.header(TestSession.CSRF_HEADER, session.csrfToken().getValue())
				.exchange();
	}

	private <T> T body(final MvcTestResult result, final Class<T> type) {
		return jsonMapper.readValue(result.getResponse().getContentAsByteArray(), type);
	}

	private static HttpStatus status(final MvcTestResult result) {
		return HttpStatus.valueOf(result.getResponse().getStatus());
	}
}
