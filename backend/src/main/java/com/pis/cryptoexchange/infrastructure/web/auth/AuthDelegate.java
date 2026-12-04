package com.pis.cryptoexchange.infrastructure.web.auth;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.pis.cryptoexchange.api.AuthApiDelegate;
import com.pis.cryptoexchange.api.model.RegisterRequestRest;
import com.pis.cryptoexchange.api.model.UserRest;
import com.pis.cryptoexchange.infrastructure.security.user.CurrentUser;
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
	private final CurrentUser currentUser;
	private final UserRestMapper userRestMapper;

	@Override
	public ResponseEntity<UserRest> register(final RegisterRequestRest request) {
		final var user = userUseCase.register(request.getEmail(), request.getPassword());
		return ResponseEntity.status(HttpStatus.CREATED).body(userRestMapper.toRest(user));
	}

	@Override
	public ResponseEntity<UserRest> getCurrentUser() {
		return ResponseEntity.ok(userRestMapper.toRest(currentUser.get()));
	}
}
