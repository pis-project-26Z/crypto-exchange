package com.pis.cryptoexchange.infrastructure.web.notification;

import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.pis.cryptoexchange.domain.alert.AlertCondition;
import com.pis.cryptoexchange.domain.notification.UserNotification;
import com.pis.cryptoexchange.domain.order.OrderFillTrigger;
import com.pis.cryptoexchange.domain.order.OrderType;
import com.pis.cryptoexchange.domain.portfolio.TradeSide;
import com.pis.cryptoexchange.domain.user.User;
import com.pis.cryptoexchange.infrastructure.security.user.CurrentUser;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@ExtendWith({MockitoExtension.class, SoftAssertionsExtension.class})
class NotificationsDelegateTest {

	private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");

	@Mock
	private CurrentUser currentUser;

	private SimpleMeterRegistry meterRegistry;
	private NotificationsDelegate delegate;

	@BeforeEach
	void setUp() {
		meterRegistry = new SimpleMeterRegistry();
		delegate = new NotificationsDelegate(currentUser, meterRegistry);
	}

	@Test
	void testPublishAndHeartbeat_whenUserConnected_shouldTrackClientAndSendEvents(final SoftAssertions softly) {
		// given
		when(currentUser.get()).thenReturn(new User(42L, "trader@example.com", "{bcrypt}hash"));

		// when: stream opened
		final var response = delegate.streamNotifications();
		softly.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		softly.assertThat(meterRegistry.get("cryptoexchange.notifications.sse.clients").gauge().value()).isEqualTo(1.0);

		// when: publish both event types and heartbeats (and publish to another user without clients)
		delegate.publish(99L, new UserNotification.PriceAlertTriggered(
				1L, "BTCUSDT", AlertCondition.ABOVE, new BigDecimal("70000"), new BigDecimal("70100"), NOW));
		delegate.publish(42L, new UserNotification.OrderFilled(
				5L, 10L, "BTCUSDT", OrderType.OCO, OrderFillTrigger.TAKE_PROFIT, TradeSide.SELL,
				new BigDecimal("0.1"), new BigDecimal("65000"), new BigDecimal("490.00"), NOW));
		delegate.publish(42L, new UserNotification.PriceAlertTriggered(
				2L, "ETHUSDT", AlertCondition.BELOW, new BigDecimal("3000"), new BigDecimal("2990"), NOW));
		delegate.sendHeartbeats();

		// when: emitter completes -> removed from registry
		final var emitter = response.getBody();
		softly.assertThat(emitter).isNotNull();
		if (emitter != null) {
			emitter.complete();
			// publishing to a completed emitter hits IllegalStateException and drops it cleanly
			delegate.publish(42L, new UserNotification.PriceAlertTriggered(
					3L, "SOLUSDT", AlertCondition.ABOVE, new BigDecimal("200"), new BigDecimal("201"), NOW));
		}

		// then
		softly.assertThat(meterRegistry.get("cryptoexchange.notifications.sse.clients").gauge().value()).isEqualTo(0.0);
	}
}
