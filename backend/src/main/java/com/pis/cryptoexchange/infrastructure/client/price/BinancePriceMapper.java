package com.pis.cryptoexchange.infrastructure.client.price;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.pis.cryptoexchange.domain.price.Candle;
import com.pis.cryptoexchange.domain.price.Price;

@Mapper
interface BinancePriceMapper {

	@Mapping(target = "time", source = "tradeTime")
	Price toPrice(BinanceStreamMessage.AggTrade trade);

	Candle toCandle(BinanceStreamMessage.Kline kline);

	/**
	 * A row of Binance's REST klines: open time, open, high, low, close, volume, then fields we do not use.
	 */
	default Candle toCandle(final String symbol, final List<String> row) {
		return new Candle(
				symbol,
				toInstant(Long.parseLong(row.get(0))),
				new BigDecimal(row.get(1)),
				new BigDecimal(row.get(2)),
				new BigDecimal(row.get(3)),
				new BigDecimal(row.get(4)),
				new BigDecimal(row.get(5)));
	}

	default Instant toInstant(final long epochMilli) {
		return Instant.ofEpochMilli(epochMilli);
	}
}
