package com.pis.cryptoexchange.infrastructure.client.price;

import java.time.Instant;
import java.util.List;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.pis.cryptoexchange.domain.price.Candle;
import com.pis.cryptoexchange.interfaces.outgoing.price.MarketDataClient;

@Component
class BinanceCandleClient implements MarketDataClient {

	private static final ParameterizedTypeReference<List<List<String>>> KLINE_ROWS = new ParameterizedTypeReference<>() {
	};

	private final RestClient restClient;
	private final BinancePriceMapper priceMapper;

	BinanceCandleClient(final RestClient.Builder restClientBuilder, final BinanceProperties properties,
			final BinancePriceMapper priceMapper) {
		this.restClient = restClientBuilder.baseUrl(properties.restUrl().toString()).build();
		this.priceMapper = priceMapper;
	}

	@Override
	public List<Candle> fetchMinuteCandles(final String symbol, final Instant from, final Instant to, final int limit) {
		final var rows = restClient.get()
				.uri(uri -> uri.path("/api/v3/klines")
						.queryParam("symbol", symbol)
						.queryParam("interval", "1m")
						.queryParam("startTime", from.toEpochMilli())
						.queryParam("endTime", to.toEpochMilli())
						.queryParam("limit", limit)
						.build())
				.retrieve()
				.body(KLINE_ROWS);
		return rows == null ? List.of() : rows.stream().map(row -> priceMapper.toCandle(symbol, row)).toList();
	}
}
