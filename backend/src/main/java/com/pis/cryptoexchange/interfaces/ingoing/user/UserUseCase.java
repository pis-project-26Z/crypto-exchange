package com.pis.cryptoexchange.interfaces.ingoing.user;

import java.util.Optional;

import com.pis.cryptoexchange.domain.user.EmailTakenException;
import com.pis.cryptoexchange.domain.user.User;

public interface UserUseCase {

	/**
	 * Creates an account with a hashed password.
	 *
	 * @throws EmailTakenException when an account with this email already exists
	 */
	User register(String email, String password);

	Optional<User> findByEmail(String email);
}
