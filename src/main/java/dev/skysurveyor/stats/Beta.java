package dev.skysurveyor.stats;

import java.util.random.RandomGenerator;

// beta-binomial: a chance p, prior beta(a, b) + hits in trials = beta(a + hits, b + trials - hits). conjugate, so no sampling needed
// a + b = how many trials the prior is worth. posterior mean = (a + hits) / (a + b + trials), the start fades but never hits 0
public record Beta(double a, double b) implements Dist {
	public Beta {
		if (!(a > 0) || !(b > 0)) throw new IllegalArgumentException("Beta needs a, b > 0: " + a + ", " + b);
	}

	// a guess worth `strength` trials. mean has to be in (0, 1)
	public static Beta prior(double mean, double strength) {
		if (!(mean > 0 && mean < 1)) throw new IllegalArgumentException("prior mean not in (0, 1): " + mean);
		return new Beta(mean * strength, (1 - mean) * strength);
	}

	public Beta observe(double hits, double trials) {
		if (hits < 0 || hits > trials) throw new IllegalArgumentException("hits " + hits + " of " + trials);
		return new Beta(a + hits, b + trials - hits);
	}

	public double strength() {
		return a + b;
	}

	@Override
	public double mean() {
		return a / (a + b);
	}

	public double variance() {
		double n = a + b;
		return a * b / (n * n * (n + 1));
	}

	public double pdf(double x) {
		if (x <= 0 || x >= 1) return 0;
		return Math.exp((a - 1) * Math.log(x) + (b - 1) * Math.log1p(-x) - Special.logBeta(a, b));
	}

	@Override
	public double cdf(double x) {
		return Special.regBeta(x, a, b);
	}

	@Override
	public double quantile(double p) {
		if (p <= 0) return 0;
		if (p >= 1) return 1;
		return Special.invert(this::cdf, 0, 1, p);
	}

	@Override
	public double sample(RandomGenerator rng) {
		double x = Gamma.draw(a, rng);
		double y = Gamma.draw(b, rng);
		return x / (x + y);
	}

	// ln of the chance of this exact hit/miss sequence, p integrated out: ln beta(a + hits, b + misses) - ln beta(a, b)
	// same data, different priors: the bigger one fits better. no binomial coefficient, it cancels in comparisons
	public double logEvidence(double hits, double trials) {
		return Special.logBeta(a + hits, b + trials - hits) - Special.logBeta(a, b);
	}

	// ln p(next trial hits) = ln mean, or ln(1 - mean) for a miss. what the backtest scores
	public double logPredictive(boolean hit) {
		return Math.log(hit ? mean() : 1 - mean());
	}
}
