package com.pis.cryptoexchange.domain.order;

public class OrderNotOpenException extends RuntimeException {

	public OrderNotOpenException(final long orderId) {
		super("Order is not open: " + orderId);
	}
}
