package com.pis.cryptoexchange.infrastructure.web.alert;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;

import com.pis.cryptoexchange.api.model.AlertStatusRest;
import com.pis.cryptoexchange.api.model.PriceAlertListRest;
import com.pis.cryptoexchange.api.model.PriceAlertRequestRest;
import com.pis.cryptoexchange.api.model.PriceAlertRest;
import com.pis.cryptoexchange.domain.alert.AlertStatus;
import com.pis.cryptoexchange.domain.alert.CreateAlertCommand;
import com.pis.cryptoexchange.domain.alert.PriceAlert;
import com.pis.cryptoexchange.domain.pagination.CursorPage;
import com.pis.cryptoexchange.infrastructure.web.pagination.PageInfoMapper;

@Mapper
interface AlertRestMapper {

	CreateAlertCommand toCommand(PriceAlertRequestRest request);

	AlertStatus toDomain(AlertStatusRest status);

	PriceAlertRest toRest(PriceAlert alert);

	default PriceAlertListRest toRest(final CursorPage<PriceAlert> page) {
		return new PriceAlertListRest(
				page.items().stream().map(this::toRest).toList(),
				PageInfoMapper.toRest(page));
	}

	default @Nullable OffsetDateTime toOffsetDateTime(final @Nullable Instant instant) {
		return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
	}
}
