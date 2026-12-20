package dev.skysurveyor.ability;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AbilityCountdownTest {
	private static List<Integer> run(AbilityCountdown countdown, long from, long to, long readyAt, int seconds, boolean show) {
		List<Integer> shown = new ArrayList<>();
		for (long now = from; now <= to; now += 50) {
			Integer n = countdown.tick(now, readyAt, seconds, show);
			if (n != null) shown.add(n);
		}
		return shown;
	}

	@Test
	void countsTheLastSecondsOnce() {
		AbilityCountdown countdown = new AbilityCountdown();
		assertEquals(List.of(5, 4, 3, 2, 1), run(countdown, 0, 97_200, 97_200, 5, true));
		assertEquals(List.of(3, 2, 1), run(new AbilityCountdown(), 0, 97_200, 97_200, 3, true));
		assertEquals(List.of(10, 9, 8, 7, 6, 5, 4, 3, 2, 1), run(new AbilityCountdown(), 0, 97_200, 97_200, 10, true));
	}

	@Test
	void eachNumberAtItsSecond() {
		AbilityCountdown countdown = new AbilityCountdown();
		assertNull(countdown.tick(92_150, 97_200, 5, true));
		assertEquals(5, countdown.tick(92_200, 97_200, 5, true));
		assertNull(countdown.tick(92_250, 97_200, 5, true));
		assertEquals(4, countdown.tick(93_200, 97_200, 5, true));
		assertEquals(1, countdown.tick(96_200, 97_200, 5, true));
		assertNull(countdown.tick(97_200, 97_200, 5, true), "ready, the ready alert takes over");
	}

	@Test
	void aLaterReadyNeverCountsBackUp() {
		AbilityCountdown countdown = new AbilityCountdown();
		assertEquals(List.of(5, 4), run(countdown, 92_200, 94_000, 97_200, 5, true));
		assertEquals(List.of(3, 2, 1), run(countdown, 94_050, 97_700, 97_700, 5, true), "widget moved ready 0.5s later");
	}

	@Test
	void hiddenSecondsAreSkippedNotShownLate() {
		AbilityCountdown countdown = new AbilityCountdown();
		assertEquals(List.of(), run(countdown, 92_200, 94_000, 97_200, 5, false));
		assertEquals(List.of(3, 2, 1), run(countdown, 94_050, 97_200, 97_200, 5, true), "screen closed at 3");
	}

	@Test
	void unknownLengthAndNextCycle() {
		AbilityCountdown countdown = new AbilityCountdown();
		assertEquals(List.of(), run(countdown, 0, 5_000, -1, 5, true), "no ready moment yet");
		assertEquals(List.of(5, 4, 3, 2, 1), run(countdown, 0, 97_200, 97_200, 5, true));
		assertNull(countdown.tick(100_000, -1, 5, true));
		assertEquals(List.of(5, 4, 3, 2, 1), run(countdown, 100_000, 197_200, 197_200, 5, true), "the next cooldown counts again");
	}
}
