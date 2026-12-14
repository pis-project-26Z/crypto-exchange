package com.pis.cryptoexchange.domain.notification;

import java.math.BigDecimal;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

import com.pis.cryptoexchange.domain.alert.AlertCondition;
import com.pis.cryptoexchange.domain.order.OrderFillTrigger;
import com.pis.cryptoexchange.domain.order.OrderType;
import com.pis.cryptoexchange.domain.portfolio.TradeSide;

public sealed interface UserNotification permits UserNotification.OrderFilled, UserNotification.PriceAlertTriggered {

	record OrderFilled(
			long orderId,
			long tradeId,
			String symbol,
			OrderType orderType,
			OrderFillTrigger trigger,
			TradeSide side,
			BigDecimal quantity,
			BigDecimal price,
			@Nullable BigDecimal realizedProfit,
			Instant time) implements UserNotification {
	}

	record PriceAlertTriggered(
			long alertId,
			String symbol,
			AlertCondition condition,
			BigDecimal targetPrice,
			BigDecimal triggeredPrice,
			Instant time) implements UserNotification {
	}
}
