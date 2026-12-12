package com.pis.cryptoexchange.infrastructure.client.price;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.List;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Status;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.pis.cryptoexchange.interfaces.ingoing.price.CandleUseCase;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith({MockitoExtension.class, SoftAssertionsExtension.class})
class BinanceMarketStreamTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();
	private final BinancePriceMapper mapper = Mappers.getMapper(BinancePriceMapper.class);

	@Mock
	private PriceUseCase priceUseCase;

	@Mock
	private CandleUseCase candleUseCase;

	private SimpleMeterRegistry meterRegistry;
	private BinanceMarketStream stream;

	@BeforeEach
	void setUp() {
		meterRegistry = new SimpleMeterRegistry();
		final var properties = new BinanceProperties(true, URI.create("wss://example.com/stream"),
				URI.create("https://example.com"), List.of("BTCUSDT"));
		stream = new BinanceMarketStream(properties, jsonMapper, mapper, priceUseCase, candleUseCase, meterRegistry);
	}

	@Test
	void testHealthAndConnectedGauge_whenSessionOpensAndCloses_shouldReflectConnectionState(final SoftAssertions softly) {
		// given
		final var session = mock(WebSocketSession.class);
		when(session.isOpen()).thenReturn(true);

		// then (before connection)
		softly.assertThat(stream.health().getStatus()).isEqualTo(Status.DOWN);
		softly.assertThat(meterRegistry.get("cryptoexchange.binance.ws.connected").gauge().value()).isEqualTo(0.0);

		// when (connected)
		stream.afterConnectionEstablished(session);

		// then
		softly.assertThat(stream.health().getStatus()).isEqualTo(Status.UP);
		softly.assertThat(meterRegistry.get("cryptoexchange.binance.ws.connected").gauge().value()).isEqualTo(1.0);

		// when (closed while not running)
		stream.afterConnectionClosed(session, CloseStatus.NORMAL);

		// then
		softly.assertThat(stream.health().getStatus()).isEqualTo(Status.DOWN);
		softly.assertThat(meterRegistry.get("cryptoexchange.binance.ws.connected").gauge().value()).isEqualTo(0.0);
	}

	@Test
	void testHandleTextMessage_whenAggTradeAndClosedKlineArrive_shouldRecordMetrics(final SoftAssertions softly) {
		// given
		final var session = mock(WebSocketSession.class);
		final var aggTrade = new TextMessage("""
				{
				  "stream": "btcusdt@aggTrade",
				  "data": {
				    "e": "aggTrade", "E": 1764792000123, "s": "BTCUSDT", "a": 12345,
				    "p": "60123.45000000", "q": "0.01200000", "f": 100, "l": 105,
				    "T": 1764792000100, "m": true, "M": true
				  }
				}
				""");
		final var closedKline = new TextMessage("""
				{
				  "stream": "btcusdt@kline_1m",
				  "data": {
				    "e": "kline", "E": 1796385660001, "s": "BTCUSDT",
				    "k": {
				      "t": 1796385600000, "T": 1796385659999, "s": "BTCUSDT", "i": "1m", "f": 100, "L": 200,
				      "o": "60100.50", "c": "60123.45", "h": "60250.00", "l": "60010.25", "v": "12.345",
				      "n": 100, "x": true, "q": "742000.1", "V": "6.1", "Q": "366000.2", "B": "0"
				    }
				  }
				}
				""");

		// when
		stream.handleTextMessage(session, aggTrade);
		stream.handleTextMessage(session, closedKline);

		// then
		softly.check(() -> verify(priceUseCase).update(any()));
		softly.check(() -> verify(candleUseCase).save(any()));
		softly.assertThat(meterRegistry.get("cryptoexchange.binance.ws.messages").tags("symbol", "BTCUSDT", "stream", "aggTrade").counter().count())
				.isEqualTo(1.0);
		softly.assertThat(meterRegistry.get("cryptoexchange.binance.ws.messages").tags("symbol", "BTCUSDT", "stream", "kline_1m").counter().count())
				.isEqualTo(1.0);
		softly.assertThat(meterRegistry.get("cryptoexchange.market.price").tag("symbol", "BTCUSDT").gauge().value())
				.isEqualTo(60123.45);
	}

	@Test
	void testHandleTransportError_whenErrorOccurs_shouldIncrementErrorCounter(final SoftAssertions softly) {
		// given
		final var session = mock(WebSocketSession.class);

		// when
		stream.handleTransportError(session, new RuntimeException("boom"));

		// then
		softly.assertThat(meterRegistry.get("cryptoexchange.binance.ws.errors").counter().count()).isEqualTo(1.0);
	}
}
