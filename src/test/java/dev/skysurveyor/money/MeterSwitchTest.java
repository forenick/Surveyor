package dev.skysurveyor.money;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.money.MeterSwitch.Pace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeterSwitchTest {
	private static final double CHANCE = 5 / 3515.0;
	private static final double VANGUARD = 27_500 / 2_500_000.0;

	private static double best(double others, double rolls) {
		return MeterSwitch.best(new Pace(VANGUARD, others / 2_500_000, CHANCE, rolls));
	}

	@Test
	void vanguardsOnly() {
		assertEquals(0.5435, best(0, 6.5), 0.0001);
		assertEquals(0.5463, best(0, 6.9), 0.0001);
	}

	@Test
	void otherCorpsesBringItCloserToHalf() {
		assertEquals(0.5398, best(2_750, 6.5), 0.0001);
		assertEquals(0.5269, best(20_000, 6.5), 0.0001);
		assertEquals(0.5134, best(100_000, 6.5), 0.0001);
		assertEquals(0.5084, best(386_000, 6.5), 0.0001);
	}

	@Test
	void noOtherPointGivesMoreDrops() {
		double best = best(0, 6.9);
		double most = perVanguard(best);
		for (double other : new double[] {0, 0.4, 0.5, 0.52, 0.57, 0.6, 0.75, 1}) assertTrue(perVanguard(other) < most, other + " beats " + best);
	}

	// follows the odds of every fill level from Vanguard to Vanguard until they settle, without the solver
	private static double perVanguard(double switchAt) {
		int full = 1000;
		int step = 11;
		double[] at = new double[full + step];
		at[0] = 1;
		double drops = 0;
		// never picked goes round in 1,000 Vanguards, so the last 1,000 are its exact average
		int rounds = 9_000;
		for (int round = 0; round < rounds; round++) {
			double[] next = new double[at.length];
			for (int i = 0; i < at.length; i++) {
				boolean picked = i < Math.round(switchAt * full);
				double chance = i >= full ? 1 : 1 - Math.pow(1 - CHANCE * (picked ? 1 + 2.0 * i / full : 1), 6.9);
				if (round >= rounds - full) drops += at[i] * chance;
				if (i >= full) {
					next[i - full + step] += at[i];
				} else {
					next[picked ? step : i + step] += at[i] * chance;
					next[i + step] += at[i] * (1 - chance);
				}
			}
			at = next;
		}
		return drops / full;
	}

	@Test
	void noPointForAMeterOneCorpseFills() {
		assertNull(MeterSwitch.best(new Pace(1.2, 0, CHANCE, 6.5)));
	}
}
