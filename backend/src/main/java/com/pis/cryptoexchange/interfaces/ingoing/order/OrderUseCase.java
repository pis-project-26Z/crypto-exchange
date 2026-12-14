package com.pis.cryptoexchange.interfaces.ingoing.order;

import org.jspecify.annotations.Nullable;

import com.pis.cryptoexchange.domain.order.ConditionalOrder;
import com.pis.cryptoexchange.domain.order.CreateOrderCommand;
import com.pis.cryptoexchange.domain.order.OrderStatus;
import com.pis.cryptoexchange.domain.pagination.CursorPage;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;

public interface OrderUseCase {

	ConditionalOrder place(long userId, CreateOrderCommand command);

	void cancel(long userId, long orderId);

	CursorPage<ConditionalOrder> findOrders(long userId, @Nullable String symbol, @Nullable OrderStatus status,
			CursorPageRequest page);
}
