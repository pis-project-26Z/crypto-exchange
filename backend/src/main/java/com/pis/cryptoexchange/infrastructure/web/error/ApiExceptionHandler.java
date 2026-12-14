package com.pis.cryptoexchange.infrastructure.web.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.pis.cryptoexchange.api.model.ErrorRest;
import com.pis.cryptoexchange.domain.alert.AlertNotFoundException;
import com.pis.cryptoexchange.domain.alert.InvalidAlertException;
import com.pis.cryptoexchange.domain.order.OrderNotFoundException;
import com.pis.cryptoexchange.domain.order.OrderNotOpenException;
import com.pis.cryptoexchange.domain.pagination.InvalidCursorException;
import com.pis.cryptoexchange.domain.portfolio.AmountTooSmallException;
import com.pis.cryptoexchange.domain.portfolio.InsufficientFundsException;
import com.pis.cryptoexchange.domain.portfolio.InsufficientHoldingsException;
import com.pis.cryptoexchange.domain.portfolio.InvalidOrderException;
import com.pis.cryptoexchange.domain.portfolio.PriceUnavailableException;
import com.pis.cryptoexchange.domain.portfolio.UnknownSymbolException;
import com.pis.cryptoexchange.domain.user.EmailTakenException;

@RestControllerAdvice
class ApiExceptionHandler {

	@ExceptionHandler({
			MethodArgumentNotValidException.class,
			HandlerMethodValidationException.class,
			HttpMessageNotReadableException.class,
			MethodArgumentTypeMismatchException.class})
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorRest handleInvalidRequest() {
		return new ErrorRest("VALIDATION_FAILED", "Request validation failed.");
	}

	@ExceptionHandler(InvalidCursorException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorRest handleInvalidCursor() {
		return new ErrorRest("VALIDATION_FAILED", "Invalid pagination cursor.");
	}

	@ExceptionHandler(EmailTakenException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	ErrorRest handleEmailTaken() {
		return new ErrorRest("EMAIL_TAKEN", "An account with this email already exists.");
	}

	@ExceptionHandler(InvalidOrderException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorRest handleInvalidOrder() {
		return new ErrorRest("INVALID_ORDER", "Give exactly one positive quantity or amount.");
	}

	@ExceptionHandler(UnknownSymbolException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorRest handleUnknownSymbol() {
		return new ErrorRest("UNKNOWN_SYMBOL", "This currency cannot be traded.");
	}

	@ExceptionHandler(InsufficientFundsException.class)
	@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
	ErrorRest handleInsufficientFunds() {
		return new ErrorRest("INSUFFICIENT_FUNDS", "Not enough cash for this trade.");
	}

	@ExceptionHandler(InsufficientHoldingsException.class)
	@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
	ErrorRest handleInsufficientHoldings() {
		return new ErrorRest("INSUFFICIENT_HOLDINGS", "Not enough of this currency to sell.");
	}

	@ExceptionHandler(AmountTooSmallException.class)
	@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
	ErrorRest handleAmountTooSmall() {
		return new ErrorRest("AMOUNT_TOO_SMALL", "The amount is too small for the smallest tradable quantity.");
	}

	@ExceptionHandler(PriceUnavailableException.class)
	@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
	ErrorRest handlePriceUnavailable() {
		return new ErrorRest("PRICE_UNAVAILABLE", "No price for this currency yet, try again in a moment.");
	}

	@ExceptionHandler(OrderNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	ErrorRest handleOrderNotFound() {
		return new ErrorRest("ORDER_NOT_FOUND", "Order not found.");
	}

	@ExceptionHandler(OrderNotOpenException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	ErrorRest handleOrderNotOpen() {
		return new ErrorRest("ORDER_NOT_OPEN", "This order can no longer be cancelled.");
	}

	@ExceptionHandler(AlertNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	ErrorRest handleAlertNotFound() {
		return new ErrorRest("ALERT_NOT_FOUND", "Price alert not found.");
	}

	@ExceptionHandler(InvalidAlertException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorRest handleInvalidAlert() {
		return new ErrorRest("INVALID_ALERT", "Target price must be positive.");
	}
}
