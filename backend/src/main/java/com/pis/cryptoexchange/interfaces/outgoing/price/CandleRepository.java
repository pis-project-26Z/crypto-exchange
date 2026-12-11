package com.pis.cryptoexchange.interfaces.outgoing.price;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.pis.cryptoexchange.domain.price.Candle;

public interface CandleRepository {

	/**
	 * Saves 1-minute candles; a candle that is already stored is overwritten.
	 */
	void saveAll(List<Candle> candles);

	Optional<Instant> findLatestOpenTime(String symbol);

	/**
	 * Returns the candles from the given time on, merged into candles of the given size, oldest first.
	 */
	List<Candle> findCandles(String symbol, Instant from, Duration candleSize);
}
