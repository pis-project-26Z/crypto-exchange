package com.pis.cryptoexchange.infrastructure.web.portfolio;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.pis.cryptoexchange.api.PortfolioApiDelegate;
import com.pis.cryptoexchange.api.model.PortfolioRest;
import com.pis.cryptoexchange.api.model.TradeListRest;
import com.pis.cryptoexchange.api.model.TradeRequestRest;
import com.pis.cryptoexchange.api.model.TradeRest;
import com.pis.cryptoexchange.api.model.TradeSideRest;
import com.pis.cryptoexchange.domain.pagination.CursorPageRequest;
import com.pis.cryptoexchange.infrastructure.security.user.CurrentUser;
import com.pis.cryptoexchange.interfaces.ingoing.portfolio.PortfolioUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class PortfolioDelegate implements PortfolioApiDelegate {

	private final PortfolioUseCase portfolioUseCase;
	private final CurrentUser currentUser;
	private final PortfolioRestMapper portfolioRestMapper;

	@Override
	public ResponseEntity<PortfolioRest> getPortfolio() {
		return ResponseEntity.ok(portfolioRestMapper.toRest(portfolioUseCase.get(currentUser.get().id())));
	}

	@Override
	public ResponseEntity<TradeRest> createTrade(final TradeRequestRest request) {
		final var trade = portfolioUseCase.trade(currentUser.get().id(), portfolioRestMapper.toOrder(request));
		return ResponseEntity.status(HttpStatus.CREATED).body(portfolioRestMapper.toRest(trade));
	}

	@Override
	public ResponseEntity<TradeListRest> getTrades(final @Nullable String symbol, final @Nullable TradeSideRest side,
			final @Nullable String cursor, final @Nullable Integer limit) {
		final var domainSide = side == null ? null : portfolioRestMapper.toDomain(side);
		final var pageRequest = CursorPageRequest.of(cursor, limit);
		return ResponseEntity.ok(portfolioRestMapper.toRest(
				portfolioUseCase.findTrades(currentUser.get().id(), symbol, domainSide, pageRequest)));
	}
}
