package com.pis.cryptoexchange.domain.pagination;

public class InvalidCursorException extends RuntimeException {

	public InvalidCursorException(final String message) {
		super(message);
	}
}
