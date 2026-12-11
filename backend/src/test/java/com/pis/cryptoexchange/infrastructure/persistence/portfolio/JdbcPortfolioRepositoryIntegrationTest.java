package com.pis.cryptoexchange.infrastructure.persistence.portfolio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;

import com.pis.cryptoexchange.TestcontainersConfiguration;
import com.pis.cryptoexchange.domain.portfolio.Holding;
import com.pis.cryptoexchange.domain.portfolio.Trade;
import com.pis.cryptoexchange.domain.portfolio.TradeSide;
import com.pis.cryptoexchange.interfaces.outgoing.portfolio.PortfolioRepository;
import com.pis.cryptoexchange.interfaces.outgoing.user.UserRepository;

@JdbcTest
@Import({TestcontainersConfiguration.class, JdbcPortfolioRepositoryIntegrationTest.Repositories.class})
@ExtendWith(SoftAssertionsExtension.class)
class JdbcPortfolioRepositoryIntegrationTest {

	private static final String BTC = "BTCUSDT";

	@TestConfiguration
	@ComponentScan("com.pis.cryptoexchange.infrastructure.persistence")
	static class Repositories {
	}

	@Autowired
	private PortfolioRepository portfolioRepository;

	@Autowired
	private UserRepository userRepository;

	private long userId;

	@BeforeEach
	void setUp() {
		userId = userRepository.create("user-" + UUID.randomUUID() + "@example.com", "{bcrypt}hash").id();
		portfolioRepository.create(userId, new BigDecimal("100000.00"));
	}

	@Test
	void testFind_whenPortfolioIsNew_shouldHaveStartingCashAndNoHoldings(final SoftAssertions softly) {
		// when
		final var portfolio = portfolioRepository.find(userId);

		// then
		softly.assertThat(portfolio).isPresent();
		portfolio.ifPresent(found -> {
			softly.assertThat(found.cash()).isEqualByComparingTo("100000.00");
			softly.assertThat(found.holdings()).isEmpty();
		});
	}

	@Test
	void testUpdateCash_whenLocked_shouldStoreNewCash(final SoftAssertions softly) {
		// given
		final var cash = portfolioRepository.lockCash(userId);

		// when
		portfolioRepository.updateCash(userId, cash.subtract(new BigDecimal("3003.00")));

		// then
		softly.assertThat(portfolioRepository.lockCash(userId)).isEqualByComparingTo("96997.00");
	}

	@Test
	void testSaveHolding_whenSavedTwice_shouldKeepTheLatestQuantityAndPrice(final SoftAssertions softly) {
		// given
		portfolioRepository.saveHolding(userId, new Holding(BTC, new BigDecimal("0.1"), new BigDecimal("50000")));

		// when
		portfolioRepository.saveHolding(userId, new Holding(BTC, new BigDecimal("0.2"), new BigDecimal("55030")));

		// then
		final var holding = portfolioRepository.findHolding(userId, BTC);
		softly.assertThat(holding).isPresent();
		holding.ifPresent(found -> {
			softly.assertThat(found.quantity()).isEqualByComparingTo("0.2");
			softly.assertThat(found.averagePrice()).isEqualByComparingTo("55030");
		});
	}

	@Test
	void testDeleteHolding_whenHoldingExists_shouldRemoveIt(final SoftAssertions softly) {
		// given
		portfolioRepository.saveHolding(userId, new Holding(BTC, new BigDecimal("0.1"), new BigDecimal("50000")));

		// when
		portfolioRepository.deleteHolding(userId, BTC);

		// then
		softly.assertThat(portfolioRepository.findHolding(userId, BTC)).isEmpty();
	}

	@Test
	void testFindTrades_whenTradesSaved_shouldReturnThemNewestFirstWithIds(final SoftAssertions softly) {
		// given
		final var buy = portfolioRepository.saveTrade(userId, trade(TradeSide.BUY, null, "2026-12-04T12:00:00Z"));
		final var sell = portfolioRepository.saveTrade(userId, trade(TradeSide.SELL, new BigDecimal("491.00"), "2026-12-04T12:05:00Z"));

		// when
		final var trades = portfolioRepository.findTrades(userId);

		// then
		softly.assertThat(buy.id()).isPositive();
		softly.assertThat(trades).extracting(Trade::id).containsExactly(sell.id(), buy.id());
		softly.assertThat(trades.getFirst().side()).isEqualTo(TradeSide.SELL);
		softly.assertThat(trades.getFirst().realizedProfit()).isEqualByComparingTo("491.00");
		softly.assertThat(trades.getFirst().executedAt()).isEqualTo(Instant.parse("2026-12-04T12:05:00Z"));
		softly.assertThat(trades.getLast().realizedProfit()).isNull();
	}

	private static Trade trade(final TradeSide side, final @Nullable BigDecimal realizedProfit, final String executedAt) {
		return new Trade(0, BTC, side, new BigDecimal("0.1"), new BigDecimal("60000"), new BigDecimal("6000.00"),
				new BigDecimal("6.00"), realizedProfit, Instant.parse(executedAt));
	}
}
