package dev.skysurveyor.stats;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DecisionTest {
	private static double[] around(double centre, double spread, int n) {
		double[] out = new double[n];
		for (int i = 0; i < n; i++) out[i] = centre + spread * (2.0 * i / (n - 1) - 1);
		return out;
	}

	@Test
	void clearlyAboveTheBandIsMine() {
		Decision.Call c = Decision.decide(around(2_000_000, 500_000, 100), 500_000);
		assertEquals(Decision.State.MINE, c.state());
		assertEquals(1.0, c.pMine(), 1e-12);
		// always positive: knowing more cant help
		assertEquals(0, c.evpi(), 1e-6);
	}

	@Test
	void clearlyNegativeIsSkip() {
		assertEquals(Decision.State.SKIP, Decision.decide(around(-800_000, 300_000, 100), 500_000).state());
	}

	@Test
	void insideTheBandIsClose() {
		assertEquals(Decision.State.CLOSE, Decision.decide(around(250_000, 100_000, 100), 500_000).state());
	}

	// same mean as a sure mine, but the draws wander over all three colours: not a verdict
	@Test
	void aWideSpreadIsUncertain() {
		Decision.Call c = Decision.decide(around(600_000, 1_500_000, 301), 500_000);
		assertEquals(Decision.State.UNCERTAIN, c.state());
		assertEquals(1, c.pMine() + c.pClose() + c.pSkip(), 1e-12);
	}

	// chow: the colour needs `confidence` of the draws. 60% mine, 40% skip
	@Test
	void theConfidenceIsTheRejectLine() {
		double[] draws = new double[100];
		Arrays.fill(draws, 0, 60, 1_000_000);
		Arrays.fill(draws, 60, 100, -1_000_000);
		assertEquals(Decision.State.UNCERTAIN, Decision.decide(draws, 500_000, 0.7).state());
		assertEquals(Decision.State.MINE, Decision.decide(draws, 500_000, 0.55).state());
	}

	// evpi = mean of max(g,0) minus max(mean g, 0). half the draws +100, half -100: mean 0, a perfect guess earns 50
	@Test
	void evpiIsWhatCertaintyIsWorth() {
		double[] draws = new double[100];
		Arrays.fill(draws, 0, 50, 100);
		Arrays.fill(draws, 50, 100, -100);
		Decision.Call c = Decision.decide(draws, 50);
		assertEquals(50, c.evpi(), 1e-9);
		assertEquals(0, c.mean(), 1e-9);
	}

	@Test
	void intervalIsTheMiddle80() {
		double[] draws = new double[1001];
		for (int i = 0; i < draws.length; i++) draws[i] = i;
		Decision.Call c = Decision.decide(draws, 10);
		assertEquals(100, c.interval().low(), 1e-9);
		assertEquals(900, c.interval().high(), 1e-9);
	}

	@Test
	void refusesNonsense() {
		assertThrows(IllegalArgumentException.class, () -> Decision.decide(new double[0], 1));
		assertThrows(IllegalArgumentException.class, () -> Decision.decide(new double[] {1}, -1));
		assertThrows(IllegalArgumentException.class, () -> Decision.decide(new double[] {1}, 1, 0));
	}
}
