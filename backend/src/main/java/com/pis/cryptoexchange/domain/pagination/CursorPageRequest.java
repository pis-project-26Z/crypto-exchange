package com.pis.cryptoexchange.domain.pagination;

import org.jspecify.annotations.Nullable;

public record CursorPageRequest(@Nullable Cursor cursor, int limit) {

	public static final int DEFAULT_LIMIT = 20;
	public static final int MAX_LIMIT = 100;

	public CursorPageRequest {
		if (limit < 1 || limit > MAX_LIMIT) {
			throw new IllegalArgumentException("Limit must be between 1 and " + MAX_LIMIT);
		}
	}

	public int fetchLimit() {
		return limit + 1;
	}

	public static CursorPageRequest of(final @Nullable String rawCursor, final @Nullable Integer rawLimit) {
		final int effectiveLimit = rawLimit == null ? DEFAULT_LIMIT : rawLimit;
		final Cursor decoded = (rawCursor == null || rawCursor.isBlank()) ? null : Cursor.decode(rawCursor);
		return new CursorPageRequest(decoded, effectiveLimit);
	}
}
