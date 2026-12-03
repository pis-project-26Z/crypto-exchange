package com.pis.cryptoexchange.domain.user;

public class EmailTakenException extends RuntimeException {

	public EmailTakenException(final String email) {
		super("An account with email " + email + " already exists");
	}
}
