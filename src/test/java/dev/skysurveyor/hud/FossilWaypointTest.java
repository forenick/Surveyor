package dev.skysurveyor.hud;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.FossilSpots;
import dev.skysurveyor.data.FossilSpots.Spot;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftTracker;
import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FossilWaypointTest {
	private static final Spot JADE = FossilSpots.defaults().get("JADE_1");

	private static Shaft shaft(String scoreboard) {
		ShaftTracker tracker = new ShaftTracker(TextPatterns.defaults(), event -> {
		});
		tracker.onWorldChange(0);
		tracker.onScoreboard(0, List.of(scoreboard));
		return tracker.current();
	}

	@Test
	void onlyInAShaftWithAKnownFossil() {
		assertEquals(JADE, FossilWaypoint.spot(shaft("§711/21/26 §8m113BD JADE_1"), FossilSpots.defaults()));
		assertNull(FossilWaypoint.spot(shaft("§711/21/26 §8m113BD AMET_1"), FossilSpots.defaults()));
		assertNull(FossilWaypoint.spot(null, FossilSpots.defaults()));
	}

	// tung fossil 13 blocks: 11 broken (recording 2026-11-21 23:03) hides it, 10 doesnt
	@Test
	void goneOnceMostlyMined() {
		Spot tung = FossilSpots.defaults().get("TUNG_1");
		assertFalse(FossilWaypoint.mined(10, tung));
		assertTrue(FossilWaypoint.mined(11, tung));
		Shaft shaft = shaft("§711/21/26 §8m113BD TUNG_1");
		ShaftTracker tracker = new ShaftTracker(TextPatterns.defaults(), event -> {
		});
		assertEquals(tung, FossilWaypoint.spot(shaft, FossilSpots.defaults()));
		tracker.onWorldChange(0);
		tracker.onScoreboard(0, List.of("§711/21/26 §8m113BD TUNG_1"));
		for (int i = 0; i < 11; i++) tracker.onBlockBreak("quartz_block", List.of());
		assertNull(FossilWaypoint.spot(tracker.current(), FossilSpots.defaults()));
	}

	@Test
	void distanceToTheNearestBlock() {
		// box x -115..-106 (blocks, so up to -105.0), y 18..23, z -187..-175
		assertEquals(0, FossilWaypoint.distance(JADE, -110, 20, -180), 1e-9);
		assertEquals(5, FossilWaypoint.distance(JADE, -100, 20, -180), 1e-9);
		assertEquals(5, FossilWaypoint.distance(JADE, -120, 20, -180), 1e-9);
		assertEquals(Math.sqrt(9 + 16), FossilWaypoint.distance(JADE, -110, 27, -191), 1e-9);
		assertEquals("Fossil 23m", FossilWaypoint.label(22.6));
	}

	@Test
	void textGrowsFarOffAndNoFillUpClose() {
		assertEquals(0.4f, FossilWaypoint.textScale(3), 1e-6);
		assertEquals(1.6f, FossilWaypoint.textScale(20), 1e-6);
		assertFalse(FossilWaypoint.filled(0));
		assertTrue(FossilWaypoint.filled(10));
	}
}
