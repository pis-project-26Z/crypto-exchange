package com.pis.cryptoexchange.infrastructure.web.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import com.pis.cryptoexchange.api.model.ErrorRest;
import com.pis.cryptoexchange.domain.user.EmailTakenException;

@RestControllerAdvice
class ApiExceptionHandler {

	@ExceptionHandler({
			MethodArgumentNotValidException.class,
			HandlerMethodValidationException.class,
			HttpMessageNotReadableException.class})
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorRest handleInvalidRequest() {
		return new ErrorRest("VALIDATION_FAILED", "Request validation failed.");
	}

	@ExceptionHandler(EmailTakenException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	ErrorRest handleEmailTaken() {
		return new ErrorRest("EMAIL_TAKEN", "An account with this email already exists.");
	}
}
