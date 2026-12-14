package com.pis.cryptoexchange.domain.order;

public class OrderNotFoundException extends RuntimeException {

	public OrderNotFoundException(final long orderId) {
		super("Order not found: " + orderId);
	}
}
