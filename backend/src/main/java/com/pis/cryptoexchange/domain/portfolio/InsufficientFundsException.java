package com.pis.cryptoexchange.domain.portfolio;

public class InsufficientFundsException extends RuntimeException {

	public InsufficientFundsException() {
		super("Not enough cash for this trade");
	}
}
