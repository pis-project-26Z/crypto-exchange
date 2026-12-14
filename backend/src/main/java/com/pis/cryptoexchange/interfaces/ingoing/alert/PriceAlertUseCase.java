package com.pis.cryptoexchange.interfaces.ingoing.alert;

import org.jspecify.annotations.Nullable;

import com.pis.cryptoexchange.domain.alert.AlertStatus;
import com.pis.cryptoexchange.domain.alert.CreateAlertCommand;
import com.pis.cryptoexchange.domain.alert.PriceAlert;
import com.pis.cryptoexchange.domain.pagination.CursorPage;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;

public interface PriceAlertUseCase {

	PriceAlert create(long userId, CreateAlertCommand command);

	void delete(long userId, long alertId);

	CursorPage<PriceAlert> findAlerts(long userId, @Nullable String symbol, @Nullable AlertStatus status,
			CursorPageRequest page);
}
