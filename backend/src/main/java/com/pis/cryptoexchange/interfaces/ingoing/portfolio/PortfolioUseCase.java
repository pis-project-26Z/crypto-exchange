package com.pis.cryptoexchange.interfaces.ingoing.portfolio;

import org.jspecify.annotations.Nullable;

import com.pis.cryptoexchange.domain.pagination.CursorPage;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;
import com.pis.cryptoexchange.domain.portfolio.Portfolio;
import com.pis.cryptoexchange.domain.portfolio.Trade;
import com.pis.cryptoexchange.domain.portfolio.TradeOrder;
import com.pis.cryptoexchange.domain.portfolio.TradeSide;

public interface PortfolioUseCase {

	void open(long userId);

	Portfolio get(long userId);

	Trade trade(long userId, TradeOrder order);

	CursorPage<Trade> findTrades(long userId, @Nullable String symbol, @Nullable TradeSide side, CursorPageRequest page);
}
