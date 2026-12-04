package com.pis.cryptoexchange.infrastructure.web.auth;

import org.mapstruct.Mapper;

import com.pis.cryptoexchange.api.model.UserRest;
import com.pis.cryptoexchange.domain.user.User;

@Mapper
interface UserRestMapper {

	UserRest toRest(User user);
}
