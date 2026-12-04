package com.pis.cryptoexchange.infrastructure.persistence.user;

import java.util.UUID;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;

import com.pis.cryptoexchange.TestcontainersConfiguration;
import com.pis.cryptoexchange.domain.user.EmailTakenException;

@JdbcTest
@Import({TestcontainersConfiguration.class, JdbcUserRepository.class})
@ExtendWith(SoftAssertionsExtension.class)
class JdbcUserRepositoryIntegrationTest {

	private static final String PASSWORD_HASH = "{bcrypt}hash";

	@Autowired
	private JdbcUserRepository repository;

	@Test
	void testCreate_whenEmailIsNew_shouldSaveUserWithGeneratedId(final SoftAssertions softly) {
		// given
		final var email = uniqueEmail();

		// when
		final var created = repository.create(email, PASSWORD_HASH);

		// then
		softly.assertThat(created.id()).isPositive();
		softly.assertThat(created.email()).isEqualTo(email);
		softly.assertThat(created.passwordHash()).isEqualTo(PASSWORD_HASH);
		softly.assertThat(repository.findByEmail(email)).contains(created);
	}

	@Test
	void testCreate_whenEmailExists_shouldThrowEmailTakenException(final SoftAssertions softly) {
		// given
		final var email = uniqueEmail();
		repository.create(email, PASSWORD_HASH);

		// when & then
		softly.assertThatThrownBy(() -> repository.create(email, PASSWORD_HASH))
				.isInstanceOf(EmailTakenException.class);
	}

	@Test
	void testFindByEmail_whenUserDoesNotExist_shouldReturnEmpty(final SoftAssertions softly) {
		// when
		final var result = repository.findByEmail(uniqueEmail());

		// then
		softly.assertThat(result).isEmpty();
	}

	private static String uniqueEmail() {
		return "user-" + UUID.randomUUID() + "@example.com";
	}
}
