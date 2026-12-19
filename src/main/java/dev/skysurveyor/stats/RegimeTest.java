package dev.skysurveyor.stats;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegimeTest {
	private static final Beta PRIOR = Beta.prior(0.25, 30);

	// pSame from scipy: betaln evidences, prior of a move 1/2
	@Test
	void matchesTheScipyBayesFactor() {
		assertEquals(0.7644149873904175, Regime.chance(PRIOR, 29, 80, 49, 125, 0.5).pSame(), 1e-12);
		assertEquals(2.329348802338732e-09, Regime.chance(PRIOR, 12, 100, 60, 100, 0.5).pSame(), 1e-15);
		assertEquals(0.6550685047497793, Regime.chance(PRIOR, 30, 100, 31, 100, 0.5).pSame(), 1e-12);
	}

	@Test
	void aRealMoveDropsTheOldData() {
		Regime.Split s = Regime.chance(PRIOR, 12, 100, 60, 100, 0.5);
		// 12% before, 60% after: the answer follows the after
		assertEquals(PRIOR.observe(60, 100).mean(), s.now().mean(), 1e-6);
	}

	// identical shares aren't proof of "no change": two free values always fit a bit better, and the bayes factor charges for that
	// (about sqrt(n)), so even 300 of 1000 against 310 of 1000 is only ~83% (scipy betaln: 0.8316635330884707). old data stay at > 1/2
	@Test
	void noChangeKeepsTheOldData() {
		Regime.Split s = Regime.chance(PRIOR, 300, 1000, 310, 1000, 0.5);
		assertEquals(0.8316635330884707, s.pSame(), 1e-12);
		assertEquals(PRIOR.observe(610, 2000).mean(), s.now().mean(), 0.003);
	}

	// nothing seen since the patch: the data cant say, the weight stays where the prior put it
	@Test
	void noNewDataLeavesThePrior() {
		assertEquals(0.7, Regime.chance(PRIOR, 40, 100, 0, 0, 0.3).pSame(), 1e-12);
	}

	@Test
	void bigCountsDontUnderflow() {
		Regime.Split s = Regime.chance(PRIOR, 300_000, 1_000_000, 600_000, 1_000_000, 0.5);
		assertFalse(Double.isNaN(s.pSame()));
		assertEquals(0, s.pSame(), 1e-12);
		assertEquals(0.6, s.now().mean(), 1e-4);
	}

	@Test
	void mixtureIsBetweenItsParts() {
		Regime.Split s = Regime.chance(PRIOR, 29, 80, 49, 125, 0.5);
		double pooled = PRIOR.observe(78, 205).mean();
		double fresh = PRIOR.observe(49, 125).mean();
		assertTrue(s.now().mean() >= Math.min(pooled, fresh) && s.now().mean() <= Math.max(pooled, fresh));
	}
}
