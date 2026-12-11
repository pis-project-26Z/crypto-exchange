package com.pis.cryptoexchange.infrastructure.persistence.user;

import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.pis.cryptoexchange.domain.user.EmailTakenException;
import com.pis.cryptoexchange.domain.user.User;
import com.pis.cryptoexchange.interfaces.outgoing.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
class JdbcUserRepository implements UserRepository {

	private static final String FIND_BY_EMAIL = """
			SELECT id, email, password_hash
			FROM users
			WHERE email = :email
			""";

	private static final String INSERT = """
			INSERT INTO users (email, password_hash)
			VALUES (:email, :passwordHash)
			RETURNING id
			""";

	private final JdbcClient jdbcClient;

	@Override
	public Optional<User> findByEmail(final String email) {
		return jdbcClient.sql(FIND_BY_EMAIL)
				.param("email", email)
				.query(User.class)
				.optional();
	}

	@Override
	public User create(final String email, final String passwordHash) {
		try {
			final long id = jdbcClient.sql(INSERT)
					.param("email", email)
					.param("passwordHash", passwordHash)
					.query(Long.class)
					.single();
			return new User(id, email, passwordHash);
		} catch (final DuplicateKeyException _) {
			throw new EmailTakenException(email);
		}
	}
}
