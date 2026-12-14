package com.pis.cryptoexchange.domain.pagination;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Base64;

public record Cursor(Instant timestamp, long id) {

	private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
	private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
	private static final int MAX_NANO = 999_999_999;

	public Cursor {
		if (id <= 0) {
			throw new InvalidCursorException("Cursor id must be positive.");
		}
	}

	public String encode() {
		final String raw = timestamp.getEpochSecond() + ":" + timestamp.getNano() + ":" + id;
		return ENCODER.encodeToString(raw.getBytes(StandardCharsets.UTF_8));
	}

	public static Cursor decode(final String token) {
		try {
			final String raw = new String(DECODER.decode(token), StandardCharsets.UTF_8);
			final String[] parts = raw.split(":", -1);
			if (parts.length != 3) {
				throw new InvalidCursorException("Malformed pagination cursor.");
			}
			final long epochSecond = Long.parseLong(parts[0]);
			final int nano = Integer.parseInt(parts[1]);
			final long id = Long.parseLong(parts[2]);
			if (nano < 0 || nano > MAX_NANO || id <= 0) {
				throw new InvalidCursorException("Invalid pagination cursor values.");
			}
			return new Cursor(Instant.ofEpochSecond(epochSecond, nano), id);
		} catch (final InvalidCursorException e) {
			throw e;
		} catch (final IllegalArgumentException | DateTimeException e) {
			throw new InvalidCursorException("Invalid pagination cursor.");
		}
	}
}
