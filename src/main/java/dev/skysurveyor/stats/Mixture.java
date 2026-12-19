package dev.skysurveyor.stats;

import java.util.random.RandomGenerator;

// w of first + (1 - w) of second. what model averaging hands back
public record Mixture(double w, Dist first, Dist second) implements Dist {
	public Mixture {
		if (!(w >= 0 && w <= 1)) throw new IllegalArgumentException("weight not in [0, 1]: " + w);
	}

	@Override
	public double mean() {
		return w * first.mean() + (1 - w) * second.mean();
	}

	@Override
	public double cdf(double x) {
		return w * first.cdf(x) + (1 - w) * second.cdf(x);
	}

	// the mixture's p-quantile sits between its parts' p-quantiles (cdf is a weighted mean of theirs)
	@Override
	public double quantile(double p) {
		double a = first.quantile(p);
		double b = second.quantile(p);
		if (a == b) return a;
		return Special.invert(this::cdf, Math.min(a, b), Math.max(a, b), p);
	}

	@Override
	public double sample(RandomGenerator rng) {
		return (rng.nextDouble() < w ? first : second).sample(rng);
	}
}
