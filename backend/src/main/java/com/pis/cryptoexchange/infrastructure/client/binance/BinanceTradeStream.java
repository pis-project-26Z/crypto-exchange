package com.pis.cryptoexchange.infrastructure.client.binance;

import java.net.URI;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps a WebSocket connection to Binance's aggregated trade stream open while the application runs.
 * Binance closes every connection after 24 hours, so a closed connection is simply opened again.
 */
@Slf4j
@Component
@ConditionalOnBooleanProperty("binance.enabled")
@RequiredArgsConstructor
class BinanceTradeStream extends TextWebSocketHandler implements SmartLifecycle {

	private static final long RECONNECT_DELAY_SECONDS = 5;
	private static final String AGG_TRADE_EVENT = "aggTrade";

	private final BinanceProperties properties;
	private final JsonMapper jsonMapper;
	private final BinancePriceMapper priceMapper;
	private final PriceUseCase priceUseCase;
	private final WebSocketClient client = new StandardWebSocketClient();

	private volatile boolean running;
	private volatile @Nullable WebSocketSession session;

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
	}

	@Override
	protected void handleTextMessage(final WebSocketSession session, final TextMessage message) {
		final var trade = jsonMapper.readValue(message.getPayload(), BinanceStreamMessage.class).data();
		if (trade == null || !AGG_TRADE_EVENT.equals(trade.eventType())) {
			log.info("Ignoring Binance message: {}", message.getPayload());
			return;
		}
		priceUseCase.update(priceMapper.toPrice(trade));
	}

	@Override
	public void handleTransportError(final WebSocketSession session, final Throwable exception) {
		log.warn("Binance connection error", exception);
	}

	@Override
	public void afterConnectionClosed(final WebSocketSession session, final CloseStatus status) {
		log.warn("Binance connection closed: {}", status);
		this.session = null;
		scheduleReconnect();
	}

	private void connect() {
		final var uri = streamUri();
		client.execute(this, null, uri).whenComplete((connected, error) -> {
			if (error != null) {
				log.warn("Could not connect to Binance at {}", uri, error);
				scheduleReconnect();
			}
		});
	}

	private void scheduleReconnect() {
		if (!running) {
			return;
		}
		log.info("Reconnecting to Binance in {} s", RECONNECT_DELAY_SECONDS);
		CompletableFuture.runAsync(this::connect, CompletableFuture.delayedExecutor(RECONNECT_DELAY_SECONDS, TimeUnit.SECONDS));
	}

	// One combined stream for all symbols, e.g. ...?streams=btcusdt@aggTrade/ethusdt@aggTrade
	private URI streamUri() {
		final var streams = properties.symbols().stream()
				.map(symbol -> symbol.toLowerCase(Locale.ROOT) + "@aggTrade")
				.collect(Collectors.joining("/"));
		return URI.create(properties.streamUrl() + "?streams=" + streams);
	}
}
