package dev.skysurveyor.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetricsTest {
	@Test
	void answerStandsBesideTheListOnlyWithRoomForBoth() {
		assertTrue(Metrics.of(960, 540).wide());
		assertFalse(Metrics.of(640, 360).wide());
		assertFalse(Metrics.of(960, 400).wide());
	}

	@Test
	void smallWindowAtScaleTwoGetsTheNarrowPage() {
		assertEquals(Metrics.of(640, 360), Metrics.of(1280 / 2, 720 / 2));
		assertFalse(Metrics.of(640, 360).folds());
	}

	@Test
	void sidebarFoldsOnTheSmallestScreens() {
		assertTrue(Metrics.of(480, 270).folds());
		assertTrue(Metrics.of(320, 240).folds());
	}
}
