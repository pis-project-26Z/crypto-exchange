package com.pis.cryptoexchange.infrastructure.web.order;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;

import com.pis.cryptoexchange.api.model.OrderListRest;
import com.pis.cryptoexchange.api.model.OrderRequestRest;
import com.pis.cryptoexchange.api.model.OrderRest;
import com.pis.cryptoexchange.api.model.OrderStatusRest;
import com.pis.cryptoexchange.domain.order.ConditionalOrder;
import com.pis.cryptoexchange.domain.order.CreateOrderCommand;
import com.pis.cryptoexchange.domain.order.OrderStatus;
import com.pis.cryptoexchange.domain.pagination.CursorPage;
import com.pis.cryptoexchange.infrastructure.web.pagination.PageInfoMapper;

@Mapper
interface OrderRestMapper {

	CreateOrderCommand toCommand(OrderRequestRest request);

	OrderStatus toDomain(OrderStatusRest status);

	OrderRest toRest(ConditionalOrder order);

	default OrderListRest toRest(final CursorPage<ConditionalOrder> page) {
		return new OrderListRest(
				page.items().stream().map(this::toRest).toList(),
				PageInfoMapper.toRest(page));
	}

	default @Nullable OffsetDateTime toOffsetDateTime(final @Nullable Instant instant) {
		return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
	}
}
