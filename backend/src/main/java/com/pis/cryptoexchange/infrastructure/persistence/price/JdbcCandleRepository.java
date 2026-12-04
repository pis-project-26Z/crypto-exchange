package com.pis.cryptoexchange.infrastructure.persistence.price;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.pis.cryptoexchange.domain.price.Candle;
import com.pis.cryptoexchange.interfaces.outgoing.price.CandleRepository;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
class JdbcCandleRepository implements CandleRepository {

	private static final String UPSERT_CANDLE = """
			INSERT INTO candles (symbol, open_time, open, high, low, close, volume)
			VALUES (:symbol, :openTime, :open, :high, :low, :close, :volume)
			ON CONFLICT (symbol, open_time)
			DO UPDATE SET open = EXCLUDED.open, high = EXCLUDED.high, low = EXCLUDED.low,
			              close = EXCLUDED.close, volume = EXCLUDED.volume
			""";

	private static final String FIND_LATEST_OPEN_TIME = """
			SELECT max(open_time)
			FROM candles
			WHERE symbol = :symbol
			""";

	// date_bin puts each 1-minute candle into its bucket; open and close come from the first and last minute
	private static final String FIND_CANDLES = """
			SELECT date_bin(CAST(:candleSize AS interval), open_time, TIMESTAMPTZ '2000-01-01 00:00:00+00') AS bucket,
			       (array_agg(open ORDER BY open_time))[1] AS open,
			       max(high) AS high,
			       min(low) AS low,
			       (array_agg(close ORDER BY open_time DESC))[1] AS close,
			       sum(volume) AS volume
			FROM candles
			WHERE symbol = :symbol AND open_time >= :from
			GROUP BY bucket
			ORDER BY bucket
			""";

	private final JdbcClient jdbcClient;

	@Override
	public void saveAll(final List<Candle> candles) {
		candles.forEach(candle -> jdbcClient.sql(UPSERT_CANDLE)
				.param("symbol", candle.symbol())
				.param("openTime", toOffsetDateTime(candle.openTime()))
				.param("open", candle.open())
				.param("high", candle.high())
				.param("low", candle.low())
				.param("close", candle.close())
				.param("volume", candle.volume())
				.update());
	}

	@Override
	public Optional<Instant> findLatestOpenTime(final String symbol) {
		return jdbcClient.sql(FIND_LATEST_OPEN_TIME)
				.param("symbol", symbol)
				.query((row, rowNumber) -> Optional.ofNullable(row.getObject(1, OffsetDateTime.class)).map(OffsetDateTime::toInstant))
				.single();
	}

	@Override
	public List<Candle> findCandles(final String symbol, final Instant from, final Duration candleSize) {
		return jdbcClient.sql(FIND_CANDLES)
				.param("candleSize", candleSize.toString())
				.param("symbol", symbol)
				.param("from", toOffsetDateTime(from))
				.query((row, rowNumber) -> mapCandle(symbol, row))
				.list();
	}

	private static Candle mapCandle(final String symbol, final ResultSet row) throws SQLException {
		return new Candle(
				symbol,
				row.getObject("bucket", OffsetDateTime.class).toInstant(),
				row.getBigDecimal("open"),
				row.getBigDecimal("high"),
				row.getBigDecimal("low"),
				row.getBigDecimal("close"),
				row.getBigDecimal("volume"));
	}

	private static OffsetDateTime toOffsetDateTime(final Instant instant) {
		return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
	}
}
