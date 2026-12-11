package com.pis.cryptoexchange.interfaces.outgoing.portfolio;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.pis.cryptoexchange.domain.portfolio.Holding;
import com.pis.cryptoexchange.domain.portfolio.Portfolio;
import com.pis.cryptoexchange.domain.portfolio.Trade;

public interface PortfolioRepository {

	void create(long userId, BigDecimal cash);

	Optional<Portfolio> find(long userId);

	/**
	 * Returns the cash and locks the portfolio until the transaction ends, so trades of one user run one after another.
	 */
	BigDecimal lockCash(long userId);

	void updateCash(long userId, BigDecimal cash);

	Optional<Holding> findHolding(long userId, String symbol);

	void saveHolding(long userId, Holding holding);

	void deleteHolding(long userId, String symbol);

	Trade saveTrade(long userId, Trade trade);

	List<Trade> findTrades(long userId);
}
