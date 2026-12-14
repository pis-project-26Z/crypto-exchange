package com.pis.cryptoexchange.interfaces.ingoing.order;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.pis.cryptoexchange.domain.order.ConditionalOrder;
import com.pis.cryptoexchange.domain.order.CreateOrderCommand;
import com.pis.cryptoexchange.domain.order.OrderStatus;

public interface OrderUseCase {

	ConditionalOrder place(long userId, CreateOrderCommand command);

	void cancel(long userId, long orderId);

	List<ConditionalOrder> findOrders(long userId, @Nullable String symbol, @Nullable OrderStatus status);
}
