package com.pis.cryptoexchange.domain.order;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pis.cryptoexchange.domain.notification.UserNotification;
import com.pis.cryptoexchange.domain.portfolio.AmountTooSmallException;
import com.pis.cryptoexchange.domain.portfolio.Holding;
import com.pis.cryptoexchange.domain.portfolio.InsufficientFundsException;
import com.pis.cryptoexchange.domain.portfolio.InsufficientHoldingsException;
import com.pis.cryptoexchange.domain.portfolio.InvalidOrderException;
import com.pis.cryptoexchange.domain.portfolio.PriceUnavailableException;
import com.pis.cryptoexchange.domain.portfolio.Trade;
import com.pis.cryptoexchange.domain.portfolio.TradeSide;
import com.pis.cryptoexchange.domain.portfolio.TradingProperties;
import com.pis.cryptoexchange.domain.portfolio.UnknownSymbolException;
import com.pis.cryptoexchange.domain.price.Price;
import com.pis.cryptoexchange.domain.price.PriceUpdatedEvent;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;
import com.pis.cryptoexchange.interfaces.outgoing.notification.NotificationPublisher;
import com.pis.cryptoexchange.interfaces.outgoing.order.OrderRepository;
import com.pis.cryptoexchange.interfaces.outgoing.portfolio.PortfolioRepository;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@ExtendWith({MockitoExtension.class, SoftAssertionsExtension.class})
class OrderServiceTest {

	private static final long USER_ID = 1L;
	private static final String BTC = "BTCUSDT";
	private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");
	private static final TradingProperties PROPERTIES = new TradingProperties(
			new BigDecimal("100000"), new BigDecimal("0.001"), Map.of(BTC, new BigDecimal("0.00001")));

	@Mock
	private OrderRepository orderRepository;

	@Mock
	private PortfolioRepository portfolioRepository;

	@Mock
	private PriceUseCase priceUseCase;

	@Mock
	private OrderFillExecutor orderFillExecutor;

	@Mock
	private NotificationPublisher notificationPublisher;

	private OrderService orderService;

	@BeforeEach
	void setUp() {
		orderService = new OrderService(orderRepository, portfolioRepository, priceUseCase, orderFillExecutor,
				notificationPublisher, PROPERTIES, Clock.fixed(NOW, ZoneOffset.UTC), new SimpleMeterRegistry());
	}

	@Test
	void testPlace_whenLimitBuyByQuantity_shouldReserveCashIncludingFee(final SoftAssertions softly) {
		// given
		when(portfolioRepository.lockCash(USER_ID)).thenReturn(new BigDecimal("10000.00"));
		when(orderRepository.create(any())).thenAnswer(call -> call.<ConditionalOrder>getArgument(0).withId(12L));

		// when
		final var order = orderService.place(USER_ID, new CreateOrderCommand(
				BTC, OrderType.LIMIT_BUY, new BigDecimal("58000"), null, null, new BigDecimal("0.1"), null));

		// then
		softly.assertThat(order.id()).isEqualTo(12L);
		softly.assertThat(order.reservedCash()).isEqualByComparingTo("5805.80");
		softly.assertThat(order.reservedQuantity()).isEqualByComparingTo("0");
		softly.assertThat(order.status()).isEqualTo(OrderStatus.OPEN);
		final var cashCaptor = ArgumentCaptor.forClass(BigDecimal.class);
		verify(portfolioRepository).updateCash(eq(USER_ID), cashCaptor.capture());
		softly.assertThat(cashCaptor.getValue()).isEqualByComparingTo("4194.20");
	}

	@Test
	void testPlace_whenOco_shouldValidateStopBelowTakeProfitAndReserveOnce(final SoftAssertions softly) {
		// given
		when(portfolioRepository.lockCash(USER_ID)).thenReturn(new BigDecimal("1000.00"));
		when(portfolioRepository.findHolding(USER_ID, BTC))
				.thenReturn(Optional.of(new Holding(BTC, new BigDecimal("0.1"), BigDecimal.ZERO, new BigDecimal("60000"))));
		when(orderRepository.create(any())).thenAnswer(call -> call.<ConditionalOrder>getArgument(0).withId(20L));

		// when: invalid OCO (stop >= target)
		softly.assertThatThrownBy(() -> orderService.place(USER_ID, new CreateOrderCommand(
				BTC, OrderType.OCO, new BigDecimal("55000"), new BigDecimal("60000"), null, new BigDecimal("0.1"), null)))
				.isInstanceOf(InvalidOrderException.class);

		// when: valid OCO on 100% of holding
		final var oco = orderService.place(USER_ID, new CreateOrderCommand(
				BTC, OrderType.OCO, new BigDecimal("65000"), new BigDecimal("55000"), null, new BigDecimal("0.1"), null));

		// then
		softly.assertThat(oco.targetPrice()).isEqualByComparingTo("65000");
		softly.assertThat(oco.stopPrice()).isEqualByComparingTo("55000");
		softly.assertThat(oco.reservedQuantity()).isEqualByComparingTo("0.1");
	}

	@Test
	void testPlace_whenTrailingStop_shouldRatchetPeakUpwardAndFillOnCallbackDrop(final SoftAssertions softly) {
		// given
		when(priceUseCase.findCurrent(BTC)).thenReturn(Optional.of(new Price(BTC, new BigDecimal("100000"), NOW)));
		when(portfolioRepository.lockCash(USER_ID)).thenReturn(BigDecimal.ZERO);
		when(portfolioRepository.findHolding(USER_ID, BTC))
				.thenReturn(Optional.of(new Holding(BTC, new BigDecimal("0.1"), BigDecimal.ZERO, new BigDecimal("95000"))));
		when(orderRepository.create(any())).thenAnswer(call -> call.<ConditionalOrder>getArgument(0).withId(30L));

		final var order = orderService.place(USER_ID, new CreateOrderCommand(
				BTC, OrderType.TRAILING_STOP, null, null, new BigDecimal("5"), new BigDecimal("0.1"), null));

		softly.assertThat(order.peakPrice()).isEqualByComparingTo("100000");
		softly.assertThat(order.stopPrice()).isEqualByComparingTo("95000");

		// when: price rallies to 110,000 -> trailing stop ratchets up to 104,500
		orderService.onPriceUpdated(new PriceUpdatedEvent(new Price(BTC, new BigDecimal("110000"), NOW)));
		verify(orderRepository).updateTrailingPeak(eq(30L), eq(new BigDecimal("110000")), eq(new BigDecimal("104500.00000000")));
		verify(orderFillExecutor, never()).tryFill(anyLong(), anyLong(), any());

		// when: price drops to 104,000 (below 104,500) -> triggers fill
		final var trade = new Trade(99L, BTC, TradeSide.SELL, new BigDecimal("0.1"),
				new BigDecimal("104000"), new BigDecimal("10400.00"), new BigDecimal("10.40"), new BigDecimal("889.60"), NOW);
		when(orderFillExecutor.tryFill(30L, USER_ID, new BigDecimal("104000")))
				.thenReturn(Optional.of(new OrderFillExecutor.FilledOrder(order, OrderFillTrigger.TRAILING_STOP, trade)));

		orderService.onPriceUpdated(new PriceUpdatedEvent(new Price(BTC, new BigDecimal("104000"), NOW)));

		// then
		final var notifCaptor = ArgumentCaptor.forClass(UserNotification.class);
		verify(notificationPublisher).publish(eq(USER_ID), notifCaptor.capture());
		softly.assertThat(notifCaptor.getValue()).isInstanceOf(UserNotification.OrderFilled.class);
		softly.assertThat(((UserNotification.OrderFilled) notifCaptor.getValue()).trigger()).isEqualTo(OrderFillTrigger.TRAILING_STOP);
	}

	@Test
	void testPlace_whenValidationOrBalanceFails_shouldThrow(final SoftAssertions softly) {
		// given
		when(portfolioRepository.lockCash(USER_ID)).thenReturn(new BigDecimal("100.00"));
		when(priceUseCase.findCurrent(BTC)).thenReturn(Optional.empty());
		when(portfolioRepository.findHolding(USER_ID, BTC))
				.thenReturn(Optional.of(new Holding(BTC, new BigDecimal("0.1"), new BigDecimal("0.08"), new BigDecimal("60000"))));

		// when & then
		softly.assertThatThrownBy(() -> orderService.place(USER_ID, new CreateOrderCommand(
				"DOGEUSDT", OrderType.LIMIT_BUY, new BigDecimal("1"), null, null, BigDecimal.ONE, null)))
				.isInstanceOf(UnknownSymbolException.class);
		softly.assertThatThrownBy(() -> orderService.place(USER_ID, new CreateOrderCommand(
				BTC, OrderType.LIMIT_BUY, BigDecimal.ZERO, null, null, BigDecimal.ONE, null)))
				.isInstanceOf(InvalidOrderException.class);
		softly.assertThatThrownBy(() -> orderService.place(USER_ID, new CreateOrderCommand(
				BTC, OrderType.TRAILING_STOP, null, null, new BigDecimal("100"), BigDecimal.ONE, null)))
				.isInstanceOf(InvalidOrderException.class);
		softly.assertThatThrownBy(() -> orderService.place(USER_ID, new CreateOrderCommand(
				BTC, OrderType.TRAILING_STOP, null, null, new BigDecimal("2"), BigDecimal.ONE, null)))
				.isInstanceOf(PriceUnavailableException.class);
		softly.assertThatThrownBy(() -> orderService.place(USER_ID, new CreateOrderCommand(
				BTC, OrderType.LIMIT_BUY, new BigDecimal("60000"), null, null, null, new BigDecimal("0.10"))))
				.isInstanceOf(AmountTooSmallException.class);
		softly.assertThatThrownBy(() -> orderService.place(USER_ID, new CreateOrderCommand(
				BTC, OrderType.LIMIT_BUY, new BigDecimal("60000"), null, null, new BigDecimal("0.1"), null)))
				.isInstanceOf(InsufficientFundsException.class);
		softly.assertThatThrownBy(() -> orderService.place(USER_ID, new CreateOrderCommand(
				BTC, OrderType.LIMIT_SELL, new BigDecimal("65000"), null, null, new BigDecimal("0.05"), null)))
				.isInstanceOf(InsufficientHoldingsException.class);
	}

	@Test
	void testCancel_whenOpenLimitBuy_shouldRefundReservedCash(final SoftAssertions softly) {
		// given
		final var openOrder = new ConditionalOrder(
				5L, USER_ID, BTC, OrderType.LIMIT_BUY, new BigDecimal("58000"), null, null, null,
				new BigDecimal("0.1"), new BigDecimal("5805.80"), BigDecimal.ZERO, OrderStatus.OPEN,
				null, null, null, NOW, null);
		when(portfolioRepository.lockCash(USER_ID)).thenReturn(new BigDecimal("4194.20"));
		when(orderRepository.findByIdAndUserId(5L, USER_ID)).thenReturn(Optional.of(openOrder));
		when(orderRepository.markCancelled(5L, USER_ID)).thenReturn(true);

		// when
		orderService.cancel(USER_ID, 5L);

		// then
		final var cashCaptor = ArgumentCaptor.forClass(BigDecimal.class);
		verify(portfolioRepository).updateCash(eq(USER_ID), cashCaptor.capture());
		softly.assertThat(cashCaptor.getValue()).isEqualByComparingTo("10000.00");
	}

	@Test
	void testCancel_whenMissingOrAlreadyFilled_shouldThrow(final SoftAssertions softly) {
		when(portfolioRepository.lockCash(USER_ID)).thenReturn(BigDecimal.ZERO);
		when(orderRepository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.empty());
		final var filled = new ConditionalOrder(
				2L, USER_ID, BTC, OrderType.OCO, new BigDecimal("65000"), new BigDecimal("55000"), null, null,
				new BigDecimal("0.1"), BigDecimal.ZERO, new BigDecimal("0.1"), OrderStatus.FILLED,
				OrderFillTrigger.STOP_LOSS, new BigDecimal("54900"), 9L, NOW, NOW);
		when(orderRepository.findByIdAndUserId(2L, USER_ID)).thenReturn(Optional.of(filled));

		softly.assertThatThrownBy(() -> orderService.cancel(USER_ID, 1L)).isInstanceOf(OrderNotFoundException.class);
		softly.assertThatThrownBy(() -> orderService.cancel(USER_ID, 2L)).isInstanceOf(OrderNotOpenException.class);
	}

	@Test
	void testEvaluateTrigger_shouldMatchConditionsForEveryOrderType(final SoftAssertions softly) {
		final var limitBuy = new ConditionalOrder(1L, USER_ID, BTC, OrderType.LIMIT_BUY, new BigDecimal("58000"), null,
				null, null, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO, OrderStatus.OPEN, null, null, null, NOW, null);
		final var limitSell = new ConditionalOrder(2L, USER_ID, BTC, OrderType.LIMIT_SELL, new BigDecimal("65000"), null,
				null, null, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ONE, OrderStatus.OPEN, null, null, null, NOW, null);
		final var oco = new ConditionalOrder(3L, USER_ID, BTC, OrderType.OCO, new BigDecimal("65000"), new BigDecimal("55000"),
				null, null, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ONE, OrderStatus.OPEN, null, null, null, NOW, null);
		final var trailing = new ConditionalOrder(4L, USER_ID, BTC, OrderType.TRAILING_STOP, null, new BigDecimal("58000"),
				new BigDecimal("2"), new BigDecimal("59183"), BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ONE, OrderStatus.OPEN,
				null, null, null, NOW, null);

		softly.assertThat(limitBuy.evaluateTrigger(new BigDecimal("58001"))).isNull();
		softly.assertThat(limitBuy.evaluateTrigger(new BigDecimal("58000"))).isEqualTo(OrderFillTrigger.LIMIT);
		softly.assertThat(limitSell.evaluateTrigger(new BigDecimal("64999"))).isNull();
		softly.assertThat(limitSell.evaluateTrigger(new BigDecimal("65000"))).isEqualTo(OrderFillTrigger.LIMIT);
		softly.assertThat(oco.evaluateTrigger(new BigDecimal("60000"))).isNull();
		softly.assertThat(oco.evaluateTrigger(new BigDecimal("65000"))).isEqualTo(OrderFillTrigger.TAKE_PROFIT);
		softly.assertThat(oco.evaluateTrigger(new BigDecimal("55000"))).isEqualTo(OrderFillTrigger.STOP_LOSS);
		softly.assertThat(trailing.evaluateTrigger(new BigDecimal("58001"))).isNull();
		softly.assertThat(trailing.evaluateTrigger(new BigDecimal("58000"))).isEqualTo(OrderFillTrigger.TRAILING_STOP);
		softly.assertThat(OrderType.LIMIT_BUY.side()).isEqualTo(TradeSide.BUY);
		softly.assertThat(OrderType.OCO.side()).isEqualTo(TradeSide.SELL);
	}
}
