package com.pis.cryptoexchange.interfaces.ingoing.portfolio;

import java.util.List;

import com.pis.cryptoexchange.domain.portfolio.Portfolio;
import com.pis.cryptoexchange.domain.portfolio.Trade;
import com.pis.cryptoexchange.domain.portfolio.TradeOrder;

public interface PortfolioUseCase {

	void open(long userId);

	Portfolio get(long userId);

	Trade trade(long userId, TradeOrder order);

	List<Trade> findTrades(long userId);
}
