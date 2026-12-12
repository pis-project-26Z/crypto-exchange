package com.pis.cryptoexchange.domain.portfolio;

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

import com.pis.cryptoexchange.domain.price.Price;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;
import com.pis.cryptoexchange.interfaces.outgoing.portfolio.PortfolioRepository;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@ExtendWith({MockitoExtension.class, SoftAssertionsExtension.class})
class PortfolioServiceTest {

	private static final long USER_ID = 1L;
	private static final String BTC = "BTCUSDT";
	private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");
	private static final TradingProperties PROPERTIES = new TradingProperties(
			new BigDecimal("100000"), new BigDecimal("0.001"), Map.of(BTC, new BigDecimal("0.00001")));

	@Mock
	private PortfolioRepository portfolioRepository;

	@Mock
	private PriceUseCase priceUseCase;

	private SimpleMeterRegistry meterRegistry;
	private PortfolioService portfolioService;

	@BeforeEach
	void setUp() {
		meterRegistry = new SimpleMeterRegistry();
		portfolioService = new PortfolioService(portfolioRepository, priceUseCase, PROPERTIES,
				Clock.fixed(NOW, ZoneOffset.UTC), meterRegistry);
	}

	@Test
	void testOpen_whenCalled_shouldCreatePortfolioWithStartingBalance(final SoftAssertions softly) {
		// when
		portfolioService.open(USER_ID);

		// then
		softly.check(() -> verify(portfolioRepository).create(USER_ID, new BigDecimal("100000")));
	}

	@Test
	void testTrade_whenBuyingByQuantity_shouldChargeValuePlusFeeAndCreateHolding(final SoftAssertions softly) {
		// given
		givenPrice("60000");
		givenCash("100000.00");
		givenSavedTradesGetId();
		when(portfolioRepository.findHolding(USER_ID, BTC)).thenReturn(Optional.empty());

		// when
		final var trade = portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.BUY, new BigDecimal("0.05"), null));

		// then
		softly.assertThat(trade.id()).isEqualTo(10L);
		softly.assertThat(trade.side()).isEqualTo(TradeSide.BUY);
		softly.assertThat(trade.quantity()).isEqualByComparingTo("0.05");
		softly.assertThat(trade.value()).isEqualByComparingTo("3000.00");
		softly.assertThat(trade.fee()).isEqualByComparingTo("3.00");
		softly.assertThat(trade.realizedProfit()).isNull();
		softly.assertThat(trade.executedAt()).isEqualTo(NOW);
		softly.assertThat(savedCash()).isEqualByComparingTo("96997.00");
		final var holding = savedHolding();
		softly.assertThat(holding.quantity()).isEqualByComparingTo("0.05");
		softly.assertThat(holding.averagePrice()).isEqualByComparingTo("60060");
		softly.assertThat(meterRegistry.get("cryptoexchange.trading.orders").tags("symbol", BTC, "side", "BUY").counter().count())
				.isEqualTo(1.0);
		softly.assertThat(meterRegistry.get("cryptoexchange.trading.volume").tags("symbol", BTC, "side", "BUY").counter().count())
				.isEqualTo(3000.0);
		softly.assertThat(meterRegistry.get("cryptoexchange.trading.fees").tag("symbol", BTC).counter().count())
				.isEqualTo(3.0);
	}

	@Test
	void testTrade_whenBuyingByAmount_shouldRoundQuantityDownToStep(final SoftAssertions softly) {
		// given
		givenPrice("60000");
		givenCash("100000.00");
		givenSavedTradesGetId();
		when(portfolioRepository.findHolding(USER_ID, BTC)).thenReturn(Optional.empty());

		// when
		final var trade = portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.BUY, null, new BigDecimal("500")));

		// then
		softly.assertThat(trade.quantity()).isEqualByComparingTo("0.00833");
		softly.assertThat(trade.value()).isEqualByComparingTo("499.80");
		softly.assertThat(trade.fee()).isEqualByComparingTo("0.50");
	}

	@Test
	void testTrade_whenBuyingMoreOfAHolding_shouldAverageThePurchasePrice(final SoftAssertions softly) {
		// given
		givenPrice("60000");
		givenCash("100000.00");
		givenSavedTradesGetId();
		when(portfolioRepository.findHolding(USER_ID, BTC))
				.thenReturn(Optional.of(new Holding(BTC, new BigDecimal("0.1"), new BigDecimal("50000"))));

		// when
		portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.BUY, new BigDecimal("0.1"), null));

		// then
		final var holding = savedHolding();
		softly.assertThat(holding.quantity()).isEqualByComparingTo("0.2");
		softly.assertThat(holding.averagePrice()).isEqualByComparingTo("55030");
	}

	@Test
	void testTrade_whenCashDoesNotCoverValueAndFee_shouldThrowInsufficientFunds(final SoftAssertions softly) {
		// given
		givenPrice("60000");
		givenCash("3002.99");

		// when & then
		softly.assertThatThrownBy(() -> portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.BUY, new BigDecimal("0.05"), null)))
				.isInstanceOf(InsufficientFundsException.class);
		softly.check(() -> verify(portfolioRepository, never()).updateCash(anyLong(), any()));
		softly.check(() -> verify(portfolioRepository, never()).saveTrade(anyLong(), any()));
		softly.assertThat(meterRegistry.get("cryptoexchange.trading.rejections").tag("reason", "insufficient_funds").counter().count())
				.isEqualTo(1.0);
	}

	@Test
	void testTrade_whenSellingPartOfAHolding_shouldAddProceedsAndRecordRealizedProfit(final SoftAssertions softly) {
		// given
		givenPrice("60000");
		givenCash("1000.00");
		givenSavedTradesGetId();
		when(portfolioRepository.findHolding(USER_ID, BTC))
				.thenReturn(Optional.of(new Holding(BTC, new BigDecimal("0.2"), new BigDecimal("55030"))));

		// when
		final var trade = portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.SELL, new BigDecimal("0.1"), null));

		// then
		softly.assertThat(trade.side()).isEqualTo(TradeSide.SELL);
		softly.assertThat(trade.value()).isEqualByComparingTo("6000.00");
		softly.assertThat(trade.fee()).isEqualByComparingTo("6.00");
		softly.assertThat(trade.realizedProfit()).isEqualByComparingTo("491.00");
		softly.assertThat(savedCash()).isEqualByComparingTo("6994.00");
		final var holding = savedHolding();
		softly.assertThat(holding.quantity()).isEqualByComparingTo("0.1");
		softly.assertThat(holding.averagePrice()).isEqualByComparingTo("55030");
	}

	@Test
	void testTrade_whenSellingTheWholeHolding_shouldRemoveIt(final SoftAssertions softly) {
		// given
		givenPrice("60000");
		givenCash("0.00");
		givenSavedTradesGetId();
		when(portfolioRepository.findHolding(USER_ID, BTC))
				.thenReturn(Optional.of(new Holding(BTC, new BigDecimal("0.1"), new BigDecimal("50000"))));

		// when
		portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.SELL, new BigDecimal("0.1"), null));

		// then
		softly.check(() -> verify(portfolioRepository).deleteHolding(USER_ID, BTC));
		softly.check(() -> verify(portfolioRepository, never()).saveHolding(anyLong(), any()));
	}

	@Test
	void testTrade_whenSellingMoreThanHeld_shouldThrowInsufficientHoldings(final SoftAssertions softly) {
		// given
		givenPrice("60000");
		givenCash("0.00");
		when(portfolioRepository.findHolding(USER_ID, BTC))
				.thenReturn(Optional.of(new Holding(BTC, new BigDecimal("0.1"), new BigDecimal("50000"))));

		// when & then
		softly.assertThatThrownBy(() -> portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.SELL, new BigDecimal("0.2"), null)))
				.isInstanceOf(InsufficientHoldingsException.class);
		softly.check(() -> verify(portfolioRepository, never()).saveTrade(anyLong(), any()));
	}

	@Test
	void testTrade_whenSymbolIsNotTradable_shouldThrowUnknownSymbol(final SoftAssertions softly) {
		// when & then
		softly.assertThatThrownBy(() -> portfolioService.trade(USER_ID, new TradeOrder("DOGEUSDT", TradeSide.BUY, BigDecimal.ONE, null)))
				.isInstanceOf(UnknownSymbolException.class);
	}

	@Test
	void testTrade_whenNoPriceYet_shouldThrowPriceUnavailable(final SoftAssertions softly) {
		// given
		when(priceUseCase.findCurrent(BTC)).thenReturn(Optional.empty());

		// when & then
		softly.assertThatThrownBy(() -> portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.BUY, BigDecimal.ONE, null)))
				.isInstanceOf(PriceUnavailableException.class);
	}

	@Test
	void testTrade_whenBothOrNeitherQuantityAndAmountGiven_shouldThrowInvalidOrder(final SoftAssertions softly) {
		// given
		givenPrice("60000");

		// when & then
		softly.assertThatThrownBy(() -> portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.BUY, BigDecimal.ONE, BigDecimal.TEN)))
				.isInstanceOf(InvalidOrderException.class);
		softly.assertThatThrownBy(() -> portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.BUY, null, null)))
				.isInstanceOf(InvalidOrderException.class);
		softly.assertThatThrownBy(() -> portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.BUY, new BigDecimal("-1"), null)))
				.isInstanceOf(InvalidOrderException.class);
	}

	@Test
	void testTrade_whenQuantityRoundsDownToZero_shouldThrowAmountTooSmall(final SoftAssertions softly) {
		// given
		givenPrice("60000");

		// when & then
		softly.assertThatThrownBy(() -> portfolioService.trade(USER_ID, new TradeOrder(BTC, TradeSide.BUY, null, new BigDecimal("0.50"))))
				.isInstanceOf(AmountTooSmallException.class);
	}

	private void givenPrice(final String price) {
		when(priceUseCase.findCurrent(BTC)).thenReturn(Optional.of(new Price(BTC, new BigDecimal(price), NOW)));
	}

	private void givenCash(final String cash) {
		when(portfolioRepository.lockCash(USER_ID)).thenReturn(new BigDecimal(cash));
	}

	private void givenSavedTradesGetId() {
		when(portfolioRepository.saveTrade(eq(USER_ID), any())).thenAnswer(call -> call.<Trade>getArgument(1).withId(10L));
	}

	private BigDecimal savedCash() {
		final var captor = ArgumentCaptor.forClass(BigDecimal.class);
		verify(portfolioRepository).updateCash(eq(USER_ID), captor.capture());
		return captor.getValue();
	}

	private Holding savedHolding() {
		final var captor = ArgumentCaptor.forClass(Holding.class);
		verify(portfolioRepository).saveHolding(eq(USER_ID), captor.capture());
		return captor.getValue();
	}
}
