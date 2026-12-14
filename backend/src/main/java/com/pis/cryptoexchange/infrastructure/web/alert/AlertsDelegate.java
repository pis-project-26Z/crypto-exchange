package com.pis.cryptoexchange.infrastructure.web.alert;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.pis.cryptoexchange.api.AlertsApiDelegate;
import com.pis.cryptoexchange.api.model.AlertStatusRest;
import com.pis.cryptoexchange.api.model.PriceAlertListRest;
import com.pis.cryptoexchange.api.model.PriceAlertRequestRest;
import com.pis.cryptoexchange.api.model.PriceAlertRest;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;
import com.pis.cryptoexchange.infrastructure.security.user.CurrentUser;
import com.pis.cryptoexchange.interfaces.ingoing.alert.PriceAlertUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class AlertsDelegate implements AlertsApiDelegate {

	private final PriceAlertUseCase priceAlertUseCase;
	private final CurrentUser currentUser;
	private final AlertRestMapper alertRestMapper;

	@Override
	public ResponseEntity<PriceAlertRest> createAlert(final PriceAlertRequestRest request) {
		final var created = priceAlertUseCase.create(currentUser.get().id(), alertRestMapper.toCommand(request));
		return ResponseEntity.status(HttpStatus.CREATED).body(alertRestMapper.toRest(created));
	}

	@Override
	public ResponseEntity<PriceAlertListRest> getAlerts(final @Nullable String symbol,
			final @Nullable AlertStatusRest status, final @Nullable String cursor, final @Nullable Integer limit) {
		final var domainStatus = status == null ? null : alertRestMapper.toDomain(status);
		final var pageRequest = CursorPageRequest.of(cursor, limit);
		return ResponseEntity.ok(alertRestMapper.toRest(
				priceAlertUseCase.findAlerts(currentUser.get().id(), symbol, domainStatus, pageRequest)));
	}

	@Override
	public ResponseEntity<Void> deleteAlert(final Long alertId) {
		priceAlertUseCase.delete(currentUser.get().id(), alertId);
		return ResponseEntity.noContent().build();
	}
}
