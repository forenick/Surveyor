package dev.skysurveyor.util;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackoffTest {
	private static final long MINUTE = 60_000L;
	private static final long HOUR = 60 * MINUTE;
	private static final long NOW = 1_797_508_800_000L;

	private final Backoff wait = new Backoff();

	private long fail(Exception e) {
		wait.failed(NOW, e);
		return wait.left(NOW) / MINUTE;
	}

	private static Net.BadStatus http(int status, String retryAfter) {
		return new Net.BadStatus("hysky.de", status, retryAfter);
	}

	@Test
	void waitsLongerAfterEachFailure() {
		assertTrue(wait.ready(NOW));
		assertEquals(1, fail(new IOException()));
		assertFalse(wait.ready(NOW + MINUTE - 1));
		assertTrue(wait.ready(NOW + MINUTE));
		assertEquals(5, fail(new IOException()));
		assertEquals(15, fail(http(500, null)));
		assertEquals(60, fail(new IOException()));
		assertEquals(60, fail(new IOException()));
	}

	@Test
	void aSuccessStartsOver() {
		fail(new IOException());
		fail(new IOException());
		wait.worked();
		assertTrue(wait.ready(NOW));
		assertEquals(1, fail(new IOException()));
	}

	@Test
	void blockedStartsAtFifteen() {
		assertEquals(15, fail(http(429, null)));
		assertEquals(60, fail(http(429, null)));
		wait.worked();
		assertEquals(15, fail(http(403, null)));
		assertEquals(60, fail(new IOException()));
	}

	@Test
	void blockedNeverShortensTheWait() {
		for (int i = 0; i < 3; i++) fail(new IOException());
		assertEquals(60, fail(http(429, null)));
	}

	@Test
	void retryAfterWinsWhenLonger() {
		assertEquals(15, fail(http(429, "30")));
		wait.worked();
		assertEquals(120, fail(http(429, "7200")));
		wait.worked();
		assertEquals(10, fail(http(503, "600")));
		wait.worked();
		assertEquals(360, fail(http(429, "999999")));
	}

	@Test
	void readsRetryAfter() {
		assertEquals(120_000, Backoff.retryAfter("120", NOW));
		assertEquals(120_000, Backoff.retryAfter(" 120 ", NOW));
		assertEquals(Backoff.MAX_RETRY_AFTER, Backoff.retryAfter("99999999999999999999", NOW));
		assertEquals(HOUR, Backoff.retryAfter("Thu, 17 Dec 2026 13:00:00 GMT", NOW));
		assertEquals(0, Backoff.retryAfter("Thu, 17 Dec 2026 11:00:00 GMT", NOW));
		assertEquals(Backoff.MAX_RETRY_AFTER, Backoff.retryAfter("Fri, 18 Dec 2026 13:00:00 GMT", NOW));
		assertEquals(0, Backoff.retryAfter(null, NOW));
		assertEquals(0, Backoff.retryAfter("", NOW));
		assertEquals(0, Backoff.retryAfter("-5", NOW));
		assertEquals(0, Backoff.retryAfter("soon", NOW));
	}
}
