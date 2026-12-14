package com.pis.cryptoexchange.domain.alert;

import java.math.BigDecimal;

public record CreateAlertCommand(String symbol, AlertCondition condition, BigDecimal targetPrice) {
}
