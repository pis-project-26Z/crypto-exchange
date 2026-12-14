package com.pis.cryptoexchange.domain.pagination;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import org.assertj.core.api.SoftAssertions;
import org.assertj.core.api.junit.jupiter.SoftAssertionsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(SoftAssertionsExtension.class)
class CursorPaginationTest {

	@Test
	void testCursor_whenEncodedAndDecoded_shouldPreserveExactTimestampAndId(final SoftAssertions softly) {
		final var original = new Cursor(Instant.parse("2026-12-04T12:34:56.123456Z"), 42L);

		final var decoded = Cursor.decode(original.encode());

		softly.assertThat(decoded).isEqualTo(original);
	}

	@Test
	void testCursor_whenMalformedOrOutOfRange_shouldThrowInvalidCursor(final SoftAssertions softly) {
		final var encoder = Base64.getUrlEncoder().withoutPadding();
		final String twoParts = encoder.encodeToString("100:200".getBytes(StandardCharsets.UTF_8));
		final String badNano = encoder.encodeToString("100:1000000000:5".getBytes(StandardCharsets.UTF_8));
		final String negativeNano = encoder.encodeToString("100:-1:5".getBytes(StandardCharsets.UTF_8));
		final String zeroId = encoder.encodeToString("100:0:0".getBytes(StandardCharsets.UTF_8));
		final String notNumbers = encoder.encodeToString("abc:0:1".getBytes(StandardCharsets.UTF_8));

		softly.assertThatThrownBy(() -> new Cursor(Instant.EPOCH, 0L)).isInstanceOf(InvalidCursorException.class);
		softly.assertThatThrownBy(() -> Cursor.decode("!!!not-base64!!!")).isInstanceOf(InvalidCursorException.class);
		softly.assertThatThrownBy(() -> Cursor.decode(twoParts)).isInstanceOf(InvalidCursorException.class);
		softly.assertThatThrownBy(() -> Cursor.decode(badNano)).isInstanceOf(InvalidCursorException.class);
		softly.assertThatThrownBy(() -> Cursor.decode(negativeNano)).isInstanceOf(InvalidCursorException.class);
		softly.assertThatThrownBy(() -> Cursor.decode(zeroId)).isInstanceOf(InvalidCursorException.class);
		softly.assertThatThrownBy(() -> Cursor.decode(notNumbers)).isInstanceOf(InvalidCursorException.class);
	}

	@Test
	void testCursorPageRequest_shouldApplyDefaultsAndValidateLimitBounds(final SoftAssertions softly) {
		final var defaultRequest = CursorPageRequest.of("   ", null);
		softly.assertThat(defaultRequest.cursor()).isNull();
		softly.assertThat(defaultRequest.limit()).isEqualTo(CursorPageRequest.DEFAULT_LIMIT);
		softly.assertThat(defaultRequest.fetchLimit()).isEqualTo(CursorPageRequest.DEFAULT_LIMIT + 1);

		final var cursor = new Cursor(Instant.parse("2026-12-04T12:00:00Z"), 7L);
		final var withCursor = CursorPageRequest.of(cursor.encode(), 5);
		softly.assertThat(withCursor.cursor()).isEqualTo(cursor);
		softly.assertThat(withCursor.limit()).isEqualTo(5);

		softly.assertThatThrownBy(() -> new CursorPageRequest(null, 0)).isInstanceOf(IllegalArgumentException.class);
		softly.assertThatThrownBy(() -> new CursorPageRequest(null, 101)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void testCursorPage_whenFetchedExceedsLimit_shouldTrimAndComputeNextCursor(final SoftAssertions softly) {
		final var t1 = Instant.parse("2026-12-04T12:03:00Z");
		final var t2 = Instant.parse("2026-12-04T12:02:00Z");
		final var t3 = Instant.parse("2026-12-04T12:01:00Z");

		final var firstPage = CursorPage.fromFetched(
				List.of(new Cursor(t1, 3L), new Cursor(t2, 2L), new Cursor(t3, 1L)),
				2,
				c -> c);
		softly.assertThat(firstPage.items()).hasSize(2);
		softly.assertThat(firstPage.hasMore()).isTrue();
		softly.assertThat(firstPage.nextCursor()).isEqualTo(new Cursor(t2, 2L));

		final var lastPage = CursorPage.fromFetched(List.of(new Cursor(t3, 1L)), 2, c -> c);
		softly.assertThat(lastPage.items()).hasSize(1);
		softly.assertThat(lastPage.hasMore()).isFalse();
		softly.assertThat(lastPage.nextCursor()).isNull();
	}
}
