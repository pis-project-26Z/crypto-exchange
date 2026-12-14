package com.pis.cryptoexchange.domain.alert;

public class AlertNotFoundException extends RuntimeException {

	public AlertNotFoundException(final long alertId) {
		super("Price alert not found: " + alertId);
	}
}
