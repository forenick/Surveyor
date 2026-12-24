package dev.skysurveyor.screen;

import org.junit.jupiter.api.Test;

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
		assertFalse(Metrics.of(640, 360).wide());
		assertFalse(Metrics.of(640, 360).folds());
	}

	@Test
	void sidebarFoldsOnTheSmallestScreens() {
		assertTrue(Metrics.of(480, 270).folds());
		assertTrue(Metrics.of(320, 240).folds());
	}
}
