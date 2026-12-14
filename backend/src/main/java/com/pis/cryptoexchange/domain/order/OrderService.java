package com.pis.cryptoexchange.domain.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pis.cryptoexchange.domain.notification.UserNotification;
import com.pis.cryptoexchange.domain.pagination.Cursor;
import com.pis.cryptoexchange.domain.pagination.CursorPage;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;
import com.pis.cryptoexchange.domain.portfolio.AmountTooSmallException;
import com.pis.cryptoexchange.domain.portfolio.InsufficientFundsException;
import com.pis.cryptoexchange.domain.portfolio.InsufficientHoldingsException;
import com.pis.cryptoexchange.domain.portfolio.InvalidOrderException;
import com.pis.cryptoexchange.domain.portfolio.PriceUnavailableException;
import com.pis.cryptoexchange.domain.portfolio.TradingProperties;
import com.pis.cryptoexchange.domain.portfolio.UnknownSymbolException;
import com.pis.cryptoexchange.domain.price.PriceUpdatedEvent;
import com.pis.cryptoexchange.interfaces.ingoing.order.OrderUseCase;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;
import com.pis.cryptoexchange.interfaces.outgoing.notification.NotificationPublisher;
import com.pis.cryptoexchange.interfaces.outgoing.order.OrderRepository;
import com.pis.cryptoexchange.interfaces.outgoing.portfolio.PortfolioRepository;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
class OrderService implements OrderUseCase {

	private static final int CASH_SCALE = 2;
	private static final int QUANTITY_SCALE = 8;
	private static final BigDecimal HUNDRED = new BigDecimal("100");

	private final OrderRepository orderRepository;
	private final PortfolioRepository portfolioRepository;
	private final PriceUseCase priceUseCase;
	private final OrderFillExecutor orderFillExecutor;
	private final NotificationPublisher notificationPublisher;
	private final TradingProperties properties;
	private final Clock clock;
	private final MeterRegistry meterRegistry;

	private final Map<String, Map<Long, OpenOrderTrigger>> openOrdersBySymbol = new ConcurrentHashMap<>();

	private record OpenOrderTrigger(
			long id,
			long userId,
			OrderType type,
			@Nullable BigDecimal targetPrice,
			@Nullable BigDecimal stopPrice,
			@Nullable BigDecimal trailPercent,
			@Nullable BigDecimal peakPrice) {

		boolean isTriggeredBy(final BigDecimal livePrice) {
			return switch (type) {
				case LIMIT_BUY -> targetPrice != null && livePrice.compareTo(targetPrice) <= 0;
				case LIMIT_SELL -> targetPrice != null && livePrice.compareTo(targetPrice) >= 0;
				case OCO -> (targetPrice != null && livePrice.compareTo(targetPrice) >= 0)
						|| (stopPrice != null && livePrice.compareTo(stopPrice) <= 0);
				case TRAILING_STOP -> stopPrice != null && livePrice.compareTo(stopPrice) <= 0;
			};
		}
	}

	@EventListener(ApplicationReadyEvent.class)
	void loadOpenOrders() {
		for (final var order : orderRepository.findAllOpen()) {
			indexOrder(order);
		}
	}

	private record ResolvedParams(
			@Nullable BigDecimal targetPrice,
			@Nullable BigDecimal stopPrice,
			@Nullable BigDecimal trailPercent,
			@Nullable BigDecimal peakPrice,
			BigDecimal conversionPrice) {
	}

	@Override
	@Transactional
	public ConditionalOrder place(final long userId, final CreateOrderCommand command) {
		final var step = properties.quantitySteps().get(command.symbol());
		if (step == null) {
			throw new UnknownSymbolException(command.symbol());
		}

		final var params = resolveParams(command);
		final var quantity = roundDownToStep(requestedQuantity(command, params.conversionPrice()), step);
		if (quantity.signum() == 0) {
			throw new AmountTooSmallException();
		}

		final var cash = portfolioRepository.lockCash(userId);
		final BigDecimal reservedCash;
		final BigDecimal reservedQuantity;

		if (command.type().isBuy()) {
			final var limitPrice = params.targetPrice();
			if (limitPrice == null) {
				throw new InvalidOrderException();
			}
			final var value = quantity.multiply(limitPrice).setScale(CASH_SCALE, RoundingMode.HALF_UP);
			final var fee = value.multiply(properties.feeRate()).setScale(CASH_SCALE, RoundingMode.HALF_UP);
			reservedCash = value.add(fee);
			reservedQuantity = BigDecimal.ZERO;
			if (cash.compareTo(reservedCash) < 0) {
				throw new InsufficientFundsException();
			}
			portfolioRepository.updateCash(userId, cash.subtract(reservedCash));
		} else {
			portfolioRepository.findHolding(userId, command.symbol())
					.filter(h -> h.availableQuantity().compareTo(quantity) >= 0)
					.orElseThrow(InsufficientHoldingsException::new);
			reservedCash = BigDecimal.ZERO;
			reservedQuantity = quantity;
		}

		final var saved = orderRepository.create(new ConditionalOrder(
				0, userId, command.symbol(), command.type(), params.targetPrice(), params.stopPrice(),
				params.trailPercent(), params.peakPrice(), quantity, reservedCash, reservedQuantity,
				OrderStatus.OPEN, null, null, null, clock.instant(), null));
		indexOrder(saved);
		meterRegistry.counter("cryptoexchange.orders.created",
				"symbol", saved.symbol(), "type", saved.type().name()).increment();
		return saved;
	}

	private ResolvedParams resolveParams(final CreateOrderCommand command) {
		return switch (command.type()) {
			case LIMIT_BUY, LIMIT_SELL -> {
				final var limitPrice = command.targetPrice();
				if (limitPrice == null || limitPrice.signum() <= 0) {
					throw new InvalidOrderException();
				}
				yield new ResolvedParams(limitPrice, null, null, null, limitPrice);
			}
			case OCO -> {
				final var tp = command.targetPrice();
				final var sl = command.stopPrice();
				if (tp == null || sl == null || sl.signum() <= 0 || tp.compareTo(sl) <= 0) {
					throw new InvalidOrderException();
				}
				final var conversionPrice = command.amount() != null ? currentPriceOrThrow(command.symbol()) : tp;
				yield new ResolvedParams(tp, sl, null, null, conversionPrice);
			}
			case TRAILING_STOP -> {
				final var trail = command.trailPercent();
				if (trail == null || trail.signum() <= 0 || trail.compareTo(HUNDRED) >= 0) {
					throw new InvalidOrderException();
				}
				final var livePrice = currentPriceOrThrow(command.symbol());
				final var initialStop = ConditionalOrder.trailingStopPrice(livePrice, trail);
				yield new ResolvedParams(null, initialStop, trail, livePrice, livePrice);
			}
		};
	}

	@Override
	@Transactional
	public void cancel(final long userId, final long orderId) {
		final var cash = portfolioRepository.lockCash(userId);
		final var order = orderRepository.findByIdAndUserId(orderId, userId)
				.orElseThrow(() -> new OrderNotFoundException(orderId));
		if (order.status() != OrderStatus.OPEN) {
			throw new OrderNotOpenException(orderId);
		}
		if (!orderRepository.markCancelled(orderId, userId)) {
			throw new OrderNotOpenException(orderId);
		}
		if (order.reservedCash().signum() > 0) {
			portfolioRepository.updateCash(userId, cash.add(order.reservedCash()));
		}
		unindexOrder(order.symbol(), order.id());
		meterRegistry.counter("cryptoexchange.orders.cancelled",
				"symbol", order.symbol(), "type", order.type().name()).increment();
	}

	@Override
	public CursorPage<ConditionalOrder> findOrders(final long userId, final @Nullable String symbol,
			final @Nullable OrderStatus status, final CursorPageRequest page) {
		final var normalizedSymbol = symbol == null || symbol.isBlank() ? null : symbol;
		final var fetched = orderRepository.findByUserId(userId, normalizedSymbol, status, page);
		return CursorPage.fromFetched(fetched, page.limit(), order -> new Cursor(order.createdAt(), order.id()));
	}

	@EventListener
	void onPriceUpdated(final PriceUpdatedEvent event) {
		final var price = event.price();
		final var triggers = openOrdersBySymbol.get(price.symbol());
		if (triggers == null || triggers.isEmpty()) {
			return;
		}
		final var matched = new ArrayList<OpenOrderTrigger>();
		for (final var trigger : triggers.values()) {
			if (trigger.type() == OrderType.TRAILING_STOP
					&& trigger.peakPrice() != null
					&& trigger.trailPercent() != null
					&& price.price().compareTo(trigger.peakPrice()) > 0) {
				final var newStop = ConditionalOrder.trailingStopPrice(price.price(), trigger.trailPercent());
				triggers.put(trigger.id(), new OpenOrderTrigger(
						trigger.id(), trigger.userId(), trigger.type(), null, newStop, trigger.trailPercent(), price.price()));
				try {
					orderRepository.updateTrailingPeak(trigger.id(), price.price(), newStop);
				} catch (final Exception e) {
					log.warn("Failed to persist trailing stop peak for order {}", trigger.id(), e);
				}
			} else if (trigger.isTriggeredBy(price.price())) {
				matched.add(trigger);
			}
		}
		for (final var trigger : matched) {
			try {
				final var result = orderFillExecutor.tryFill(trigger.id(), trigger.userId(), price.price());
				unindexOrder(price.symbol(), trigger.id());
				result.ifPresent(filled -> {
					final var order = filled.order();
					final var trade = filled.trade();
					meterRegistry.counter("cryptoexchange.orders.filled",
							"symbol", order.symbol(), "type", order.type().name()).increment();
					notificationPublisher.publish(order.userId(), new UserNotification.OrderFilled(
							order.id(), trade.id(), order.symbol(), order.type(), filled.trigger(), trade.side(),
							trade.quantity(), trade.price(), trade.realizedProfit(), trade.executedAt()));
				});
			} catch (final Exception e) {
				log.warn("Failed to fill conditional order {}", trigger.id(), e);
			}
		}
	}

	private BigDecimal currentPriceOrThrow(final String symbol) {
		return priceUseCase.findCurrent(symbol)
				.orElseThrow(() -> new PriceUnavailableException(symbol))
				.price();
	}

	private void indexOrder(final ConditionalOrder order) {
		openOrdersBySymbol
				.computeIfAbsent(order.symbol(), ignored -> new ConcurrentHashMap<>())
				.put(order.id(), new OpenOrderTrigger(
						order.id(), order.userId(), order.type(), order.targetPrice(),
						order.stopPrice(), order.trailPercent(), order.peakPrice()));
	}

	private void unindexOrder(final String symbol, final long orderId) {
		final var triggers = openOrdersBySymbol.get(symbol);
		if (triggers != null) {
			triggers.remove(orderId);
		}
	}

	private static BigDecimal requestedQuantity(final CreateOrderCommand command, final BigDecimal conversionPrice) {
		final var quantity = command.quantity();
		final var amount = command.amount();
		if (quantity != null && amount == null && quantity.signum() > 0) {
			return quantity;
		}
		if (amount != null && quantity == null && amount.signum() > 0) {
			return amount.divide(conversionPrice, QUANTITY_SCALE, RoundingMode.DOWN);
		}
		throw new InvalidOrderException();
	}

	private static BigDecimal roundDownToStep(final BigDecimal quantity, final BigDecimal step) {
		return quantity.divide(step, 0, RoundingMode.DOWN).multiply(step).setScale(QUANTITY_SCALE, RoundingMode.DOWN);
	}
}
