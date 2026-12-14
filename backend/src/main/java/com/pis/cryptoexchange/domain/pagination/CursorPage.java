package com.pis.cryptoexchange.domain.pagination;

import java.util.List;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

public record CursorPage<T>(
		List<T> items,
		int limit,
		boolean hasMore,
		@Nullable Cursor nextCursor) {

	public static <T> CursorPage<T> fromFetched(
			final List<T> fetched,
			final int limit,
			final Function<T, Cursor> cursorExtractor) {
		final boolean hasMore = fetched.size() > limit;
		final List<T> pageItems = hasMore ? List.copyOf(fetched.subList(0, limit)) : List.copyOf(fetched);
		final @Nullable Cursor next = hasMore ? cursorExtractor.apply(pageItems.getLast()) : null;
		return new CursorPage<>(pageItems, limit, hasMore, next);
	}
}
