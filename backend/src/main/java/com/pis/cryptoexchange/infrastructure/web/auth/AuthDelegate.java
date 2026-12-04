package com.pis.cryptoexchange.infrastructure.web.auth;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.pis.cryptoexchange.api.AuthApiDelegate;
import com.pis.cryptoexchange.api.model.RegisterRequestRest;
import com.pis.cryptoexchange.api.model.UserRest;
import com.pis.cryptoexchange.interfaces.ingoing.user.UserUseCase;

import lombok.RequiredArgsConstructor;

/**
 * Login and logout are not implemented here: Spring Security handles them before they reach a controller
 * (see SecurityConfig).
 */
@Service
@RequiredArgsConstructor
class AuthDelegate implements AuthApiDelegate {

	private final UserUseCase userUseCase;
	private final UserRestMapper userRestMapper;

	@Override
	public ResponseEntity<UserRest> register(final RegisterRequestRest request) {
		final var user = userUseCase.register(request.getEmail(), request.getPassword());
		return ResponseEntity.status(HttpStatus.CREATED).body(userRestMapper.toRest(user));
	}

	@Override
	public ResponseEntity<UserRest> getCurrentUser() {
		final var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		return userUseCase.findByEmail(authentication.getName())
				.map(user -> ResponseEntity.ok(userRestMapper.toRest(user)))
				.orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
	}
}
