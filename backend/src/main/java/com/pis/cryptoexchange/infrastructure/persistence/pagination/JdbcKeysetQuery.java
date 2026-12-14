package com.pis.cryptoexchange.infrastructure.persistence.pagination;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;

public final class JdbcKeysetQuery {

	private JdbcKeysetQuery() {
	}

	public static <T> List<T> query(
			final JdbcClient jdbcClient,
			final String baseSelect,
			final String timestampColumn,
			final long userId,
			final @Nullable String symbol,
			final String filterColumn,
			final @Nullable Enum<?> filterValue,
			final CursorPageRequest page,
			final RowMapper<T> rowMapper) {
		final var sql = new StringBuilder(baseSelect);
		if (symbol != null) {
			sql.append("  AND symbol = :symbol\n");
		}
		if (filterValue != null) {
			sql.append("  AND ").append(filterColumn).append(" = :filterValue\n");
		}
		final var cursor = page.cursor();
		if (cursor != null) {
			sql.append("  AND (").append(timestampColumn).append(", id) < (:cursorTime, :cursorId)\n");
		}
		sql.append("ORDER BY ").append(timestampColumn).append(" DESC, id DESC\nLIMIT :limit\n");

		var statement = jdbcClient.sql(sql.toString())
				.param("userId", userId)
				.param("limit", page.fetchLimit());
		if (symbol != null) {
			statement = statement.param("symbol", symbol);
		}
		if (filterValue != null) {
			statement = statement.param("filterValue", filterValue.name());
		}
		if (cursor != null) {
			statement = statement
					.param("cursorTime", OffsetDateTime.ofInstant(cursor.timestamp(), ZoneOffset.UTC))
					.param("cursorId", cursor.id());
		}
		return statement.query(rowMapper).list();
	}
}
