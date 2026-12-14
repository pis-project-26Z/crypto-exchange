package com.pis.cryptoexchange.domain.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.pis.cryptoexchange.domain.portfolio.Holding;
import com.pis.cryptoexchange.domain.portfolio.Trade;
import com.pis.cryptoexchange.domain.portfolio.TradeSide;
import com.pis.cryptoexchange.domain.portfolio.TradingProperties;
import com.pis.cryptoexchange.interfaces.outgoing.order.OrderRepository;
import com.pis.cryptoexchange.interfaces.outgoing.portfolio.PortfolioRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
class OrderFillExecutor {

	private static final int CASH_SCALE = 2;
	private static final int QUANTITY_SCALE = 8;

	private final OrderRepository orderRepository;
	private final PortfolioRepository portfolioRepository;
	private final TradingProperties properties;
	private final Clock clock;

	record FilledOrder(ConditionalOrder order, OrderFillTrigger trigger, Trade trade) {
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	Optional<FilledOrder> tryFill(final long orderId, final long userId, final BigDecimal executionPrice) {
		final var cash = portfolioRepository.lockCash(userId);
		final var orderOpt = orderRepository.findByIdAndUserId(orderId, userId);
		if (orderOpt.isEmpty() || orderOpt.get().status() != OrderStatus.OPEN) {
			return Optional.empty();
		}
		final var order = orderOpt.get();
		final var trigger = order.evaluateTrigger(executionPrice);
		if (trigger == null) {
			return Optional.empty();
		}

		final var now = clock.instant();
		final var value = order.quantity().multiply(executionPrice).setScale(CASH_SCALE, RoundingMode.HALF_UP);
		final var fee = value.multiply(properties.feeRate()).setScale(CASH_SCALE, RoundingMode.HALF_UP);

		final Trade trade;
		if (order.type().isBuy()) {
			trade = fillBuy(userId, order, executionPrice, value, fee, cash, now);
		} else {
			final var sellTrade = fillSell(userId, order, executionPrice, value, fee, cash, now);
			if (sellTrade.isEmpty()) {
				orderRepository.markCancelled(order.id(), userId);
				log.warn("Cancelled order {} because holding was no longer sufficient", order.id());
				return Optional.empty();
			}
			trade = sellTrade.get();
		}

		if (!orderRepository.markFilled(order.id(), trigger, executionPrice, trade.id(), now)) {
			throw new IllegalStateException("Expected order " + order.id() + " to be OPEN during fill");
		}
		final var filled = new ConditionalOrder(
				order.id(), order.userId(), order.symbol(), order.type(), order.targetPrice(), order.stopPrice(),
				order.trailPercent(), order.peakPrice(), order.quantity(), order.reservedCash(),
				order.reservedQuantity(), OrderStatus.FILLED, trigger, executionPrice, trade.id(),
				order.createdAt(), now);
		return Optional.of(new FilledOrder(filled, trigger, trade));
	}

	private Trade fillBuy(final long userId, final ConditionalOrder order, final BigDecimal executionPrice,
			final BigDecimal value, final BigDecimal fee, final BigDecimal cash, final Instant now) {
		final var actualCost = value.add(fee);
		// Refund any reserved cash saved when the order fills below its limit price
		final var refund = order.reservedCash().subtract(actualCost);
		final var newCash = cash.add(refund);
		if (newCash.signum() < 0) {
			throw new IllegalStateException("Negative cash after filling limit buy order " + order.id());
		}
		portfolioRepository.updateCash(userId, newCash);

		final var holding = portfolioRepository.findHolding(userId, order.symbol());
		final var oldQuantity = holding.map(Holding::quantity).orElse(BigDecimal.ZERO);
		final var oldCost = holding.map(h -> h.quantity().multiply(h.averagePrice())).orElse(BigDecimal.ZERO);
		final var newQuantity = oldQuantity.add(order.quantity());
		final var averagePrice = oldCost.add(actualCost).divide(newQuantity, QUANTITY_SCALE, RoundingMode.HALF_UP);
		portfolioRepository.saveHolding(userId, new Holding(order.symbol(), newQuantity, averagePrice));

		return portfolioRepository.saveTrade(userId,
				new Trade(0, order.symbol(), TradeSide.BUY, order.quantity(), executionPrice, value, fee, null, now));
	}

	private Optional<Trade> fillSell(final long userId, final ConditionalOrder order, final BigDecimal executionPrice,
			final BigDecimal value, final BigDecimal fee, final BigDecimal cash, final Instant now) {
		final var holdingOpt = portfolioRepository.findHolding(userId, order.symbol())
				.filter(h -> h.quantity().compareTo(order.quantity()) >= 0);
		if (holdingOpt.isEmpty()) {
			return Optional.empty();
		}
		final var holding = holdingOpt.get();
		final var proceeds = value.subtract(fee);
		final var realizedProfit = proceeds.subtract(order.quantity().multiply(holding.averagePrice()))
				.setScale(CASH_SCALE, RoundingMode.HALF_UP);
		final var remaining = holding.quantity().subtract(order.quantity());
		portfolioRepository.updateCash(userId, cash.add(proceeds));
		if (remaining.signum() == 0) {
			portfolioRepository.deleteHolding(userId, order.symbol());
		} else {
			portfolioRepository.saveHolding(userId, new Holding(order.symbol(), remaining, holding.averagePrice()));
		}
		return Optional.of(portfolioRepository.saveTrade(userId,
				new Trade(0, order.symbol(), TradeSide.SELL, order.quantity(), executionPrice, value, fee, realizedProfit, now)));
	}
}
