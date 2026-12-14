package com.pis.cryptoexchange.infrastructure.web.alert;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;

import com.pis.cryptoexchange.api.model.PriceAlertListRest;
import com.pis.cryptoexchange.api.model.PriceAlertRequestRest;
import com.pis.cryptoexchange.api.model.PriceAlertRest;
import com.pis.cryptoexchange.domain.alert.CreateAlertCommand;
import com.pis.cryptoexchange.domain.alert.PriceAlert;

@Mapper
interface AlertRestMapper {

	CreateAlertCommand toCommand(PriceAlertRequestRest request);

	PriceAlertRest toRest(PriceAlert alert);

	default PriceAlertListRest toRest(final List<PriceAlert> alerts) {
		return new PriceAlertListRest(alerts.stream().map(this::toRest).toList());
	}

	default @Nullable OffsetDateTime toOffsetDateTime(final @Nullable Instant instant) {
		return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
	}
}
