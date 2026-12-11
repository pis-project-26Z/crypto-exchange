package com.pis.cryptoexchange.infrastructure.security.user;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.pis.cryptoexchange.domain.user.User;
import com.pis.cryptoexchange.interfaces.ingoing.user.UserUseCase;

import lombok.RequiredArgsConstructor;

/**
 * The logged-in user of the current request. Throwing an AuthenticationException makes Spring Security answer 401.
 */
@Component
@RequiredArgsConstructor
public class CurrentUser {

	private final UserUseCase userUseCase;

	public User get() {
		final var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null) {
			throw new AuthenticationCredentialsNotFoundException("No logged-in user");
		}
		return userUseCase.findByEmail(authentication.getName())
				.orElseThrow(() -> new AuthenticationCredentialsNotFoundException("The logged-in user no longer exists"));
	}
}
