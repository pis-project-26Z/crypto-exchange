package com.pis.cryptoexchange.domain.alert;

import java.math.BigDecimal;

public enum AlertCondition {
	ABOVE,
	BELOW;

	public boolean isTriggeredBy(final BigDecimal livePrice, final BigDecimal targetPrice) {
		return switch (this) {
			case ABOVE -> livePrice.compareTo(targetPrice) >= 0;
			case BELOW -> livePrice.compareTo(targetPrice) <= 0;
		};
	}
}
