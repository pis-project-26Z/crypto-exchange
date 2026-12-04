package com.pis.cryptoexchange.infrastructure.web.auth;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.jspecify.annotations.Nullable;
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
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.pis.cryptoexchange.TestClockConfiguration;
import com.pis.cryptoexchange.TestcontainersConfiguration;
import com.pis.cryptoexchange.api.model.ErrorRest;
import com.pis.cryptoexchange.api.model.UserRest;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "binance.enabled=false")
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestClockConfiguration.class})
@ExtendWith(SoftAssertionsExtension.class)
class AuthRestIntegrationTest {

	private static final String PASSWORD = "correct-horse-battery";
	private static final String CSRF_COOKIE = "XSRF-TOKEN";
	private static final String CSRF_HEADER = "X-XSRF-TOKEN";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Test
	void testRegister_whenEmailIsNew_shouldCreateAccountWithoutLoggingIn(final SoftAssertions softly) {
		// given
		final var email = uniqueEmail();

		// when
		final var result = register(email, PASSWORD);

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.CREATED);
		softly.assertThat(body(result, UserRest.class).getEmail()).isEqualTo(email);
		softly.assertThat(result.getRequest().getSession(false)).isNull();
	}

	@Test
	void testRegister_whenEmailIsTakenInDifferentCase_shouldReturnConflict(final SoftAssertions softly) {
		// given
		final var email = uniqueEmail();
		register(email, PASSWORD);

		// when
		final var result = register(email.toUpperCase(), PASSWORD);

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.CONFLICT);
		softly.assertThat(body(result, ErrorRest.class).getCode()).isEqualTo("EMAIL_TAKEN");
	}

	@Test
	void testRegister_whenInputIsInvalid_shouldReturnBadRequest(final SoftAssertions softly) {
		// when
		final var invalidEmail = register("not-an-email", PASSWORD);
		final var shortPassword = register(uniqueEmail(), "short");

		// then
		softly.assertThat(status(invalidEmail)).isEqualTo(HttpStatus.BAD_REQUEST);
		softly.assertThat(body(invalidEmail, ErrorRest.class).getCode()).isEqualTo("VALIDATION_FAILED");
		softly.assertThat(status(shortPassword)).isEqualTo(HttpStatus.BAD_REQUEST);
	}

	@Test
	void testLogin_whenCredentialsAreCorrect_shouldStartSessionForUser(final SoftAssertions softly) {
		// given
		final var email = uniqueEmail();
		register(email, PASSWORD);

		// when
		final var result = login(email.toUpperCase(), PASSWORD, csrfToken());
		final var me = me(sessionOf(result));

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.NO_CONTENT);
		softly.assertThat(status(me)).isEqualTo(HttpStatus.OK);
		softly.assertThat(body(me, UserRest.class).getEmail()).isEqualTo(email);
	}

	@Test
	void testLogin_whenPasswordIsWrongOrEmailUnknown_shouldReturnSameUnauthorized(final SoftAssertions softly) {
		// given
		final var email = uniqueEmail();
		register(email, PASSWORD);

		// when
		final var wrongPassword = login(email, "wrong-password", csrfToken());
		final var unknownEmail = login(uniqueEmail(), PASSWORD, csrfToken());

		// then
		softly.assertThat(status(wrongPassword)).isEqualTo(HttpStatus.UNAUTHORIZED);
		softly.assertThat(status(unknownEmail)).isEqualTo(HttpStatus.UNAUTHORIZED);
		softly.assertThat(wrongPassword.getResponse().getContentAsByteArray())
				.isEqualTo(unknownEmail.getResponse().getContentAsByteArray());
	}

	@Test
	void testLogin_whenSuccessful_shouldReplaceCsrfToken(final SoftAssertions softly) {
		// given
		final var email = uniqueEmail();
		register(email, PASSWORD);
		final var token = csrfToken();

		// when
		final var result = login(email, PASSWORD, token);
		final var newToken = lastCsrfCookie(result);

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.NO_CONTENT);
		softly.assertThat(newToken).isNotNull();
		if (newToken != null) {
			softly.assertThat(newToken.getValue()).isNotEmpty().isNotEqualTo(token.getValue());
			softly.assertThat(status(logout(sessionOf(result), newToken))).isEqualTo(HttpStatus.NO_CONTENT);
		}
	}

	@Test
	void testGetCurrentUser_whenNoSession_shouldReturnUnauthorized(final SoftAssertions softly) {
		// when
		final var result = mvc.get().uri("/api/auth/me").exchange();

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void testLogout_whenLoggedIn_shouldEndSession(final SoftAssertions softly) {
		// given
		final var session = loggedInSession();

		// when
		final var result = logout(session, csrfToken());

		// then
		softly.assertThat(status(result)).isEqualTo(HttpStatus.NO_CONTENT);
		softly.assertThat(status(me(session))).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void testPost_whenCsrfTokenIsMissing_shouldReturnForbidden(final SoftAssertions softly) {
		// given
		final var email = uniqueEmail();
		final var session = loggedInSession();

		// when
		final var registerResult = mvc.post().uri("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(registerJson(email, PASSWORD))
				.exchange();
		final var loginResult = mvc.post().uri("/api/auth/login")
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.param("email", email)
				.param("password", PASSWORD)
				.exchange();
		final var logoutResult = mvc.post().uri("/api/auth/logout").session(session).exchange();

		// then
		softly.assertThat(status(registerResult)).isEqualTo(HttpStatus.FORBIDDEN);
		softly.assertThat(status(loginResult)).isEqualTo(HttpStatus.FORBIDDEN);
		softly.assertThat(status(logoutResult)).isEqualTo(HttpStatus.FORBIDDEN);
		softly.assertThat(status(me(session))).isEqualTo(HttpStatus.OK);
	}

	/**
	 * Gets a CSRF token the way the frontend does: any response without the cookie in the request sets it.
	 * Spring Security Test's csrf() is not used, because it swaps the token repository for all later tests.
	 */
	private Cookie csrfToken() {
		final var result = mvc.get().uri("/api/auth/me").exchange();
		return Objects.requireNonNull(result.getResponse().getCookie(CSRF_COOKIE), "No CSRF cookie in the response");
	}

	// After login the response first clears the old cookie and then sets the new one; the browser keeps the last one
	private static @Nullable Cookie lastCsrfCookie(final MvcTestResult result) {
		return Arrays.stream(result.getResponse().getCookies())
				.filter(cookie -> cookie.getName().equals(CSRF_COOKIE))
				.reduce((first, second) -> second)
				.orElse(null);
	}

	private MockHttpSession loggedInSession() {
		final var email = uniqueEmail();
		register(email, PASSWORD);
		return sessionOf(login(email, PASSWORD, csrfToken()));
	}

	private MvcTestResult register(final String email, final String password) {
		final var token = csrfToken();
		return mvc.post().uri("/api/auth/register")
				.cookie(token)
				.header(CSRF_HEADER, token.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content(registerJson(email, password))
				.exchange();
	}

	private MvcTestResult login(final String email, final String password, final Cookie token) {
		return mvc.post().uri("/api/auth/login")
				.cookie(token)
				.header(CSRF_HEADER, token.getValue())
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.param("email", email)
				.param("password", password)
				.exchange();
	}

	private MvcTestResult logout(final MockHttpSession session, final Cookie token) {
		return mvc.post().uri("/api/auth/logout")
				.session(session)
				.cookie(token)
				.header(CSRF_HEADER, token.getValue())
				.exchange();
	}

	private MvcTestResult me(final MockHttpSession session) {
		return mvc.get().uri("/api/auth/me").session(session).exchange();
	}

	private <T> T body(final MvcTestResult result, final Class<T> type) {
		return jsonMapper.readValue(result.getResponse().getContentAsByteArray(), type);
	}

	private static HttpStatus status(final MvcTestResult result) {
		return HttpStatus.valueOf(result.getResponse().getStatus());
	}

	private static String registerJson(final String email, final String password) {
		return """
				{"email": "%s", "password": "%s"}
				""".formatted(email, password);
	}

	private static MockHttpSession sessionOf(final MvcTestResult result) {
		return (MockHttpSession) Objects.requireNonNull(result.getRequest().getSession(false), "No session after the request");
	}

	private static String uniqueEmail() {
		return "user-" + UUID.randomUUID() + "@example.com";
	}
}
