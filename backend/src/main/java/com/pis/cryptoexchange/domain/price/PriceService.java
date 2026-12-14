package com.pis.cryptoexchange.domain.price;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
class PriceService implements PriceUseCase {

	private final Map<String, Price> currentPrices = new ConcurrentHashMap<>();
	private final ApplicationEventPublisher eventPublisher;

	@Autowired
	PriceService(final ApplicationEventPublisher eventPublisher) {
		this.eventPublisher = eventPublisher;
	}

	PriceService() {
		this(event -> {
		});
	}

	@Override
	public void update(final Price price) {
		currentPrices.put(price.symbol(), price);
		log.debug("{} price={}", price.symbol(), price.price().stripTrailingZeros().toPlainString());
		eventPublisher.publishEvent(new PriceUpdatedEvent(price));
	}

	@Override
	public Optional<Price> findCurrent(final String symbol) {
		return Optional.ofNullable(currentPrices.get(symbol));
	}

	@Override
	public List<Price> findAllCurrent() {
		return currentPrices.values().stream()
				.sorted(Comparator.comparing(Price::symbol))
				.toList();
	}
}
