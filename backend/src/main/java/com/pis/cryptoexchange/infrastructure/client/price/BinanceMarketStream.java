package com.pis.cryptoexchange.infrastructure.client.price;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.pis.cryptoexchange.domain.price.Price;
import com.pis.cryptoexchange.interfaces.ingoing.price.CandleUseCase;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps a WebSocket connection to Binance open while the application runs: aggregated trades give the live price,
 * closed 1-minute klines are stored as history. Binance closes every connection after 24 hours, so a closed
 * connection is simply opened again, and every new connection first fills the history missed in the meantime.
 */
@Slf4j
@Component
@ConditionalOnBooleanProperty("binance.enabled")
class BinanceMarketStream extends TextWebSocketHandler implements SmartLifecycle, HealthIndicator {

	private static final long RECONNECT_DELAY_SECONDS = 5;
	private static final String TRADE_STREAM = "@aggTrade";
	private static final String KLINE_STREAM = "@kline_1m";

	private final BinanceProperties properties;
	private final JsonMapper jsonMapper;
	private final BinancePriceMapper priceMapper;
	private final PriceUseCase priceUseCase;
	private final CandleUseCase candleUseCase;
	private final MeterRegistry meterRegistry;
	private final Counter reconnectsCounter;
	private final Counter transportErrorsCounter;
	private final Map<String, AtomicReference<BigDecimal>> latestPrices = new ConcurrentHashMap<>();
	private final WebSocketClient client = new StandardWebSocketClient();

	private volatile boolean running;
	private volatile @Nullable WebSocketSession session;

	BinanceMarketStream(final BinanceProperties properties, final JsonMapper jsonMapper,
			final BinancePriceMapper priceMapper, final PriceUseCase priceUseCase,
			final CandleUseCase candleUseCase, final MeterRegistry meterRegistry) {
		this.properties = properties;
		this.jsonMapper = jsonMapper;
		this.priceMapper = priceMapper;
		this.priceUseCase = priceUseCase;
		this.candleUseCase = candleUseCase;
		this.meterRegistry = meterRegistry;
		this.reconnectsCounter = Counter.builder("cryptoexchange.binance.ws.reconnects")
				.description("Number of scheduled Binance WebSocket reconnects")
				.register(meterRegistry);
		this.transportErrorsCounter = Counter.builder("cryptoexchange.binance.ws.errors")
				.description("Number of Binance WebSocket transport errors")
				.register(meterRegistry);
		Gauge.builder("cryptoexchange.binance.ws.connected", this, stream -> stream.isConnected() ? 1.0 : 0.0)
				.description("Whether the Binance WebSocket stream is currently connected (1 = connected, 0 = disconnected)")
				.register(meterRegistry);
	}

	@Override
	public Health health() {
		final var builder = isConnected() ? Health.up() : Health.down();
		return builder.withDetail("symbols", properties.symbols()).build();
	}

	@Override
	public void start() {
		running = true;
		connect();
	}

	@Override
	public void stop() {
		running = false;
		final var current = session;
		if (current != null && current.isOpen()) {
			try {
				current.close(CloseStatus.GOING_AWAY);
			} catch (final Exception e) {
				log.warn("Could not close the Binance connection", e);
			}
		}
	}

	@Override
	public boolean isRunning() {
		return running;
	}

	@Override
	public void afterConnectionEstablished(final WebSocketSession session) {
		this.session = session;
		log.info("Connected to Binance: {}", streamUri());
		CompletableFuture.runAsync(this::backfill);
	}

	@Override
	protected void handleTextMessage(final WebSocketSession session, final TextMessage message) {
		final var envelope = jsonMapper.readValue(message.getPayload(), BinanceStreamMessage.class);
		final var stream = envelope.stream();
		final var data = envelope.data();
		if (stream == null || data == null) {
			log.info("Ignoring Binance message: {}", message.getPayload());
		} else if (stream.endsWith(TRADE_STREAM)) {
			final var price = priceMapper.toPrice(jsonMapper.treeToValue(data, BinanceStreamMessage.AggTrade.class));
			recordMessage(price.symbol(), "aggTrade");
			recordPrice(price);
			priceUseCase.update(price);
		} else if (stream.endsWith(KLINE_STREAM)) {
			final var kline = jsonMapper.treeToValue(data, BinanceStreamMessage.KlineEvent.class).kline();
			recordMessage(kline.symbol(), "kline_1m");
			if (kline.closed()) {
				candleUseCase.save(priceMapper.toCandle(kline));
			}
		}
	}

	@Override
	public void handleTransportError(final WebSocketSession session, final Throwable exception) {
		transportErrorsCounter.increment();
		log.warn("Binance connection error", exception);
	}

	@Override
	public void afterConnectionClosed(final WebSocketSession session, final CloseStatus status) {
		log.warn("Binance connection closed: {}", status);
		this.session = null;
		scheduleReconnect();
	}

	private boolean isConnected() {
		final var current = session;
		return current != null && current.isOpen();
	}

	private void recordMessage(final String symbol, final String streamType) {
		meterRegistry.counter("cryptoexchange.binance.ws.messages", "symbol", symbol, "stream", streamType).increment();
	}

	private void recordPrice(final Price price) {
		final var latest = latestPrices.computeIfAbsent(price.symbol(), symbol -> {
			final var ref = new AtomicReference<>(price.price());
			Gauge.builder("cryptoexchange.market.price", ref, value -> value.get().doubleValue())
					.description("Latest trade price received from Binance")
					.tag("symbol", symbol)
					.register(meterRegistry);
			return ref;
		});
		latest.set(price.price());
	}

	private void backfill() {
		for (final var symbol : properties.symbols()) {
			final var sample = Timer.start(meterRegistry);
			try {
				candleUseCase.backfill(symbol);
			} catch (final Exception e) {
				meterRegistry.counter("cryptoexchange.binance.backfill.errors", "symbol", symbol).increment();
				log.warn("Could not backfill the price history of {}", symbol, e);
			} finally {
				sample.stop(Timer.builder("cryptoexchange.binance.backfill.duration")
						.description("Time spent backfilling historical candles from Binance")
						.tag("symbol", symbol)
						.register(meterRegistry));
			}
		}
	}

	private void connect() {
		final var uri = streamUri();
		client.execute(this, null, uri).whenComplete((connected, error) -> {
			if (error != null) {
				transportErrorsCounter.increment();
				log.warn("Could not connect to Binance at {}", uri, error);
				scheduleReconnect();
			}
		});
	}

	private void scheduleReconnect() {
		if (!running) {
			return;
		}
		reconnectsCounter.increment();
		log.info("Reconnecting to Binance in {} s", RECONNECT_DELAY_SECONDS);
		CompletableFuture.runAsync(this::connect, CompletableFuture.delayedExecutor(RECONNECT_DELAY_SECONDS, TimeUnit.SECONDS));
	}

	// One combined stream for all symbols, e.g. ...?streams=btcusdt@aggTrade/btcusdt@kline_1m/...
	private URI streamUri() {
		final var streams = properties.symbols().stream()
				.map(symbol -> symbol.toLowerCase(Locale.ROOT))
				.flatMap(symbol -> Stream.of(symbol + TRADE_STREAM, symbol + KLINE_STREAM))
				.collect(Collectors.joining("/"));
		return URI.create(properties.streamUrl() + "?streams=" + streams);
	}
}
