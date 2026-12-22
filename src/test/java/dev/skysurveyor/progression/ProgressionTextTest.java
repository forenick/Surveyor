package dev.skysurveyor.progression;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProgressionTextTest {
	@Test
	void lossThatShowsAsZeroIsNoLoss() {
		assertEquals("§a+0.0k", ProgressionText.gain(-49));
		assertEquals("§c-0.1k", ProgressionText.gain(-50));
		assertEquals("§a+0.1k", ProgressionText.gain(50));
	}
}
