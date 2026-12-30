package dev.skysurveyor.util;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.util.FrameTimes.Part;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FrameTimesTest {
	private static final long MS = 1_000_000;

	private final FrameTimes times = new FrameTimes();
	private long now;

	private void frames(int count, long millis, boolean playing, long hud) {
		for (int i = 0; i < count; i++) {
			times.add(Part.HUD, hud);
			times.frame(now += millis * MS, playing);
		}
	}

	@Test
	void averagesPlay() {
		frames(201, 5, true, MS / 10);
		times.add(Part.TICKS, 2 * MS);
		times.frame(now += 60 * MS, true);
		assertEquals("Measured: last 1 s of play", times.lines().get(0));
		assertEquals("FPS: 190 average, slowest frame 60.00 ms, 1 over 50 ms", times.lines().get(1));
		assertEquals("Surveyor: 0.11 ms a frame (2.1%), slowest 2.00 ms", times.lines().get(2));
		assertEquals("Per part: HUD 0.10 ms, sidebar look 0.00 ms, waypoints 0.00 ms, names and cosmetics 0.00 ms, ticks 0.01 ms",
				times.lines().get(3));
	}

	@Test
	void leavesOutScreens() {
		assertEquals("nothing measured yet", times.lines().getFirst());
		frames(11, 10, true, 0);
		frames(100, 500, false, 5 * MS);
		frames(11, 10, true, 0);
		assertEquals("FPS: 100 average, slowest frame 10.00 ms, 0 over 50 ms", times.lines().get(1));
		assertEquals("Surveyor: 0.00 ms a frame (0.0%), slowest 0.00 ms", times.lines().get(2));
	}

	@Test
	void forgetsOldSeconds() {
		frames(101, 10, true, 0);
		frames(FrameTimes.SECONDS * 50, 20, true, 0);
		assertEquals("Measured: last 300 s of play", times.lines().get(0));
		assertEquals("FPS: 50 average, slowest frame 20.00 ms, 0 over 50 ms", times.lines().get(1));
	}

	@Test
	void averagesPerPart() {
		assertNull(times.average());
		frames(201, 5, true, MS / 10);
		FrameTimes.Average average = times.average();
		assertEquals(5, average.frame(), 1e-9);
		assertEquals(0.1, average.own(), 1e-9);
		assertEquals(0.1, average.parts().get(Part.HUD), 1e-9);
		assertEquals(0, average.parts().get(Part.TICKS), 1e-9);
	}
}
