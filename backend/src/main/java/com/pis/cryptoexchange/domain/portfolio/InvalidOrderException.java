package com.pis.cryptoexchange.domain.portfolio;

public class InvalidOrderException extends RuntimeException {

	public InvalidOrderException() {
		super("Exactly one positive quantity or amount is required");
	}
}
