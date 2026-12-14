package com.pis.cryptoexchange.interfaces.outgoing.alert;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.pis.cryptoexchange.domain.alert.AlertStatus;
import com.pis.cryptoexchange.domain.alert.PriceAlert;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;

public interface PriceAlertRepository {

	PriceAlert create(PriceAlert alert);

	List<PriceAlert> findByUserId(long userId, @Nullable String symbol, @Nullable AlertStatus status,
			CursorPageRequest page);

	List<PriceAlert> findAllActive();

	boolean markTriggered(long alertId, BigDecimal triggeredPrice, Instant triggeredAt);

	boolean deleteByIdAndUserId(long alertId, long userId);
}
