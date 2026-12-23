package dev.skysurveyor.stats;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// expected from scipy.stats.beta.ppf(q, 0.5 + hits, 0.5 + misses)
class OddsTest {
	@Test
	void matchesScipy() {
		Interval none = Odds.credible(0, 10, 0.9);
		assertEquals(0.000191736288974476, none.low(), 1e-12);
		assertEquals(0.1707731082448478, none.high(), 1e-12);
		Interval all = Odds.credible(10, 10, 0.9);
		assertEquals(0.8292268917551521, all.low(), 1e-12);
		assertEquals(0.9998082637110255, all.high(), 1e-12);
		Interval few = Odds.credible(4, 120, 0.9);
		assertEquals(0.01396233387273271, few.low(), 1e-12);
		assertEquals(0.06904974489048352, few.high(), 1e-12);
	}

	// 0 of n has a spread, and it stays inside 0..1 (the +- formula gives width 0 here)
	@Test
	void edgesStayInsideAndKeepAWidth() {
		for (int n : new int[] {1, 5, 50}) {
			Interval i = Odds.credible(0, n, 0.9);
			assertTrue(i.low() >= 0 && i.high() <= 1 && i.width() > 0);
		}
	}

	@Test
	void moreCorpsesMeansATighterInterval() {
		assertTrue(Odds.credible(40, 400, 0.9).width() < Odds.credible(4, 40, 0.9).width());
	}
}
