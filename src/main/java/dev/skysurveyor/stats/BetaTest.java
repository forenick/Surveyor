package dev.skysurveyor.stats;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BetaTest {
	// the posterior by brute force: prior x likelihood on a fine grid, no conjugacy used
	@Test
	void conjugateUpdateIsWhatIntegrationSays() {
		Beta prior = Beta.prior(0.25, 12);
		int hits = 7;
		int trials = 20;
		int steps = 200_000;
		double mass = 0;
		double first = 0;
		double below = 0;
		for (int i = 0; i < steps; i++) {
			double p = (i + 0.5) / steps;
			double w = prior.pdf(p) * Math.pow(p, hits) * Math.pow(1 - p, trials - hits);
			mass += w;
			first += w * p;
			if (p < 0.4) below += w;
		}
		Beta post = prior.observe(hits, trials);
		assertEquals(first / mass, post.mean(), 1e-6);
		assertEquals(below / mass, post.cdf(0.4), 1e-6);
	}

	@Test
	void meanIsTheShrunkShare() {
		// 3 extra corpses in 32 shafts, the start (25%) worth 30 shafts
		assertEquals((3 + 30 * 0.25) / 62, Beta.prior(0.25, 30).observe(3, 32).mean(), 1e-15);
		// no data = the start, lots of data = the share, never exactly either
		assertEquals(0.25, Beta.prior(0.25, 30).mean(), 1e-15);
		double big = Beta.prior(0.25, 30).observe(40_000, 100_000).mean();
		assertEquals(0.4, big, 1e-3);
		assertTrue(big != 0.4);
	}

	// chance of the whole sequence = product of the one step ahead predictions, so evidence and predictive have to agree
	@Test
	void evidenceIsTheProductOfPredictions() {
		boolean[] seq = {true, false, false, true, true, false, true, false, false, false, true, false};
		Beta b = Beta.prior(0.3, 7);
		double chain = 0;
		int hits = 0;
		for (boolean hit : seq) {
			chain += b.logPredictive(hit);
			b = b.observe(hit ? 1 : 0, 1);
			if (hit) hits++;
		}
		assertEquals(chain, Beta.prior(0.3, 7).logEvidence(hits, seq.length), 1e-12);
	}

	// truth drawn from the prior: a 90% interval has to hold it 90% of the time, exactly, by construction
	@Test
	void intervalsCoverWhenThePriorIsRight() {
		SplittableRandom rng = new SplittableRandom(11);
		Beta prior = new Beta(2, 6);
		int covered = 0;
		int runs = 4000;
		for (int r = 0; r < runs; r++) {
			double p = prior.sample(rng);
			int hits = 0;
			for (int i = 0; i < 25; i++) if (rng.nextDouble() < p) hits++;
			if (prior.observe(hits, 25).interval(0.9).contains(p)) covered++;
		}
		assertEquals(0.9, (double) covered / runs, 0.02);
	}

	// no prior to trust, a fixed chance: jeffreys intervals stay close to nominal
	@Test
	void jeffreysCoverageForAFixedChance() {
		SplittableRandom rng = new SplittableRandom(5);
		int covered = 0;
		int runs = 4000;
		for (int r = 0; r < runs; r++) {
			int hits = 0;
			for (int i = 0; i < 60; i++) if (rng.nextDouble() < 0.4) hits++;
			if (Odds.credible(hits, 60, 0.9).contains(0.4)) covered++;
		}
		assertEquals(0.9, (double) covered / runs, 0.025);
	}

	@Test
	void samplesMatchTheMoments() {
		SplittableRandom rng = new SplittableRandom(3);
		Beta b = new Beta(3.5, 9);
		int n = 200_000;
		double sum = 0;
		double sum2 = 0;
		for (int i = 0; i < n; i++) {
			double x = b.sample(rng);
			sum += x;
			sum2 += x * x;
		}
		double mean = sum / n;
		assertEquals(b.mean(), mean, 0.002);
		assertEquals(b.variance(), sum2 / n - mean * mean, 0.0003);
	}

	@Test
	void quantileInvertsTheCdf() {
		Beta b = new Beta(0.4, 7);
		for (double p : new double[] {0.001, 0.2, 0.5, 0.97}) assertEquals(p, b.cdf(b.quantile(p)), 1e-12);
	}

	@Test
	void refusesNonsense() {
		assertThrows(IllegalArgumentException.class, () -> new Beta(0, 1));
		assertThrows(IllegalArgumentException.class, () -> Beta.prior(1, 10));
		assertThrows(IllegalArgumentException.class, () -> new Beta(1, 1).observe(5, 4));
	}
}
