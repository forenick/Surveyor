package dev.skysurveyor.corpse;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.CorpseSpots;
import dev.skysurveyor.data.CorpseSpots.Spot;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftTracker;
import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PingFinderTest {
	// harp pings of log 2026-12-09_21-28-56, ONYX_2: x y z pitch. corpses there: tungsten -133.6 0.3 -169.7,
	// lapis -136.6 20.3 -178.2, tungsten -191.6 10.8 -197.7 not looted, lapis -162.6 7.6 -161.7 looted
	private static final double[][] PINGS = { { -151.4, 6.0, -165.2, 1.08 }, { -150.9, 6.0, -173.4, 1.13 }, { -151.7, 6.0, -172.0, 1.06 },
			{ -132.6, 6.0, -187.7, 1.21 }, { -131.2, 6.4, -189.0, 1.14 }, { -130.5, 6.5, -187.7, 1.19 }, { -129.1, 18.8, -182.0, 1.81 },
			{ -131.1, 18.0, -186.0, 1.75 }, { -132.4, 18.0, -185.2, 1.81 }, { -132.5, 18.0, -184.5, 1.84 }, { -131.6, 19.3, -175.7, 1.92 },
			{ -136.6, 20.0, -169.1, 1.79 }, { -141.1, 20.0, -170.0, 1.78 }, { -149.9, 18.5, -176.2, 1.52 }, { -178.4, 9.0, -192.5, 1.48 },
			{ -188.9, 11.0, -195.5, 1.97 }, { -189.0, 11.0, -195.6, 1.97 }, { -188.5, 11.4, -186.4, 1.65 } };
	private static final Spot TUNGSTEN = new Spot(-133.6, 0.3, -169.7);
	private static final Spot LAPIS = new Spot(-136.6, 20.3, -178.2);
	private static final Spot FAR_TUNGSTEN = new Spot(-191.6, 10.8, -197.7);
	private static final Spot LOOTED = new Spot(-162.6, 7.5, -161.7);

	private static Shaft shaft() {
		ShaftTracker tracker = new ShaftTracker(TextPatterns.defaults(), event -> {
		});
		tracker.onWorldChange(0);
		tracker.onScoreboard(0, List.of("§711/21/26 §8m113BD ONYX_2"));
		return tracker.current();
	}

	private static List<List<Spot>> play(PingFinder finder, Shaft shaft, List<Spot> spots) {
		List<List<Spot>> after = new ArrayList<>();
		for (double[] p : PINGS) {
			finder.onPing(shaft, p[0], p[1], p[2], (float) p[3], spots);
			after.add(finder.confirmed(shaft));
		}
		return after;
	}

	@Test
	void pitchIsTheDistance() {
		assertEquals(19.2, PingFinder.distance(1.08f), 0.05);
		assertEquals(3.5, PingFinder.distance(1.97f), 0.05);
		assertEquals(0, PingFinder.distance(2.1f));
	}

	@Test
	void realPingsProveTheUnlootedCorpses() {
		Shaft shaft = shaft();
		PingFinder finder = new PingFinder();
		List<Spot> spots = CorpseSpots.defaults().get("ONYX_2");
		List<List<Spot>> after = play(finder, shaft, spots);
		assertTrue(after.getFirst().isEmpty(), "one ping proves nothing");
		assertEquals(List.of(TUNGSTEN), after.get(1), "2 pings 8 apart");
		List<Spot> end = after.getLast();
		assertEquals(3, end.size(), end.toString());
		assertTrue(end.contains(TUNGSTEN) && end.contains(LAPIS) && end.contains(FAR_TUNGSTEN));
		assertTrue(!end.contains(LOOTED), "looted lapis is closer than the pings say");
	}

	@Test
	void missingSpotGetsNoBox() {
		Shaft shaft = shaft();
		PingFinder finder = new PingFinder();
		// far tungsten not in the data
		List<Spot> spots = CorpseSpots.defaults().get("ONYX_2").stream().filter(spot -> !spot.equals(FAR_TUNGSTEN)).toList();
		List<Spot> end = play(finder, shaft, spots).getLast();
		assertEquals(2, end.size(), end.toString());
	}

	@Test
	void lootClearsPingsNewShaftClearsAll() {
		Shaft shaft = shaft();
		PingFinder finder = new PingFinder();
		List<Spot> spots = CorpseSpots.defaults().get("ONYX_2");
		finder.onPing(shaft, PINGS[0][0], PINGS[0][1], PINGS[0][2], (float) PINGS[0][3], spots);
		finder.onLoot(shaft);
		finder.onPing(shaft, PINGS[1][0], PINGS[1][1], PINGS[1][2], (float) PINGS[1][3], spots);
		assertTrue(finder.confirmed(shaft).isEmpty(), "ping before the loot is gone");
		play(finder, shaft, spots);
		assertTrue(finder.confirmed(shaft()).isEmpty(), "other shaft");
	}
}
