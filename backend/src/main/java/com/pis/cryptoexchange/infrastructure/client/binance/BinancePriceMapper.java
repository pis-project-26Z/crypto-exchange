package com.pis.cryptoexchange.infrastructure.client.binance;

import java.time.Instant;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.pis.cryptoexchange.domain.price.Price;

@Mapper
interface BinancePriceMapper {

	@Mapping(target = "time", source = "tradeTime")
	Price toPrice(BinanceStreamMessage.AggTrade trade);

	default Instant toInstant(final long epochMilli) {
		return Instant.ofEpochMilli(epochMilli);
	}
}
