package com.pis.cryptoexchange.infrastructure.web.order;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.pis.cryptoexchange.api.OrdersApiDelegate;
import com.pis.cryptoexchange.api.model.OrderListRest;
import com.pis.cryptoexchange.api.model.OrderRequestRest;
import com.pis.cryptoexchange.api.model.OrderRest;
import com.pis.cryptoexchange.api.model.OrderStatusRest;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;
import com.pis.cryptoexchange.infrastructure.security.user.CurrentUser;
import com.pis.cryptoexchange.interfaces.ingoing.order.OrderUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class OrdersDelegate implements OrdersApiDelegate {

	private final OrderUseCase orderUseCase;
	private final CurrentUser currentUser;
	private final OrderRestMapper orderRestMapper;

	@Override
	public ResponseEntity<OrderRest> createOrder(final OrderRequestRest request) {
		final var created = orderUseCase.place(currentUser.get().id(), orderRestMapper.toCommand(request));
		return ResponseEntity.status(HttpStatus.CREATED).body(orderRestMapper.toRest(created));
	}

	@Override
	public ResponseEntity<OrderListRest> getOrders(final @Nullable String symbol, final @Nullable OrderStatusRest status,
			final @Nullable String cursor, final @Nullable Integer limit) {
		final var domainStatus = status == null ? null : orderRestMapper.toDomain(status);
		final var pageRequest = CursorPageRequest.of(cursor, limit);
		return ResponseEntity.ok(orderRestMapper.toRest(
				orderUseCase.findOrders(currentUser.get().id(), symbol, domainStatus, pageRequest)));
	}

	@Override
	public ResponseEntity<Void> cancelOrder(final Long orderId) {
		orderUseCase.cancel(currentUser.get().id(), orderId);
		return ResponseEntity.noContent().build();
	}
}
