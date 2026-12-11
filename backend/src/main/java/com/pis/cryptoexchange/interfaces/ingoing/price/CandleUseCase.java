package com.pis.cryptoexchange.interfaces.ingoing.price;

import java.util.List;

import com.pis.cryptoexchange.domain.price.Candle;
import com.pis.cryptoexchange.domain.price.HistoryRange;

public interface CandleUseCase {

	void save(Candle candle);

	/**
	 * Fetches and stores the 1-minute candles missing since the last stored one, so gaps from downtime are filled.
	 */
	void backfill(String symbol);

	List<Candle> findHistory(String symbol, HistoryRange range);
}
