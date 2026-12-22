package dev.skysurveyor.journal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PerHourTest {
	private static final long FIVE_MINUTES = 5 * 60_000;

	@Test
	void fiveMinutesIsEnoughForARate() {
		assertEquals(1_000_000 * 60 / 5.0, JournalStats.perHour(1_000_000, FIVE_MINUTES), 1e-6);
	}

	@Test
	void aMillisecondLessIsNot() {
		assertNull(JournalStats.perHour(1_000_000, FIVE_MINUTES - 1));
		assertNull(JournalStats.perHour(1_000_000, 0));
	}

	@Test
	void anHourIsTheAmountItself() {
		assertEquals(1_000_000, JournalStats.perHour(1_000_000, 60 * 60_000), 1e-6);
		assertEquals(-250_000, JournalStats.perHour(-500_000, 2 * 60 * 60_000), 1e-6);
	}
}
