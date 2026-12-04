package com.pis.cryptoexchange.domain.portfolio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pis.cryptoexchange.interfaces.ingoing.portfolio.PortfolioUseCase;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;
import com.pis.cryptoexchange.interfaces.outgoing.portfolio.PortfolioRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class PortfolioService implements PortfolioUseCase {

	private static final int CASH_SCALE = 2;
	private static final int QUANTITY_SCALE = 8;

	private final PortfolioRepository portfolioRepository;
	private final PriceUseCase priceUseCase;
	private final TradingProperties properties;
	private final Clock clock;

	@Override
	public void open(final long userId) {
		portfolioRepository.create(userId, properties.startingBalance());
	}

	@Override
	public Portfolio get(final long userId) {
		return portfolioRepository.find(userId)
				.orElseThrow(() -> new IllegalStateException("User " + userId + " has no portfolio"));
	}

	@Override
	@Transactional
	public Trade trade(final long userId, final TradeOrder order) {
		final var step = properties.quantitySteps().get(order.symbol());
		if (step == null) {
			throw new UnknownSymbolException(order.symbol());
		}
		final var price = priceUseCase.findCurrent(order.symbol())
				.orElseThrow(() -> new PriceUnavailableException(order.symbol()))
				.price();
		final var quantity = roundDownToStep(requestedQuantity(order, price), step);
		if (quantity.signum() == 0) {
			throw new AmountTooSmallException();
		}
		final var value = quantity.multiply(price).setScale(CASH_SCALE, RoundingMode.HALF_UP);
		final var fee = value.multiply(properties.feeRate()).setScale(CASH_SCALE, RoundingMode.HALF_UP);
		final var cash = portfolioRepository.lockCash(userId);
		final var trade = switch (order.side()) {
			case BUY -> buy(userId, order.symbol(), quantity, price, value, fee, cash);
			case SELL -> sell(userId, order.symbol(), quantity, price, value, fee, cash);
		};
		return portfolioRepository.saveTrade(userId, trade);
	}

	@Override
	public List<Trade> findTrades(final long userId) {
		return portfolioRepository.findTrades(userId);
	}

	private Trade buy(final long userId, final String symbol, final BigDecimal quantity, final BigDecimal price,
			final BigDecimal value, final BigDecimal fee, final BigDecimal cash) {
		final var cost = value.add(fee);
		if (cash.compareTo(cost) < 0) {
			throw new InsufficientFundsException();
		}
		final var holding = portfolioRepository.findHolding(userId, symbol);
		final var oldQuantity = holding.map(Holding::quantity).orElse(BigDecimal.ZERO);
		final var oldCost = holding.map(h -> h.quantity().multiply(h.averagePrice())).orElse(BigDecimal.ZERO);
		final var newQuantity = oldQuantity.add(quantity);
		final var averagePrice = oldCost.add(cost).divide(newQuantity, QUANTITY_SCALE, RoundingMode.HALF_UP);
		portfolioRepository.updateCash(userId, cash.subtract(cost));
		portfolioRepository.saveHolding(userId, new Holding(symbol, newQuantity, averagePrice));
		return newTrade(symbol, TradeSide.BUY, quantity, price, value, fee, null);
	}

	private Trade sell(final long userId, final String symbol, final BigDecimal quantity, final BigDecimal price,
			final BigDecimal value, final BigDecimal fee, final BigDecimal cash) {
		final var holding = portfolioRepository.findHolding(userId, symbol)
				.filter(h -> h.quantity().compareTo(quantity) >= 0)
				.orElseThrow(InsufficientHoldingsException::new);
		final var proceeds = value.subtract(fee);
		final var realizedProfit = proceeds.subtract(quantity.multiply(holding.averagePrice()))
				.setScale(CASH_SCALE, RoundingMode.HALF_UP);
		final var remaining = holding.quantity().subtract(quantity);
		portfolioRepository.updateCash(userId, cash.add(proceeds));
		if (remaining.signum() == 0) {
			portfolioRepository.deleteHolding(userId, symbol);
		} else {
			portfolioRepository.saveHolding(userId, new Holding(symbol, remaining, holding.averagePrice()));
		}
		return newTrade(symbol, TradeSide.SELL, quantity, price, value, fee, realizedProfit);
	}

	private Trade newTrade(final String symbol, final TradeSide side, final BigDecimal quantity, final BigDecimal price,
			final BigDecimal value, final BigDecimal fee, final @Nullable BigDecimal realizedProfit) {
		return new Trade(0, symbol, side, quantity, price, value, fee, realizedProfit, clock.instant());
	}

	private static BigDecimal requestedQuantity(final TradeOrder order, final BigDecimal price) {
		final var quantity = order.quantity();
		final var amount = order.amount();
		if (quantity != null && amount == null && quantity.signum() > 0) {
			return quantity;
		}
		if (amount != null && quantity == null && amount.signum() > 0) {
			return amount.divide(price, QUANTITY_SCALE, RoundingMode.DOWN);
		}
		throw new InvalidOrderException();
	}

	// Rounds down, so a trade never spends or sells more than was asked for
	private static BigDecimal roundDownToStep(final BigDecimal quantity, final BigDecimal step) {
		return quantity.divide(step, 0, RoundingMode.DOWN).multiply(step).setScale(QUANTITY_SCALE, RoundingMode.DOWN);
	}
}
