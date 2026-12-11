package com.pis.cryptoexchange.infrastructure.web.portfolio;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.mapstruct.Mapper;

import com.pis.cryptoexchange.api.model.PortfolioRest;
import com.pis.cryptoexchange.api.model.TradeListRest;
import com.pis.cryptoexchange.api.model.TradeRequestRest;
import com.pis.cryptoexchange.api.model.TradeRest;
import com.pis.cryptoexchange.domain.portfolio.Portfolio;
import com.pis.cryptoexchange.domain.portfolio.Trade;
import com.pis.cryptoexchange.domain.portfolio.TradeOrder;

@Mapper
interface PortfolioRestMapper {

	PortfolioRest toRest(Portfolio portfolio);

	TradeRest toRest(Trade trade);

	TradeOrder toOrder(TradeRequestRest request);

	default TradeListRest toRest(final List<Trade> trades) {
		return new TradeListRest(trades.stream().map(this::toRest).toList());
	}

	default OffsetDateTime toOffsetDateTime(final Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}
}
