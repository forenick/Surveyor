package dev.skysurveyor.leap;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.leap.LeapWatch.Leap;
import dev.skysurveyor.leap.LeapWatch.Use;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LeapDelayTest {
	private final LeapDelay delay = new LeapDelay();

	private void leap(int ticks, int clicks, boolean clean) {
		delay.add(new Leap(new Use("LEAPING_SWORD", 0, 0, true, false, 0, 0), 0, 0.78, 2.4, 150, 2.4, 0, clean, clicks), ticks);
	}

	@Test
	void oneSlowLeapChangesNothing() {
		assertEquals(0, delay.ticks());
		for (int ticks : new int[] {3, 4, 3, 9, 3}) leap(ticks, 1, true);
		assertEquals(3, delay.ticks());
	}

	@Test
	void followsTheNewestLeaps() {
		for (int i = 0; i < LeapDelay.SAMPLES; i++) leap(3, 1, true);
		for (int i = 0; i < LeapDelay.SAMPLES; i++) leap(6, 1, true);
		assertEquals(6, delay.ticks());
	}

	@Test
	void unclearLeapsDontCount() {
		leap(5, 2, true);
		leap(5, 1, false);
		leap(-90, 1, true);
		assertEquals(0, delay.ticks());
	}
}
