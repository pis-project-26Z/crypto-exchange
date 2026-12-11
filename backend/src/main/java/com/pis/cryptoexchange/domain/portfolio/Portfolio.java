package com.pis.cryptoexchange.domain.portfolio;

import java.math.BigDecimal;
import java.util.List;

public record Portfolio(BigDecimal cash, List<Holding> holdings) {
}
