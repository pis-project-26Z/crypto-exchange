package com.pis.cryptoexchange.domain.alert;

public class InvalidAlertException extends RuntimeException {

	public InvalidAlertException() {
		super("Target price must be positive.");
	}
}
