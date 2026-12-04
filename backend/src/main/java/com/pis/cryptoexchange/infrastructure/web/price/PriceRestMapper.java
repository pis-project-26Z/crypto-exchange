package com.pis.cryptoexchange.infrastructure.web.price;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.mapstruct.Mapper;

import com.pis.cryptoexchange.api.model.PriceRest;
import com.pis.cryptoexchange.domain.price.Price;

@Mapper
interface PriceRestMapper {

	PriceRest toRest(Price price);

	default OffsetDateTime toOffsetDateTime(final Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}
}
