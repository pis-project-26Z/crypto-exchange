package com.pis.cryptoexchange.domain.portfolio;

public class AmountTooSmallException extends RuntimeException {

	public AmountTooSmallException() {
		super("The quantity rounds down to zero");
	}
}
