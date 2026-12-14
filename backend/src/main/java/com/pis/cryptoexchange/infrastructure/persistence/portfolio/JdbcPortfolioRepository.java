package com.pis.cryptoexchange.infrastructure.persistence.portfolio;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;
import com.pis.cryptoexchange.domain.portfolio.Holding;
import com.pis.cryptoexchange.domain.portfolio.Portfolio;
import com.pis.cryptoexchange.domain.portfolio.Trade;
import com.pis.cryptoexchange.domain.portfolio.TradeSide;
import com.pis.cryptoexchange.interfaces.outgoing.portfolio.PortfolioRepository;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
class JdbcPortfolioRepository implements PortfolioRepository {

	private static final String INSERT_PORTFOLIO = """
			INSERT INTO portfolios (user_id, cash)
			VALUES (:userId, :cash)
			""";

	private static final String FIND_CASH = """
			SELECT cash
			FROM portfolios
			WHERE user_id = :userId
			""";

	private static final String LOCK_CASH = FIND_CASH + "FOR UPDATE\n";

	private static final String UPDATE_CASH = """
			UPDATE portfolios
			SET cash = :cash
			WHERE user_id = :userId
			""";

	private static final String FIND_RESERVED_CASH = """
			SELECT COALESCE(SUM(reserved_cash), 0)
			FROM orders
			WHERE user_id = :userId AND status = 'OPEN'
			""";

	private static final String FIND_HOLDINGS = """
			SELECT h.symbol, h.quantity,
				COALESCE((SELECT SUM(o.reserved_quantity) FROM orders o
					WHERE o.user_id = h.user_id AND o.symbol = h.symbol AND o.status = 'OPEN'), 0) AS reserved_quantity,
				h.average_price
			FROM holdings h
			WHERE h.user_id = :userId
			ORDER BY h.symbol
			""";

	private static final String FIND_HOLDING = """
			SELECT h.symbol, h.quantity,
				COALESCE((SELECT SUM(o.reserved_quantity) FROM orders o
					WHERE o.user_id = h.user_id AND o.symbol = h.symbol AND o.status = 'OPEN'), 0) AS reserved_quantity,
				h.average_price
			FROM holdings h
			WHERE h.user_id = :userId AND h.symbol = :symbol
			""";

	private static final String UPSERT_HOLDING = """
			INSERT INTO holdings (user_id, symbol, quantity, average_price)
			VALUES (:userId, :symbol, :quantity, :averagePrice)
			ON CONFLICT (user_id, symbol)
			DO UPDATE SET quantity = EXCLUDED.quantity, average_price = EXCLUDED.average_price
			""";

	private static final String DELETE_HOLDING = """
			DELETE FROM holdings
			WHERE user_id = :userId AND symbol = :symbol
			""";

	private static final String INSERT_TRADE = """
			INSERT INTO trades (user_id, symbol, side, quantity, price, value, fee, realized_profit, executed_at)
			VALUES (:userId, :symbol, :side, :quantity, :price, :value, :fee, :realizedProfit, :executedAt)
			RETURNING id
			""";

	private static final String FIND_TRADES_BASE = """
			SELECT id, symbol, side, quantity, price, value, fee, realized_profit, executed_at
			FROM trades
			WHERE user_id = :userId
			""";

	private final JdbcClient jdbcClient;

	@Override
	public void create(final long userId, final BigDecimal cash) {
		jdbcClient.sql(INSERT_PORTFOLIO)
				.param("userId", userId)
				.param("cash", cash)
				.update();
	}

	@Override
	public Optional<Portfolio> find(final long userId) {
		return jdbcClient.sql(FIND_CASH)
				.param("userId", userId)
				.query(BigDecimal.class)
				.optional()
				.map(cash -> new Portfolio(cash, findReservedCash(userId), findHoldings(userId)));
	}

	private BigDecimal findReservedCash(final long userId) {
		return jdbcClient.sql(FIND_RESERVED_CASH)
				.param("userId", userId)
				.query(BigDecimal.class)
				.single();
	}

	@Override
	public BigDecimal lockCash(final long userId) {
		return jdbcClient.sql(LOCK_CASH)
				.param("userId", userId)
				.query(BigDecimal.class)
				.single();
	}

	@Override
	public void updateCash(final long userId, final BigDecimal cash) {
		jdbcClient.sql(UPDATE_CASH)
				.param("userId", userId)
				.param("cash", cash)
				.update();
	}

	@Override
	public Optional<Holding> findHolding(final long userId, final String symbol) {
		return jdbcClient.sql(FIND_HOLDING)
				.param("userId", userId)
				.param("symbol", symbol)
				.query(JdbcPortfolioRepository::mapHolding)
				.optional();
	}

	@Override
	public void saveHolding(final long userId, final Holding holding) {
		jdbcClient.sql(UPSERT_HOLDING)
				.param("userId", userId)
				.param("symbol", holding.symbol())
				.param("quantity", holding.quantity())
				.param("averagePrice", holding.averagePrice())
				.update();
	}

	@Override
	public void deleteHolding(final long userId, final String symbol) {
		jdbcClient.sql(DELETE_HOLDING)
				.param("userId", userId)
				.param("symbol", symbol)
				.update();
	}

	@Override
	public Trade saveTrade(final long userId, final Trade trade) {
		final long id = jdbcClient.sql(INSERT_TRADE)
				.param("userId", userId)
				.param("symbol", trade.symbol())
				.param("side", trade.side().name())
				.param("quantity", trade.quantity())
				.param("price", trade.price())
				.param("value", trade.value())
				.param("fee", trade.fee())
				.param("realizedProfit", trade.realizedProfit())
				.param("executedAt", OffsetDateTime.ofInstant(trade.executedAt(), ZoneOffset.UTC))
				.query(Long.class)
				.single();
		return trade.withId(id);
	}

	@Override
	public List<Trade> findTrades(final long userId, final @Nullable String symbol,
			final @Nullable TradeSide side, final CursorPageRequest page) {
		final var sql = new StringBuilder(FIND_TRADES_BASE);
		if (symbol != null) {
			sql.append("  AND symbol = :symbol\n");
		}
		if (side != null) {
			sql.append("  AND side = :side\n");
		}
		final var cursor = page.cursor();
		if (cursor != null) {
			sql.append("  AND (executed_at, id) < (:cursorTime, :cursorId)\n");
		}
		sql.append("ORDER BY executed_at DESC, id DESC\nLIMIT :limit\n");

		var statement = jdbcClient.sql(sql.toString())
				.param("userId", userId)
				.param("limit", page.fetchLimit());
		if (symbol != null) {
			statement = statement.param("symbol", symbol);
		}
		if (side != null) {
			statement = statement.param("side", side.name());
		}
		if (cursor != null) {
			statement = statement
					.param("cursorTime", OffsetDateTime.ofInstant(cursor.timestamp(), ZoneOffset.UTC))
					.param("cursorId", cursor.id());
		}
		return statement.query(JdbcPortfolioRepository::mapTrade).list();
	}

	private List<Holding> findHoldings(final long userId) {
		return jdbcClient.sql(FIND_HOLDINGS)
				.param("userId", userId)
				.query(JdbcPortfolioRepository::mapHolding)
				.list();
	}

	private static Holding mapHolding(final ResultSet row, final int rowNumber) throws SQLException {
		return new Holding(
				row.getString("symbol"),
				row.getBigDecimal("quantity"),
				row.getBigDecimal("reserved_quantity"),
				row.getBigDecimal("average_price"));
	}

	private static Trade mapTrade(final ResultSet row, final int rowNumber) throws SQLException {
		return new Trade(
				row.getLong("id"),
				row.getString("symbol"),
				TradeSide.valueOf(row.getString("side")),
				row.getBigDecimal("quantity"),
				row.getBigDecimal("price"),
				row.getBigDecimal("value"),
				row.getBigDecimal("fee"),
				row.getBigDecimal("realized_profit"),
				row.getObject("executed_at", OffsetDateTime.class).toInstant());
	}
}
