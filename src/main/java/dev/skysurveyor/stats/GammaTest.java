package dev.skysurveyor.stats;

import java.util.SplittableRandom;
import java.util.function.DoubleUnaryOperator;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GammaTest {
	// density of gamma(shape, rate) at x, written out so the test doesnt lean on the class
	private static double pdf(double shape, double rate, double x) {
		return Math.exp(shape * Math.log(rate) + (shape - 1) * Math.log(x) - rate * x - Special.logGamma(shape));
	}

	// integral over the rate by midpoints on (0, top)
	private static double integrate(DoubleUnaryOperator f, double top, int steps) {
		double sum = 0;
		for (int i = 0; i < steps; i++) sum += f.applyAsDouble((i + 0.5) * top / steps) * top / steps;
		return sum;
	}

	@Test
	void conjugateUpdateIsWhatIntegrationSays() {
		Gamma prior = Gamma.prior(0.02, 4);
		double events = 9;
		double exposure = 300;
		double mass = integrate(l -> pdf(prior.shape(), prior.rate(), l) * Math.pow(l, events) * Math.exp(-l * exposure), 0.5, 400_000);
		double mean = integrate(l -> l * pdf(prior.shape(), prior.rate(), l) * Math.pow(l, events) * Math.exp(-l * exposure), 0.5, 400_000) / mass;
		assertEquals(mean, prior.observe(events, exposure).mean(), 1e-7);
	}

	@Test
	void evidenceIsTheIntegralOfPriorTimesLikelihood() {
		Gamma prior = new Gamma(3, 150);
		double events = 5;
		double exposure = 220;
		double numeric = integrate(l -> pdf(3, 150, l) * Math.pow(l, events) * Math.exp(-l * exposure), 0.5, 400_000);
		assertEquals(Math.log(numeric), prior.logEvidence(events, exposure), 1e-6);
	}

	// average wait = mean of 1/lambda under the posterior. worked out by integration
	@Test
	void meanWaitIsTheAverageOfOneOverTheRate() {
		Gamma g = new Gamma(6, 480);
		double numeric = integrate(l -> pdf(6, 480, l) / l, 0.5, 400_000);
		assertEquals(numeric, g.meanWait(), 1e-5 * numeric);
		assertEquals(Double.POSITIVE_INFINITY, new Gamma(1, 10).meanWait());
	}

	// next wait density is a proper density, and it is what the posterior says about waits
	@Test
	void nextWaitDensityIntegratesToOne() {
		Gamma g = new Gamma(9.5, 900);
		double k = 1.7;
		double total = integrate(t -> Math.exp(g.logPredictiveWait(k, t)), 4000, 800_000);
		assertEquals(1, total, 1e-4);
	}

	@Test
	void exponentialWaitsAreTheSamePoissonProcess() {
		Gamma a = new Gamma(2, 50).observeWaits(1, 8, 640);
		Gamma b = new Gamma(2, 50).observe(8, 640);
		assertEquals(b.shape(), a.shape(), 1e-15);
		assertEquals(b.rate(), a.rate(), 1e-15);
	}

	@Test
	void shapeComesBackFromTheData() {
		SplittableRandom rng = new SplittableRandom(9);
		double[] waits = new double[20_000];
		for (int i = 0; i < waits.length; i++) waits[i] = new Gamma(2.5, 1.0 / 30).sample(rng);
		assertEquals(2.5, Gamma.shapeOf(waits), 0.08);
		double[] exp = new double[20_000];
		for (int i = 0; i < exp.length; i++) exp[i] = -30 * Math.log(1 - rng.nextDouble());
		assertEquals(1.0, Gamma.shapeOf(exp), 0.04);
	}

	@Test
	void intervalsCoverWhenThePriorIsRight() {
		SplittableRandom rng = new SplittableRandom(21);
		Gamma prior = new Gamma(4, 200);
		int covered = 0;
		int runs = 3000;
		for (int r = 0; r < runs; r++) {
			double rate = prior.sample(rng);
			// poisson count over 300 units by thinning a unit step process
			int events = 0;
			for (double t = -Math.log(1 - rng.nextDouble()) / rate; t < 300; t += -Math.log(1 - rng.nextDouble()) / rate) events++;
			if (prior.observe(events, 300).interval(0.9).contains(rate)) covered++;
		}
		assertEquals(0.9, (double) covered / runs, 0.025);
	}

	@Test
	void quantileInvertsTheCdf() {
		Gamma g = new Gamma(0.7, 3);
		for (double p : new double[] {0.001, 0.3, 0.5, 0.99}) assertEquals(p, g.cdf(g.quantile(p)), 1e-12);
	}

	@Test
	void refusesNonsense() {
		assertThrows(IllegalArgumentException.class, () -> new Gamma(-1, 1));
		assertThrows(IllegalArgumentException.class, () -> Gamma.shapeOf(new double[] {5, 5, 5}));
		assertThrows(IllegalArgumentException.class, () -> Gamma.shapeOf(new double[] {5, 0, 7}));
	}
}
