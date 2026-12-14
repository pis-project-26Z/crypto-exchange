package com.pis.cryptoexchange.domain.alert;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pis.cryptoexchange.domain.notification.UserNotification;
import com.pis.cryptoexchange.domain.portfolio.TradingProperties;
import com.pis.cryptoexchange.domain.portfolio.UnknownSymbolException;
import com.pis.cryptoexchange.domain.price.Price;
import com.pis.cryptoexchange.domain.price.PriceUpdatedEvent;
import com.pis.cryptoexchange.interfaces.outgoing.alert.PriceAlertRepository;
import com.pis.cryptoexchange.interfaces.outgoing.notification.NotificationPublisher;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@ExtendWith({MockitoExtension.class, SoftAssertionsExtension.class})
class PriceAlertServiceTest {

	private static final long USER_ID = 1L;
	private static final String BTC = "BTCUSDT";
	private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");
	private static final TradingProperties PROPERTIES = new TradingProperties(
			new BigDecimal("100000"), new BigDecimal("0.001"), Map.of(BTC, new BigDecimal("0.00001")));

	@Mock
	private PriceAlertRepository alertRepository;

	@Mock
	private NotificationPublisher notificationPublisher;

	private PriceAlertService alertService;

	@BeforeEach
	void setUp() {
		alertService = new PriceAlertService(alertRepository, notificationPublisher, PROPERTIES,
				Clock.fixed(NOW, ZoneOffset.UTC), new SimpleMeterRegistry());
	}

	@Test
	void testCreateAndTrigger_whenPriceCrossesAboveTarget_shouldMarkTriggeredAndPublishNotification(final SoftAssertions softly) {
		// given
		when(alertRepository.create(any())).thenAnswer(call -> call.<PriceAlert>getArgument(0).withId(3L));
		when(alertRepository.markTriggered(3L, new BigDecimal("105050"), NOW)).thenReturn(true);

		final var created = alertService.create(USER_ID, new CreateAlertCommand(
				BTC, AlertCondition.ABOVE, new BigDecimal("105000")));
		softly.assertThat(created.id()).isEqualTo(3L);
		softly.assertThat(created.status()).isEqualTo(AlertStatus.ACTIVE);

		// when: still below target
		alertService.onPriceUpdated(new PriceUpdatedEvent(new Price(BTC, new BigDecimal("104999"), NOW)));
		verify(alertRepository, never()).markTriggered(eq(3L), any(), any());

		// when: crosses target
		alertService.onPriceUpdated(new PriceUpdatedEvent(new Price(BTC, new BigDecimal("105050"), NOW)));

		// then
		final var notifCaptor = ArgumentCaptor.forClass(UserNotification.class);
		verify(notificationPublisher).publish(eq(USER_ID), notifCaptor.capture());
		softly.assertThat(notifCaptor.getValue()).isEqualTo(new UserNotification.PriceAlertTriggered(
				3L, BTC, AlertCondition.ABOVE, new BigDecimal("105000"), new BigDecimal("105050"), NOW));
	}

	@Test
	void testCreate_whenInvalidSymbolOrNonPositiveTarget_shouldThrow(final SoftAssertions softly) {
		softly.assertThatThrownBy(() -> alertService.create(USER_ID, new CreateAlertCommand(
				"DOGEUSDT", AlertCondition.ABOVE, new BigDecimal("1"))))
				.isInstanceOf(UnknownSymbolException.class);
		softly.assertThatThrownBy(() -> alertService.create(USER_ID, new CreateAlertCommand(
				BTC, AlertCondition.BELOW, BigDecimal.ZERO)))
				.isInstanceOf(InvalidAlertException.class);
	}

	@Test
	void testDelete_whenNotFound_shouldThrow(final SoftAssertions softly) {
		when(alertRepository.deleteByIdAndUserId(99L, USER_ID)).thenReturn(false);

		softly.assertThatThrownBy(() -> alertService.delete(USER_ID, 99L))
				.isInstanceOf(AlertNotFoundException.class);
	}

	@Test
	void testCreateAndTrigger_whenBelowConditionCrossed_shouldTriggerAndDeleteRemovesActiveIndex(final SoftAssertions softly) {
		when(alertRepository.create(any())).thenAnswer(call -> call.<PriceAlert>getArgument(0).withId(8L));
		when(alertRepository.markTriggered(8L, new BigDecimal("149"), NOW)).thenReturn(true);
		when(alertRepository.deleteByIdAndUserId(8L, USER_ID)).thenReturn(true);

		alertService.create(USER_ID, new CreateAlertCommand(BTC, AlertCondition.BELOW, new BigDecimal("150")));
		alertService.onPriceUpdated(new PriceUpdatedEvent(new Price(BTC, new BigDecimal("151"), NOW)));
		verify(alertRepository, never()).markTriggered(eq(8L), any(), any());

		alertService.onPriceUpdated(new PriceUpdatedEvent(new Price(BTC, new BigDecimal("149"), NOW)));
		verify(notificationPublisher).publish(eq(USER_ID), eq(new UserNotification.PriceAlertTriggered(
				8L, BTC, AlertCondition.BELOW, new BigDecimal("150"), new BigDecimal("149"), NOW)));

		alertService.delete(USER_ID, 8L);
		softly.assertThat(AlertCondition.BELOW.isTriggeredBy(new BigDecimal("150"), new BigDecimal("150"))).isTrue();
	}
}
