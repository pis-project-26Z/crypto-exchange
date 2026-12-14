package com.pis.cryptoexchange.infrastructure.web.portfolio;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.mapstruct.Mapper;

import com.pis.cryptoexchange.api.model.PortfolioRest;
import com.pis.cryptoexchange.api.model.TradeListRest;
import com.pis.cryptoexchange.api.model.TradeRequestRest;
import com.pis.cryptoexchange.api.model.TradeRest;
import com.pis.cryptoexchange.api.model.TradeSideRest;
import com.pis.cryptoexchange.domain.pagination.CursorPage;
import com.pis.cryptoexchange.domain.portfolio.Portfolio;
import com.pis.cryptoexchange.domain.portfolio.Trade;
import com.pis.cryptoexchange.domain.portfolio.TradeOrder;
import com.pis.cryptoexchange.domain.portfolio.TradeSide;
import com.pis.cryptoexchange.infrastructure.web.pagination.PageInfoMapper;

@Mapper
interface PortfolioRestMapper {

	PortfolioRest toRest(Portfolio portfolio);

	TradeRest toRest(Trade trade);

	TradeOrder toOrder(TradeRequestRest request);

	TradeSide toDomain(TradeSideRest side);

	default TradeListRest toRest(final CursorPage<Trade> page) {
		return new TradeListRest(
				page.items().stream().map(this::toRest).toList(),
				PageInfoMapper.toRest(page));
	}

	default OffsetDateTime toOffsetDateTime(final Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}
}
