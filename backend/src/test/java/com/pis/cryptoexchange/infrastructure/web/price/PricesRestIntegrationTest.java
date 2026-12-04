package com.pis.cryptoexchange.infrastructure.web.price;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.pis.cryptoexchange.TestcontainersConfiguration;
import com.pis.cryptoexchange.domain.price.Price;
import com.pis.cryptoexchange.interfaces.ingoing.price.PriceUseCase;

import jakarta.servlet.http.Cookie;

@SpringBootTest(properties = "binance.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(SoftAssertionsExtension.class)
class PricesRestIntegrationTest {

	private static final String PASSWORD = "correct-horse-battery";
	private static final String CSRF_COOKIE = "XSRF-TOKEN";
	private static final String CSRF_HEADER = "X-XSRF-TOKEN";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private PriceUseCase priceUseCase;

	@Test
	void testStreamPrices_whenLoggedIn_shouldSendCurrentPricesRightAway(final SoftAssertions softly) {
		// given
		priceUseCase.update(new Price("BTCUSDT", new BigDecimal("60123.45"), Instant.parse("2026-12-03T12:00:00.100Z")));
		priceUseCase.update(new Price("ETHUSDT", new BigDecimal("1650.25"), Instant.parse("2026-12-03T12:00:00.200Z")));
		final var session = loggedInSession();

		// when
		final var result = mvc.get().uri("/api/prices/stream")
				.session(session)
				.accept(MediaType.TEXT_EVENT_STREAM)
				.asyncExchange();

		// then
		final var body = new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
		softly.assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
		softly.assertThat(result.getResponse().getContentType()).startsWith(MediaType.TEXT_EVENT_STREAM_VALUE);
		softly.assertThat(body).contains("event:price");
		softly.assertThat(body).contains("\"symbol\":\"BTCUSDT\"", "\"price\":60123.45");
		softly.assertThat(body).contains("\"symbol\":\"ETHUSDT\"", "\"price\":1650.25");
	}

	@Test
	void testStreamPrices_whenNotLoggedIn_shouldReturnUnauthorized(final SoftAssertions softly) {
		// when
		final var result = mvc.get().uri("/api/prices/stream").accept(MediaType.TEXT_EVENT_STREAM).exchange();

		// then
		softly.assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
	}

	private MockHttpSession loggedInSession() {
		final var email = "user-" + UUID.randomUUID() + "@example.com";
		final var registerToken = csrfToken();
		mvc.post().uri("/api/auth/register")
				.cookie(registerToken)
				.header(CSRF_HEADER, registerToken.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email": "%s", "password": "%s"}
						""".formatted(email, PASSWORD))
				.exchange();
		final var loginToken = csrfToken();
		final var login = mvc.post().uri("/api/auth/login")
				.cookie(loginToken)
				.header(CSRF_HEADER, loginToken.getValue())
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.param("email", email)
				.param("password", PASSWORD)
				.exchange();
		return (MockHttpSession) Objects.requireNonNull(login.getRequest().getSession(false), "No session after login");
	}

	private Cookie csrfToken() {
		final var result = mvc.get().uri("/api/auth/me").exchange();
		return Objects.requireNonNull(result.getResponse().getCookie(CSRF_COOKIE), "No CSRF cookie in the response");
	}
}
