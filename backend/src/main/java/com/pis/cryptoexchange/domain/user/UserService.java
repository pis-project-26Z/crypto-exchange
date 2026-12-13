package com.pis.cryptoexchange.domain.user;

import java.util.Locale;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pis.cryptoexchange.interfaces.ingoing.portfolio.PortfolioUseCase;
import com.pis.cryptoexchange.interfaces.ingoing.user.UserUseCase;
import com.pis.cryptoexchange.interfaces.outgoing.user.UserRepository;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class UserService implements UserUseCase {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final PortfolioUseCase portfolioUseCase;
	private final MeterRegistry meterRegistry;

	@Override
	@Transactional
	public User register(final String email, final String password) {
		final var normalizedEmail = normalize(email);
		if (userRepository.findByEmail(normalizedEmail).isPresent()) {
			throw new EmailTakenException(normalizedEmail);
		}
		final var user = userRepository.create(normalizedEmail, passwordEncoder.encode(password));
		portfolioUseCase.open(user.id());
		Counter.builder("cryptoexchange.users.registrations")
				.description("Total number of registered users")
				.register(meterRegistry)
				.increment();
		return user;
	}

	@Override
	public Optional<User> findByEmail(final String email) {
		return userRepository.findByEmail(normalize(email));
	}

	private static String normalize(final String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}
}
