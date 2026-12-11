package com.pis.cryptoexchange.domain.portfolio;

public class UnknownSymbolException extends RuntimeException {

	public UnknownSymbolException(final String symbol) {
		super("Symbol " + symbol + " cannot be traded");
	}
}
