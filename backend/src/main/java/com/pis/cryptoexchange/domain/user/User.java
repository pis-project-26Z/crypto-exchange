package com.pis.cryptoexchange.domain.user;

public record User(long id, String email, String passwordHash) {
}
