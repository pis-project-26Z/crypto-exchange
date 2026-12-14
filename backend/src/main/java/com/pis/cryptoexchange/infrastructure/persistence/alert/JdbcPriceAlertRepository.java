package com.pis.cryptoexchange.infrastructure.persistence.alert;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.pis.cryptoexchange.domain.alert.AlertCondition;
import com.pis.cryptoexchange.domain.alert.AlertStatus;
import com.pis.cryptoexchange.domain.alert.PriceAlert;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;
import com.pis.cryptoexchange.interfaces.outgoing.alert.PriceAlertRepository;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
class JdbcPriceAlertRepository implements PriceAlertRepository {

	private static final String COLUMNS = """
			id, user_id, symbol, condition, target_price, status, triggered_price, created_at, triggered_at
			""";

	private static final String INSERT = """
			INSERT INTO price_alerts (user_id, symbol, condition, target_price, status, created_at)
			VALUES (:userId, :symbol, :condition, :targetPrice, :status, :createdAt)
			RETURNING id
			""";

	private static final String FIND_BY_USER_BASE = "SELECT " + COLUMNS + """
			FROM price_alerts
			WHERE user_id = :userId
			""";

	private static final String FIND_ALL_ACTIVE = "SELECT " + COLUMNS + """
			FROM price_alerts
			WHERE status = 'ACTIVE'
			ORDER BY created_at ASC, id ASC
			""";

	private static final String MARK_TRIGGERED = """
			UPDATE price_alerts
			SET status = 'TRIGGERED', triggered_price = :triggeredPrice, triggered_at = :triggeredAt
			WHERE id = :id AND status = 'ACTIVE'
			""";

	private static final String DELETE_BY_ID_AND_USER = """
			DELETE FROM price_alerts
			WHERE id = :id AND user_id = :userId
			""";

	private final JdbcClient jdbcClient;

	@Override
	public PriceAlert create(final PriceAlert alert) {
		final long id = jdbcClient.sql(INSERT)
				.param("userId", alert.userId())
				.param("symbol", alert.symbol())
				.param("condition", alert.condition().name())
				.param("targetPrice", alert.targetPrice())
				.param("status", alert.status().name())
				.param("createdAt", OffsetDateTime.ofInstant(alert.createdAt(), ZoneOffset.UTC))
				.query(Long.class)
				.single();
		return alert.withId(id);
	}

	@Override
	public List<PriceAlert> findByUserId(final long userId, final @Nullable String symbol,
			final @Nullable AlertStatus status, final CursorPageRequest page) {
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
		return statement.query(JdbcPriceAlertRepository::mapAlert).list();
	}

	@Override
	public List<PriceAlert> findAllActive() {
		return jdbcClient.sql(FIND_ALL_ACTIVE)
				.query(JdbcPriceAlertRepository::mapAlert)
				.list();
	}

	@Override
	public boolean markTriggered(final long alertId, final BigDecimal triggeredPrice, final Instant triggeredAt) {
		return jdbcClient.sql(MARK_TRIGGERED)
				.param("id", alertId)
				.param("triggeredPrice", triggeredPrice)
				.param("triggeredAt", OffsetDateTime.ofInstant(triggeredAt, ZoneOffset.UTC))
				.update() > 0;
	}

	@Override
	public boolean deleteByIdAndUserId(final long alertId, final long userId) {
		return jdbcClient.sql(DELETE_BY_ID_AND_USER)
				.param("id", alertId)
				.param("userId", userId)
				.update() > 0;
	}

	private static PriceAlert mapAlert(final ResultSet row, final int rowNumber) throws SQLException {
		final var triggeredAt = row.getObject("triggered_at", OffsetDateTime.class);
		return new PriceAlert(
				row.getLong("id"),
				row.getLong("user_id"),
				row.getString("symbol"),
				AlertCondition.valueOf(row.getString("condition")),
				row.getBigDecimal("target_price"),
				AlertStatus.valueOf(row.getString("status")),
				row.getBigDecimal("triggered_price"),
				row.getObject("created_at", OffsetDateTime.class).toInstant(),
				triggeredAt == null ? null : triggeredAt.toInstant());
	}
}
