package com.pis.cryptoexchange.interfaces.outgoing.price;

import java.time.Instant;
import java.util.List;

import com.pis.cryptoexchange.domain.price.Candle;

public interface MarketDataClient {

	/**
	 * Returns at most {@code limit} 1-minute candles opened between {@code from} and {@code to}, oldest first.
	 */
	List<Candle> fetchMinuteCandles(String symbol, Instant from, Instant to, int limit);
}
