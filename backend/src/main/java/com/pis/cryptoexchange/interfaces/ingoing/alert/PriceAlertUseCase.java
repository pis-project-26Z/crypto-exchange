package com.pis.cryptoexchange.interfaces.ingoing.alert;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.pis.cryptoexchange.domain.alert.CreateAlertCommand;
import com.pis.cryptoexchange.domain.alert.PriceAlert;

public interface PriceAlertUseCase {

	PriceAlert create(long userId, CreateAlertCommand command);

	void delete(long userId, long alertId);

	List<PriceAlert> findAlerts(long userId, @Nullable String symbol);
}
