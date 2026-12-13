package com.pis.cryptoexchange.config;

import static com.pis.cryptoexchange.api.AuthApi.PATH_LOGIN;
import static com.pis.cryptoexchange.api.AuthApi.PATH_LOGOUT;
import static com.pis.cryptoexchange.api.AuthApi.PATH_REGISTER;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationEntryPointFailureHandler;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

@Configuration
class SecurityConfig {

	private static final String API_BASE_PATH = "/api";

	@Bean
	SecurityFilterChain securityFilterChain(final HttpSecurity http) {
		final var unauthorized = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
		return http
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(API_BASE_PATH + PATH_REGISTER).permitAll()
						.requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
						.anyRequest().authenticated())
				.csrf(CsrfConfigurer::spa)
				.formLogin(login -> login
						.loginPage(API_BASE_PATH + PATH_LOGIN)
						.usernameParameter("email")
						.passwordParameter("password")
						.successHandler((request, response, authentication) -> response.setStatus(HttpStatus.NO_CONTENT.value()))
						.failureHandler(new AuthenticationEntryPointFailureHandler(unauthorized))
						.permitAll())
				.logout(logout -> logout
						.logoutUrl(API_BASE_PATH + PATH_LOGOUT)
						.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
				.exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(unauthorized))
				.httpBasic(AbstractHttpConfigurer::disable)
				.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}
}
