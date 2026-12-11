package com.pis.cryptoexchange.interfaces.ingoing.price;

import java.util.List;
import java.util.Optional;

import com.pis.cryptoexchange.domain.price.Price;

public interface PriceUseCase {

	void update(Price price);

	Optional<Price> findCurrent(String symbol);

	List<Price> findAllCurrent();
}
