package com.pis.cryptoexchange.domain.price;

import java.math.BigDecimal;
import java.time.Instant;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(SoftAssertionsExtension.class)
class PriceServiceTest {

	private final PriceService priceService = new PriceService();

	@Test
	void testFindCurrent_whenPriceWasUpdatedTwice_shouldReturnLatestPrice(final SoftAssertions softly) {
		// given
		final var older = new Price("BTCUSDT", new BigDecimal("60000.00"), Instant.parse("2026-12-03T12:00:00Z"));
		final var latest = new Price("BTCUSDT", new BigDecimal("60100.50"), Instant.parse("2026-12-03T12:00:01Z"));
		priceService.update(older);
		priceService.update(latest);

		// when
		final var result = priceService.findCurrent("BTCUSDT");

		// then
		softly.assertThat(result).contains(latest);
	}

	@Test
	void testFindCurrent_whenOtherSymbolsWereUpdated_shouldKeepPricesSeparate(final SoftAssertions softly) {
		// given
		final var btc = new Price("BTCUSDT", new BigDecimal("60000.00"), Instant.parse("2026-12-03T12:00:00Z"));
		final var eth = new Price("ETHUSDT", new BigDecimal("1650.25"), Instant.parse("2026-12-03T12:00:00Z"));
		priceService.update(btc);
		priceService.update(eth);

		// when
		final var btcResult = priceService.findCurrent("BTCUSDT");
		final var ethResult = priceService.findCurrent("ETHUSDT");

		// then
		softly.assertThat(btcResult).contains(btc);
		softly.assertThat(ethResult).contains(eth);
	}

	@Test
	void testFindCurrent_whenNoPriceYet_shouldReturnEmpty(final SoftAssertions softly) {
		// when
		final var result = priceService.findCurrent("SOLUSDT");

		// then
		softly.assertThat(result).isEmpty();
	}

	@Test
	void testFindAllCurrent_whenSeveralSymbols_shouldReturnLatestPriceOfEachSortedBySymbol(final SoftAssertions softly) {
		// given
		final var sol = new Price("SOLUSDT", new BigDecimal("70.10"), Instant.parse("2026-12-03T12:00:00Z"));
		final var btc = new Price("BTCUSDT", new BigDecimal("60000.00"), Instant.parse("2026-12-03T12:00:00Z"));
		final var newerBtc = new Price("BTCUSDT", new BigDecimal("60001.00"), Instant.parse("2026-12-03T12:00:01Z"));
		priceService.update(sol);
		priceService.update(btc);
		priceService.update(newerBtc);

		// when
		final var result = priceService.findAllCurrent();

		// then
		softly.assertThat(result).containsExactly(newerBtc, sol);
	}
}
