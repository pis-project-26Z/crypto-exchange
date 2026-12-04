package com.pis.cryptoexchange.infrastructure.web.price;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.mapstruct.Mapper;

import com.pis.cryptoexchange.api.model.CandleListRest;
import com.pis.cryptoexchange.api.model.CandleRest;
import com.pis.cryptoexchange.api.model.HistoryRangeRest;
import com.pis.cryptoexchange.api.model.PriceRest;
import com.pis.cryptoexchange.domain.price.Candle;
import com.pis.cryptoexchange.domain.price.HistoryRange;
import com.pis.cryptoexchange.domain.price.Price;

@Mapper
interface PriceRestMapper {

	PriceRest toRest(Price price);

	CandleRest toRest(Candle candle);

	HistoryRange toDomain(HistoryRangeRest range);

	default CandleListRest toRest(final List<Candle> candles) {
		return new CandleListRest(candles.stream().map(this::toRest).toList());
	}

	default OffsetDateTime toOffsetDateTime(final Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}
}
