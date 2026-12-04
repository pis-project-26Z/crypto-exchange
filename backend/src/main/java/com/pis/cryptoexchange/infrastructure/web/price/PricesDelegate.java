package com.pis.cryptoexchange.infrastructure.web.price;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.pis.cryptoexchange.api.PricesApiDelegate;
import com.pis.cryptoexchange.api.model.PriceRest;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
class PricesDelegate implements PricesApiDelegate {

	private static final long STREAM_TIMEOUT_MILLIS = Duration.ofHours(1).toMillis();
	private static final String PRICE_EVENT = "price";

	private final PriceUseCase priceUseCase;
	private final PriceRestMapper priceRestMapper;
	private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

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
			log.debug("Dropping a closed price stream: {}", e.getMessage());
			emitters.remove(emitter);
			emitter.completeWithError(e);
		}
	}
}
