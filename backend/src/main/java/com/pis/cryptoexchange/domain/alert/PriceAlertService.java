package com.pis.cryptoexchange.domain.alert;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import com.pis.cryptoexchange.domain.notification.UserNotification;
import com.pis.cryptoexchange.domain.pagination.Cursor;
import com.pis.cryptoexchange.domain.pagination.CursorPage;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;
import com.pis.cryptoexchange.domain.portfolio.TradingProperties;
import com.pis.cryptoexchange.domain.portfolio.UnknownSymbolException;
import com.pis.cryptoexchange.domain.price.PriceUpdatedEvent;
import com.pis.cryptoexchange.interfaces.ingoing.alert.PriceAlertUseCase;
import com.pis.cryptoexchange.interfaces.outgoing.alert.PriceAlertRepository;
import com.pis.cryptoexchange.interfaces.outgoing.notification.NotificationPublisher;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
class PriceAlertService implements PriceAlertUseCase {

	private final PriceAlertRepository alertRepository;
	private final NotificationPublisher notificationPublisher;
	private final TradingProperties properties;
	private final Clock clock;
	private final MeterRegistry meterRegistry;

	private final Map<String, Map<Long, ActiveAlertTrigger>> activeAlertsBySymbol = new ConcurrentHashMap<>();

	private record ActiveAlertTrigger(long id, long userId, AlertCondition condition, BigDecimal targetPrice) {
	}

	@EventListener(ApplicationReadyEvent.class)
	void loadActiveAlerts() {
		for (final var alert : alertRepository.findAllActive()) {
			indexAlert(alert);
		}
	}

	@Override
	public PriceAlert create(final long userId, final CreateAlertCommand command) {
		if (!properties.quantitySteps().containsKey(command.symbol())) {
			throw new UnknownSymbolException(command.symbol());
		}
		if (command.targetPrice().signum() <= 0) {
			throw new InvalidAlertException();
		}
		final var saved = alertRepository.create(new PriceAlert(
				0, userId, command.symbol(), command.condition(), command.targetPrice(),
				AlertStatus.ACTIVE, null, clock.instant(), null));
		indexAlert(saved);
		meterRegistry.counter("cryptoexchange.alerts.created",
				"symbol", saved.symbol(), "condition", saved.condition().name()).increment();
		return saved;
	}

	@Override
	public void delete(final long userId, final long alertId) {
		if (!alertRepository.deleteByIdAndUserId(alertId, userId)) {
			throw new AlertNotFoundException(alertId);
		}
		for (final var triggers : activeAlertsBySymbol.values()) {
			triggers.remove(alertId);
		}
	}

	@Override
	public CursorPage<PriceAlert> findAlerts(final long userId, final @Nullable String symbol,
			final @Nullable AlertStatus status, final CursorPageRequest page) {
		final var normalizedSymbol = symbol == null || symbol.isBlank() ? null : symbol;
		final var fetched = alertRepository.findByUserId(userId, normalizedSymbol, status, page);
		return CursorPage.fromFetched(fetched, page.limit(), alert -> new Cursor(alert.createdAt(), alert.id()));
	}

	@EventListener
	void onPriceUpdated(final PriceUpdatedEvent event) {
		final var price = event.price();
		final var triggers = activeAlertsBySymbol.get(price.symbol());
		if (triggers == null || triggers.isEmpty()) {
			return;
		}
		final var matched = new ArrayList<ActiveAlertTrigger>();
		for (final var trigger : triggers.values()) {
			if (trigger.condition().isTriggeredBy(price.price(), trigger.targetPrice())) {
				matched.add(trigger);
			}
		}
		for (final var trigger : matched) {
			try {
				final var now = clock.instant();
				final boolean triggered = alertRepository.markTriggered(trigger.id(), price.price(), now);
				unindexAlert(price.symbol(), trigger.id());
				if (triggered) {
					meterRegistry.counter("cryptoexchange.alerts.triggered",
							"symbol", price.symbol(), "condition", trigger.condition().name()).increment();
					notificationPublisher.publish(trigger.userId(), new UserNotification.PriceAlertTriggered(
							trigger.id(), price.symbol(), trigger.condition(), trigger.targetPrice(), price.price(), now));
				}
			} catch (final Exception e) {
				log.warn("Failed to trigger price alert {}", trigger.id(), e);
			}
		}
	}

	private void indexAlert(final PriceAlert alert) {
		activeAlertsBySymbol
				.computeIfAbsent(alert.symbol(), ignored -> new ConcurrentHashMap<>())
				.put(alert.id(), new ActiveAlertTrigger(alert.id(), alert.userId(), alert.condition(), alert.targetPrice()));
	}

	private void unindexAlert(final String symbol, final long alertId) {
		final var triggers = activeAlertsBySymbol.get(symbol);
		if (triggers != null) {
			triggers.remove(alertId);
		}
	}
}
