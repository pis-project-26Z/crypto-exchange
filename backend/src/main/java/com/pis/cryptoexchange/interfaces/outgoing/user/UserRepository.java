package com.pis.cryptoexchange.interfaces.outgoing.user;

import java.util.Optional;

import com.pis.cryptoexchange.domain.user.EmailTakenException;
import com.pis.cryptoexchange.domain.user.User;

public interface UserRepository {

	Optional<User> findByEmail(String email);

	/**
	 * Saves a new user and returns it with its generated id.
	 *
	 * @throws EmailTakenException when an account with this email already exists
	 */
	User create(String email, String passwordHash);
}
