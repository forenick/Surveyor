package dev.skysurveyor.corpse;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.CorpseSpots.Spot;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftTracker;
import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// made up pings, none in the logs yet (PR 3)
class PingFinderTest {
	private static final Spot HERE = new Spot(0, 0, 0);
	private static final Spot THERE = new Spot(24, 0, 0);

	private static List<PingFinder.Ping> walk(float startPitch, float step) {
		long[] gaps = {3_000, 2_500, 2_000, 1_500, 900, 400};
		int[] xs = {19, 16, 13, 10, 7, 4};
		PingFinder.Ping[] pings = new PingFinder.Ping[6];
		for (int i = 0; i < 6; i++) pings[i] = new PingFinder.Ping(xs[i], 0, 0, gaps[i], startPitch + step * i);
		return List.of(pings);
	}

	private static Shaft shaft() {
		ShaftTracker tracker = new ShaftTracker(TextPatterns.defaults(), event -> {
		});
		tracker.onWorldChange(0);
		tracker.onScoreboard(0, List.of("§711/21/26 §8m113BD JASP_1"));
		return tracker.current();
	}

	@Test
	void fasterAndHigherPointsAtTheSpot() {
		assertEquals(HERE, PingFinder.infer(List.of(HERE, THERE), walk(0.5f, 0.1f)));
	}

	@Test
	void pitchAgainstTheCadenceIsNoGuess() {
		assertNull(PingFinder.infer(List.of(HERE, THERE), walk(1.0f, -0.1f)));
	}

	@Test
	void fewPingsOrTwinSpotsAreNoGuess() {
		assertNull(PingFinder.infer(List.of(HERE, THERE), walk(0.5f, 0.1f).subList(0, 3)));
		assertNull(PingFinder.infer(List.of(HERE, new Spot(0, 0, 0)), walk(0.5f, 0.1f)));
	}

	@Test
	void oneSpotNearIsNoProof() {
		Shaft shaft = shaft();
		PingFinder finder = new PingFinder();
		List<Spot> spots = List.of(HERE, THERE);
		// only HERE within 20, 2 pings
		finder.onPing(shaft, 0, -5, 0, 0, 0.5f, spots);
		finder.onPing(shaft, 1_000, -4, 0, 0, 0.6f, spots);
		assertTrue(finder.confirmed(shaft).isEmpty());
	}

	@Test
	void provenSpotStaysForTheShaft() {
		Shaft shaft = shaft();
		PingFinder finder = new PingFinder();
		List<Spot> spots = List.of(HERE, THERE);
		long t = 0;
		finder.onPing(shaft, t, 22, 0, 0, 0.4f, spots);
		for (PingFinder.Ping ping : walk(0.5f, 0.1f)) {
			t += ping.gap();
			finder.onPing(shaft, t, ping.x(), ping.y(), ping.z(), ping.pitch(), spots);
		}
		assertEquals(List.of(HERE), finder.confirmed(shaft));
		assertEquals(List.of(HERE), finder.confirmed(shaft), "no timeout");
		assertTrue(finder.confirmed(shaft()).isEmpty(), "other shaft");
	}
}
