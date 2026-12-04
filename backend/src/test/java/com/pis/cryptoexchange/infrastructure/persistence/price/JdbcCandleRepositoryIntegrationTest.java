package com.pis.cryptoexchange.infrastructure.persistence.price;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;

import com.pis.cryptoexchange.TestcontainersConfiguration;
import com.pis.cryptoexchange.domain.price.Candle;

@JdbcTest
@Import({TestcontainersConfiguration.class, JdbcCandleRepository.class})
@ExtendWith(SoftAssertionsExtension.class)
class JdbcCandleRepositoryIntegrationTest {

	private static final String BTC = "BTCUSDT";

	@Autowired
	private JdbcCandleRepository repository;

	@Test
	void testFindCandles_whenOneMinuteSize_shouldReturnStoredCandlesOldestFirst(final SoftAssertions softly) {
		// given
		repository.saveAll(List.of(
				candle("12:01", "2", "3", "1", "2.5", "1"),
				candle("12:00", "1", "2", "0.5", "2", "1")));

		// when
		final var result = repository.findCandles(BTC, time("12:00"), Duration.ofMinutes(1));

		// then
		softly.assertThat(result).extracting(Candle::openTime).containsExactly(time("12:00"), time("12:01"));
		softly.assertThat(result.getFirst().close()).isEqualByComparingTo("2");
	}

	@Test
	void testFindCandles_whenLargerSize_shouldMergeMinutesIntoOneCandle(final SoftAssertions softly) {
		// given
		repository.saveAll(List.of(
				candle("12:00", "10", "12", "9", "11", "1"),
				candle("12:07", "11", "15", "10", "14", "2"),
				candle("12:14", "14", "14", "8", "13", "3"),
				candle("12:15", "13", "13", "13", "13", "4")));

		// when
		final var result = repository.findCandles(BTC, time("12:00"), Duration.ofMinutes(15));

		// then
		softly.assertThat(result).hasSize(2);
		final var first = result.getFirst();
		softly.assertThat(first.openTime()).isEqualTo(time("12:00"));
		softly.assertThat(first.open()).isEqualByComparingTo("10");
		softly.assertThat(first.high()).isEqualByComparingTo("15");
		softly.assertThat(first.low()).isEqualByComparingTo("8");
		softly.assertThat(first.close()).isEqualByComparingTo("13");
		softly.assertThat(first.volume()).isEqualByComparingTo("6");
		softly.assertThat(result.getLast().openTime()).isEqualTo(time("12:15"));
	}

	@Test
	void testSaveAll_whenCandleAlreadyStored_shouldOverwriteIt(final SoftAssertions softly) {
		// given
		repository.saveAll(List.of(candle("12:00", "1", "2", "1", "2", "1")));

		// when
		repository.saveAll(List.of(candle("12:00", "1", "3", "1", "3", "5")));

		// then
		final var result = repository.findCandles(BTC, time("12:00"), Duration.ofMinutes(1));
		softly.assertThat(result).singleElement().satisfies(candle -> {
			softly.assertThat(candle.close()).isEqualByComparingTo("3");
			softly.assertThat(candle.volume()).isEqualByComparingTo("5");
		});
	}

	@Test
	void testFindLatestOpenTime_whenCandlesStored_shouldReturnTheNewestPerSymbol(final SoftAssertions softly) {
		// given
		repository.saveAll(List.of(candle("12:00", "1", "1", "1", "1", "1"), candle("12:05", "1", "1", "1", "1", "1")));

		// when
		final var latest = repository.findLatestOpenTime(BTC);
		final var none = repository.findLatestOpenTime("ETHUSDT");

		// then
		softly.assertThat(latest).contains(time("12:05"));
		softly.assertThat(none).isEmpty();
	}

	private static Candle candle(final String minute, final String open, final String high, final String low,
			final String close, final String volume) {
		return new Candle(BTC, time(minute), new BigDecimal(open), new BigDecimal(high), new BigDecimal(low),
				new BigDecimal(close), new BigDecimal(volume));
	}

	private static Instant time(final String minute) {
		return Instant.parse("2026-12-04T" + minute + ":00Z");
	}
}
