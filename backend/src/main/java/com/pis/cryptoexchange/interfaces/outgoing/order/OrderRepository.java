package com.pis.cryptoexchange.interfaces.outgoing.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.pis.cryptoexchange.domain.order.ConditionalOrder;
import com.pis.cryptoexchange.domain.order.OrderFillTrigger;
import com.pis.cryptoexchange.domain.order.OrderStatus;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;

public interface OrderRepository {

	ConditionalOrder create(ConditionalOrder order);

	Optional<ConditionalOrder> findByIdAndUserId(long orderId, long userId);

	List<ConditionalOrder> findByUserId(long userId, @Nullable String symbol, @Nullable OrderStatus status,
			CursorPageRequest page);

	List<ConditionalOrder> findAllOpen();

	boolean markCancelled(long orderId, long userId);

	boolean markFilled(long orderId, OrderFillTrigger trigger, BigDecimal filledPrice, long tradeId, Instant filledAt);

	void updateTrailingPeak(long orderId, BigDecimal peakPrice, BigDecimal stopPrice);
}
