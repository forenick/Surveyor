package dev.skysurveyor.util;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class Backoff {
	private static final long MINUTE = 60_000L;
	// our choice
	private static final long[] WAITS = {MINUTE, 5 * MINUTE, 15 * MINUTE, 60 * MINUTE};
	private static final int BLOCKED_STEP = 2;
	static final long MAX_RETRY_AFTER = 6 * 60 * MINUTE;

	private int step;
	private long until = Long.MIN_VALUE;

	public boolean ready(long now) {
		return now >= until;
	}

	public long left(long now) {
		return ready(now) ? 0 : until - now;
	}

	public void worked() {
		step = 0;
		until = Long.MIN_VALUE;
	}

	public void failed(long now, Exception e) {
		long asked = 0;
		if (e instanceof Net.BadStatus bad) {
			if (bad.status() == 429 || bad.status() == 403) step = Math.max(step, BLOCKED_STEP);
			asked = retryAfter(bad.retryAfter(), now);
		}
		until = now + Math.max(WAITS[step], asked);
		step = Math.min(step + 1, WAITS.length - 1);
	}

	static long retryAfter(String header, long now) {
		if (header == null) return 0;
		String text = header.strip();
		long wait;
		if (text.matches("[0-9]+")) {
			wait = text.length() > 9 ? MAX_RETRY_AFTER : Long.parseLong(text) * 1000;
		} else {
			try {
				wait = Instant.from(ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME)).toEpochMilli() - now;
			} catch (DateTimeParseException e) {
				return 0;
			}
		}
		return Math.clamp(wait, 0, MAX_RETRY_AFTER);
	}
}
