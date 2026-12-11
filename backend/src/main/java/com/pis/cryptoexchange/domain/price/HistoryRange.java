package com.pis.cryptoexchange.domain.price;

import java.time.Duration;

/**
 * How far back the history goes and how long each candle in it is; longer candles are built from 1-minute ones.
 */
public enum HistoryRange {
	HOUR(Duration.ofHours(1), Duration.ofMinutes(1)),
	DAY(Duration.ofDays(1), Duration.ofMinutes(15)),
	WEEK(Duration.ofDays(7), Duration.ofHours(1));

	private final Duration period;
	private final Duration candleSize;

	HistoryRange(final Duration period, final Duration candleSize) {
		this.period = period;
		this.candleSize = candleSize;
	}

	public Duration period() {
		return period;
	}

	public Duration candleSize() {
		return candleSize;
	}
}
