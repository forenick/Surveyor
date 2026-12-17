package dev.skysurveyor.calc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ColdModelTest {
	@Test
	void freezeTimesMatchThePrototype() {
		check(128, 756.667, 999.0, 1210.0);
		check(131, 763.333, 1008.0, 1220.0);
		check(134, 770.0, 1017.0, 1230.0);
		check(55, 571.429, 766.667, 935.0);
		check(0, 408.333, 557.143, 687.5);
		check(300, 1109.091, 1442.308, 1726.667);
	}

	private static void check(double coldResistance, double freeze, double oneCampfire, double twoCampfires) {
		double perCold = ColdModel.perCold(coldResistance);
		assertEquals(freeze, ColdModel.secondsUntil(100, perCold), 0.001);
		assertEquals(oneCampfire, ColdModel.secondsUntil(150, perCold), 0.001);
		assertEquals(twoCampfires, ColdModel.secondsUntil(200, perCold), 0.001);
	}

	@Test
	void secondsUndoesExposure() {
		for (double seconds : new double[] {0, 1, 149.9, 150, 150.1, 299, 300, 763.3, 1500}) {
			assertEquals(seconds, ColdModel.seconds(ColdModel.exposure(seconds)), 1e-9);
		}
		assertEquals(166.25, ColdModel.exposure(163), 1e-9);
	}

	@Test
	void coldResistanceUndoesPerCold() {
		assertEquals(131, ColdModel.coldResistance(ColdModel.perCold(131)), 1e-9);
		assertEquals(5, ColdModel.perCold(0), 1e-9);
	}
}
