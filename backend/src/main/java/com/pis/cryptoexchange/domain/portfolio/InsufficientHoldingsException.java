package com.pis.cryptoexchange.domain.portfolio;

public class InsufficientHoldingsException extends RuntimeException {

	public InsufficientHoldingsException() {
		super("Not enough of the currency to sell");
	}
}
