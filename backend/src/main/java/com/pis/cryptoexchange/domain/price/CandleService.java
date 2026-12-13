package com.pis.cryptoexchange.domain.price;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;

import com.pis.cryptoexchange.interfaces.ingoing.price.CandleUseCase;
import com.pis.cryptoexchange.interfaces.outgoing.price.CandleRepository;
import com.pis.cryptoexchange.interfaces.outgoing.price.MarketDataClient;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
class CandleService implements CandleUseCase {

	static final int PAGE_SIZE = 1000;
	private static final Duration MINUTE = Duration.ofMinutes(1);

	private final CandleRepository candleRepository;
	private final MarketDataClient marketDataClient;
	private final PriceHistoryProperties properties;
	private final Clock clock;
	private final MeterRegistry meterRegistry;

	@Override
	public void save(final Candle candle) {
		candleRepository.saveAll(List.of(candle));
		recordSavedCandles(candle.symbol(), "stream", 1);
	}

	@Override
	public void backfill(final String symbol) {
		// The candle of the current minute is still open, so only earlier ones are complete
		final var to = truncate(clock.instant(), MINUTE).minusMillis(1);
		var from = candleRepository.findLatestOpenTime(symbol)
				.map(latest -> latest.plus(MINUTE))
				.orElseGet(() -> truncate(clock.instant().minus(properties.backfillPeriod()), MINUTE));
		var saved = 0;
		while (from.isBefore(to)) {
			final var page = marketDataClient.fetchMinuteCandles(symbol, from, to, PAGE_SIZE);
			if (page.isEmpty()) {
				break;
			}
			candleRepository.saveAll(page);
			saved += page.size();
			if (page.size() < PAGE_SIZE) {
				break;
			}
			from = page.getLast().openTime().plus(MINUTE);
		}
		if (saved > 0) {
			recordSavedCandles(symbol, "backfill", saved);
		}
		log.info("Backfilled {} candles for {}", saved, symbol);
	}

	@Override
	public List<Candle> findHistory(final String symbol, final HistoryRange range) {
		final var from = truncate(clock.instant().minus(range.period()), range.candleSize());
		return candleRepository.findCandles(symbol, from, range.candleSize());
	}

	private void recordSavedCandles(final String symbol, final String source, final int count) {
		Counter.builder("cryptoexchange.candles.saved")
				.description("Total number of price candles saved")
				.tags("symbol", symbol, "source", source)
				.register(meterRegistry)
				.increment(count);
	}

	private static Instant truncate(final Instant time, final Duration step) {
		final var millis = step.toMillis();
		return Instant.ofEpochMilli(Math.floorDiv(time.toEpochMilli(), millis) * millis);
	}
}
