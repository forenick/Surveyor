package dev.skysurveyor.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TickRateTest {
	@Test
	void tickRateFromServerPings() {
		TickRate rate = new TickRate();
		rate.reset(0);
		assertNull(rate.tps(0));
		long t = 0;
		int id = 0;
		for (; t < TickRate.WARMUP_MILLIS; t += 50) rate.onPing(id++, t);
		assertNull(rate.tps(t), "nothing after warm-up yet");
		for (int i = 0; i <= TickRate.MIN_GAPS; i++, t += 50) {
			rate.onPing(id++, t);
			rate.onPing(id - 1, t + 10);
		}
		assertEquals(20.0, rate.tps(t - 50), 1e-9, "duplicate ids skipped");
		for (int i = 0; i < 200; i++, t += 100) rate.onPing(id++, t);
		assertEquals(10.0, rate.tps(t - 100), 1e-9, "last 100 gaps only");
		assertEquals(0.0, rate.tps(t - 100 + TickRate.STALE_MILLIS + 1), "stalled server");
		rate.reset(t);
		assertNull(rate.tps(t), "server switch clears it");
	}
}
