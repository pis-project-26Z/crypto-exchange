package com.pis.cryptoexchange.domain.order;

import com.pis.cryptoexchange.domain.portfolio.TradeSide;

public enum OrderType {
	LIMIT_BUY,
	LIMIT_SELL,
	OCO,
	TRAILING_STOP;

	public boolean isBuy() {
		return this == LIMIT_BUY;
	}

	public TradeSide side() {
		return isBuy() ? TradeSide.BUY : TradeSide.SELL;
	}
}
