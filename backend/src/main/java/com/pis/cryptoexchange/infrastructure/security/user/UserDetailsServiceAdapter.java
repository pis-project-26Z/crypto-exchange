package com.pis.cryptoexchange.infrastructure.security.user;

import java.util.List;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import com.pis.cryptoexchange.interfaces.ingoing.user.UserUseCase;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class UserDetailsServiceAdapter implements UserDetailsService {

	private final UserUseCase userUseCase;

	@Override
	public UserDetails loadUserByUsername(final String email) {
		return userUseCase.findByEmail(email)
				.map(user -> org.springframework.security.core.userdetails.User
						.withUsername(user.email())
						.password(user.passwordHash())
						.authorities(List.of())
						.build())
				.orElseThrow(() -> new UsernameNotFoundException("No user with email " + email));
	}
}
