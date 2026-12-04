package com.pis.cryptoexchange.infrastructure.web;

import java.util.Objects;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import jakarta.servlet.http.Cookie;

/**
 * Registers and logs in a new user through the API, the way the frontend does, including the CSRF cookie.
 * Spring Security Test's csrf() is not used, because it swaps the token repository for all later tests.
 */
public record TestSession(MockHttpSession session, Cookie csrfToken) {

	public static final String CSRF_HEADER = "X-XSRF-TOKEN";
	private static final String CSRF_COOKIE = "XSRF-TOKEN";
	private static final String PASSWORD = "correct-horse-battery";

	public static TestSession loggedIn(final MockMvcTester mvc) {
		final var email = "user-" + UUID.randomUUID() + "@example.com";
		final var registerToken = csrfToken(mvc);
		mvc.post().uri("/api/auth/register")
				.cookie(registerToken)
				.header(CSRF_HEADER, registerToken.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email": "%s", "password": "%s"}
						""".formatted(email, PASSWORD))
				.exchange();
		final var loginToken = csrfToken(mvc);
		final var login = mvc.post().uri("/api/auth/login")
				.cookie(loginToken)
				.header(CSRF_HEADER, loginToken.getValue())
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.param("email", email)
				.param("password", PASSWORD)
				.exchange();
		final var session = (MockHttpSession) Objects.requireNonNull(login.getRequest().getSession(false), "No session after login");
		return new TestSession(session, csrfToken(mvc));
	}

	public static Cookie csrfToken(final MockMvcTester mvc) {
		final var result = mvc.get().uri("/api/auth/me").exchange();
		return Objects.requireNonNull(result.getResponse().getCookie(CSRF_COOKIE), "No CSRF cookie in the response");
	}
}
