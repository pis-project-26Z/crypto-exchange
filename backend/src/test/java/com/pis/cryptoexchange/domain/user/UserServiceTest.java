package com.pis.cryptoexchange.domain.user;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.pis.cryptoexchange.interfaces.ingoing.portfolio.PortfolioUseCase;
import com.pis.cryptoexchange.interfaces.outgoing.user.UserRepository;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@ExtendWith({MockitoExtension.class, SoftAssertionsExtension.class})
class UserServiceTest {

	private static final String EMAIL = "jan.kowalski@example.com";
	private static final String PASSWORD = "correct-horse-battery";
	private static final String PASSWORD_HASH = "{bcrypt}hash";

	@Mock
	private UserRepository userRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	@Mock
	private PortfolioUseCase portfolioUseCase;

	private SimpleMeterRegistry meterRegistry;
	private UserService userService;

	@BeforeEach
	void setUp() {
		meterRegistry = new SimpleMeterRegistry();
		userService = new UserService(userRepository, passwordEncoder, portfolioUseCase, meterRegistry);
	}

	@Test
	void testRegister_whenEmailIsNew_shouldSaveNormalizedEmailWithHashedPasswordAndOpenPortfolio(final SoftAssertions softly) {
		// given
		final var saved = new User(1L, EMAIL, PASSWORD_HASH);
		when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
		when(passwordEncoder.encode(PASSWORD)).thenReturn(PASSWORD_HASH);
		when(userRepository.create(EMAIL, PASSWORD_HASH)).thenReturn(saved);

		// when
		final var result = userService.register("  Jan.Kowalski@Example.COM ", PASSWORD);

		// then
		softly.assertThat(result).isEqualTo(saved);
		softly.check(() -> verify(userRepository).create(EMAIL, PASSWORD_HASH));
		softly.check(() -> verify(portfolioUseCase).open(1L));
		softly.assertThat(meterRegistry.get("cryptoexchange.users.registrations").counter().count()).isEqualTo(1.0);
	}

	@Test
	void testRegister_whenEmailIsTaken_shouldThrowEmailTakenExceptionWithoutSaving(final SoftAssertions softly) {
		// given
		when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(new User(1L, EMAIL, PASSWORD_HASH)));

		// when & then
		softly.assertThatThrownBy(() -> userService.register(EMAIL, PASSWORD))
				.isInstanceOf(EmailTakenException.class);
		softly.check(() -> verify(userRepository, never()).create(anyString(), anyString()));
		softly.check(() -> verify(passwordEncoder, never()).encode(anyString()));
	}

	@Test
	void testFindByEmail_whenEmailHasDifferentCase_shouldLookUpNormalizedEmail(final SoftAssertions softly) {
		// given
		final var user = new User(1L, EMAIL, PASSWORD_HASH);
		when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));

		// when
		final var result = userService.findByEmail("JAN.KOWALSKI@example.com");

		// then
		softly.assertThat(result).contains(user);
	}
}
