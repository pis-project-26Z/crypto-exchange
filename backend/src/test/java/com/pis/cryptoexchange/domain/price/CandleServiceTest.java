package com.pis.cryptoexchange.domain.price;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pis.cryptoexchange.interfaces.outgoing.price.CandleRepository;
import com.pis.cryptoexchange.interfaces.outgoing.price.MarketDataClient;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@ExtendWith({MockitoExtension.class, SoftAssertionsExtension.class})
class CandleServiceTest {

	private static final String BTC = "BTCUSDT";
	private static final Instant NOW = Instant.parse("2026-12-04T12:00:30Z");
	private static final Instant LAST_CLOSED_MINUTE_END = Instant.parse("2026-12-04T11:59:59.999Z");

	@Mock
	private CandleRepository candleRepository;

	@Mock
	private MarketDataClient marketDataClient;

	private SimpleMeterRegistry meterRegistry;
	private CandleService candleService;

	@BeforeEach
	void setUp() {
		meterRegistry = new SimpleMeterRegistry();
		candleService = new CandleService(candleRepository, marketDataClient,
				new PriceHistoryProperties(Duration.ofDays(7)), Clock.fixed(NOW, ZoneOffset.UTC), meterRegistry);
	}

	@Test
	void testBackfill_whenNothingStored_shouldFetchTheBackfillPeriodPageByPage(final SoftAssertions softly) {
		// given
		final var start = Instant.parse("2026-11-27T12:00:00Z");
		final var fullPage = candles(start, CandleService.PAGE_SIZE);
		final var nextStart = start.plus(Duration.ofMinutes(CandleService.PAGE_SIZE));
		final var lastPage = candles(nextStart, 10);
		when(candleRepository.findLatestOpenTime(BTC)).thenReturn(Optional.empty());
		when(marketDataClient.fetchMinuteCandles(BTC, start, LAST_CLOSED_MINUTE_END, CandleService.PAGE_SIZE)).thenReturn(fullPage);
		when(marketDataClient.fetchMinuteCandles(BTC, nextStart, LAST_CLOSED_MINUTE_END, CandleService.PAGE_SIZE)).thenReturn(lastPage);

		// when
		candleService.backfill(BTC);

		// then
		softly.check(() -> verify(candleRepository).saveAll(fullPage));
		softly.check(() -> verify(candleRepository).saveAll(lastPage));
		softly.assertThat(meterRegistry.get("cryptoexchange.candles.saved").tags("symbol", BTC, "source", "backfill").counter().count())
				.isEqualTo(CandleService.PAGE_SIZE + 10);
	}

	@Test
	void testBackfill_whenHistoryIsStored_shouldContinueAfterTheLatestCandle(final SoftAssertions softly) {
		// given
		when(candleRepository.findLatestOpenTime(BTC)).thenReturn(Optional.of(Instant.parse("2026-12-04T11:50:00Z")));
		final var missing = candles(Instant.parse("2026-12-04T11:51:00Z"), 9);
		when(marketDataClient.fetchMinuteCandles(BTC, Instant.parse("2026-12-04T11:51:00Z"), LAST_CLOSED_MINUTE_END,
				CandleService.PAGE_SIZE)).thenReturn(missing);

		// when
		candleService.backfill(BTC);

		// then
		softly.check(() -> verify(candleRepository).saveAll(missing));
	}

	@Test
	void testBackfill_whenUpToDate_shouldNotFetchAnything(final SoftAssertions softly) {
		// given
		when(candleRepository.findLatestOpenTime(BTC)).thenReturn(Optional.of(Instant.parse("2026-12-04T11:59:00Z")));

		// when
		candleService.backfill(BTC);

		// then
		softly.check(() -> verify(marketDataClient, never()).fetchMinuteCandles(any(), any(), any(), anyInt()));
	}

	@Test
	void testFindHistory_whenDayRange_shouldAskForFifteenMinuteCandlesFromAWholeBucketADayAgo(final SoftAssertions softly) {
		// given
		final var stored = candles(Instant.parse("2026-12-03T12:00:00Z"), 1);
		when(candleRepository.findCandles(eq(BTC), eq(Instant.parse("2026-12-03T12:00:00Z")), eq(Duration.ofMinutes(15))))
				.thenReturn(stored);

		// when
		final var result = candleService.findHistory(BTC, HistoryRange.DAY);

		// then
		softly.assertThat(result).isEqualTo(stored);
	}

	@Test
	void testSave_whenKlineClosed_shouldStoreIt(final SoftAssertions softly) {
		// given
		final var candle = candles(Instant.parse("2026-12-04T11:59:00Z"), 1).getFirst();

		// when
		candleService.save(candle);

		// then
		softly.check(() -> verify(candleRepository).saveAll(List.of(candle)));
	}

	private static List<Candle> candles(final Instant start, final int count) {
		return IntStream.range(0, count)
				.mapToObj(minute -> new Candle(BTC, start.plus(Duration.ofMinutes(minute)), BigDecimal.ONE, BigDecimal.TWO,
						BigDecimal.ONE, BigDecimal.TWO, BigDecimal.TEN))
				.toList();
	}
}
