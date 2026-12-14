package com.pis.cryptoexchange.infrastructure.persistence.order;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.pis.cryptoexchange.domain.order.ConditionalOrder;
import com.pis.cryptoexchange.domain.order.OrderFillTrigger;
import com.pis.cryptoexchange.domain.order.OrderStatus;
import com.pis.cryptoexchange.domain.order.OrderType;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;
import com.pis.cryptoexchange.interfaces.outgoing.order.OrderRepository;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
class JdbcOrderRepository implements OrderRepository {

	private static final String COLUMNS = """
			id, user_id, symbol, type, target_price, stop_price, trail_percent, peak_price,
			quantity, reserved_cash, reserved_quantity, status, filled_trigger, filled_price,
			trade_id, created_at, filled_at
			""";

	private static final String INSERT = """
			INSERT INTO orders (
				user_id, symbol, type, target_price, stop_price, trail_percent, peak_price,
				quantity, reserved_cash, reserved_quantity, status, created_at
			)
			VALUES (
				:userId, :symbol, :type, :targetPrice, :stopPrice, :trailPercent, :peakPrice,
				:quantity, :reservedCash, :reservedQuantity, :status, :createdAt
			)
			RETURNING id
			""";

	private static final String FIND_BY_ID_AND_USER = "SELECT " + COLUMNS + """
			FROM orders
			WHERE id = :id AND user_id = :userId
			""";

	private static final String FIND_BY_USER_BASE = "SELECT " + COLUMNS + """
			FROM orders
			WHERE user_id = :userId
			""";

	private static final String FIND_ALL_OPEN = "SELECT " + COLUMNS + """
			FROM orders
			WHERE status = 'OPEN'
			ORDER BY created_at ASC, id ASC
			""";

	private static final String MARK_CANCELLED = """
			UPDATE orders
			SET status = 'CANCELLED'
			WHERE id = :id AND user_id = :userId AND status = 'OPEN'
			""";

	private static final String MARK_FILLED = """
			UPDATE orders
			SET status = 'FILLED', filled_trigger = :filledTrigger, filled_price = :filledPrice,
				trade_id = :tradeId, filled_at = :filledAt
			WHERE id = :id AND status = 'OPEN'
			""";

	private static final String UPDATE_TRAILING_PEAK = """
			UPDATE orders
			SET peak_price = :peakPrice, stop_price = :stopPrice
			WHERE id = :id AND status = 'OPEN'
			""";

	private final JdbcClient jdbcClient;

	@Override
	public ConditionalOrder create(final ConditionalOrder order) {
		final long id = jdbcClient.sql(INSERT)
				.param("userId", order.userId())
				.param("symbol", order.symbol())
				.param("type", order.type().name())
				.param("targetPrice", order.targetPrice())
				.param("stopPrice", order.stopPrice())
				.param("trailPercent", order.trailPercent())
				.param("peakPrice", order.peakPrice())
				.param("quantity", order.quantity())
				.param("reservedCash", order.reservedCash())
				.param("reservedQuantity", order.reservedQuantity())
				.param("status", order.status().name())
				.param("createdAt", OffsetDateTime.ofInstant(order.createdAt(), ZoneOffset.UTC))
				.query(Long.class)
				.single();
		return order.withId(id);
	}

	@Override
	public Optional<ConditionalOrder> findByIdAndUserId(final long orderId, final long userId) {
		return jdbcClient.sql(FIND_BY_ID_AND_USER)
				.param("id", orderId)
				.param("userId", userId)
				.query(JdbcOrderRepository::mapOrder)
				.optional();
	}

	@Override
	public List<ConditionalOrder> findByUserId(final long userId, final @Nullable String symbol,
			final @Nullable OrderStatus status, final CursorPageRequest page) {
		final var sql = new StringBuilder(FIND_BY_USER_BASE);
		if (symbol != null) {
			sql.append("  AND symbol = :symbol\n");
		}
		if (status != null) {
			sql.append("  AND status = :status\n");
		}
		final var cursor = page.cursor();
		if (cursor != null) {
			sql.append("  AND (created_at, id) < (:cursorTime, :cursorId)\n");
		}
		sql.append("ORDER BY created_at DESC, id DESC\nLIMIT :limit\n");

		var statement = jdbcClient.sql(sql.toString())
				.param("userId", userId)
				.param("limit", page.fetchLimit());
		if (symbol != null) {
			statement = statement.param("symbol", symbol);
		}
		if (status != null) {
			statement = statement.param("status", status.name());
		}
		if (cursor != null) {
			statement = statement
					.param("cursorTime", OffsetDateTime.ofInstant(cursor.timestamp(), ZoneOffset.UTC))
					.param("cursorId", cursor.id());
		}
		return statement.query(JdbcOrderRepository::mapOrder).list();
	}

	@Override
	public List<ConditionalOrder> findAllOpen() {
		return jdbcClient.sql(FIND_ALL_OPEN)
				.query(JdbcOrderRepository::mapOrder)
				.list();
	}

	@Override
	public boolean markCancelled(final long orderId, final long userId) {
		return jdbcClient.sql(MARK_CANCELLED)
				.param("id", orderId)
				.param("userId", userId)
				.update() > 0;
	}

	@Override
	public boolean markFilled(final long orderId, final OrderFillTrigger trigger, final BigDecimal filledPrice,
			final long tradeId, final Instant filledAt) {
		return jdbcClient.sql(MARK_FILLED)
				.param("id", orderId)
				.param("filledTrigger", trigger.name())
				.param("filledPrice", filledPrice)
				.param("tradeId", tradeId)
				.param("filledAt", OffsetDateTime.ofInstant(filledAt, ZoneOffset.UTC))
				.update() > 0;
	}

	@Override
	public void updateTrailingPeak(final long orderId, final BigDecimal peakPrice, final BigDecimal stopPrice) {
		jdbcClient.sql(UPDATE_TRAILING_PEAK)
				.param("id", orderId)
				.param("peakPrice", peakPrice)
				.param("stopPrice", stopPrice)
				.update();
	}

	private static ConditionalOrder mapOrder(final ResultSet row, final int rowNumber) throws SQLException {
		final var filledAt = row.getObject("filled_at", OffsetDateTime.class);
		final var filledTrigger = row.getString("filled_trigger");
		return new ConditionalOrder(
				row.getLong("id"),
				row.getLong("user_id"),
				row.getString("symbol"),
				OrderType.valueOf(row.getString("type")),
				row.getBigDecimal("target_price"),
				row.getBigDecimal("stop_price"),
				row.getBigDecimal("trail_percent"),
				row.getBigDecimal("peak_price"),
				row.getBigDecimal("quantity"),
				row.getBigDecimal("reserved_cash"),
				row.getBigDecimal("reserved_quantity"),
				OrderStatus.valueOf(row.getString("status")),
				filledTrigger == null ? null : OrderFillTrigger.valueOf(filledTrigger),
				row.getBigDecimal("filled_price"),
				row.getObject("trade_id", Long.class),
				row.getObject("created_at", OffsetDateTime.class).toInstant(),
				filledAt == null ? null : filledAt.toInstant());
	}
}
