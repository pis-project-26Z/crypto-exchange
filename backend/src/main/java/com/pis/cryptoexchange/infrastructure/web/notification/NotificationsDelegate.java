package com.pis.cryptoexchange.infrastructure.web.notification;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.pis.cryptoexchange.api.NotificationsApiDelegate;
import com.pis.cryptoexchange.domain.notification.UserNotification;
import com.pis.cryptoexchange.infrastructure.security.user.CurrentUser;
import com.pis.cryptoexchange.interfaces.outgoing.notification.NotificationPublisher;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
class NotificationsDelegate implements NotificationsApiDelegate, NotificationPublisher {

	private static final long STREAM_TIMEOUT_MILLIS = Duration.ofHours(1).toMillis();
	private static final String ORDER_FILLED_EVENT = "order_filled";
	private static final String PRICE_ALERT_EVENT = "price_alert";

	private final CurrentUser currentUser;
	private final Counter sseErrorsCounter;
	private final Map<Long, List<SseEmitter>> emittersByUser = new ConcurrentHashMap<>();

	NotificationsDelegate(final CurrentUser currentUser, final MeterRegistry meterRegistry) {
		this.currentUser = currentUser;
		this.sseErrorsCounter = Counter.builder("cryptoexchange.notifications.sse.errors")
				.description("Number of SSE notification stream send errors")
				.register(meterRegistry);
		Gauge.builder("cryptoexchange.notifications.sse.clients", emittersByUser,
				map -> map.values().stream().mapToInt(List::size).sum())
				.description("Number of active SSE notification stream clients")
				.register(meterRegistry);
	}

	@Override
	public ResponseEntity<SseEmitter> streamNotifications() {
		final long userId = currentUser.get().id();
		final var emitter = new SseEmitter(STREAM_TIMEOUT_MILLIS);
		final var userEmitters = emittersByUser.computeIfAbsent(userId, ignored -> new CopyOnWriteArrayList<>());
		emitter.onCompletion(() -> removeEmitter(userId, emitter));
		emitter.onTimeout(emitter::complete);
		emitter.onError(error -> removeEmitter(userId, emitter));
		userEmitters.add(emitter);
		sendComment(userId, emitter, "connected");
		return ResponseEntity.ok(emitter);
	}

	@Override
	public void publish(final long userId, final UserNotification notification) {
		final var userEmitters = emittersByUser.get(userId);
		if (userEmitters == null || userEmitters.isEmpty()) {
			return;
		}
		final var eventName = switch (notification) {
			case UserNotification.OrderFilled ignored -> ORDER_FILLED_EVENT;
			case UserNotification.PriceAlertTriggered ignored -> PRICE_ALERT_EVENT;
		};
		for (final var emitter : userEmitters) {
			try {
				emitter.send(SseEmitter.event().name(eventName).data(notification, MediaType.APPLICATION_JSON));
			} catch (final IOException | IllegalStateException e) {
				dropEmitter(userId, emitter, e);
			}
		}
	}

	@Scheduled(fixedRate = 30_000)
	void sendHeartbeats() {
		emittersByUser.forEach((userId, emitters) -> {
			for (final var emitter : emitters) {
				sendComment(userId, emitter, "heartbeat");
			}
		});
	}

	private void sendComment(final long userId, final SseEmitter emitter, final String comment) {
		try {
			emitter.send(SseEmitter.event().comment(comment));
		} catch (final IOException | IllegalStateException e) {
			dropEmitter(userId, emitter, e);
		}
	}

	private void dropEmitter(final long userId, final SseEmitter emitter, final Exception error) {
		sseErrorsCounter.increment();
		log.debug("Dropping a closed notification stream for user {}: {}", userId, error.getMessage());
		removeEmitter(userId, emitter);
		emitter.completeWithError(error);
	}

	private void removeEmitter(final long userId, final SseEmitter emitter) {
		emittersByUser.computeIfPresent(userId, (ignored, emitters) -> {
			emitters.remove(emitter);
			return emitters.isEmpty() ? null : emitters;
		});
	}
}
