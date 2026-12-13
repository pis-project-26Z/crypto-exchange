package com.pis.cryptoexchange.infrastructure.web.price;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.pis.cryptoexchange.api.PricesApiDelegate;
import com.pis.cryptoexchange.api.model.CandleListRest;
import com.pis.cryptoexchange.api.model.HistoryRangeRest;
import com.pis.cryptoexchange.api.model.PriceRest;
import com.pis.cryptoexchange.domain.price.HistoryRange;
import com.pis.cryptoexchange.interfaces.ingoing.price.CandleUseCase;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
class PricesDelegate implements PricesApiDelegate {

	private static final long STREAM_TIMEOUT_MILLIS = Duration.ofHours(1).toMillis();
	private static final String PRICE_EVENT = "price";

	private final PriceUseCase priceUseCase;
	private final CandleUseCase candleUseCase;
	private final PriceRestMapper priceRestMapper;
	private final Counter sseErrorsCounter;
	private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

	PricesDelegate(final PriceUseCase priceUseCase, final CandleUseCase candleUseCase,
			final PriceRestMapper priceRestMapper, final MeterRegistry meterRegistry) {
		this.priceUseCase = priceUseCase;
		this.candleUseCase = candleUseCase;
		this.priceRestMapper = priceRestMapper;
		this.sseErrorsCounter = Counter.builder("cryptoexchange.prices.sse.errors")
				.description("Number of SSE price stream send errors")
				.register(meterRegistry);
		Gauge.builder("cryptoexchange.prices.sse.clients", emitters, List::size)
				.description("Number of active SSE price stream clients")
				.register(meterRegistry);
	}

	@Override
	public ResponseEntity<SseEmitter> streamPrices() {
		final var emitter = new SseEmitter(STREAM_TIMEOUT_MILLIS);
		emitter.onCompletion(() -> emitters.remove(emitter));
		emitter.onTimeout(emitter::complete);
		emitter.onError(error -> emitters.remove(emitter));
		emitters.add(emitter);
		send(emitter, currentPrices());
		return ResponseEntity.ok(emitter);
	}

	@Override
	public ResponseEntity<CandleListRest> getPriceHistory(final String symbol, final @Nullable HistoryRangeRest range) {
		final var historyRange = range == null ? HistoryRange.HOUR : priceRestMapper.toDomain(range);
		return ResponseEntity.ok(priceRestMapper.toRest(candleUseCase.findHistory(symbol, historyRange)));
	}

	@Scheduled(fixedRate = 500)
	void sendPrices() {
		if (emitters.isEmpty()) {
			return;
		}
		final var prices = currentPrices();
		emitters.forEach(emitter -> send(emitter, prices));
	}

	private List<PriceRest> currentPrices() {
		return priceUseCase.findAllCurrent().stream()
				.map(priceRestMapper::toRest)
				.toList();
	}

	private void send(final SseEmitter emitter, final List<PriceRest> prices) {
		try {
			for (final var price : prices) {
				emitter.send(SseEmitter.event().name(PRICE_EVENT).data(price, MediaType.APPLICATION_JSON));
			}
		} catch (final IOException | IllegalStateException e) {
			// The browser went away; drop the stream instead of failing every later send
			sseErrorsCounter.increment();
			log.debug("Dropping a closed price stream: {}", e.getMessage());
			emitters.remove(emitter);
			emitter.completeWithError(e);
		}
	}
}
