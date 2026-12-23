package dev.skysurveyor.stats;

import java.util.random.RandomGenerator;

// location + scale * t(nu). what a regression coefficient or a next value looks like once sigma is unknown
public record StudentT(double nu, double location, double scale) implements Dist {
	public StudentT {
		if (!(nu > 0) || !(scale > 0)) throw new IllegalArgumentException("t needs nu, scale > 0: " + nu + ", " + scale);
	}

	// the mean only exists for nu > 1, the location is the middle either way
	@Override
	public double mean() {
		return location;
	}

	@Override
	public double cdf(double x) {
		return Special.studentCdf((x - location) / scale, nu);
	}

	@Override
	public double quantile(double p) {
		if (p <= 0) return Double.NEGATIVE_INFINITY;
		if (p >= 1) return Double.POSITIVE_INFINITY;
		if (p == 0.5) return location;
		// symmetric, so solve the upper half and flip
		boolean upper = p > 0.5;
		double q = upper ? p : 1 - p;
		double hi = Special.bracket(t -> Special.studentCdf(t, nu), 1, q);
		double t = Special.invert(x -> Special.studentCdf(x, nu), 0, hi, q);
		return location + (upper ? t : -t) * scale;
	}

	// t = z / sqrt(chi2 / nu), with chi2 = 2 * a gamma(nu / 2) draw
	@Override
	public double sample(RandomGenerator rng) {
		double chi2 = 2 * Gamma.draw(nu / 2, rng);
		return location + scale * rng.nextGaussian() / Math.sqrt(chi2 / nu);
	}
}
