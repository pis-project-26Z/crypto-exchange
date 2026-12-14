package com.pis.cryptoexchange.domain.portfolio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pis.cryptoexchange.domain.pagination.Cursor;
import com.pis.cryptoexchange.domain.pagination.CursorPage;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;
import com.pis.cryptoexchange.interfaces.ingoing.portfolio.PortfolioUseCase;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;
import com.pis.cryptoexchange.interfaces.outgoing.portfolio.PortfolioRepository;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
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
	private final MeterRegistry meterRegistry;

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
			throw reject("unknown_symbol", new UnknownSymbolException(order.symbol()));
		}
		final var price = priceUseCase.findCurrent(order.symbol())
				.orElseThrow(() -> reject("price_unavailable", new PriceUnavailableException(order.symbol())))
				.price();
		final var quantity = roundDownToStep(requestedQuantity(order, price), step);
		if (quantity.signum() == 0) {
			throw reject("amount_too_small", new AmountTooSmallException());
		}
		final var value = quantity.multiply(price).setScale(CASH_SCALE, RoundingMode.HALF_UP);
		final var fee = value.multiply(properties.feeRate()).setScale(CASH_SCALE, RoundingMode.HALF_UP);
		final var cash = portfolioRepository.lockCash(userId);
		final var trade = switch (order.side()) {
			case BUY -> buy(userId, order.symbol(), quantity, price, value, fee, cash);
			case SELL -> sell(userId, order.symbol(), quantity, price, value, fee, cash);
		};
		final var savedTrade = portfolioRepository.saveTrade(userId, trade);
		recordTradeMetrics(savedTrade);
		return savedTrade;
	}

	@Override
	public CursorPage<Trade> findTrades(final long userId, final @Nullable String symbol,
			final @Nullable TradeSide side, final CursorPageRequest page) {
		final var normalizedSymbol = symbol == null || symbol.isBlank() ? null : symbol;
		final var fetched = portfolioRepository.findTrades(userId, normalizedSymbol, side, page);
		return CursorPage.fromFetched(fetched, page.limit(), trade -> new Cursor(trade.executedAt(), trade.id()));
	}

	private Trade buy(final long userId, final String symbol, final BigDecimal quantity, final BigDecimal price,
			final BigDecimal value, final BigDecimal fee, final BigDecimal cash) {
		final var cost = value.add(fee);
		if (cash.compareTo(cost) < 0) {
			throw reject("insufficient_funds", new InsufficientFundsException());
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
				.filter(h -> h.availableQuantity().compareTo(quantity) >= 0)
				.orElseThrow(() -> reject("insufficient_holdings", new InsufficientHoldingsException()));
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

	private BigDecimal requestedQuantity(final TradeOrder order, final BigDecimal price) {
		final var quantity = order.quantity();
		final var amount = order.amount();
		if (quantity != null && amount == null && quantity.signum() > 0) {
			return quantity;
		}
		if (amount != null && quantity == null && amount.signum() > 0) {
			return amount.divide(price, QUANTITY_SCALE, RoundingMode.DOWN);
		}
		throw reject("invalid_order", new InvalidOrderException());
	}

	private void recordTradeMetrics(final Trade trade) {
		final var side = trade.side().name();
		Counter.builder("cryptoexchange.trading.orders")
				.description("Total number of executed paper trades")
				.tags("symbol", trade.symbol(), "side", side)
				.register(meterRegistry)
				.increment();
		Counter.builder("cryptoexchange.trading.volume")
				.description("Total paper trading volume in USD")
				.baseUnit("usd")
				.tags("symbol", trade.symbol(), "side", side)
				.register(meterRegistry)
				.increment(trade.value().doubleValue());
		Counter.builder("cryptoexchange.trading.fees")
				.description("Total paper trading fees collected in USD")
				.baseUnit("usd")
				.tags("symbol", trade.symbol())
				.register(meterRegistry)
				.increment(trade.fee().doubleValue());
	}

	private <T extends RuntimeException> T reject(final String reason, final T exception) {
		Counter.builder("cryptoexchange.trading.rejections")
				.description("Total number of rejected paper trade orders")
				.tag("reason", reason)
				.register(meterRegistry)
				.increment();
		return exception;
	}

	// Rounds down, so a trade never spends or sells more than was asked for
	private static BigDecimal roundDownToStep(final BigDecimal quantity, final BigDecimal step) {
		return quantity.divide(step, 0, RoundingMode.DOWN).multiply(step).setScale(QUANTITY_SCALE, RoundingMode.DOWN);
	}
}
