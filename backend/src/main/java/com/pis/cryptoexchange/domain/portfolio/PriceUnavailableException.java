package com.pis.cryptoexchange.domain.portfolio;

public class PriceUnavailableException extends RuntimeException {

	public PriceUnavailableException(final String symbol) {
		super("No price received yet for " + symbol);
	}
}
