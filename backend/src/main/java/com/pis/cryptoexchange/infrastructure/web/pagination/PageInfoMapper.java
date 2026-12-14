package com.pis.cryptoexchange.infrastructure.web.pagination;

import com.pis.cryptoexchange.api.model.PageInfoRest;
import com.pis.cryptoexchange.domain.pagination.CursorPage;

public final class PageInfoMapper {

	private PageInfoMapper() {
	}

	public static PageInfoRest toRest(final CursorPage<?> page) {
		final var nextCursor = page.nextCursor();
		return new PageInfoRest(page.limit(), page.hasMore())
				.nextCursor(nextCursor == null ? null : nextCursor.encode());
	}
}
